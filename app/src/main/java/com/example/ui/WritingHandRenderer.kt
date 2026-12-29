package com.example.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.example.model.BoardTemplateType
import com.example.model.CustomHandPhotoConfig
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Renders the writing hand holding a chalk stick (blackboard) or marker/pen (whiteboard,
 * notebook, parchment) following the exact stroke tip during board playback & MP4 export.
 *
 * Supports optional user-uploaded hand photos (separate chalk & marker slots) anchored at
 * (tipX, tipY) with custom scale. Falls back gracefully to the built-in procedural hand if
 * no photo is configured or if decoding fails.
 *
 * Strictly clipped above [maxVisibleBottomY] so the hand NEVER covers the bottom subtitle band.
 */
object WritingHandRenderer {

    private var cachedChalkPath: String? = null
    private var cachedChalkBmp: Bitmap? = null
    private var cachedMarkerPath: String? = null
    private var cachedMarkerBmp: Bitmap? = null

    private fun loadCustomBitmap(path: String?, isChalk: Boolean): Bitmap? {
        if (path.isNullOrBlank()) return null
        val existingPath = if (isChalk) cachedChalkPath else cachedMarkerPath
        val existingBmp = if (isChalk) cachedChalkBmp else cachedMarkerBmp
        if (existingPath == path && existingBmp != null && !existingBmp.isRecycled) {
            return existingBmp
        }
        val decoded = try {
            val file = java.io.File(path)
            if (!file.exists()) null
            else {
                val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
                BitmapFactory.decodeFile(path, opts)
            }
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        }
        if (isChalk) {
            cachedChalkPath = path
            cachedChalkBmp = decoded
        } else {
            cachedMarkerPath = path
            cachedMarkerBmp = decoded
        }
        return decoded
    }

    fun drawWritingHand(
        canvas: Canvas,
        tipX: Float,
        tipY: Float,
        prevX: Float,
        prevY: Float,
        template: BoardTemplateType,
        inkColorArgb: Int,
        scaleBasePx: Float,
        maxVisibleBottomY: Float,
        customConfig: CustomHandPhotoConfig? = null
    ) {
        val isChalk = template == BoardTemplateType.BLACKBOARD
        val dx = tipX - prevX
        val dy = tipY - prevY
        val dist = hypot(dx, dy)
        val rawDeg = if (dist > 1.5f) {
            Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
        } else {
            0f
        }
        // Subtle natural writing tilt following stroke direction
        val tiltDeg = (rawDeg * 0.14f).coerceIn(-12f, 12f)

        canvas.save()
        // Strictly never cover the bottom subtitle band
        canvas.clipRect(0f, 0f, canvas.width.toFloat(), maxVisibleBottomY)

        val customPath = customConfig?.pathForDarkChalkSurface(isChalk)
        val customBmp = loadCustomBitmap(customPath, isChalk)

        if (customBmp != null && !customBmp.isRecycled && customConfig != null) {
            drawCustomHandBitmap(
                canvas = canvas,
                bmp = customBmp,
                tipX = tipX,
                tipY = tipY,
                tiltDeg = tiltDeg,
                scaleBasePx = scaleBasePx * customConfig.scale(isChalk),
                anchorXFrac = customConfig.tipX(isChalk),
                anchorYFrac = customConfig.tipY(isChalk)
            )
        } else {
            drawBuiltInHandWithTool(
                canvas = canvas,
                tipX = tipX,
                tipY = tipY,
                tiltDeg = tiltDeg,
                unit = scaleBasePx.coerceIn(48f, 260f),
                isChalk = isChalk,
                inkColorArgb = inkColorArgb,
                isDarkSurface = template.isDarkSurface
            )
        }

        canvas.restore()
    }

    private fun drawCustomHandBitmap(
        canvas: Canvas,
        bmp: Bitmap,
        tipX: Float,
        tipY: Float,
        tiltDeg: Float,
        scaleBasePx: Float,
        anchorXFrac: Float,
        anchorYFrac: Float
    ) {
        val drawW = (scaleBasePx * 2.55f).coerceIn(90f, 640f)
        val aspect = bmp.height.toFloat() / bmp.width.coerceAtLeast(1).toFloat()
        val drawH = drawW * aspect
        val left = -drawW * anchorXFrac.coerceIn(0f, 1f)
        val top = -drawH * anchorYFrac.coerceIn(0f, 1f)
        val dst = RectF(left, top, left + drawW, top + drawH)

        // Soft cast shadow behind custom hand photo
        canvas.save()
        canvas.translate(tipX + 10f, tipY + 14f)
        canvas.rotate(tiltDeg)
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = 62
            colorFilter = android.graphics.PorterDuffColorFilter(
                AndroidColor.BLACK,
                android.graphics.PorterDuff.Mode.SRC_IN
            )
        }
        canvas.drawBitmap(bmp, null, dst, shadowPaint)
        canvas.restore()

        canvas.save()
        canvas.translate(tipX, tipY)
        canvas.rotate(tiltDeg)
        canvas.drawBitmap(bmp, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        canvas.restore()
    }

    /**
     * Tactile built-in illustrated hand holding either a chalk stick or a board marker.
     * Oriented naturally from lower-right pointing to the exact stroke contact point (0, 0).
     */
    private fun drawBuiltInHandWithTool(
        canvas: Canvas,
        tipX: Float,
        tipY: Float,
        tiltDeg: Float,
        unit: Float,
        isChalk: Boolean,
        inkColorArgb: Int,
        isDarkSurface: Boolean
    ) {
        val u = unit * 0.92f
        val shadowAlpha = if (isDarkSurface) 88 else 52

        // 1) Soft shadow offset
        canvas.save()
        canvas.translate(tipX + u * 0.08f, tipY + u * 0.12f)
        canvas.rotate(tiltDeg + 28f)
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.argb(shadowAlpha, 12, 10, 8)
        }
        canvas.drawOval(RectF(u * 0.02f, -u * 0.14f, u * 1.48f, u * 0.85f), shadowPaint)
        canvas.restore()

        // 2) Tool + fingers + palm + sleeve
        canvas.save()
        canvas.translate(tipX, tipY)
        canvas.rotate(tiltDeg + 28f)

        // Writing instrument tip anchored right at (0, 0)
        if (isChalk) {
            val chalkLen = u * 0.68f
            val chalkH = u * 0.145f
            val chalkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, -chalkH * 0.5f, 0f, chalkH * 0.5f,
                    intArrayOf(
                        AndroidColor.parseColor("#FFFFFF"),
                        AndroidColor.parseColor("#EAE7DC"),
                        AndroidColor.parseColor("#D4CFC2")
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(RectF(0f, -chalkH * 0.5f, chalkLen, chalkH * 0.5f), 5f, 5f, chalkPaint)
            // Tiny chalk glow dot at contact point
            val tipGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xAAFFFFFF.toInt() }
            canvas.drawCircle(u * 0.02f, 0f, chalkH * 0.36f, tipGlow)
        } else {
            // Board marker body + colored nib tip
            val nibPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = inkColorArgb }
            val nib = Path().apply {
                moveTo(0f, 0f)
                lineTo(u * 0.14f, -u * 0.055f)
                lineTo(u * 0.14f, u * 0.055f)
                close()
            }
            canvas.drawPath(nib, nibPaint)

            val conePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#334155") }
            val cone = Path().apply {
                moveTo(u * 0.13f, -u * 0.06f)
                lineTo(u * 0.28f, -u * 0.095f)
                lineTo(u * 0.28f, u * 0.095f)
                lineTo(u * 0.13f, u * 0.06f)
                close()
            }
            canvas.drawPath(cone, conePaint)

            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, -u * 0.095f, 0f, u * 0.095f,
                    intArrayOf(
                        AndroidColor.parseColor("#F8FAFC"),
                        AndroidColor.parseColor("#E2E8F0"),
                        AndroidColor.parseColor("#CBD5E1")
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(
                RectF(u * 0.27f, -u * 0.095f, u * 1.15f, u * 0.095f),
                u * 0.04f, u * 0.04f, bodyPaint
            )
            // Colored accent ring matching ink
            canvas.drawRect(RectF(u * 0.88f, -u * 0.095f, u * 1.06f, u * 0.095f), nibPaint)
        }

        // Skin tone gradient (warm natural medium tone)
        val skinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                u * 0.25f, -u * 0.18f, u * 1.25f, u * 0.78f,
                intArrayOf(
                    AndroidColor.parseColor("#E5B58B"),
                    AndroidColor.parseColor("#D9A276"),
                    AndroidColor.parseColor("#C78D60")
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        val skinEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (u * 0.018f).coerceAtLeast(1.4f)
            color = 0x44593518
        }

        // Middle & ring curled fingers underneath tool
        val underFinger = RectF(u * 0.34f, u * 0.02f, u * 0.88f, u * 0.42f)
        canvas.drawRoundRect(underFinger, u * 0.16f, u * 0.16f, skinPaint)
        canvas.drawRoundRect(underFinger, u * 0.16f, u * 0.16f, skinEdge)

        // Palm & back of hand
        val palmPath = Path().apply {
            moveTo(u * 0.55f, -u * 0.18f)
            cubicTo(u * 0.92f, -u * 0.24f, u * 1.38f, u * 0.02f, u * 1.56f, u * 0.46f)
            lineTo(u * 1.18f, u * 0.82f)
            cubicTo(u * 0.86f, u * 0.72f, u * 0.58f, u * 0.42f, u * 0.50f, u * 0.16f)
            close()
        }
        canvas.drawPath(palmPath, skinPaint)
        canvas.drawPath(palmPath, skinEdge)

        // Index finger resting along top of chalk/marker
        val indexRect = RectF(u * 0.28f, -u * 0.19f, u * 0.96f, u * 0.04f)
        canvas.drawRoundRect(indexRect, u * 0.11f, u * 0.11f, skinPaint)
        canvas.drawRoundRect(indexRect, u * 0.11f, u * 0.11f, skinEdge)

        // Soft fingernail highlight
        val nailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x88F6DEC8.toInt() }
        canvas.drawRoundRect(
            RectF(u * 0.31f, -u * 0.145f, u * 0.42f, -u * 0.02f),
            u * 0.04f, u * 0.04f, nailPaint
        )

        // Thumb wrapping across lower side of tool
        val thumbRect = RectF(u * 0.38f, -u * 0.02f, u * 0.84f, u * 0.22f)
        canvas.drawRoundRect(thumbRect, u * 0.11f, u * 0.11f, skinPaint)
        canvas.drawRoundRect(thumbRect, u * 0.11f, u * 0.11f, skinEdge)

        // Crisp subtle shirt sleeve cuff at wrist
        val sleevePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isChalk) AndroidColor.parseColor("#3E5648") else AndroidColor.parseColor("#334155")
        }
        val sleeve = Path().apply {
            moveTo(u * 1.38f, u * 0.24f)
            lineTo(u * 2.05f, u * 0.62f)
            lineTo(u * 1.65f, u * 1.24f)
            lineTo(u * 1.04f, u * 0.78f)
            close()
        }
        canvas.drawPath(sleeve, sleevePaint)

        canvas.restore()
    }
}
