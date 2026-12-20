package com.example.ui

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.model.DrawingToolType
import com.example.model.PencilPalette
import com.example.model.PencilStroke
import com.example.model.StudioDeskStyle
import kotlin.math.sin

/**
 * Exact placement of the drawing sheet inside the video/preview frame.
 */
data class PaperPlacement(
  val left: Float,
  val top: Float,
  val width: Float,
  val height: Float,
  val cornerRadius: Float,
  val paperToFrameScale: Float
)

/**
 * Shared procedural studio scene renderer used by BOTH GalleryExporter (MP4 Android Canvas)
 * and RecordingPlaybackDialog (Compose DrawScope live preview).
 *
 * Adds:
 * 1. Overhead Desk Depth (warm walnut wood planks / dark matte studio mat) with subtle resting props.
 * 2. Realistic multi-pass paper contact shadow & deckle border.
 * 3. Soft upper-left studio lamp pool + cinematic edge vignette.
 * 4. Wet ink drying specular sheen & tactile graphite nib highlight.
 */
object StudioSceneRenderer {

  fun computePaperPlacement(
    frameWidth: Float,
    frameHeight: Float,
    paperWidth: Float,
    paperHeight: Float,
    deskStyle: StudioDeskStyle
  ): PaperPlacement {
    val factor = deskStyle.paperScaleFactor.coerceIn(0.75f, 1.0f)
    if (deskStyle == StudioDeskStyle.NONE) {
      val s = minOf(frameWidth / paperWidth, frameHeight / paperHeight)
      val drawW = paperWidth * s
      val drawH = paperHeight * s
      return PaperPlacement(
        left = (frameWidth - drawW) / 2f,
        top = (frameHeight - drawH) / 2f,
        width = drawW,
        height = drawH,
        cornerRadius = 0f,
        paperToFrameScale = s
      )
    }

    val availW = frameWidth * factor
    val availH = frameHeight * factor
    val s = minOf(availW / paperWidth, availH / paperHeight)
    val drawW = paperWidth * s
    val drawH = paperHeight * s
    val left = (frameWidth - drawW) / 2f
    val top = (frameHeight - drawH) / 2f
    val radius = (minOf(frameWidth, frameHeight) * 0.012f).coerceIn(2f, 10f)
    return PaperPlacement(left, top, drawW, drawH, radius, s)
  }

  // =====================================================================
  // ANDROID CANVAS (MP4 EXPORT)
  // =====================================================================

  fun drawDeskAndPaperShadowToCanvas(
    canvas: Canvas,
    frameW: Float,
    frameH: Float,
    placement: PaperPlacement,
    deskStyle: StudioDeskStyle
  ) {
    if (deskStyle == StudioDeskStyle.NONE) return

    when (deskStyle) {
      StudioDeskStyle.WARM_WOOD -> {
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          shader = LinearGradient(
            0f, 0f, frameW, frameH,
            intArrayOf(
              android.graphics.Color.rgb(122, 86, 56),
              android.graphics.Color.rgb(98, 67, 42),
              android.graphics.Color.rgb(79, 53, 33)
            ),
            null,
            Shader.TileMode.CLAMP
          )
        }
        canvas.drawRect(0f, 0f, frameW, frameH, basePaint)

        // Subtle horizontal wood planks & organic grain fibers
        val plankCount = 6
        val plankH = frameH / plankCount
        val seamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = android.graphics.Color.argb(55, 32, 18, 8)
          strokeWidth = (frameH * 0.0022f).coerceAtLeast(1.2f)
        }
        val grainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeWidth = (frameH * 0.0016f).coerceAtLeast(0.8f)
        }
        for (p in 0 until plankCount) {
          val y0 = p * plankH
          if (p > 0) {
            canvas.drawLine(0f, y0, frameW, y0, seamPaint)
          }
          val shadeAlpha = if (p % 2 == 0) 14 else 22
          val bandPaint = Paint().apply {
            color = if (p % 2 == 0) android.graphics.Color.argb(shadeAlpha, 255, 224, 185)
            else android.graphics.Color.argb(shadeAlpha, 25, 12, 4)
          }
          canvas.drawRect(0f, y0, frameW, y0 + plankH, bandPaint)

          for (g in 1..6) {
            val gy = y0 + plankH * (g / 7f)
            val path = Path()
            path.moveTo(0f, gy)
            val steps = 10
            for (s in 1..steps) {
              val sx = frameW * (s / steps.toFloat())
              val wave = sin((s * 1.15f + p * 2.3f + g * 0.9f).toDouble()).toFloat() * (plankH * 0.055f)
              path.lineTo(sx, gy + wave)
            }
            grainPaint.color = android.graphics.Color.argb(if (g % 2 == 0) 26 else 18, 42, 24, 10)
            canvas.drawPath(path, grainPaint)
          }
        }

        // Subtle resting wooden graphite pencil tucked on the right desk edge
        drawWoodPencilPropCanvas(canvas, frameW, frameH, placement)
      }

      StudioDeskStyle.DARK_STUDIO -> {
        val matPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          shader = LinearGradient(
            0f, 0f, frameW, frameH,
            intArrayOf(
              android.graphics.Color.rgb(44, 50, 62),
              android.graphics.Color.rgb(30, 35, 45),
              android.graphics.Color.rgb(20, 24, 32)
            ),
            null,
            Shader.TileMode.CLAMP
          )
        }
        canvas.drawRect(0f, 0f, frameW, frameH, matPaint)

        // Hairline architect desk mat rule markings along outer margin
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = android.graphics.Color.argb(36, 148, 163, 184)
          strokeWidth = 1.0f
        }
        val step = (minOf(frameW, frameH) / 14f).coerceAtLeast(24f)
        var x = step
        while (x < frameW) {
          canvas.drawLine(x, 0f, x, frameH, tickPaint)
          x += step
        }
        var y = step
        while (y < frameH) {
          canvas.drawLine(0f, y, frameW, y, tickPaint)
          y += step
        }

        // Subtle resting white artist eraser at upper-right desk corner
        drawEraserPropCanvas(canvas, frameW, frameH, placement)
      }

      StudioDeskStyle.NONE -> {}
    }

    // Multi-pass realistic ambient + tight contact paper drop shadow
    val r = placement.cornerRadius
    val sBase = minOf(frameW, frameH)
    val shadowLayers = listOf(
      Triple(sBase * 0.022f, sBase * 0.030f, 38),
      Triple(sBase * 0.012f, sBase * 0.017f, 48),
      Triple(sBase * 0.005f, sBase * 0.008f, 65)
    )
    shadowLayers.forEach { (ox, oy, alpha) ->
      val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = android.graphics.Color.argb(alpha, 10, 12, 16)
      }
      val rect = RectF(
        placement.left + ox - ox * 0.25f,
        placement.top + oy - oy * 0.15f,
        placement.left + placement.width + ox,
        placement.top + placement.height + oy
      )
      canvas.drawRoundRect(rect, r, r, p)
    }
  }

  private fun drawWoodPencilPropCanvas(
    canvas: Canvas,
    frameW: Float,
    frameH: Float,
    placement: PaperPlacement
  ) {
    val marginBottom = frameH - (placement.top + placement.height)
    if (marginBottom < 26f) return
    val pLen = frameW * 0.30f
    val pThick = (marginBottom * 0.22f).coerceIn(5f, 11f)
    val px = placement.left + placement.width * 0.62f
    val py = placement.top + placement.height + marginBottom * 0.56f

    canvas.save()
    canvas.rotate(-3.5f, px, py)
    // Pencil shadow
    val sh = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb(72, 12, 6, 2) }
    canvas.drawRoundRect(RectF(px + 2f, py + pThick * 0.45f, px + pLen + 4f, py + pThick * 1.45f), pThick, pThick, sh)
    // Body (warm amber-gold pencil)
    val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(217, 155, 42) }
    canvas.drawRect(px + pThick * 2.2f, py, px + pLen - pThick * 2.0f, py + pThick, body)
    // Ferrule (silver)
    val ferrule = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(203, 213, 225) }
    canvas.drawRect(px + pLen - pThick * 2.0f, py, px + pLen - pThick * 0.8f, py + pThick, ferrule)
    // Eraser end
    val eraser = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(228, 125, 134) }
    canvas.drawRoundRect(RectF(px + pLen - pThick * 0.9f, py, px + pLen, py + pThick), pThick * 0.4f, pThick * 0.4f, eraser)
    // Wood cone + lead tip
    val wood = Path().apply {
      moveTo(px + pThick * 2.2f, py)
      lineTo(px, py + pThick / 2f)
      lineTo(px + pThick * 2.2f, py + pThick)
      close()
    }
    canvas.drawPath(wood, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(232, 198, 152) })
    val tip = Path().apply {
      moveTo(px + pThick * 0.65f, py + pThick * 0.35f)
      lineTo(px, py + pThick / 2f)
      lineTo(px + pThick * 0.65f, py + pThick * 0.65f)
      close()
    }
    canvas.drawPath(tip, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(30, 35, 42) })
    canvas.restore()
  }

  private fun drawEraserPropCanvas(
    canvas: Canvas,
    frameW: Float,
    frameH: Float,
    placement: PaperPlacement
  ) {
    val marginTop = placement.top
    if (marginTop < 24f) return
    val eW = (frameW * 0.12f).coerceIn(28f, 68f)
    val eH = (marginTop * 0.42f).coerceIn(10f, 22f)
    val ex = placement.left + placement.width - eW * 1.1f
    val ey = marginTop * 0.30f

    canvas.save()
    canvas.rotate(4f, ex + eW / 2f, ey + eH / 2f)
    canvas.drawRoundRect(RectF(ex + 3f, ey + 4f, ex + eW + 3f, ey + eH + 4f), 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.argb(85, 0, 0, 0)
    })
    canvas.drawRoundRect(RectF(ex, ey, ex + eW, ey + eH), 3f, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.rgb(241, 245, 249)
    })
    canvas.drawRect(ex + eW * 0.56f, ey, ex + eW, ey + eH, Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.rgb(37, 99, 235)
    })
    canvas.restore()
  }

  fun drawPaperBorderToCanvas(canvas: Canvas, placement: PaperPlacement, deskStyle: StudioDeskStyle) {
    if (deskStyle == StudioDeskStyle.NONE) return
    val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = 1.2f
      color = if (deskStyle == StudioDeskStyle.DARK_STUDIO) {
        android.graphics.Color.argb(70, 255, 255, 255)
      } else {
        android.graphics.Color.argb(45, 0, 0, 0)
      }
    }
    canvas.drawRoundRect(
      RectF(placement.left, placement.top, placement.left + placement.width, placement.top + placement.height),
      placement.cornerRadius,
      placement.cornerRadius,
      border
    )
  }

  fun drawStudioLightingAndVignetteToCanvas(canvas: Canvas, frameW: Float, frameH: Float) {
    // 1. Soft warm overhead lamp glow from upper-left
    val lampPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = RadialGradient(
        frameW * 0.22f,
        frameH * 0.14f,
        maxOf(frameW, frameH) * 0.85f,
        intArrayOf(
          android.graphics.Color.argb(34, 255, 236, 198),
          android.graphics.Color.argb(12, 255, 245, 224),
          android.graphics.Color.argb(0, 255, 255, 255)
        ),
        floatArrayOf(0f, 0.42f, 1f),
        Shader.TileMode.CLAMP
      )
    }
    canvas.drawRect(0f, 0f, frameW, frameH, lampPaint)

    // 2. Subtle cinematic outer edge vignette
    val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = RadialGradient(
        frameW * 0.50f,
        frameH * 0.50f,
        maxOf(frameW, frameH) * 0.72f,
        intArrayOf(
          android.graphics.Color.argb(0, 0, 0, 0),
          android.graphics.Color.argb(0, 0, 0, 0),
          android.graphics.Color.argb(66, 10, 12, 18)
        ),
        floatArrayOf(0f, 0.58f, 1f),
        Shader.TileMode.CLAMP
      )
    }
    canvas.drawRect(0f, 0f, frameW, frameH, vigPaint)
  }

  /**
   * Adds subtle wet specular highlight along freshly drawn ink/watercolor strokes
   * or a crisp graphite lead glint right at the active nib.
   */
  fun drawWetInkSheenToCanvas(
    canvas: Canvas,
    freshStrokes: List<Pair<PencilStroke, Float>>, // stroke to wetness [0..1]
    scale: Float
  ) {
    if (freshStrokes.isEmpty()) return
    val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeCap = Paint.Cap.ROUND
      strokeJoin = Paint.Join.ROUND
    }
    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.FILL
    }
    for ((stroke, wetness) in freshStrokes) {
      if (stroke.isEraser || stroke.points.isEmpty() || wetness <= 0.04f) continue
      val grade = PencilPalette.getGrade(stroke.pencilGrade)
      val isWetInk = grade.toolType in setOf(
        DrawingToolType.DIP_PEN,
        DrawingToolType.BRUSH_PEN,
        DrawingToolType.PEN,
        DrawingToolType.TECH_PEN,
        DrawingToolType.WATERCOLOR,
        DrawingToolType.HAIR_PEN
      )
      if (isWetInk) {
        val alpha = (wetness * 115f).toInt().coerceIn(0, 120)
        sheenPaint.color = android.graphics.Color.argb(alpha, 255, 255, 255)
        sheenPaint.strokeWidth = (stroke.width * scale * 0.28f).coerceAtLeast(0.8f)
        val path = Path()
        val pts = stroke.points
        if (pts.size >= 2) {
          val ox = -0.6f * scale
          val oy = -0.9f * scale
          path.moveTo(pts[0].offset.x * scale + ox, pts[0].offset.y * scale + oy)
          for (i in 1 until pts.size) {
            path.lineTo(pts[i].offset.x * scale + ox, pts[i].offset.y * scale + oy)
          }
          canvas.drawPath(path, sheenPaint)
        } else {
          dotPaint.color = android.graphics.Color.argb(alpha, 255, 255, 255)
          val p = pts[0].offset
          canvas.drawCircle(p.x * scale - 0.5f * scale, p.y * scale - 0.7f * scale, (stroke.width * scale * 0.22f).coerceAtLeast(0.7f), dotPaint)
        }
      } else {
        // Subtle tactile graphite/charcoal tip shimmer at the active freshly laid end
        val lastPt = stroke.points.last().offset
        val alpha = (wetness * 70f).toInt().coerceIn(0, 75)
        dotPaint.color = android.graphics.Color.argb(alpha, 240, 246, 255)
        canvas.drawCircle(lastPt.x * scale, lastPt.y * scale, (stroke.width * scale * 0.34f).coerceAtLeast(0.9f), dotPaint)
      }
    }
  }

  // =====================================================================
  // COMPOSE DRAWSCOPE (LIVE PREVIEW IN RECORDING DIALOG)
  // =====================================================================

  fun drawDeskAndPaperShadowToDrawScope(
    drawScope: DrawScope,
    frameW: Float,
    frameH: Float,
    placement: PaperPlacement,
    deskStyle: StudioDeskStyle
  ) {
    if (deskStyle == StudioDeskStyle.NONE) return

    when (deskStyle) {
      StudioDeskStyle.WARM_WOOD -> {
        drawScope.drawRect(
          brush = Brush.linearGradient(
            colors = listOf(Color(0xFF7A5638), Color(0xFF62432A), Color(0xFF4F3521)),
            start = Offset.Zero,
            end = Offset(frameW, frameH)
          ),
          size = Size(frameW, frameH)
        )
        val plankCount = 6
        val plankH = frameH / plankCount
        for (p in 0 until plankCount) {
          val y0 = p * plankH
          if (p > 0) {
            drawScope.drawLine(
              color = Color(0x38201208),
              start = Offset(0f, y0),
              end = Offset(frameW, y0),
              strokeWidth = (frameH * 0.0022f).coerceAtLeast(1f)
            )
          }
          drawScope.drawRect(
            color = if (p % 2 == 0) Color(0x0EFFE0B9) else Color(0x16190C04),
            topLeft = Offset(0f, y0),
            size = Size(frameW, plankH)
          )
        }
        // Subtle resting wood pencil prop
        val marginBottom = frameH - (placement.top + placement.height)
        if (marginBottom >= 10f) {
          val pLen = frameW * 0.30f
          val pThick = (marginBottom * 0.24f).coerceIn(3f, 7f)
          val px = placement.left + placement.width * 0.62f
          val py = placement.top + placement.height + marginBottom * 0.56f
          drawScope.rotate(-3.5f, Offset(px, py)) {
            drawRoundRect(Color(0x480C0602), Offset(px + 1f, py + pThick * 0.45f), Size(pLen, pThick), CornerRadius(pThick, pThick))
            drawRect(Color(0xFFD99B2A), Offset(px + pThick * 2f, py), Size(pLen - pThick * 3.8f, pThick))
            drawRect(Color(0xFFCBD5E1), Offset(px + pLen - pThick * 1.9f, py), Size(pThick * 1.1f, pThick))
            drawRoundRect(Color(0xFFE47D86), Offset(px + pLen - pThick * 0.85f, py), Size(pThick * 0.85f, pThick), CornerRadius(pThick * 0.4f))
          }
        }
      }

      StudioDeskStyle.DARK_STUDIO -> {
        drawScope.drawRect(
          brush = Brush.linearGradient(
            colors = listOf(Color(0xFF2C323E), Color(0xFF1E232D), Color(0xFF141820)),
            start = Offset.Zero,
            end = Offset(frameW, frameH)
          ),
          size = Size(frameW, frameH)
        )
        val step = (minOf(frameW, frameH) / 14f).coerceAtLeast(16f)
        var x = step
        while (x < frameW) {
          drawScope.drawLine(Color(0x2294A3B8), Offset(x, 0f), Offset(x, frameH), 0.7f)
          x += step
        }
        var y = step
        while (y < frameH) {
          drawScope.drawLine(Color(0x2294A3B8), Offset(0f, y), Offset(frameW, y), 0.7f)
          y += step
        }
      }

      StudioDeskStyle.NONE -> {}
    }

    // Layered ambient + tight contact paper drop shadow
    val r = CornerRadius(placement.cornerRadius, placement.cornerRadius)
    val sBase = minOf(frameW, frameH)
    listOf(
      Triple(sBase * 0.022f, sBase * 0.030f, Color(0x280A0C10)),
      Triple(sBase * 0.012f, sBase * 0.017f, Color(0x320A0C10)),
      Triple(sBase * 0.005f, sBase * 0.008f, Color(0x420A0C10))
    ).forEach { (ox, oy, c) ->
      drawScope.drawRoundRect(
        color = c,
        topLeft = Offset(placement.left + ox * 0.75f, placement.top + oy * 0.85f),
        size = Size(placement.width + ox * 0.25f, placement.height + oy * 0.15f),
        cornerRadius = r
      )
    }
  }

  fun drawPaperBorderToDrawScope(drawScope: DrawScope, placement: PaperPlacement, deskStyle: StudioDeskStyle) {
    if (deskStyle == StudioDeskStyle.NONE) return
    drawScope.drawRoundRect(
      color = if (deskStyle == StudioDeskStyle.DARK_STUDIO) Color(0x44FFFFFF) else Color(0x2D000000),
      topLeft = Offset(placement.left, placement.top),
      size = Size(placement.width, placement.height),
      cornerRadius = CornerRadius(placement.cornerRadius, placement.cornerRadius),
      style = Stroke(width = 1.0f)
    )
  }

  fun drawStudioLightingAndVignetteToDrawScope(drawScope: DrawScope, frameW: Float, frameH: Float) {
    drawScope.drawRect(
      brush = Brush.radialGradient(
        0.0f to Color(0x22FFECC6),
        0.42f to Color(0x0CFFF5E0),
        1.0f to Color.Transparent,
        center = Offset(frameW * 0.22f, frameH * 0.14f),
        radius = maxOf(frameW, frameH) * 0.85f
      ),
      size = Size(frameW, frameH)
    )
    drawScope.drawRect(
      brush = Brush.radialGradient(
        0.0f to Color.Transparent,
        0.58f to Color.Transparent,
        1.0f to Color(0x420A0C12),
        center = Offset(frameW * 0.50f, frameH * 0.50f),
        radius = maxOf(frameW, frameH) * 0.72f
      ),
      size = Size(frameW, frameH)
    )
  }

  fun drawWetInkSheenToDrawScope(
    drawScope: DrawScope,
    freshStrokes: List<Pair<PencilStroke, Float>>
  ) {
    if (freshStrokes.isEmpty()) return
    for ((stroke, wetness) in freshStrokes) {
      if (stroke.isEraser || stroke.points.isEmpty() || wetness <= 0.04f) continue
      val grade = PencilPalette.getGrade(stroke.pencilGrade)
      val isWetInk = grade.toolType in setOf(
        DrawingToolType.DIP_PEN,
        DrawingToolType.BRUSH_PEN,
        DrawingToolType.PEN,
        DrawingToolType.TECH_PEN,
        DrawingToolType.WATERCOLOR,
        DrawingToolType.HAIR_PEN
      )
      if (isWetInk) {
        val alpha = (wetness * 0.46f).coerceIn(0f, 0.48f)
        val pts = stroke.points
        if (pts.size >= 2) {
          val path = androidx.compose.ui.graphics.Path()
          path.moveTo(pts[0].offset.x - 0.6f, pts[0].offset.y - 0.9f)
          for (i in 1 until pts.size) {
            path.lineTo(pts[i].offset.x - 0.6f, pts[i].offset.y - 0.9f)
          }
          drawScope.drawPath(
            path = path,
            color = Color.White.copy(alpha = alpha),
            style = Stroke(width = (stroke.width * 0.28f).coerceAtLeast(0.8f), cap = StrokeCap.Round)
          )
        } else {
          drawScope.drawCircle(
            color = Color.White.copy(alpha = alpha),
            radius = (stroke.width * 0.22f).coerceAtLeast(0.7f),
            center = Offset(pts[0].offset.x - 0.5f, pts[0].offset.y - 0.7f)
          )
        }
      } else {
        val lastPt = stroke.points.last().offset
        drawScope.drawCircle(
          color = Color(0xFFF0F6FF).copy(alpha = (wetness * 0.28f).coerceIn(0f, 0.30f)),
          radius = (stroke.width * 0.34f).coerceAtLeast(0.9f),
          center = lastPt
        )
      }
    }
  }
}
