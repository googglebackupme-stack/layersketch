package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import androidx.compose.ui.graphics.toArgb
import com.example.model.BoardLayoutMetrics
import com.example.model.BoardLessonConfig
import com.example.model.BoardTimelineActionType
import com.example.model.CanvasSize
import com.example.model.CustomHandPhotoConfig
import com.example.model.PencilStroke
import com.example.model.ThumbnailTextConfig
import com.example.model.WatermarkConfig
import java.io.File
import kotlin.math.ceil

/**
 * Single-source-of-truth Board Class (classroom teaching-video) timeline planner and frame renderer.
 * Shared identically by:
 * 1) Export Screen live preview (CreatorStudioScreen)
 * 2) Foreground-service & in-process fallback MP4 encoding (GalleryExporter)
 * 3) Re-export from recording takes
 * 4) Cover/thumbnail & art snapshot PNG generation
 *
 * Frame layer order (strict):
 * classroom wall + lighting -> board frame & tray -> board surface with strokes in recorded order ->
 * visible eraser/duster during erase strokes & board wipes -> writing hand following stroke tip ->
 * series title bar -> page indicator -> আঁকিবুঁকি signature -> bottom subtitle band.
 */
object BoardVideoFrameExporter {

    data class BoardRenderSegment(
        val pageIndex: Int,
        val startMs: Long,
        val endMs: Long,
        val strokeCountBefore: Int,
        val isPageTurnTransition: Boolean = false,
        val isWipeAnimation: Boolean = false,
        val fromPageIndex: Int = pageIndex,
        val toPageIndex: Int = pageIndex
    )

    data class BoardTimelinePlan(
        val config: BoardLessonConfig,
        val segments: List<BoardRenderSegment>,
        val computedTotalMs: Long,
        val totalDurationSec: Float
    )

    fun buildTimelinePlan(
        boardConfig: BoardLessonConfig,
        fallbackStrokes: List<PencilStroke>,
        speedMultiplier: Float
    ): BoardTimelinePlan {
        val ensured = boardConfig.ensureAtLeastOnePage(fallbackStrokes)
        val pageStrokesList = ensured.pages.map { it.strokes }
        val totalStrokes = pageStrokesList.sumOf { it.size }
        val speed = speedMultiplier.coerceIn(0.4f, 4.0f)

        val baseDrawingMs = ((totalStrokes * 750L) / speed).toLong().coerceAtLeast(3200L)
        val transitionOverheadMs = (ensured.pages.size - 1).coerceAtLeast(0) * 680L
        val wipeCount = ensured.boardActions.count { it.type == BoardTimelineActionType.BOARD_WIPE }
        val wipeOverheadMs = wipeCount * 850L
        val holdEndMs = 2200L
        val computedTotalMs = maxOf(
            baseDrawingMs + transitionOverheadMs + wipeOverheadMs + holdEndMs,
            if (ensured.voiceDurationMs > 0L) ensured.voiceDurationMs + 1200L else 0L,
            4500L
        )
        val totalDurationSec = (computedTotalMs / 1000f).coerceAtLeast(4.5f)

        val segments = mutableListOf<BoardRenderSegment>()
        val contentBudgetMs = (computedTotalMs - holdEndMs - transitionOverheadMs - wipeOverheadMs).coerceAtLeast(2000L)
        var cursorMs = 0L
        val totalWeights = pageStrokesList.sumOf { it.size.coerceAtLeast(1) }.coerceAtLeast(1)

        ensured.pages.forEachIndexed { idx, page ->
            val weight = page.strokes.size.coerceAtLeast(1)
            val segDur = (contentBudgetMs * weight) / totalWeights
            segments.add(
                BoardRenderSegment(
                    pageIndex = idx,
                    startMs = cursorMs,
                    endMs = cursorMs + segDur,
                    strokeCountBefore = 0
                )
            )
            cursorMs += segDur

            val hasWipe = ensured.boardActions.any {
                it.type == BoardTimelineActionType.BOARD_WIPE && it.fromPageIndex == idx
            }
            if (hasWipe) {
                segments.add(
                    BoardRenderSegment(
                        pageIndex = idx,
                        startMs = cursorMs,
                        endMs = cursorMs + 850L,
                        strokeCountBefore = page.strokes.size,
                        isWipeAnimation = true,
                        fromPageIndex = idx,
                        toPageIndex = idx
                    )
                )
                cursorMs += 850L
            }

            if (idx < ensured.pages.lastIndex) {
                segments.add(
                    BoardRenderSegment(
                        pageIndex = idx + 1,
                        startMs = cursorMs,
                        endMs = cursorMs + 680L,
                        strokeCountBefore = 0,
                        isPageTurnTransition = true,
                        fromPageIndex = idx,
                        toPageIndex = idx + 1
                    )
                )
                cursorMs += 680L
            }
        }

        return BoardTimelinePlan(
            config = ensured,
            segments = segments,
            computedTotalMs = computedTotalMs,
            totalDurationSec = totalDurationSec
        )
    }

    /**
     * Renders a single complete board-class frame onto [targetCanvas] using the exact shared
     * pipeline for live preview, cover thumbnails, and MP4 export.
     */
    fun renderBoardFrameToCanvas(
        canvas: Canvas,
        context: Context?,
        frameWidth: Float,
        frameHeight: Float,
        plan: BoardTimelinePlan,
        canvasSize: CanvasSize,
        elapsedMs: Long,
        customHandConfig: CustomHandPhotoConfig?,
        cachedSceneBackground: Bitmap? = null,
        wipeFromBmp: Bitmap? = null,
        wipeToBmp: Bitmap? = null,
        animSeed: Long = elapsedMs / 40L
    ) {
        val ensured = plan.config
        val metrics = BoardLayoutMetrics.compute(frameWidth, frameHeight, ensured.template)
        val boardRect = metrics.boardRect
        val sx = boardRect.width() / canvasSize.width.coerceAtLeast(1f)
        val sy = boardRect.height() / canvasSize.height.coerceAtLeast(1f)
        val strokeScale = minOf(sx, sy)
        val offsetX = boardRect.left + (boardRect.width() - canvasSize.width * strokeScale) / 2f
        val offsetY = boardRect.top + (boardRect.height() - canvasSize.height * strokeScale) / 2f

        val clampedElapsed = elapsedMs.coerceIn(0L, plan.computedTotalMs)
        val seg = plan.segments.firstOrNull { clampedElapsed in it.startMs..it.endMs }
            ?: plan.segments.lastOrNull()
            ?: BoardRenderSegment(0, 0L, plan.computedTotalMs, 0)

        // 1 & 2) Classroom wall + lighting + board frame & tray + clean board surface
        if (cachedSceneBackground != null && !cachedSceneBackground.isRecycled) {
            canvas.drawBitmap(cachedSceneBackground, 0f, 0f, null)
        } else {
            BoardSceneRenderer.drawSceneBackground(
                canvas = canvas,
                context = context,
                metrics = metrics,
                config = ensured,
                activePageIndex = seg.pageIndex,
                drawBadgesAndTitle = false
            )
        }

        var activeTipX = Float.NaN
        var activeTipY = Float.NaN
        var prevTipX = Float.NaN
        var prevTipY = Float.NaN
        var activeInkArgb = ensured.template.defaultInkColorArgb
        var activeVisibleEraser = false

        // 3) Board surface strokes in recorded order / page turn / board wipe
        when {
            seg.isWipeAnimation -> {
                val progress = ((clampedElapsed - seg.startMs).toFloat() / (seg.endMs - seg.startMs).coerceAtLeast(1L)).coerceIn(0f, 1f)
                val fromBmp = wipeFromBmp ?: renderBoardPageBitmap(
                    boardWidth = boardRect.width().toInt().coerceAtLeast(16),
                    boardHeight = boardRect.height().toInt().coerceAtLeast(16),
                    plan = plan,
                    pageIdx = seg.fromPageIndex,
                    canvasSize = canvasSize,
                    drawStrokes = true
                )
                VisibleEraserRenderer.drawBoardSweepWipe(
                    canvas = canvas,
                    boardRect = boardRect,
                    beforeBmp = fromBmp,
                    progress = progress,
                    template = ensured.template
                )
                if (wipeFromBmp == null && !fromBmp.isRecycled) fromBmp.recycle()
            }

            seg.isPageTurnTransition -> {
                val progress = ((clampedElapsed - seg.startMs).toFloat() / (seg.endMs - seg.startMs).coerceAtLeast(1L)).coerceIn(0f, 1f)
                val bw = boardRect.width().toInt().coerceAtLeast(16)
                val bh = boardRect.height().toInt().coerceAtLeast(16)
                val fromBmp = wipeFromBmp ?: renderBoardPageBitmap(bw, bh, plan, seg.fromPageIndex, canvasSize, drawStrokes = true)
                val toBmp = wipeToBmp ?: renderBoardPageBitmap(bw, bh, plan, seg.toPageIndex, canvasSize, drawStrokes = false)
                BoardSceneRenderer.drawPageTurnTransition(
                    canvas = canvas,
                    boardRect = boardRect,
                    fromPageBmp = fromBmp,
                    toPageBmp = toBmp,
                    progress = progress,
                    template = ensured.template
                )
                if (wipeFromBmp == null && !fromBmp.isRecycled) fromBmp.recycle()
                if (wipeToBmp == null && !toBmp.isRecycled) toBmp.recycle()
            }

            else -> {
                val pStrokes = ensured.strokesForPage(seg.pageIndex)
                val segSpan = (seg.endMs - seg.startMs).coerceAtLeast(1L)
                val prog = ((clampedElapsed - seg.startMs).toFloat() / segSpan).coerceIn(0f, 1f)
                val totalPts = pStrokes.sumOf { it.points.size.coerceAtLeast(1) }

                canvas.save()
                canvas.clipRect(boardRect)
                if (pStrokes.isNotEmpty() && totalPts > 0) {
                    val targetPt = (prog * totalPts).toInt().coerceIn(0, totalPts)
                    var remaining = targetPt
                    val completed = mutableListOf<PencilStroke>()
                    var partialStroke: PencilStroke? = null
                    for (st in pStrokes) {
                        val sz = st.points.size.coerceAtLeast(1)
                        if (remaining >= sz) {
                            completed.add(st)
                            remaining -= sz
                        } else if (remaining > 0) {
                            val subPts = st.points.take(remaining)
                            partialStroke = st.copy(points = subPts)
                            val lastPt = subPts.last()
                            val prevPt = subPts.getOrElse((subPts.size - 2).coerceAtLeast(0)) { lastPt }
                            activeTipX = offsetX + lastPt.offset.x * strokeScale
                            activeTipY = offsetY + lastPt.offset.y * strokeScale
                            prevTipX = offsetX + prevPt.offset.x * strokeScale
                            prevTipY = offsetY + prevPt.offset.y * strokeScale
                            activeInkArgb = st.color.toArgb()
                            activeVisibleEraser = st.isVisibleEraser
                            break
                        } else {
                            break
                        }
                    }
                    canvas.save()
                    canvas.translate(offsetX, offsetY)
                    if (completed.isNotEmpty()) {
                        GalleryExporter.renderStrokesToCanvas(
                            canvas = canvas,
                            strokes = completed,
                            scale = strokeScale,
                            count = completed.size,
                            eraseAsClear = false,
                            eraserColor = ensured.template.boardSurfaceColorArgb
                        )
                    }
                    partialStroke?.let { ps ->
                        GalleryExporter.renderStrokesToCanvas(
                            canvas = canvas,
                            strokes = listOf(ps),
                            scale = strokeScale,
                            count = 1,
                            eraseAsClear = false,
                            eraserColor = ensured.template.boardSurfaceColorArgb
                        )
                    }
                    canvas.restore()
                }
                canvas.restore()
            }
        }

        // 4 & 5) Visible eraser/duster OR writing hand (clipped strictly above subtitle band)
        if (!activeTipX.isNaN() && !activeTipY.isNaN()) {
            if (activeVisibleEraser) {
                VisibleEraserRenderer.drawEraserAtPoint(
                    canvas = canvas,
                    tipX = activeTipX,
                    tipY = activeTipY,
                    prevX = prevTipX,
                    prevY = prevTipY,
                    scalePx = (boardRect.width() * 0.11f).coerceIn(22f, 110f),
                    style = VisibleEraserRenderer.styleForTemplate(ensured.template),
                    seed = animSeed
                )
            } else if (ensured.showHand) {
                WritingHandRenderer.drawWritingHand(
                    canvas = canvas,
                    tipX = activeTipX,
                    tipY = activeTipY,
                    prevX = prevTipX,
                    prevY = prevTipY,
                    template = ensured.template,
                    inkColorArgb = activeInkArgb,
                    scaleBasePx = (frameWidth * 0.135f).coerceIn(28f, 178f),
                    maxVisibleBottomY = metrics.subtitleBandRect.top,
                    customConfig = customHandConfig
                )
            }
        }

        // 6, 7 & 8) Series title bar -> page indicator -> আঁকিবুঁকি signature (NEVER erases strokes!)
        BoardSceneRenderer.drawChromeAndBadges(
            canvas = canvas,
            context = context,
            metrics = metrics,
            config = ensured,
            activePageIndex = seg.pageIndex
        )

        // 9) Dedicated bottom subtitle band (right-edge safe zone stays empty)
        SubtitleOverlayRenderer.drawSubtitleBand(
            canvas = canvas,
            context = context,
            subtitleBandRect = metrics.subtitleBandRect,
            subtitles = ensured.subtitles,
            elapsedMs = clampedElapsed,
            totalDurationMs = plan.computedTotalMs,
            showSubtitles = ensured.showSubtitles,
            subtitleSize = ensured.subtitleSize,
            highlightCurrentWord = ensured.highlightCurrentWord
        )
    }

    /**
     * Renders a clean bitmap of one board page's surface + optional strokes (used for page turns & wipes).
     */
    fun renderBoardPageBitmap(
        boardWidth: Int,
        boardHeight: Int,
        plan: BoardTimelinePlan,
        pageIdx: Int,
        canvasSize: CanvasSize,
        drawStrokes: Boolean,
        target: Bitmap? = null
    ): Bitmap {
        val bw = boardWidth.coerceAtLeast(16)
        val bh = boardHeight.coerceAtLeast(16)
        val bmp = target ?: Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        BoardSceneRenderer.drawBoardSurface(c, RectF(0f, 0f, bw.toFloat(), bh.toFloat()), plan.config.template)
        if (drawStrokes) {
            val pStrokes = plan.config.strokesForPage(pageIdx)
            if (pStrokes.isNotEmpty()) {
                val sx = bw.toFloat() / canvasSize.width.coerceAtLeast(1f)
                val sy = bh.toFloat() / canvasSize.height.coerceAtLeast(1f)
                val strokeScale = minOf(sx, sy)
                val offsetX = (bw.toFloat() - canvasSize.width * strokeScale) / 2f
                val offsetY = (bh.toFloat() - canvasSize.height * strokeScale) / 2f
                c.save()
                c.translate(offsetX, offsetY)
                GalleryExporter.renderStrokesToCanvas(
                    canvas = c,
                    strokes = pStrokes,
                    scale = strokeScale,
                    count = pStrokes.size,
                    eraseAsClear = false,
                    eraserColor = plan.config.template.boardSurfaceColorArgb
                )
                c.restore()
            }
        }
        return bmp
    }

    /**
     * Renders a full board-scene cover/thumbnail PNG bitmap (classroom wall, frame, tray,
     * finished writing on the latest non-empty page, title bar, page indicator, আঁকিবুঁকি logo,
     * optional subtitle line, and optional thumbnail text/watermark).
     */
    fun renderBoardCoverBitmap(
        context: Context?,
        boardConfig: BoardLessonConfig,
        fallbackStrokes: List<PencilStroke>,
        canvasSize: CanvasSize,
        outWidth: Int,
        outHeight: Int,
        customHandConfig: CustomHandPhotoConfig? = null,
        thumbnailTextConfig: ThumbnailTextConfig? = null,
        watermarkConfig: WatermarkConfig? = null
    ): Bitmap {
        val w = outWidth.coerceAtLeast(120)
        val h = outHeight.coerceAtLeast(120)
        val plan = buildTimelinePlan(boardConfig, fallbackStrokes, speedMultiplier = 1.0f)

        // Pick the final non-wiped page segment with strokes (fallback to final page segment)
        val targetSeg = plan.segments.lastOrNull {
            !it.isWipeAnimation && !it.isPageTurnTransition && plan.config.strokesForPage(it.pageIndex).isNotEmpty()
        } ?: plan.segments.lastOrNull { !it.isWipeAnimation && !it.isPageTurnTransition }
        val coverElapsedMs = targetSeg?.endMs ?: plan.computedTotalMs

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        renderBoardFrameToCanvas(
            canvas = canvas,
            context = context,
            frameWidth = w.toFloat(),
            frameHeight = h.toFloat(),
            plan = plan,
            canvasSize = canvasSize,
            elapsedMs = coverElapsedMs,
            customHandConfig = customHandConfig,
            animSeed = 0L
        )
        if (context != null && thumbnailTextConfig != null && thumbnailTextConfig.enabled && thumbnailTextConfig.text.isNotBlank()) {
            ReelsOverlayRenderer.drawThumbnailTextOverlayToCanvas(
                context = context,
                canvas = canvas,
                frameW = w,
                frameH = h,
                config = thumbnailTextConfig
            )
        }
        if (watermarkConfig != null && watermarkConfig.enabled && watermarkConfig.text.isNotBlank()) {
            GalleryExporter.drawWatermarkToCanvas(canvas, w, h, watermarkConfig)
        }
        return bmp
    }

    /**
     * Encodes a full Board Class teaching video (H.264 video-only MP4, audio mixed immediately
     * afterwards by AsmrSketchAudioGenerator including voice + ducked music + ASMR).
     * Returns (success, durationSeconds). Deletes [outputFile] on cancel or error.
     */
    fun encodeBoardClassToMp4(
        context: Context,
        outputFile: File,
        boardConfig: BoardLessonConfig,
        fallbackStrokes: List<PencilStroke>,
        canvasSize: CanvasSize,
        videoWidth: Int,
        videoHeight: Int,
        speedMultiplier: Float,
        customHandConfig: CustomHandPhotoConfig?,
        fps: Int = 24,
        onProgress: (Float) -> Unit,
        isCancelled: () -> Boolean
    ): Pair<Boolean, Float> {
        val plan = buildTimelinePlan(boardConfig, fallbackStrokes, speedMultiplier)
        val ensured = plan.config
        val w = (videoWidth / 2) * 2
        val h = (videoHeight / 2) * 2
        val metrics = BoardLayoutMetrics.compute(w.toFloat(), h.toFloat(), ensured.template)
        val totalDurationSec = plan.totalDurationSec
        val totalFrames = ceil(totalDurationSec * fps).toInt().coerceAtLeast(fps * 4)

        val boardContentW = metrics.boardRect.width().toInt().coerceAtLeast(16)
        val boardContentH = metrics.boardRect.height().toInt().coerceAtLeast(16)

        // Pre-render static classroom wall + lighting + frame + tray + board surface once for speed
        val bgBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val bgCanvas = Canvas(bgBitmap)
        BoardSceneRenderer.drawSceneBackground(
            canvas = bgCanvas,
            context = context,
            metrics = metrics,
            config = ensured,
            activePageIndex = 0,
            drawBadgesAndTitle = false
        )

        val mime = MediaFormat.MIMETYPE_VIDEO_AVC
        val format = MediaFormat.createVideoFormat(mime, w, h).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, if (w >= 1080) 5_500_000 else 3_200_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
        }

        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var trackIndex = -1
        var success = false
        val frameBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val frameCanvas = Canvas(frameBmp)
        val tempFromBmp = Bitmap.createBitmap(boardContentW, boardContentH, Bitmap.Config.ARGB_8888)
        val tempToBmp = Bitmap.createBitmap(boardContentW, boardContentH, Bitmap.Config.ARGB_8888)
        var cachedFromPageIdx = -1
        var cachedToPageIdx = -1

        try {
            encoder = MediaCodec.createEncoderByType(mime)
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = encoder.createInputSurface()
            encoder.start()
            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val bufferInfo = MediaCodec.BufferInfo()
            val frameStepUs = 1_000_000L / fps
            var encodedPtsUs = 0L

            fun drainOutput(endOfStream: Boolean) {
                var drainTries = 0
                val maxTries = if (endOfStream) 120 else 1
                while (drainTries < maxTries) {
                    val outIdx = encoder.dequeueOutputBuffer(bufferInfo, if (endOfStream) 10_000L else 0L)
                    if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
                        if (!endOfStream) break
                        drainTries++
                        continue
                    }
                    if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        if (!muxerStarted) {
                            trackIndex = muxer.addTrack(encoder.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                    } else if (outIdx >= 0) {
                        val outBuf = encoder.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0 && muxerStarted) {
                            bufferInfo.presentationTimeUs = encodedPtsUs
                            encodedPtsUs += frameStepUs
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(trackIndex, outBuf, bufferInfo)
                        }
                        val eos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                        encoder.releaseOutputBuffer(outIdx, false)
                        if (eos && endOfStream) break
                    }
                }
            }

            for (frameIdx in 0 until totalFrames) {
                if (isCancelled()) return false to 0f
                val elapsedMs = ((frameIdx.toLong() * 1000L) / fps).coerceAtMost(plan.computedTotalMs)
                val seg = plan.segments.firstOrNull { elapsedMs in it.startMs..it.endMs }
                    ?: plan.segments.lastOrNull()

                if (seg != null && (seg.isWipeAnimation || seg.isPageTurnTransition)) {
                    if (cachedFromPageIdx != seg.fromPageIndex) {
                        renderBoardPageBitmap(boardContentW, boardContentH, plan, seg.fromPageIndex, canvasSize, drawStrokes = true, target = tempFromBmp)
                        cachedFromPageIdx = seg.fromPageIndex
                    }
                    if (seg.isPageTurnTransition && cachedToPageIdx != seg.toPageIndex) {
                        renderBoardPageBitmap(boardContentW, boardContentH, plan, seg.toPageIndex, canvasSize, drawStrokes = false, target = tempToBmp)
                        cachedToPageIdx = seg.toPageIndex
                    }
                }

                renderBoardFrameToCanvas(
                    canvas = frameCanvas,
                    context = context,
                    frameWidth = w.toFloat(),
                    frameHeight = h.toFloat(),
                    plan = plan,
                    canvasSize = canvasSize,
                    elapsedMs = elapsedMs,
                    customHandConfig = customHandConfig,
                    cachedSceneBackground = bgBitmap,
                    wipeFromBmp = if (seg?.isWipeAnimation == true || seg?.isPageTurnTransition == true) tempFromBmp else null,
                    wipeToBmp = if (seg?.isPageTurnTransition == true) tempToBmp else null,
                    animSeed = frameIdx.toLong()
                )

                val surfCanvas = inputSurface.lockCanvas(null)
                try {
                    surfCanvas.drawBitmap(frameBmp, 0f, 0f, null)
                } finally {
                    inputSurface.unlockCanvasAndPost(surfCanvas)
                }

                drainOutput(endOfStream = false)
                onProgress(frameIdx.toFloat() / totalFrames.toFloat())
            }

            encoder.signalEndOfInputStream()
            drainOutput(endOfStream = true)
            onProgress(1f)
            success = muxerStarted
            return success to totalDurationSec
        } catch (_: Exception) {
            return false to 0f
        } finally {
            try { bgBitmap.recycle() } catch (_: Exception) {}
            try { frameBmp.recycle() } catch (_: Exception) {}
            try { tempFromBmp.recycle() } catch (_: Exception) {}
            try { tempToBmp.recycle() } catch (_: Exception) {}
            try { encoder?.stop() } catch (_: Exception) {}
            try { encoder?.release() } catch (_: Exception) {}
            try { if (muxerStarted) muxer?.stop() } catch (_: Exception) {}
            try { muxer?.release() } catch (_: Exception) {}
            if (!success) {
                try { outputFile.delete() } catch (_: Exception) {}
            }
        }
    }
}
