package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import com.example.model.Layer
import com.example.model.LayerBlendMode
import com.example.model.LayerType
import com.example.model.PaperTextureType
import com.example.model.ShapeType
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Single source of truth for Phase 3 file exports (PNG, JPG, Transparent PNG, PDF, PSD).
 *
 * Guarantees the Export Correctness Rule:
 * - Includes: layer groups, blend modes, opacity, alpha lock / clipping masks,
 *   adjustments, fill operations, scanned layers, shapes, non-tracing text, and paper background (when requested).
 * - Excludes: guides, selection outlines, tracing-text guides, and tracing-reference layers
 *   (unless a tracing reference explicitly has `includeRefInExport == true`).
 */
object CanvasExportRenderer {

  private fun applyBlendMode(paint: Paint, mode: LayerBlendMode) {
    if (mode == LayerBlendMode.NORMAL) return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      paint.blendMode = when (mode) {
        LayerBlendMode.NORMAL -> android.graphics.BlendMode.SRC_OVER
        LayerBlendMode.MULTIPLY -> android.graphics.BlendMode.MULTIPLY
        LayerBlendMode.SCREEN -> android.graphics.BlendMode.SCREEN
        LayerBlendMode.OVERLAY -> android.graphics.BlendMode.OVERLAY
        LayerBlendMode.DARKEN -> android.graphics.BlendMode.DARKEN
        LayerBlendMode.LIGHTEN -> android.graphics.BlendMode.LIGHTEN
      }
    } else {
      val pd = when (mode) {
        LayerBlendMode.NORMAL -> PorterDuff.Mode.SRC_OVER
        LayerBlendMode.MULTIPLY -> PorterDuff.Mode.MULTIPLY
        LayerBlendMode.SCREEN -> PorterDuff.Mode.SCREEN
        LayerBlendMode.OVERLAY -> PorterDuff.Mode.OVERLAY
        LayerBlendMode.DARKEN -> PorterDuff.Mode.DARKEN
        LayerBlendMode.LIGHTEN -> PorterDuff.Mode.LIGHTEN
      }
      paint.xfermode = PorterDuffXfermode(pd)
    }
  }

  /**
   * Renders the full canvas composite matching on-screen artwork faithfully.
   * When [includeBackground] is false (Transparent PNG), paper color, paper texture,
   * and background image are skipped so exported pixels preserve exact artwork alpha.
   */
  fun renderComposite(
    context: Context?,
    layers: List<Layer>,
    paperWidth: Int,
    paperHeight: Int,
    canvasColor: Color? = null,
    canvasBgImage: ImageBitmap? = null,
    includeBackground: Boolean = true,
    maxDimension: Int? = null
  ): Bitmap {
    val safeSrcW = paperWidth.coerceAtLeast(1)
    val safeSrcH = paperHeight.coerceAtLeast(1)
    val scale = if (maxDimension != null && maxOf(safeSrcW, safeSrcH) > maxDimension) {
      maxDimension.toFloat() / maxOf(safeSrcW, safeSrcH).toFloat()
    } else 1.0f
    val outW = (safeSrcW * scale).roundToInt().coerceAtLeast(1)
    val outH = (safeSrcH * scale).roundToInt().coerceAtLeast(1)

    val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val bgLayer = layers.find { it.type == LayerType.BACKGROUND }
    val paperTexture = bgLayer?.paperTexture ?: PaperTextureType.COLD_PRESS
    val bgColorArgb = (canvasColor ?: bgLayer?.backgroundColor ?: Color.White).toArgb()

    if (includeBackground) {
      canvas.drawColor(bgColorArgb)
      val resolvedBgImage = canvasBgImage ?: bgLayer?.backgroundImageBitmap
      resolvedBgImage?.let { composeBg ->
        val androidBg = composeBg.asAndroidBitmap()
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
          alpha = ((bgLayer?.opacity ?: 1.0f) * 255f).roundToInt().coerceIn(0, 255)
        }
        canvas.drawBitmap(androidBg, null, RectF(0f, 0f, outW.toFloat(), outH.toFloat()), p)
      }
      canvas.save()
      canvas.scale(scale, scale)
      GalleryExporter.renderPaperTextureToCanvas(canvas, safeSrcW, safeSrcH, paperTexture)
      canvas.restore()
    }

    val renderUnits = LayerGroupOps.buildBottomToTopRenderUnits(layers, includeHidden = false)

    for (unit in renderUnits) {
      when (unit) {
        is LayerGroupOps.RenderUnit.Single -> {
          val layer = unit.layer
          if (!shouldExportLayer(layer)) continue
          val layerBmp = renderSingleLayerBitmap(
            context = context,
            layer = layer,
            paperWidth = safeSrcW,
            paperHeight = safeSrcH,
            outWidth = outW,
            outHeight = outH,
            paperTexture = paperTexture,
            bgColorArgb = bgColorArgb
          ) ?: continue
          val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = (layer.opacity * 255f).roundToInt().coerceIn(0, 255)
            applyBlendMode(this, layer.blendMode)
          }
          canvas.drawBitmap(layerBmp, 0f, 0f, p)
          layerBmp.recycle()
        }
        is LayerGroupOps.RenderUnit.Group -> {
          val grp = unit.group
          if (!grp.visible || grp.opacity <= 0.001f) continue
          val visibleChildren = unit.childrenBottomToTop.filter { shouldExportLayer(it) }
          if (visibleChildren.isEmpty()) continue

          val grpBmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
          val grpCanvas = Canvas(grpBmp)
          compositeLayerListWithClipping(
            context = context,
            targetCanvas = grpCanvas,
            layersBottomToTop = visibleChildren,
            paperWidth = safeSrcW,
            paperHeight = safeSrcH,
            outWidth = outW,
            outHeight = outH,
            paperTexture = paperTexture,
            bgColorArgb = bgColorArgb
          )
          val outGrp = if (!grp.adjustment.isIdentity) {
            LayerAdjustmentEngine.applyAdjustmentsToBitmap(grpBmp, grp.adjustment)
          } else grpBmp
          val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = (grp.opacity * 255f).roundToInt().coerceIn(0, 255)
            applyBlendMode(this, grp.blendMode)
          }
          canvas.drawBitmap(outGrp, 0f, 0f, p)
          if (outGrp !== grpBmp) outGrp.recycle()
          grpBmp.recycle()
        }
      }
    }

    return bitmap
  }

  private fun compositeLayerListWithClipping(
    context: Context?,
    targetCanvas: Canvas,
    layersBottomToTop: List<Layer>,
    paperWidth: Int,
    paperHeight: Int,
    outWidth: Int,
    outHeight: Int,
    paperTexture: PaperTextureType,
    bgColorArgb: Int
  ) {
    var lastBaseBmp: Bitmap? = null
    for (layer in layersBottomToTop) {
      val layerBmp = renderSingleLayerBitmap(
        context = context,
        layer = layer,
        paperWidth = paperWidth,
        paperHeight = paperHeight,
        outWidth = outWidth,
        outHeight = outHeight,
        paperTexture = paperTexture,
        bgColorArgb = bgColorArgb
      ) ?: continue

      if (layer.isClippingMask && lastBaseBmp != null) {
        val masked = Bitmap.createBitmap(outWidth, outHOrSafe(outHeight), Bitmap.Config.ARGB_8888)
        val mc = Canvas(masked)
        mc.drawBitmap(layerBmp, 0f, 0f, null)
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        }
        mc.drawBitmap(lastBaseBmp, 0f, 0f, maskPaint)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
          alpha = (layer.opacity * 255f).roundToInt().coerceIn(0, 255)
          applyBlendMode(this, layer.blendMode)
        }
        targetCanvas.drawBitmap(masked, 0f, 0f, p)
        masked.recycle()
        layerBmp.recycle()
      } else {
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
          alpha = (layer.opacity * 255f).roundToInt().coerceIn(0, 255)
          applyBlendMode(this, layer.blendMode)
        }
        targetCanvas.drawBitmap(layerBmp, 0f, 0f, p)
        lastBaseBmp?.recycle()
        lastBaseBmp = layerBmp
      }
    }
    lastBaseBmp?.recycle()
  }

  private fun outHOrSafe(h: Int): Int = h.coerceAtLeast(1)

  /**
   * Returns whether a layer belongs in exported image/PDF/PSD output.
   * Excludes tracing guides and tracing references unless explicitly opted-in.
   */
  fun shouldExportLayer(layer: Layer): Boolean {
    if (layer.type == LayerType.BACKGROUND) return false
    if (layer.isGroup) return false
    if (layer.isTracingReference && !layer.includeRefInExport) return false
    if (layer.type == LayerType.TEXT && layer.isTracingGuide) return false
    return true
  }

  /**
   * Renders a single non-group layer (with its strokes/fills/image/text/shape and non-destructive
   * adjustment baked in, at alpha=1.0 so caller/PSD controls layer opacity & blend mode).
   */
  fun renderSingleLayerBitmap(
    context: Context?,
    layer: Layer,
    paperWidth: Int,
    paperHeight: Int,
    outWidth: Int = paperWidth,
    outHeight: Int = paperHeight,
    paperTexture: PaperTextureType = PaperTextureType.COLD_PRESS,
    bgColorArgb: Int = android.graphics.Color.WHITE
  ): Bitmap? {
    if (!shouldExportLayer(layer)) return null
    val safeSrcW = paperWidth.coerceAtLeast(1)
    val safeSrcH = paperHeight.coerceAtLeast(1)
    val outW = outWidth.coerceAtLeast(1)
    val outH = outHeight.coerceAtLeast(1)
    val scale = outW.toFloat() / safeSrcW.toFloat()

    val rawBmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val c = Canvas(rawBmp)

    when (layer.type) {
      LayerType.DRAWING -> {
        if (layer.strokes.isEmpty()) {
          rawBmp.recycle()
          return null
        }
        GalleryExporter.renderStrokesToCanvas(
          canvas = c,
          strokes = layer.strokes,
          scale = scale,
          count = layer.strokes.size,
          layerAlpha = 1.0f,
          paperTexture = paperTexture,
          eraseAsClear = true,
          eraserColor = bgColorArgb
        )
      }
      LayerType.IMAGE -> {
        val composeBmp = layer.imageBitmap
        if (composeBmp == null) {
          rawBmp.recycle()
          return null
        }
        val baseAndroid = composeBmp.asAndroidBitmap()
        val origW = if (layer.imageOriginalWidth > 0f) layer.imageOriginalWidth else baseAndroid.width.toFloat()
        val origH = if (layer.imageOriginalHeight > 0f) layer.imageOriginalHeight else baseAndroid.height.toFloat()
        val baseFit = (safeSrcW.toFloat() / origW).coerceAtMost(safeSrcH.toFloat() / origH)
        val targetW = (origW * baseFit * layer.imageScale * scale).coerceAtLeast(2f)
        val targetH = (origH * baseFit * layer.imageScale * scale).coerceAtLeast(2f)
        val cx = outW / 2f + layer.imageOffsetX * scale
        val cy = outH / 2f + layer.imageOffsetY * scale

        c.save()
        c.rotate(layer.imageRotation, cx, cy)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        c.drawBitmap(
          baseAndroid,
          null,
          RectF(cx - targetW / 2f, cy - targetH / 2f, cx + targetW / 2f, cy + targetH / 2f),
          paint
        )
        c.restore()
      }
      LayerType.TEXT -> {
        if (layer.text.isBlank()) {
          rawBmp.recycle()
          return null
        }
        val typeface = try {
          context?.let { ResourcesCompat.getFont(it, layer.textFontStyle.fontResId) } ?: Typeface.DEFAULT
        } catch (_: Exception) {
          Typeface.DEFAULT
        }
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
          color = layer.textColor.toArgb()
          textSize = (layer.textSize * scale).coerceAtLeast(10f)
          this.typeface = typeface
          style = if (layer.isOutlineMode) Paint.Style.STROKE else Paint.Style.FILL
          strokeWidth = if (layer.isOutlineMode) (2.2f * scale).coerceAtLeast(1f) else 0f
        }
        val maxTextW = (outW * 0.88f).roundToInt().coerceAtLeast(32)
        val align = if (layer.textAlignCenter) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL
        val layout = StaticLayout.Builder.obtain(layer.text, 0, layer.text.length, tp, maxTextW)
          .setAlignment(align)
          .setLineSpacing(0f, layer.textLineSpacing.coerceIn(0.8f, 3f))
          .build()
        c.save()
        val tx = (outW - layout.width) / 2f + layer.textOffsetX * scale
        val ty = (outH - layout.height) / 2f + layer.textOffsetY * scale
        c.translate(tx, ty)
        layout.draw(c)
        c.restore()
      }
      LayerType.SHAPE -> {
        val cx = outW / 2f + layer.offsetX * scale
        val cy = outH / 2f + layer.offsetY * scale
        val w = (minOf(outW, outH) * 0.42f * layer.scale).coerceAtLeast(12f)
        val h = w
        val rect = RectF(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = layer.shapeFill.toArgb()
          style = Paint.Style.FILL
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = layer.shapeStroke.toArgb()
          style = Paint.Style.STROKE
          strokeWidth = (4f * scale).coerceAtLeast(1.5f)
        }
        c.save()
        c.rotate(layer.rotation, cx, cy)
        when (layer.shapeType) {
          ShapeType.RECTANGLE -> {
            c.drawRect(rect, fillPaint)
            c.drawRect(rect, strokePaint)
          }
          ShapeType.ROUNDED_RECT -> {
            val r = w * 0.14f
            c.drawRoundRect(rect, r, r, fillPaint)
            c.drawRoundRect(rect, r, r, strokePaint)
          }
          ShapeType.CIRCLE -> {
            c.drawOval(rect, fillPaint)
            c.drawOval(rect, strokePaint)
          }
          ShapeType.LINE -> {
            c.drawLine(rect.left, cy, rect.right, cy, strokePaint)
          }
          ShapeType.STAR -> {
            val path = android.graphics.Path()
            val outerR = w / 2f
            val innerR = outerR * 0.45f
            for (i in 0 until 10) {
              val ang = Math.toRadians((-90.0 + i * 36.0))
              val r = if (i % 2 == 0) outerR else innerR
              val px = cx + cos(ang).toFloat() * r
              val py = cy + sin(ang).toFloat() * r
              if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            c.drawPath(path, fillPaint)
            c.drawPath(path, strokePaint)
          }
        }
        c.restore()
      }
      LayerType.BACKGROUND -> {
        rawBmp.recycle()
        return null
      }
    }

    return if (!layer.adjustment.isIdentity) {
      val adj = LayerAdjustmentEngine.applyAdjustmentsToBitmap(rawBmp, layer.adjustment)
      if (adj !== rawBmp) rawBmp.recycle()
      adj
    } else {
      rawBmp
    }
  }

  /**
   * Sanitizes a Bangla/Unicode draft title for safe filenames across MediaStore/SAF/FAT32.
   * Strips illegal path characters while preserving readable Bangla/Arabic/Latin script.
   */
  fun sanitizeBanglaFileName(title: String, extension: String): String {
    val cleanExt = extension.trim().trimStart('.').lowercase()
    val stripped = title
      .trim()
      .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
      .replace(Regex("\\s+"), "_")
      .trim('_', '.')
      .take(48)
    val base = stripped.ifBlank { "akibuki_art" }
    return if (cleanExt.isNotEmpty()) "$base.$cleanExt" else base
  }

  /**
   * Appends " (2)", " (3)", ... when [desiredFileName] already exists in [existingNames].
   */
  fun resolveUniqueFileName(desiredFileName: String, existingNames: Set<String>): String {
    val lowerSet = existingNames.map { it.lowercase() }.toSet()
    if (desiredFileName.lowercase() !in lowerSet) return desiredFileName
    val dot = desiredFileName.lastIndexOf('.')
    val base = if (dot > 0) desiredFileName.substring(0, dot) else desiredFileName
    val ext = if (dot > 0) desiredFileName.substring(dot) else ""
    var n = 2
    while (n < 9999) {
      val candidate = "${base}_($n)$ext"
      if (candidate.lowercase() !in lowerSet) return candidate
      n++
    }
    return "${base}_${System.currentTimeMillis()}$ext"
  }
}
