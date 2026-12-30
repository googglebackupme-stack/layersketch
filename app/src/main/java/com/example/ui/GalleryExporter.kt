package com.example.ui

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import com.example.model.DrawingToolType
import com.example.model.ExportCameraMode
import com.example.model.ExportSpeed
import com.example.model.FinalHoldMotionStyle
import com.example.model.HookStyle
import com.example.model.Layer
import com.example.model.LayerAdjustmentParams
import com.example.model.LayerType
import com.example.model.PencilPalette
import com.example.model.PencilStroke
import com.example.model.PenStyle
import com.example.model.ReelExportPackage
import com.example.model.ReelTimingCalculator
import com.example.model.StudioDeskStyle
import com.example.model.StudioExportEffects
import com.example.model.ThumbnailTextConfig
import com.example.model.TimelineLayerEvent
import com.example.model.TimelineLayerEventType
import com.example.model.WatermarkConfig
import com.example.model.WatermarkPosition
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File

object GalleryExporter {
  const val VIDEO_FPS = 30
  const val FINAL_HOLD_SECONDS = 10

  private data class EncodedVideoInfo(
    val hookFrames: Int,
    val drawFrames: Int,
    val totalFrames: Int,
    val toolSegments: List<AsmrSketchAudioGenerator.ToolAsmrSegment>,
    val strokeFrames: List<AsmrSketchAudioGenerator.StrokeAudioFrame>
  )

  /**
   * Saves the entire current canvas (all visible layers, drawings, photos, text,
   * along with chosen canvas color and background image) into device Gallery.
   */
  suspend fun saveCanvasAsPhoto(
    context: Context,
    layers: List<Layer>,
    paperWidth: Int,
    paperHeight: Int,
    canvasColor: Color? = null,
    canvasBgImage: ImageBitmap? = null
  ): Uri? = withContext(Dispatchers.IO) {
    try {
      val fileName = "mahfujdrawing_Art_${System.currentTimeMillis()}.png"
      val bitmap = Bitmap.createBitmap(paperWidth, paperHeight, Bitmap.Config.ARGB_8888)
      val canvas = Canvas(bitmap)

      // 1. Draw Canvas Background Color (Explicitly preserved)
      val bgLayer = layers.find { it.type == LayerType.BACKGROUND }
      val resolvedColor = canvasColor ?: bgLayer?.backgroundColor ?: Color.White
      canvas.drawColor(resolvedColor.toArgb())

      // 2. Draw Canvas Background Image (if configured)
      val resolvedBgImage = canvasBgImage ?: bgLayer?.backgroundImageBitmap
      resolvedBgImage?.let { composeBg ->
        val androidBg = composeBg.asAndroidBitmap()
        val scaledBg = Bitmap.createScaledBitmap(androidBg, paperWidth, paperHeight, true)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          alpha = ((bgLayer?.opacity ?: 1.0f) * 255).toInt().coerceIn(0, 255)
        }
        canvas.drawBitmap(scaledBg, 0f, 0f, bgPaint)
      }

      // Render textured canvas paper background (Cold-press Watercolour & Rough Charcoal)
      renderPaperTextureToCanvas(
        canvas,
        paperWidth,
        paperHeight,
        bgLayer?.paperTexture ?: com.example.model.PaperTextureType.COLD_PRESS
      )

      val scale = 1.0f // 1:1 scale for canvas photo export

      // 3. Render all visible layers & groups bottom-to-top, respecting adjustments and tracing-ref exclusion
      val renderUnits = LayerGroupOps.buildBottomToTopRenderUnits(layers, includeHidden = false)
      val paperTextureType = bgLayer?.paperTexture ?: com.example.model.PaperTextureType.COLD_PRESS
      val bgColorArgb = (bgLayer?.backgroundColor ?: Color.White).toArgb()

      fun renderSingleLayerToExportCanvas(target: Canvas, layer: Layer, alphaScale: Float) {
        if (layer.isTracingReference && !layer.includeRefInExport) return
        val effAlpha = (layer.opacity * alphaScale).coerceIn(0f, 1f)
        if (effAlpha <= 0.001f) return
        val hasAdj = !layer.adjustment.isIdentity
        when (layer.type) {
          LayerType.BACKGROUND, LayerType.TEXT, LayerType.SHAPE -> {
            // Handled separately / overlays
          }
          LayerType.DRAWING -> {
            if (!hasAdj) {
              renderStrokesToCanvas(
                target,
                layer.strokes,
                scale,
                layer.strokes.size,
                effAlpha,
                paperTextureType,
                eraseAsClear = false,
                eraserColor = bgColorArgb
              )
            } else {
              val rawBmp = Bitmap.createBitmap(paperWidth, paperHeight, Bitmap.Config.ARGB_8888)
              val rawCanvas = Canvas(rawBmp)
              renderStrokesToCanvas(
                rawCanvas,
                layer.strokes,
                scale,
                layer.strokes.size,
                1.0f,
                paperTextureType,
                eraseAsClear = true,
                eraserColor = bgColorArgb
              )
              val adjBmp = LayerAdjustmentEngine.applyAdjustmentsToBitmap(rawBmp, layer.adjustment)
              val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = (effAlpha * 255).toInt().coerceIn(0, 255)
              }
              target.drawBitmap(adjBmp, 0f, 0f, p)
              if (adjBmp !== rawBmp) adjBmp.recycle()
              rawBmp.recycle()
            }
          }
          LayerType.IMAGE -> {
            layer.imageBitmap?.let { composeBmp ->
              val baseAndroidBmp = composeBmp.asAndroidBitmap()
              val drawAndroidBmp = if (hasAdj) {
                LayerAdjustmentEngine.applyAdjustmentsToBitmap(baseAndroidBmp, layer.adjustment)
              } else baseAndroidBmp
              val origW = if (layer.imageOriginalWidth > 0f) layer.imageOriginalWidth else baseAndroidBmp.width.toFloat()
              val origH = if (layer.imageOriginalHeight > 0f) layer.imageOriginalHeight else baseAndroidBmp.height.toFloat()

              val baseFit = (paperWidth.toFloat() / origW).coerceAtMost(paperHeight.toFloat() / origH)
              val targetW = (origW * baseFit * layer.imageScale).toInt().coerceAtLeast(10)
              val targetH = (origH * baseFit * layer.imageScale).toInt().coerceAtLeast(10)

              val centerX = paperWidth / 2f + layer.imageOffsetX
              val centerY = paperHeight / 2f + layer.imageOffsetY

              target.save()
              target.rotate(layer.imageRotation, centerX, centerY)
              val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = (effAlpha * 255).toInt().coerceIn(0, 255)
              }
              val scaledBmp = Bitmap.createScaledBitmap(drawAndroidBmp, targetW, targetH, true)
              target.drawBitmap(scaledBmp, centerX - targetW / 2f, centerY - targetH / 2f, paint)
              target.restore()
              if (scaledBmp !== drawAndroidBmp && scaledBmp !== baseAndroidBmp) scaledBmp.recycle()
              if (drawAndroidBmp !== baseAndroidBmp) drawAndroidBmp.recycle()
            }
          }
        }
      }

      for (unit in renderUnits) {
        when (unit) {
          is LayerGroupOps.RenderUnit.Single -> {
            renderSingleLayerToExportCanvas(canvas, unit.layer, 1f)
          }
          is LayerGroupOps.RenderUnit.Group -> {
            val grp = unit.group
            if (!grp.visible || grp.opacity <= 0.001f) continue
            val visibleChildren = unit.childrenBottomToTop.filter {
              it.visible && !(it.isTracingReference && !it.includeRefInExport)
            }
            if (visibleChildren.isEmpty()) continue
            if (LayerGroupOps.needsOffscreenComposite(grp)) {
              val grpBmp = Bitmap.createBitmap(paperWidth, paperHeight, Bitmap.Config.ARGB_8888)
              val grpCanvas = Canvas(grpBmp)
              for (child in visibleChildren) {
                renderSingleLayerToExportCanvas(grpCanvas, child, 1f)
              }
              val outGrpBmp = if (!grp.adjustment.isIdentity) {
                LayerAdjustmentEngine.applyAdjustmentsToBitmap(grpBmp, grp.adjustment)
              } else grpBmp
              val grpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = (grp.opacity * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawBitmap(outGrpBmp, 0f, 0f, grpPaint)
              if (outGrpBmp !== grpBmp) outGrpBmp.recycle()
              grpBmp.recycle()
            } else {
              for (child in visibleChildren) {
                renderSingleLayerToExportCanvas(canvas, child, grp.opacity)
              }
            }
          }
        }
      }

      val uri = saveBitmapToGallery(context, bitmap, fileName)

      withContext(Dispatchers.Main) {
        Toast.makeText(
          context,
          "📸 ক্যানভাসের ছবি ও ব্যাকগ্রাউন্ড গ্যালারিতে সেভ হয়েছে! (mahfujdrawing)",
          Toast.LENGTH_LONG
        ).show()
      }

      uri
    } catch (e: Exception) {
      e.printStackTrace()
      withContext(Dispatchers.Main) {
        Toast.makeText(context, "ছবি সেভ করতে সমস্যা হয়েছে", Toast.LENGTH_SHORT).show()
      }
      null
    }
  }

  /**
   * Saves the isolated layer recording into the device Gallery (MediaStore).
   * Includes exact background color and background image.
   */
  suspend fun saveLayerRecordingToGallery(
    context: Context,
    layerName: String,
    strokes: List<PencilStroke>,
    paperWidth: Int,
    paperHeight: Int,
    layers: List<Layer> = emptyList(),
    canvasColor: Color? = null,
    canvasBgImage: ImageBitmap? = null,
    includePenAnimation: Boolean = true,
    penScale: Float = 1.0f,
    penAngle: Float = 318f,
    penStyle: PenStyle = PenStyle.DIGITAL_STYLUS,
    autoMatchBrushTool: Boolean = true,
    speedMultiplier: Float = 1.0f,
    includeAsmrAudio: Boolean = true,
    watermarkConfig: WatermarkConfig = WatermarkConfig(),
    cameraMode: ExportCameraMode = ExportCameraMode.FIXED,
    studioEffects: StudioExportEffects = StudioExportEffects(),
    reelConfig: ReelExportPackage = ReelExportPackage(
      audioConfig = com.example.model.StudioAudioConfig(enableToolSpecificAsmr = includeAsmrAudio)
    ),
    showToasts: Boolean = true,
    timelineEvents: List<TimelineLayerEvent> = emptyList(),
    boardConfig: com.example.model.BoardLessonConfig? = null,
    customHandConfig: com.example.model.CustomHandPhotoConfig? = null,
    onMediaStoreUriCreated: (Uri) -> Unit = {},
    onProgress: (status: String, progress: Float) -> Unit = { _, _ -> }
  ): Uri? = withContext(Dispatchers.IO) {
    try {
      if (showToasts) {
        withContext(Dispatchers.Main) { onProgress("ফাইনাল আর্ট প্রস্তুত হচ্ছে...", 0.05f) }
      } else {
        onProgress("ফাইনাল আর্ট প্রস্তুত হচ্ছে...", 0.05f)
      }
      val videoFileName = "mahfujdrawing_${System.currentTimeMillis()}"

      // 1. Snapshot with canvas background color, texture & background image (grids/tracing text EXCLUDED)
      val bgLayer = layers.find { it.type == LayerType.BACKGROUND }
      val resolvedColor = canvasColor ?: bgLayer?.backgroundColor ?: Color.White
      val resolvedTexture = bgLayer?.paperTexture ?: com.example.model.PaperTextureType.COLD_PRESS
      val resolvedBgImage = canvasBgImage ?: bgLayer?.backgroundImageBitmap
      val boardMode = boardConfig != null && boardConfig.isActiveBoardClass
      val snapshotBitmap = if (boardMode) {
        BoardVideoFrameExporter.renderBoardCoverBitmap(
          context = context,
          boardConfig = boardConfig!!,
          fallbackStrokes = strokes,
          canvasSize = com.example.model.CanvasSize(
            name = "Board",
            width = paperWidth.toFloat(),
            height = paperHeight.toFloat(),
            description = "Board"
          ),
          outWidth = paperWidth,
          outHeight = paperHeight,
          customHandConfig = customHandConfig,
          thumbnailTextConfig = reelConfig.thumbnailTextConfig,
          watermarkConfig = watermarkConfig
        )
      } else {
        Bitmap.createBitmap(paperWidth, paperHeight, Bitmap.Config.ARGB_8888).also { bmp ->
          val snapCanvas = Canvas(bmp)
          snapCanvas.drawColor(resolvedColor.toArgb())
          renderPaperTextureToCanvas(snapCanvas, paperWidth, paperHeight, resolvedTexture)

          resolvedBgImage?.let { composeBg ->
            val androidBg = composeBg.asAndroidBitmap()
            val scaledBg = Bitmap.createScaledBitmap(androidBg, paperWidth, paperHeight, true)
            snapCanvas.drawBitmap(scaledBg, 0f, 0f, null)
          }

          renderStrokesToCanvas(
            snapCanvas,
            strokes,
            1.0f,
            strokes.size,
            1.0f,
            resolvedTexture,
            eraseAsClear = false,
            eraserColor = resolvedColor.toArgb()
          )
        }
      }
      saveBitmapToGallery(context, snapshotBitmap, "${videoFileName}_Art.png")
      snapshotBitmap.recycle()

      // 2. Aspect-ratio aligned video dimensions (720p HD or 1080p Full HD)
      val maxDim = reelConfig.resolution.maxDimensionPx
      val aspect = paperWidth.toFloat() / paperHeight.toFloat()
      val targetW = if (aspect >= 1f) maxDim else maxDim * aspect
      val targetH = if (aspect >= 1f) maxDim / aspect else maxDim
      val videoWidth = ((targetW.toInt() / 16) * 16).coerceAtLeast(320)
      val videoHeight = ((targetH.toInt() / 16) * 16).coerceAtLeast(320)

      val videoUri = exportVideoToMediaStore(
        context = context,
        fileName = videoFileName,
        strokes = strokes,
        width = videoWidth,
        height = videoHeight,
        sourcePaperWidth = paperWidth.toFloat(),
        sourcePaperHeight = paperHeight.toFloat(),
        bgColor = resolvedColor.toArgb(),
        bgBitmap = resolvedBgImage?.asAndroidBitmap(),
        paperTexture = resolvedTexture,
        includePenAnimation = includePenAnimation,
        penScale = penScale,
        penAngle = penAngle,
        penStyle = penStyle,
        autoMatchBrushTool = autoMatchBrushTool,
        speedMultiplier = speedMultiplier,
        includeAsmrAudio = includeAsmrAudio,
        watermarkConfig = watermarkConfig,
        cameraMode = cameraMode,
        studioEffects = studioEffects,
        reelConfig = reelConfig,
        showToasts = showToasts,
        timelineEvents = timelineEvents,
        boardConfig = boardConfig,
        customHandConfig = customHandConfig,
        onMediaStoreUriCreated = onMediaStoreUriCreated,
        onProgress = onProgress
      )

      if (videoUri != null) {
        withContext(Dispatchers.Main) {
          onProgress("সেভ সম্পন্ন!", 1.0f)
          if (showToasts) {
            Toast.makeText(
              context,
              "ভিডিও এবং আর্ট গ্যালারিতে সেভ হয়েছে! (mahfujdrawing)",
              Toast.LENGTH_LONG
            ).show()
          }
        }
      }

      videoUri
    } catch (ce: CancellationException) {
      throw ce
    } catch (e: Exception) {
      e.printStackTrace()
      if (showToasts) {
        withContext(Dispatchers.Main) {
          Toast.makeText(
            context,
            "ভিডিও তৈরি করতে সমস্যা হয়েছে",
            Toast.LENGTH_SHORT
          ).show()
        }
      }
      null
    }
  }

  /**
   * Saves a custom cover thumbnail PNG (finished artwork + desk/lighting + optional bold Bangla text)
   * directly into Pictures/mahfujdrawing.
   */
  suspend fun saveCustomCoverThumbnailToGallery(
    context: Context,
    strokes: List<PencilStroke>,
    paperWidth: Int,
    paperHeight: Int,
    canvasColor: Color,
    canvasBgImage: ImageBitmap?,
    paperTexture: com.example.model.PaperTextureType,
    studioEffects: StudioExportEffects,
    watermarkConfig: WatermarkConfig,
    thumbnailTextConfig: ThumbnailTextConfig,
    resolution: com.example.model.VideoResolution,
    boardConfig: com.example.model.BoardLessonConfig? = null,
    customHandConfig: com.example.model.CustomHandPhotoConfig? = null
  ): Uri? = withContext(Dispatchers.IO) {
    try {
      val maxDim = resolution.maxDimensionPx
      val aspect = paperWidth.toFloat() / paperHeight.toFloat().coerceAtLeast(1f)
      val width = (((if (aspect >= 1f) maxDim else maxDim * aspect).toInt() / 16) * 16).coerceAtLeast(320)
      val height = (((if (aspect >= 1f) maxDim / aspect else maxDim).toInt() / 16) * 16).coerceAtLeast(320)

      if (boardConfig != null && boardConfig.isActiveBoardClass) {
        val boardCoverBmp = BoardVideoFrameExporter.renderBoardCoverBitmap(
          context = context,
          boardConfig = boardConfig,
          fallbackStrokes = strokes,
          canvasSize = com.example.model.CanvasSize(
            name = "Board",
            width = paperWidth.toFloat(),
            height = paperHeight.toFloat(),
            description = "Board"
          ),
          outWidth = width,
          outHeight = height,
          customHandConfig = customHandConfig,
          thumbnailTextConfig = thumbnailTextConfig,
          watermarkConfig = watermarkConfig
        )
        val fileName = "mahfujdrawing_${System.currentTimeMillis()}_Cover.png"
        val uri = saveBitmapToGallery(context, boardCoverBmp, fileName)
        boardCoverBmp.recycle()
        return@withContext uri
      }

      val placement = StudioSceneRenderer.computePaperPlacement(
        frameWidth = width.toFloat(),
        frameHeight = height.toFloat(),
        paperWidth = paperWidth.toFloat(),
        paperHeight = paperHeight.toFloat(),
        deskStyle = studioEffects.deskStyle
      )
      val paperWInt = placement.width.toInt().coerceAtLeast(16)
      val paperHInt = placement.height.toInt().coerceAtLeast(16)

      StudioSceneRenderer.ensureDeskAssetsLoaded(context)
      val coverBmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
      val coverCanvas = Canvas(coverBmp)
      val bgColorArgb = canvasColor.toArgb()
      val deskFillColor = when (studioEffects.deskStyle) {
        StudioDeskStyle.DARK_STUDIO -> android.graphics.Color.rgb(20, 24, 32)
        StudioDeskStyle.WARM_WOOD -> android.graphics.Color.rgb(79, 53, 33)
        StudioDeskStyle.NONE -> bgColorArgb
      }
      coverCanvas.drawColor(deskFillColor)
      if (studioEffects.deskStyle != StudioDeskStyle.NONE) {
        StudioSceneRenderer.drawDeskAndPaperShadowToCanvas(
          coverCanvas, width.toFloat(), height.toFloat(), placement, studioEffects.deskStyle
        )
      }

      val paperClipPath = Path().apply {
        addRoundRect(
          RectF(0f, 0f, placement.width, placement.height),
          placement.cornerRadius,
          placement.cornerRadius,
          Path.Direction.CW
        )
      }
      coverCanvas.save()
      coverCanvas.translate(placement.left, placement.top)
      if (placement.cornerRadius > 0.5f) coverCanvas.clipPath(paperClipPath)
      else coverCanvas.clipRect(0f, 0f, placement.width, placement.height)
      coverCanvas.drawColor(bgColorArgb)
      renderPaperTextureToCanvas(coverCanvas, paperWInt, paperHInt, paperTexture)
      canvasBgImage?.let { composeBg ->
        val scaledBg = Bitmap.createScaledBitmap(composeBg.asAndroidBitmap(), paperWInt, paperHInt, true)
        coverCanvas.drawBitmap(scaledBg, 0f, 0f, null)
        if (scaledBg !== composeBg.asAndroidBitmap()) scaledBg.recycle()
      }
      renderStrokesToCanvas(
        coverCanvas,
        strokes,
        placement.paperToFrameScale,
        strokes.size,
        1.0f,
        paperTexture,
        eraseAsClear = false,
        eraserColor = bgColorArgb
      )
      coverCanvas.restore()

      StudioSceneRenderer.drawPaperBorderToCanvas(coverCanvas, placement, studioEffects.deskStyle)
      if (studioEffects.enableStudioLighting) {
        StudioSceneRenderer.drawStudioLightingAndVignetteToCanvas(coverCanvas, width.toFloat(), height.toFloat())
      }
      if (thumbnailTextConfig.enabled && thumbnailTextConfig.text.isNotBlank()) {
        ReelsOverlayRenderer.drawThumbnailTextOverlayToCanvas(
          context = context,
          canvas = coverCanvas,
          frameW = width,
          frameH = height,
          config = thumbnailTextConfig
        )
      }
      if (watermarkConfig.enabled && watermarkConfig.text.isNotBlank()) {
        drawWatermarkToCanvas(coverCanvas, width, height, watermarkConfig)
      }

      val fileName = "mahfujdrawing_${System.currentTimeMillis()}_Cover.png"
      val uri = saveBitmapToGallery(context, coverBmp, fileName)
      coverBmp.recycle()
      uri
    } catch (e: Exception) {
      e.printStackTrace()
      null
    }
  }

  private fun saveBitmapToGallery(context: Context, bitmap: Bitmap, fileName: String): Uri? {
    val resolver = context.contentResolver
    val contentValues = ContentValues().apply {
      put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
      put(MediaStore.Images.Media.MIME_TYPE, "image/png")
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/mahfujdrawing")
        put(MediaStore.Images.Media.IS_PENDING, 1)
      }
    }

    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
    if (uri != null) {
      resolver.openOutputStream(uri)?.use { stream ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        contentValues.clear()
        contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, contentValues, null, null)
      }
    }
    return uri
  }

  private suspend fun exportVideoToMediaStore(
    context: Context,
    fileName: String,
    strokes: List<PencilStroke>,
    width: Int,
    height: Int,
    sourcePaperWidth: Float,
    sourcePaperHeight: Float,
    bgColor: Int = android.graphics.Color.WHITE,
    bgBitmap: Bitmap? = null,
    paperTexture: com.example.model.PaperTextureType = com.example.model.PaperTextureType.COLD_PRESS,
    includePenAnimation: Boolean = true,
    penScale: Float = 1.0f,
    penAngle: Float = 318f,
    penStyle: PenStyle = PenStyle.DIGITAL_STYLUS,
    autoMatchBrushTool: Boolean = true,
    speedMultiplier: Float = 1.0f,
    includeAsmrAudio: Boolean = true,
    watermarkConfig: WatermarkConfig = WatermarkConfig(),
    cameraMode: ExportCameraMode = ExportCameraMode.FIXED,
    studioEffects: StudioExportEffects = StudioExportEffects(),
    reelConfig: ReelExportPackage = ReelExportPackage(),
    showToasts: Boolean = true,
    timelineEvents: List<TimelineLayerEvent> = emptyList(),
    boardConfig: com.example.model.BoardLessonConfig? = null,
    customHandConfig: com.example.model.CustomHandPhotoConfig? = null,
    onMediaStoreUriCreated: (Uri) -> Unit = {},
    onProgress: (status: String, progress: Float) -> Unit = { _, _ -> }
  ): Uri? {
    val resolver = context.contentResolver
    val contentValues = ContentValues().apply {
      put(MediaStore.Video.Media.DISPLAY_NAME, "$fileName.mp4")
      put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/mahfujdrawing")
        put(MediaStore.Video.Media.IS_PENDING, 1)
      }
    }

    val videoUri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, contentValues)
    if (videoUri != null) {
      onMediaStoreUriCreated(videoUri)
    }
    val tempVideoFile = File(context.cacheDir, "${fileName}_temp_raw.mp4")
    val tempMuxedFile = File(context.cacheDir, "$fileName.mp4")

    try {
      val boardMode = boardConfig != null && boardConfig.isActiveBoardClass
      val encoded = if (boardMode) {
        val boardFps = 24
        val exportJob = kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]
        val boardCanvasSize = com.example.model.CanvasSize(
          name = "Board",
          width = sourcePaperWidth,
          height = sourcePaperHeight,
          description = "Board"
        )
        if (reelConfig.saveCoverThumbnail) {
          val boardCoverBmp = BoardVideoFrameExporter.renderBoardCoverBitmap(
            context = context,
            boardConfig = boardConfig!!,
            fallbackStrokes = strokes,
            canvasSize = boardCanvasSize,
            outWidth = width,
            outHeight = height,
            customHandConfig = customHandConfig,
            thumbnailTextConfig = reelConfig.thumbnailTextConfig,
            watermarkConfig = watermarkConfig
          )
          saveBitmapToGallery(context, boardCoverBmp, "${fileName}_Cover.png")
          boardCoverBmp.recycle()
        }
        val (ok, durSec) = BoardVideoFrameExporter.encodeBoardClassToMp4(
          context = context,
          outputFile = tempVideoFile,
          boardConfig = boardConfig!!,
          fallbackStrokes = strokes,
          canvasSize = boardCanvasSize,
          videoWidth = width,
          videoHeight = height,
          speedMultiplier = speedMultiplier,
          customHandConfig = customHandConfig,
          fps = boardFps,
          onProgress = { frac ->
            onProgress("বোর্ড ক্লাস ভিডিও তৈরি হচ্ছে...", (0.08f + frac * 0.76f).coerceIn(0f, 0.85f))
          },
          isCancelled = { exportJob?.isActive == false }
        )
        if (exportJob?.isActive == false) {
          throw CancellationException("Board export cancelled")
        }
        if (!ok || !tempVideoFile.exists() || tempVideoFile.length() == 0L) {
          throw IllegalStateException("বোর্ড ভিডিও এনকোড সম্পন্ন হয়নি")
        }
        val totalBoardFrames = (durSec * VIDEO_FPS).toInt().coerceAtLeast(VIDEO_FPS * 2)
        EncodedVideoInfo(
          hookFrames = 0,
          drawFrames = totalBoardFrames,
          totalFrames = totalBoardFrames,
          toolSegments = emptyList(),
          strokeFrames = emptyList()
        )
      } else {
        encodeStrokesToMp4(
          context = context,
          outputFile = tempVideoFile,
          strokes = strokes,
          width = width,
          height = height,
          sourcePaperWidth = sourcePaperWidth,
          sourcePaperHeight = sourcePaperHeight,
          bgColor = bgColor,
          bgBitmap = bgBitmap,
          paperTexture = paperTexture,
          includePenAnimation = includePenAnimation,
          penScale = penScale,
          penAngle = penAngle,
          penStyle = penStyle,
          autoMatchBrushTool = autoMatchBrushTool,
          speedMultiplier = speedMultiplier,
          watermarkConfig = watermarkConfig,
          cameraMode = cameraMode,
          studioEffects = studioEffects,
          reelConfig = reelConfig,
          timelineEvents = timelineEvents,
          reportOnMainThread = showToasts,
          onProgress = onProgress
        )
      }

      var fileToCopy = tempVideoFile
      val effectiveAudio = if (!includeAsmrAudio && reelConfig.audioConfig.customMusicUriString.isNullOrBlank()) {
        reelConfig.audioConfig.copy(enableToolSpecificAsmr = false)
      } else {
        reelConfig.audioConfig
      }

      val hasBoardVoice = !boardConfig?.voiceAudioPath.isNullOrBlank() && (boardConfig?.voiceVolume ?: 0f) > 0.01f
      val wantAudio = hasBoardVoice ||
        (effectiveAudio.enableToolSpecificAsmr && effectiveAudio.asmrVolume > 0.01f) ||
        !effectiveAudio.customMusicUriString.isNullOrBlank()

      if (wantAudio && encoded.totalFrames > 0) {
        kotlinx.coroutines.currentCoroutineContext().ensureActive()
        if (showToasts) {
          withContext(Dispatchers.Main) { onProgress("ভয়েস, ASMR ও মিউজিক অডিও মিক্স হচ্ছে...", 0.86f) }
        } else {
          onProgress("ভয়েস, ASMR ও মিউজিক অডিও মিক্স হচ্ছে...", 0.86f)
        }
        val durationSeconds = encoded.totalFrames.toFloat() / VIDEO_FPS.toFloat()
        val activeStartSec = encoded.hookFrames.toFloat() / VIDEO_FPS.toFloat()
        val activeEndSec = (encoded.hookFrames + encoded.drawFrames).toFloat() / VIDEO_FPS.toFloat()
        val mixResult = AsmrSketchAudioGenerator.mixAudioTracksToMp4(
          context = context,
          videoOnlyFile = tempVideoFile,
          outputWithAudioFile = tempMuxedFile,
          durationSeconds = durationSeconds,
          activeStartSec = activeStartSec,
          activeEndSec = activeEndSec,
          toolSegments = encoded.toolSegments,
          audioConfig = effectiveAudio,
          strokeFrames = encoded.strokeFrames,
          videoFps = VIDEO_FPS,
          paperTexture = paperTexture,
          enableLoopAudioFade = reelConfig.hookConfig.enableLoopEnding,
          voiceAudioPath = boardConfig?.voiceAudioPath,
          voiceVolume = boardConfig?.voiceVolume ?: 1.0f
        )
        if (mixResult.customMusicFailed && showToasts) {
          withContext(Dispatchers.Main) {
            Toast.makeText(
              context,
              "মিউজিক ফাইলটি পড়া যায়নি—ASMR সাউন্ডসহ ভিডিও সেভ হচ্ছে",
              Toast.LENGTH_SHORT
            ).show()
          }
        }
        if (mixResult.success && tempMuxedFile.exists() && tempMuxedFile.length() > 0) {
          fileToCopy = tempMuxedFile
        }
      }

      kotlinx.coroutines.currentCoroutineContext().ensureActive()
      if (showToasts) {
        withContext(Dispatchers.Main) { onProgress("গ্যালারিতে সেভ হচ্ছে...", 0.96f) }
      } else {
        onProgress("গ্যালারিতে সেভ হচ্ছে...", 0.96f)
      }
      if (videoUri != null && fileToCopy.exists()) {
        resolver.openOutputStream(videoUri)?.use { out ->
          fileToCopy.inputStream().use { input ->
            input.copyTo(out)
          }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          contentValues.clear()
          contentValues.put(MediaStore.Video.Media.IS_PENDING, 0)
          resolver.update(videoUri, contentValues, null, null)
        }
      }
    } catch (ce: CancellationException) {
      tempVideoFile.delete()
      tempMuxedFile.delete()
      videoUri?.let { uri ->
        try {
          resolver.delete(uri, null, null)
        } catch (_: Exception) {}
      }
      throw ce
    } catch (e: Exception) {
      e.printStackTrace()
      tempVideoFile.delete()
      tempMuxedFile.delete()
      videoUri?.let { uri ->
        try {
          resolver.delete(uri, null, null)
        } catch (_: Exception) {}
      }
      return null
    } finally {
      tempVideoFile.delete()
      tempMuxedFile.delete()
    }

    return videoUri
  }

  private suspend fun encodeStrokesToMp4(
    context: Context,
    outputFile: File,
    strokes: List<PencilStroke>,
    width: Int,
    height: Int,
    sourcePaperWidth: Float,
    sourcePaperHeight: Float,
    bgColor: Int = android.graphics.Color.WHITE,
    bgBitmap: Bitmap? = null,
    paperTexture: com.example.model.PaperTextureType = com.example.model.PaperTextureType.COLD_PRESS,
    includePenAnimation: Boolean = true,
    penScale: Float = 1.0f,
    penAngle: Float = 318f,
    penStyle: PenStyle = PenStyle.DIGITAL_STYLUS,
    autoMatchBrushTool: Boolean = true,
    speedMultiplier: Float = 1.0f,
    watermarkConfig: WatermarkConfig = WatermarkConfig(),
    cameraMode: ExportCameraMode = ExportCameraMode.FIXED,
    studioEffects: StudioExportEffects = StudioExportEffects(),
    reelConfig: ReelExportPackage = ReelExportPackage(),
    timelineEvents: List<TimelineLayerEvent> = emptyList(),
    reportOnMainThread: Boolean = true,
    onProgress: (status: String, progress: Float) -> Unit = { _, _ -> }
  ): EncodedVideoInfo {
    val mimeType = "video/avc"
    val frameRate = VIDEO_FPS
    val bitRate = reelConfig.resolution.bitrateBps
    val colorGradePaint = StudioSceneRenderer.androidColorGradePaint(studioEffects.colorGrade)

    val format = MediaFormat.createVideoFormat(mimeType, width, height).apply {
      setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
      setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
      setInteger(MediaFormat.KEY_FRAME_RATE, frameRate)
      setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
    }

    val codec = MediaCodec.createEncoderByType(mimeType)
    codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
    val inputSurface = codec.createInputSurface()
    codec.start()

    val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    var trackIndex = -1
    var muxerStarted = false

    val bufferInfo = MediaCodec.BufferInfo()
    val placement = StudioSceneRenderer.computePaperPlacement(
      frameWidth = width.toFloat(),
      frameHeight = height.toFloat(),
      paperWidth = sourcePaperWidth,
      paperHeight = sourcePaperHeight,
      deskStyle = studioEffects.deskStyle
    )
    val paperScale = placement.paperToFrameScale
    val paperWInt = placement.width.toInt().coerceAtLeast(16)
    val paperHInt = placement.height.toInt().coerceAtLeast(16)

    // Build idle-pause-free arc-length timeline and smooth zero-phase camera path
    val timeline = ExportCameraEngine.prepareTimeline(
      rawStrokes = strokes,
      paperWidth = sourcePaperWidth,
      paperHeight = sourcePaperHeight,
      enableDeskProps = studioEffects.enableAnimatedDeskProps,
      defaultPenStyle = penStyle,
      autoMatchBrushTool = autoMatchBrushTool,
      durationPreset = reelConfig.durationPreset
    )
    val cameraTrack = ExportCameraEngine.buildCameraTrack(timeline, cameraMode)
    val baseFrames = timeline.computeBaseFrameCount()

    val hasHook = reelConfig.hookConfig.enableFinalFlashHook && !timeline.isEmpty
    val hookStyle = reelConfig.hookConfig.hookStyle
    val enableLoopEnding = reelConfig.hookConfig.enableLoopEnding
    val breakdown = ReelTimingCalculator.compute(
      baseDrawFrames = baseFrames,
      manualSpeedMultiplier = speedMultiplier,
      preset = reelConfig.durationPreset,
      enableFinalFlashHook = hasHook,
      hookStyle = hookStyle,
      enableLoopEnding = enableLoopEnding
    )
    val hookFrames = breakdown.hookFrames
    val drawFrames = breakdown.drawFrames
    val holdFrames = breakdown.holdFrames
    val loopFrames = breakdown.loopFrames
    val totalFrames = breakdown.totalFrames

    // Build time-aligned tool segments for realistic tool-specific ASMR sound switching
    val activeStartSec = hookFrames / frameRate.toFloat()
    val drawDurSec = drawFrames / frameRate.toFloat()
    val toolSegments = timeline.strokes.map { ps ->
      val sFrac = (ps.startWeight / timeline.totalWeight).coerceIn(0f, 1f)
      val eFrac = (ps.endWeight / timeline.totalWeight).coerceIn(0f, 1f)
      val grade = PencilPalette.getGrade(ps.stroke.pencilGrade)
      val toolType = if (ps.stroke.isEraser) DrawingToolType.ERASER else grade.toolType
      AsmrSketchAudioGenerator.ToolAsmrSegment(
        startSec = activeStartSec + sFrac * drawDurSec,
        endSec = activeStartSec + eFrac * drawDurSec,
        toolType = toolType
      )
    }

    val frameBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val frameCanvas = Canvas(frameBitmap)
    val scaledBgBitmap = bgBitmap?.let { Bitmap.createScaledBitmap(it, paperWInt, paperHInt, true) }

    // Pre-render the real photorealistic studio desk + layered paper shadow once
    StudioSceneRenderer.ensureDeskAssetsLoaded(context)
    val baseDeskBitmap = if (studioEffects.deskStyle != StudioDeskStyle.NONE) {
      Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bmp ->
        val deskCanvas = Canvas(bmp)
        StudioSceneRenderer.drawDeskAndPaperShadowToCanvas(
          deskCanvas,
          width.toFloat(),
          height.toFloat(),
          placement,
          studioEffects.deskStyle
        )
      }
    } else null

    // Pre-render the clean textured paper sheet once
    val basePaperBitmap = Bitmap.createBitmap(paperWInt, paperHInt, Bitmap.Config.ARGB_8888)
    val basePaperCanvas = Canvas(basePaperBitmap)
    basePaperCanvas.drawColor(bgColor)
    renderPaperTextureToCanvas(basePaperCanvas, paperWInt, paperHInt, paperTexture)
    scaledBgBitmap?.let { basePaperCanvas.drawBitmap(it, 0f, 0f, null) }

    // Pre-render the finished artwork sheet once (reused for hooks + final showcase)
    val finalAdjustment = timelineEvents
      .filter { it.type == TimelineLayerEventType.LAYER_ADJUSTMENT }
      .lastOrNull()?.adjustment
    val finishedPaperBitmap = Bitmap.createBitmap(paperWInt, paperHInt, Bitmap.Config.ARGB_8888)
    val finishedPaperCanvas = Canvas(finishedPaperBitmap)
    finishedPaperCanvas.drawBitmap(basePaperBitmap, 0f, 0f, null)
    renderStrokesToCanvas(
      finishedPaperCanvas,
      timeline.strokes.map { it.stroke },
      paperScale,
      timeline.strokes.size,
      1.0f,
      paperTexture,
      eraseAsClear = false,
      eraserColor = bgColor
    )
    val finalAdjBmp = if (finalAdjustment != null && !finalAdjustment.isIdentity) {
      LayerAdjustmentEngine.applyAdjustmentsToBitmap(finishedPaperBitmap, finalAdjustment)
    } else null
    if (finalAdjBmp != null && finalAdjBmp !== finishedPaperBitmap) {
      finishedPaperCanvas.drawColor(android.graphics.Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR)
      finishedPaperCanvas.drawBitmap(finalAdjBmp, 0f, 0f, null)
      finalAdjBmp.recycle()
    }
    // Normalized adjustment event schedule for smooth ~0.4s replay transitions
    val adjEventSchedule: List<Pair<Float, TimelineLayerEvent>> = rememberAdjEventSchedule(
      timelineEvents = timelineEvents,
      minTs = timeline.strokes.firstOrNull()?.stroke?.startTimeMs ?: 0L,
      maxTs = maxOf(
        timeline.strokes.lastOrNull()?.stroke?.startTimeMs ?: 0L,
        timelineEvents.maxOfOrNull { it.timestampMs } ?: 0L
      )
    )

    // Pre-blur finished artwork once when QUESTION hook is active
    val blurredPaperBitmap: Bitmap? = if (hasHook && hookStyle == HookStyle.QUESTION) {
      ReelsOverlayRenderer.createSoftBlurredBitmap(finishedPaperBitmap)
    } else null

    // Captured frames for seamless loop crossfade (never black)
    var firstHookFrameBitmap: Bitmap? = null
    var lastHoldFrameBitmap: Bitmap? = null

    // Pre-load downsampled Reference Photo PiP once
    val pipBitmap = if (reelConfig.pipConfig.enabled && !reelConfig.pipConfig.imageUriString.isNullOrBlank()) {
      ReelsOverlayRenderer.loadDownsampledBitmap(context, reelConfig.pipConfig.imageUriString, maxDim = 480)
    } else null

    val paperClipPath = Path().apply {
      addRoundRect(
        RectF(0f, 0f, placement.width, placement.height),
        placement.cornerRadius,
        placement.cornerRadius,
        Path.Direction.CW
      )
    }

    val deskFillColor = when (studioEffects.deskStyle) {
      StudioDeskStyle.DARK_STUDIO -> android.graphics.Color.rgb(20, 24, 32)
      StudioDeskStyle.WARM_WOOD -> android.graphics.Color.rgb(79, 53, 33)
      StudioDeskStyle.NONE -> bgColor
    }

    val holdZoomPivotX = placement.left + timeline.contentCenterX * paperScale
    val holdZoomPivotY = placement.top + timeline.contentCenterY * paperScale
    val paperBlendPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val enableHoldZoom = reelConfig.finalHoldMotion == FinalHoldMotionStyle.CINEMATIC_ZOOM_IN

    // Auto-save crisp Reels Cover Thumbnail with desk, lighting, optional title badge & watermark
    if (reelConfig.saveCoverThumbnail) {
      val coverBmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
      val coverCanvas = Canvas(coverBmp)
      coverCanvas.drawColor(deskFillColor)
      baseDeskBitmap?.let { coverCanvas.drawBitmap(it, 0f, 0f, null) }
      coverCanvas.save()
      coverCanvas.translate(placement.left, placement.top)
      if (placement.cornerRadius > 0.5f) coverCanvas.clipPath(paperClipPath)
      else coverCanvas.clipRect(0f, 0f, placement.width, placement.height)
      coverCanvas.drawBitmap(finishedPaperBitmap, 0f, 0f, null)
      coverCanvas.restore()
      StudioSceneRenderer.drawPaperBorderToCanvas(coverCanvas, placement, studioEffects.deskStyle)
      if (studioEffects.enableStudioLighting) {
        StudioSceneRenderer.drawStudioLightingAndVignetteToCanvas(coverCanvas, width.toFloat(), height.toFloat())
      }
      if (reelConfig.thumbnailTextConfig.enabled && reelConfig.thumbnailTextConfig.text.isNotBlank()) {
        ReelsOverlayRenderer.drawThumbnailTextOverlayToCanvas(
          context = context,
          canvas = coverCanvas,
          frameW = width,
          frameH = height,
          config = reelConfig.thumbnailTextConfig
        )
      } else if (reelConfig.hookConfig.enableTitleOverlay && reelConfig.hookConfig.titleText.isNotBlank()) {
        ReelsOverlayRenderer.drawTitleHookOverlayToCanvas(
          context = context,
          canvas = coverCanvas,
          frameW = width,
          frameH = height,
          config = reelConfig.hookConfig,
          drawElapsedSec = 0.8f
        )
      }
      if (watermarkConfig.enabled && watermarkConfig.text.isNotBlank()) {
        drawWatermarkToCanvas(coverCanvas, width, height, watermarkConfig)
      }
      val baseName = outputFile.nameWithoutExtension.removeSuffix("_temp_raw")
      saveBitmapToGallery(context, coverBmp, "${baseName}_Cover.png")
      coverBmp.recycle()
    }

    // Collect one exact StrokeAudioFrame per drawing frame for true stroke-synced ASMR
    val strokeFrames = ArrayList<AsmrSketchAudioGenerator.StrokeAudioFrame>(drawFrames)
    var prevAudioStrokeIdx = -1

    var encodedFrameCounter = 0L
    val frameDurationUs = 1_000_000L / frameRate.toLong()
    val progressStep = (totalFrames / 24).coerceAtLeast(10)

    try {
      for (frameIndex in 0 until totalFrames) {
        kotlinx.coroutines.currentCoroutineContext().ensureActive()
        if (frameIndex % progressStep == 0) {
          val frac = 0.08f + (frameIndex.toFloat() / totalFrames.toFloat()) * 0.74f
          val statusLabel = when {
            frameIndex < hookFrames -> "ওপেনিং হুক তৈরি হচ্ছে..."
            frameIndex < hookFrames + drawFrames -> "ফ্রেম তৈরি হচ্ছে... ${(frameIndex * 100 / totalFrames)}%"
            else -> "ফাইনাল সিনেমাটিক রিভিল তৈরি হচ্ছে..."
          }
          if (reportOnMainThread) {
            withContext(Dispatchers.Main) { onProgress(statusLabel, frac) }
          } else {
            onProgress(statusLabel, frac)
          }
        }

        frameCanvas.drawColor(deskFillColor)

        when {
          // =========================================================
          // PHASE 1: OPENING HOOK (FINAL_FLASH / QUESTION / BEFORE_AFTER)
          // =========================================================
          frameIndex < hookFrames -> {
            val hookFrac = frameIndex.toFloat() / hookFrames.coerceAtLeast(1).toFloat()
            when (hookStyle) {
              HookStyle.FINAL_FLASH -> {
                val (artAlpha, hookZoom, flashAlpha) = ReelsOverlayRenderer.hookFlashState(hookFrac)
                frameCanvas.save()
                if (hookZoom > 1.001f) {
                  frameCanvas.translate(width / 2f, height / 2f)
                  frameCanvas.scale(hookZoom, hookZoom)
                  frameCanvas.translate(-width / 2f, -height / 2f)
                }
                baseDeskBitmap?.let { frameCanvas.drawBitmap(it, 0f, 0f, null) }

                frameCanvas.save()
                frameCanvas.translate(placement.left, placement.top)
                if (placement.cornerRadius > 0.5f) frameCanvas.clipPath(paperClipPath)
                else frameCanvas.clipRect(0f, 0f, placement.width, placement.height)

                frameCanvas.drawBitmap(basePaperBitmap, 0f, 0f, null)
                paperBlendPaint.alpha = (artAlpha * 255).toInt().coerceIn(0, 255)
                frameCanvas.drawBitmap(finishedPaperBitmap, 0f, 0f, paperBlendPaint)
                frameCanvas.restore()

                StudioSceneRenderer.drawPaperBorderToCanvas(frameCanvas, placement, studioEffects.deskStyle)
                frameCanvas.restore()

                if (studioEffects.enableStudioLighting) {
                  StudioSceneRenderer.drawStudioLightingAndVignetteToCanvas(frameCanvas, width.toFloat(), height.toFloat())
                }
                ReelsOverlayRenderer.drawFlashOverlayToCanvas(frameCanvas, width, height, flashAlpha)
              }
              HookStyle.QUESTION -> {
                val (dimAlpha, textAlpha, blankReveal) = ReelsOverlayRenderer.hookQuestionState(hookFrac)
                baseDeskBitmap?.let { frameCanvas.drawBitmap(it, 0f, 0f, null) }

                frameCanvas.save()
                frameCanvas.translate(placement.left, placement.top)
                if (placement.cornerRadius > 0.5f) frameCanvas.clipPath(paperClipPath)
                else frameCanvas.clipRect(0f, 0f, placement.width, placement.height)

                frameCanvas.drawBitmap(basePaperBitmap, 0f, 0f, null)
                paperBlendPaint.alpha = ((1f - blankReveal) * 255).toInt().coerceIn(0, 255)
                val qArt = blurredPaperBitmap ?: finishedPaperBitmap
                frameCanvas.drawBitmap(qArt, 0f, 0f, paperBlendPaint)
                frameCanvas.restore()

                StudioSceneRenderer.drawPaperBorderToCanvas(frameCanvas, placement, studioEffects.deskStyle)
                if (studioEffects.enableStudioLighting) {
                  StudioSceneRenderer.drawStudioLightingAndVignetteToCanvas(frameCanvas, width.toFloat(), height.toFloat())
                }
                if (dimAlpha > 0.01f) {
                  val dimPaint = Paint().apply {
                    color = android.graphics.Color.argb((dimAlpha * 255).toInt().coerceIn(0, 200), 10, 14, 10)
                  }
                  frameCanvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), dimPaint)
                }
                ReelsOverlayRenderer.drawQuestionHookToCanvas(
                  context = context,
                  canvas = frameCanvas,
                  frameW = width,
                  frameH = height,
                  questionText = reelConfig.hookConfig.questionText,
                  textAlpha = textAlpha,
                  fontStyle = reelConfig.hookConfig.titleFont
                )
              }
              HookStyle.BEFORE_AFTER -> {
                val (splitFrac, labelAlpha, fadeToBlank) = ReelsOverlayRenderer.hookBeforeAfterState(hookFrac)
                val dividerX = width * splitFrac
                baseDeskBitmap?.let { frameCanvas.drawBitmap(it, 0f, 0f, null) }

                frameCanvas.save()
                frameCanvas.translate(placement.left, placement.top)
                if (placement.cornerRadius > 0.5f) frameCanvas.clipPath(paperClipPath)
                else frameCanvas.clipRect(0f, 0f, placement.width, placement.height)

                // Left = blank paper ("আগে"), Right = finished artwork ("পরে")
                frameCanvas.drawBitmap(basePaperBitmap, 0f, 0f, null)
                val rightClipLeft = (dividerX - placement.left).coerceIn(0f, placement.width)
                val artAlpha = (1f - fadeToBlank).coerceIn(0f, 1f)
                if (rightClipLeft < placement.width && artAlpha > 0.01f) {
                  frameCanvas.save()
                  frameCanvas.clipRect(rightClipLeft, 0f, placement.width, placement.height)
                  paperBlendPaint.alpha = (artAlpha * 255).toInt().coerceIn(0, 255)
                  frameCanvas.drawBitmap(finishedPaperBitmap, 0f, 0f, paperBlendPaint)
                  frameCanvas.restore()
                }
                frameCanvas.restore()

                StudioSceneRenderer.drawPaperBorderToCanvas(frameCanvas, placement, studioEffects.deskStyle)
                if (studioEffects.enableStudioLighting) {
                  StudioSceneRenderer.drawStudioLightingAndVignetteToCanvas(frameCanvas, width.toFloat(), height.toFloat())
                }
                ReelsOverlayRenderer.drawBeforeAfterDividerAndLabelsToCanvas(
                  context = context,
                  canvas = frameCanvas,
                  frameW = width,
                  frameH = height,
                  dividerX = dividerX,
                  labelAlpha = labelAlpha
                )
              }
            }
          }

          // =========================================================
          // PHASE 2: ACTIVE DRAWING (SMART ZOOM, WET SHEEN, PEN, PiP, 2s TITLE)
          // =========================================================
          frameIndex < hookFrames + drawFrames -> {
            val drawIdx = frameIndex - hookFrames
            val linearDrawProgress = drawIdx.toFloat() / drawFrames.toFloat()
            val drawProgress = ReelTimingCalculator.applySpeedRamp(linearDrawProgress, reelConfig.enableSpeedRamp)
            val drawElapsedSec = drawIdx / frameRate.toFloat()
            val sample = timeline.sampleAt(drawProgress)
            val cam = ExportCameraEngine.sampleCamera(cameraTrack, drawProgress, false, sourcePaperWidth, sourcePaperHeight)
            val propState = sample.deskProp
            val zoomOutF = if (studioEffects.enableAnimatedDeskProps) propState.zoomOutFactor else 0f
            val effectiveZoom = DeskPropsEngine.computeZoomWithProps(cam.zoom, zoomOutF, zoomOutScale = 0.60f)

            // Record exact stroke touch-down, velocity, pressure, tool type & desk cue for frame-locked ASMR
            val isStart = sample.isPenTouching && sample.activeStrokeIndex >= 0 && sample.activeStrokeIndex != prevAudioStrokeIdx
            strokeFrames.add(
              AsmrSketchAudioGenerator.StrokeAudioFrame(
                isTouching = sample.isPenTouching,
                speedNorm = sample.penSpeedNorm,
                pressure = sample.penPressure,
                toolType = sample.activeToolType,
                isStrokeStart = isStart,
                deskCue = if (studioEffects.enableAnimatedDeskProps) propState.audioCue else DeskAudioCue.NONE
              )
            )
            if (sample.isPenTouching && sample.activeStrokeIndex >= 0) {
              prevAudioStrokeIdx = sample.activeStrokeIndex
            } else if (!sample.isPenTouching) {
              prevAudioStrokeIdx = -1
            }

            // Full-bleed seamless desk surface drawn BEFORE camera scale so zoom-out has zero seams
            if (zoomOutF > 0.01f) {
              StudioSceneRenderer.drawFullBleedDeskSurfaceToCanvas(
                frameCanvas, width.toFloat(), height.toFloat(), studioEffects.deskStyle
              )
            }

            frameCanvas.save()
            val useCamTransform = kotlin.math.abs(effectiveZoom - 1.0f) > 0.001f
            if (useCamTransform) {
              val targetPaperCx = cam.centerX + (sourcePaperWidth / 2f - cam.centerX) * zoomOutF
              val targetPaperCy = cam.centerY + (sourcePaperHeight / 2f - cam.centerY) * zoomOutF
              val camCenterX = placement.left + targetPaperCx * paperScale
              val camCenterY = placement.top + targetPaperCy * paperScale
              frameCanvas.translate(width / 2f, height / 2f)
              frameCanvas.scale(effectiveZoom, effectiveZoom)
              frameCanvas.translate(-camCenterX, -camCenterY)
            }

            val (parX, parY) = StudioSceneRenderer.computePaperParallax(
              cam.centerX, cam.centerY, sourcePaperWidth, sourcePaperHeight,
              studioEffects.enablePaperParallax && zoomOutF < 0.15f
            )
            val parPlacement = placement.copy(
              left = placement.left + parX * paperScale,
              top = placement.top + parY * paperScale
            )

            if (zoomOutF > 0.01f) {
              StudioSceneRenderer.drawPaperShadowOnlyToCanvas(
                frameCanvas, width.toFloat(), height.toFloat(), parPlacement, studioEffects.deskStyle
              )
            } else {
              baseDeskBitmap?.let { frameCanvas.drawBitmap(it, 0f, 0f, null) }
            }

            if (studioEffects.enableAnimatedDeskProps && zoomOutF > 0.02f) {
              timeline.deskPropInventory?.let { inv ->
                StudioDeskPropsRenderer.drawPropsToCanvas(
                  canvas = frameCanvas,
                  inventory = inv,
                  placement = parPlacement,
                  deskStyle = studioEffects.deskStyle,
                  propState = propState,
                  alpha = (zoomOutF * 1.15f).coerceIn(0f, 1f),
                  context = context
                )
              }
            }

            frameCanvas.save()
            frameCanvas.translate(parPlacement.left, parPlacement.top)
            if (placement.cornerRadius > 0.5f) frameCanvas.clipPath(paperClipPath)
            else frameCanvas.clipRect(0f, 0f, placement.width, placement.height)

            frameCanvas.drawBitmap(basePaperBitmap, 0f, 0f, null)

            val currentFrameStrokes = ArrayList<PencilStroke>(sample.completedStrokes.size + 1)
            currentFrameStrokes.addAll(sample.completedStrokes)
            sample.activePartialStroke?.let { currentFrameStrokes.add(it) }
            val activeAdjParams = computeAnimatedAdjustmentAt(adjEventSchedule, drawProgress, drawDurSec)
            val adjPaint = if (activeAdjParams != null && activeAdjParams.hasColorFilter) {
              Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = android.graphics.ColorMatrixColorFilter(
                  LayerAdjustmentEngine.buildColorMatrix(activeAdjParams)
                )
              }
            } else null
            if (adjPaint != null) {
              frameCanvas.saveLayer(0f, 0f, placement.width, placement.height, adjPaint)
            }
            renderStrokesToCanvas(
              frameCanvas,
              currentFrameStrokes,
              paperScale,
              currentFrameStrokes.size,
              1.0f,
              paperTexture,
              eraseAsClear = false,
              eraserColor = bgColor,
              lastStrokeReveal = if (sample.activePartialStroke != null) sample.activeStrokeReveal else 1.0f
            )
            if (adjPaint != null) {
              frameCanvas.restore()
            }

            if (studioEffects.enableWetInkSheen) {
              StudioSceneRenderer.drawWetInkSheenToCanvas(
                canvas = frameCanvas,
                freshStrokes = sample.freshWetStrokes,
                scale = paperScale
              )
            }
            frameCanvas.restore()

            StudioSceneRenderer.drawPaperBorderToCanvas(frameCanvas, parPlacement, studioEffects.deskStyle)

            if (includePenAnimation && !timeline.isEmpty) {
              sample.penTip?.let { tip ->
                val penTipX = parPlacement.left + tip.x * paperScale
                val penTipY = parPlacement.top + tip.y * paperScale
                val adjustedPenScale = (paperScale * 1.35f * penScale) / effectiveZoom.coerceIn(0.85f, 1.35f)
                val liftScale = 1f + propState.penLiftFactor * 0.14f
                if (studioEffects.enableDynamicHandShadow) {
                  StudioSceneRenderer.drawDynamicHandShadowToCanvas(
                    canvas = frameCanvas,
                    tipX = penTipX + propState.penLiftFactor * 12f * paperScale,
                    tipY = penTipY + propState.penLiftFactor * 16f * paperScale,
                    scale = adjustedPenScale * liftScale,
                    isTouching = sample.isPenTouching && !propState.isTransitioning,
                    speedNorm = sample.penSpeedNorm
                  )
                }
                propState.dipTintColorArgb?.let { dipArgb ->
                  if (propState.isTransitioning) {
                    StudioDeskPropsRenderer.drawDipTipTintToCanvas(frameCanvas, penTipX, penTipY, dipArgb, adjustedPenScale * 14f)
                  }
                }
                val activeGradeCode = (sample.activePartialStroke ?: sample.completedStrokes.lastOrNull())?.pencilGrade
                val fallbackStyle = if (autoMatchBrushTool && activeGradeCode != null) {
                  PenStyle.fromDrawingTool(com.example.model.PencilPalette.getGrade(activeGradeCode).toolType)
                } else penStyle
                val effectivePenStyle = propState.displayPenStyle ?: fallbackStyle
                PenStylusRenderer.drawPenToCanvas(
                  canvas = frameCanvas,
                  tipX = penTipX,
                  tipY = penTipY,
                  scale = adjustedPenScale * liftScale,
                  angleDegrees = penAngle,
                  penStyle = effectivePenStyle,
                  isTouching = sample.isPenTouching,
                  speedNorm = sample.penSpeedNorm,
                  tiltOffsetDeg = sample.penTiltDeltaDeg
                )
              }
            }
            frameCanvas.restore()
            StudioSceneRenderer.drawZoomOutDepthFocusToCanvas(frameCanvas, width.toFloat(), height.toFloat(), zoomOutF)

            if (studioEffects.enableStudioLighting) {
              StudioSceneRenderer.drawStudioLightingAndVignetteToCanvas(frameCanvas, width.toFloat(), height.toFloat())
            }

            // Corner Reference Photo PiP
            ReelsOverlayRenderer.drawReferencePipToCanvas(
              canvas = frameCanvas,
              frameW = width,
              frameH = height,
              pipBitmap = pipBitmap,
              config = reelConfig.pipConfig,
              alphaMultiplier = 1.0f
            )

            // First 2 seconds animated Hook Title Overlay
            ReelsOverlayRenderer.drawTitleHookOverlayToCanvas(
              context = context,
              canvas = frameCanvas,
              frameW = width,
              frameH = height,
              config = reelConfig.hookConfig,
              drawElapsedSec = drawElapsedSec
            )

            if (watermarkConfig.enabled && watermarkConfig.text.isNotBlank()) {
              drawWatermarkToCanvas(frameCanvas, width, height, watermarkConfig)
            }
          }

          // =========================================================
          // PHASE 3: FINAL SHOWCASE HOLD (KEN BURNS ZOOM + OUTRO CARD)
          // =========================================================
          frameIndex < hookFrames + drawFrames + holdFrames -> {
            val holdIdx = frameIndex - (hookFrames + drawFrames)
            val holdFrac = holdIdx.toFloat() / holdFrames.coerceAtLeast(1).toFloat()
            val holdElapsedSec = holdIdx / frameRate.toFloat()
            val holdZoom = ReelsOverlayRenderer.finalHoldKenBurnsZoom(holdFrac, enableHoldZoom)

            frameCanvas.save()
            if (holdZoom > 1.001f) {
              val blend = ReelsOverlayRenderer.smoothStep(holdFrac)
              val targetX = (width / 2f) * (1f - blend * 0.45f) + holdZoomPivotX * (blend * 0.45f)
              val targetY = (height / 2f) * (1f - blend * 0.45f) + holdZoomPivotY * (blend * 0.45f)
              frameCanvas.translate(width / 2f, height / 2f)
              frameCanvas.scale(holdZoom, holdZoom)
              frameCanvas.translate(-targetX, -targetY)
            }

            baseDeskBitmap?.let { frameCanvas.drawBitmap(it, 0f, 0f, null) }

            frameCanvas.save()
            frameCanvas.translate(placement.left, placement.top)
            if (placement.cornerRadius > 0.5f) frameCanvas.clipPath(paperClipPath)
            else frameCanvas.clipRect(0f, 0f, placement.width, placement.height)
            frameCanvas.drawBitmap(finishedPaperBitmap, 0f, 0f, null)

            val sweepProg = ReelsOverlayRenderer.lightSweepProgress(holdElapsedSec, reelConfig.enableLightSweepReveal)
            if (sweepProg >= 0f) {
              ReelsOverlayRenderer.drawLightSweepToCanvas(frameCanvas, placement.width, placement.height, sweepProg)
            }
            frameCanvas.restore()

            StudioSceneRenderer.drawPaperBorderToCanvas(frameCanvas, placement, studioEffects.deskStyle)
            frameCanvas.restore()

            if (studioEffects.enableStudioLighting) {
              StudioSceneRenderer.drawStudioLightingAndVignetteToCanvas(frameCanvas, width.toFloat(), height.toFloat())
            }

            val pipFade = (1f - ReelsOverlayRenderer.smoothStep((holdElapsedSec / 0.8f).coerceIn(0f, 1f)))
            if (pipFade > 0.02f) {
              ReelsOverlayRenderer.drawReferencePipToCanvas(
                canvas = frameCanvas,
                frameW = width,
                frameH = height,
                pipBitmap = pipBitmap,
                config = reelConfig.pipConfig,
                alphaMultiplier = pipFade
              )
            }

            if (watermarkConfig.enabled && watermarkConfig.text.isNotBlank()) {
              drawWatermarkToCanvas(frameCanvas, width, height, watermarkConfig)
            }

            ReelsOverlayRenderer.drawOutroFollowCardToCanvas(
              context = context,
              canvas = frameCanvas,
              frameW = width,
              frameH = height,
              config = reelConfig.outroConfig,
              holdElapsedSec = holdElapsedSec
            )
          }

          // =========================================================
          // PHASE 4: SEAMLESS LOOP ENDING (~0.8s CROSSFADE TO EXACT FIRST FRAME)
          // =========================================================
          else -> {
            val loopIdx = frameIndex - (hookFrames + drawFrames + holdFrames)
            val loopFrac = loopIdx.toFloat() / loopFrames.coerceAtLeast(1).toFloat()
            val (crossAlpha, loopZoom) = ReelsOverlayRenderer.loopTransitionState(loopFrac)

            val fromBmp = lastHoldFrameBitmap
            val toBmp = firstHookFrameBitmap
            if (fromBmp != null) {
              frameCanvas.drawBitmap(fromBmp, 0f, 0f, null)
            } else {
              // Fallback: never emit a black frame
              baseDeskBitmap?.let { frameCanvas.drawBitmap(it, 0f, 0f, null) }
              frameCanvas.save()
              frameCanvas.translate(placement.left, placement.top)
              if (placement.cornerRadius > 0.5f) frameCanvas.clipPath(paperClipPath)
              else frameCanvas.clipRect(0f, 0f, placement.width, placement.height)
              frameCanvas.drawBitmap(finishedPaperBitmap, 0f, 0f, null)
              frameCanvas.restore()
            }
            if (toBmp != null) {
              frameCanvas.save()
              if (loopZoom > 1.001f) {
                frameCanvas.translate(width / 2f, height / 2f)
                frameCanvas.scale(loopZoom, loopZoom)
                frameCanvas.translate(-width / 2f, -height / 2f)
              }
              paperBlendPaint.alpha = (crossAlpha * 255).toInt().coerceIn(0, 255)
              frameCanvas.drawBitmap(toBmp, 0f, 0f, paperBlendPaint)
              frameCanvas.restore()
            }
          }
        }

        // Capture exact first frame and final hold frame for zero-black-frame seamless loop blending
        if (enableLoopEnding) {
          if (frameIndex == 0 && firstHookFrameBitmap == null) {
            firstHookFrameBitmap = frameBitmap.copy(Bitmap.Config.ARGB_8888, false)
          }
          if (frameIndex == hookFrames + drawFrames + holdFrames - 1 && lastHoldFrameBitmap == null) {
            lastHoldFrameBitmap = frameBitmap.copy(Bitmap.Config.ARGB_8888, false)
          }
        }

        val surfaceCanvas = inputSurface.lockHardwareCanvas()
        surfaceCanvas.drawBitmap(frameBitmap, 0f, 0f, colorGradePaint)
        inputSurface.unlockCanvasAndPost(surfaceCanvas)

        while (true) {
          val outputIndex = codec.dequeueOutputBuffer(bufferInfo, 10_000)
          if (outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
            break
          } else if (outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
            trackIndex = muxer.addTrack(codec.outputFormat)
            muxer.start()
            muxerStarted = true
          } else if (outputIndex >= 0) {
            val encodedData = codec.getOutputBuffer(outputIndex)
            if (encodedData != null && muxerStarted && bufferInfo.size > 0 &&
              (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
            ) {
              bufferInfo.presentationTimeUs = encodedFrameCounter * frameDurationUs
              encodedFrameCounter++
              muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
            }
            codec.releaseOutputBuffer(outputIndex, false)
          }
        }
      }

      codec.signalEndOfInputStream()

      // Drain all pending frames from the video encoder
      var eosReached = false
      var drainTries = 0
      while (!eosReached && drainTries < 60) {
        val outputIndex = codec.dequeueOutputBuffer(bufferInfo, 10_000)
        if (outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
          drainTries++
          continue
        } else if (outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
          if (!muxerStarted) {
            trackIndex = muxer.addTrack(codec.outputFormat)
            muxer.start()
            muxerStarted = true
          }
        } else if (outputIndex >= 0) {
          val encodedData = codec.getOutputBuffer(outputIndex)
          if (encodedData != null && muxerStarted && bufferInfo.size > 0 &&
            (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
          ) {
            bufferInfo.presentationTimeUs = encodedFrameCounter * frameDurationUs
            encodedFrameCounter++
            muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
          }
          if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
            eosReached = true
          }
          codec.releaseOutputBuffer(outputIndex, false)
        }
      }
    } finally {
      try { codec.stop(); codec.release() } catch (_: Exception) {}
      try {
        if (muxerStarted) muxer.stop()
        muxer.release()
      } catch (_: Exception) {}
      try { firstHookFrameBitmap?.recycle() } catch (_: Exception) {}
      try { lastHoldFrameBitmap?.recycle() } catch (_: Exception) {}
      try { if (blurredPaperBitmap !== finishedPaperBitmap) blurredPaperBitmap?.recycle() } catch (_: Exception) {}
      try { pipBitmap?.recycle() } catch (_: Exception) {}
      try { finishedPaperBitmap.recycle() } catch (_: Exception) {}
      try { basePaperBitmap.recycle() } catch (_: Exception) {}
      try { baseDeskBitmap?.recycle() } catch (_: Exception) {}
      try { frameBitmap.recycle() } catch (_: Exception) {}
    }

    return EncodedVideoInfo(
      hookFrames = hookFrames,
      drawFrames = drawFrames,
      totalFrames = totalFrames,
      toolSegments = toolSegments,
      strokeFrames = strokeFrames
    )
  }

  /**
   * Renders the artist signature / watermark stamp onto exported video frames.
   */
  internal fun drawWatermarkToCanvas(
    canvas: Canvas,
    width: Int,
    height: Int,
    config: WatermarkConfig
  ) {
    if (!config.enabled || config.text.isBlank()) return

    val text = config.text.trim()
    val displayText = "✍️ $text"
    val textSize = (width * 0.032f).coerceIn(24f, 44f)

    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.WHITE
      this.textSize = textSize
      typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
      alpha = (config.opacity.coerceIn(0.2f, 1f) * 255).toInt()
    }

    val textWidth = textPaint.measureText(displayText)
    val textHeight = textSize
    val padH = textSize * 0.7f
    val padV = textSize * 0.45f

    val badgeWidth = textWidth + padH * 2
    val badgeHeight = textHeight + padV * 2
    val margin = width * 0.04f

    val (badgeLeft, badgeTop) = when (config.position) {
      WatermarkPosition.BOTTOM_RIGHT -> Pair(width - badgeWidth - margin, height - badgeHeight - margin)
      WatermarkPosition.BOTTOM_LEFT -> Pair(margin, height - badgeHeight - margin)
      WatermarkPosition.TOP_RIGHT -> Pair(width - badgeWidth - margin, margin)
      WatermarkPosition.TOP_LEFT -> Pair(margin, margin)
    }

    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.FILL
      color = android.graphics.Color.BLACK
      alpha = (config.opacity.coerceIn(0.2f, 1f) * 140).toInt()
    }

    val badgeRect = RectF(badgeLeft, badgeTop, badgeLeft + badgeWidth, badgeTop + badgeHeight)
    val cornerRadius = badgeHeight * 0.5f
    canvas.drawRoundRect(badgeRect, cornerRadius, cornerRadius, bgPaint)

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = 1.5f
      color = android.graphics.Color.WHITE
      alpha = (config.opacity.coerceIn(0.2f, 1f) * 70).toInt()
    }
    canvas.drawRoundRect(badgeRect, cornerRadius, cornerRadius, borderPaint)

    val textX = badgeLeft + padH
    val textY = badgeTop + padV + textHeight * 0.82f
    canvas.drawText(displayText, textX, textY, textPaint)
  }

  /**
   * Renders realistic pencil strokes with multi-pass graphite realism matching Image 2:
   * 1. Graphite soft shadow / paper bedding layer (শ্যাডো ভাব)
   * 2. Medium graphite texture body
   * 3. Sharp dense core
   * 4. Natural grain tooth speckles
   */
  fun renderStrokesToCanvas(
    canvas: Canvas,
    strokes: List<PencilStroke>,
    scale: Float,
    count: Int,
    layerAlpha: Float = 1.0f,
    paperTexture: com.example.model.PaperTextureType = com.example.model.PaperTextureType.COLD_PRESS,
    eraseAsClear: Boolean = false,
    eraserColor: Int = android.graphics.Color.WHITE,
    lastStrokeReveal: Float = 1.0f
  ) {
    val strokesToDraw = strokes.take(count)
    val lastIdx = strokesToDraw.lastIndex
    for ((idx, stroke) in strokesToDraw.withIndex()) {
      val rev = if (idx == lastIdx) lastStrokeReveal else 1.0f
      RealisticPencilEngine.drawStroke(
        canvas = canvas,
        stroke = stroke,
        scale = scale,
        layerAlpha = layerAlpha,
        paperTexture = paperTexture,
        eraseAsClear = eraseAsClear,
        eraserColor = eraserColor,
        fillReveal = rev
      )
    }
  }

  fun renderPaperTextureToCanvas(
    canvas: Canvas,
    paperWidth: Int,
    paperHeight: Int,
    textureType: com.example.model.PaperTextureType
  ) {
    val darkPitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.FILL
      color = android.graphics.Color.BLACK
    }
    val whiteCrestPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.FILL
      color = android.graphics.Color.WHITE
    }
    val fiberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
    }

    when (textureType) {
      com.example.model.PaperTextureType.COLD_PRESS -> {
        val step = 16f
        val countX = (paperWidth / step).toInt().coerceAtMost(90)
        val countY = (paperHeight / step).toInt().coerceAtMost(140)
        for (gx in 0 until countX) {
          for (gy in 0 until countY) {
            val hash = (gx * 31337 + gy * 7919 + 17)
            val ox = (hash % 11 - 5) * 1.2f
            val oy = ((hash / 11) % 11 - 5) * 1.2f
            val px = gx * step + ox
            val py = gy * step + oy
            val toothDepth = (hash % 5)
            if (toothDepth > 1) {
              darkPitPaint.alpha = (10 + toothDepth * 4).coerceIn(5, 30)
              canvas.drawCircle(px, py, 1.2f + (hash % 3) * 0.4f, darkPitPaint)
            } else if (toothDepth == 1) {
              whiteCrestPaint.alpha = 35
              canvas.drawCircle(px + 1.2f, py + 1.2f, 1.0f, whiteCrestPaint)
            }
            if (hash % 19 == 0) {
              fiberPaint.color = android.graphics.Color.argb(24, 0, 0, 0)
              fiberPaint.strokeWidth = 0.9f
              canvas.drawLine(px, py, px + 5f, py + (hash % 3 - 1) * 2f, fiberPaint)
            }
          }
        }
      }
      com.example.model.PaperTextureType.ROUGH_CHARCOAL -> {
        val step = 13f
        val countX = (paperWidth / step).toInt().coerceAtMost(100)
        val countY = (paperHeight / step).toInt().coerceAtMost(160)
        for (gx in 0 until countX) {
          for (gy in 0 until countY) {
            val hash = (gx * 65537 + gy * 1301081 + 31)
            val px = gx * step + (hash % 9 - 4) * 1.4f
            val py = gy * step + ((hash / 9) % 9 - 4) * 1.4f
            val pitType = (hash % 6)
            if (pitType in 1..3) {
              darkPitPaint.alpha = 24
              canvas.drawCircle(px, py, 0.9f + (hash % 4) * 0.45f, darkPitPaint)
            } else if (pitType == 4) {
              whiteCrestPaint.alpha = 40
              canvas.drawCircle(px + 0.8f, py + 0.8f, 1.1f, whiteCrestPaint)
            }
          }
        }
      }
      com.example.model.PaperTextureType.VINTAGE_KRAFT -> {
        val step = 18f
        val countX = (paperWidth / step).toInt().coerceAtMost(80)
        val countY = (paperHeight / step).toInt().coerceAtMost(120)
        for (gx in 0 until countX) {
          for (gy in 0 until countY) {
            val hash = (gx * 48271 + gy * 99991 + 101)
            val px = gx * step + (hash % 13 - 6) * 1.3f
            val py = gy * step + ((hash / 13) % 13 - 6) * 1.3f
            if (hash % 7 == 0) {
              fiberPaint.color = android.graphics.Color.argb(32, 92, 64, 51)
              fiberPaint.strokeWidth = 1.0f
              canvas.drawLine(px, py, px + 6f, py + 2f, fiberPaint)
            }
          }
        }
      }
      com.example.model.PaperTextureType.CANVAS_GRAIN -> {
        val weaveStep = 10f
        val countX = (paperWidth / weaveStep).toInt().coerceAtMost(120)
        val countY = (paperHeight / weaveStep).toInt().coerceAtMost(200)
        fiberPaint.color = android.graphics.Color.argb(12, 0, 0, 0)
        fiberPaint.strokeWidth = 1.2f
        for (gx in 0 until countX) {
          canvas.drawLine(gx * weaveStep, 0f, gx * weaveStep, paperHeight.toFloat(), fiberPaint)
        }
        for (gy in 0 until countY) {
          canvas.drawLine(0f, gy * weaveStep, paperWidth.toFloat(), gy * weaveStep, fiberPaint)
        }
      }
      com.example.model.PaperTextureType.TONED_TAN,
      com.example.model.PaperTextureType.TONED_GRAY -> {
        val step = 15f
        val countX = (paperWidth / step).toInt().coerceAtMost(90)
        val countY = (paperHeight / step).toInt().coerceAtMost(150)
        for (gx in 0 until countX) {
          for (gy in 0 until countY) {
            val hash = (gx * 37199 + gy * 12473 + 29)
            val px = gx * step + (hash % 9 - 4) * 1.1f
            val py = gy * step + ((hash / 9) % 9 - 4) * 1.1f
            if (hash % 4 == 0) {
              darkPitPaint.alpha = 18
              canvas.drawCircle(px, py, 0.9f, darkPitPaint)
            } else if (hash % 7 == 0) {
              whiteCrestPaint.alpha = 26
              canvas.drawCircle(px + 1f, py + 1f, 0.8f, whiteCrestPaint)
            }
          }
        }
      }
      com.example.model.PaperTextureType.DECKLE_COTTON -> {
        val step = 14f
        val countX = (paperWidth / step).toInt().coerceAtMost(96)
        val countY = (paperHeight / step).toInt().coerceAtMost(150)
        for (gx in 0 until countX) {
          for (gy in 0 until countY) {
            val hash = (gx * 52999 + gy * 15401 + 7)
            val px = gx * step + (hash % 9 - 4) * 1.2f
            val py = gy * step + ((hash / 9) % 9 - 4) * 1.2f
            if (hash % 5 in 1..2) {
              darkPitPaint.alpha = 15
              canvas.drawCircle(px, py, 1.1f, darkPitPaint)
            }
          }
        }
        // Organic torn deckle border shading around outer paper edge
        val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeWidth = 6f
          color = android.graphics.Color.argb(38, 120, 102, 82)
        }
        val path = Path()
        path.moveTo(0f, 0f)
        for (x in 0..paperWidth step 18) path.lineTo(x.toFloat(), ((x * 31) % 7).toFloat())
        for (y in 0..paperHeight step 18) path.lineTo((paperWidth - ((y * 23) % 7)).toFloat(), y.toFloat())
        for (x in paperWidth downTo 0 step 18) path.lineTo(x.toFloat(), (paperHeight - ((x * 19) % 7)).toFloat())
        for (y in paperHeight downTo 0 step 18) path.lineTo(((y * 29) % 7).toFloat(), y.toFloat())
        path.close()
        canvas.drawPath(path, edgePaint)
      }
      com.example.model.PaperTextureType.DOT_GRID -> {
        val spacing = (minOf(paperWidth, paperHeight) / 18f).coerceIn(22f, 54f)
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = android.graphics.Color.argb(95, 100, 116, 139)
        }
        var y = spacing
        while (y < paperHeight - spacing * 0.4f) {
          var x = spacing
          while (x < paperWidth - spacing * 0.4f) {
            canvas.drawCircle(x, y, (spacing * 0.045f).coerceIn(1.3f, 2.4f), dotPaint)
            x += spacing
          }
          y += spacing
        }
      }
      com.example.model.PaperTextureType.ISOMETRIC_GRID -> {
        val spacing = (minOf(paperWidth, paperHeight) / 12f).coerceIn(32f, 76f)
        val isoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = android.graphics.Color.argb(56, 100, 116, 139)
          strokeWidth = 0.9f
        }
        var x = spacing
        while (x < paperWidth) {
          canvas.drawLine(x, 0f, x, paperHeight.toFloat(), isoPaint)
          x += spacing
        }
        val slope = 0.577f // tan(30°)
        val totalSpan = paperHeight + paperWidth * slope
        var y0 = -paperWidth * slope
        while (y0 < totalSpan) {
          canvas.drawLine(0f, y0, paperWidth.toFloat(), y0 + paperWidth * slope, isoPaint)
          canvas.drawLine(0f, y0 + paperWidth * slope, paperWidth.toFloat(), y0, isoPaint)
          y0 += spacing
        }
      }
      com.example.model.PaperTextureType.SMOOTH -> {}
    }
  }

  private fun rememberAdjEventSchedule(
    timelineEvents: List<TimelineLayerEvent>,
    minTs: Long,
    maxTs: Long
  ): List<Pair<Float, TimelineLayerEvent>> {
    val adjEvents = timelineEvents
      .filter { it.type == TimelineLayerEventType.LAYER_ADJUSTMENT && it.adjustment != null }
      .sortedBy { it.timestampMs }
    if (adjEvents.isEmpty()) return emptyList()
    val span = (maxTs - minTs).coerceAtLeast(1L).toFloat()
    return adjEvents.map { ev ->
      val p = if (maxTs <= minTs) 0.92f else ((ev.timestampMs - minTs).toFloat() / span).coerceIn(0f, 1f)
      p to ev
    }
  }

  private fun computeAnimatedAdjustmentAt(
    schedule: List<Pair<Float, TimelineLayerEvent>>,
    drawProgress: Float,
    drawDurSec: Float
  ): LayerAdjustmentParams? {
    if (schedule.isEmpty()) return null
    val safeDur = drawDurSec.coerceAtLeast(0.5f)
    var active: LayerAdjustmentParams? = null
    for ((startFrac, ev) in schedule) {
      val target = ev.adjustment ?: continue
      val prev = ev.previousAdjustment ?: active ?: LayerAdjustmentParams()
      val transFrac = ((ev.durationMs / 1000f) / safeDur).coerceIn(0.01f, 0.25f)
      when {
        drawProgress < startFrac -> break
        drawProgress < startFrac + transFrac -> {
          val u = ((drawProgress - startFrac) / transFrac).coerceIn(0f, 1f)
          val eased = u * u * (3f - 2f * u)
          active = prev.lerpTo(target, eased)
          break
        }
        else -> {
          active = target
        }
      }
    }
    return active?.takeUnless { it.isIdentity }
  }
}
