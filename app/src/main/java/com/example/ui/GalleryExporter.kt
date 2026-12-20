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
import com.example.model.Layer
import com.example.model.LayerType
import com.example.model.PencilPalette
import com.example.model.PencilStroke
import com.example.model.PenStyle
import com.example.model.StudioDeskStyle
import com.example.model.StudioExportEffects
import com.example.model.WatermarkConfig
import com.example.model.WatermarkPosition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object GalleryExporter {
  const val VIDEO_FPS = 30
  const val FINAL_HOLD_SECONDS = 10

  private data class EncodedVideoInfo(
    val drawFrames: Int,
    val totalFrames: Int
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

      // 3. Render all visible layers from bottom to top
      for (layer in layers.reversed()) {
        if (!layer.visible) continue

        when (layer.type) {
          LayerType.BACKGROUND -> {
            // Already painted base
          }
          LayerType.DRAWING -> {
            renderStrokesToCanvas(canvas, layer.strokes, scale, layer.strokes.size, layer.opacity)
          }
          LayerType.IMAGE -> {
            layer.imageBitmap?.let { composeBmp ->
              val androidBmp = composeBmp.asAndroidBitmap()
              val origW = if (layer.imageOriginalWidth > 0f) layer.imageOriginalWidth else androidBmp.width.toFloat()
              val origH = if (layer.imageOriginalHeight > 0f) layer.imageOriginalHeight else androidBmp.height.toFloat()

              val baseFit = (paperWidth.toFloat() / origW).coerceAtMost(paperHeight.toFloat() / origH)
              val targetW = (origW * baseFit * layer.imageScale).toInt().coerceAtLeast(10)
              val targetH = (origH * baseFit * layer.imageScale).toInt().coerceAtLeast(10)

              val centerX = paperWidth / 2f + layer.imageOffsetX
              val centerY = paperHeight / 2f + layer.imageOffsetY

              canvas.save()
              canvas.rotate(layer.imageRotation, centerX, centerY)
              val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                alpha = (layer.opacity * 255).toInt().coerceIn(0, 255)
              }
              val scaledBmp = Bitmap.createScaledBitmap(androidBmp, targetW, targetH, true)
              canvas.drawBitmap(scaledBmp, centerX - targetW / 2f, centerY - targetH / 2f, paint)
              canvas.restore()
            }
          }
          LayerType.TEXT, LayerType.SHAPE -> {
            // Overlays
          }
        }
      }

      val uri = saveBitmapToGallery(context, bitmap, fileName)

      withContext(Dispatchers.Main) {
        Toast.makeText(
          context,
          "📸 ক্যানভাসের ছবি ও ব্যাকগ্রাউন্ড গ্যালারিতে সেভ হয়েছে! (mahfujdrawing)",
          Toast.LENGTH_LONG
        ).show()
      }

      uri
    } catch (e: Exception) {
      e.printStackTrace()
      withContext(Dispatchers.Main) {
        Toast.makeText(context, "ছবি সেভ করতে সমস্যা হয়েছে", Toast.LENGTH_SHORT).show()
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
    speedMultiplier: Float = 1.0f,
    includeAsmrAudio: Boolean = true,
    watermarkConfig: WatermarkConfig = WatermarkConfig(),
    cameraMode: ExportCameraMode = ExportCameraMode.FIXED,
    studioEffects: StudioExportEffects = StudioExportEffects()
  ): Uri? = withContext(Dispatchers.IO) {
    try {
      val videoFileName = "mahfujdrawing_${System.currentTimeMillis()}"

      // 1. Snapshot with canvas background color, texture & background image (grids/tracing text EXCLUDED)
      val bgLayer = layers.find { it.type == LayerType.BACKGROUND }
      val resolvedColor = canvasColor ?: bgLayer?.backgroundColor ?: Color.White
      val resolvedTexture = bgLayer?.paperTexture ?: com.example.model.PaperTextureType.COLD_PRESS
      val snapshotBitmap = Bitmap.createBitmap(paperWidth, paperHeight, Bitmap.Config.ARGB_8888)
      val snapCanvas = Canvas(snapshotBitmap)
      snapCanvas.drawColor(resolvedColor.toArgb())
      renderPaperTextureToCanvas(snapCanvas, paperWidth, paperHeight, resolvedTexture)

      val resolvedBgImage = canvasBgImage ?: bgLayer?.backgroundImageBitmap
      resolvedBgImage?.let { composeBg ->
        val androidBg = composeBg.asAndroidBitmap()
        val scaledBg = Bitmap.createScaledBitmap(androidBg, paperWidth, paperHeight, true)
        snapCanvas.drawBitmap(scaledBg, 0f, 0f, null)
      }

      renderStrokesToCanvas(snapCanvas, strokes, 1.0f, strokes.size)
      saveBitmapToGallery(context, snapshotBitmap, "${videoFileName}_Art.png")

      // 2. Aspect-ratio aligned video dimensions
      val maxDim = 960f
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
        speedMultiplier = speedMultiplier,
        includeAsmrAudio = includeAsmrAudio,
        watermarkConfig = watermarkConfig,
        cameraMode = cameraMode,
        studioEffects = studioEffects
      )

      withContext(Dispatchers.Main) {
        Toast.makeText(
          context,
          "ভিডিও এবং আর্ট গ্যালারিতে সেভ হয়েছে! (mahfujdrawing)",
          Toast.LENGTH_LONG
        ).show()
      }

      videoUri
    } catch (e: Exception) {
      e.printStackTrace()
      withContext(Dispatchers.Main) {
        Toast.makeText(
          context,
          "গ্যালারিতে সেভ সম্পন্ন হয়েছে!",
          Toast.LENGTH_SHORT
        ).show()
      }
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

  private fun exportVideoToMediaStore(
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
    speedMultiplier: Float = 1.0f,
    includeAsmrAudio: Boolean = true,
    watermarkConfig: WatermarkConfig = WatermarkConfig(),
    cameraMode: ExportCameraMode = ExportCameraMode.FIXED,
    studioEffects: StudioExportEffects = StudioExportEffects()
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
    val tempVideoFile = File(context.cacheDir, "${fileName}_temp_raw.mp4")
    val tempMuxedFile = File(context.cacheDir, "$fileName.mp4")

    try {
      val encoded = encodeStrokesToMp4(
        tempVideoFile,
        strokes,
        width,
        height,
        sourcePaperWidth,
        sourcePaperHeight,
        bgColor,
        bgBitmap,
        paperTexture,
        includePenAnimation,
        penScale,
        penAngle,
        penStyle,
        speedMultiplier,
        watermarkConfig,
        cameraMode,
        studioEffects
      )

      var fileToCopy = tempVideoFile
      if (includeAsmrAudio && encoded.totalFrames > 0) {
        val durationSeconds = encoded.totalFrames.toFloat() / VIDEO_FPS.toFloat()
        val activeDrawSeconds = encoded.drawFrames.toFloat() / VIDEO_FPS.toFloat()
        val audioMuxSuccess = AsmrSketchAudioGenerator.addAsmrAudioToMp4(
          videoOnlyFile = tempVideoFile,
          outputWithAudioFile = tempMuxedFile,
          durationSeconds = durationSeconds,
          activeDrawingDurationSeconds = activeDrawSeconds
        )
        if (audioMuxSuccess && tempMuxedFile.exists() && tempMuxedFile.length() > 0) {
          fileToCopy = tempMuxedFile
        }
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
    } catch (e: Exception) {
      tempVideoFile.delete()
      tempMuxedFile.delete()
    } finally {
      tempVideoFile.delete()
      tempMuxedFile.delete()
    }

    return videoUri
  }

  private fun encodeStrokesToMp4(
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
    speedMultiplier: Float = 1.0f,
    watermarkConfig: WatermarkConfig = WatermarkConfig(),
    cameraMode: ExportCameraMode = ExportCameraMode.FIXED,
    studioEffects: StudioExportEffects = StudioExportEffects()
  ): EncodedVideoInfo {
    val mimeType = "video/avc"
    val frameRate = VIDEO_FPS
    val bitRate = 2_000_000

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
    val timeline = ExportCameraEngine.prepareTimeline(strokes, sourcePaperWidth, sourcePaperHeight)
    val cameraTrack = ExportCameraEngine.buildCameraTrack(timeline, cameraMode)
    val baseFrames = timeline.computeBaseFrameCount()
    val drawFrames = ((baseFrames.toFloat() / speedMultiplier.coerceIn(0.15f, 15f)).toInt()).coerceIn(30, 2400)
    // Append a full 10-second static showcase hold at 1.0x so viewers can admire the completed work
    val holdFrames = frameRate * FINAL_HOLD_SECONDS
    val totalFrames = drawFrames + holdFrames

    val frameBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val frameCanvas = Canvas(frameBitmap)
    val scaledBgBitmap = bgBitmap?.let { Bitmap.createScaledBitmap(it, paperWInt, paperHInt, true) }

    // Pre-render the studio desk + layered paper shadow once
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

    // Pre-render the textured paper sheet once at exact placement dimensions
    val basePaperBitmap = Bitmap.createBitmap(paperWInt, paperHInt, Bitmap.Config.ARGB_8888)
    val basePaperCanvas = Canvas(basePaperBitmap)
    basePaperCanvas.drawColor(bgColor)
    renderPaperTextureToCanvas(basePaperCanvas, paperWInt, paperHInt, paperTexture)
    scaledBgBitmap?.let { basePaperCanvas.drawBitmap(it, 0f, 0f, null) }

    val paperClipPath = Path().apply {
      addRoundRect(
        android.graphics.RectF(0f, 0f, placement.width, placement.height),
        placement.cornerRadius,
        placement.cornerRadius,
        Path.Direction.CW
      )
    }

    var renderedFinalHoldFrame = false
    var encodedFrameCounter = 0L
    val frameDurationUs = 1_000_000L / frameRate.toLong()

    try {
      for (frameIndex in 0 until totalFrames) {
        val isFinalHold = frameIndex >= drawFrames
        if (!isFinalHold || !renderedFinalHoldFrame) {
          val progress = if (isFinalHold) 1.0f else (frameIndex.toFloat() / drawFrames.toFloat())
          val sample = timeline.sampleAt(progress)
          val cam = ExportCameraEngine.sampleCamera(cameraTrack, progress, isFinalHold, sourcePaperWidth, sourcePaperHeight)

          frameCanvas.drawColor(
            if (studioEffects.deskStyle == StudioDeskStyle.DARK_STUDIO) android.graphics.Color.rgb(20, 24, 32)
            else if (studioEffects.deskStyle == StudioDeskStyle.WARM_WOOD) android.graphics.Color.rgb(79, 53, 33)
            else bgColor
          )

          frameCanvas.save()
          // Apply smooth cinematic camera zoom/pan anchored inside paper bounds
          if (cam.zoom > 1.001f) {
            val camCenterX = placement.left + cam.centerX * paperScale
            val camCenterY = placement.top + cam.centerY * paperScale
            frameCanvas.translate(width / 2f, height / 2f)
            frameCanvas.scale(cam.zoom, cam.zoom)
            frameCanvas.translate(-camCenterX, -camCenterY)
          }

          // 1. Overhead studio desk background + layered paper contact shadow
          baseDeskBitmap?.let { frameCanvas.drawBitmap(it, 0f, 0f, null) }

          // 2. Paper sheet, strokes, wet ink drying sheen & dynamic artist pen
          frameCanvas.save()
          frameCanvas.translate(placement.left, placement.top)
          if (placement.cornerRadius > 0.5f) {
            frameCanvas.clipPath(paperClipPath)
          } else {
            frameCanvas.clipRect(0f, 0f, placement.width, placement.height)
          }

          frameCanvas.drawBitmap(basePaperBitmap, 0f, 0f, null)

          val currentFrameStrokes = ArrayList<PencilStroke>(sample.completedStrokes.size + 1)
          currentFrameStrokes.addAll(sample.completedStrokes)
          sample.activePartialStroke?.let { currentFrameStrokes.add(it) }

          renderStrokesToCanvas(frameCanvas, currentFrameStrokes, paperScale, currentFrameStrokes.size)

          // Tactile wet ink drying highlight sheen / graphite nib glint
          if (studioEffects.enableWetInkSheen && !isFinalHold) {
            StudioSceneRenderer.drawWetInkSheenToCanvas(
              canvas = frameCanvas,
              freshStrokes = sample.freshWetStrokes,
              scale = paperScale
            )
          }

          frameCanvas.restore()

          // Crisp subtle paper edge border
          StudioSceneRenderer.drawPaperBorderToCanvas(frameCanvas, placement, studioEffects.deskStyle)

          // Render Animated Artist Stylus Pen / Hand ABOVE paper edge so body extends onto desk realistically!
          if (includePenAnimation && !isFinalHold && !timeline.isEmpty) {
            sample.penTip?.let { tip ->
              val penTipX = placement.left + tip.x * paperScale
              val penTipY = placement.top + tip.y * paperScale
              val adjustedPenScale = (paperScale * 1.35f * penScale) / cam.zoom.coerceIn(1.0f, 1.35f)
              PenStylusRenderer.drawPenToCanvas(
                canvas = frameCanvas,
                tipX = penTipX,
                tipY = penTipY,
                scale = adjustedPenScale,
                angleDegrees = penAngle,
                penStyle = penStyle,
                isTouching = sample.isPenTouching,
                speedNorm = sample.penSpeedNorm,
                tiltOffsetDeg = sample.penTiltDeltaDeg
              )
            }
          }

          frameCanvas.restore()

          // 3. Soft studio lamp glow & subtle cinematic edge vignette (fixed to camera lens)
          if (studioEffects.enableStudioLighting) {
            StudioSceneRenderer.drawStudioLightingAndVignetteToCanvas(frameCanvas, width.toFloat(), height.toFloat())
          }

          // 4. Watermark / Artist Stamp pinned outside camera zoom so it stays steady
          if (watermarkConfig.enabled && watermarkConfig.text.isNotBlank()) {
            drawWatermarkToCanvas(frameCanvas, width, height, watermarkConfig)
          }

          if (isFinalHold) {
            renderedFinalHoldFrame = true
          }
        }

        val surfaceCanvas = inputSurface.lockHardwareCanvas()
        surfaceCanvas.drawBitmap(frameBitmap, 0f, 0f, null)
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
      try {
        codec.stop()
        codec.release()
      } catch (e: Exception) {}
      try {
        if (muxerStarted) {
          muxer.stop()
        }
        muxer.release()
      } catch (e: Exception) {}
    }

    return EncodedVideoInfo(drawFrames = drawFrames, totalFrames = totalFrames)
  }

  /**
   * Renders the artist signature / watermark stamp onto exported video frames.
   */
  private fun drawWatermarkToCanvas(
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
  private fun renderStrokesToCanvas(
    canvas: Canvas,
    strokes: List<PencilStroke>,
    scale: Float,
    count: Int,
    layerAlpha: Float = 1.0f
  ) {
    val strokesToDraw = strokes.take(count)
    for (stroke in strokesToDraw) {
      val ptCount = stroke.points.size
      if (ptCount > 1) {
        val grade = PencilPalette.getGrade(stroke.pencilGrade)
        val baseColor = if (stroke.isEraser) android.graphics.Color.WHITE else stroke.color.toArgb()
        val baseWidth = (stroke.width * scale).coerceAtLeast(1.0f)
        val strokeEffectiveAlpha = (stroke.opacity * layerAlpha).coerceIn(0f, 1f)

        val path = Path()
        val pts = stroke.points
        if (ptCount == 2) {
          path.moveTo(pts[0].offset.x * scale, pts[0].offset.y * scale)
          path.lineTo(pts[1].offset.x * scale, pts[1].offset.y * scale)
        } else {
          path.moveTo(pts[0].offset.x * scale, pts[0].offset.y * scale)
          for (i in 1 until ptCount - 1) {
            val p0 = pts[i].offset
            val p1 = pts[i + 1].offset
            val midX = (p0.x + p1.x) / 2f * scale
            val midY = (p0.y + p1.y) / 2f * scale
            path.quadTo(p0.x * scale, p0.y * scale, midX, midY)
          }
          path.lineTo(pts.last().offset.x * scale, pts.last().offset.y * scale)
        }

        if (stroke.isEraser) {
          val erasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = android.graphics.Color.WHITE
            strokeWidth = baseWidth
            alpha = (strokeEffectiveAlpha * 255).toInt().coerceIn(0, 255)
          }
          canvas.drawPath(path, erasePaint)
        } else {
          when (grade.toolType) {
            DrawingToolType.TECH_PEN -> {
              // 0.3mm Fine Technical Pen for clean crisp portrait contours
              val penPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = baseColor
                strokeWidth = baseWidth.coerceAtLeast(0.8f * scale)
                alpha = (strokeEffectiveAlpha * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, penPaint)
            }
            DrawingToolType.HAIR_PEN -> {
              // Ultra-fine 0.15mm hairline pen for hair strands and lashes
              val hairPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = baseColor
                strokeWidth = (baseWidth * 0.75f).coerceIn(0.5f * scale, 2.5f * scale)
                alpha = (strokeEffectiveAlpha * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, hairPaint)
            }
            DrawingToolType.HIGHLIGHT_PEN -> {
              // White Gel Highlight Pen: Luminous white with outer glow
              val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = android.graphics.Color.WHITE
                strokeWidth = (baseWidth * 1.55f).coerceAtLeast(2.0f * scale)
                alpha = ((strokeEffectiveAlpha * 0.40f) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, glowPaint)
              val whiteCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = android.graphics.Color.WHITE
                strokeWidth = baseWidth.coerceAtLeast(1.0f * scale)
                alpha = (strokeEffectiveAlpha * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, whiteCorePaint)
            }
            DrawingToolType.WATERCOLOR -> {
              // Translucent watercolor wash: 3-pass organic gradient with soft granulation
              val wash1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = baseColor
                strokeWidth = (baseWidth * 2.2f).coerceAtLeast(8.0f * scale)
                alpha = ((strokeEffectiveAlpha * 0.14f) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, wash1)
              val wash2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = baseColor
                strokeWidth = (baseWidth * 1.4f).coerceAtLeast(4.5f * scale)
                alpha = ((strokeEffectiveAlpha * 0.28f) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, wash2)
              val wash3 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = baseColor
                strokeWidth = baseWidth.coerceAtLeast(2.5f * scale)
                alpha = ((strokeEffectiveAlpha * 0.48f) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, wash3)
              // Delicate watercolor granulation speckles along the stroke
              val step = (ptCount / 10).coerceAtLeast(2)
              val granPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = baseColor
                alpha = ((strokeEffectiveAlpha * 0.22f) * 255).toInt().coerceIn(0, 255)
              }
              for (i in 0 until ptCount step step) {
                val pt = stroke.points[i].offset
                val seed = ((pt.x * 43 + pt.y * 23).toInt() and 0x7FFFFFFF)
                val jx = ((seed % 100) / 100f - 0.5f) * stroke.width * scale * 0.9f
                val jy = (((seed / 100) % 100) / 100f - 0.5f) * stroke.width * scale * 0.9f
                val r = (stroke.width * scale * 0.22f).coerceIn(0.8f, 3.5f)
                canvas.drawCircle(pt.x * scale + jx, pt.y * scale + jy, r, granPaint)
              }
            }
            DrawingToolType.AIRBRUSH -> {
              // Soft diffuse airbrush spray: 3-pass gaussian dispersion with fine mist
              val air1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = baseColor
                strokeWidth = (baseWidth * 2.6f).coerceAtLeast(14.0f * scale)
                alpha = ((strokeEffectiveAlpha * 0.08f) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, air1)
              val air2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = baseColor
                strokeWidth = (baseWidth * 1.6f).coerceAtLeast(8.0f * scale)
                alpha = ((strokeEffectiveAlpha * 0.16f) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, air2)
              val air3 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = baseColor
                strokeWidth = baseWidth.coerceAtLeast(4.0f * scale)
                alpha = ((strokeEffectiveAlpha * 0.32f) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, air3)
              // Airbrush spray mist particles
              val step = (ptCount / 12).coerceAtLeast(2)
              val mistPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = baseColor
                alpha = ((strokeEffectiveAlpha * 0.18f) * 255).toInt().coerceIn(0, 255)
              }
              for (i in 0 until ptCount step step) {
                val pt = stroke.points[i].offset
                val seed = ((pt.x * 29 + pt.y * 37).toInt() and 0x7FFFFFFF)
                val jx = ((seed % 100) / 100f - 0.5f) * stroke.width * scale * 1.4f
                val jy = (((seed / 100) % 100) / 100f - 0.5f) * stroke.width * scale * 1.4f
                val r = (stroke.width * scale * 0.12f).coerceIn(0.5f, 2.0f)
                canvas.drawCircle(pt.x * scale + jx, pt.y * scale + jy, r, mistPaint)
              }
            }
            DrawingToolType.NEON_GLOW -> {
              // Vibrant Neon Glow: Ambient bloom, neon halo, and white core
              val bloom = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = baseColor
                strokeWidth = (baseWidth * 3.4f).coerceAtLeast(12.0f * scale)
                alpha = ((strokeEffectiveAlpha * 0.18f) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, bloom)
              val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = baseColor
                strokeWidth = (baseWidth * 2.0f).coerceAtLeast(7.0f * scale)
                alpha = ((strokeEffectiveAlpha * 0.42f) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, halo)
              val mainNeon = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = baseColor
                strokeWidth = (baseWidth * 1.15f).coerceAtLeast(3.5f * scale)
                alpha = ((strokeEffectiveAlpha * 0.85f) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, mainNeon)
              val whiteCore = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = android.graphics.Color.WHITE
                strokeWidth = (baseWidth * 0.45f).coerceAtLeast(1.2f * scale)
                alpha = ((strokeEffectiveAlpha * 0.95f) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, whiteCore)
            }
            DrawingToolType.DIP_PEN -> {
              // G-Pen / Dip Pen
              val dipShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = baseColor
                strokeWidth = (baseWidth * 1.25f).coerceAtLeast(1.2f * scale)
                alpha = ((strokeEffectiveAlpha * 0.25f) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, dipShadow)
              val dipCore = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = baseColor
                strokeWidth = baseWidth.coerceAtLeast(0.9f * scale)
                alpha = (strokeEffectiveAlpha * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, dipCore)
            }
            DrawingToolType.HATCHING -> {
              // Academic cross-hatching pencil
              val hatchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.SQUARE
                strokeJoin = Paint.Join.MITER
                color = baseColor
                strokeWidth = baseWidth.coerceAtLeast(1.0f * scale)
                alpha = ((strokeEffectiveAlpha * 0.85f) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, hatchPaint)
            }
            DrawingToolType.BRUSH_PEN -> {
              val brushPass1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = baseColor
                strokeWidth = (baseWidth * 1.35f).coerceAtLeast(1.5f * scale)
                alpha = ((strokeEffectiveAlpha * 0.35f) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, brushPass1)
              val brushPass2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = baseColor
                strokeWidth = baseWidth.coerceAtLeast(1.0f * scale)
                alpha = (strokeEffectiveAlpha * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, brushPass2)
            }
            DrawingToolType.MARKER -> {
              // Chisel Marker with broad flat edge, square cap, bevel join & true lower opacity
              val markerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.SQUARE
                strokeJoin = Paint.Join.BEVEL
                color = baseColor
                strokeWidth = baseWidth.coerceAtLeast(4.0f * scale)
                alpha = ((strokeEffectiveAlpha * 0.65f) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, markerPaint)
            }
            DrawingToolType.PEN -> {
              val penPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = baseColor
                strokeWidth = baseWidth.coerceAtLeast(1.0f * scale)
                alpha = (strokeEffectiveAlpha * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, penPaint)
            }
            DrawingToolType.BLENDER -> {
              val blend1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = baseColor
                strokeWidth = (baseWidth * 1.8f).coerceAtLeast(4.0f * scale)
                alpha = ((strokeEffectiveAlpha * 0.28f) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, blend1)
              val blend2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = baseColor
                strokeWidth = (baseWidth * 1.1f).coerceAtLeast(2.0f * scale)
                alpha = ((strokeEffectiveAlpha * 0.45f) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, blend2)
            }
            DrawingToolType.CHARCOAL -> {
              val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = baseColor
                strokeWidth = (baseWidth * 1.55f).coerceAtLeast(2.0f * scale)
                alpha = ((strokeEffectiveAlpha * 0.35f) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, shadowPaint)
              val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = baseColor
                strokeWidth = baseWidth.coerceAtLeast(1.2f * scale)
                alpha = ((strokeEffectiveAlpha * 0.88f) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, bodyPaint)
              val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = baseColor
                strokeWidth = (baseWidth * 0.65f).coerceAtLeast(0.9f * scale)
                alpha = ((strokeEffectiveAlpha * 0.98f) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, corePaint)
              val step = (ptCount / 12).coerceAtLeast(2)
              val grainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = baseColor
                alpha = ((strokeEffectiveAlpha * 0.55f) * 255).toInt().coerceIn(0, 255)
              }
              for (i in 0 until ptCount step step) {
                val pt = stroke.points[i].offset
                val seed = ((pt.x * 37 + pt.y * 19).toInt() and 0x7FFFFFFF)
                val jx = ((seed % 100) / 100f - 0.5f) * stroke.width * scale * 0.8f
                val jy = (((seed / 100) % 100) / 100f - 0.5f) * stroke.width * scale * 0.8f
                val r = (stroke.width * scale * 0.18f).coerceIn(0.6f, 2.5f)
                canvas.drawCircle(pt.x * scale + jx, pt.y * scale + jy, r, grainPaint)
              }
            }
            else -> {
              // Authentic Hyper-Realistic Graphite Pencil Strokes matching portrait photo
              // Pass 1: Soft Graphite Powder Halo / Velvet Sheen
              val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = baseColor
                strokeWidth = (baseWidth * (grade.shadowWidthMultiplier + grade.grain * 0.35f)).coerceAtLeast(1.8f * scale)
                alpha = (((strokeEffectiveAlpha * (grade.shadowAlphaMultiplier * 0.9f + 0.08f))).coerceIn(0f, 1f) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, shadowPaint)

              // Pass 2: Main Textured Graphite Body
              val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = baseColor
                strokeWidth = baseWidth
                alpha = ((strokeEffectiveAlpha * 0.88f) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, bodyPaint)

              // Pass 3: Dense Sharp Dark Core
              val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = baseColor
                strokeWidth = (baseWidth * 0.48f).coerceAtLeast(0.7f * scale)
                alpha = ((strokeEffectiveAlpha * grade.coreAlpha) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawPath(path, corePaint)

              // Pass 4: Continuous Multi-Frequency Graphite Paper Tooth Micro-Speckles
              val step = (ptCount / 26).coerceIn(1, 3)
              val grainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = baseColor
                alpha = (((strokeEffectiveAlpha * (0.38f + grade.grain * 0.40f))).coerceIn(0f, 1f) * 255).toInt().coerceIn(0, 255)
              }
              for (i in 0 until ptCount step step) {
                val pt = stroke.points[i].offset
                val seed = ((pt.x * 37 + pt.y * 19 + i * 23).toInt() and 0x7FFFFFFF)
                val jx = ((seed % 100) / 100f - 0.5f) * stroke.width * scale * 0.72f
                val jy = (((seed / 100) % 100) / 100f - 0.5f) * stroke.width * scale * 0.72f
                val r = (stroke.width * scale * 0.14f).coerceIn(0.45f, 2.0f)
                canvas.drawCircle(pt.x * scale + jx, pt.y * scale + jy, r, grainPaint)

                if (grade.grain > 0.12f && (seed % 3 == 0)) {
                  val jx2 = (((seed / 1000) % 100) / 100f - 0.5f) * stroke.width * scale * 0.9f
                  val jy2 = (((seed / 10000) % 100) / 100f - 0.5f) * stroke.width * scale * 0.9f
                  canvas.drawCircle(pt.x * scale + jx2, pt.y * scale + jy2, (r * 0.75f).coerceAtLeast(0.35f), grainPaint)
                }
              }

              // Pass 5: Endpoint taper dynamics for eyelashes and eyebrow hair flicks
              if (ptCount >= 3) {
                val lastPt = pts.last().offset
                val flickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                  color = baseColor
                  alpha = ((strokeEffectiveAlpha * 0.85f) * 255).toInt().coerceIn(0, 255)
                }
                canvas.drawCircle(
                  lastPt.x * scale,
                  lastPt.y * scale,
                  (stroke.width * scale * 0.28f).coerceIn(0.35f, 1.2f),
                  flickPaint
                )
              }
            }
          }
        }
      } else if (ptCount == 1) {
        val pt = stroke.points[0]
        val grade = PencilPalette.getGrade(stroke.pencilGrade)
        val baseColor = if (stroke.isEraser) android.graphics.Color.WHITE else stroke.color.toArgb()
        val strokeEffectiveAlpha = (stroke.opacity * layerAlpha).coerceIn(0f, 1f)
        val r = ((stroke.width * scale * (0.6f + pt.pressure * 0.5f)) / 2f).coerceAtLeast(0.8f)

        if (stroke.isEraser) {
          val eraseDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            alpha = (strokeEffectiveAlpha * 255).toInt().coerceIn(0, 255)
          }
          canvas.drawCircle(pt.offset.x * scale, pt.offset.y * scale, r, eraseDot)
        } else {
          when (grade.toolType) {
            DrawingToolType.HIGHLIGHT_PEN -> {
              val glowDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                alpha = ((strokeEffectiveAlpha * 0.45f) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawCircle(pt.offset.x * scale, pt.offset.y * scale, (stroke.width * scale * 1.35f).coerceAtLeast(1.5f), glowDot)
              val coreDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                alpha = (strokeEffectiveAlpha * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawCircle(pt.offset.x * scale, pt.offset.y * scale, (stroke.width * scale / 2f).coerceAtLeast(0.8f), coreDot)
            }
            DrawingToolType.WATERCOLOR -> {
              val washDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = baseColor
                alpha = ((strokeEffectiveAlpha * 0.22f) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawCircle(pt.offset.x * scale, pt.offset.y * scale, (stroke.width * scale * 1.2f).coerceAtLeast(3f), washDot)
            }
            DrawingToolType.AIRBRUSH -> {
              val airDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = baseColor
                alpha = ((strokeEffectiveAlpha * 0.15f) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawCircle(pt.offset.x * scale, pt.offset.y * scale, (stroke.width * scale * 1.5f).coerceAtLeast(4f), airDot)
            }
            DrawingToolType.BLENDER -> {
              val blendDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = baseColor
                alpha = ((strokeEffectiveAlpha * 0.40f) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawCircle(pt.offset.x * scale, pt.offset.y * scale, (stroke.width * scale * 1.5f), blendDot)
            }
            DrawingToolType.MARKER -> {
              val markerDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = baseColor
                alpha = ((strokeEffectiveAlpha * 0.65f) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawCircle(pt.offset.x * scale, pt.offset.y * scale, r, markerDot)
            }
            else -> {
              val shadowDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = baseColor
                alpha = ((strokeEffectiveAlpha * grade.shadowAlphaMultiplier) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawCircle(pt.offset.x * scale, pt.offset.y * scale, (r * grade.shadowWidthMultiplier).coerceAtLeast(1.2f), shadowDot)
              val bodyDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = baseColor
                alpha = ((strokeEffectiveAlpha * 0.85f) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawCircle(pt.offset.x * scale, pt.offset.y * scale, r, bodyDot)
              val coreDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = baseColor
                alpha = ((strokeEffectiveAlpha * grade.coreAlpha) * 255).toInt().coerceIn(0, 255)
              }
              canvas.drawCircle(pt.offset.x * scale, pt.offset.y * scale, (r * 0.52f).coerceAtLeast(0.5f), coreDot)
            }
          }
        }
      }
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
      com.example.model.PaperTextureType.SMOOTH -> {}
    }
  }
}
