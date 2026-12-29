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
import java.io.File
import kotlin.math.ceil

/**
 * Self-contained MP4 encoder for Board Class (classroom teaching-video) mode.
 * Shares exact geometry and procedural renderers with the live editor & preview so
 * wall, lighting, wooden/aluminium frame, tray, series title bar, optional book prop,
 * page indicator, Akibuki logo, writing hand, visible duster/eraser, chalk dust,
 * page-turn transitions, full-board sweep wipe, and bottom subtitle band ALL match
 * pixel-for-pixel in the exported video.
 */
object BoardVideoFrameExporter {

    private data class BoardRenderSegment(
        val pageIndex: Int,
        val startMs: Long,
        val endMs: Long,
        val strokeCountBefore: Int,
        val isPageTurnTransition: Boolean = false,
        val isWipeAnimation: Boolean = false,
        val fromPageIndex: Int = pageIndex,
        val toPageIndex: Int = pageIndex
    )

    /**
     * Encodes a full Board Class teaching video (H.264 video-only MP4, audio mixed immediately
     * afterwards by AsmrSketchAudioGenerator including voice + ducked music + ASMR).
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
        val ensured = boardConfig.ensureAtLeastOnePage(fallbackStrokes)
        val w = (videoWidth / 2) * 2
        val h = (videoHeight / 2) * 2
        val metrics = BoardLayoutMetrics.compute(w.toFloat(), h.toFloat(), ensured.template)

        // Precompute realistic total teaching timeline duration (respects voice duration if longer!)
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
        val totalFrames = ceil(totalDurationSec * fps).toInt().coerceAtLeast(fps * 4)

        // Build proportional timeline segments for each page + soft page-turn wipe + optional board wipe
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

            // If this page has a recorded BOARD_WIPE action, append a sweep-wipe animation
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

        // Scale strokes from source canvasSpace strictly into boardRect
        val boardRect = metrics.boardRect
        val sx = boardRect.width() / canvasSize.width.coerceAtLeast(1f)
        val sy = boardRect.height() / canvasSize.height.coerceAtLeast(1f)
        val strokeScale = minOf(sx, sy)
        val offsetX = boardRect.left + (boardRect.width() - canvasSize.width * strokeScale) / 2f
        val offsetY = boardRect.top + (boardRect.height() - canvasSize.height * strokeScale) / 2f

        val boardContentW = boardRect.width().toInt().coerceAtLeast(16)
        val boardContentH = boardRect.height().toInt().coerceAtLeast(16)

        // Pre-render static background frame once for fast encoding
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

        // Prepare codec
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
        val frameBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val frameCanvas = Canvas(frameBmp)

        try {
            encoder = MediaCodec.createEncoderByType(mime)
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = encoder.createInputSurface()
            encoder.start()
            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val bufferInfo = MediaCodec.BufferInfo()
            val frameStepUs = 1_000_000L / fps

            // Reusable page-snapshot bitmap for wipe/page-turn transitions
            val tempFromBmp = Bitmap.createBitmap(boardContentW, boardContentH, Bitmap.Config.ARGB_8888)
            val tempToBmp = Bitmap.createBitmap(boardContentW, boardContentH, Bitmap.Config.ARGB_8888)
            var cachedFromPageIdx = -1
            var cachedToPageIdx = -1

            fun renderPageToSurfaceBitmap(target: Bitmap, pageIdx: Int, drawStrokes: Boolean) {
                val c = Canvas(target)
                BoardSceneRenderer.drawBoardSurface(c, RectF(0f, 0f, boardContentW.toFloat(), boardContentH.toFloat()), ensured.template)
                if (drawStrokes) {
                    val pStrokes = ensured.strokesForPage(pageIdx)
                    if (pStrokes.isNotEmpty()) {
                        c.save()
                        c.translate(offsetX - boardRect.left, offsetY - boardRect.top)
                        GalleryExporter.renderStrokesToCanvas(
                            canvas = c,
                            strokes = pStrokes,
                            scale = strokeScale,
                            count = pStrokes.size
                        )
                        c.restore()
                    }
                }
            }

            for (frameIdx in 0 until totalFrames) {
                if (isCancelled()) return false to 0f
                val elapsedMs = ((frameIdx.toLong() * 1000L) / fps).coerceAtMost(computedTotalMs)

                // Find active segment
                val seg = segments.firstOrNull { elapsedMs in it.startMs..it.endMs }
                    ?: segments.lastOrNull()
                    ?: BoardRenderSegment(0, 0L, computedTotalMs, 0)

                // 1) Draw cached classroom wall + frame + tray + lighting
                frameCanvas.drawBitmap(bgBitmap, 0f, 0f, null)

                var activeTipX = Float.NaN
                var activeTipY = Float.NaN
                var prevTipX = Float.NaN
                var prevTipY = Float.NaN
                var activeInkArgb = ensured.template.defaultInkColorArgb
                var activeVisibleEraser = false

                when {
                    seg.isWipeAnimation -> {
                        if (cachedFromPageIdx != seg.fromPageIndex) {
                            renderPageToSurfaceBitmap(tempFromBmp, seg.fromPageIndex, drawStrokes = true)
                            cachedFromPageIdx = seg.fromPageIndex
                        }
                        val progress = ((elapsedMs - seg.startMs).toFloat() / (seg.endMs - seg.startMs).coerceAtLeast(1L)).coerceIn(0f, 1f)
                        VisibleEraserRenderer.drawBoardSweepWipe(
                            canvas = frameCanvas,
                            boardRect = boardRect,
                            beforeBmp = tempFromBmp,
                            progress = progress,
                            template = ensured.template
                        )
                    }

                    seg.isPageTurnTransition -> {
                        if (cachedFromPageIdx != seg.fromPageIndex) {
                            renderPageToSurfaceBitmap(tempFromBmp, seg.fromPageIndex, drawStrokes = true)
                            cachedFromPageIdx = seg.fromPageIndex
                        }
                        if (cachedToPageIdx != seg.toPageIndex) {
                            renderPageToSurfaceBitmap(tempToBmp, seg.toPageIndex, drawStrokes = false)
                            cachedToPageIdx = seg.toPageIndex
                        }
                        val progress = ((elapsedMs - seg.startMs).toFloat() / (seg.endMs - seg.startMs).coerceAtLeast(1L)).coerceIn(0f, 1f)
                        BoardSceneRenderer.drawPageTurnTransition(
                            canvas = frameCanvas,
                            boardRect = boardRect,
                            fromPageBmp = tempFromBmp,
                            toPageBmp = tempToBmp,
                            progress = progress,
                            template = ensured.template
                        )
                    }

                    else -> {
                        val pStrokes = ensured.strokesForPage(seg.pageIndex)
                        val segSpan = (seg.endMs - seg.startMs).coerceAtLeast(1L)
                        val prog = ((elapsedMs - seg.startMs).toFloat() / segSpan).coerceIn(0f, 1f)
                        val totalPts = pStrokes.sumOf { it.points.size.coerceAtLeast(1) }

                        frameCanvas.save()
                        frameCanvas.clipRect(boardRect)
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
                            frameCanvas.save()
                            frameCanvas.translate(offsetX, offsetY)
                            if (completed.isNotEmpty()) {
                                GalleryExporter.renderStrokesToCanvas(frameCanvas, completed, strokeScale, completed.size)
                            }
                            partialStroke?.let { ps ->
                                GalleryExporter.renderStrokesToCanvas(frameCanvas, listOf(ps), strokeScale, 1)
                            }
                            frameCanvas.restore()
                        }
                        frameCanvas.restore()
                    }
                }

                // 2) Draw title bar, page indicator badge, optional book prop & Akibuki logo on top
                BoardSceneRenderer.drawSceneBackground(
                    canvas = frameCanvas,
                    context = context,
                    metrics = metrics,
                    config = ensured,
                    activePageIndex = seg.pageIndex,
                    drawBadgesAndTitle = true,
                    drawSurfaceOnly = true
                )

                // 3) Draw active tool (visible duster/eraser OR writing hand)
                if (!activeTipX.isNaN() && !activeTipY.isNaN()) {
                    if (activeVisibleEraser) {
                        VisibleEraserRenderer.drawEraserAtPoint(
                            canvas = frameCanvas,
                            tipX = activeTipX,
                            tipY = activeTipY,
                            prevX = prevTipX,
                            prevY = prevTipY,
                            scalePx = (boardRect.width() * 0.11f).coerceIn(36f, 110f),
                            style = VisibleEraserRenderer.styleForTemplate(ensured.template),
                            seed = frameIdx.toLong()
                        )
                    } else if (ensured.showHand) {
                        WritingHandRenderer.drawWritingHand(
                            canvas = frameCanvas,
                            tipX = activeTipX,
                            tipY = activeTipY,
                            prevX = prevTipX,
                            prevY = prevTipY,
                            template = ensured.template,
                            inkColorArgb = activeInkArgb,
                            scaleBasePx = (w * 0.135f).coerceIn(64f, 178f),
                            maxVisibleBottomY = metrics.subtitleBandRect.top,
                            customConfig = customHandConfig
                        )
                    }
                }

                // 4) Dedicated bottom subtitle band (never overlaps board writing)
                SubtitleOverlayRenderer.drawSubtitleBand(
                    canvas = frameCanvas,
                    context = context,
                    subtitleBandRect = metrics.subtitleBandRect,
                    subtitles = ensured.subtitles,
                    elapsedMs = elapsedMs,
                    totalDurationMs = computedTotalMs,
                    showSubtitles = ensured.showSubtitles,
                    subtitleSize = ensured.subtitleSize,
                    highlightCurrentWord = ensured.highlightCurrentWord
                )

                // Lock canvas surface and blit frame
                val surfCanvas = inputSurface.lockCanvas(null)
                try {
                    surfCanvas.drawBitmap(frameBmp, 0f, 0f, null)
                } finally {
                    inputSurface.unlockCanvasAndPost(surfCanvas)
                }

                // Drain encoded output buffers
                while (true) {
                    val outIdx = encoder.dequeueOutputBuffer(bufferInfo, 0L)
                    if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) break
                    if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        if (!muxerStarted) {
                            trackIndex = muxer.addTrack(encoder.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                    } else if (outIdx >= 0) {
                        val outBuf = encoder.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0 && muxerStarted) {
                            bufferInfo.presentationTimeUs = frameIdx.toLong() * frameStepUs
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(trackIndex, outBuf, bufferInfo)
                        }
                        encoder.releaseOutputBuffer(outIdx, false)
                    }
                }

                onProgress(frameIdx.toFloat() / totalFrames.toFloat())
            }

            // Signal end of stream and drain remaining packets
            encoder.signalEndOfInputStream()
            var drainTries = 0
            while (drainTries < 120) {
                val outIdx = encoder.dequeueOutputBuffer(bufferInfo, 10_000L)
                if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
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
                        outBuf.position(bufferInfo.offset)
                        outBuf.limit(bufferInfo.offset + bufferInfo.size)
                        muxer.writeSampleData(trackIndex, outBuf, bufferInfo)
                    }
                    val eos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                    encoder.releaseOutputBuffer(outIdx, false)
                    if (eos) break
                }
            }

            tempFromBmp.recycle()
            tempToBmp.recycle()
            onProgress(1f)
            return muxerStarted to totalDurationSec
        } catch (_: Exception) {
            return false to 0f
        } finally {
            try { bgBitmap.recycle() } catch (_: Exception) {}
            try { frameBmp.recycle() } catch (_: Exception) {}
            try { encoder?.stop() } catch (_: Exception) {}
            try { encoder?.release() } catch (_: Exception) {}
            try { if (muxerStarted) muxer?.stop() } catch (_: Exception) {}
            try { muxer?.release() } catch (_: Exception) {}
        }
    }
}
