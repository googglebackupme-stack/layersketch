package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.BoardLayoutMetrics
import com.example.model.BoardLessonConfig
import com.example.model.BoardTemplateType
import kotlin.math.cos
import kotlin.math.sin

/**
 * Unified procedural renderer for all 4 Board Class templates.
 * Used identically by:
 * 1) Live Drawing Editor canvas
 * 2) Creator Studio Preview
 * 3) Draft/Cover Thumbnail
 * 4) Exported MP4 video frames
 *
 * Uses zero decorative books and zero external screenshot backgrounds.
 */
object BoardSceneRenderer {

    @Volatile
    private var cachedWhiteLogo: Bitmap? = null

    @Volatile
    private var cachedGreenLogo: Bitmap? = null

    @Volatile
    private var cachedHindBold: Typeface? = null

    @Volatile
    private var cachedHindRegular: Typeface? = null

    fun ensureTypeface(context: Context, bold: Boolean): Typeface {
        val cached = if (bold) cachedHindBold else cachedHindRegular
        if (cached != null) return cached
        val loaded = try {
            val base = ResourcesCompat.getFont(context, R.font.hind_siliguri)
            if (base != null && bold) Typeface.create(base, Typeface.BOLD) else base
        } catch (_: Exception) {
            null
        } ?: Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        if (bold) cachedHindBold = loaded else cachedHindRegular = loaded
        return loaded
    }

    private fun getLogoBitmap(context: Context, isDarkSurface: Boolean): Bitmap? {
        val cached = if (isDarkSurface) cachedWhiteLogo else cachedGreenLogo
        if (cached != null && !cached.isRecycled) return cached
        val resId = if (isDarkSurface) R.drawable.logo_akibuki_white else R.drawable.logo_akibuki_green
        val bmp = try {
            BitmapFactory.decodeResource(context.resources, resId)
        } catch (_: Exception) {
            null
        }
        if (isDarkSurface) cachedWhiteLogo = bmp else cachedGreenLogo = bmp
        return bmp
    }

    /**
     * Draws the complete surrounding classroom scene, board frame, chalk/marker tray,
     * golden window light & leaf shadows (blackboard), ruled/parchment lines, top series
     * title bar, optional book-name prop (OFF by default), page indicator badge, and logo.
     *
     * Note: The dedicated bottom subtitle band background is reserved below the tray so
     * writing never overlaps subtitles.
     */
    fun drawSceneBackground(
        canvas: Canvas,
        context: Context?,
        metrics: BoardLayoutMetrics,
        config: BoardLessonConfig,
        activePageIndex: Int = config.safeActivePageIndex,
        drawBadgesAndTitle: Boolean = true,
        drawSurfaceOnly: Boolean = false
    ) {
        val w = metrics.frameWidth
        val h = metrics.frameHeight
        val template = config.template
        if (!template.isBoardTemplate) return

        if (!drawSurfaceOnly) {
            when (template) {
                BoardTemplateType.BLACKBOARD -> drawClassroomWallForBlackboard(canvas, w, h)
                BoardTemplateType.WHITEBOARD -> drawClassroomWallForWhiteboard(canvas, w, h)
                BoardTemplateType.NOTEBOOK -> drawDeskForNotebook(canvas, w, h)
                BoardTemplateType.PARCHMENT -> drawDeskForParchment(canvas, w, h)
                BoardTemplateType.NONE -> Unit
            }

            // Soft drop shadow behind outer frame
            drawFrameShadow(canvas, metrics.frameOuterRect, template)

            // Outer frame
            when (template) {
                BoardTemplateType.BLACKBOARD -> drawWoodenFrame(canvas, metrics.frameOuterRect, metrics.boardRect)
                BoardTemplateType.WHITEBOARD -> drawAluminiumFrame(canvas, metrics.frameOuterRect, metrics.boardRect)
                BoardTemplateType.NOTEBOOK -> drawNotebookCoverBorder(canvas, metrics.frameOuterRect)
                BoardTemplateType.PARCHMENT -> drawParchmentOuterBorder(canvas, metrics.frameOuterRect)
                BoardTemplateType.NONE -> Unit
            }

            // Straight-on center writing surface
            drawBoardSurface(canvas, metrics.boardRect, template)

            when (template) {
                BoardTemplateType.BLACKBOARD -> drawChalkTrayWithProps(canvas, metrics.trayRect)
                BoardTemplateType.WHITEBOARD -> drawMarkerTrayWithProps(canvas, metrics.trayRect)
                else -> Unit
            }

            // Soft global vignette behind text/badges so writing, titles and subtitles stay crisp
            if (template == BoardTemplateType.BLACKBOARD) {
                drawVignette(canvas, w, h, maxAlpha = 84)
            } else if (template == BoardTemplateType.PARCHMENT) {
                drawVignette(canvas, w, h, maxAlpha = 62)
            }
        }

        if (drawBadgesAndTitle) {
            drawChromeAndBadges(canvas, context, metrics, config, activePageIndex)
        }
    }

    /**
     * Draws only the top series title bar, optional book-name prop (OFF by default),
     * corner page indicator badge, and Akibuki signature logo — NEVER overwriting
     * the board surface or strokes underneath.
     */
    fun drawChromeAndBadges(
        canvas: Canvas,
        context: Context?,
        metrics: BoardLayoutMetrics,
        config: BoardLessonConfig,
        activePageIndex: Int = config.safeActivePageIndex
    ) {
        val template = config.template
        if (!template.isBoardTemplate) return
        drawSeriesTitleBar(canvas, context, metrics.titleBarRect, config)
        if (config.showBookNameProp && config.bookName.isNotBlank()) {
            drawBookNamePropPill(canvas, context, metrics.bookPropRect, config.bookName, template)
        }
        drawPageIndicator(canvas, context, metrics, config.toPageIndicatorText(activePageIndex), template)
        drawAkibukiSignatureLogo(canvas, context, metrics.logoRect, template)
    }

    /**
     * Draws only the inner board writing surface (used when clipping page-turn wipe/flip transitions).
     */
    fun drawBoardSurface(canvas: Canvas, rect: RectF, template: BoardTemplateType) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        when (template) {
            BoardTemplateType.BLACKBOARD -> {
                paint.shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    intArrayOf(
                        AndroidColor.parseColor("#18412F"),
                        AndroidColor.parseColor("#133626"),
                        AndroidColor.parseColor("#102D20")
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(rect, paint)

                // Subtle dusty chalk smudge clouds
                val smudge = Paint(Paint.ANTI_ALIAS_FLAG)
                val cx1 = rect.left + rect.width() * 0.28f
                val cy1 = rect.top + rect.height() * 0.34f
                val r1 = rect.width() * 0.42f
                smudge.shader = RadialGradient(
                    cx1, cy1, r1,
                    intArrayOf(0x18EAF0E4, 0x0AEAF0E4, 0x00EAF0E4),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(cx1, cy1, r1, smudge)

                val cx2 = rect.left + rect.width() * 0.72f
                val cy2 = rect.top + rect.height() * 0.68f
                val r2 = rect.width() * 0.36f
                smudge.shader = RadialGradient(
                    cx2, cy2, r2,
                    intArrayOf(0x14FFFFFF, 0x08FFFFFF, 0x00FFFFFF),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(cx2, cy2, r2, smudge)

                // Soft inner wooden shadow rim
                val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = rect.width() * 0.012f
                    color = 0x55000000
                }
                canvas.drawRect(rect, rim)
            }

            BoardTemplateType.WHITEBOARD -> {
                paint.shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    intArrayOf(
                        AndroidColor.parseColor("#FFFFFF"),
                        AndroidColor.parseColor("#F8FAFC"),
                        AndroidColor.parseColor("#F1F5F9")
                    ),
                    floatArrayOf(0f, 0.65f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(rect, paint)

                // Very soft daylight sheen diagonal streak
                val sheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        rect.left, rect.top,
                        rect.left + rect.width() * 0.55f, rect.top + rect.height() * 0.45f,
                        intArrayOf(0x28FFFFFF, 0x05FFFFFF, 0x00FFFFFF),
                        floatArrayOf(0f, 0.45f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(rect, sheen)

                val innerRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 2.5f
                    color = 0x220F172A
                }
                canvas.drawRect(rect, innerRim)
            }

            BoardTemplateType.NOTEBOOK -> {
                paint.color = AndroidColor.parseColor("#FCF8ED")
                canvas.drawRect(rect, paint)

                // Ruled horizontal lines
                val lineSpacing = (rect.height() / 16f).coerceAtLeast(24f)
                val topHeader = rect.top + lineSpacing * 1.45f
                val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0x667AA4C7
                    strokeWidth = (rect.width() * 0.0022f).coerceAtLeast(1f)
                }
                var y = topHeader
                while (y < rect.bottom - lineSpacing * 0.5f) {
                    canvas.drawLine(rect.left + 8f, y, rect.right - 8f, y, rulePaint)
                    y += lineSpacing
                }

                // Double red left margin rule
                val marginX = rect.left + rect.width() * 0.135f
                val marginPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0x99C45B5B.toInt()
                    strokeWidth = (rect.width() * 0.0028f).coerceAtLeast(1.2f)
                }
                canvas.drawLine(marginX, rect.top, marginX, rect.bottom, marginPaint)
                canvas.drawLine(marginX + 4.5f, rect.top, marginX + 4.5f, rect.bottom, marginPaint)

                // Left binding punch dots
                val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFDDD5C4.toInt()
                }
                val holeR = (rect.width() * 0.013f).coerceIn(4f, 12f)
                val holeX = rect.left + rect.width() * 0.048f
                var hy = rect.top + rect.height() * 0.12f
                val holeGap = rect.height() * 0.19f
                while (hy < rect.bottom - holeR * 2f) {
                    canvas.drawCircle(holeX, hy, holeR, holePaint)
                    hy += holeGap
                }
            }

            BoardTemplateType.PARCHMENT -> {
                paint.shader = RadialGradient(
                    rect.centerX(), rect.centerY(), rect.height() * 0.72f,
                    intArrayOf(
                        AndroidColor.parseColor("#F5EBD1"),
                        AndroidColor.parseColor("#ECE0BE"),
                        AndroidColor.parseColor("#DECA9E")
                    ),
                    floatArrayOf(0f, 0.65f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(rect, paint)

                // Subtle aged stain patches
                val stain = Paint(Paint.ANTI_ALIAS_FLAG)
                val patches = listOf(
                    Triple(0.18f, 0.22f, 0.28f),
                    Triple(0.84f, 0.76f, 0.30f),
                    Triple(0.74f, 0.18f, 0.20f)
                )
                patches.forEach { (fx, fy, fr) ->
                    val px = rect.left + rect.width() * fx
                    val py = rect.top + rect.height() * fy
                    val pr = rect.width() * fr
                    stain.shader = RadialGradient(
                        px, py, pr,
                        intArrayOf(0x26A9804D, 0x10A9804D, 0x00A9804D),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawCircle(px, py, pr, stain)
                }

                // Refined double calligraphic frame inside parchment
                val pad1 = rect.width() * 0.026f
                val pad2 = pad1 + rect.width() * 0.012f
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = 0x88785328.toInt()
                    strokeWidth = (rect.width() * 0.0042f).coerceAtLeast(1.8f)
                }
                canvas.drawRect(rect.left + pad1, rect.top + pad1, rect.right - pad1, rect.bottom - pad1, borderPaint)
                borderPaint.strokeWidth = (rect.width() * 0.002f).coerceAtLeast(1f)
                borderPaint.alpha = 110
                canvas.drawRect(rect.left + pad2, rect.top + pad2, rect.right - pad2, rect.bottom - pad2, borderPaint)
            }

            BoardTemplateType.NONE -> Unit
        }
    }

    private fun drawClassroomWallForBlackboard(canvas: Canvas, w: Float, h: Float) {
        // Warm sunlit plaster wall
        val wallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w, h,
                intArrayOf(
                    AndroidColor.parseColor("#EFE2C8"),
                    AndroidColor.parseColor("#E3CFAF"),
                    AndroidColor.parseColor("#CFAF84")
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, wallPaint)

        // Subtle warm golden window light falling diagonally from the left
        val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w * 0.78f, h * 0.65f,
                intArrayOf(0x52FFF1BE, 0x26FFE7A0, 0x00FFE7A0),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, beamPaint)

        // Soft organic window-leaf shadow silhouettes from top-left
        val leafPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x16382510
        }
        val leafCenters = listOf(
            Triple(w * 0.06f, h * 0.14f, w * 0.12f),
            Triple(w * 0.14f, h * 0.24f, w * 0.10f),
            Triple(w * 0.04f, h * 0.34f, w * 0.13f),
            Triple(w * 0.11f, h * 0.46f, w * 0.09f)
        )
        leafCenters.forEachIndexed { idx, (cx, cy, len) ->
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(18f + idx * 9f)
            val oval = RectF(-len, -len * 0.32f, len, len * 0.32f)
            canvas.drawOval(oval, leafPaint)
            canvas.restore()
        }

        // Subtle dado wainscot hint at bottom band behind subtitles
        val lowerWall = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x1E6B4B2A
        }
        canvas.drawRect(0f, h * 0.80f, w, h, lowerWall)
    }

    private fun drawClassroomWallForWhiteboard(canvas: Canvas, w: Float, h: Float) {
        // Bright clean daylight room wall
        val wallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w, h,
                intArrayOf(
                    AndroidColor.parseColor("#F5F8FA"),
                    AndroidColor.parseColor("#EBF1F6"),
                    AndroidColor.parseColor("#DEE7EE")
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, wallPaint)

        // Bright daylight soft wash from left
        val daylight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.08f, h * 0.12f, w * 0.9f,
                intArrayOf(0x66FFFFFF, 0x22FFFFFF, 0x00FFFFFF),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, daylight)
    }

    private fun drawDeskForNotebook(canvas: Canvas, w: Float, h: Float) {
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w, h,
                intArrayOf(
                    AndroidColor.parseColor("#E6DDD0"),
                    AndroidColor.parseColor("#D8CBB9"),
                    AndroidColor.parseColor("#C7B59E")
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, bg)
    }

    private fun drawDeskForParchment(canvas: Canvas, w: Float, h: Float) {
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w, h,
                intArrayOf(
                    AndroidColor.parseColor("#473524"),
                    AndroidColor.parseColor("#3B2B1C"),
                    AndroidColor.parseColor("#2B1F14")
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, bg)
    }

    private fun drawFrameShadow(canvas: Canvas, outer: RectF, template: BoardTemplateType) {
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when (template) {
                BoardTemplateType.WHITEBOARD -> 0x241E293B
                BoardTemplateType.NOTEBOOK -> 0x2E3B2E1E
                else -> 0x55180E06
            }
        }
        val offset = outer.width() * 0.015f
        val r = outer.width() * 0.014f
        canvas.drawRoundRect(
            RectF(outer.left + offset * 0.5f, outer.top + offset, outer.right + offset, outer.bottom + offset * 1.4f),
            r, r, shadowPaint
        )
    }

    private fun drawWoodenFrame(canvas: Canvas, outer: RectF, inner: RectF) {
        val corner = (outer.width() * 0.018f).coerceAtLeast(6f)
        val woodPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                outer.left, outer.top, outer.right, outer.bottom,
                intArrayOf(
                    AndroidColor.parseColor("#8A5833"),
                    AndroidColor.parseColor("#6E4323"),
                    AndroidColor.parseColor("#543218")
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(outer, corner, corner, woodPaint)

        // Subtle highlight bevel along top & left wood rails
        val bevel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (outer.width() * 0.004f).coerceAtLeast(1.5f)
            color = 0x44FFD6A5
        }
        canvas.drawRoundRect(
            RectF(outer.left + 2f, outer.top + 2f, outer.right - 2f, outer.bottom - 2f),
            corner, corner, bevel
        )

        // Subtle horizontal wood grain streaks
        val grain = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x1E261306
            strokeWidth = 1.5f
        }
        val topH = (inner.top - outer.top).coerceAtLeast(4f)
        for (i in 1..3) {
            val gy = outer.top + topH * (i / 4f)
            canvas.drawLine(outer.left + corner, gy, outer.right - corner, gy, grain)
        }
    }

    private fun drawAluminiumFrame(canvas: Canvas, outer: RectF, inner: RectF) {
        val corner = (outer.width() * 0.016f).coerceAtLeast(5f)
        val aluPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                outer.left, outer.top, outer.right, outer.bottom,
                intArrayOf(
                    AndroidColor.parseColor("#D9DFE6"),
                    AndroidColor.parseColor("#BAC3CE"),
                    AndroidColor.parseColor("#9DA8B6")
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(outer, corner, corner, aluPaint)

        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = 0x55475569
        }
        canvas.drawRoundRect(outer, corner, corner, border)

        // Corner plastic guard caps
        val capSize = ((inner.left - outer.left) * 1.45f).coerceAtLeast(6f)
        val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.parseColor("#64748B")
        }
        canvas.drawRoundRect(RectF(outer.left, outer.top, outer.left + capSize, outer.top + capSize), 4f, 4f, capPaint)
        canvas.drawRoundRect(RectF(outer.right - capSize, outer.top, outer.right, outer.top + capSize), 4f, 4f, capPaint)
        canvas.drawRoundRect(RectF(outer.left, outer.bottom - capSize, outer.left + capSize, outer.bottom), 4f, 4f, capPaint)
        canvas.drawRoundRect(RectF(outer.right - capSize, outer.bottom - capSize, outer.right, outer.bottom), 4f, 4f, capPaint)
    }

    private fun drawNotebookCoverBorder(canvas: Canvas, outer: RectF) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.parseColor("#D4C9B3")
        }
        canvas.drawRoundRect(outer, 10f, 10f, p)
    }

    private fun drawParchmentOuterBorder(canvas: Canvas, outer: RectF) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.parseColor("#B59769")
        }
        canvas.drawRoundRect(outer, 8f, 8f, p)
    }

    private fun drawChalkTrayWithProps(canvas: Canvas, tray: RectF) {
        val r = (tray.height() * 0.22f).coerceAtLeast(4f)
        // Tray shadow
        val sh = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x48160C04 }
        canvas.drawRoundRect(
            RectF(tray.left + 3f, tray.top + 5f, tray.right + 4f, tray.bottom + 8f),
            r, r, sh
        )
        // Wooden ledge body
        val wood = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                tray.left, tray.top, tray.left, tray.bottom,
                intArrayOf(
                    AndroidColor.parseColor("#9B683E"),
                    AndroidColor.parseColor("#6E4424"),
                    AndroidColor.parseColor("#472A14")
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(tray, r, r, wood)

        // Chalk sticks resting on ledge (white, cream, light yellow, pink tint)
        val stickH = (tray.height() * 0.26f).coerceAtLeast(4f)
        val stickY = tray.top + tray.height() * 0.22f
        val chalkColors = intArrayOf(
            AndroidColor.parseColor("#F9F7EE"),
            AndroidColor.parseColor("#F8F1C4"),
            AndroidColor.parseColor("#F1D7D2")
        )
        val stickPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        chalkColors.forEachIndexed { idx, col ->
            val sx = tray.left + tray.width() * (0.14f + idx * 0.095f)
            val sw = tray.width() * 0.072f
            stickPaint.color = col
            canvas.drawRoundRect(RectF(sx, stickY, sx + sw, stickY + stickH), stickH * 0.45f, stickH * 0.45f, stickPaint)
        }

        // Felt blackboard duster on right-center of tray
        val dusterW = tray.width() * 0.14f
        val dusterX = tray.left + tray.width() * 0.62f
        val dusterTop = tray.top - tray.height() * 0.28f
        val dusterMid = tray.top + tray.height() * 0.26f
        val dusterBot = tray.top + tray.height() * 0.48f
        val woodBack = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#A46D40") }
        val feltPad = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#353935") }
        canvas.drawRoundRect(RectF(dusterX, dusterTop, dusterX + dusterW, dusterMid), 5f, 5f, woodBack)
        canvas.drawRect(RectF(dusterX + 2f, dusterMid, dusterX + dusterW - 2f, dusterBot), feltPad)
    }

    private fun drawMarkerTrayWithProps(canvas: Canvas, tray: RectF) {
        val r = (tray.height() * 0.25f).coerceAtLeast(3f)
        val sh = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x26334155 }
        canvas.drawRoundRect(RectF(tray.left + 2f, tray.top + 4f, tray.right + 2f, tray.bottom + 5f), r, r, sh)

        val alu = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                tray.left, tray.top, tray.left, tray.bottom,
                intArrayOf(
                    AndroidColor.parseColor("#E2E8F0"),
                    AndroidColor.parseColor("#CBD5E1"),
                    AndroidColor.parseColor("#94A3B8")
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(tray, r, r, alu)

        // Blue, black, red whiteboard markers resting horizontally
        val markerH = (tray.height() * 0.34f).coerceAtLeast(5f)
        val markerY = tray.top + tray.height() * 0.14f
        val capColors = intArrayOf(
            AndroidColor.parseColor("#1D4ED8"),
            AndroidColor.parseColor("#0F172A"),
            AndroidColor.parseColor("#DC2626")
        )
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#F8FAFC") }
        val capPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        capColors.forEachIndexed { idx, capCol ->
            val mx = tray.left + tray.width() * (0.10f + idx * 0.165f)
            val mw = tray.width() * 0.135f
            canvas.drawRoundRect(RectF(mx, markerY, mx + mw, markerY + markerH), markerH * 0.4f, markerH * 0.4f, bodyPaint)
            capPaint.color = capCol
            canvas.drawRoundRect(RectF(mx, markerY, mx + mw * 0.28f, markerY + markerH), markerH * 0.4f, markerH * 0.4f, capPaint)
        }

        // Whiteboard eraser block
        val erW = tray.width() * 0.145f
        val erX = tray.left + tray.width() * 0.67f
        val erTop = tray.top - tray.height() * 0.24f
        val erBot = tray.top + tray.height() * 0.48f
        val erBody = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#1E293B") }
        val erStripe = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#3B82F6") }
        canvas.drawRoundRect(RectF(erX, erTop, erX + erW, erBot), 5f, 5f, erBody)
        canvas.drawRect(RectF(erX, erTop + (erBot - erTop) * 0.42f, erX + erW, erBot - 3f), erStripe)
    }

    private fun drawSeriesTitleBar(
        canvas: Canvas,
        context: Context?,
        rect: RectF,
        config: BoardLessonConfig
    ) {
        val title = config.effectiveSeriesTitle()
        if (title.isBlank()) return
        val template = config.template
        val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when (template) {
                BoardTemplateType.BLACKBOARD -> 0xE6263A2E.toInt()
                BoardTemplateType.WHITEBOARD -> 0xEEFFFFFF.toInt()
                BoardTemplateType.NOTEBOOK -> 0xEEFCF9F2.toInt()
                BoardTemplateType.PARCHMENT -> 0xE63D2B1B.toInt()
                BoardTemplateType.NONE -> 0xEEFFFFFF.toInt()
            }
        }
        val radius = rect.height() * 0.46f
        canvas.drawRoundRect(rect, radius, radius, pillBg)

        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
            color = when (template) {
                BoardTemplateType.BLACKBOARD -> 0x66E6D4A7
                BoardTemplateType.WHITEBOARD -> 0x330F172A
                BoardTemplateType.NOTEBOOK -> 0x335B6B7A
                BoardTemplateType.PARCHMENT -> 0x66E6C68A
                BoardTemplateType.NONE -> 0x330F172A
            }
        }
        canvas.drawRoundRect(rect, radius, radius, border)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (context != null) ensureTypeface(context, bold = true) else Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
            textSize = (rect.height() * 0.42f).coerceIn(14f, 44f)
            color = when (template) {
                BoardTemplateType.BLACKBOARD, BoardTemplateType.PARCHMENT -> AndroidColor.parseColor("#FAF6EA")
                else -> AndroidColor.parseColor("#113E2C")
            }
        }
        // Shrink text size smoothly if title is long
        val maxTextW = rect.width() * 0.90f
        while (textPaint.measureText(title) > maxTextW && textPaint.textSize > 11f) {
            textPaint.textSize -= 1.2f
        }
        val fm = textPaint.fontMetrics
        val baseline = rect.centerY() - (fm.ascent + fm.descent) / 2f
        canvas.drawText(title, rect.centerX(), baseline, textPaint)
    }

    private fun drawBookNamePropPill(
        canvas: Canvas,
        context: Context?,
        rect: RectF,
        bookName: String,
        template: BoardTemplateType
    ) {
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (template.isDarkSurface) 0x55000000 else 0x33FFFFFF
        }
        canvas.drawRoundRect(rect, rect.height() * 0.38f, rect.height() * 0.38f, bg)
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
            color = if (template.isDarkSurface) 0x55F7F6EC else 0x441B3A2C
        }
        canvas.drawRoundRect(rect, rect.height() * 0.38f, rect.height() * 0.38f, border)
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (context != null) ensureTypeface(context, bold = false) else Typeface.DEFAULT
            textSize = (rect.height() * 0.50f).coerceIn(11f, 26f)
            color = if (template.isDarkSurface) 0xE6F7F6EC.toInt() else 0xDD1F2937.toInt()
        }
        val label = "গ্রন্থ: $bookName"
        val maxW = rect.width() * 0.90f
        while (tp.measureText(label) > maxW && tp.textSize > 10f) {
            tp.textSize -= 0.8f
        }
        val fm = tp.fontMetrics
        val baseline = rect.centerY() - (fm.ascent + fm.descent) / 2f
        canvas.drawText(label, rect.left + rect.height() * 0.4f, baseline, tp)
    }

    private fun drawPageIndicator(
        canvas: Canvas,
        context: Context?,
        metrics: BoardLayoutMetrics,
        text: String,
        template: BoardTemplateType
    ) {
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (context != null) ensureTypeface(context, bold = true) else Typeface.DEFAULT_BOLD
            textSize = (metrics.boardRect.width() * 0.030f).coerceIn(11f, 30f)
            color = if (template.isDarkSurface) 0xEEF8F6EC.toInt() else 0xE6143D2C.toInt()
        }
        val padH = tp.textSize * 0.65f
        val padV = tp.textSize * 0.32f
        val tw = tp.measureText(text)
        val fm = tp.fontMetrics
        val th = fm.descent - fm.ascent
        val pill = RectF(
            metrics.pageIndicatorX,
            metrics.pageIndicatorY - th * 0.5f - padV,
            metrics.pageIndicatorX + tw + padH * 2f,
            metrics.pageIndicatorY + th * 0.5f + padV
        )
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (template.isDarkSurface) 0x55081912 else 0x44DCE5DF
        }
        canvas.drawRoundRect(pill, pill.height() * 0.5f, pill.height() * 0.5f, bg)
        val baseline = pill.centerY() - (fm.ascent + fm.descent) / 2f
        canvas.drawText(text, pill.left + padH, baseline, tp)
    }

    private fun drawAkibukiSignatureLogo(
        canvas: Canvas,
        context: Context?,
        logoRect: RectF,
        template: BoardTemplateType
    ) {
        if (context == null) return
        val bmp = getLogoBitmap(context, isDarkSurface = template.isDarkSurface) ?: return
        val aspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
        val drawH = logoRect.height()
        val drawW = drawH * aspect
        val fitted = RectF(
            logoRect.right - drawW,
            logoRect.bottom - drawH,
            logoRect.right,
            logoRect.bottom
        )
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
            alpha = if (template.isDarkSurface) 215 else 205
        }
        canvas.drawBitmap(bmp, null, fitted, paint)
    }

    private fun drawVignette(canvas: Canvas, w: Float, h: Float, maxAlpha: Int) {
        val vignette = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.5f, h * 0.45f,
                maxOf(w, h) * 0.72f,
                intArrayOf(
                    AndroidColor.argb(0, 0, 0, 0),
                    AndroidColor.argb((maxAlpha * 0.35f).toInt(), 12, 8, 4),
                    AndroidColor.argb(maxAlpha, 10, 7, 4)
                ),
                floatArrayOf(0.5f, 0.8f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, vignette)
    }

    /**
     * Renders a soft page-turn / wipe transition between two board page bitmaps directly
     * inside [boardRect]. Keeps subtitle band and top series title bar completely untouched.
     */
    fun drawPageTurnTransition(
        canvas: Canvas,
        boardRect: RectF,
        fromPageBmp: Bitmap?,
        toPageBmp: Bitmap?,
        progress: Float,
        template: BoardTemplateType
    ) {
        val p = progress.coerceIn(0f, 1f)
        // Smooth cubic ease-in-out
        val eased = if (p < 0.5f) 4f * p * p * p else 1f - (-2f * p + 2f).let { it * it * it } / 2f
        val splitX = boardRect.right - boardRect.width() * eased

        canvas.save()
        canvas.clipRect(boardRect)

        // Incoming page on the right side
        if (toPageBmp != null && !toPageBmp.isRecycled) {
            canvas.drawBitmap(toPageBmp, null, boardRect, Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            drawBoardSurface(canvas, boardRect, template)
        }

        // Outgoing page clipped on the left, softly sliding/peeling away
        canvas.save()
        canvas.clipRect(boardRect.left, boardRect.top, splitX, boardRect.bottom)
        if (fromPageBmp != null && !fromPageBmp.isRecycled) {
            canvas.drawBitmap(fromPageBmp, null, boardRect, Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            drawBoardSurface(canvas, boardRect, template)
        }
        canvas.restore()

        // Soft fold shadow at the wipe seam
        val shadowW = (boardRect.width() * 0.06f).coerceAtLeast(14f)
        val foldAlpha = (sin(eased * Math.PI).toFloat() * 110f).toInt().coerceIn(0, 140)
        val foldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                splitX - shadowW, boardRect.top,
                splitX + shadowW * 0.4f, boardRect.top,
                intArrayOf(
                    0x00000000,
                    AndroidColor.argb(foldAlpha, 0, 0, 0),
                    0x00000000
                ),
                floatArrayOf(0f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(splitX - shadowW, boardRect.top, splitX + shadowW * 0.4f, boardRect.bottom, foldPaint)

        // Crisp paper-edge highlight along fold
        val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.argb((foldAlpha * 0.7f).toInt(), 255, 250, 240)
            strokeWidth = 2f
        }
        canvas.drawLine(splitX, boardRect.top, splitX, boardRect.bottom, edgePaint)

        canvas.restore()
    }
}
