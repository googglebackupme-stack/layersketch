package com.example.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.model.PenStyle
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders the 7 expanded artist brushes/pens (Calligraphy Brush, Bamboo Qalam, Charcoal Stick,
 * Mechanical Pencil, Blending Stump, Dip G-Pen, Sanguine Crayon) and original per-brush tip FX
 * for both Android Canvas (MP4 export) and Compose DrawScope (live preview).
 */
object ExtraBrushStylusRenderer {

  private fun quadPath(
    tipX: Float, tipY: Float,
    startDist: Float, endDist: Float,
    startW: Float, endW: Float,
    ux: Float, uy: Float, vx: Float, vy: Float
  ): Path = Path().apply {
    moveTo(tipX + ux * startDist - vx * startW, tipY + uy * startDist - vy * startW)
    lineTo(tipX + ux * endDist - vx * endW, tipY + uy * endDist - vy * endW)
    lineTo(tipX + ux * endDist + vx * endW, tipY + uy * endDist + vy * endW)
    lineTo(tipX + ux * startDist + vx * startW, tipY + uy * startDist + vy * startW)
    close()
  }

  private fun dsQuad(
    ds: DrawScope,
    tipX: Float, tipY: Float,
    startDist: Float, endDist: Float,
    startW: Float, endW: Float,
    ux: Float, uy: Float, vx: Float, vy: Float,
    color: Color
  ) {
    val p = androidx.compose.ui.graphics.Path().apply {
      moveTo(tipX + ux * startDist - vx * startW, tipY + uy * startDist - vy * startW)
      lineTo(tipX + ux * endDist - vx * endW, tipY + uy * endDist - vy * endW)
      lineTo(tipX + ux * endDist + vx * endW, tipY + uy * endDist + vy * endW)
      lineTo(tipX + ux * startDist + vx * startW, tipY + uy * startDist + vy * startW)
      close()
    }
    ds.drawPath(p, color)
  }

  private fun fill(argb: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.FILL
    color = argb
  }

  private fun stroke(argb: Int, w: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeWidth = w
    strokeCap = Paint.Cap.ROUND
    color = argb
  }

  // ==========================================
  // ORIGINAL PER-BRUSH TIP FX
  // ==========================================

  fun drawBrushTipFxToCanvas(
    canvas: Canvas,
    tipX: Float, tipY: Float,
    s: Float,
    penStyle: PenStyle,
    isTouching: Boolean,
    speedNorm: Float,
    phaseSeed: Float = 0f
  ) {
    if (!isTouching) return
    val sp = speedNorm.coerceIn(0f, 1f)
    when (penStyle) {
      PenStyle.CALLIGRAPHY_BRUSH, PenStyle.BAMBOO_QALAM, PenStyle.DIP_GPEN, PenStyle.FOUNTAIN_PEN -> {
        // Subtle wet ink sheen ring & micro-droplet shimmer right at nib contact
        val sheenAlpha = ((1f - sp * 0.4f) * 95f).toInt().coerceIn(25, 110)
        canvas.drawCircle(tipX, tipY, (2.8f + sp * 1.4f) * s, fill(android.graphics.Color.argb(sheenAlpha, 28, 35, 52)))
        canvas.drawCircle(tipX - 0.8f * s, tipY - 0.8f * s, 1.0f * s, fill(android.graphics.Color.argb(120, 255, 255, 255)))
      }
      PenStyle.CHARCOAL_STICK, PenStyle.SANGUINE_CRAYON -> {
        // Soft dry-media dust motes trailing near contact
        val isSanguine = penStyle == PenStyle.SANGUINE_CRAYON
        val r = if (isSanguine) 168 else 36
        val g = if (isSanguine) 72 else 36
        val b = if (isSanguine) 52 else 40
        val count = 4 + (sp * 3f).toInt()
        for (i in 0 until count) {
          val ang = phaseSeed * 6.28f + i * 1.57f
          val rad = (3.5f + (i % 3) * 2.8f + sp * 5f) * s
          val dx = cos(ang) * rad
          val dy = sin(ang) * rad
          val alpha = (75 - i * 10).coerceIn(22, 80)
          canvas.drawCircle(tipX + dx, tipY + dy, (0.9f + (i % 2) * 0.55f) * s, fill(android.graphics.Color.argb(alpha, r, g, b)))
        }
      }
      PenStyle.BLENDING_STUMP -> {
        // Velvety smudged halo around tortillon tip
        val halo = fill(android.graphics.Color.argb((42f * (0.6f + sp * 0.4f)).toInt(), 95, 102, 115))
        canvas.drawCircle(tipX, tipY, (6.5f + sp * 3.0f) * s, halo)
      }
      PenStyle.GRAPHITE_PENCIL, PenStyle.MECHANICAL_PENCIL -> {
        // Crisp micro graphite glint specks
        val glint = fill(android.graphics.Color.argb(65, 82, 88, 98))
        for (i in 0 until 2) {
          val ang = phaseSeed * 9.4f + i * 2.8f
          canvas.drawCircle(tipX + cos(ang) * 3.2f * s, tipY + sin(ang) * 3.2f * s, 0.75f * s, glint)
        }
      }
      else -> Unit
    }
  }

  fun drawBrushTipFxToDrawScope(
    ds: DrawScope,
    tipX: Float, tipY: Float,
    s: Float,
    penStyle: PenStyle,
    isTouching: Boolean,
    speedNorm: Float,
    phaseSeed: Float = 0f
  ) {
    if (!isTouching) return
    val sp = speedNorm.coerceIn(0f, 1f)
    when (penStyle) {
      PenStyle.CALLIGRAPHY_BRUSH, PenStyle.BAMBOO_QALAM, PenStyle.DIP_GPEN, PenStyle.FOUNTAIN_PEN -> {
        val alpha = ((1f - sp * 0.4f) * 0.38f).coerceIn(0.10f, 0.44f)
        ds.drawCircle(Color(0xFF1C2334).copy(alpha = alpha), (2.8f + sp * 1.4f) * s, Offset(tipX, tipY))
        ds.drawCircle(Color.White.copy(alpha = 0.48f), 1.0f * s, Offset(tipX - 0.8f * s, tipY - 0.8f * s))
      }
      PenStyle.CHARCOAL_STICK, PenStyle.SANGUINE_CRAYON -> {
        val dustColor = if (penStyle == PenStyle.SANGUINE_CRAYON) Color(0xFFA84834) else Color(0xFF242428)
        val count = 4 + (sp * 3f).toInt()
        for (i in 0 until count) {
          val ang = phaseSeed * 6.28f + i * 1.57f
          val rad = (3.5f + (i % 3) * 2.8f + sp * 5f) * s
          val alpha = (0.30f - i * 0.04f).coerceIn(0.08f, 0.32f)
          ds.drawCircle(dustColor.copy(alpha = alpha), (0.9f + (i % 2) * 0.55f) * s, Offset(tipX + cos(ang) * rad, tipY + sin(ang) * rad))
        }
      }
      PenStyle.BLENDING_STUMP -> {
        ds.drawCircle(Color(0xFF5F6673).copy(alpha = 0.16f + sp * 0.09f), (6.5f + sp * 3.0f) * s, Offset(tipX, tipY))
      }
      PenStyle.GRAPHITE_PENCIL, PenStyle.MECHANICAL_PENCIL -> {
        for (i in 0 until 2) {
          val ang = phaseSeed * 9.4f + i * 2.8f
          ds.drawCircle(Color(0xFF525862).copy(alpha = 0.25f), 0.75f * s, Offset(tipX + cos(ang) * 3.2f * s, tipY + sin(ang) * 3.2f * s))
        }
      }
      else -> Unit
    }
  }

  // ==========================================
  // 1. CALLIGRAPHY BRUSH (ক্যালিগ্রাফি ব্রাশ)
  // ==========================================

  fun drawCalligraphyBrushToCanvas(
    c: Canvas, tipX: Float, tipY: Float, s: Float,
    ux: Float, uy: Float, vx: Float, vy: Float
  ) {
    // Tapered ink-soaked bristle tuft
    c.drawPath(quadPath(tipX, tipY, 0f, 18f * s, 0.8f * s, 5.2f * s, ux, uy, vx, vy), fill(android.graphics.Color.rgb(20, 22, 28)))
    c.drawPath(quadPath(tipX, tipY, 0f, 14f * s, 0.4f * s, 2.0f * s, ux, uy, vx, vy), fill(android.graphics.Color.rgb(58, 66, 86)))
    // Brushed gold ferrule
    c.drawPath(quadPath(tipX, tipY, 18f * s, 30f * s, 5.2f * s, 6.2f * s, ux, uy, vx, vy), fill(android.graphics.Color.rgb(212, 175, 55)))
    c.drawPath(quadPath(tipX, tipY, 18f * s, 30f * s, -1.5f * s, 2.5f * s, ux, uy, vx, vy), fill(android.graphics.Color.rgb(245, 222, 128)))
    // Crimson/lacquer dark handle
    c.drawPath(quadPath(tipX, tipY, 30f * s, 132f * s, 6.2f * s, 4.6f * s, ux, uy, vx, vy), fill(android.graphics.Color.rgb(34, 18, 22)))
    c.drawLine(tipX + ux * 33f * s - vx * 2.2f * s, tipY + uy * 33f * s - vy * 2.2f * s, tipX + ux * 124f * s - vx * 1.4f * s, tipY + uy * 124f * s - vy * 1.4f * s, stroke(android.graphics.Color.argb(95, 255, 255, 255), 1.6f * s))
    // Hanging loop accent at tail
    c.drawPath(quadPath(tipX, tipY, 132f * s, 138f * s, 4.6f * s, 3.0f * s, ux, uy, vx, vy), fill(android.graphics.Color.rgb(185, 48, 52)))
  }

  fun drawCalligraphyBrushToDrawScope(
    ds: DrawScope, tipX: Float, tipY: Float, s: Float,
    ux: Float, uy: Float, vx: Float, vy: Float
  ) {
    dsQuad(ds, tipX, tipY, 0f, 18f * s, 0.8f * s, 5.2f * s, ux, uy, vx, vy, Color(0xFF14161C))
    dsQuad(ds, tipX, tipY, 0f, 14f * s, 0.4f * s, 2.0f * s, ux, uy, vx, vy, Color(0xFF3A4256))
    dsQuad(ds, tipX, tipY, 18f * s, 30f * s, 5.2f * s, 6.2f * s, ux, uy, vx, vy, Color(0xFFD4AF37))
    dsQuad(ds, tipX, tipY, 18f * s, 30f * s, -1.5f * s, 2.5f * s, ux, uy, vx, vy, Color(0xFFF5DE80))
    dsQuad(ds, tipX, tipY, 30f * s, 132f * s, 6.2f * s, 4.6f * s, ux, uy, vx, vy, Color(0xFF221216))
    ds.drawLine(Color.White.copy(alpha = 0.35f), Offset(tipX + ux * 33f * s - vx * 2.2f * s, tipY + uy * 33f * s - vy * 2.2f * s), Offset(tipX + ux * 124f * s - vx * 1.4f * s, tipY + uy * 124f * s - vy * 1.4f * s), 1.6f * s)
    dsQuad(ds, tipX, tipY, 132f * s, 138f * s, 4.6f * s, 3.0f * s, ux, uy, vx, vy, Color(0xFFB93034))
  }

  // ==========================================
  // 2. BAMBOO QALAM (বাঁশের কলম)
  // ==========================================

  fun drawBambooQalamToCanvas(
    c: Canvas, tipX: Float, tipY: Float, s: Float,
    ux: Float, uy: Float, vx: Float, vy: Float
  ) {
    // Ink-stained chisel reed nib
    val nibPath = Path().apply {
      moveTo(tipX - vx * 1.2f * s, tipY - vy * 1.2f * s)
      lineTo(tipX + ux * 2.5f * s + vx * 2.4f * s, tipY + uy * 2.5f * s + vy * 2.4f * s)
      lineTo(tipX + ux * 22f * s + vx * 5.8f * s, tipY + uy * 22f * s + vy * 5.8f * s)
      lineTo(tipX + ux * 22f * s - vx * 5.8f * s, tipY + uy * 22f * s - vy * 5.8f * s)
      close()
    }
    c.drawPath(nibPath, fill(android.graphics.Color.rgb(168, 121, 68)))
    // Wet black ink soak at tip
    c.drawPath(quadPath(tipX, tipY, 0f, 8.5f * s, 1.0f * s, 3.0f * s, ux, uy, vx, vy), fill(android.graphics.Color.rgb(26, 22, 20)))
    // Center ink slit
    c.drawLine(tipX, tipY, tipX + ux * 15f * s, tipY + uy * 15f * s, stroke(android.graphics.Color.rgb(18, 14, 12), 1.0f * s))
    // Bamboo reed shaft
    c.drawPath(quadPath(tipX, tipY, 22f * s, 134f * s, 5.8f * s, 6.2f * s, ux, uy, vx, vy), fill(android.graphics.Color.rgb(198, 152, 92)))
    c.drawPath(quadPath(tipX, tipY, 22f * s, 134f * s, 5.8f * s, 1.8f * s, ux, uy, vx, vy), fill(android.graphics.Color.rgb(154, 108, 54)))
    // Bamboo nodes
    for (d in floatArrayOf(58f, 96f)) {
      c.drawPath(quadPath(tipX, tipY, (d - 1.5f) * s, (d + 1.5f) * s, 6.6f * s, 6.6f * s, ux, uy, vx, vy), fill(android.graphics.Color.rgb(122, 82, 36)))
    }
    // Highlight stripe
    c.drawLine(tipX + ux * 24f * s - vx * 2.8f * s, tipY + uy * 24f * s - vy * 2.8f * s, tipX + ux * 130f * s - vx * 2.8f * s, tipY + uy * 130f * s - vy * 2.8f * s, stroke(android.graphics.Color.argb(90, 255, 240, 210), 2.0f * s))
  }

  fun drawBambooQalamToDrawScope(
    ds: DrawScope, tipX: Float, tipY: Float, s: Float,
    ux: Float, uy: Float, vx: Float, vy: Float
  ) {
    val nibPath = androidx.compose.ui.graphics.Path().apply {
      moveTo(tipX - vx * 1.2f * s, tipY - vy * 1.2f * s)
      lineTo(tipX + ux * 2.5f * s + vx * 2.4f * s, tipY + uy * 2.5f * s + vy * 2.4f * s)
      lineTo(tipX + ux * 22f * s + vx * 5.8f * s, tipY + uy * 22f * s + vy * 5.8f * s)
      lineTo(tipX + ux * 22f * s - vx * 5.8f * s, tipY + uy * 22f * s - vy * 5.8f * s)
      close()
    }
    ds.drawPath(nibPath, Color(0xFFA87944))
    dsQuad(ds, tipX, tipY, 0f, 8.5f * s, 1.0f * s, 3.0f * s, ux, uy, vx, vy, Color(0xFF1A1614))
    ds.drawLine(Color(0xFF120E0C), Offset(tipX, tipY), Offset(tipX + ux * 15f * s, tipY + uy * 15f * s), 1.0f * s)
    dsQuad(ds, tipX, tipY, 22f * s, 134f * s, 5.8f * s, 6.2f * s, ux, uy, vx, vy, Color(0xFFC6985C))
    dsQuad(ds, tipX, tipY, 22f * s, 134f * s, 5.8f * s, 1.8f * s, ux, uy, vx, vy, Color(0xFF9A6C36))
    for (d in floatArrayOf(58f, 96f)) {
      dsQuad(ds, tipX, tipY, (d - 1.5f) * s, (d + 1.5f) * s, 6.6f * s, 6.6f * s, ux, uy, vx, vy, Color(0xFF7A5224))
    }
    ds.drawLine(Color(0xFFFFF0D2).copy(alpha = 0.35f), Offset(tipX + ux * 24f * s - vx * 2.8f * s, tipY + uy * 24f * s - vy * 2.8f * s), Offset(tipX + ux * 130f * s - vx * 2.8f * s, tipY + uy * 130f * s - vy * 2.8f * s), 2.0f * s)
  }

  // ==========================================
  // 3. CHARCOAL STICK (চারকোল স্টিক)
  // ==========================================

  fun drawCharcoalStickToCanvas(
    c: Canvas, tipX: Float, tipY: Float, s: Float,
    ux: Float, uy: Float, vx: Float, vy: Float
  ) {
    // Matte obsidian blocky stick
    c.drawPath(quadPath(tipX, tipY, 0f, 102f * s, 4.2f * s, 6.4f * s, ux, uy, vx, vy), fill(android.graphics.Color.rgb(32, 32, 35)))
    c.drawPath(quadPath(tipX, tipY, 0f, 102f * s, 0.2f * s, 6.4f * s, ux, uy, vx, vy), fill(android.graphics.Color.rgb(20, 20, 22)))
    // Dusty edge highlight
    c.drawLine(tipX + ux * 3f * s - vx * 2.6f * s, tipY + uy * 3f * s - vy * 2.6f * s, tipX + ux * 98f * s - vx * 4.0f * s, tipY + uy * 98f * s - vy * 4.0f * s, stroke(android.graphics.Color.argb(72, 180, 184, 192), 1.8f * s))
    // Paper wrapper band
    c.drawPath(quadPath(tipX, tipY, 46f * s, 96f * s, 6.8f * s, 7.0f * s, ux, uy, vx, vy), fill(android.graphics.Color.rgb(232, 226, 214)))
    c.drawPath(quadPath(tipX, tipY, 50f * s, 56f * s, 7.0f * s, 7.0f * s, ux, uy, vx, vy), fill(android.graphics.Color.rgb(55, 58, 66)))
  }

  fun drawCharcoalStickToDrawScope(
    ds: DrawScope, tipX: Float, tipY: Float, s: Float,
    ux: Float, uy: Float, vx: Float, vy: Float
  ) {
    dsQuad(ds, tipX, tipY, 0f, 102f * s, 4.2f * s, 6.4f * s, ux, uy, vx, vy, Color(0xFF202023))
    dsQuad(ds, tipX, tipY, 0f, 102f * s, 0.2f * s, 6.4f * s, ux, uy, vx, vy, Color(0xFF141416))
    ds.drawLine(Color(0xFFB4B8C0).copy(alpha = 0.28f), Offset(tipX + ux * 3f * s - vx * 2.6f * s, tipY + uy * 3f * s - vy * 2.6f * s), Offset(tipX + ux * 98f * s - vx * 4.0f * s, tipY + uy * 98f * s - vy * 4.0f * s), 1.8f * s)
    dsQuad(ds, tipX, tipY, 46f * s, 96f * s, 6.8f * s, 7.0f * s, ux, uy, vx, vy, Color(0xFFE8E2D6))
    dsQuad(ds, tipX, tipY, 50f * s, 56f * s, 7.0f * s, 7.0f * s, ux, uy, vx, vy, Color(0xFF373A42))
  }

  // ==========================================
  // 4. MECHANICAL PENCIL (মেকানিক্যাল পেন্সিল)
  // ==========================================

  fun drawMechanicalPencilToCanvas(
    c: Canvas, tipX: Float, tipY: Float, s: Float,
    ux: Float, uy: Float, vx: Float, vy: Float
  ) {
    // 0.5mm graphite lead & needle sleeve
    c.drawLine(tipX, tipY, tipX + ux * 5f * s, tipY + uy * 5f * s, stroke(android.graphics.Color.rgb(38, 42, 48), 1.1f * s))
    c.drawLine(tipX + ux * 5f * s, tipY + uy * 5f * s, tipX + ux * 11f * s, tipY + uy * 11f * s, stroke(android.graphics.Color.rgb(198, 204, 212), 1.9f * s))
    // Chrome drafting cone
    c.drawPath(quadPath(tipX, tipY, 11f * s, 26f * s, 1.4f * s, 4.8f * s, ux, uy, vx, vy), fill(android.graphics.Color.rgb(203, 213, 225)))
    // Knurled metal grip
    c.drawPath(quadPath(tipX, tipY, 26f * s, 54f * s, 5.0f * s, 5.0f * s, ux, uy, vx, vy), fill(android.graphics.Color.rgb(148, 163, 184)))
    for (i in 0 until 7) {
      val d = (29f + i * 3.6f) * s
      c.drawLine(tipX + ux * d - vx * 4.8f * s, tipY + uy * d - vy * 4.8f * s, tipX + ux * d + vx * 4.8f * s, tipY + uy * d + vy * 4.8f * s, stroke(android.graphics.Color.rgb(71, 85, 105), 0.8f * s))
    }
    // Deep teal/slate hexagonal barrel
    c.drawPath(quadPath(tipX, tipY, 54f * s, 126f * s, 4.9f * s, 4.9f * s, ux, uy, vx, vy), fill(android.graphics.Color.rgb(30, 58, 95)))
    c.drawLine(tipX + ux * 56f * s - vx * 2.1f * s, tipY + uy * 56f * s - vy * 2.1f * s, tipX + ux * 124f * s - vx * 2.1f * s, tipY + uy * 124f * s - vy * 2.1f * s, stroke(android.graphics.Color.argb(110, 255, 255, 255), 1.5f * s))
    // Chrome clip & click button
    c.drawPath(quadPath(tipX, tipY, 92f * s, 122f * s, -5.8f * s, -7.2f * s, ux, uy, vx, vy), fill(android.graphics.Color.rgb(226, 232, 240)))
    c.drawPath(quadPath(tipX, tipY, 126f * s, 136f * s, 3.6f * s, 3.4f * s, ux, uy, vx, vy), fill(android.graphics.Color.rgb(203, 213, 225)))
  }

  fun drawMechanicalPencilToDrawScope(
    ds: DrawScope, tipX: Float, tipY: Float, s: Float,
    ux: Float, uy: Float, vx: Float, vy: Float
  ) {
    ds.drawLine(Color(0xFF262A30), Offset(tipX, tipY), Offset(tipX + ux * 5f * s, tipY + uy * 5f * s), 1.1f * s)
    ds.drawLine(Color(0xFFC6CCD4), Offset(tipX + ux * 5f * s, tipY + uy * 5f * s), Offset(tipX + ux * 11f * s, tipY + uy * 11f * s), 1.9f * s)
    dsQuad(ds, tipX, tipY, 11f * s, 26f * s, 1.4f * s, 4.8f * s, ux, uy, vx, vy, Color(0xFFCBD5E1))
    dsQuad(ds, tipX, tipY, 26f * s, 54f * s, 5.0f * s, 5.0f * s, ux, uy, vx, vy, Color(0xFF94A3B8))
    for (i in 0 until 7) {
      val d = (29f + i * 3.6f) * s
      ds.drawLine(Color(0xFF475569), Offset(tipX + ux * d - vx * 4.8f * s, tipY + uy * d - vy * 4.8f * s), Offset(tipX + ux * d + vx * 4.8f * s, tipY + uy * d + vy * 4.8f * s), 0.8f * s)
    }
    dsQuad(ds, tipX, tipY, 54f * s, 126f * s, 4.9f * s, 4.9f * s, ux, uy, vx, vy, Color(0xFF1E3A5F))
    ds.drawLine(Color.White.copy(alpha = 0.42f), Offset(tipX + ux * 56f * s - vx * 2.1f * s, tipY + uy * 56f * s - vy * 2.1f * s), Offset(tipX + ux * 124f * s - vx * 2.1f * s, tipY + uy * 124f * s - vy * 2.1f * s), 1.5f * s)
    dsQuad(ds, tipX, tipY, 92f * s, 122f * s, -5.8f * s, -7.2f * s, ux, uy, vx, vy, Color(0xFFE2E8F0))
    dsQuad(ds, tipX, tipY, 126f * s, 136f * s, 3.6f * s, 3.4f * s, ux, uy, vx, vy, Color(0xFFCBD5E1))
  }

  // ==========================================
  // 5. BLENDING STUMP (ব্লেন্ডিং স্টাম্প / টর্টিলন)
  // ==========================================

  fun drawBlendingStumpToCanvas(
    c: Canvas, tipX: Float, tipY: Float, s: Float,
    ux: Float, uy: Float, vx: Float, vy: Float
  ) {
    // Graphite-stained paper tip
    c.drawPath(quadPath(tipX, tipY, 0f, 10f * s, 0.9f * s, 3.4f * s, ux, uy, vx, vy), fill(android.graphics.Color.rgb(92, 96, 104)))
    // Rolled cream paper cone
    c.drawPath(quadPath(tipX, tipY, 10f * s, 46f * s, 3.4f * s, 7.6f * s, ux, uy, vx, vy), fill(android.graphics.Color.rgb(238, 232, 220)))
    c.drawPath(quadPath(tipX, tipY, 46f * s, 108f * s, 7.6f * s, 7.0f * s, ux, uy, vx, vy), fill(android.graphics.Color.rgb(228, 222, 208)))
    // Soft underside shadow
    c.drawPath(quadPath(tipX, tipY, 12f * s, 108f * s, 0.5f * s, 7.0f * s, ux, uy, vx, vy), fill(android.graphics.Color.argb(48, 70, 68, 62)))
    // Spiral rolled paper seams
    for (d in floatArrayOf(24f, 40f, 58f, 76f, 94f)) {
      c.drawLine(tipX + ux * d * s - vx * 5.8f * s, tipY + uy * d * s - vy * 5.8f * s, tipX + ux * (d + 8f) * s + vx * 5.8f * s, tipY + uy * (d + 8f) * s + vy * 5.8f * s, stroke(android.graphics.Color.argb(72, 130, 122, 108), 1.0f * s))
    }
  }

  fun drawBlendingStumpToDrawScope(
    ds: DrawScope, tipX: Float, tipY: Float, s: Float,
    ux: Float, uy: Float, vx: Float, vy: Float
  ) {
    dsQuad(ds, tipX, tipY, 0f, 10f * s, 0.9f * s, 3.4f * s, ux, uy, vx, vy, Color(0xFF5C6068))
    dsQuad(ds, tipX, tipY, 10f * s, 46f * s, 3.4f * s, 7.6f * s, ux, uy, vx, vy, Color(0xFFEEE8DC))
    dsQuad(ds, tipX, tipY, 46f * s, 108f * s, 7.6f * s, 7.0f * s, ux, uy, vx, vy, Color(0xFFE4DED0))
    dsQuad(ds, tipX, tipY, 12f * s, 108f * s, 0.5f * s, 7.0f * s, ux, uy, vx, vy, Color(0xFF46443E).copy(alpha = 0.18f))
    for (d in floatArrayOf(24f, 40f, 58f, 76f, 94f)) {
      ds.drawLine(Color(0xFF827A6C).copy(alpha = 0.28f), Offset(tipX + ux * d * s - vx * 5.8f * s, tipY + uy * d * s - vy * 5.8f * s), Offset(tipX + ux * (d + 8f) * s + vx * 5.8f * s, tipY + uy * (d + 8f) * s + vy * 5.8f * s), 1.0f * s)
    }
  }

  // ==========================================
  // 6. DIP G-PEN (জি-পেন নিব)
  // ==========================================

  fun drawDipGPenToCanvas(
    c: Canvas, tipX: Float, tipY: Float, s: Float,
    ux: Float, uy: Float, vx: Float, vy: Float
  ) {
    // Gleaming steel G-pen nib
    val nib = Path().apply {
      moveTo(tipX, tipY)
      lineTo(tipX + ux * 16f * s - vx * 5.6f * s, tipY + uy * 16f * s - vy * 5.6f * s)
      lineTo(tipX + ux * 28f * s - vx * 4.2f * s, tipY + uy * 28f * s - vy * 4.2f * s)
      lineTo(tipX + ux * 28f * s + vx * 4.2f * s, tipY + uy * 28f * s + vy * 4.2f * s)
      lineTo(tipX + ux * 16f * s + vx * 5.6f * s, tipY + uy * 16f * s + vy * 5.6f * s)
      close()
    }
    c.drawPath(nib, fill(android.graphics.Color.rgb(214, 222, 232)))
    // Ink slit & breather hole
    c.drawLine(tipX, tipY, tipX + ux * 15f * s, tipY + uy * 15f * s, stroke(android.graphics.Color.rgb(18, 22, 32), 1.0f * s))
    c.drawCircle(tipX + ux * 15f * s, tipY + uy * 15f * s, 1.5f * s, fill(android.graphics.Color.rgb(18, 22, 32)))
    // Brass nib collar
    c.drawPath(quadPath(tipX, tipY, 27f * s, 38f * s, 4.8f * s, 5.4f * s, ux, uy, vx, vy), fill(android.graphics.Color.rgb(192, 152, 62)))
    // Warm rosewood handle
    c.drawPath(quadPath(tipX, tipY, 38f * s, 134f * s, 5.4f * s, 3.8f * s, ux, uy, vx, vy), fill(android.graphics.Color.rgb(104, 42, 34)))
    c.drawLine(tipX + ux * 40f * s - vx * 2.0f * s, tipY + uy * 40f * s - vy * 2.0f * s, tipX + ux * 128f * s - vx * 1.2f * s, tipY + uy * 128f * s - vy * 1.2f * s, stroke(android.graphics.Color.argb(95, 255, 228, 210), 1.6f * s))
  }

  fun drawDipGPenToDrawScope(
    ds: DrawScope, tipX: Float, tipY: Float, s: Float,
    ux: Float, uy: Float, vx: Float, vy: Float
  ) {
    val nib = androidx.compose.ui.graphics.Path().apply {
      moveTo(tipX, tipY)
      lineTo(tipX + ux * 16f * s - vx * 5.6f * s, tipY + uy * 16f * s - vy * 5.6f * s)
      lineTo(tipX + ux * 28f * s - vx * 4.2f * s, tipY + uy * 28f * s - vy * 4.2f * s)
      lineTo(tipX + ux * 28f * s + vx * 4.2f * s, tipY + uy * 28f * s + vy * 4.2f * s)
      lineTo(tipX + ux * 16f * s + vx * 5.6f * s, tipY + uy * 16f * s + vy * 5.6f * s)
      close()
    }
    ds.drawPath(nib, Color(0xFFD6DEE8))
    ds.drawLine(Color(0xFF121620), Offset(tipX, tipY), Offset(tipX + ux * 15f * s, tipY + uy * 15f * s), 1.0f * s)
    ds.drawCircle(Color(0xFF121620), 1.5f * s, Offset(tipX + ux * 15f * s, tipY + uy * 15f * s))
    dsQuad(ds, tipX, tipY, 27f * s, 38f * s, 4.8f * s, 5.4f * s, ux, uy, vx, vy, Color(0xFFC0983E))
    dsQuad(ds, tipX, tipY, 38f * s, 134f * s, 5.4f * s, 3.8f * s, ux, uy, vx, vy, Color(0xFF682A22))
    ds.drawLine(Color(0xFFFFE4D2).copy(alpha = 0.36f), Offset(tipX + ux * 40f * s - vx * 2.0f * s, tipY + uy * 40f * s - vy * 2.0f * s), Offset(tipX + ux * 128f * s - vx * 1.2f * s, tipY + uy * 128f * s - vy * 1.2f * s), 1.6f * s)
  }

  // ==========================================
  // 7. SANGUINE CRAYON (স্যাঙ্গুইন ক্রেয়ন)
  // ==========================================

  fun drawSanguineCrayonToCanvas(
    c: Canvas, tipX: Float, tipY: Float, s: Float,
    ux: Float, uy: Float, vx: Float, vy: Float
  ) {
    // Warm terracotta Renaissance chalk stick
    c.drawPath(quadPath(tipX, tipY, 0f, 100f * s, 4.2f * s, 6.2f * s, ux, uy, vx, vy), fill(android.graphics.Color.rgb(176, 78, 56)))
    c.drawPath(quadPath(tipX, tipY, 0f, 100f * s, 0.2f * s, 6.2f * s, ux, uy, vx, vy), fill(android.graphics.Color.rgb(138, 52, 36)))
    c.drawLine(tipX + ux * 3f * s - vx * 2.4f * s, tipY + uy * 3f * s - vy * 2.4f * s, tipX + ux * 96f * s - vx * 3.8f * s, tipY + uy * 96f * s - vy * 3.8f * s, stroke(android.graphics.Color.argb(90, 245, 198, 178), 1.8f * s))
    // Vintage cream wrapper band
    c.drawPath(quadPath(tipX, tipY, 44f * s, 94f * s, 6.6f * s, 6.8f * s, ux, uy, vx, vy), fill(android.graphics.Color.rgb(245, 236, 218)))
    c.drawPath(quadPath(tipX, tipY, 48f * s, 54f * s, 6.8f * s, 6.8f * s, ux, uy, vx, vy), fill(android.graphics.Color.rgb(148, 58, 40)))
  }

  fun drawSanguineCrayonToDrawScope(
    ds: DrawScope, tipX: Float, tipY: Float, s: Float,
    ux: Float, uy: Float, vx: Float, vy: Float
  ) {
    dsQuad(ds, tipX, tipY, 0f, 100f * s, 4.2f * s, 6.2f * s, ux, uy, vx, vy, Color(0xFFB04E38))
    dsQuad(ds, tipX, tipY, 0f, 100f * s, 0.2f * s, 6.2f * s, ux, uy, vx, vy, Color(0xFF8A3424))
    ds.drawLine(Color(0xFFF5C6B2).copy(alpha = 0.35f), Offset(tipX + ux * 3f * s - vx * 2.4f * s, tipY + uy * 3f * s - vy * 2.4f * s), Offset(tipX + ux * 96f * s - vx * 3.8f * s, tipY + uy * 96f * s - vy * 3.8f * s), 1.8f * s)
    dsQuad(ds, tipX, tipY, 44f * s, 94f * s, 6.6f * s, 6.8f * s, ux, uy, vx, vy, Color(0xFFF5ECDA))
    dsQuad(ds, tipX, tipY, 48f * s, 54f * s, 6.8f * s, 6.8f * s, ux, uy, vx, vy, Color(0xFF943A28))
  }
}
