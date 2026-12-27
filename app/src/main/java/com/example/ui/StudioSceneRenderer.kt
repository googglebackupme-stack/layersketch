package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.R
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

  private val deskAssetsLock = Any()
  @Volatile private var warmWoodBmp: Bitmap? = null
  @Volatile private var darkSlateBmp: Bitmap? = null
  @Volatile private var warmWoodImg: ImageBitmap? = null
  @Volatile private var darkSlateImg: ImageBitmap? = null
  @Volatile var activePaperFrameStyle: com.example.model.PaperFrameStyle = com.example.model.PaperFrameStyle.NONE
  private val deskFilterPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

  /** Lazily decodes & caches real overhead desk photographs for zero-jank preview & MP4 export. */
  fun ensureDeskAssetsLoaded(context: Context) {
    if (warmWoodBmp != null && darkSlateBmp != null) return
    synchronized(deskAssetsLock) {
      val opts = BitmapFactory.Options().apply { inScaled = false }
      if (warmWoodBmp == null) {
        BitmapFactory.decodeResource(context.resources, R.drawable.img_desk_warm_wood, opts)?.let {
          warmWoodBmp = it
          warmWoodImg = it.asImageBitmap()
        }
      }
      if (darkSlateBmp == null) {
        BitmapFactory.decodeResource(context.resources, R.drawable.img_desk_dark_slate, opts)?.let {
          darkSlateBmp = it
          darkSlateImg = it.asImageBitmap()
        }
      }
    }
  }

  private fun drawBitmapCoverToCanvas(canvas: Canvas, bmp: Bitmap, frameW: Float, frameH: Float) {
    val srcRatio = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
    val dstRatio = frameW / frameH.coerceAtLeast(1f)
    val srcRect = if (dstRatio > srcRatio) {
      val cropH = (bmp.width / dstRatio).toInt().coerceIn(1, bmp.height)
      val y0 = (bmp.height - cropH) / 2
      Rect(0, y0, bmp.width, y0 + cropH)
    } else {
      val cropW = (bmp.height * dstRatio).toInt().coerceIn(1, bmp.width)
      val x0 = (bmp.width - cropW) / 2
      Rect(x0, 0, x0 + cropW, bmp.height)
    }
    canvas.drawBitmap(bmp, srcRect, RectF(0f, 0f, frameW, frameH), deskFilterPaint)
  }

  private fun drawImageCoverToDrawScope(ds: DrawScope, img: ImageBitmap, frameW: Float, frameH: Float) {
    val srcRatio = img.width.toFloat() / img.height.toFloat().coerceAtLeast(1f)
    val dstRatio = frameW / frameH.coerceAtLeast(1f)
    val srcOffset: IntOffset
    val srcSize: IntSize
    if (dstRatio > srcRatio) {
      val cropH = (img.width / dstRatio).toInt().coerceIn(1, img.height)
      srcOffset = IntOffset(0, (img.height - cropH) / 2)
      srcSize = IntSize(img.width, cropH)
    } else {
      val cropW = (img.height * dstRatio).toInt().coerceIn(1, img.width)
      srcOffset = IntOffset((img.width - cropW) / 2, 0)
      srcSize = IntSize(cropW, img.height)
    }
    ds.drawImage(
      image = img,
      srcOffset = srcOffset,
      srcSize = srcSize,
      dstOffset = IntOffset.Zero,
      dstSize = IntSize(frameW.toInt().coerceAtLeast(1), frameH.toInt().coerceAtLeast(1))
    )
  }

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
        val bmp = warmWoodBmp
        if (bmp != null) {
          drawBitmapCoverToCanvas(canvas, bmp, frameW, frameH)
        } else {
          canvas.drawColor(android.graphics.Color.rgb(98, 67, 42))
        }
      }

      StudioDeskStyle.DARK_STUDIO -> {
        val bmp = darkSlateBmp
        if (bmp != null) {
          drawBitmapCoverToCanvas(canvas, bmp, frameW, frameH)
        } else {
          canvas.drawColor(android.graphics.Color.rgb(30, 35, 45))
        }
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

  fun drawPaperBorderToCanvas(
    canvas: Canvas,
    placement: PaperPlacement,
    deskStyle: StudioDeskStyle,
    frameStyle: com.example.model.PaperFrameStyle = activePaperFrameStyle
  ) {
    if (deskStyle != StudioDeskStyle.NONE) {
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
    if (frameStyle != com.example.model.PaperFrameStyle.NONE) {
      drawPaperFrameToCanvas(canvas, placement.left, placement.top, placement.width, placement.height, frameStyle)
    }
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
        val img = warmWoodImg
        if (img != null) {
          drawImageCoverToDrawScope(drawScope, img, frameW, frameH)
        } else {
          drawScope.drawRect(Color(0xFF62432A), size = Size(frameW, frameH))
        }
      }

      StudioDeskStyle.DARK_STUDIO -> {
        val img = darkSlateImg
        if (img != null) {
          drawImageCoverToDrawScope(drawScope, img, frameW, frameH)
        } else {
          drawScope.drawRect(Color(0xFF1E232D), size = Size(frameW, frameH))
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

  fun drawPaperBorderToDrawScope(
    drawScope: DrawScope,
    placement: PaperPlacement,
    deskStyle: StudioDeskStyle,
    frameStyle: com.example.model.PaperFrameStyle = activePaperFrameStyle
  ) {
    if (deskStyle != StudioDeskStyle.NONE) {
      drawScope.drawRoundRect(
        color = if (deskStyle == StudioDeskStyle.DARK_STUDIO) Color(0x44FFFFFF) else Color(0x2D000000),
        topLeft = Offset(placement.left, placement.top),
        size = Size(placement.width, placement.height),
        cornerRadius = CornerRadius(placement.cornerRadius, placement.cornerRadius),
        style = Stroke(width = 1.0f)
      )
    }
    if (frameStyle != com.example.model.PaperFrameStyle.NONE) {
      drawPaperFrameToDrawScope(drawScope, placement.left, placement.top, placement.width, placement.height, frameStyle)
    }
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

  /**
   * Draws a full-bleed desk surface (walnut wood planks or dark architect mat grid)
   * WITHOUT paper shadow so zoom-out transitions never reveal flat edge seams.
   */
  fun drawFullBleedDeskSurfaceToCanvas(
    canvas: Canvas,
    frameW: Float,
    frameH: Float,
    deskStyle: StudioDeskStyle
  ) {
    when (deskStyle) {
      StudioDeskStyle.WARM_WOOD -> {
        val bmp = warmWoodBmp
        if (bmp != null) {
          drawBitmapCoverToCanvas(canvas, bmp, frameW, frameH)
        } else {
          canvas.drawColor(android.graphics.Color.rgb(98, 67, 42))
        }
      }
      StudioDeskStyle.DARK_STUDIO -> {
        val bmp = darkSlateBmp
        if (bmp != null) {
          drawBitmapCoverToCanvas(canvas, bmp, frameW, frameH)
        } else {
          canvas.drawColor(android.graphics.Color.rgb(30, 35, 45))
        }
      }
      StudioDeskStyle.NONE -> {
        canvas.drawRect(
          0f, 0f, frameW, frameH,
          Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
              frameW / 2f, frameH / 2f, maxOf(frameW, frameH) * 0.72f,
              intArrayOf(
                android.graphics.Color.rgb(241, 245, 249),
                android.graphics.Color.rgb(226, 232, 240)
              ),
              null,
              Shader.TileMode.CLAMP
            )
          }
        )
      }
    }
  }

  fun drawPaperShadowOnlyToCanvas(
    canvas: Canvas,
    frameW: Float,
    frameH: Float,
    placement: PaperPlacement,
    deskStyle: StudioDeskStyle
  ) {
    if (deskStyle == StudioDeskStyle.NONE) {
      val sBase = minOf(frameW, frameH)
      val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb(26, 15, 23, 42) }
      canvas.drawRoundRect(
        RectF(placement.left + sBase * 0.008f, placement.top + sBase * 0.012f, placement.left + placement.width + sBase * 0.012f, placement.top + placement.height + sBase * 0.016f),
        placement.cornerRadius, placement.cornerRadius, p
      )
      return
    }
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

  fun drawZoomOutDepthFocusToCanvas(canvas: Canvas, frameW: Float, frameH: Float, zoomOutFactor: Float) {
    if (zoomOutFactor <= 0.02f) return
    val edgeAlpha = (zoomOutFactor * 68f).toInt().coerceIn(0, 74)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = RadialGradient(
        frameW / 2f, frameH / 2f, maxOf(frameW, frameH) * 0.72f,
        intArrayOf(
          android.graphics.Color.TRANSPARENT,
          android.graphics.Color.argb(edgeAlpha / 3, 12, 16, 26),
          android.graphics.Color.argb(edgeAlpha, 8, 12, 20)
        ),
        floatArrayOf(0.45f, 0.78f, 1.0f),
        Shader.TileMode.CLAMP
      )
    }
    canvas.drawRect(0f, 0f, frameW, frameH, paint)
  }

  fun drawFullBleedDeskSurfaceToDrawScope(
    drawScope: DrawScope,
    frameW: Float,
    frameH: Float,
    deskStyle: StudioDeskStyle
  ) {
    when (deskStyle) {
      StudioDeskStyle.WARM_WOOD -> {
        val img = warmWoodImg
        if (img != null) {
          drawImageCoverToDrawScope(drawScope, img, frameW, frameH)
        } else {
          drawScope.drawRect(Color(0xFF62432A), size = Size(frameW, frameH))
        }
      }
      StudioDeskStyle.DARK_STUDIO -> {
        val img = darkSlateImg
        if (img != null) {
          drawImageCoverToDrawScope(drawScope, img, frameW, frameH)
        } else {
          drawScope.drawRect(Color(0xFF1E232D), size = Size(frameW, frameH))
        }
      }
      StudioDeskStyle.NONE -> {
        drawScope.drawRect(
          brush = Brush.radialGradient(
            colors = listOf(Color(0xFFF1F5F9), Color(0xFFE2E8F0)),
            center = Offset(frameW / 2f, frameH / 2f),
            radius = maxOf(frameW, frameH) * 0.72f
          ),
          size = Size(frameW, frameH)
        )
      }
    }
  }

  fun drawPaperShadowOnlyToDrawScope(
    drawScope: DrawScope,
    frameW: Float,
    frameH: Float,
    placement: PaperPlacement,
    deskStyle: StudioDeskStyle
  ) {
    val sBase = minOf(frameW, frameH)
    val r = CornerRadius(placement.cornerRadius, placement.cornerRadius)
    if (deskStyle == StudioDeskStyle.NONE) {
      drawScope.drawRoundRect(
        color = Color(0xFF0F172A).copy(alpha = 0.10f),
        topLeft = Offset(placement.left + sBase * 0.008f, placement.top + sBase * 0.012f),
        size = Size(placement.width, placement.height),
        cornerRadius = r
      )
      return
    }
    listOf(
      Triple(sBase * 0.022f, sBase * 0.030f, 0.15f),
      Triple(sBase * 0.012f, sBase * 0.017f, 0.19f),
      Triple(sBase * 0.005f, sBase * 0.008f, 0.25f)
    ).forEach { (ox, oy, alpha) ->
      drawScope.drawRoundRect(
        color = Color(0xFF0A0C10).copy(alpha = alpha),
        topLeft = Offset(placement.left + ox * 0.75f, placement.top + oy * 0.85f),
        size = Size(placement.width + ox * 0.25f, placement.height + oy * 0.15f),
        cornerRadius = r
      )
    }
  }

  fun drawZoomOutDepthFocusToDrawScope(drawScope: DrawScope, frameW: Float, frameH: Float, zoomOutFactor: Float) {
    if (zoomOutFactor <= 0.02f) return
    val a = (zoomOutFactor * 0.26f).coerceIn(0f, 0.28f)
    drawScope.drawRect(
      brush = Brush.radialGradient(
        colors = listOf(Color.Transparent, Color(0xFF0C101A).copy(alpha = a * 0.35f), Color(0xFF080C14).copy(alpha = a)),
        center = Offset(frameW / 2f, frameH / 2f),
        radius = maxOf(frameW, frameH) * 0.72f
      ),
      size = Size(frameW, frameH)
    )
  }

  /**
   * Computes subtle ±0.8% parallax offset coupling the paper sheet gently relative to camera movement.
   */
  fun computePaperParallax(
    camCenterX: Float,
    camCenterY: Float,
    paperW: Float,
    paperH: Float,
    enabled: Boolean
  ): Pair<Float, Float> {
    if (!enabled || paperW <= 1f || paperH <= 1f) return 0f to 0f
    val nx = ((camCenterX / paperW) - 0.5f).coerceIn(-0.5f, 0.5f)
    val ny = ((camCenterY / paperH) - 0.5f).coerceIn(-0.5f, 0.5f)
    return (-nx * paperW * 0.012f) to (-ny * paperH * 0.012f)
  }

  /**
   * Draws a soft, moving directional overhead-lamp hand shadow trailing behind the active pen/brush tip.
   */
  fun drawDynamicHandShadowToCanvas(
    canvas: Canvas,
    tipX: Float,
    tipY: Float,
    scale: Float,
    isTouching: Boolean,
    speedNorm: Float
  ) {
    val lift = if (isTouching) 0.15f + speedNorm.coerceIn(0f, 1f) * 0.25f else 0.72f
    val rad = (44f + lift * 22f) * scale
    val sx = tipX + (26f + lift * 18f) * scale
    val sy = tipY + (32f + lift * 20f) * scale
    val alphaCenter = ((1f - lift * 0.42f) * 52f).toInt().coerceIn(18, 56)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = RadialGradient(
        sx, sy, rad,
        intArrayOf(
          android.graphics.Color.argb(alphaCenter, 12, 16, 26),
          android.graphics.Color.argb((alphaCenter * 0.45f).toInt(), 12, 16, 26),
          android.graphics.Color.TRANSPARENT
        ),
        floatArrayOf(0f, 0.52f, 1f),
        Shader.TileMode.CLAMP
      )
    }
    canvas.save()
    canvas.translate(sx, sy)
    canvas.rotate(32f)
    canvas.scale(1.45f, 0.85f)
    canvas.translate(-sx, -sy)
    canvas.drawCircle(sx, sy, rad, paint)
    canvas.restore()
  }

  fun drawDynamicHandShadowToDrawScope(
    drawScope: DrawScope,
    tipX: Float,
    tipY: Float,
    scale: Float,
    isTouching: Boolean,
    speedNorm: Float
  ) {
    val lift = if (isTouching) 0.15f + speedNorm.coerceIn(0f, 1f) * 0.25f else 0.72f
    val rad = (44f + lift * 22f) * scale
    val sx = tipX + (26f + lift * 18f) * scale
    val sy = tipY + (32f + lift * 20f) * scale
    val alphaCenter = ((1f - lift * 0.42f) * 0.20f).coerceIn(0.07f, 0.22f)
    drawScope.rotate(degrees = 32f, pivot = Offset(sx, sy)) {
      drawOval(
        brush = Brush.radialGradient(
          colors = listOf(
            Color(0xFF0C101A).copy(alpha = alphaCenter),
            Color(0xFF0C101A).copy(alpha = alphaCenter * 0.4f),
            Color.Transparent
          ),
          center = Offset(sx, sy),
          radius = rad
        ),
        topLeft = Offset(sx - rad * 1.25f, sy - rad * 0.72f),
        size = Size(rad * 2.5f, rad * 1.44f)
      )
    }
  }

  /**
   * Renders tactile sketchbook frame overlays: Ring-Bound metal coils along the left edge
   * or semi-translucent diagonal Washi Tape strips pinning the 4 corners of the sheet.
   */
  fun drawPaperFrameToCanvas(
    canvas: Canvas,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    frameStyle: com.example.model.PaperFrameStyle
  ) {
    when (frameStyle) {
      com.example.model.PaperFrameStyle.NONE -> return
      com.example.model.PaperFrameStyle.RING_BOUND -> {
        val base = minOf(width, height).coerceAtLeast(100f)
        val holeRadius = (base * 0.015f).coerceIn(4f, 16f)
        val holeX = left + holeRadius * 2.2f
        val coilSpacing = (base * 0.068f).coerceIn(22f, 72f)
        val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(38, 44, 52) }
        val holeRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeWidth = (holeRadius * 0.25f).coerceAtLeast(1f)
          color = android.graphics.Color.argb(120, 0, 0, 0)
        }
        val wireShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeCap = Paint.Cap.ROUND
          strokeWidth = (holeRadius * 0.78f).coerceAtLeast(3f)
          color = android.graphics.Color.argb(88, 12, 16, 22)
        }
        val wireBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeCap = Paint.Cap.ROUND
          strokeWidth = (holeRadius * 0.62f).coerceAtLeast(2.4f)
          color = android.graphics.Color.rgb(198, 204, 212)
        }
        val wireGlint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeCap = Paint.Cap.ROUND
          strokeWidth = (holeRadius * 0.20f).coerceAtLeast(0.8f)
          color = android.graphics.Color.argb(215, 255, 255, 255)
        }
        var y = top + coilSpacing * 0.65f
        while (y < top + height - coilSpacing * 0.45f) {
          canvas.drawCircle(holeX, y, holeRadius, holePaint)
          canvas.drawCircle(holeX, y, holeRadius, holeRimPaint)
          val xStart = left - holeRadius * 2.1f
          val xEnd = holeX + holeRadius * 0.35f
          canvas.drawLine(xStart, y + holeRadius * 0.38f, xEnd, y + holeRadius * 0.28f, wireShadow)
          canvas.drawLine(xStart, y - holeRadius * 0.24f, xEnd, y - holeRadius * 0.24f, wireBody)
          canvas.drawLine(xStart + 2f, y - holeRadius * 0.34f, xEnd - 2f, y - holeRadius * 0.34f, wireGlint)
          canvas.drawLine(xStart, y + holeRadius * 0.24f, xEnd, y + holeRadius * 0.24f, wireBody)
          y += coilSpacing
        }
      }
      com.example.model.PaperFrameStyle.WASHI_TAPE -> {
        val base = minOf(width, height).coerceAtLeast(100f)
        val tapeW = (base * 0.17f).coerceIn(48f, 185f)
        val tapeH = (tapeW * 0.24f).coerceIn(12f, 44f)
        val tapeColors = intArrayOf(
          android.graphics.Color.argb(176, 224, 198, 152),
          android.graphics.Color.argb(170, 212, 185, 146),
          android.graphics.Color.argb(172, 228, 206, 164),
          android.graphics.Color.argb(168, 216, 192, 154)
        )
        val corners = listOf(
          Triple(left + base * 0.015f, top + base * 0.015f, -42f),
          Triple(left + width - base * 0.015f, top + base * 0.015f, 42f),
          Triple(left + base * 0.015f, top + height - base * 0.015f, 42f),
          Triple(left + width - base * 0.015f, top + height - base * 0.015f, -42f)
        )
        corners.forEachIndexed { idx, (cx, cy, deg) ->
          canvas.save()
          canvas.translate(cx, cy)
          canvas.rotate(deg)
          val sh = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb(42, 30, 22, 14) }
          canvas.drawRect(-tapeW / 2f + 2f, -tapeH / 2f + 3f, tapeW / 2f + 2f, tapeH / 2f + 3f, sh)
          val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tapeColors[idx] }
          val p = Path().apply {
            val jag = tapeH * 0.14f
            moveTo(-tapeW / 2f, -tapeH / 2f)
            lineTo(tapeW / 2f, -tapeH / 2f)
            lineTo(tapeW / 2f - jag, -tapeH * 0.16f)
            lineTo(tapeW / 2f + jag * 0.6f, tapeH * 0.16f)
            lineTo(tapeW / 2f - jag * 0.4f, tapeH / 2f)
            lineTo(-tapeW / 2f + jag * 0.5f, tapeH / 2f)
            lineTo(-tapeW / 2f - jag * 0.4f, tapeH * 0.12f)
            lineTo(-tapeW / 2f + jag * 0.8f, -tapeH * 0.22f)
            close()
          }
          canvas.drawPath(p, body)
          val grain = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(48, 255, 250, 240)
            strokeWidth = 1.2f
          }
          canvas.drawLine(-tapeW * 0.42f, -tapeH * 0.16f, tapeW * 0.42f, -tapeH * 0.16f, grain)
          canvas.drawLine(-tapeW * 0.38f, tapeH * 0.18f, tapeW * 0.38f, tapeH * 0.18f, grain)
          canvas.restore()
        }
      }
    }
  }

  fun drawPaperFrameToDrawScope(
    drawScope: DrawScope,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    frameStyle: com.example.model.PaperFrameStyle
  ) {
    if (frameStyle == com.example.model.PaperFrameStyle.NONE) return
    drawScope.drawContext.canvas.nativeCanvas.let { nc ->
      drawPaperFrameToCanvas(nc, left, top, width, height, frameStyle)
    }
  }

  fun androidColorGradePaint(grade: com.example.model.VideoColorGrade): Paint? {
    val values = grade.matrixValues ?: return null
    return Paint(Paint.ANTI_ALIAS_FLAG).apply {
      colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix(values))
    }
  }
}
