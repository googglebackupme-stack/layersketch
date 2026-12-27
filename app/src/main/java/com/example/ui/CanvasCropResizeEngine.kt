package com.example.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.model.CanvasSize
import com.example.model.CropAnchor
import com.example.model.FillOperationData
import com.example.model.Layer
import com.example.model.LayerType
import com.example.model.PencilStroke
import com.example.model.PrecisionGuideState
import com.example.model.ResizeMode
import com.example.model.SketchClipboard
import com.example.model.StrokePoint
import com.example.model.TimelineLayerEvent
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Result of applying a Crop or Resize operation across the entire drawing state.
 */
data class CanvasTransformResult(
  val layers: List<Layer>,
  val recordedStrokes: List<PencilStroke>,
  val timelineEvents: List<TimelineLayerEvent>,
  val canvasSize: CanvasSize,
  val guideState: PrecisionGuideState
)

sealed class CanvasDimensionValidation {
  data class Valid(val width: Int, val height: Int) : CanvasDimensionValidation()
  data class Invalid(val messageBn: String) : CanvasDimensionValidation()
}

/**
 * Pure affine coordinate transformation engine for Crop & Resize.
 *
 * Guarantees consistency across:
 * - Vector strokes (keeping strokes razor-sharp on rescale)
 * - Fill operations (flood masks via affine bitmap transform, lasso polygons, gradient endpoints)
 * - Image / scanned sketch layers
 * - Tracing text layers
 * - Precision guides (ruler, circle, ellipse, bézier, perspective VPs, free symmetry)
 * - Recorded stroke timeline
 */
object CanvasCropResizeEngine {
  const val MIN_CANVAS_PX = 200
  const val MAX_CANVAS_PX = 6000

  fun validateDimensions(width: Int, height: Int): CanvasDimensionValidation {
    if (width < MIN_CANVAS_PX || height < MIN_CANVAS_PX) {
      return CanvasDimensionValidation.Invalid(
        "ক্যানভাসের সাইজ কমপক্ষে ${toBanglaDigits(MIN_CANVAS_PX)} × ${toBanglaDigits(MIN_CANVAS_PX)} পিক্সেল হতে হবে।"
      )
    }
    if (width > MAX_CANVAS_PX || height > MAX_CANVAS_PX) {
      return CanvasDimensionValidation.Invalid(
        "ক্যানভাসের সাইজ সর্বোচ্চ ${toBanglaDigits(MAX_CANVAS_PX)} × ${toBanglaDigits(MAX_CANVAS_PX)} পিক্সেল হতে পারে।"
      )
    }
    return CanvasDimensionValidation.Valid(width, height)
  }

  /**
   * Computes whether resizing to [newWidth]x[newHeight] in [mode] will downscale raster layers/fills.
   */
  fun willDownscaleRasterContent(
    layers: List<Layer>,
    oldSize: CanvasSize,
    newWidth: Int,
    newHeight: Int,
    mode: ResizeMode
  ): Boolean {
    if (mode != ResizeMode.SCALE_ARTWORK) return false
    val shrinking = newWidth < oldSize.width - 1f || newHeight < oldSize.height - 1f
    if (!shrinking) return false
    return layers.any { layer ->
      layer.type == LayerType.IMAGE ||
        layer.isScannedLayer ||
        layer.strokes.any { it.isFillOperation && it.fillOp?.maskPngBase64 != null }
    }
  }

  /**
   * Maps a crop rectangle and straighten angle (-15..15 deg) into the new canvas coordinate space.
   * Should be invoked on Dispatchers.Default for large canvases with image/fill bitmaps.
   */
  fun applyCrop(
    layers: List<Layer>,
    recordedStrokes: List<PencilStroke>,
    timelineEvents: List<TimelineLayerEvent>,
    oldSize: CanvasSize,
    guideState: PrecisionGuideState,
    cropRect: Rect,
    straightenDeg: Float = 0f,
    outputWidth: Int = cropRect.width.roundToInt(),
    outputHeight: Int = cropRect.height.roundToInt()
  ): CanvasTransformResult {
    val safeW = outputWidth.coerceIn(MIN_CANVAS_PX, MAX_CANVAS_PX)
    val safeH = outputHeight.coerceIn(MIN_CANVAS_PX, MAX_CANVAS_PX)
    val cropW = cropRect.width.coerceAtLeast(1f)
    val cropH = cropRect.height.coerceAtLeast(1f)
    val cropCx = cropRect.center.x
    val cropCy = cropRect.center.y
    val scaleX = safeW.toFloat() / cropW
    val scaleY = safeH.toFloat() / cropH
    val uniformScale = (scaleX + scaleY) * 0.5f
    val rad = Math.toRadians(straightenDeg.toDouble())
    val cosA = cos(rad).toFloat()
    val sinA = sin(rad).toFloat()

    fun mapPoint(pt: Offset): Offset {
      val dx = pt.x - cropCx
      val dy = pt.y - cropCy
      val rx = dx * cosA - dy * sinA
      val ry = dx * sinA + dy * cosA
      return Offset(safeW / 2f + rx * scaleX, safeH / 2f + ry * scaleY)
    }

    fun mapStroke(stroke: PencilStroke): PencilStroke {
      val mappedPts = stroke.points.map { sp ->
        sp.copy(offset = mapPoint(sp.offset))
      }
      val mappedFill = stroke.fillOp?.let { fop ->
        mapFillOp(
          fop = fop,
          newWidth = safeW.toFloat(),
          newHeight = safeH.toFloat(),
          mapPt = ::mapPoint,
          tx = safeW / 2f - cropCx,
          ty = safeH / 2f - cropCy,
          scaleX = scaleX,
          scaleY = scaleY,
          rotationDeg = straightenDeg,
          pivotX = cropCx,
          pivotY = cropCy
        )
      }
      return stroke.copy(
        points = mappedPts,
        fillOp = mappedFill,
        width = (stroke.width * uniformScale).coerceIn(0.8f, 200f)
      )
    }

    val newLayers = layers.map { layer ->
      val mappedStrokes = layer.strokes.map(::mapStroke).toMutableStateList()
      var newBgImg = layer.backgroundImageBitmap
      var newImgOffX = layer.imageOffsetX
      var newImgOffY = layer.imageOffsetY
      var newImgScale = layer.imageScale
      var newImgRot = layer.imageRotation
      var newTextOffX = layer.textOffsetX
      var newTextOffY = layer.textOffsetY
      var newTextSize = layer.textSize

      if (layer.type == LayerType.BACKGROUND && layer.backgroundImageBitmap != null) {
        newBgImg = transformRasterToCanvas(
          src = layer.backgroundImageBitmap!!.asAndroidBitmap(),
          srcCanvasW = oldSize.width,
          srcCanvasH = oldSize.height,
          dstCanvasW = safeW,
          dstCanvasH = safeH,
          pivotX = cropCx,
          pivotY = cropCy,
          dx = safeW / 2f - cropCx,
          dy = safeH / 2f - cropCy,
          scaleX = scaleX,
          scaleY = scaleY,
          rotationDeg = straightenDeg
        )?.asImageBitmap()
      }

      if (layer.type == LayerType.IMAGE) {
        val oldCenter = Offset(oldSize.width / 2f + layer.imageOffsetX, oldSize.height / 2f + layer.imageOffsetY)
        val mappedCenter = mapPoint(oldCenter)
        newImgOffX = mappedCenter.x - safeW / 2f
        newImgOffY = mappedCenter.y - safeH / 2f
        newImgScale = (layer.imageScale * uniformScale).coerceIn(0.05f, 12f)
        newImgRot = layer.imageRotation + straightenDeg
      }

      if (layer.type == LayerType.TEXT) {
        val oldCenter = Offset(oldSize.width / 2f + layer.textOffsetX, oldSize.height / 2f + layer.textOffsetY)
        val mappedCenter = mapPoint(oldCenter)
        newTextOffX = mappedCenter.x - safeW / 2f
        newTextOffY = mappedCenter.y - safeH / 2f
        newTextSize = (layer.textSize * uniformScale).coerceIn(12f, 480f)
      }

      layer.copy(
        strokes = mappedStrokes,
        backgroundImageBitmap = newBgImg,
        imageOffsetX = newImgOffX,
        imageOffsetY = newImgOffY,
        imageScale = newImgScale,
        imageRotation = newImgRot,
        textOffsetX = newTextOffX,
        textOffsetY = newTextOffY,
        textSize = newTextSize,
        width = safeW.toFloat(),
        height = safeH.toFloat(),
        keyframes = layer.keyframes.toMutableList()
      )
    }

    val newRecorded = recordedStrokes.map(::mapStroke)
    val newGuides = mapGuideState(guideState, ::mapPoint, uniformScale, straightenDeg)
    val newCanvasSize = CanvasSize(
      name = "কাটা (${toBanglaDigits(safeW)}×${toBanglaDigits(safeH)})",
      width = safeW.toFloat(),
      height = safeH.toFloat(),
      description = "${safeW} × ${safeH} পিক্সেল"
    )

    return CanvasTransformResult(
      layers = newLayers,
      recordedStrokes = newRecorded,
      timelineEvents = timelineEvents.toList(),
      canvasSize = newCanvasSize,
      guideState = newGuides
    )
  }

  /**
   * Resizes the canvas using either [ResizeMode.SCALE_ARTWORK] (scales vector/fill/image layers)
   * or [ResizeMode.CANVAS_ONLY] (keeps artwork physical dimensions unchanged using [anchor]).
   */
  fun applyResize(
    layers: List<Layer>,
    recordedStrokes: List<PencilStroke>,
    timelineEvents: List<TimelineLayerEvent>,
    oldSize: CanvasSize,
    guideState: PrecisionGuideState,
    newWidth: Int,
    newHeight: Int,
    mode: ResizeMode,
    anchor: CropAnchor = CropAnchor.CENTER
  ): CanvasTransformResult {
    val safeW = newWidth.coerceIn(MIN_CANVAS_PX, MAX_CANVAS_PX)
    val safeH = newHeight.coerceIn(MIN_CANVAS_PX, MAX_CANVAS_PX)
    val oldW = oldSize.width.coerceAtLeast(1f)
    val oldH = oldSize.height.coerceAtLeast(1f)

    val scaleX: Float
    val scaleY: Float
    val offsetX: Float
    val offsetY: Float
    val pivotX: Float
    val pivotY: Float

    if (mode == ResizeMode.SCALE_ARTWORK) {
      scaleX = safeW.toFloat() / oldW
      scaleY = safeH.toFloat() / oldH
      offsetX = 0f
      offsetY = 0f
      pivotX = 0f
      pivotY = 0f
    } else {
      scaleX = 1f
      scaleY = 1f
      offsetX = (safeW - oldW) * anchor.xFraction
      offsetY = (safeH - oldH) * anchor.yFraction
      pivotX = 0f
      pivotY = 0f
    }

    val uniformScale = (scaleX + scaleY) * 0.5f

    fun mapPoint(pt: Offset): Offset {
      return Offset(pt.x * scaleX + offsetX, pt.y * scaleY + offsetY)
    }

    fun mapStroke(stroke: PencilStroke): PencilStroke {
      val mappedPts = stroke.points.map { sp -> sp.copy(offset = mapPoint(sp.offset)) }
      val mappedFill = stroke.fillOp?.let { fop ->
        mapFillOp(
          fop = fop,
          newWidth = safeW.toFloat(),
          newHeight = safeH.toFloat(),
          mapPt = ::mapPoint,
          tx = offsetX,
          ty = offsetY,
          scaleX = scaleX,
          scaleY = scaleY,
          rotationDeg = 0f,
          pivotX = pivotX,
          pivotY = pivotY
        )
      }
      return stroke.copy(
        points = mappedPts,
        fillOp = mappedFill,
        width = (stroke.width * uniformScale).coerceIn(0.8f, 200f)
      )
    }

    val newLayers = layers.map { layer ->
      val mappedStrokes = layer.strokes.map(::mapStroke).toMutableStateList()
      var newBgImg = layer.backgroundImageBitmap
      var newImgOffX = layer.imageOffsetX
      var newImgOffY = layer.imageOffsetY
      var newImgScale = layer.imageScale
      var newTextOffX = layer.textOffsetX
      var newTextOffY = layer.textOffsetY
      var newTextSize = layer.textSize

      if (layer.type == LayerType.BACKGROUND && layer.backgroundImageBitmap != null) {
        newBgImg = transformRasterToCanvas(
          src = layer.backgroundImageBitmap!!.asAndroidBitmap(),
          srcCanvasW = oldW,
          srcCanvasH = oldH,
          dstCanvasW = safeW,
          dstCanvasH = safeH,
          pivotX = pivotX,
          pivotY = pivotY,
          dx = offsetX,
          dy = offsetY,
          scaleX = scaleX,
          scaleY = scaleY,
          rotationDeg = 0f
        )?.asImageBitmap()
      }

      if (layer.type == LayerType.IMAGE) {
        val oldCenter = Offset(oldW / 2f + layer.imageOffsetX, oldH / 2f + layer.imageOffsetY)
        val mappedCenter = mapPoint(oldCenter)
        newImgOffX = mappedCenter.x - safeW / 2f
        newImgOffY = mappedCenter.y - safeH / 2f
        if (mode == ResizeMode.SCALE_ARTWORK) {
          // Account for baseFit difference inside renderer when canvas dimensions change
          val origW = if (layer.imageOriginalWidth > 0f) layer.imageOriginalWidth else (layer.imageBitmap?.width?.toFloat() ?: oldW)
          val origH = if (layer.imageOriginalHeight > 0f) layer.imageOriginalHeight else (layer.imageBitmap?.height?.toFloat() ?: oldH)
          val oldFit = (oldW / origW).coerceAtMost(oldH / origH).coerceAtLeast(0.01f)
          val newFit = (safeW / origW).coerceAtMost(safeH / origH).coerceAtLeast(0.01f)
          newImgScale = (layer.imageScale * (oldFit / newFit) * uniformScale).coerceIn(0.05f, 12f)
        } else {
          // Keep physical pixel size unchanged even when baseFit changes on new canvas
          val origW = if (layer.imageOriginalWidth > 0f) layer.imageOriginalWidth else (layer.imageBitmap?.width?.toFloat() ?: oldW)
          val origH = if (layer.imageOriginalHeight > 0f) layer.imageOriginalHeight else (layer.imageBitmap?.height?.toFloat() ?: oldH)
          val oldFit = (oldW / origW).coerceAtMost(oldH / origH).coerceAtLeast(0.01f)
          val newFit = (safeW / origW).coerceAtMost(safeH / origH).coerceAtLeast(0.01f)
          newImgScale = (layer.imageScale * (oldFit / newFit)).coerceIn(0.05f, 12f)
        }
      }

      if (layer.type == LayerType.TEXT) {
        val oldCenter = Offset(oldW / 2f + layer.textOffsetX, oldH / 2f + layer.textOffsetY)
        val mappedCenter = mapPoint(oldCenter)
        newTextOffX = mappedCenter.x - safeW / 2f
        newTextOffY = mappedCenter.y - safeH / 2f
        if (mode == ResizeMode.SCALE_ARTWORK) {
          newTextSize = (layer.textSize * uniformScale).coerceIn(12f, 480f)
        }
      }

      layer.copy(
        strokes = mappedStrokes,
        backgroundImageBitmap = newBgImg,
        imageOffsetX = newImgOffX,
        imageOffsetY = newImgOffY,
        imageScale = newImgScale,
        textOffsetX = newTextOffX,
        textOffsetY = newTextOffY,
        textSize = newTextSize,
        width = safeW.toFloat(),
        height = safeH.toFloat(),
        keyframes = layer.keyframes.toMutableList()
      )
    }

    val newRecorded = recordedStrokes.map(::mapStroke)
    val newGuides = mapGuideState(guideState, ::mapPoint, uniformScale, 0f)
    val newCanvasSize = CanvasSize(
      name = "সাইজ (${toBanglaDigits(safeW)}×${toBanglaDigits(safeH)})",
      width = safeW.toFloat(),
      height = safeH.toFloat(),
      description = "${safeW} × ${safeH} পিক্সেল"
    )

    return CanvasTransformResult(
      layers = newLayers,
      recordedStrokes = newRecorded,
      timelineEvents = timelineEvents.toList(),
      canvasSize = newCanvasSize,
      guideState = newGuides
    )
  }

  private fun mapFillOp(
    fop: FillOperationData,
    newWidth: Float,
    newHeight: Float,
    mapPt: (Offset) -> Offset,
    tx: Float,
    ty: Float,
    scaleX: Float,
    scaleY: Float,
    rotationDeg: Float,
    pivotX: Float,
    pivotY: Float
  ): FillOperationData {
    val newTap = mapPt(Offset(fop.tapX, fop.tapY))
    val newStart = mapPt(Offset(fop.gradStartX, fop.gradStartY))
    val newEnd = mapPt(Offset(fop.gradEndX, fop.gradEndY))
    val newPoly = fop.clipPolygon.map(mapPt)
    val newMask = fop.maskPngBase64?.let { b64 ->
      SketchClipboard.transformFillMaskBase64(
        base64 = b64,
        srcW = fop.sourceWidth,
        srcH = fop.sourceHeight,
        dstW = newWidth,
        dstH = newHeight,
        dx = tx,
        dy = ty,
        scaleX = scaleX,
        scaleY = scaleY,
        rotationDeg = rotationDeg,
        pivotX = pivotX,
        pivotY = pivotY
      )
    }
    return fop.copy(
      sourceWidth = newWidth,
      sourceHeight = newHeight,
      tapX = newTap.x,
      tapY = newTap.y,
      gradStartX = newStart.x,
      gradStartY = newStart.y,
      gradEndX = newEnd.x,
      gradEndY = newEnd.y,
      clipPolygon = newPoly,
      maskPngBase64 = newMask
    )
  }

  private fun mapGuideState(
    g: PrecisionGuideState,
    mapPt: (Offset) -> Offset,
    scale: Float,
    rotationDeg: Float
  ): PrecisionGuideState {
    if (!g.initializedForSize) return g
    return g.copy(
      rulerCenter = mapPt(g.rulerCenter),
      rulerAngleDeg = g.rulerAngleDeg + rotationDeg,
      circleCenter = mapPt(g.circleCenter),
      circleRadius = (g.circleRadius * scale).coerceAtLeast(16f),
      ellipseCenter = mapPt(g.ellipseCenter),
      ellipseRx = (g.ellipseRx * scale).coerceAtLeast(16f),
      ellipseRy = (g.ellipseRy * scale).coerceAtLeast(16f),
      ellipseAngleDeg = g.ellipseAngleDeg + rotationDeg,
      bezierP0 = mapPt(g.bezierP0),
      bezierP1 = mapPt(g.bezierP1),
      bezierP2 = mapPt(g.bezierP2),
      bezierP3 = mapPt(g.bezierP3),
      vp1 = mapPt(g.vp1),
      vp2 = mapPt(g.vp2),
      vp3 = mapPt(g.vp3),
      vpTop = mapPt(g.vpTop),
      freeSymCenter = mapPt(g.freeSymCenter),
      freeSymAngleDeg = g.freeSymAngleDeg + rotationDeg
    )
  }

  private fun transformRasterToCanvas(
    src: Bitmap,
    srcCanvasW: Float,
    srcCanvasH: Float,
    dstCanvasW: Int,
    dstCanvasH: Int,
    pivotX: Float,
    pivotY: Float,
    dx: Float,
    dy: Float,
    scaleX: Float,
    scaleY: Float,
    rotationDeg: Float
  ): Bitmap? {
    return try {
      val safeOutW = dstCanvasW.coerceIn(MIN_CANVAS_PX, 2400)
      val safeOutH = dstCanvasH.coerceIn(MIN_CANVAS_PX, 2400)
      val outBmp = Bitmap.createBitmap(safeOutW, safeOutH, Bitmap.Config.ARGB_8888)
      val canvas = Canvas(outBmp)
      val m = Matrix()
      val baseSX = srcCanvasW / src.width.coerceAtLeast(1)
      val baseSY = srcCanvasH / src.height.coerceAtLeast(1)
      m.postScale(baseSX, baseSY)
      m.postTranslate(-pivotX, -pivotY)
      m.postScale(scaleX, scaleY)
      if (kotlin.math.abs(rotationDeg) > 0.01f) m.postRotate(rotationDeg)
      m.postTranslate(pivotX + dx, pivotY + dy)
      val outRatioX = safeOutW.toFloat() / dstCanvasW.coerceAtLeast(1)
      val outRatioY = safeOutH.toFloat() / dstCanvasH.coerceAtLeast(1)
      m.postScale(outRatioX, outRatioY)
      val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
      canvas.drawBitmap(src, m, paint)
      outBmp
    } catch (_: Exception) {
      null
    }
  }
}
