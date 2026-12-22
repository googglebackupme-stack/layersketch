package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.OutroCardConfig
import com.example.model.OverlayFontStyle
import com.example.model.PipCorner
import com.example.model.ReelHookConfig
import com.example.model.ReelTimingCalculator
import com.example.model.ReferencePipConfig
import kotlin.math.max
import kotlin.math.min

/**
 * Shared Reels/Shorts visual overlay renderer & animation math used identically by
 * both GalleryExporter (MP4 Android Canvas) and RecordingPlaybackDialog (Compose preview).
 */
object ReelsOverlayRenderer {

  private val typefaceCache = mutableMapOf<OverlayFontStyle, Typeface>()

  fun getFontResId(style: OverlayFontStyle): Int = when (style) {
    OverlayFontStyle.HIND_SILIGURI -> R.font.hind_siliguri
    OverlayFontStyle.TIRO_BANGLA -> R.font.tiro_bangla
    OverlayFontStyle.GALADA -> R.font.galada
    OverlayFontStyle.DANCING_SCRIPT -> R.font.dancing_script
    OverlayFontStyle.CAVEAT -> R.font.caveat
    OverlayFontStyle.PLAYFAIR_DISPLAY -> R.font.playfair_display
  }

  fun getComposeFontFamily(style: OverlayFontStyle): FontFamily {
    return try {
      FontFamily(Font(getFontResId(style), FontWeight.Normal))
    } catch (_: Exception) {
      FontFamily.Default
    }
  }

  fun getTypeface(context: Context, style: OverlayFontStyle): Typeface {
    typefaceCache[style]?.let { return it }
    val loaded = try {
      ResourcesCompat.getFont(context, getFontResId(style)) ?: Typeface.DEFAULT_BOLD
    } catch (_: Exception) {
      Typeface.DEFAULT_BOLD
    }
    typefaceCache[style] = loaded
    return loaded
  }

  /**
   * Resolves a human-readable display name for a SAF-picked audio/image URI.
   */
  fun queryDisplayName(context: Context, uri: Uri): String? {
    return try {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
          val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          if (idx >= 0) cursor.getString(idx) else null
        } else null
      }
    } catch (_: Exception) {
      null
    }
  }

  /**
   * Safely loads a downsampled Bitmap from a Photo Picker URI to avoid OOM errors.
   */
  fun loadDownsampledBitmap(context: Context, uriString: String?, maxDim: Int = 512): Bitmap? {
    if (uriString.isNullOrBlank()) return null
    return try {
      val uri = Uri.parse(uriString)
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, bounds)
      }
      if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

      var sampleSize = 1
      val largest = max(bounds.outWidth, bounds.outHeight)
      while (largest / sampleSize > maxDim) {
        sampleSize *= 2
      }
      val opts = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
      }
      context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, opts)
      }
    } catch (_: Exception) {
      null
    }
  }

  // =====================================================================
  // SHARED TIMING & EASING MATH
  // =====================================================================

  fun easeOutCubic(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    val inv = 1f - x
    return 1f - inv * inv * inv
  }

  fun smoothStep(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
  }

  /**
   * Returns (alpha, zoomScale, flashGlowAlpha) for the 1-second finished artwork flash hook.
   * [hookFrac] in [0f..1f] over HOOK_FLASH_SECONDS.
   */
  fun hookFlashState(hookFrac: Float): Triple<Float, Float, Float> {
    val u = hookFrac.coerceIn(0f, 1f)
    // Zoom gently settles 1.06x -> 1.00x
    val zoom = 1.06f - 0.06f * easeOutCubic(u)
    // Crisp artwork alpha holds through 72% then softly dissolves into blank paper
    val artAlpha = if (u < 0.72f) 1.0f else (1.0f - smoothStep((u - 0.72f) / 0.28f))
    // Subtle camera shutter flash right at start (0..0.22) and quick whip at handoff (0.76..0.96)
    val startFlash = if (u < 0.22f) (1f - easeOutCubic(u / 0.22f)) * 0.45f else 0f
    val exitFlash = if (u in 0.76f..0.96f) {
      val e = (u - 0.76f) / 0.20f
      kotlin.math.sin(e * Math.PI).toFloat() * 0.30f
    } else 0f
    return Triple(artAlpha.coerceIn(0f, 1f), zoom, (startFlash + exitFlash).coerceIn(0f, 0.55f))
  }

  /**
   * Returns (alpha, translateYFraction) for the animated opening hook title overlay.
   * [drawElapsedSec] is seconds elapsed since drawing started.
   */
  fun titleHookState(drawElapsedSec: Float): Pair<Float, Float> {
    val dur = ReelTimingCalculator.TITLE_OVERLAY_SECONDS
    if (drawElapsedSec < 0f || drawElapsedSec > dur) return 0f to 0f
    val alpha = when {
      drawElapsedSec < 0.35f -> easeOutCubic(drawElapsedSec / 0.35f)
      drawElapsedSec > dur - 0.45f -> 1f - smoothStep((drawElapsedSec - (dur - 0.45f)) / 0.45f)
      else -> 1f
    }
    val slideFrac = when {
      drawElapsedSec < 0.40f -> (1f - easeOutCubic(drawElapsedSec / 0.40f)) * 0.35f
      drawElapsedSec > dur - 0.45f -> -smoothStep((drawElapsedSec - (dur - 0.45f)) / 0.45f) * 0.18f
      else -> 0f
    }
    return alpha.coerceIn(0f, 1f) to slideFrac
  }

  /**
   * Returns gentle Ken Burns zoom multiplier [1.00x .. 1.08x] during the 10-second final hold.
   */
  fun finalHoldKenBurnsZoom(holdFrac: Float, enableMotion: Boolean): Float {
    if (!enableMotion) return 1.0f
    return 1.0f + 0.08f * smoothStep(holdFrac.coerceIn(0f, 1f))
  }

  /**
   * Returns (alpha, slideUpFraction) for the Outro Signature & Follow CTA card during the 10s hold.
   */
  fun outroCardState(holdElapsedSec: Float): Pair<Float, Float> {
    if (holdElapsedSec < 0.25f) return 0f to 0.45f
    val u = ((holdElapsedSec - 0.25f) / 0.70f).coerceIn(0f, 1f)
    val eased = easeOutCubic(u)
    return eased to (1f - eased) * 0.45f
  }

  /**
   * Returns normalized sweep progress [0..1] over the first LIGHT_SWEEP_SECONDS of the final hold,
   * or -1f when inactive.
   */
  fun lightSweepProgress(holdElapsedSec: Float, enabled: Boolean): Float {
    if (!enabled) return -1f
    val dur = ReelTimingCalculator.LIGHT_SWEEP_SECONDS
    if (holdElapsedSec < 0f || holdElapsedSec > dur) return -1f
    return smoothStep(holdElapsedSec / dur)
  }

  // =====================================================================
  // ANDROID CANVAS (MP4 EXPORT)
  // =====================================================================

  /**
   * Sweeps a soft, warm golden-white diagonal shimmer beam across the finished paper sheet.
   * Should be called while clipped inside the paper bounds.
   */
  fun drawLightSweepToCanvas(
    canvas: Canvas,
    paperW: Float,
    paperH: Float,
    sweepProgress: Float
  ) {
    if (sweepProgress < 0f || sweepProgress > 1f) return
    val intensity = kotlin.math.sin(sweepProgress * Math.PI).toFloat().coerceIn(0f, 1f)
    if (intensity <= 0.01f) return
    val beamW = (paperW * 0.38f).coerceAtLeast(60f)
    val travel = paperW + paperH + beamW * 1.4f
    val centerX = -paperH * 0.45f - beamW * 0.6f + sweepProgress * travel
    val centerY = paperH * 0.5f

    canvas.save()
    canvas.rotate(24f, centerX, centerY)
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = LinearGradient(
        centerX - beamW / 2f, 0f,
        centerX + beamW / 2f, 0f,
        intArrayOf(
          android.graphics.Color.argb(0, 255, 248, 225),
          android.graphics.Color.argb((intensity * 85f).toInt(), 255, 244, 210),
          android.graphics.Color.argb((intensity * 135f).toInt(), 255, 255, 255),
          android.graphics.Color.argb((intensity * 65f).toInt(), 255, 238, 195),
          android.graphics.Color.argb(0, 255, 248, 225)
        ),
        floatArrayOf(0f, 0.28f, 0.50f, 0.72f, 1f),
        Shader.TileMode.CLAMP
      )
    }
    canvas.drawRect(centerX - beamW / 2f, -paperH * 0.6f, centerX + beamW / 2f, paperH * 1.6f, p)
    canvas.restore()
  }

  /**
   * Compose DrawScope twin of [drawLightSweepToCanvas] for exact 1:1 live preview.
   */
  fun drawLightSweepToDrawScope(
    drawScope: DrawScope,
    paperW: Float,
    paperH: Float,
    sweepProgress: Float
  ) {
    if (sweepProgress < 0f || sweepProgress > 1f) return
    val intensity = kotlin.math.sin(sweepProgress * Math.PI).toFloat().coerceIn(0f, 1f)
    if (intensity <= 0.01f) return
    val beamW = (paperW * 0.38f).coerceAtLeast(30f)
    val travel = paperW + paperH + beamW * 1.4f
    val centerX = -paperH * 0.45f - beamW * 0.6f + sweepProgress * travel
    val centerY = paperH * 0.5f

    drawScope.rotate(24f, pivot = Offset(centerX, centerY)) {
      drawRect(
        brush = Brush.horizontalGradient(
          0.0f to Color.Transparent,
          0.28f to Color(0xFFFFF4D2).copy(alpha = intensity * 0.32f),
          0.50f to Color.White.copy(alpha = intensity * 0.52f),
          0.72f to Color(0xFFFFEEC3).copy(alpha = intensity * 0.25f),
          1.0f to Color.Transparent,
          startX = centerX - beamW / 2f,
          endX = centerX + beamW / 2f
        ),
        topLeft = Offset(centerX - beamW / 2f, -paperH * 0.6f),
        size = Size(beamW, paperH * 2.2f)
      )
    }
  }

  fun drawFlashOverlayToCanvas(canvas: Canvas, width: Int, height: Int, flashAlpha: Float) {
    if (flashAlpha <= 0.01f) return
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.FILL
      color = android.graphics.Color.argb((flashAlpha.coerceIn(0f, 0.7f) * 255).toInt(), 255, 252, 245)
    }
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), p)
  }

  fun drawReferencePipToCanvas(
    canvas: Canvas,
    frameW: Int,
    frameH: Int,
    pipBitmap: Bitmap?,
    config: ReferencePipConfig,
    alphaMultiplier: Float = 1.0f
  ) {
    if (!config.enabled || pipBitmap == null || alphaMultiplier <= 0.02f) return
    val safeAlpha = alphaMultiplier.coerceIn(0f, 1f)
    val pipW = frameW * config.size.widthFraction
    val aspect = pipBitmap.height.toFloat() / pipBitmap.width.toFloat().coerceAtLeast(1f)
    val pipH = (pipW * aspect).coerceIn(pipW * 0.65f, pipW * 1.45f)
    val margin = frameW * 0.038f
    val borderPad = (frameW * 0.008f).coerceAtLeast(3f)
    val radius = (frameW * 0.022f).coerceIn(6f, 18f)

    val cardW = pipW + borderPad * 2
    val cardH = pipH + borderPad * 2
    val left = when (config.corner) {
      PipCorner.TOP_LEFT, PipCorner.BOTTOM_LEFT -> margin
      PipCorner.TOP_RIGHT, PipCorner.BOTTOM_RIGHT -> frameW - cardW - margin
    }
    val top = when (config.corner) {
      PipCorner.TOP_LEFT, PipCorner.TOP_RIGHT -> margin
      PipCorner.BOTTOM_LEFT, PipCorner.BOTTOM_RIGHT -> frameH - cardH - margin
    }

    // Soft drop shadow
    val shPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.argb((safeAlpha * 95).toInt(), 10, 14, 22)
    }
    canvas.drawRoundRect(
      RectF(left + 3f, top + 5f, left + cardW + 3f, top + cardH + 5f),
      radius,
      radius,
      shPaint
    )

    // Crisp white photo border frame
    val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.argb((safeAlpha * 245).toInt(), 255, 255, 255)
    }
    canvas.drawRoundRect(RectF(left, top, left + cardW, top + cardH), radius, radius, framePaint)

    // Clip and center-crop bitmap inside frame
    val innerRect = RectF(left + borderPad, top + borderPad, left + borderPad + pipW, top + borderPad + pipH)
    val innerPath = Path().apply {
      addRoundRect(innerRect, (radius - borderPad).coerceAtLeast(2f), (radius - borderPad).coerceAtLeast(2f), Path.Direction.CW)
    }
    canvas.save()
    canvas.clipPath(innerPath)

    val srcRatio = pipBitmap.width.toFloat() / pipBitmap.height.toFloat().coerceAtLeast(1f)
    val dstRatio = pipW / pipH
    val srcRect = if (srcRatio > dstRatio) {
      val cropW = (pipBitmap.height * dstRatio).toInt()
      val sx = (pipBitmap.width - cropW) / 2
      Rect(sx, 0, sx + cropW, pipBitmap.height)
    } else {
      val cropH = (pipBitmap.width / dstRatio).toInt()
      val sy = (pipBitmap.height - cropH) / 2
      Rect(0, sy, pipBitmap.width, sy + cropH)
    }
    val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
      alpha = (safeAlpha * 255).toInt()
    }
    canvas.drawBitmap(pipBitmap, srcRect, innerRect, bmpPaint)
    canvas.restore()

    // Tiny subtle "REF" badge in top-left of PiP
    val badgeTextSize = (frameW * 0.019f).coerceIn(10f, 16f)
    val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.argb((safeAlpha * 210).toInt(), 15, 23, 42)
    }
    val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.argb((safeAlpha * 255).toInt(), 255, 255, 255)
      textSize = badgeTextSize
      typeface = Typeface.DEFAULT_BOLD
    }
    val bText = "REF"
    val bW = badgeTextPaint.measureText(bText) + badgeTextSize * 1.1f
    val bH = badgeTextSize * 1.55f
    val bLeft = innerRect.left + 6f
    val bTop = innerRect.top + 6f
    canvas.drawRoundRect(RectF(bLeft, bTop, bLeft + bW, bTop + bH), bH * 0.45f, bH * 0.45f, badgePaint)
    canvas.drawText(bText, bLeft + badgeTextSize * 0.55f, bTop + bH * 0.72f, badgeTextPaint)
  }

  fun drawTitleHookOverlayToCanvas(
    context: Context,
    canvas: Canvas,
    frameW: Int,
    frameH: Int,
    config: ReelHookConfig,
    drawElapsedSec: Float
  ) {
    if (!config.enableTitleOverlay || config.titleText.isBlank()) return
    val (alpha, slideFrac) = titleHookState(drawElapsedSec)
    if (alpha <= 0.01f) return

    val text = config.titleText.trim()
    val maxPillW = frameW * 0.84f
    val baseFontSize = (frameW * 0.056f).coerceIn(22f, 48f)
    val tf = getTypeface(context, config.titleFont)

    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.WHITE
      textSize = baseFontSize
      typeface = tf
      textAlign = Paint.Align.CENTER
      setShadowLayer(8f, 0f, 3f, android.graphics.Color.argb(140, 0, 0, 0))
    }

    // Shrink font gracefully if title is long
    var textW = textPaint.measureText(text)
    if (textW > maxPillW - baseFontSize * 1.4f && textW > 0f) {
      val shrink = ((maxPillW - baseFontSize * 1.4f) / textW).coerceIn(0.55f, 1f)
      textPaint.textSize = baseFontSize * shrink
      textW = textPaint.measureText(text)
    }

    val fontMetrics = textPaint.fontMetrics
    val textH = fontMetrics.descent - fontMetrics.ascent
    val padH = textPaint.textSize * 0.85f
    val padV = textPaint.textSize * 0.48f
    val pillW = (textW + padH * 2).coerceAtMost(maxPillW)
    val pillH = textH + padV * 2

    val cx = frameW / 2f
    val baseCenterY = frameH * 0.22f
    val cy = baseCenterY + slideFrac * frameH * 0.08f
    val rect = RectF(cx - pillW / 2f, cy - pillH / 2f, cx + pillW / 2f, cy + pillH / 2f)

    // Translucent dark glass pill
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.argb((alpha * 185).toInt(), 15, 23, 42)
    }
    canvas.drawRoundRect(rect, pillH * 0.5f, pillH * 0.5f, bgPaint)

    // Subtle warm golden rim highlight
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = (frameW * 0.003f).coerceAtLeast(1.5f)
      color = android.graphics.Color.argb((alpha * 150).toInt(), 251, 191, 36)
    }
    canvas.drawRoundRect(rect, pillH * 0.5f, pillH * 0.5f, borderPaint)

    textPaint.alpha = (alpha * 255).toInt()
    val baselineY = cy - (fontMetrics.ascent + fontMetrics.descent) / 2f
    canvas.drawText(text, cx, baselineY, textPaint)
  }

  fun drawOutroFollowCardToCanvas(
    context: Context,
    canvas: Canvas,
    frameW: Int,
    frameH: Int,
    config: OutroCardConfig,
    holdElapsedSec: Float
  ) {
    if (!config.enabled) return
    val name = config.artistName.trim()
    val handle = config.socialHandle.trim()
    val cta = config.ctaText.trim()
    if (name.isEmpty() && handle.isEmpty() && cta.isEmpty()) return

    val (alpha, slideFrac) = outroCardState(holdElapsedSec)
    if (alpha <= 0.01f) return

    val cardW = frameW * 0.86f
    val cardH = (frameW * 0.175f).coerceIn(72f, 130f)
    val left = (frameW - cardW) / 2f
    val baseBottom = frameH - frameH * 0.055f
    val top = baseBottom - cardH + slideFrac * frameH * 0.06f
    val rect = RectF(left, top, left + cardW, top + cardH)
    val radius = cardH * 0.28f

    // Ambient shadow
    val shPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.argb((alpha * 120).toInt(), 5, 8, 16)
    }
    canvas.drawRoundRect(RectF(left, top + 6f, left + cardW, top + cardH + 8f), radius, radius, shPaint)

    // Sleek dark slate glass gradient card
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = LinearGradient(
        left, top, left + cardW, top + cardH,
        intArrayOf(
          android.graphics.Color.argb((alpha * 228).toInt(), 15, 23, 42),
          android.graphics.Color.argb((alpha * 218).toInt(), 30, 41, 59)
        ),
        null,
        Shader.TileMode.CLAMP
      )
    }
    canvas.drawRoundRect(rect, radius, radius, bgPaint)

    // Thin gold/white glass rim
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = (frameW * 0.0028f).coerceAtLeast(1.4f)
      color = android.graphics.Color.argb((alpha * 115).toInt(), 255, 255, 255)
    }
    canvas.drawRoundRect(rect, radius, radius, borderPaint)

    // Left column: Signature artist name + @handle
    val padH = cardW * 0.055f
    val sigFont = getTypeface(context, config.signatureFont)
    val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.argb((alpha * 255).toInt(), 255, 255, 255)
      textSize = (cardH * 0.34f).coerceIn(18f, 36f)
      typeface = sigFont
    }
    val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.argb((alpha * 215).toInt(), 203, 213, 225)
      textSize = (cardH * 0.19f).coerceIn(11f, 20f)
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }

    val ctaAreaW = if (cta.isNotEmpty()) cardW * 0.34f else 0f
    val maxNameW = cardW - padH * 2.4f - ctaAreaW
    if (name.isNotEmpty()) {
      val nw = namePaint.measureText(name)
      if (nw > maxNameW && nw > 0f) {
        namePaint.textSize = (namePaint.textSize * (maxNameW / nw)).coerceAtLeast(12f)
      }
      val ny = if (handle.isNotEmpty()) top + cardH * 0.45f else top + cardH * 0.62f
      canvas.drawText(name, left + padH, ny, namePaint)
    }
    if (handle.isNotEmpty()) {
      val hw = handlePaint.measureText(handle)
      if (hw > maxNameW && hw > 0f) {
        handlePaint.textSize = (handlePaint.textSize * (maxNameW / hw)).coerceAtLeast(10f)
      }
      canvas.drawText(handle, left + padH, top + cardH * 0.77f, handlePaint)
    }

    // Right column: Vibrant Follow CTA pill
    if (cta.isNotEmpty()) {
      val ctaTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb((alpha * 255).toInt(), 255, 255, 255)
        textSize = (cardH * 0.21f).coerceIn(11f, 21f)
        typeface = getTypeface(context, OverlayFontStyle.HIND_SILIGURI)
        textAlign = Paint.Align.CENTER
      }
      val ctaTextW = ctaTextPaint.measureText(cta)
      val ctaPillW = (ctaTextW + cardH * 0.42f).coerceIn(cardW * 0.20f, cardW * 0.33f)
      val ctaPillH = cardH * 0.50f
      val ctaRight = left + cardW - padH * 0.85f
      val ctaLeft = ctaRight - ctaPillW
      val ctaTop = top + (cardH - ctaPillH) / 2f
      val ctaRect = RectF(ctaLeft, ctaTop, ctaRight, ctaTop + ctaPillH)

      val ctaBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
          ctaLeft, ctaTop, ctaRight, ctaTop + ctaPillH,
          intArrayOf(
            android.graphics.Color.argb((alpha * 255).toInt(), 234, 88, 12),
            android.graphics.Color.argb((alpha * 255).toInt(), 217, 119, 6)
          ),
          null,
          Shader.TileMode.CLAMP
        )
      }
      canvas.drawRoundRect(ctaRect, ctaPillH * 0.5f, ctaPillH * 0.5f, ctaBg)

      val fm = ctaTextPaint.fontMetrics
      val ctaBaseY = ctaRect.centerY() - (fm.ascent + fm.descent) / 2f
      canvas.drawText(cta, ctaRect.centerX(), ctaBaseY, ctaTextPaint)
    }
  }

  /**
   * Convenience to compute safe PiP box alignment & fraction for Compose preview rendering.
   */
  fun pipBoundsFraction(pipRatio: Float, widthFraction: Float): Float {
    val safeRatio = pipRatio.coerceIn(0.65f, 1.45f)
    return min(widthFraction * safeRatio, 0.42f)
  }
}
