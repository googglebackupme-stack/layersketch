package com.example.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import com.example.model.FillOpKind
import com.example.model.FillOperationData
import com.example.model.FloodFillConfig
import com.example.model.GradientFillConfig
import com.example.model.GradientFillType
import com.example.model.Layer
import com.example.model.LayerType
import com.example.model.PaperTextureType
import com.example.model.PencilStroke
import com.example.model.StrokePoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * High-performance off-main-thread fill engine shared across:
 * - Live canvas (flood fill, lasso fill, linear/radial gradient fill)
 * - Cached layer bitmaps & DraftSerializer thumbnails
 * - CreatorStudioScreen live preview & VideoExportService MP4 export
 */
object FillToolEngine {

  private const val MAX_CACHE_BYTES = 24 * 1024 * 1024 // 24 MB mask cache
  private val maskCache = object : LruCache<String, Bitmap>(MAX_CACHE_BYTES) {
    override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
  }

  private val filterPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

  /**
   * Computes a flood-fill mask on Dispatchers.Default against composited visible layers.
   * Returns a timestamped PencilStroke carrying the lossless PNG-Base64 anti-aliased mask,
   * or null if tap was outside the canvas or blocked by alpha lock on an empty area.
   */
  suspend fun computeFloodFillStroke(
    layers: List<Layer>,
    activeLayer: Layer,
    paperWidth: Float,
    paperHeight: Float,
    canvasBackgroundColor: Color,
    paperTexture: PaperTextureType,
    tapCanvasPos: Offset,
    fillColor: Color,
    opacity: Float,
    config: FloodFillConfig,
    timestampMs: Long = System.currentTimeMillis()
  ): PencilStroke? = withContext(Dispatchers.Default) {
    val srcW = paperWidth.roundToInt().coerceAtLeast(1)
    val srcH = paperHeight.roundToInt().coerceAtLeast(1)
    if (tapCanvasPos.x < 0f || tapCanvasPos.x >= srcW || tapCanvasPos.y < 0f || tapCanvasPos.y >= srcH) {
      return@withContext null
    }

    // Cap working resolution smoothly so even huge A4 (1240×1754) fills feel instant (< 120ms)
    val maxWorkDim = 1080
    val workScale = min(1f, maxWorkDim.toFloat() / max(srcW, srcH).toFloat())
    val w = (srcW * workScale).roundToInt().coerceAtLeast(16)
    val h = (srcH * workScale).roundToInt().coerceAtLeast(16)
    val tapX = (tapCanvasPos.x * workScale).roundToInt().coerceIn(0, w - 1)
    val tapY = (tapCanvasPos.y * workScale).roundToInt().coerceIn(0, h - 1)

    // 1. Composite all visible artwork layers into boundary bitmap (excluding tracing guides)
    val compositeBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val compCanvas = Canvas(compositeBmp)
    val bgLayer = layers.find { it.type == LayerType.BACKGROUND }
    val bgArgb = (bgLayer?.backgroundColor ?: canvasBackgroundColor).toArgb()
    compCanvas.drawColor(bgArgb)

    // Paint background image if present (skip procedural paper grain so tolerance matches clean colors)
    bgLayer?.backgroundImageBitmap?.let { img ->
      compCanvas.drawBitmap(
        img.asAndroidBitmap(),
        null,
        RectF(0f, 0f, w.toFloat(), h.toFloat()),
        filterPaint
      )
    }

    // Render all visible non-guide layers bottom-to-top
    for (layer in layers.asReversed()) {
      if (!layer.visible || layer.type == LayerType.BACKGROUND) continue
      when (layer.type) {
        LayerType.DRAWING -> {
          if (layer.strokes.isNotEmpty()) {
            GalleryExporter.renderStrokesToCanvas(
              canvas = compCanvas,
              strokes = layer.strokes.toList(),
              scale = workScale,
              count = layer.strokes.size,
              layerAlpha = layer.opacity,
              paperTexture = paperTexture,
              eraseAsClear = false,
              eraserColor = bgArgb
            )
          }
        }
        LayerType.IMAGE -> {
          layer.imageBitmap?.let { bmp ->
            val androidBmp = bmp.asAndroidBitmap()
            val origW = layer.imageOriginalWidth.takeIf { it > 0f } ?: androidBmp.width.toFloat()
            val origH = layer.imageOriginalHeight.takeIf { it > 0f } ?: androidBmp.height.toFloat()
            val baseFit = min(paperWidth / origW, paperHeight / origH)
            val drawW = origW * baseFit * layer.imageScale * workScale
            val drawH = origH * baseFit * layer.imageScale * workScale
            val cx = (paperWidth / 2f + layer.imageOffsetX) * workScale
            val cy = (paperHeight / 2f + layer.imageOffsetY) * workScale
            compCanvas.save()
            compCanvas.translate(cx, cy)
            compCanvas.rotate(layer.imageRotation)
            val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
              alpha = (layer.opacity * 255).toInt().coerceIn(0, 255)
            }
            compCanvas.drawBitmap(androidBmp, null, RectF(-drawW / 2f, -drawH / 2f, drawW / 2f, drawH / 2f), p)
            compCanvas.restore()
          }
        }
        LayerType.SHAPE -> {
          val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = layer.shapeFill.toArgb()
            alpha = (layer.opacity * 255).toInt().coerceIn(0, 255)
            style = Paint.Style.FILL
          }
          val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = layer.shapeStroke.toArgb()
            alpha = (layer.opacity * 255).toInt().coerceIn(0, 255)
            style = Paint.Style.STROKE
            strokeWidth = (4f * workScale).coerceAtLeast(1f)
          }
          val l = layer.offsetX * workScale
          val t = layer.offsetY * workScale
          val r = (layer.offsetX + layer.width) * workScale
          val b = (layer.offsetY + layer.height) * workScale
          compCanvas.drawRect(l, t, r, b, p)
          compCanvas.drawRect(l, t, r, b, sp)
        }
        LayerType.TEXT, LayerType.BACKGROUND -> {}
      }
    }

    val compPixels = IntArray(w * h)
    compositeBmp.getPixels(compPixels, 0, w, 0, 0, w, h)
    compositeBmp.recycle()

    // 2. If alpha lock is active on target layer, capture active layer alpha mask
    var activeAlpha: ByteArray? = null
    if (activeLayer.isAlphaLocked) {
      val layerBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
      val lc = Canvas(layerBmp)
      if (activeLayer.strokes.isNotEmpty()) {
        GalleryExporter.renderStrokesToCanvas(
          canvas = lc,
          strokes = activeLayer.strokes.toList(),
          scale = workScale,
          count = activeLayer.strokes.size,
          layerAlpha = 1f,
          paperTexture = paperTexture,
          eraseAsClear = true,
          eraserColor = AndroidColor.TRANSPARENT
        )
      }
      val lPixels = IntArray(w * h)
      layerBmp.getPixels(lPixels, 0, w, 0, 0, w, h)
      layerBmp.recycle()
      activeAlpha = ByteArray(w * h) { i -> ((lPixels[i] ushr 24) and 0xFF).toByte() }
      // If user tapped on transparent area under alpha lock, nothing to fill
      if ((activeAlpha[tapY * w + tapX].toInt() and 0xFF) < 8) {
        return@withContext null
      }
    }

    // 3. Run pure Kotlin scanline flood fill (with optional gap closing & anti-aliased fringe removal)
    val fillRgb = fillColor.toArgb() and 0x00FFFFFF
    val alphaByte = (opacity.coerceIn(0.05f, 1f) * 255f).roundToInt().coerceIn(1, 255)
    val maskPixels = computeFloodFillPixels(
      srcPixels = compPixels,
      width = w,
      height = h,
      tapX = tapX,
      tapY = tapY,
      tolerance = config.tolerance,
      contiguous = config.contiguous,
      gapClosePx = config.gapClosePx,
      fillRgb = fillRgb,
      fillAlpha = alphaByte,
      activeLayerAlpha = activeAlpha
    ) ?: return@withContext null

    // 4. Encode mask into lossless PNG + Base64 and cache Bitmap immediately
    val maskBmp = Bitmap.createBitmap(maskPixels, w, h, Bitmap.Config.ARGB_8888)
    val baos = ByteArrayOutputStream(16_384)
    maskBmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
    val base64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)

    val strokeId = java.util.UUID.randomUUID().toString()
    maskCache.put(strokeId, maskBmp)

    PencilStroke(
      id = strokeId,
      points = listOf(StrokePoint(tapCanvasPos, 0.8f, timestampMs)),
      color = fillColor,
      width = 1f,
      opacity = opacity.coerceIn(0.05f, 1f),
      pencilGrade = "FILL_FLOOD",
      isEraser = false,
      startTimeMs = timestampMs,
      fillOp = FillOperationData(
        kind = FillOpKind.FLOOD,
        sourceWidth = paperWidth,
        sourceHeight = paperHeight,
        tapX = tapCanvasPos.x,
        tapY = tapCanvasPos.y,
        maskPngBase64 = base64,
        respectAlphaLock = activeLayer.isAlphaLocked
      )
    )
  }

  /**
   * Pure pixel flood-fill kernel (JVM unit-testable with zero Android dependencies!).
   * Uses scanline stack fill, optional morphological gap closing, and 1px anti-aliased expansion
   * weighted by color distance so filled regions tuck smoothly under outlines with zero white fringe.
   */
  fun computeFloodFillPixels(
    srcPixels: IntArray,
    width: Int,
    height: Int,
    tapX: Int,
    tapY: Int,
    tolerance: Int,
    contiguous: Boolean,
    gapClosePx: Int,
    fillRgb: Int,
    fillAlpha: Int,
    activeLayerAlpha: ByteArray? = null
  ): IntArray? {
    val total = width * height
    if (total == 0 || tapX !in 0 until width || tapY !in 0 until height) return null

    val targetPixel = srcPixels[tapY * width + tapX]
    val tr = (targetPixel ushr 16) and 0xFF
    val tg = (targetPixel ushr 8) and 0xFF
    val tb = targetPixel and 0xFF

    // Max perceptual color distance scaled from tolerance 0..100 (squared RGB distance max ~195075)
    val tolNorm = tolerance.coerceIn(0, 100) / 100f
    val maxDist = (tolNorm * 260f).coerceAtLeast(3f)
    val maxDistSq = maxDist * maxDist

    fun distSq(px: Int): Float {
      val dr = ((px ushr 16) and 0xFF) - tr
      val dg = ((px ushr 8) and 0xFF) - tg
      val db = (px and 0xFF) - tb
      // Weighted perceptual RGB distance
      return (dr * dr * 0.30f + dg * dg * 0.59f + db * db * 0.11f) * 3f
    }

    // Build optional gap-closing barrier mask by dilating non-matching (outline) pixels
    val barrier: BooleanArray? = if (contiguous && gapClosePx > 0) {
      val r = gapClosePx.coerceIn(1, 5)
      val rawEdge = BooleanArray(total)
      for (i in 0 until total) {
        if (distSq(srcPixels[i]) > maxDistSq) rawEdge[i] = true
      }
      // Separable horizontal + vertical dilation is O(W*H) even for r=5
      val horiz = BooleanArray(total)
      for (y in 0 until height) {
        val rowOff = y * width
        var lastTrue = -9999
        for (x in 0 until width) {
          if (rawEdge[rowOff + x]) lastTrue = x
          if (x - lastTrue <= r) horiz[rowOff + x] = true
        }
        lastTrue = 999999
        for (x in width - 1 downTo 0) {
          if (rawEdge[rowOff + x]) lastTrue = x
          if (lastTrue - x <= r) horiz[rowOff + x] = true
        }
      }
      val dilated = BooleanArray(total)
      for (x in 0 until width) {
        var lastTrue = -9999
        for (y in 0 until height) {
          val idx = y * width + x
          if (horiz[idx]) lastTrue = y
          if (y - lastTrue <= r) dilated[idx] = true
        }
        lastTrue = 999999
        for (y in height - 1 downTo 0) {
          val idx = y * width + x
          if (horiz[idx]) lastTrue = y
          if (lastTrue - y <= r) dilated[idx] = true
        }
      }
      // Never block the exact tap seed itself
      dilated[tapY * width + tapX] = false
      dilated
    } else {
      null
    }

    val filled = ByteArray(total) // 0 = empty, 255 = full fill
    var anyFilled = false

    if (!contiguous) {
      for (i in 0 until total) {
        if (activeLayerAlpha != null && (activeLayerAlpha[i].toInt() and 0xFF) < 8) continue
        if (distSq(srcPixels[i]) <= maxDistSq) {
          filled[i] = 255.toByte()
          anyFilled = true
        }
      }
    } else {
      // Fast iterative scanline flood fill (zero recursion overflow risk on 1080×1920!)
      val stackX = IntArray(total / 2 + 1024)
      val stackY = IntArray(total / 2 + 1024)
      var top = 0
      stackX[top] = tapX
      stackY[top] = tapY
      top++

      fun canFill(idx: Int): Boolean {
        if (filled[idx].toInt() != 0) return false
        if (barrier != null && barrier[idx]) return false
        if (activeLayerAlpha != null && (activeLayerAlpha[idx].toInt() and 0xFF) < 8) return false
        return distSq(srcPixels[idx]) <= maxDistSq
      }

      while (top > 0) {
        top--
        val sx = stackX[top]
        val sy = stackY[top]
        val rowOff = sy * width
        if (!canFill(rowOff + sx)) continue

        var left = sx
        while (left > 0 && canFill(rowOff + left - 1)) left--
        var right = sx
        while (right < width - 1 && canFill(rowOff + right + 1)) right++

        var spanUp = false
        var spanDown = false
        for (x in left..right) {
          filled[rowOff + x] = 255.toByte()
          anyFilled = true

          if (sy > 0) {
            val upOk = canFill((sy - 1) * width + x)
            if (!spanUp && upOk && top < stackX.size) {
              stackX[top] = x
              stackY[top] = sy - 1
              top++
              spanUp = true
            } else if (spanUp && !upOk) {
              spanUp = false
            }
          }
          if (sy < height - 1) {
            val downOk = canFill((sy + 1) * width + x)
            if (!spanDown && downOk && top < stackX.size) {
              stackX[top] = x
              stackY[top] = sy + 1
              top++
              spanDown = true
            } else if (spanDown && !downOk) {
              spanDown = false
            }
          }
        }
      }
    }

    if (!anyFilled) return null

    // 1-2px fringe-free tuck under anti-aliased outlines + gap-closed margin restoration
    val outAlpha = IntArray(total)
    val fringeLimit = (maxDist * 1.48f).coerceAtLeast(18f)
    val expandRadius = if (gapClosePx > 0) min(gapClosePx, 3) else 1

    for (y in 0 until height) {
      val rowOff = y * width
      for (x in 0 until width) {
        val idx = rowOff + x
        if ((filled[idx].toInt() and 0xFF) == 255) {
          outAlpha[idx] = fillAlpha
        } else {
          if (activeLayerAlpha != null && (activeLayerAlpha[idx].toInt() and 0xFF) < 8) continue
          var nearFilled = false
          val y0 = max(0, y - expandRadius)
          val y1 = min(height - 1, y + expandRadius)
          val x0 = max(0, x - expandRadius)
          val x1 = min(width - 1, x + expandRadius)
          outer@ for (ny in y0..y1) {
            val nr = ny * width
            for (nx in x0..x1) {
              if ((filled[nr + nx].toInt() and 0xFF) == 255) {
                nearFilled = true
                break@outer
              }
            }
          }
          if (nearFilled) {
            val d = kotlin.math.sqrt(distSq(srcPixels[idx]).toDouble()).toFloat()
            if (d <= maxDist * 1.05f) {
              // Restore pixels skipped solely by gap-closing barrier right up to the line edge
              outAlpha[idx] = fillAlpha
            } else if (d <= fringeLimit) {
              val soft = 1f - ((d - maxDist * 1.05f) / (fringeLimit - maxDist * 1.05f)).coerceIn(0f, 1f)
              outAlpha[idx] = (fillAlpha * soft * 0.92f).roundToInt().coerceIn(0, fillAlpha)
            }
          }
        }
      }
    }

    val outPixels = IntArray(total)
    for (i in 0 until total) {
      var a = outAlpha[i]
      if (a > 0 && activeLayerAlpha != null) {
        val layerA = (activeLayerAlpha[i].toInt() and 0xFF) / 255f
        a = (a * layerA).roundToInt().coerceIn(0, 255)
      }
      if (a > 0) {
        outPixels[i] = (a shl 24) or fillRgb
      }
    }
    return outPixels
  }

  /**
   * Builds a vector-crisp closed lasso fill stroke (scalable to any video/PNG resolution).
   */
  fun buildLassoFillStroke(
    polygonPoints: List<Offset>,
    paperWidth: Float,
    paperHeight: Float,
    fillColor: Color,
    opacity: Float,
    respectAlphaLock: Boolean,
    timestampMs: Long = System.currentTimeMillis()
  ): PencilStroke? {
    if (polygonPoints.size < 3) return null
    var sumX = 0f
    var sumY = 0f
    val pts = polygonPoints.mapIndexed { idx, p ->
      sumX += p.x
      sumY += p.y
      StrokePoint(p, 0.75f, timestampMs + idx * 8L)
    }
    val cx = sumX / polygonPoints.size
    val cy = sumY / polygonPoints.size
    return PencilStroke(
      points = pts,
      color = fillColor,
      width = 1f,
      opacity = opacity.coerceIn(0.05f, 1f),
      pencilGrade = "FILL_LASSO",
      isEraser = false,
      startTimeMs = timestampMs,
      fillOp = FillOperationData(
        kind = FillOpKind.LASSO,
        sourceWidth = paperWidth,
        sourceHeight = paperHeight,
        tapX = cx,
        tapY = cy,
        respectAlphaLock = respectAlphaLock
      )
    )
  }

  /**
   * Builds a linear or radial gradient fill stroke, optionally clipped to an active selection polygon.
   */
  fun buildGradientFillStroke(
    start: Offset,
    end: Offset,
    config: GradientFillConfig,
    paperWidth: Float,
    paperHeight: Float,
    opacity: Float,
    clipPolygon: List<Offset> = emptyList(),
    respectAlphaLock: Boolean = false,
    timestampMs: Long = System.currentTimeMillis()
  ): PencilStroke? {
    if (hypot(end.x - start.x, end.y - start.y) < 8f) return null
    return PencilStroke(
      points = listOf(
        StrokePoint(start, 0.7f, timestampMs),
        StrokePoint(end, 0.7f, timestampMs + 160L)
      ),
      color = Color(config.startColorArgb),
      width = 1f,
      opacity = opacity.coerceIn(0.05f, 1f),
      pencilGrade = "FILL_GRADIENT",
      isEraser = false,
      startTimeMs = timestampMs,
      fillOp = FillOperationData(
        kind = FillOpKind.GRADIENT,
        sourceWidth = paperWidth,
        sourceHeight = paperHeight,
        tapX = start.x,
        tapY = start.y,
        gradientType = config.type,
        gradStartX = start.x,
        gradStartY = start.y,
        gradEndX = end.x,
        gradEndY = end.y,
        gradStops = config.toStops(),
        clipPolygon = clipPolygon,
        respectAlphaLock = respectAlphaLock
      )
    )
  }

  /**
   * Renders any FillOperationData stroke onto an Android Canvas.
   * When revealProgress in 0..1 (during video replay), performs a smooth animated reveal
   * from the tap point / gradient axis so fills flow cinematically into Reels.
   * At revealProgress >= 0.999f, output matches the final canvas 100%.
   */
  fun drawFillOperation(
    canvas: Canvas,
    stroke: PencilStroke,
    scale: Float,
    layerAlpha: Float,
    revealProgress: Float = 1f,
    xfermode: PorterDuffXfermode? = null
  ) {
    val op = stroke.fillOp ?: return
    val p = revealProgress.coerceIn(0f, 1f)
    if (p <= 0.005f) return

    val eased = smoothEaseOutCubic(p)
    val fade = if (p < 0.999f) (0.28f + 0.72f * eased) else 1f
    val totalAlpha = (layerAlpha * fade).coerceIn(0f, 1f)
    val effectiveXfer = when {
      xfermode != null -> xfermode
      op.respectAlphaLock -> PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
      else -> null
    }

    val dstW = op.sourceWidth * scale
    val dstH = op.sourceHeight * scale

    when (op.kind) {
      FillOpKind.FLOOD -> {
        val bmp = getOrDecodeFloodMask(stroke.id, op.maskPngBase64) ?: return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
          alpha = (totalAlpha * 255f).roundToInt().coerceIn(0, 255)
          if (effectiveXfer != null) this.xfermode = effectiveXfer
        }
        canvas.save()
        if (p < 0.999f) {
          val ox = op.tapX * scale
          val oy = op.tapY * scale
          val maxR = max(
            max(hypot(ox, oy), hypot(dstW - ox, oy)),
            max(hypot(ox, dstH - oy), hypot(dstW - ox, dstH - oy))
          ).coerceAtLeast(16f)
          val clipPath = Path().apply {
            addCircle(ox, oy, maxR * eased, Path.Direction.CW)
          }
          canvas.clipPath(clipPath)
        }
        canvas.drawBitmap(bmp, null, RectF(0f, 0f, dstW, dstH), paint)
        canvas.restore()
      }

      FillOpKind.LASSO -> {
        if (stroke.points.size < 3) return
        val path = Path().apply {
          val f = stroke.points.first().offset
          moveTo(f.x * scale, f.y * scale)
          for (i in 1 until stroke.points.size) {
            val pt = stroke.points[i].offset
            lineTo(pt.x * scale, pt.y * scale)
          }
          close()
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.FILL
          color = stroke.color.toArgb()
          alpha = (stroke.opacity * totalAlpha * 255f).roundToInt().coerceIn(0, 255)
          if (effectiveXfer != null) this.xfermode = effectiveXfer
        }
        canvas.save()
        if (p < 0.999f) {
          val cx = op.tapX * scale
          val cy = op.tapY * scale
          val b = RectF()
          path.computeBounds(b, true)
          val maxR = max(
            max(hypot(cx - b.left, cy - b.top), hypot(b.right - cx, cy - b.top)),
            max(hypot(cx - b.left, b.bottom - cy), hypot(b.right - cx, b.bottom - cy))
          ).coerceAtLeast(12f)
          canvas.clipPath(Path().apply { addCircle(cx, cy, maxR * eased, Path.Direction.CW) })
        }
        canvas.drawPath(path, paint)
        canvas.restore()
      }

      FillOpKind.GRADIENT -> {
        val stops = op.gradStops
        if (stops.size < 2) return
        val colors = IntArray(stops.size) { stops[it].colorArgb }
        val positions = FloatArray(stops.size) { stops[it].position.coerceIn(0f, 1f) }
        val sx = op.gradStartX * scale
        val sy = op.gradStartY * scale
        val ex = op.gradEndX * scale
        val ey = op.gradEndY * scale
        val shader: Shader = when (op.gradientType) {
          GradientFillType.LINEAR -> LinearGradient(sx, sy, ex, ey, colors, positions, Shader.TileMode.CLAMP)
          GradientFillType.RADIAL -> {
            val r = hypot(ex - sx, ey - sy).coerceAtLeast(4f)
            RadialGradient(sx, sy, r, colors, positions, Shader.TileMode.CLAMP)
          }
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          this.shader = shader
          alpha = (stroke.opacity * totalAlpha * 255f).roundToInt().coerceIn(0, 255)
          if (effectiveXfer != null) this.xfermode = effectiveXfer
        }
        canvas.save()
        if (op.clipPolygon.size >= 3) {
          val clip = Path().apply {
            moveTo(op.clipPolygon.first().x * scale, op.clipPolygon.first().y * scale)
            for (i in 1 until op.clipPolygon.size) {
              lineTo(op.clipPolygon[i].x * scale, op.clipPolygon[i].y * scale)
            }
            close()
          }
          canvas.clipPath(clip)
        }
        if (p < 0.999f) {
          if (op.gradientType == GradientFillType.RADIAL) {
            val maxR = max(
              max(hypot(sx, sy), hypot(dstW - sx, sy)),
              max(hypot(sx, dstH - sy), hypot(dstW - sx, dstH - sy))
            ).coerceAtLeast(16f)
            canvas.clipPath(Path().apply { addCircle(sx, sy, maxR * eased, Path.Direction.CW) })
          } else {
            val dx = ex - sx
            val dy = ey - sy
            val len = hypot(dx, dy).coerceAtLeast(1f)
            val ux = dx / len
            val uy = dy / len
            val diag = hypot(dstW, dstH)
            val curLen = -diag * 0.2f + diag * 1.4f * eased
            val px = -uy * diag * 1.5f
            val py = ux * diag * 1.5f
            val ox = sx - ux * diag * 0.3f
            val oy = sy - uy * diag * 0.3f
            val wipe = Path().apply {
              moveTo(ox + px, oy + py)
              lineTo(ox - px, oy - py)
              lineTo(ox + ux * curLen - px, oy + uy * curLen - py)
              lineTo(ox + ux * curLen + px, oy + uy * curLen + py)
              close()
            }
            canvas.clipPath(wipe)
          }
        }
        canvas.drawRect(0f, 0f, dstW, dstH, paint)
        canvas.restore()
      }
    }
  }

  private fun getOrDecodeFloodMask(strokeId: String, base64: String?): Bitmap? {
    maskCache.get(strokeId)?.let { if (!it.isRecycled) return it }
    if (base64.isNullOrBlank()) return null
    return try {
      val bytes = Base64.decode(base64, Base64.DEFAULT)
      val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
      if (bmp != null) maskCache.put(strokeId, bmp)
      bmp
    } catch (_: Exception) {
      null
    }
  }

  private fun smoothEaseOutCubic(t: Float): Float {
    val c = 1f - t.coerceIn(0f, 1f)
    return 1f - c * c * c
  }
}
