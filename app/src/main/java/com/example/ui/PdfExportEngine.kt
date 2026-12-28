package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.PdfPageSizePreset
import java.io.OutputStream
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Multi-page PDF export engine powered by Android's built-in PdfDocument.
 * Embeds/draws Bangla titles crisply using the app's bundled Hind Siliguri font.
 */
object PdfExportEngine {

  data class PdfPageEntry(
    val title: String,
    val bitmap: Bitmap
  )

  /**
   * Computes PDF page dimensions in PostScript points (1/72 in) for a given preset.
   */
  fun computePageSizePoints(
    artworkWidth: Int,
    artworkHeight: Int,
    preset: PdfPageSizePreset,
    includeTitle: Boolean
  ): Pair<Int, Int> {
    return when (preset) {
      PdfPageSizePreset.A4 -> 595 to 842
      PdfPageSizePreset.A5 -> 420 to 595
      PdfPageSizePreset.IMAGE_FIT -> {
        val maxSide = 842f
        val safeW = artworkWidth.coerceAtLeast(1).toFloat()
        val safeH = artworkHeight.coerceAtLeast(1).toFloat()
        val scale = min(maxSide / safeW, maxSide / safeH)
        val pw = (safeW * scale).roundToInt().coerceAtLeast(180)
        val ph = (safeH * scale).roundToInt().coerceAtLeast(180) + (if (includeTitle) 48 else 0)
        pw to ph
      }
    }
  }

  /**
   * Writes one or more artwork pages into [outputStream] as a valid PDF document.
   * Caller may cancel safely via [checkCancelled] before each page.
   */
  fun writePdf(
    context: Context,
    pages: List<PdfPageEntry>,
    pageSizePreset: PdfPageSizePreset,
    includeTitle: Boolean,
    outputStream: OutputStream,
    checkCancelled: () -> Unit = {}
  ) {
    require(pages.isNotEmpty()) { "PDF-এর জন্য অন্তত একটি কাজ দরকার।" }

    val banglaTypeface = try {
      ResourcesCompat.getFont(context, R.font.hind_siliguri) ?: Typeface.DEFAULT
    } catch (_: Exception) {
      Typeface.DEFAULT
    }

    val pdf = PdfDocument()
    try {
      val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
      val bgPaint = Paint().apply { color = android.graphics.Color.WHITE }
      val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#17352B")
        typeface = banglaTypeface
        textAlign = Paint.Align.CENTER
      }

      pages.forEachIndexed { index, entry ->
        checkCancelled()
        val (pageW, pageH) = computePageSizePoints(
          artworkWidth = entry.bitmap.width,
          artworkHeight = entry.bitmap.height,
          preset = pageSizePreset,
          includeTitle = includeTitle
        )
        val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, index + 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas: Canvas = page.canvas
        canvas.drawRect(0f, 0f, pageW.toFloat(), pageH.toFloat(), bgPaint)

        val margin = if (pageSizePreset == PdfPageSizePreset.IMAGE_FIT) 0f else 28f
        val titleReserve = if (includeTitle) 42f else 0f
        val availW = (pageW - margin * 2f).coerceAtLeast(32f)
        val availH = (pageH - margin * 2f - titleReserve).coerceAtLeast(32f)

        val scale = min(availW / entry.bitmap.width.coerceAtLeast(1), availH / entry.bitmap.height.coerceAtLeast(1))
        val drawW = entry.bitmap.width * scale
        val drawH = entry.bitmap.height * scale
        val left = margin + (availW - drawW) / 2f
        val top = margin + (availH - drawH) / 2f

        canvas.drawBitmap(entry.bitmap, null, RectF(left, top, left + drawW, top + drawH), imagePaint)

        if (includeTitle && entry.title.isNotBlank()) {
          titlePaint.textSize = when (pageSizePreset) {
            PdfPageSizePreset.A5 -> 13f
            else -> 15f
          }
          val ellipsized = TextUtils.ellipsize(
            entry.title,
            titlePaint,
            (pageW - 32f).coerceAtLeast(60f),
            TextUtils.TruncateAt.END
          ).toString()
          val baselineY = pageH - (if (pageSizePreset == PdfPageSizePreset.IMAGE_FIT) 16f else 22f)
          canvas.drawText(ellipsized, pageW / 2f, baselineY, titlePaint)
        }

        pdf.finishPage(page)
      }

      checkCancelled()
      pdf.writeTo(outputStream)
    } finally {
      pdf.close()
    }
  }
}
