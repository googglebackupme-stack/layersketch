package com.example.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.model.PenStyle
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ultra-realistic Artist Pen, Pencil, Fountain Pen, Marker & Hand Renderer.
 * Supports 360-degree rotation, customizable size scaling, and 5 distinct artistic styles.
 * Creates a viral "drawing live by hand" effect for video export and in-app preview playback.
 */
object PenStylusRenderer {

  /**
   * Draws realistic artist pen/hand overlay onto Android Graphics Canvas (used during MP4 video export).
   */
  fun drawPenToCanvas(
    canvas: Canvas,
    tipX: Float,
    tipY: Float,
    scale: Float = 1.0f,
    angleDegrees: Float = 318f,
    penStyle: PenStyle = PenStyle.DIGITAL_STYLUS,
    isTouching: Boolean = true,
    speedNorm: Float = 0.0f,
    tiltOffsetDeg: Float = 0.0f,
    suppressFx: Boolean = false
  ) {
    val s = scale.coerceIn(0.4f, 3.5f)
    val dynamicAngle = angleDegrees + tiltOffsetDeg.coerceIn(-7f, 7f)
    val angleRad = Math.toRadians(dynamicAngle.toDouble()).toFloat()
    val ux = cos(angleRad)
    val uy = sin(angleRad)
    val vx = -uy
    val vy = ux

    // 1. Dynamic Contact Shadow on Paper Canvas (tight & crisp when drawing, softer & wider when lifted/fast)
    if (penStyle != PenStyle.ARTIST_HAND && !suppressFx) {
      val lift = if (isTouching) (speedNorm.coerceIn(0f, 1f) * 0.45f) else (0.75f + speedNorm.coerceIn(0f, 1f) * 0.4f)
      val shadowAlpha = (48f - lift * 22f).toInt().coerceIn(18, 52)
      val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = android.graphics.Color.BLACK
        alpha = shadowAlpha
      }
      canvas.save()
      canvas.rotate(dynamicAngle, tipX, tipY)
      val shadowOval = RectF(
        tipX - (1.0f - lift * 1.5f) * s,
        tipY + (0.6f + lift * 4.5f) * s,
        tipX + (18.0f + lift * 9.0f) * s,
        tipY + (6.0f + lift * 5.0f) * s
      )
      canvas.drawOval(shadowOval, shadowPaint)
      // Tight dark nib anchor shadow right under the touching point
      if (isTouching) {
        val anchorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.FILL
          color = android.graphics.Color.BLACK
          alpha = (42f * (1f - speedNorm * 0.35f)).toInt().coerceIn(16, 46)
        }
        canvas.drawCircle(tipX + 0.6f * s, tipY + 0.8f * s, 2.1f * s, anchorPaint)
      }
      canvas.restore()
    }

    if (!suppressFx) {
      ExtraBrushStylusRenderer.drawBrushTipFxToCanvas(
        canvas = canvas,
        tipX = tipX,
        tipY = tipY,
        s = s,
        penStyle = penStyle,
        isTouching = isTouching,
        speedNorm = speedNorm,
        phaseSeed = (tipX * 0.013f + tipY * 0.017f)
      )
    }

    when (penStyle) {
      PenStyle.DIGITAL_STYLUS -> drawDigitalStylusToCanvas(canvas, tipX, tipY, s, ux, uy, vx, vy)
      PenStyle.GRAPHITE_PENCIL -> drawGraphitePencilToCanvas(canvas, tipX, tipY, s, ux, uy, vx, vy)
      PenStyle.FOUNTAIN_PEN -> drawFountainPenToCanvas(canvas, tipX, tipY, s, ux, uy, vx, vy)
      PenStyle.ART_MARKER -> drawArtMarkerToCanvas(canvas, tipX, tipY, s, ux, uy, vx, vy)
      PenStyle.ARTIST_HAND -> drawArtistHandToCanvas(canvas, tipX, tipY, s, dynamicAngle)
      PenStyle.CALLIGRAPHY_BRUSH -> ExtraBrushStylusRenderer.drawCalligraphyBrushToCanvas(canvas, tipX, tipY, s, ux, uy, vx, vy)
      PenStyle.BAMBOO_QALAM -> ExtraBrushStylusRenderer.drawBambooQalamToCanvas(canvas, tipX, tipY, s, ux, uy, vx, vy)
      PenStyle.CHARCOAL_STICK -> ExtraBrushStylusRenderer.drawCharcoalStickToCanvas(canvas, tipX, tipY, s, ux, uy, vx, vy)
      PenStyle.MECHANICAL_PENCIL -> ExtraBrushStylusRenderer.drawMechanicalPencilToCanvas(canvas, tipX, tipY, s, ux, uy, vx, vy)
      PenStyle.BLENDING_STUMP -> ExtraBrushStylusRenderer.drawBlendingStumpToCanvas(canvas, tipX, tipY, s, ux, uy, vx, vy)
      PenStyle.DIP_GPEN -> ExtraBrushStylusRenderer.drawDipGPenToCanvas(canvas, tipX, tipY, s, ux, uy, vx, vy)
      PenStyle.SANGUINE_CRAYON -> ExtraBrushStylusRenderer.drawSanguineCrayonToCanvas(canvas, tipX, tipY, s, ux, uy, vx, vy)
    }
  }

  /**
   * Draws realistic artist pen/hand overlay onto Compose DrawScope (used during in-app video playback preview).
   */
  fun drawPenToDrawScope(
    drawScope: DrawScope,
    tipX: Float,
    tipY: Float,
    scale: Float = 1.0f,
    angleDegrees: Float = 318f,
    penStyle: PenStyle = PenStyle.DIGITAL_STYLUS,
    isTouching: Boolean = true,
    speedNorm: Float = 0.0f,
    tiltOffsetDeg: Float = 0.0f,
    suppressFx: Boolean = false
  ) {
    val s = scale.coerceIn(0.4f, 3.5f)
    val dynamicAngle = angleDegrees + tiltOffsetDeg.coerceIn(-7f, 7f)
    val angleRad = Math.toRadians(dynamicAngle.toDouble()).toFloat()
    val ux = cos(angleRad)
    val uy = sin(angleRad)
    val vx = -uy
    val vy = ux

    // 1. Dynamic Contact Shadow on Paper Canvas
    if (penStyle != PenStyle.ARTIST_HAND && !suppressFx) {
      val lift = if (isTouching) (speedNorm.coerceIn(0f, 1f) * 0.45f) else (0.75f + speedNorm.coerceIn(0f, 1f) * 0.4f)
      val shadowAlpha = (0.20f - lift * 0.09f).coerceIn(0.08f, 0.22f)
      drawScope.rotate(degrees = dynamicAngle, pivot = Offset(tipX, tipY)) {
        drawOval(
          color = Color.Black.copy(alpha = shadowAlpha),
          topLeft = Offset(tipX - (1.0f - lift * 1.5f) * s, tipY + (0.6f + lift * 4.5f) * s),
          size = Size((19f + lift * 9f) * s, (5.5f + lift * 2.5f) * s)
        )
        if (isTouching) {
          drawCircle(
            color = Color.Black.copy(alpha = (0.17f * (1f - speedNorm * 0.35f)).coerceIn(0.06f, 0.19f)),
            radius = 2.1f * s,
            center = Offset(tipX + 0.6f * s, tipY + 0.8f * s)
          )
        }
      }
    }

    if (!suppressFx) {
      ExtraBrushStylusRenderer.drawBrushTipFxToDrawScope(
        ds = drawScope,
        tipX = tipX,
        tipY = tipY,
        s = s,
        penStyle = penStyle,
        isTouching = isTouching,
        speedNorm = speedNorm,
        phaseSeed = (tipX * 0.013f + tipY * 0.017f)
      )
    }

    when (penStyle) {
      PenStyle.DIGITAL_STYLUS -> drawDigitalStylusToDrawScope(drawScope, tipX, tipY, s, ux, uy, vx, vy)
      PenStyle.GRAPHITE_PENCIL -> drawGraphitePencilToDrawScope(drawScope, tipX, tipY, s, ux, uy, vx, vy)
      PenStyle.FOUNTAIN_PEN -> drawFountainPenToDrawScope(drawScope, tipX, tipY, s, ux, uy, vx, vy)
      PenStyle.ART_MARKER -> drawArtMarkerToDrawScope(drawScope, tipX, tipY, s, ux, uy, vx, vy)
      PenStyle.ARTIST_HAND -> drawArtistHandToDrawScope(drawScope, tipX, tipY, s, dynamicAngle)
      PenStyle.CALLIGRAPHY_BRUSH -> ExtraBrushStylusRenderer.drawCalligraphyBrushToDrawScope(drawScope, tipX, tipY, s, ux, uy, vx, vy)
      PenStyle.BAMBOO_QALAM -> ExtraBrushStylusRenderer.drawBambooQalamToDrawScope(drawScope, tipX, tipY, s, ux, uy, vx, vy)
      PenStyle.CHARCOAL_STICK -> ExtraBrushStylusRenderer.drawCharcoalStickToDrawScope(drawScope, tipX, tipY, s, ux, uy, vx, vy)
      PenStyle.MECHANICAL_PENCIL -> ExtraBrushStylusRenderer.drawMechanicalPencilToDrawScope(drawScope, tipX, tipY, s, ux, uy, vx, vy)
      PenStyle.BLENDING_STUMP -> ExtraBrushStylusRenderer.drawBlendingStumpToDrawScope(drawScope, tipX, tipY, s, ux, uy, vx, vy)
      PenStyle.DIP_GPEN -> ExtraBrushStylusRenderer.drawDipGPenToDrawScope(drawScope, tipX, tipY, s, ux, uy, vx, vy)
      PenStyle.SANGUINE_CRAYON -> ExtraBrushStylusRenderer.drawSanguineCrayonToDrawScope(drawScope, tipX, tipY, s, ux, uy, vx, vy)
    }
  }

  // ==========================================
  // 1. DIGITAL STYLUS (ডিজিটাল স্টাইলাস)
  // ==========================================

  private fun drawDigitalStylusToCanvas(
    canvas: Canvas,
    tipX: Float, tipY: Float, s: Float,
    ux: Float, uy: Float, vx: Float, vy: Float
  ) {
    val nibLen = 17f * s
    val nibW = 4.0f * s
    val pBaseLeftX = tipX + ux * nibLen - vx * nibW
    val pBaseLeftY = tipY + uy * nibLen - vy * nibW
    val pBaseRightX = tipX + ux * nibLen + vx * nibW
    val pBaseRightY = tipY + uy * nibLen + vy * nibW

    // Nib left & right shades
    val nibLeft = Path().apply {
      moveTo(tipX, tipY)
      lineTo(pBaseLeftX, pBaseLeftY)
      lineTo(tipX + ux * nibLen, tipY + uy * nibLen)
      close()
    }
    val nibPaintLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(148, 163, 184) }
    canvas.drawPath(nibLeft, nibPaintLeft)

    val nibRight = Path().apply {
      moveTo(tipX, tipY)
      lineTo(tipX + ux * nibLen, tipY + uy * nibLen)
      lineTo(pBaseRightX, pBaseRightY)
      close()
    }
    val nibPaintRight = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(226, 232, 240) }
    canvas.drawPath(nibRight, nibPaintRight)

    // Ball tip
    val tipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(15, 23, 42) }
    canvas.drawCircle(tipX, tipY, 1.4f * s, tipPaint)

    // Chrome Collar Ring
    val ringLen = 4.5f * s
    val ringStart = nibLen
    val ringEnd = ringStart + ringLen
    val ringW = 4.4f * s
    val ringPath = createQuadPath(tipX, tipY, ringStart, ringEnd, ringW, ringW, ux, uy, vx, vy)
    val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(241, 245, 249) }
    canvas.drawPath(ringPath, ringPaint)

    // Gold accent
    val accentStart = ringStart + 1.5f * s
    val accentEnd = accentStart + 1.2f * s
    val accentPath = createQuadPath(tipX, tipY, accentStart, accentEnd, ringW, ringW, ux, uy, vx, vy)
    val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(245, 158, 11) }
    canvas.drawPath(accentPath, accentPaint)

    // Body
    val bodyStart = ringEnd
    val bodyEnd = bodyStart + 58f * s
    val bodyW = 4.6f * s
    val bodyPath = createQuadPath(tipX, tipY, bodyStart, bodyEnd, bodyW, bodyW, ux, uy, vx, vy)
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(30, 41, 59) }
    canvas.drawPath(bodyPath, bodyPaint)

    // Highlight
    val hlOffset = 1.0f * s
    val hlW = 1.4f * s
    val hlPath = Path().apply {
      moveTo(tipX + ux * bodyStart + vx * hlOffset, tipY + uy * bodyStart + vy * hlOffset)
      lineTo(tipX + ux * bodyEnd + vx * hlOffset, tipY + uy * bodyEnd + vy * hlOffset)
      lineTo(tipX + ux * bodyEnd + vx * (hlOffset + hlW), tipY + uy * bodyEnd + vy * (hlOffset + hlW))
      lineTo(tipX + ux * bodyStart + vx * (hlOffset + hlW), tipY + uy * bodyStart + vy * (hlOffset + hlW))
      close()
    }
    val hlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(71, 85, 105) }
    canvas.drawPath(hlPath, hlPaint)

    // Cap
    canvas.drawCircle(tipX + ux * bodyEnd, tipY + uy * bodyEnd, bodyW, tipPaint)
  }

  private fun drawDigitalStylusToDrawScope(
    drawScope: DrawScope,
    tipX: Float, tipY: Float, s: Float,
    ux: Float, uy: Float, vx: Float, vy: Float
  ) {
    val nibLen = 17f * s
    val nibW = 4.0f * s
    val pTip = Offset(tipX, tipY)
    val pBaseLeft = Offset(tipX + ux * nibLen - vx * nibW, tipY + uy * nibLen - vy * nibW)
    val pBaseRight = Offset(tipX + ux * nibLen + vx * nibW, tipY + uy * nibLen + vy * nibW)
    val pCenter = Offset(tipX + ux * nibLen, tipY + uy * nibLen)

    val leftNib = androidx.compose.ui.graphics.Path().apply {
      moveTo(pTip.x, pTip.y); lineTo(pBaseLeft.x, pBaseLeft.y); lineTo(pCenter.x, pCenter.y); close()
    }
    drawScope.drawPath(leftNib, Color(0xFF94A3B8))

    val rightNib = androidx.compose.ui.graphics.Path().apply {
      moveTo(pTip.x, pTip.y); lineTo(pCenter.x, pCenter.y); lineTo(pBaseRight.x, pBaseRight.y); close()
    }
    drawScope.drawPath(rightNib, Color(0xFFE2E8F0))

    drawScope.drawCircle(Color(0xFF0F172A), 1.4f * s, pTip)

    val ringStart = nibLen
    val ringEnd = ringStart + 4.5f * s
    val ringW = 4.4f * s
    drawScopeQuad(drawScope, tipX, tipY, ringStart, ringEnd, ringW, ringW, ux, uy, vx, vy, Color(0xFFF1F5F9))

    val accentStart = ringStart + 1.5f * s
    val accentEnd = accentStart + 1.2f * s
    drawScopeQuad(drawScope, tipX, tipY, accentStart, accentEnd, ringW, ringW, ux, uy, vx, vy, Color(0xFFF59E0B))

    val bodyStart = ringEnd
    val bodyEnd = bodyStart + 58f * s
    val bodyW = 4.6f * s
    drawScopeQuad(drawScope, tipX, tipY, bodyStart, bodyEnd, bodyW, bodyW, ux, uy, vx, vy, Color(0xFF1E293B))

    val hlOffset = 1.0f * s
    val hlW = 1.4f * s
    val hlPath = androidx.compose.ui.graphics.Path().apply {
      moveTo(tipX + ux * bodyStart + vx * hlOffset, tipY + uy * bodyStart + vy * hlOffset)
      lineTo(tipX + ux * bodyEnd + vx * hlOffset, tipY + uy * bodyEnd + vy * hlOffset)
      lineTo(tipX + ux * bodyEnd + vx * (hlOffset + hlW), tipY + uy * bodyEnd + vy * (hlOffset + hlW))
      lineTo(tipX + ux * bodyStart + vx * (hlOffset + hlW), tipY + uy * bodyStart + vy * (hlOffset + hlW))
      close()
    }
    drawScope.drawPath(hlPath, Color(0xFF475569))

    drawScope.drawCircle(Color(0xFF0F172A), bodyW, Offset(tipX + ux * bodyEnd, tipY + uy * bodyEnd))
  }

  // ==========================================
  // 2. GRAPHITE WOODEN PENCIL (কাঠের পেনসিল)
  // ==========================================

  private fun drawGraphitePencilToCanvas(
    canvas: Canvas,
    tipX: Float, tipY: Float, s: Float,
    ux: Float, uy: Float, vx: Float, vy: Float
  ) {
    // 1. Sharpened Graphite Lead Core
    val leadLen = 7.5f * s
    val leadW = 1.6f * s
    val leadCone = Path().apply {
      moveTo(tipX, tipY)
      lineTo(tipX + ux * leadLen - vx * leadW, tipY + uy * leadLen - vy * leadW)
      lineTo(tipX + ux * leadLen + vx * leadW, tipY + uy * leadLen + vy * leadW)
      close()
    }
    val leadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(30, 41, 59) }
    canvas.drawPath(leadCone, leadPaint)

    // 2. Carved Natural Cedar Wood Collar
    val woodEnd = leadLen + 15.5f * s
    val pencilW = 4.6f * s
    val woodLeft = Path().apply {
      moveTo(tipX + ux * leadLen - vx * leadW, tipY + uy * leadLen - vy * leadW)
      lineTo(tipX + ux * woodEnd - vx * pencilW, tipY + uy * woodEnd - vy * pencilW)
      lineTo(tipX + ux * woodEnd, tipY + uy * woodEnd)
      lineTo(tipX + ux * leadLen, tipY + uy * leadLen)
      close()
    }
    val woodPaintLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(212, 163, 115) } // Shaded cedar
    canvas.drawPath(woodLeft, woodPaintLeft)

    val woodRight = Path().apply {
      moveTo(tipX + ux * leadLen + vx * leadW, tipY + uy * leadLen + vy * leadW)
      lineTo(tipX + ux * woodEnd + vx * pencilW, tipY + uy * woodEnd + vy * pencilW)
      lineTo(tipX + ux * woodEnd, tipY + uy * woodEnd)
      lineTo(tipX + ux * leadLen, tipY + uy * leadLen)
      close()
    }
    val woodPaintRight = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(238, 206, 169) } // Light wood
    canvas.drawPath(woodRight, woodPaintRight)

    // 3. Hexagonal Yellow Pencil Body (3 Beveled Facets)
    val bodyEnd = woodEnd + 50f * s
    val facetW = pencilW * 0.65f

    // Center bright facet
    val centerFacet = createQuadPath(tipX, tipY, woodEnd, bodyEnd, facetW * 0.5f, facetW * 0.5f, ux, uy, vx, vy)
    val yellowCenter = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(250, 204, 21) } // Yellow 400
    canvas.drawPath(centerFacet, yellowCenter)

    // Left shaded facet
    val leftFacet = Path().apply {
      moveTo(tipX + ux * woodEnd - vx * pencilW, tipY + uy * woodEnd - vy * pencilW)
      lineTo(tipX + ux * bodyEnd - vx * pencilW, tipY + uy * bodyEnd - vy * pencilW)
      lineTo(tipX + ux * bodyEnd - vx * (facetW * 0.5f), tipY + uy * bodyEnd - vy * (facetW * 0.5f))
      lineTo(tipX + ux * woodEnd - vx * (facetW * 0.5f), tipY + uy * woodEnd - vy * (facetW * 0.5f))
      close()
    }
    val yellowLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(202, 138, 4) } // Yellow 600
    canvas.drawPath(leftFacet, yellowLeft)

    // Right highlight facet
    val rightFacet = Path().apply {
      moveTo(tipX + ux * woodEnd + vx * (facetW * 0.5f), tipY + uy * woodEnd + vy * (facetW * 0.5f))
      lineTo(tipX + ux * bodyEnd + vx * (facetW * 0.5f), tipY + uy * bodyEnd + vy * (facetW * 0.5f))
      lineTo(tipX + ux * bodyEnd + vx * pencilW, tipY + uy * bodyEnd + vy * pencilW)
      lineTo(tipX + ux * woodEnd + vx * pencilW, tipY + uy * woodEnd + vy * pencilW)
      close()
    }
    val yellowRight = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(253, 224, 71) } // Yellow 300
    canvas.drawPath(rightFacet, yellowRight)

    // 4. Aluminum Metal Ferrule (সিলভার রিং)
    val ferruleEnd = bodyEnd + 8.5f * s
    val ferrulePath = createQuadPath(tipX, tipY, bodyEnd, ferruleEnd, pencilW + 0.2f * s, pencilW + 0.2f * s, ux, uy, vx, vy)
    val ferrulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(203, 213, 225) }
    canvas.drawPath(ferrulePath, ferrulePaint)

    // Ferrule crimp rings
    val crimpPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(100, 116, 139) }
    canvas.drawLine(
      tipX + ux * (bodyEnd + 3.0f * s) - vx * pencilW, tipY + uy * (bodyEnd + 3.0f * s) - vy * pencilW,
      tipX + ux * (bodyEnd + 3.0f * s) + vx * pencilW, tipY + uy * (bodyEnd + 3.0f * s) + vy * pencilW,
      crimpPaint
    )

    // 5. Pink Rubber Eraser (গোলাপি রাবার)
    val eraserEnd = ferruleEnd + 7.5f * s
    val eraserPath = createQuadPath(tipX, tipY, ferruleEnd, eraserEnd, pencilW * 0.95f, pencilW * 0.95f, ux, uy, vx, vy)
    val eraserPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(251, 113, 133) } // Rose pink
    canvas.drawPath(eraserPath, eraserPaint)
    canvas.drawCircle(tipX + ux * eraserEnd, tipY + uy * eraserEnd, pencilW * 0.95f, eraserPaint)
  }

  private fun drawGraphitePencilToDrawScope(
    drawScope: DrawScope,
    tipX: Float, tipY: Float, s: Float,
    ux: Float, uy: Float, vx: Float, vy: Float
  ) {
    val leadLen = 7.5f * s
    val leadW = 1.6f * s
    val leadCone = androidx.compose.ui.graphics.Path().apply {
      moveTo(tipX, tipY)
      lineTo(tipX + ux * leadLen - vx * leadW, tipY + uy * leadLen - vy * leadW)
      lineTo(tipX + ux * leadLen + vx * leadW, tipY + uy * leadLen + vy * leadW)
      close()
    }
    drawScope.drawPath(leadCone, Color(0xFF1E293B))

    val woodEnd = leadLen + 15.5f * s
    val pencilW = 4.6f * s
    val woodLeft = androidx.compose.ui.graphics.Path().apply {
      moveTo(tipX + ux * leadLen - vx * leadW, tipY + uy * leadLen - vy * leadW)
      lineTo(tipX + ux * woodEnd - vx * pencilW, tipY + uy * woodEnd - vy * pencilW)
      lineTo(tipX + ux * woodEnd, tipY + uy * woodEnd)
      lineTo(tipX + ux * leadLen, tipY + uy * leadLen)
      close()
    }
    drawScope.drawPath(woodLeft, Color(0xFFD4A373))

    val woodRight = androidx.compose.ui.graphics.Path().apply {
      moveTo(tipX + ux * leadLen + vx * leadW, tipY + uy * leadLen + vy * leadW)
      lineTo(tipX + ux * woodEnd + vx * pencilW, tipY + uy * woodEnd + vy * pencilW)
      lineTo(tipX + ux * woodEnd, tipY + uy * woodEnd)
      lineTo(tipX + ux * leadLen, tipY + uy * leadLen)
      close()
    }
    drawScope.drawPath(woodRight, Color(0xFFEECEA9))

    val bodyEnd = woodEnd + 50f * s
    val facetW = pencilW * 0.65f

    drawScopeQuad(drawScope, tipX, tipY, woodEnd, bodyEnd, facetW * 0.5f, facetW * 0.5f, ux, uy, vx, vy, Color(0xFFFACC15))

    val leftFacet = androidx.compose.ui.graphics.Path().apply {
      moveTo(tipX + ux * woodEnd - vx * pencilW, tipY + uy * woodEnd - vy * pencilW)
      lineTo(tipX + ux * bodyEnd - vx * pencilW, tipY + uy * bodyEnd - vy * pencilW)
      lineTo(tipX + ux * bodyEnd - vx * (facetW * 0.5f), tipY + uy * bodyEnd - vy * (facetW * 0.5f))
      lineTo(tipX + ux * woodEnd - vx * (facetW * 0.5f), tipY + uy * woodEnd - vy * (facetW * 0.5f))
      close()
    }
    drawScope.drawPath(leftFacet, Color(0xFFCA8A04))

    val rightFacet = androidx.compose.ui.graphics.Path().apply {
      moveTo(tipX + ux * woodEnd + vx * (facetW * 0.5f), tipY + uy * woodEnd + vy * (facetW * 0.5f))
      lineTo(tipX + ux * bodyEnd + vx * (facetW * 0.5f), tipY + uy * bodyEnd + vy * (facetW * 0.5f))
      lineTo(tipX + ux * bodyEnd + vx * pencilW, tipY + uy * bodyEnd + vy * pencilW)
      lineTo(tipX + ux * woodEnd + vx * pencilW, tipY + uy * woodEnd + vy * pencilW)
      close()
    }
    drawScope.drawPath(rightFacet, Color(0xFFFDE047))

    val ferruleEnd = bodyEnd + 8.5f * s
    drawScopeQuad(drawScope, tipX, tipY, bodyEnd, ferruleEnd, pencilW + 0.2f * s, pencilW + 0.2f * s, ux, uy, vx, vy, Color(0xFFCBD5E1))

    val eraserEnd = ferruleEnd + 7.5f * s
    drawScopeQuad(drawScope, tipX, tipY, ferruleEnd, eraserEnd, pencilW * 0.95f, pencilW * 0.95f, ux, uy, vx, vy, Color(0xFFFB7185))
    drawScope.drawCircle(Color(0xFFFB7185), pencilW * 0.95f, Offset(tipX + ux * eraserEnd, tipY + uy * eraserEnd))
  }

  // ==========================================
  // 3. FOUNTAIN PEN (ফাউন্টেন পেন)
  // ==========================================

  private fun drawFountainPenToCanvas(
    canvas: Canvas,
    tipX: Float, tipY: Float, s: Float,
    ux: Float, uy: Float, vx: Float, vy: Float
  ) {
    // 1. Ornate Gold Nib with Flared Shoulders
    val nibLen = 18f * s
    val shoulderDist = 11f * s
    val shoulderW = 5.2f * s
    val baseW = 3.6f * s

    val nibPath = Path().apply {
      moveTo(tipX, tipY)
      lineTo(tipX + ux * shoulderDist - vx * shoulderW, tipY + uy * shoulderDist - vy * shoulderW)
      lineTo(tipX + ux * nibLen - vx * baseW, tipY + uy * nibLen - vy * baseW)
      lineTo(tipX + ux * nibLen + vx * baseW, tipY + uy * nibLen + vy * baseW)
      lineTo(tipX + ux * shoulderDist + vx * shoulderW, tipY + uy * shoulderDist + vy * shoulderW)
      close()
    }
    val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(245, 158, 11) } // Amber Gold 500
    canvas.drawPath(nibPath, goldPaint)

    // Center Slit & Breather Hole
    val slitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.rgb(120, 53, 15)
      strokeWidth = 0.9f * s
      style = Paint.Style.STROKE
    }
    canvas.drawLine(tipX, tipY, tipX + ux * (shoulderDist + 1f * s), tipY + uy * (shoulderDist + 1f * s), slitPaint)

    val breatherPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(120, 53, 15) }
    canvas.drawCircle(tipX + ux * (shoulderDist + 1f * s), tipY + uy * (shoulderDist + 1f * s), 0.9f * s, breatherPaint)

    // 2. Black Lacquer Section Grip
    val gripEnd = nibLen + 15f * s
    val gripW = 4.2f * s
    val gripPath = createQuadPath(tipX, tipY, nibLen, gripEnd, baseW, gripW, ux, uy, vx, vy)
    val gripPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(15, 23, 42) }
    canvas.drawPath(gripPath, gripPaint)

    // 3. Gold Gilded Ring Collar
    val ringEnd = gripEnd + 3.0f * s
    val ringPath = createQuadPath(tipX, tipY, gripEnd, ringEnd, gripW + 0.4f * s, gripW + 0.4f * s, ux, uy, vx, vy)
    val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(251, 191, 36) } // Bright Gold
    canvas.drawPath(ringPath, ringPaint)

    // 4. Glossy Deep Midnight Barrel
    val barrelEnd = ringEnd + 48f * s
    val barrelW = 4.8f * s
    val barrelPath = createQuadPath(tipX, tipY, ringEnd, barrelEnd, barrelW, barrelW, ux, uy, vx, vy)
    val barrelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(30, 27, 75) } // Rich Indigo-950
    canvas.drawPath(barrelPath, barrelPaint)

    // Gold End Finial
    val endPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(245, 158, 11) }
    canvas.drawCircle(tipX + ux * barrelEnd, tipY + uy * barrelEnd, barrelW, endPaint)
  }

  private fun drawFountainPenToDrawScope(
    drawScope: DrawScope,
    tipX: Float, tipY: Float, s: Float,
    ux: Float, uy: Float, vx: Float, vy: Float
  ) {
    val nibLen = 18f * s
    val shoulderDist = 11f * s
    val shoulderW = 5.2f * s
    val baseW = 3.6f * s

    val nibPath = androidx.compose.ui.graphics.Path().apply {
      moveTo(tipX, tipY)
      lineTo(tipX + ux * shoulderDist - vx * shoulderW, tipY + uy * shoulderDist - vy * shoulderW)
      lineTo(tipX + ux * nibLen - vx * baseW, tipY + uy * nibLen - vy * baseW)
      lineTo(tipX + ux * nibLen + vx * baseW, tipY + uy * nibLen + vy * baseW)
      lineTo(tipX + ux * shoulderDist + vx * shoulderW, tipY + uy * shoulderDist + vy * shoulderW)
      close()
    }
    drawScope.drawPath(nibPath, Color(0xFFF59E0B))

    // Breather hole
    drawScope.drawCircle(Color(0xFF78350F), 0.9f * s, Offset(tipX + ux * (shoulderDist + 1f * s), tipY + uy * (shoulderDist + 1f * s)))

    val gripEnd = nibLen + 15f * s
    val gripW = 4.2f * s
    drawScopeQuad(drawScope, tipX, tipY, nibLen, gripEnd, baseW, gripW, ux, uy, vx, vy, Color(0xFF0F172A))

    val ringEnd = gripEnd + 3.0f * s
    drawScopeQuad(drawScope, tipX, tipY, gripEnd, ringEnd, gripW + 0.4f * s, gripW + 0.4f * s, ux, uy, vx, vy, Color(0xFFFBBF24))

    val barrelEnd = ringEnd + 48f * s
    val barrelW = 4.8f * s
    drawScopeQuad(drawScope, tipX, tipY, ringEnd, barrelEnd, barrelW, barrelW, ux, uy, vx, vy, Color(0xFF1E1B4B))
    drawScope.drawCircle(Color(0xFFF59E0B), barrelW, Offset(tipX + ux * barrelEnd, tipY + uy * barrelEnd))
  }

  // ==========================================
  // 4. ART CHISEL MARKER (কালার মার্কার)
  // ==========================================

  private fun drawArtMarkerToCanvas(
    canvas: Canvas,
    tipX: Float, tipY: Float, s: Float,
    ux: Float, uy: Float, vx: Float, vy: Float
  ) {
    // 1. Chisel Tip
    val nibLen = 12f * s
    val nibW = 5.0f * s
    val chiselPath = Path().apply {
      moveTo(tipX, tipY)
      lineTo(tipX + ux * (nibLen * 0.4f) - vx * (nibW * 0.8f), tipY + uy * (nibLen * 0.4f) - vy * (nibW * 0.8f))
      lineTo(tipX + ux * nibLen - vx * (nibW * 0.6f), tipY + uy * nibLen - vy * (nibW * 0.6f))
      lineTo(tipX + ux * nibLen + vx * (nibW * 0.6f), tipY + uy * nibLen + vy * (nibW * 0.6f))
      lineTo(tipX + ux * (nibLen * 0.2f) + vx * (nibW * 0.8f), tipY + uy * (nibLen * 0.2f) + vy * (nibW * 0.8f))
      close()
    }
    val nibPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(37, 99, 235) } // Royal Marker Blue
    canvas.drawPath(chiselPath, nibPaint)

    // 2. Collar
    val collarEnd = nibLen + 8f * s
    val collarW = 5.2f * s
    val collarPath = createQuadPath(tipX, tipY, nibLen, collarEnd, collarW, collarW, ux, uy, vx, vy)
    val collarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(71, 85, 105) }
    canvas.drawPath(collarPath, collarPaint)

    // 3. Chunky Marker Body
    val bodyEnd = collarEnd + 55f * s
    val bodyW = 6.2f * s
    val bodyPath = createQuadPath(tipX, tipY, collarEnd, bodyEnd, bodyW, bodyW, ux, uy, vx, vy)
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(248, 250, 252) } // Clean Matte White
    canvas.drawPath(bodyPath, bodyPaint)

    // Brand / Color Indicator Band
    val bandStart = collarEnd + 14f * s
    val bandEnd = bandStart + 4.5f * s
    val bandPath = createQuadPath(tipX, tipY, bandStart, bandEnd, bodyW, bodyW, ux, uy, vx, vy)
    canvas.drawPath(bandPath, nibPaint)

    // Flat Marker Cap
    val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(15, 23, 42) }
    val capPath = createQuadPath(tipX, tipY, bodyEnd, bodyEnd + 6f * s, bodyW * 0.95f, bodyW * 0.95f, ux, uy, vx, vy)
    canvas.drawPath(capPath, capPaint)
  }

  private fun drawArtMarkerToDrawScope(
    drawScope: DrawScope,
    tipX: Float, tipY: Float, s: Float,
    ux: Float, uy: Float, vx: Float, vy: Float
  ) {
    val nibLen = 12f * s
    val nibW = 5.0f * s
    val chiselPath = androidx.compose.ui.graphics.Path().apply {
      moveTo(tipX, tipY)
      lineTo(tipX + ux * (nibLen * 0.4f) - vx * (nibW * 0.8f), tipY + uy * (nibLen * 0.4f) - vy * (nibW * 0.8f))
      lineTo(tipX + ux * nibLen - vx * (nibW * 0.6f), tipY + uy * nibLen - vy * (nibW * 0.6f))
      lineTo(tipX + ux * nibLen + vx * (nibW * 0.6f), tipY + uy * nibLen + vy * (nibW * 0.6f))
      lineTo(tipX + ux * (nibLen * 0.2f) + vx * (nibW * 0.8f), tipY + uy * (nibLen * 0.2f) + vy * (nibW * 0.8f))
      close()
    }
    drawScope.drawPath(chiselPath, Color(0xFF2563EB))

    val collarEnd = nibLen + 8f * s
    val collarW = 5.2f * s
    drawScopeQuad(drawScope, tipX, tipY, nibLen, collarEnd, collarW, collarW, ux, uy, vx, vy, Color(0xFF475569))

    val bodyEnd = collarEnd + 55f * s
    val bodyW = 6.2f * s
    drawScopeQuad(drawScope, tipX, tipY, collarEnd, bodyEnd, bodyW, bodyW, ux, uy, vx, vy, Color(0xFFF8FAFC))

    val bandStart = collarEnd + 14f * s
    val bandEnd = bandStart + 4.5f * s
    drawScopeQuad(drawScope, tipX, tipY, bandStart, bandEnd, bodyW, bodyW, ux, uy, vx, vy, Color(0xFF2563EB))

    drawScopeQuad(drawScope, tipX, tipY, bodyEnd, bodyEnd + 6f * s, bodyW * 0.95f, bodyW * 0.95f, ux, uy, vx, vy, Color(0xFF0F172A))
  }

  // ==========================================
  // 5. ARTIST HAND WITH PEN (শিল্পীর হাত ও কলম)
  // ==========================================

  private fun drawArtistHandToCanvas(
    canvas: Canvas,
    tipX: Float,
    tipY: Float,
    s: Float,
    angleDegrees: Float
  ) {
    canvas.save()
    canvas.translate(tipX, tipY)
    canvas.rotate(angleDegrees)

    // 1. Soft Paper Ambient Drop Shadow under Hand and Pencil
    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.FILL
      color = android.graphics.Color.BLACK
      alpha = 32
    }
    // Tip shadow
    canvas.drawOval(RectF(-2f * s, 1.2f * s, 18f * s, 6.5f * s), shadowPaint)
    // Hand/palm shadow
    val handShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.FILL
      color = android.graphics.Color.BLACK
      alpha = 24
    }
    canvas.drawOval(RectF(30f * s, -14f * s, 180f * s, 26f * s), handShadowPaint)

    // 2. Middle Finger (supporting pencil from underneath)
    val midFingerPath = Path().apply {
      moveTo(35f * s, -4.5f * s)
      cubicTo(32f * s, -11f * s, 38f * s, -16f * s, 48f * s, -15.5f * s)
      cubicTo(55f * s, -15f * s, 58f * s, -9f * s, 58f * s, -4.5f * s)
      close()
    }
    val midSkinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.rgb(214, 139, 86) // Deep shade under pencil
    }
    canvas.drawPath(midFingerPath, midSkinPaint)

    // Middle finger nail side accent
    val midNailPath = Path().apply {
      moveTo(37f * s, -12f * s)
      lineTo(44f * s, -14.5f * s)
      lineTo(43f * s, -15f * s)
      lineTo(36f * s, -13f * s)
      close()
    }
    val nailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.rgb(254, 226, 226) // Soft rose nail
    }
    canvas.drawPath(midNailPath, nailPaint)

    // 3. Wooden Drafting Pencil with Graphite Point
    // Graphite point
    val leadPath = Path().apply {
      moveTo(0f, 0f)
      lineTo(9.5f * s, -1.8f * s)
      lineTo(9.5f * s, 1.8f * s)
      close()
    }
    val leadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.rgb(30, 41, 59)
    }
    canvas.drawPath(leadPath, leadPaint)

    // Natural carved cedar wood cone
    val woodPathBottom = Path().apply {
      moveTo(9.5f * s, -1.8f * s)
      lineTo(24f * s, -4.6f * s)
      lineTo(24f * s, 0f)
      lineTo(9.5f * s, 0f)
      close()
    }
    val cedarShadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.rgb(212, 163, 115)
    }
    canvas.drawPath(woodPathBottom, cedarShadePaint)

    val woodPathTop = Path().apply {
      moveTo(9.5f * s, 0f)
      lineTo(24f * s, 0f)
      lineTo(24f * s, 4.6f * s)
      lineTo(9.5f * s, 1.8f * s)
      close()
    }
    val cedarLightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.rgb(238, 206, 169)
    }
    canvas.drawPath(woodPathTop, cedarLightPaint)

    // Hexagonal yellow drafting pencil barrel
    val barrelRectBottom = RectF(24f * s, -4.6f * s, 130f * s, -1.5f * s)
    val yellowShade = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.rgb(202, 138, 4)
    }
    canvas.drawRect(barrelRectBottom, yellowShade)

    val barrelRectCenter = RectF(24f * s, -1.5f * s, 130f * s, 1.5f * s)
    val yellowBright = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.rgb(250, 204, 21)
    }
    canvas.drawRect(barrelRectCenter, yellowBright)

    val barrelRectTop = RectF(24f * s, 1.5f * s, 130f * s, 4.6f * s)
    val yellowLight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.rgb(254, 240, 138)
    }
    canvas.drawRect(barrelRectTop, yellowLight)

    // Brass/Silver Ferrule & Pink Eraser at the back of pencil
    val ferruleRect = RectF(125f * s, -4.5f * s, 133f * s, 4.5f * s)
    val ferrulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.rgb(226, 232, 240)
    }
    canvas.drawRect(ferruleRect, ferrulePaint)

    val eraserRect = RectF(133f * s, -4.2f * s, 138f * s, 4.2f * s)
    val eraserPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.rgb(244, 114, 182)
    }
    canvas.drawRect(eraserRect, eraserPaint)

    // 4. Thumb (gripping firmly on lower side of pencil)
    val thumbPath = Path().apply {
      moveTo(34f * s, -3.8f * s)
      cubicTo(31f * s, -9f * s, 34f * s, -16f * s, 44f * s, -17.5f * s)
      cubicTo(56f * s, -19.5f * s, 68f * s, -23f * s, 84f * s, -24.5f * s)
      cubicTo(98f * s, -25.5f * s, 112f * s, -22f * s, 122f * s, -16f * s)
      lineTo(112f * s, -4.5f * s)
      lineTo(54f * s, -4.2f * s)
      close()
    }
    val skinBasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.rgb(234, 167, 119) // Warm realistic skin
    }
    canvas.drawPath(thumbPath, skinBasePaint)

    // Thumb dorsal highlight
    val thumbHlPath = Path().apply {
      moveTo(44f * s, -16f * s)
      cubicTo(56f * s, -18f * s, 70f * s, -21.5f * s, 86f * s, -23f * s)
      lineTo(86f * s, -20.5f * s)
      cubicTo(70f * s, -19.5f * s, 56f * s, -16.5f * s, 44f * s, -14.5f * s)
      close()
    }
    val skinHlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.rgb(253, 217, 181) // Sunlit skin highlight
    }
    canvas.drawPath(thumbHlPath, skinHlPaint)

    // Thumb nail
    val thumbNailPath = Path().apply {
      moveTo(36f * s, -13f * s)
      cubicTo(38f * s, -16.5f * s, 43f * s, -17f * s, 44f * s, -15f * s)
      cubicTo(43f * s, -13.5f * s, 39f * s, -12.5f * s, 36f * s, -13f * s)
      close()
    }
    canvas.drawPath(thumbNailPath, nailPaint)

    // Thumb knuckle crease line
    val creasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.rgb(192, 120, 72)
      style = Paint.Style.STROKE
      strokeWidth = 1.0f * s
    }
    val thumbCrease = Path().apply {
      moveTo(62f * s, -18f * s)
      quadTo(65f * s, -20f * s, 68f * s, -21.5f * s)
    }
    canvas.drawPath(thumbCrease, creasePaint)

    // 5. Index Finger (arched over top of pencil)
    val indexFingerPath = Path().apply {
      moveTo(26f * s, 3.8f * s)
      cubicTo(24f * s, 8f * s, 28f * s, 13.5f * s, 36f * s, 14.5f * s)
      cubicTo(48f * s, 16f * s, 60f * s, 19f * s, 74f * s, 20f * s)
      cubicTo(90f * s, 21.5f * s, 104f * s, 19.5f * s, 118f * s, 15f * s)
      lineTo(118f * s, 4.5f * s)
      lineTo(48f * s, 4.0f * s)
      close()
    }
    canvas.drawPath(indexFingerPath, skinBasePaint)

    // Index dorsal highlight
    val indexHlPath = Path().apply {
      moveTo(36f * s, 13.5f * s)
      cubicTo(48f * s, 15f * s, 60f * s, 17.5f * s, 74f * s, 18.5f * s)
      lineTo(74f * s, 16.5f * s)
      cubicTo(60f * s, 15.5f * s, 48f * s, 13.5f * s, 36f * s, 12f * s)
      close()
    }
    canvas.drawPath(indexHlPath, skinHlPaint)

    // Index nail
    val indexNailPath = Path().apply {
      moveTo(28f * s, 8f * s)
      cubicTo(30f * s, 12.5f * s, 35f * s, 13f * s, 36f * s, 10.5f * s)
      cubicTo(34f * s, 8.5f * s, 30f * s, 7.5f * s, 28f * s, 8f * s)
      close()
    }
    canvas.drawPath(indexNailPath, nailPaint)

    // Index knuckle creases
    val indexCrease = Path().apply {
      moveTo(60f * s, 14f * s)
      quadTo(63f * s, 16.5f * s, 65f * s, 18.5f * s)
      moveTo(86f * s, 15f * s)
      quadTo(89f * s, 17.5f * s, 92f * s, 19.5f * s)
    }
    canvas.drawPath(indexCrease, creasePaint)

    // 6. Back of Hand & Palm
    val palmPath = Path().apply {
      moveTo(114f * s, 16f * s)
      cubicTo(126f * s, 17f * s, 138f * s, 14.5f * s, 150f * s, 12f * s)
      lineTo(150f * s, -14f * s)
      cubicTo(138f * s, -17f * s, 126f * s, -18f * s, 116f * s, -17f * s)
      close()
    }
    canvas.drawPath(palmPath, skinBasePaint)

    val palmShadowPath = Path().apply {
      moveTo(116f * s, -17f * s)
      cubicTo(126f * s, -18f * s, 138f * s, -17f * s, 150f * s, -14f * s)
      lineTo(150f * s, -9f * s)
      cubicTo(138f * s, -12f * s, 126f * s, -13f * s, 116f * s, -12f * s)
      close()
    }
    val skinShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.rgb(208, 136, 85)
    }
    canvas.drawPath(palmShadowPath, skinShadowPaint)

    // 7. Wrist & Artist Sweater Sleeve Cuff (Arm Anchor)
    val sleevePath = Path().apply {
      moveTo(150f * s, -18f * s)
      lineTo(225f * s, -26f * s)
      lineTo(225f * s, 24f * s)
      lineTo(150f * s, 16f * s)
      close()
    }
    val sleevePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.rgb(30, 41, 59) // Slate 800 artist sweater
    }
    canvas.drawPath(sleevePath, sleevePaint)

    // Ribbed folded cuff band
    val cuffBandPath = Path().apply {
      moveTo(148f * s, -19f * s)
      lineTo(156f * s, -19.5f * s)
      lineTo(156f * s, 17.5f * s)
      lineTo(148f * s, 17f * s)
      close()
    }
    val cuffPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.rgb(51, 65, 85) // Slate 700
    }
    canvas.drawPath(cuffBandPath, cuffPaint)

    val cuffSeamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.rgb(71, 85, 105)
      style = Paint.Style.STROKE
      strokeWidth = 1.2f * s
    }
    canvas.drawLine(148f * s, -19f * s, 148f * s, 17f * s, cuffSeamPaint)

    canvas.restore()
  }

  private fun drawArtistHandToDrawScope(
    drawScope: DrawScope,
    tipX: Float,
    tipY: Float,
    s: Float,
    angleDegrees: Float
  ) {
    drawScope.withTransform({
      translate(left = tipX, top = tipY)
      rotate(degrees = angleDegrees, pivot = Offset.Zero)
    }) {
      // 1. Soft Paper Ambient Drop Shadow
      drawOval(
        color = Color(0x20000000),
        topLeft = Offset(-2f * s, 1.2f * s),
        size = Size(20f * s, 5.3f * s)
      )
      drawOval(
        color = Color(0x18000000),
        topLeft = Offset(30f * s, -14f * s),
        size = Size(150f * s, 40f * s)
      )

      // 2. Middle Finger underneath pencil
      val midFinger = androidx.compose.ui.graphics.Path().apply {
        moveTo(35f * s, -4.5f * s)
        cubicTo(32f * s, -11f * s, 38f * s, -16f * s, 48f * s, -15.5f * s)
        cubicTo(55f * s, -15f * s, 58f * s, -9f * s, 58f * s, -4.5f * s)
        close()
      }
      drawPath(midFinger, Color(0xFFD68B56))

      val midNail = androidx.compose.ui.graphics.Path().apply {
        moveTo(37f * s, -12f * s)
        lineTo(44f * s, -14.5f * s)
        lineTo(43f * s, -15f * s)
        lineTo(36f * s, -13f * s)
        close()
      }
      drawPath(midNail, Color(0xFFFEE2E2))

      // 3. Wooden Drafting Pencil with Graphite Point
      val lead = androidx.compose.ui.graphics.Path().apply {
        moveTo(0f, 0f)
        lineTo(9.5f * s, -1.8f * s)
        lineTo(9.5f * s, 1.8f * s)
        close()
      }
      drawPath(lead, Color(0xFF1E293B))

      val cedarBottom = androidx.compose.ui.graphics.Path().apply {
        moveTo(9.5f * s, -1.8f * s)
        lineTo(24f * s, -4.6f * s)
        lineTo(24f * s, 0f)
        lineTo(9.5f * s, 0f)
        close()
      }
      drawPath(cedarBottom, Color(0xFFD4A373))

      val cedarTop = androidx.compose.ui.graphics.Path().apply {
        moveTo(9.5f * s, 0f)
        lineTo(24f * s, 0f)
        lineTo(24f * s, 4.6f * s)
        lineTo(9.5f * s, 1.8f * s)
        close()
      }
      drawPath(cedarTop, Color(0xFFEED2A9))

      // Hexagonal Yellow Barrel
      drawRect(Color(0xFFCA8A04), Offset(24f * s, -4.6f * s), Size(106f * s, 3.1f * s))
      drawRect(Color(0xFFFACC15), Offset(24f * s, -1.5f * s), Size(106f * s, 3.0f * s))
      drawRect(Color(0xFFFEF08A), Offset(24f * s, 1.5f * s), Size(106f * s, 3.1f * s))

      // Ferrule & Pink Eraser
      drawRect(Color(0xFFE2E8F0), Offset(125f * s, -4.5f * s), Size(8f * s, 9f * s))
      drawRect(Color(0xFFF472B6), Offset(133f * s, -4.2f * s), Size(5f * s, 8.4f * s))

      // 4. Thumb gripping lower pencil
      val thumb = androidx.compose.ui.graphics.Path().apply {
        moveTo(34f * s, -3.8f * s)
        cubicTo(31f * s, -9f * s, 34f * s, -16f * s, 44f * s, -17.5f * s)
        cubicTo(56f * s, -19.5f * s, 68f * s, -23f * s, 84f * s, -24.5f * s)
        cubicTo(98f * s, -25.5f * s, 112f * s, -22f * s, 122f * s, -16f * s)
        lineTo(112f * s, -4.5f * s)
        lineTo(54f * s, -4.2f * s)
        close()
      }
      drawPath(thumb, Color(0xFFEAA777))

      val thumbHl = androidx.compose.ui.graphics.Path().apply {
        moveTo(44f * s, -16f * s)
        cubicTo(56f * s, -18f * s, 70f * s, -21.5f * s, 86f * s, -23f * s)
        lineTo(86f * s, -20.5f * s)
        cubicTo(70f * s, -19.5f * s, 56f * s, -16.5f * s, 44f * s, -14.5f * s)
        close()
      }
      drawPath(thumbHl, Color(0xFFFDD9B5))

      val thumbNail = androidx.compose.ui.graphics.Path().apply {
        moveTo(36f * s, -13f * s)
        cubicTo(38f * s, -16.5f * s, 43f * s, -17f * s, 44f * s, -15f * s)
        cubicTo(43f * s, -13.5f * s, 39f * s, -12.5f * s, 36f * s, -13f * s)
        close()
      }
      drawPath(thumbNail, Color(0xFFFEE2E2))

      // 5. Index Finger over top of pencil
      val indexFinger = androidx.compose.ui.graphics.Path().apply {
        moveTo(26f * s, 3.8f * s)
        cubicTo(24f * s, 8f * s, 28f * s, 13.5f * s, 36f * s, 14.5f * s)
        cubicTo(48f * s, 16f * s, 60f * s, 19f * s, 74f * s, 20f * s)
        cubicTo(90f * s, 21.5f * s, 104f * s, 19.5f * s, 118f * s, 15f * s)
        lineTo(118f * s, 4.5f * s)
        lineTo(48f * s, 4.0f * s)
        close()
      }
      drawPath(indexFinger, Color(0xFFEAA777))

      val indexHl = androidx.compose.ui.graphics.Path().apply {
        moveTo(36f * s, 13.5f * s)
        cubicTo(48f * s, 15f * s, 60f * s, 17.5f * s, 74f * s, 18.5f * s)
        lineTo(74f * s, 16.5f * s)
        cubicTo(60f * s, 15.5f * s, 48f * s, 13.5f * s, 36f * s, 12f * s)
        close()
      }
      drawPath(indexHl, Color(0xFFFDD9B5))

      val indexNail = androidx.compose.ui.graphics.Path().apply {
        moveTo(28f * s, 8f * s)
        cubicTo(30f * s, 12.5f * s, 35f * s, 13f * s, 36f * s, 10.5f * s)
        cubicTo(34f * s, 8.5f * s, 30f * s, 7.5f * s, 28f * s, 8f * s)
        close()
      }
      drawPath(indexNail, Color(0xFFFEE2E2))

      // 6. Back of Hand & Palm
      val palm = androidx.compose.ui.graphics.Path().apply {
        moveTo(114f * s, 16f * s)
        cubicTo(126f * s, 17f * s, 138f * s, 14.5f * s, 150f * s, 12f * s)
        lineTo(150f * s, -14f * s)
        cubicTo(138f * s, -17f * s, 126f * s, -18f * s, 116f * s, -17f * s)
        close()
      }
      drawPath(palm, Color(0xFFEAA777))

      val palmShadow = androidx.compose.ui.graphics.Path().apply {
        moveTo(116f * s, -17f * s)
        cubicTo(126f * s, -18f * s, 138f * s, -17f * s, 150f * s, -14f * s)
        lineTo(150f * s, -9f * s)
        cubicTo(138f * s, -12f * s, 126f * s, -13f * s, 116f * s, -12f * s)
        close()
      }
      drawPath(palmShadow, Color(0xFFD08855))

      // 7. Wrist & Artist Sweater Sleeve Cuff (Arm Anchor)
      val sleeve = androidx.compose.ui.graphics.Path().apply {
        moveTo(150f * s, -18f * s)
        lineTo(225f * s, -26f * s)
        lineTo(225f * s, 24f * s)
        lineTo(150f * s, 16f * s)
        close()
      }
      drawPath(sleeve, Color(0xFF1E293B))

      val cuffBand = androidx.compose.ui.graphics.Path().apply {
        moveTo(148f * s, -19f * s)
        lineTo(156f * s, -19.5f * s)
        lineTo(156f * s, 17.5f * s)
        lineTo(148f * s, 17f * s)
        close()
      }
      drawPath(cuffBand, Color(0xFF334155))

      drawLine(
        color = Color(0xFF475569),
        start = Offset(148f * s, -19f * s),
        end = Offset(148f * s, 17f * s),
        strokeWidth = 1.2f * s
      )
    }
  }

  // ==========================================
  // HELPER GEOMETRY UTILITIES
  // ==========================================

  private fun createQuadPath(
    tipX: Float, tipY: Float,
    startDist: Float, endDist: Float,
    startW: Float, endW: Float,
    ux: Float, uy: Float, vx: Float, vy: Float
  ): Path {
    return Path().apply {
      moveTo(tipX + ux * startDist - vx * startW, tipY + uy * startDist - vy * startW)
      lineTo(tipX + ux * endDist - vx * endW, tipY + uy * endDist - vy * endW)
      lineTo(tipX + ux * endDist + vx * endW, tipY + uy * endDist + vy * endW)
      lineTo(tipX + ux * startDist + vx * startW, tipY + uy * startDist + vy * startW)
      close()
    }
  }

  private fun drawScopeQuad(
    drawScope: DrawScope,
    tipX: Float, tipY: Float,
    startDist: Float, endDist: Float,
    startW: Float, endW: Float,
    ux: Float, uy: Float, vx: Float, vy: Float,
    color: Color
  ) {
    val path = androidx.compose.ui.graphics.Path().apply {
      moveTo(tipX + ux * startDist - vx * startW, tipY + uy * startDist - vy * startW)
      lineTo(tipX + ux * endDist - vx * endW, tipY + uy * endDist - vy * endW)
      lineTo(tipX + ux * endDist + vx * endW, tipY + uy * endDist + vy * endW)
      lineTo(tipX + ux * startDist + vx * startW, tipY + uy * startDist + vy * startW)
      close()
    }
    drawScope.drawPath(path, color)
  }
}
