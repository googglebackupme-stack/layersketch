package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import com.example.model.ScanCleanupParams
import com.example.model.ScanOutputMode
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * 100% offline, on-device paper sketch scanner engine.
 *
 * Pipeline:
 * 1. Safe downsampled decoding (respects memory & max canvas resolution).
 * 2. Automatic paper-corner quad detection using adaptive bright-region bounds with safe fallback.
 * 3. Perspective straightening via homography [Matrix.setPolyToPoly].
 * 4. Illumination/shadow leveling (local background division removes uneven desk lighting & stains).
 * 5. Paper whitening + line darkness contrast enhancement.
 * 6. Two output modes:
 *    - [ScanOutputMode.LINE_ART]: genuine transparent background with smooth anti-aliased gray-level
 *      alpha preserving fine calligraphy tapering and pencil shading (NOT harsh 1-bit thresholding!).
 *    - [ScanOutputMode.PHOTO]: cleaned full-color photo on crisp balanced white paper.
 */
object SketchScanEngine {

  /**
   * Decodes an image Uri safely to at most [maxDim] px on the longest side.
   */
  fun loadDownsampledBitmap(context: Context, uri: Uri, maxDim: Int = 1600): Bitmap? {
    return try {
      val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, boundsOpts)
      }
      if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

      var sample = 1
      val longest = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
      while (longest / sample > maxDim * 2) {
        sample *= 2
      }
      val decodeOpts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
      }
      val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, decodeOpts)
      } ?: return null

      val curLongest = maxOf(decoded.width, decoded.height)
      if (curLongest <= maxDim) {
        decoded
      } else {
        val ratio = maxDim.toFloat() / curLongest.toFloat()
        val nw = (decoded.width * ratio).roundToInt().coerceAtLeast(32)
        val nh = (decoded.height * ratio).roundToInt().coerceAtLeast(32)
        val scaled = Bitmap.createScaledBitmap(decoded, nw, nh, true)
        if (scaled !== decoded) decoded.recycle()
        scaled
      }
    } catch (_: Exception) {
      null
    }
  }

  /**
   * Detects 4 normalized corner points [TL, TR, BR, BL] (in 0..1 image coordinates)
   * of a paper sheet on a darker desk surface. Falls back cleanly to a subtle inset quad.
   */
  fun detectPaperCornersNormalized(bitmap: Bitmap): List<Offset> {
    val fallback = listOf(
      Offset(0.06f, 0.06f),
      Offset(0.94f, 0.06f),
      Offset(0.94f, 0.94f),
      Offset(0.06f, 0.94f)
    )
    val w = bitmap.width
    val h = bitmap.height
    if (w < 40 || h < 40) return fallback

    // Work on a compact grid for instant detection
    val gw = 96
    val gh = ((h.toFloat() / w.toFloat()) * gw).roundToInt().coerceIn(48, 128)
    val small = Bitmap.createScaledBitmap(bitmap, gw, gh, true)
    val pixels = IntArray(gw * gh)
    small.getPixels(pixels, 0, gw, 0, 0, gw, gh)
    if (small !== bitmap) small.recycle()

    val luma = FloatArray(gw * gh)
    var sum = 0.0
    for (i in pixels.indices) {
      val c = pixels[i]
      val r = (c ushr 16) and 0xFF
      val g = (c ushr 8) and 0xFF
      val b = c and 0xFF
      val y = 0.299f * r + 0.587f * g + 0.114f * b
      luma[i] = y
      sum += y
    }
    val mean = (sum / pixels.size).toFloat()
    val threshold = (mean * 1.06f).coerceIn(115f, 205f)

    // Find extremal bright pixels approximating TL, TR, BR, BL paper corners
    var bestTL = Offset(0.06f, 0.06f)
    var bestTR = Offset(0.94f, 0.06f)
    var bestBR = Offset(0.94f, 0.94f)
    var bestBL = Offset(0.06f, 0.94f)
    var scoreTL = Float.MAX_VALUE
    var scoreTR = Float.MAX_VALUE
    var scoreBR = Float.MAX_VALUE
    var scoreBL = Float.MAX_VALUE
    var brightCount = 0

    for (y in 2 until gh - 2) {
      for (x in 2 until gw - 2) {
        val v = luma[y * gw + x]
        if (v < threshold) continue
        // Confirm at least 2 bright neighbors so specular dust specks are ignored
        val nb = (if (luma[y * gw + (x - 1)] >= threshold) 1 else 0) +
          (if (luma[y * gw + (x + 1)] >= threshold) 1 else 0) +
          (if (luma[(y - 1) * gw + x] >= threshold) 1 else 0) +
          (if (luma[(y + 1) * gw + x] >= threshold) 1 else 0)
        if (nb < 2) continue
        brightCount++

        val xn = x.toFloat() / (gw - 1).toFloat()
        val yn = y.toFloat() / (gh - 1).toFloat()
        val dTL = hypot(xn, yn)
        val dTR = hypot(1f - xn, yn)
        val dBR = hypot(1f - xn, 1f - yn)
        val dBL = hypot(xn, 1f - yn)

        if (dTL < scoreTL) { scoreTL = dTL; bestTL = Offset(xn, yn) }
        if (dTR < scoreTR) { scoreTR = dTR; bestTR = Offset(xn, yn) }
        if (dBR < scoreBR) { scoreBR = dBR; bestBR = Offset(xn, yn) }
        if (dBL < scoreBL) { scoreBL = dBL; bestBL = Offset(xn, yn) }
      }
    }

    // Require a reasonable bright region area before accepting auto-detection
    val areaFrac = brightCount.toFloat() / (gw * gh).toFloat()
    if (areaFrac < 0.14f || areaFrac > 0.96f) return fallback

    val topW = hypot(bestTR.x - bestTL.x, bestTR.y - bestTL.y)
    val leftH = hypot(bestBL.x - bestTL.x, bestBL.y - bestTL.y)
    if (topW < 0.25f || leftH < 0.25f) return fallback

    return listOf(bestTL, bestTR, bestBR, bestBL)
  }

  /**
   * Perspective-warps the selected quad [TL, TR, BR, BL] (normalized 0..1) into a flat rectangle.
   */
  fun perspectiveWarpQuad(
    source: Bitmap,
    cornersNormalized: List<Offset>,
    maxOutDim: Int = 1600
  ): Bitmap {
    if (cornersNormalized.size != 4) return source.copy(Bitmap.Config.ARGB_8888, false)
    val sw = source.width.toFloat()
    val sh = source.height.toFloat()
    val tl = Offset(cornersNormalized[0].x.coerceIn(0f, 1f) * sw, cornersNormalized[0].y.coerceIn(0f, 1f) * sh)
    val tr = Offset(cornersNormalized[1].x.coerceIn(0f, 1f) * sw, cornersNormalized[1].y.coerceIn(0f, 1f) * sh)
    val br = Offset(cornersNormalized[2].x.coerceIn(0f, 1f) * sw, cornersNormalized[2].y.coerceIn(0f, 1f) * sh)
    val bl = Offset(cornersNormalized[3].x.coerceIn(0f, 1f) * sw, cornersNormalized[3].y.coerceIn(0f, 1f) * sh)

    val topW = hypot(tr.x - tl.x, tr.y - tl.y)
    val botW = hypot(br.x - bl.x, br.y - bl.y)
    val leftH = hypot(bl.x - tl.x, bl.y - tl.y)
    val rightH = hypot(br.x - tr.x, br.y - tr.y)

    var outW = maxOf(topW, botW).roundToInt().coerceAtLeast(64)
    var outH = maxOf(leftH, rightH).roundToInt().coerceAtLeast(64)
    val longest = maxOf(outW, outH)
    if (longest > maxOutDim) {
      val s = maxOutDim.toFloat() / longest.toFloat()
      outW = (outW * s).roundToInt().coerceAtLeast(64)
      outH = (outH * s).roundToInt().coerceAtLeast(64)
    }

    val srcPts = floatArrayOf(tl.x, tl.y, tr.x, tr.y, br.x, br.y, bl.x, bl.y)
    val dstPts = floatArrayOf(0f, 0f, outW.toFloat(), 0f, outW.toFloat(), outH.toFloat(), 0f, outH.toFloat())
    val matrix = Matrix()
    val ok = matrix.setPolyToPoly(srcPts, 0, dstPts, 0, 4)
    if (!ok) {
      return Bitmap.createScaledBitmap(source, outW, outH, true)
    }
    val outBmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(outBmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    canvas.drawBitmap(source, matrix, paint)
    return outBmp
  }

  /**
   * Cleans a perspective-corrected paper photo offline:
   * - Removes uneven desk shadows/stains using a coarse local illumination map division.
   * - Whitens paper background while keeping graphite, pen ink, and calligraphy edges intact.
   * - In [ScanOutputMode.LINE_ART], produces genuine transparent background with smooth
   *   anti-aliased gray-level alpha (never harsh 1-bit thresholding).
   */
  fun cleanupSketchBitmap(
    source: Bitmap,
    params: ScanCleanupParams
  ): Bitmap {
    val w = source.width
    val h = source.height
    if (w <= 0 || h <= 0) return source.copy(Bitmap.Config.ARGB_8888, false)

    val srcPixels = IntArray(w * h)
    source.getPixels(srcPixels, 0, w, 0, 0, w, h)

    // Build smooth illumination map (coarse blurred brightness field representing paper shadows)
    val illScale = 8
    val iw = (w / illScale).coerceAtLeast(8)
    val ih = (h / illScale).coerceAtLeast(8)
    val small = Bitmap.createScaledBitmap(source, iw, ih, true)
    val smallPx = IntArray(iw * ih)
    small.getPixels(smallPx, 0, iw, 0, 0, iw, ih)
    if (small !== source) small.recycle()

    val illBlurred = LayerAdjustmentEngine.boxBlurPremultiplied(smallPx, iw, ih, radius = 3, passes = 2)
    val illLuma = FloatArray(iw * ih)
    for (i in illBlurred.indices) {
      val c = illBlurred[i]
      val r = (c ushr 16) and 0xFF
      val g = (c ushr 8) and 0xFF
      val b = c and 0xFF
      // Bias slightly upward so dark ink clusters don't darken the estimated paper illumination
      illLuma[i] = (0.299f * r + 0.587f * g + 0.114f * b).coerceIn(45f, 255f)
    }

    val shadowAmt = params.shadowRemoval.coerceIn(0f, 1f)
    val whiteAmt = params.whiteBalance.coerceIn(0f, 1f)
    val darkAmt = params.lineDarkness.coerceIn(0f, 1f)

    // Smooth white threshold & dark ink anchor for anti-aliased gray-level line extraction
    val whiteFloor = 0.96f - whiteAmt * 0.20f  // ~0.76..0.96 normalized paper luminance
    val blackCeil = 0.18f + darkAmt * 0.30f    // ~0.18..0.48 normalized dark ink cutoff
    val contrastGamma = 0.75f + darkAmt * 1.15f

    val dstPixels = IntArray(w * h)
    for (y in 0 until h) {
      val iy = ((y.toFloat() / h) * (ih - 1)).toInt().coerceIn(0, ih - 1)
      val rowOff = y * w
      val illOff = iy * iw
      for (x in 0 until w) {
        val ix = ((x.toFloat() / w) * (iw - 1)).toInt().coerceIn(0, iw - 1)
        val localBg = illLuma[illOff + ix]
        val blendBg = 255f * (1f - shadowAmt) + localBg * shadowAmt
        val gain = (248f / blendBg.coerceAtLeast(45f)).coerceIn(0.85f, 3.2f)

        val c = srcPixels[rowOff + x]
        val origR = (c ushr 16) and 0xFF
        val origG = (c ushr 8) and 0xFF
        val origB = c and 0xFF

        // Shadow-leveled RGB
        val levR = (origR * gain).coerceIn(0f, 255f)
        val levG = (origG * gain).coerceIn(0f, 255f)
        val levB = (origB * gain).coerceIn(0f, 255f)
        val lumNorm = (0.299f * levR + 0.587f * levG + 0.114f * levB) / 255f

        if (params.mode == ScanOutputMode.LINE_ART) {
          // Smooth anti-aliased alpha curve: paper -> 0 alpha, shading -> partial alpha, ink -> opaque
          val span = (whiteFloor - blackCeil).coerceAtLeast(0.08f)
          val rawInk = ((whiteFloor - lumNorm) / span).coerceIn(0f, 1f)
          val smoothInk = Math.pow(rawInk.toDouble(), (1.0 / contrastGamma).coerceIn(0.45, 1.8)).toFloat()
          val alpha = (smoothInk * 255f).roundToInt().coerceIn(0, 255)
          if (alpha <= 2) {
            dstPixels[rowOff + x] = 0
          } else {
            // Subtle warm-neutral charcoal/ink tone preserving natural pencil shading richness
            val shade = ((1f - smoothInk * 0.92f) * 85f).roundToInt().coerceIn(14, 96)
            dstPixels[rowOff + x] = (alpha shl 24) or (shade shl 16) or (shade shl 8) or shade
          }
        } else {
          // PHOTO mode: crisp white paper balance while preserving original ink & color hues
          val stretch = ((lumNorm - (0.04f * darkAmt)) / (whiteFloor - 0.04f * darkAmt).coerceAtLeast(0.25f)).coerceIn(0f, 1f)
          val lScale = if (lumNorm > 0.01f) stretch / lumNorm else 1f
          val outR = (levR * lScale).roundToInt().coerceIn(0, 255)
          val outG = (levG * lScale).roundToInt().coerceIn(0, 255)
          val outB = (levB * lScale).roundToInt().coerceIn(0, 255)
          dstPixels[rowOff + x] = (0xFF shl 24) or (outR shl 16) or (outG shl 8) or outB
        }
      }
    }

    val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    result.setPixels(dstPixels, 0, w, 0, 0, w, h)
    return result
  }
}
