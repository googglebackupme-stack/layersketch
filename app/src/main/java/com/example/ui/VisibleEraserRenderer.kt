package com.example.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import com.example.model.BoardTemplateType
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Performance eraser / duster renderer shared by live canvas, Creator preview, and MP4 export.
 * Works on BOTH Board Class templates AND normal drawing canvases:
 * - BLACKBOARD -> wooden-backed felt duster + chalk-dust particles
 * - WHITEBOARD -> blue/charcoal magnetic whiteboard eraser
 * - NOTEBOOK / PARCHMENT / NONE -> small classic two-tone rubber eraser
 */
object VisibleEraserRenderer {

    enum class Style {
        CHALK_DUSTER,
        WHITEBOARD_ERASER,
        SMALL_RUBBER
    }

    fun styleForTemplate(template: BoardTemplateType): Style = when (template) {
        BoardTemplateType.BLACKBOARD -> Style.CHALK_DUSTER
        BoardTemplateType.WHITEBOARD -> Style.WHITEBOARD_ERASER
        BoardTemplateType.NOTEBOOK, BoardTemplateType.PARCHMENT, BoardTemplateType.NONE -> Style.SMALL_RUBBER
    }

    /**
     * Draws the eraser/duster centered around ([tipX], [tipY]) tilted gently along movement angle.
     */
    fun drawEraserAtPoint(
        canvas: Canvas,
        tipX: Float,
        tipY: Float,
        prevX: Float,
        prevY: Float,
        scalePx: Float,
        style: Style,
        seed: Long = 1L,
        emitChalkDust: Boolean = style == Style.CHALK_DUSTER
    ) {
        val dx = tipX - prevX
        val dy = tipY - prevY
        val dist = kotlin.math.hypot(dx, dy)
        val rawDeg = if (dist > 1.5f) {
            Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
        } else {
            -12f
        }
        // Subtle natural tilt so eraser feels held in hand
        val angleDeg = (rawDeg * 0.22f).coerceIn(-18f, 18f)

        val unit = scalePx.coerceIn(28f, 180f)

        if (emitChalkDust) {
            drawChalkDustBurst(canvas, tipX, tipY, unit * 1.15f, seed)
        }

        canvas.save()
        canvas.translate(tipX, tipY)
        canvas.rotate(angleDeg)

        when (style) {
            Style.CHALK_DUSTER -> {
                val w = unit * 1.38f
                val h = unit * 0.68f
                // Soft contact shadow
                val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55000000 }
                canvas.drawRoundRect(
                    RectF(-w * 0.48f + 6f, -h * 0.42f + 10f, w * 0.54f + 8f, h * 0.56f + 10f),
                    h * 0.22f, h * 0.22f, shadow
                )
                // Dark felt pad underneath
                val felt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#2F332F") }
                canvas.drawRoundRect(
                    RectF(-w * 0.5f, h * 0.04f, w * 0.5f, h * 0.52f),
                    h * 0.14f, h * 0.14f, felt
                )
                // Dusty chalk residue band on bottom edge of felt
                val dustEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66F2F0E2 }
                canvas.drawRect(RectF(-w * 0.46f, h * 0.36f, w * 0.46f, h * 0.50f), dustEdge)

                // Carved warm wooden handle block
                val wood = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, -h * 0.5f, 0f, h * 0.15f,
                        intArrayOf(
                            AndroidColor.parseColor("#C28A54"),
                            AndroidColor.parseColor("#9C6838"),
                            AndroidColor.parseColor("#734720")
                        ),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRoundRect(
                    RectF(-w * 0.5f, -h * 0.48f, w * 0.5f, h * 0.12f),
                    h * 0.22f, h * 0.22f, wood
                )
                // Highlight groove
                val hl = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0x44FFE8C2
                    strokeWidth = 2.4f
                }
                canvas.drawLine(-w * 0.38f, -h * 0.28f, w * 0.38f, -h * 0.28f, hl)
            }

            Style.WHITEBOARD_ERASER -> {
                val w = unit * 1.32f
                val h = unit * 0.64f
                val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x380F172A }
                canvas.drawRoundRect(
                    RectF(-w * 0.48f + 5f, -h * 0.42f + 9f, w * 0.52f + 6f, h * 0.54f + 9f),
                    h * 0.26f, h * 0.26f, shadow
                )
                val pad = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#1E293B") }
                canvas.drawRoundRect(RectF(-w * 0.5f, -h * 0.08f, w * 0.5f, h * 0.5f), h * 0.18f, h * 0.18f, pad)
                val topShell = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, -h * 0.48f, 0f, h * 0.08f,
                        intArrayOf(
                            AndroidColor.parseColor("#3B82F6"),
                            AndroidColor.parseColor("#1D4ED8")
                        ),
                        floatArrayOf(0f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRoundRect(RectF(-w * 0.48f, -h * 0.48f, w * 0.48f, h * 0.1f), h * 0.26f, h * 0.26f, topShell)
                val grip = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x40FFFFFF }
                canvas.drawRoundRect(RectF(-w * 0.32f, -h * 0.32f, w * 0.32f, -h * 0.16f), h * 0.08f, h * 0.08f, grip)
            }

            Style.SMALL_RUBBER -> {
                val w = unit * 0.92f
                val h = unit * 0.50f
                val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33000000 }
                canvas.drawRoundRect(
                    RectF(-w * 0.48f + 4f, -h * 0.42f + 6f, w * 0.52f + 5f, h * 0.54f + 6f),
                    h * 0.22f, h * 0.22f, shadow
                )
                // White rubber end
                val rubber = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#FAF8F2") }
                canvas.drawRoundRect(RectF(-w * 0.5f, -h * 0.46f, w * 0.5f, h * 0.46f), h * 0.2f, h * 0.2f, rubber)
                // Blue paper sleeve on back half
                val sleeve = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#2B6CB0") }
                canvas.drawRoundRect(RectF(-w * 0.05f, -h * 0.46f, w * 0.5f, h * 0.46f), h * 0.18f, h * 0.18f, sleeve)
                val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    strokeWidth = 1.6f
                    color = 0x330F172A
                }
                canvas.drawRoundRect(RectF(-w * 0.5f, -h * 0.46f, w * 0.5f, h * 0.46f), h * 0.2f, h * 0.2f, border)
            }
        }
        canvas.restore()
    }

    /**
     * Deterministic soft chalk dust particles trailing under a blackboard felt duster.
     */
    fun drawChalkDustBurst(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        seed: Long
    ) {
        val dustPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val count = 14
        for (i in 0 until count) {
            val h1 = ((seed * 1103515245L + i * 12345L) ushr 16) and 0x7FFFL
            val h2 = ((seed * 214013L + i * 2531011L) ushr 16) and 0x7FFFL
            val angle = (h1 / 32767.0) * Math.PI * 2.0
            val dist = (0.15f + (h2 / 32767f) * 0.85f) * radius
            val px = cx + (cos(angle) * dist).toFloat()
            // Dust floats slightly downward due to gravity
            val py = cy + (sin(angle) * dist * 0.65f).toFloat() + radius * 0.22f
            val pr = (1.5f + (h1 % 5) * 1.15f)
            val alpha = (42 + (h2 % 75)).toInt().coerceIn(0, 130)
            dustPaint.color = AndroidColor.argb(alpha, 245, 243, 232)
            canvas.drawCircle(px, py, pr, dustPaint)
        }
    }

    /**
     * Draws a full-board sweep wipe animation where the duster sweeps diagonally/horizontally
     * across [boardRect], leaving a clean board surface behind it.
     */
    fun drawBoardSweepWipe(
        canvas: Canvas,
        boardRect: RectF,
        beforeBmp: Bitmap?,
        progress: Float,
        template: BoardTemplateType
    ) {
        val p = progress.coerceIn(0f, 1f)
        val eased = if (p < 0.5f) 2f * p * p else 1f - (-2f * p + 2f).let { it * it } / 2f
        val wipeX = boardRect.left + boardRect.width() * eased

        canvas.save()
        canvas.clipRect(boardRect)

        // Clean board surface revealed behind the sweeping duster
        BoardSceneRenderer.drawBoardSurface(canvas, boardRect, template)

        // Remaining unwiped content on the right of wipeX
        if (beforeBmp != null && !beforeBmp.isRecycled && wipeX < boardRect.right) {
            canvas.save()
            canvas.clipRect(wipeX, boardRect.top, boardRect.right, boardRect.bottom)
            canvas.drawBitmap(beforeBmp, null, boardRect, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
        }

        // Draw animated duster sweeping up & down smoothly along wipeX
        val waveY = boardRect.top + boardRect.height() * (0.28f + 0.44f * kotlin.math.abs(sin(p * Math.PI * 2.5)).toFloat())
        val prevY = boardRect.top + boardRect.height() * (0.28f + 0.44f * kotlin.math.abs(sin((p - 0.03f) * Math.PI * 2.5)).toFloat())
        val dusterScale = (boardRect.width() * 0.14f).coerceIn(48f, 132f)
        drawEraserAtPoint(
            canvas = canvas,
            tipX = wipeX,
            tipY = waveY,
            prevX = wipeX - 18f,
            prevY = prevY,
            scalePx = dusterScale,
            style = styleForTemplate(template),
            seed = (p * 1000f).toLong(),
            emitChalkDust = template == BoardTemplateType.BLACKBOARD
        )

        canvas.restore()
    }
}
