package com.example.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.example.model.BoardSubtitleSize
import com.example.model.SubtitleLine
import com.example.model.computeActiveSubtitleAndWordIndex

/**
 * Shared subtitle overlay renderer for live preview, Creator playback, and exported MP4.
 * Always draws strictly INSIDE [subtitleBandRect] (below the board tray) so subtitles never
 * overlap handwritten chalk/marker board content.
 */
object SubtitleOverlayRenderer {

    fun drawSubtitleBand(
        canvas: Canvas,
        context: Context?,
        subtitleBandRect: RectF,
        subtitles: List<SubtitleLine>,
        elapsedMs: Long,
        totalDurationMs: Long,
        showSubtitles: Boolean,
        subtitleSize: BoardSubtitleSize,
        highlightCurrentWord: Boolean
    ) {
        if (!showSubtitles || subtitles.isEmpty()) return
        val active = computeActiveSubtitleAndWordIndex(
            subtitles = subtitles,
            elapsedMs = elapsedMs,
            totalDurationMs = totalDurationMs
        ) ?: return

        val tf = if (context != null) {
            BoardSceneRenderer.ensureTypeface(context, bold = true)
        } else {
            Typeface.DEFAULT_BOLD
        }
        val baseSize = (subtitleBandRect.height() * 0.25f).coerceIn(13f, 44f)
        val textSize = (baseSize * subtitleSize.scaleFactor).coerceIn(12f, 54f)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tf
            this.textSize = textSize
            color = AndroidColor.WHITE
        }
        val maxLineW = subtitleBandRect.width() * 0.88f

        // Greedy word-wrap preserving original word indices for accurate highlighting
        val wrappedLines = wrapWordsWithIndices(active.words, paint, maxLineW).take(3)
        if (wrappedLines.isEmpty()) return

        val fm = paint.fontMetrics
        val lineH = (fm.descent - fm.ascent) * 1.18f
        val totalTextH = lineH * wrappedLines.size
        val maxRenderedW = wrappedLines.maxOf { line ->
            measureWordRow(line.map { it.second }, paint)
        }
        val padH = textSize * 0.65f
        val padV = textSize * 0.36f
        val stripW = (maxRenderedW + padH * 2f).coerceAtMost(subtitleBandRect.width() * 0.96f)
        val stripH = (totalTextH + padV * 2f).coerceAtMost(subtitleBandRect.height() * 0.94f)
        val stripRect = RectF(
            subtitleBandRect.centerX() - stripW / 2f,
            subtitleBandRect.centerY() - stripH / 2f,
            subtitleBandRect.centerX() + stripW / 2f,
            subtitleBandRect.centerY() + stripH / 2f
        )

        // Semi-transparent dark rounded strip
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.argb(196, 14, 18, 17)
        }
        val radius = (textSize * 0.45f).coerceAtLeast(10f)
        canvas.drawRoundRect(stripRect, radius, radius, bgPaint)

        // Subtle crisp border for legibility on both light & dark walls
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.4f
            color = AndroidColor.argb(60, 255, 255, 255)
        }
        canvas.drawRoundRect(stripRect, radius, radius, borderPaint)

        val spaceW = paint.measureText(" ")
        val hlBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.argb(235, 245, 197, 66) // warm chalk-gold highlight pill
        }

        var y = stripRect.centerY() - totalTextH / 2f - fm.ascent
        wrappedLines.forEach { lineWords ->
            val rowW = measureWordRow(lineWords.map { it.second }, paint)
            var x = stripRect.centerX() - rowW / 2f
            lineWords.forEachIndexed { colIdx, (origIdx, word) ->
                val ww = paint.measureText(word)
                val isCurrent = highlightCurrentWord && origIdx == active.activeWordIndex
                if (isCurrent) {
                    val pillPadX = textSize * 0.16f
                    val pillPadY = textSize * 0.08f
                    canvas.drawRoundRect(
                        RectF(
                            x - pillPadX,
                            y + fm.ascent - pillPadY,
                            x + ww + pillPadX,
                            y + fm.descent + pillPadY
                        ),
                        textSize * 0.2f,
                        textSize * 0.2f,
                        hlBg
                    )
                    paint.color = AndroidColor.parseColor("#111816")
                } else {
                    paint.color = AndroidColor.WHITE
                }
                canvas.drawText(word, x, y, paint)
                x += ww
                if (colIdx < lineWords.lastIndex) x += spaceW
            }
            y += lineH
        }
    }

    private fun measureWordRow(words: List<String>, paint: Paint): Float {
        if (words.isEmpty()) return 0f
        val spaceW = paint.measureText(" ")
        return words.sumOf { paint.measureText(it).toDouble() }.toFloat() + spaceW * (words.size - 1)
    }

    private fun wrapWordsWithIndices(
        words: List<String>,
        paint: Paint,
        maxWidth: Float
    ): List<List<Pair<Int, String>>> {
        val result = mutableListOf<List<Pair<Int, String>>>()
        var currentLine = mutableListOf<Pair<Int, String>>()
        var currentW = 0f
        val spaceW = paint.measureText(" ")
        words.forEachIndexed { idx, w ->
            val ww = paint.measureText(w)
            val needed = if (currentLine.isEmpty()) ww else currentW + spaceW + ww
            if (currentLine.isNotEmpty() && needed > maxWidth) {
                result.add(currentLine)
                currentLine = mutableListOf(idx to w)
                currentW = ww
            } else {
                currentLine.add(idx to w)
                currentW = needed
            }
        }
        if (currentLine.isNotEmpty()) result.add(currentLine)
        return result
    }
}
