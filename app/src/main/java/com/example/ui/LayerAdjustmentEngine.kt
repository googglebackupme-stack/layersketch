package com.example.ui

import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import com.example.model.LayerAdjustmentParams
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Alpha-safe layer & group adjustment engine.
 *
 * Design guarantees:
 * - Transparent pixels (alpha == 0) always remain exactly transparent (zero fringe/halo).
 * - Color-only adjustments build a single composed [ColorMatrix] for real-time live preview.
 * - Blur and sharpen operate in premultiplied RGBA space on a background thread so semi-transparent
 *   edges never bleed dark or white halos into artwork.
 */
object LayerAdjustmentEngine {

  /**
   * Builds a composed 4x5 Android [ColorMatrix] preserving alpha verbatim.
   */
  fun buildColorMatrix(params: LayerAdjustmentParams): ColorMatrix {
    val result = ColorMatrix()
    if (!params.hasColorFilter) return result

    // 1. Brightness (-100..100 -> -255..255 offset) & Contrast (-100..100)
    val cFactor = if (params.contrast >= 0f) {
      1f + (params.contrast / 100f) * 2.0f
    } else {
      (1f + (params.contrast / 100f) * 0.85f).coerceAtLeast(0.15f)
    }
    val cOffset = 128f * (1f - cFactor)
    val bOffset = (params.brightness / 100f) * 255f
    val bcMatrix = ColorMatrix(
      floatArrayOf(
        cFactor, 0f, 0f, 0f, cOffset + bOffset,
        0f, cFactor, 0f, 0f, cOffset + bOffset,
        0f, 0f, cFactor, 0f, cOffset + bOffset,
        0f, 0f, 0f, 1f, 0f
      )
    )
    result.postConcat(bcMatrix)

    // 2. Hue shift (-180..180 deg) via luminance-preserving RGB rotation matrix
    if (kotlin.math.abs(params.hueShiftDeg) >= 0.1f) {
      val rad = Math.toRadians(params.hueShiftDeg.toDouble())
      val cosA = cos(rad).toFloat()
      val sinA = sin(rad).toFloat()
      val lwR = 0.213f
      val lwG = 0.715f
      val lwB = 0.072f
      val hueMat = ColorMatrix(
        floatArrayOf(
          lwR + cosA * (1f - lwR) + sinA * (-lwR),
          lwG + cosA * (-lwG) + sinA * (-lwG),
          lwB + cosA * (-lwB) + sinA * (1f - lwB), 0f, 0f,

          lwR + cosA * (-lwR) + sinA * 0.143f,
          lwG + cosA * (1f - lwG) + sinA * 0.140f,
          lwB + cosA * (-lwB) + sinA * (-0.283f), 0f, 0f,

          lwR + cosA * (-lwR) + sinA * (-(1f - lwR)),
          lwG + cosA * (-lwG) + sinA * lwG,
          lwB + cosA * (1f - lwB) + sinA * lwB, 0f, 0f,

          0f, 0f, 0f, 1f, 0f
        )
      )
      result.postConcat(hueMat)
    }

    // 3. Saturation (-100..100 -> 0..2.0)
    if (kotlin.math.abs(params.saturation) >= 0.1f) {
      val sat = (1f + params.saturation / 100f).coerceIn(0f, 2.5f)
      val satMat = ColorMatrix()
      satMat.setSaturation(sat)
      result.postConcat(satMat)
    }

    // 4. Grayscale with blend amount (0..1)
    if (params.grayscaleEnabled && params.grayscaleAmount >= 0.01f) {
      val g = params.grayscaleAmount.coerceIn(0f, 1f)
      val grayMat = ColorMatrix()
      grayMat.setSaturation(1f - g)
      result.postConcat(grayMat)
    }

    // 5. Invert RGB while leaving alpha completely untouched
    if (params.invert) {
      val invMat = ColorMatrix(
        floatArrayOf(
          -1f, 0f, 0f, 0f, 255f,
          0f, -1f, 0f, 0f, 255f,
          0f, 0f, -1f, 0f, 255f,
          0f, 0f, 0f, 1f, 0f
        )
      )
      result.postConcat(invMat)
    }

    return result
  }

  fun buildAdjustmentPaint(params: LayerAdjustmentParams, layerAlpha: Float = 1f): Paint {
    return Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
      alpha = (layerAlpha * 255f).roundToInt().coerceIn(0, 255)
      if (params.hasColorFilter) {
        colorFilter = ColorMatrixColorFilter(buildColorMatrix(params))
      }
    }
  }

  /**
   * Applies the full adjustment pipeline (color matrix, premultiplied-alpha blur,
   * and alpha-safe unsharp mask sharpen) to a bitmap, returning a newly allocated ARGB_8888 bitmap.
   * Safe to call on Dispatchers.Default for large canvases.
   */
  fun applyAdjustmentsToBitmap(
    source: Bitmap,
    params: LayerAdjustmentParams
  ): Bitmap {
    val safe = params.sanitize()
    if (safe.isIdentity) {
      return source.copy(Bitmap.Config.ARGB_8888, false)
    }

    val w = source.width
    val h = source.height
    if (w <= 0 || h <= 0) return source.copy(Bitmap.Config.ARGB_8888, false)

    val pixels = IntArray(w * h)
    source.getPixels(pixels, 0, w, 0, 0, w, h)

    // Step 1: Apply ColorMatrix directly per pixel so alpha == 0 always stays strictly 0x00000000
    // and behavior is deterministic across hardware, software, and JVM/Robolectric canvases.
    if (safe.hasColorFilter) {
      applyColorMatrixInPlace(pixels, buildColorMatrix(safe).array)
    }

    if (!safe.hasSpatialFilter) {
      val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
      result.setPixels(pixels, 0, w, 0, 0, w, h)
      return result
    }

    val blurredResult = if (safe.blurRadius >= 0.05f) {
      val radius = safe.blurRadius.roundToInt().coerceIn(1, 20)
      boxBlurPremultiplied(pixels, w, h, radius, passes = 2)
    } else {
      pixels
    }

    val finalPixels = if (safe.sharpenAmount >= 0.01f) {
      unsharpMaskAlphaSafe(blurredResult, w, h, safe.sharpenAmount.coerceIn(0f, 1f))
    } else {
      blurredResult
    }

    val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    result.setPixels(finalPixels, 0, w, 0, 0, w, h)
    return result
  }

  private fun applyColorMatrixInPlace(pixels: IntArray, m: FloatArray) {
    val m0 = m[0]; val m1 = m[1]; val m2 = m[2]; val m3 = m[3]; val m4 = m[4]
    val m5 = m[5]; val m6 = m[6]; val m7 = m[7]; val m8 = m[8]; val m9 = m[9]
    val m10 = m[10]; val m11 = m[11]; val m12 = m[12]; val m13 = m[13]; val m14 = m[14]

    for (i in pixels.indices) {
      val c = pixels[i]
      val a = (c ushr 24) and 0xFF
      if (a == 0) {
        pixels[i] = 0
        continue
      }
      val r = ((c ushr 16) and 0xFF).toFloat()
      val g = ((c ushr 8) and 0xFF).toFloat()
      val b = (c and 0xFF).toFloat()
      val af = a.toFloat()

      val nr = (m0 * r + m1 * g + m2 * b + m3 * af + m4).roundToInt().coerceIn(0, 255)
      val ng = (m5 * r + m6 * g + m7 * b + m8 * af + m9).roundToInt().coerceIn(0, 255)
      val nb = (m10 * r + m11 * g + m12 * b + m13 * af + m14).roundToInt().coerceIn(0, 255)
      pixels[i] = (a shl 24) or (nr shl 16) or (ng shl 8) or nb
    }
  }

  /**
   * Separable multi-pass box blur in premultiplied RGBA space (approximates Gaussian).
   * Premultiplying prevents dark/white halos around transparent artwork boundaries.
   */
  internal fun boxBlurPremultiplied(
    src: IntArray,
    width: Int,
    height: Int,
    radius: Int,
    passes: Int = 2
  ): IntArray {
    if (radius <= 0 || width <= 1 || height <= 1) return src.copyOf()
    val size = width * height
    val rArr = FloatArray(size)
    val gArr = FloatArray(size)
    val bArr = FloatArray(size)
    val aArr = FloatArray(size)

    for (i in 0 until size) {
      val c = src[i]
      val a = ((c ushr 24) and 0xFF) / 255f
      aArr[i] = a
      rArr[i] = ((c ushr 16) and 0xFF) * a
      gArr[i] = ((c ushr 8) and 0xFF) * a
      bArr[i] = (c and 0xFF) * a
    }

    val rTmp = FloatArray(size)
    val gTmp = FloatArray(size)
    val bTmp = FloatArray(size)
    val aTmp = FloatArray(size)
    val rOut = FloatArray(size)
    val gOut = FloatArray(size)
    val bOut = FloatArray(size)
    val aOut = FloatArray(size)

    var curR = rArr
    var curG = gArr
    var curB = bArr
    var curA = aArr

    repeat(passes) {
      // Horizontal pass
      for (y in 0 until height) {
        val rowOff = y * width
        var sumR = 0f
        var sumG = 0f
        var sumB = 0f
        var sumA = 0f
        val window = radius * 2 + 1
        for (k in -radius..radius) {
          val x = k.coerceIn(0, width - 1)
          val idx = rowOff + x
          sumR += curR[idx]
          sumG += curG[idx]
          sumB += curB[idx]
          sumA += curA[idx]
        }
        for (x in 0 until width) {
          val outIdx = rowOff + x
          rTmp[outIdx] = sumR / window
          gTmp[outIdx] = sumG / window
          bTmp[outIdx] = sumB / window
          aTmp[outIdx] = sumA / window

          val removeX = (x - radius).coerceIn(0, width - 1)
          val addX = (x + radius + 1).coerceIn(0, width - 1)
          sumR += curR[rowOff + addX] - curR[rowOff + removeX]
          sumG += curG[rowOff + addX] - curG[rowOff + removeX]
          sumB += curB[rowOff + addX] - curB[rowOff + removeX]
          sumA += curA[rowOff + addX] - curA[rowOff + removeX]
        }
      }

      // Vertical pass
      for (x in 0 until width) {
        var sumR = 0f
        var sumG = 0f
        var sumB = 0f
        var sumA = 0f
        val window = radius * 2 + 1
        for (k in -radius..radius) {
          val y = k.coerceIn(0, height - 1)
          val idx = y * width + x
          sumR += rTmp[idx]
          sumG += gTmp[idx]
          sumB += bTmp[idx]
          sumA += aTmp[idx]
        }
        for (y in 0 until height) {
          val outIdx = y * width + x
          rOut[outIdx] = sumR / window
          gOut[outIdx] = sumG / window
          bOut[outIdx] = sumB / window
          aOut[outIdx] = sumA / window

          val removeY = (y - radius).coerceIn(0, height - 1)
          val addY = (y + radius + 1).coerceIn(0, height - 1)
          sumR += rTmp[addY * width + x] - rTmp[removeY * width + x]
          sumG += gTmp[addY * width + x] - gTmp[removeY * width + x]
          sumB += bTmp[addY * width + x] - bTmp[removeY * width + x]
          sumA += aTmp[addY * width + x] - aTmp[removeY * width + x]
        }
      }

      curR = rOut.copyOf()
      curG = gOut.copyOf()
      curB = bOut.copyOf()
      curA = aOut.copyOf()
    }

    val dst = IntArray(size)
    for (i in 0 until size) {
      val a = curA[i].coerceIn(0f, 1f)
      val ai = (a * 255f).roundToInt().coerceIn(0, 255)
      if (ai == 0) {
        dst[i] = 0
      } else {
        val ri = (curR[i] / a).roundToInt().coerceIn(0, 255)
        val gi = (curG[i] / a).roundToInt().coerceIn(0, 255)
        val bi = (curB[i] / a).roundToInt().coerceIn(0, 255)
        dst[i] = (ai shl 24) or (ri shl 16) or (gi shl 8) or bi
      }
    }
    return dst
  }

  /**
   * Alpha-safe unsharp mask: sharpens RGB relative to a 1px premultiplied blur while
   * keeping original alpha exact (never introduces halos or opaque edges on transparent areas).
   */
  internal fun unsharpMaskAlphaSafe(
    src: IntArray,
    width: Int,
    height: Int,
    amount: Float
  ): IntArray {
    if (amount < 0.01f || width <= 2 || height <= 2) return src.copyOf()
    val blurred = boxBlurPremultiplied(src, width, height, radius = 1, passes = 1)
    val gain = amount.coerceIn(0f, 1f) * 1.8f
    val dst = IntArray(src.size)
    for (i in src.indices) {
      val orig = src[i]
      val a = (orig ushr 24) and 0xFF
      if (a == 0) {
        dst[i] = 0
        continue
      }
      val bl = blurred[i]
      val oR = (orig ushr 16) and 0xFF
      val oG = (orig ushr 8) and 0xFF
      val oB = orig and 0xFF
      val bR = (bl ushr 16) and 0xFF
      val bG = (bl ushr 8) and 0xFF
      val bB = bl and 0xFF
      val nR = (oR + (oR - bR) * gain).roundToInt().coerceIn(0, 255)
      val nG = (oG + (oG - bG) * gain).roundToInt().coerceIn(0, 255)
      val nB = (oB + (oB - bB) * gain).roundToInt().coerceIn(0, 255)
      dst[i] = (a shl 24) or (nR shl 16) or (nG shl 8) or nB
    }
    return dst
  }

  /**
   * Creates a lightweight downsampled preview bitmap for responsive live slider feedback.
   */
  fun createPreviewBitmap(source: Bitmap, maxDim: Int = 540): Bitmap {
    val w = source.width
    val h = source.height
    if (w <= maxDim && h <= maxDim) return source.copy(Bitmap.Config.ARGB_8888, false)
    val scale = maxDim.toFloat() / maxOf(w, h).toFloat()
    val nw = (w * scale).roundToInt().coerceAtLeast(16)
    val nh = (h * scale).roundToInt().coerceAtLeast(16)
    return Bitmap.createScaledBitmap(source, nw, nh, true)
  }
}
