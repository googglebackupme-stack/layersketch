package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.PathEffect
import com.example.model.ArtistGridConfig
import com.example.model.GridLineStyle
import com.example.model.PaperTextureType
import com.example.model.ProportionGridType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CanvasSize
import com.example.model.DrawingToolType
import com.example.model.Layer
import com.example.model.LayerType
import com.example.model.PencilGrade
import com.example.model.PencilPalette
import com.example.model.PencilStroke
import com.example.model.ShapeType
import com.example.model.StrokePoint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.core.content.res.ResourcesCompat
import com.example.model.TracingFontStyle
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

data class AnimatedTransform(
  val offsetX: Float,
  val offsetY: Float,
  val scale: Float,
  val rotation: Float,
  val opacity: Float
)

fun calculateLayerAnimatedTransform(layer: Layer, timeSeconds: Float): AnimatedTransform {
  if (layer.keyframes.isEmpty()) {
    return AnimatedTransform(layer.offsetX, layer.offsetY, layer.scale, layer.rotation, layer.opacity)
  }

  val sorted = layer.keyframes.sortedBy { it.time }
  if (timeSeconds <= sorted.first().time) {
    val kf = sorted.first()
    return AnimatedTransform(kf.offsetX, kf.offsetY, kf.scale, kf.rotation, kf.opacity * layer.opacity)
  }
  if (timeSeconds >= sorted.last().time) {
    val kf = sorted.last()
    return AnimatedTransform(kf.offsetX, kf.offsetY, kf.scale, kf.rotation, kf.opacity * layer.opacity)
  }

  for (i in 0 until sorted.size - 1) {
    val k1 = sorted[i]
    val k2 = sorted[i + 1]
    if (timeSeconds in k1.time..k2.time) {
      val duration = k2.time - k1.time
      val progress = if (duration > 0f) (timeSeconds - k1.time) / duration else 0f
      val t = (0.5f * (1f - cos(progress * PI))).toFloat()

      return AnimatedTransform(
        offsetX = k1.offsetX + (k2.offsetX - k1.offsetX) * t,
        offsetY = k1.offsetY + (k2.offsetY - k1.offsetY) * t,
        scale = k1.scale + (k2.scale - k1.scale) * t,
        rotation = k1.rotation + (k2.rotation - k1.rotation) * t,
        opacity = (k1.opacity + (k2.opacity - k1.opacity) * t) * layer.opacity
      )
    }
  }

  return AnimatedTransform(layer.offsetX, layer.offsetY, layer.scale, layer.rotation, layer.opacity)
}

/**
 * Transforms screen coordinate to canvas coordinate with 100% mathematical precision.
 * Guarantees zero pixel/millimeter offset at any zoom level or canvas rotation!
 */
fun screenToCanvas(
  screenPos: Offset,
  panOffset: Offset,
  zoomScale: Float,
  rotation: Float,
  paperWidth: Float,
  paperHeight: Float
): Offset {
  val pRot = (screenPos - panOffset) / zoomScale

  if (rotation == 0f) {
    return pRot
  }

  val cx = paperWidth / 2f
  val cy = paperHeight / 2f
  val dx = pRot.x - cx
  val dy = pRot.y - cy
  val rad = -Math.toRadians(rotation.toDouble())
  val cosR = cos(rad).toFloat()
  val sinR = sin(rad).toFloat()
  val rx = dx * cosR - dy * sinR + cx
  val ry = dx * sinR + dy * cosR + cy
  return Offset(rx, ry)
}

/**
 * True Stroke Eraser: Erases/removes any stroke passing within eraser radius.
 * No white paint is drawn!
 */
fun eraseStrokesUnderPoint(
  layer: Layer,
  point: Offset,
  eraserRadius: Float,
  onStrokeErased: (PencilStroke) -> Unit
) {
  val r2 = eraserRadius * eraserRadius
  val iterator = layer.strokes.iterator()
  while (iterator.hasNext()) {
    val stroke = iterator.next()
    var hit = false
    for (pt in stroke.points) {
      val dx = pt.offset.x - point.x
      val dy = pt.offset.y - point.y
      if ((dx * dx + dy * dy) <= r2) {
        hit = true
        break
      }
    }
    if (hit) {
      onStrokeErased(stroke)
      iterator.remove()
    }
  }
}

/**
 * Renders EXACTLY ONE layer in complete isolation.
 */
fun drawSingleLayerIsolated(
  drawScope: DrawScope,
  layer: Layer,
  timeSeconds: Float,
  paperWidth: Float,
  paperHeight: Float,
  typefaceMap: Map<TracingFontStyle, Typeface> = emptyMap(),
  textMeasurer: TextMeasurer? = null,
  fontFamilyMap: Map<TracingFontStyle, FontFamily> = emptyMap(),
  isDarkBackground: Boolean = false
) {
  val anim = calculateLayerAnimatedTransform(layer, timeSeconds)

  drawScope.scale(anim.scale, Offset(paperWidth / 2f, paperHeight / 2f)) {
    drawScope.rotate(anim.rotation, Offset(paperWidth / 2f, paperHeight / 2f)) {
      drawScope.translate(anim.offsetX, anim.offsetY) {
        val layerAlpha = anim.opacity.coerceIn(0f, 1f)

        when (layer.type) {
          LayerType.DRAWING -> {
            if (layer.isAlphaLocked && layer.strokes.size > 1) {
              // Base stroke drawn normally to define silhouette
              drawSharpPencilStroke(drawScope, layer.strokes[0], layerAlpha)
              // Subsequent shading strokes constrained to drawn alpha mask
              for (i in 1 until layer.strokes.size) {
                drawSharpPencilStroke(
                  drawScope,
                  layer.strokes[i],
                  layerAlpha,
                  blendMode = androidx.compose.ui.graphics.BlendMode.SrcAtop
                )
              }
            } else {
              for (stroke in layer.strokes) {
                drawSharpPencilStroke(drawScope, stroke, layerAlpha)
              }
            }
          }
          LayerType.IMAGE -> {
            layer.imageBitmap?.let { bmp ->
              val origW = if (layer.imageOriginalWidth > 0f) layer.imageOriginalWidth else bmp.width.toFloat()
              val origH = if (layer.imageOriginalHeight > 0f) layer.imageOriginalHeight else bmp.height.toFloat()

              val baseFit = (paperWidth / origW).coerceAtMost(paperHeight / origH)
              val targetW = (origW * baseFit * layer.imageScale).coerceAtLeast(10f)
              val targetH = (origH * baseFit * layer.imageScale).coerceAtLeast(10f)

              val centerX = paperWidth / 2f + layer.imageOffsetX
              val centerY = paperHeight / 2f + layer.imageOffsetY

              drawScope.rotate(layer.imageRotation, Offset(centerX, centerY)) {
                drawScope.drawImage(
                  image = bmp,
                  dstOffset = IntOffset((centerX - targetW / 2f).toInt(), (centerY - targetH / 2f).toInt()),
                  dstSize = IntSize(targetW.toInt(), targetH.toInt()),
                  alpha = layerAlpha
                )
              }
            }
          }
          LayerType.SHAPE -> {
            drawShapeLayer(drawScope, layer, layerAlpha)
          }
          LayerType.TEXT -> {
            drawTextLayer(
              drawScope = drawScope,
              layer = layer,
              alpha = layerAlpha,
              paperWidth = paperWidth,
              paperHeight = paperHeight,
              typefaceMap = typefaceMap,
              textMeasurer = textMeasurer,
              fontFamilyMap = fontFamilyMap,
              isDarkBackground = isDarkBackground
            )
          }
          LayerType.BACKGROUND -> {
            drawScope.drawRect(
              color = layer.backgroundColor,
              size = Size(paperWidth, paperHeight),
              alpha = layerAlpha
            )
            layer.backgroundImageBitmap?.let { bgBmp ->
              drawScope.drawImage(
                image = bgBmp,
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(paperWidth.toInt(), paperHeight.toInt()),
                alpha = layerAlpha
              )
            }
          }
        }
      }
    }
  }
}

/**
 * Realistic Artist Graphite Pencil Stroke Rendering matching Image 2 & Image 1:
 * 1. Soft graphite paper shadow / bevel under-layer (শ্যাডো ভাব)
 * 2. Medium graphite textured body
 * 3. Sharp dense core
 * 4. Natural grain tooth speckles along the path
 * 5. Special rendering for Technical Pen (0.3mm), Hair Brush Pen, Charcoal & Blending Stump
 */
fun drawSharpPencilStroke(
  drawScope: DrawScope,
  stroke: PencilStroke,
  parentAlpha: Float,
  blendMode: androidx.compose.ui.graphics.BlendMode = androidx.compose.ui.graphics.BlendMode.SrcOver
) {
  if (stroke.points.isEmpty()) return

  val effectiveAlpha = (stroke.opacity * parentAlpha).coerceIn(0f, 1f)
  val grade = PencilPalette.getGrade(stroke.pencilGrade)
  val ptCount = stroke.points.size

  if (ptCount == 1) {
    val pt = stroke.points[0]
    val r = (stroke.width * (0.6f + pt.pressure * 0.5f)) / 2f

    if (stroke.isEraser) {
      drawScope.drawCircle(
        color = stroke.color,
        radius = r.coerceAtLeast(0.8f),
        center = pt.offset,
        alpha = effectiveAlpha,
        blendMode = blendMode
      )
      return
    }

    when (grade.toolType) {
      DrawingToolType.TECH_PEN, DrawingToolType.HAIR_PEN, DrawingToolType.DIP_PEN -> {
        drawScope.drawCircle(
          color = stroke.color,
          radius = (stroke.width / 2f).coerceAtLeast(0.5f),
          center = pt.offset,
          alpha = effectiveAlpha,
          blendMode = blendMode
        )
      }
      DrawingToolType.HIGHLIGHT_PEN -> {
        // Bright luminous highlight dot with outer soft glow
        drawScope.drawCircle(
          color = Color.White.copy(alpha = (effectiveAlpha * 0.45f).coerceIn(0f, 1f)),
          radius = (stroke.width * 1.35f).coerceAtLeast(1.5f),
          center = pt.offset,
          blendMode = blendMode
        )
        drawScope.drawCircle(
          color = Color.White,
          radius = (stroke.width / 2f).coerceAtLeast(0.8f),
          center = pt.offset,
          alpha = effectiveAlpha,
          blendMode = blendMode
        )
      }
      DrawingToolType.WATERCOLOR -> {
        drawScope.drawCircle(
          color = stroke.color,
          radius = (stroke.width * 1.2f).coerceAtLeast(3f),
          center = pt.offset,
          alpha = (effectiveAlpha * 0.22f).coerceIn(0f, 1f),
          blendMode = blendMode
        )
      }
      DrawingToolType.AIRBRUSH -> {
        drawScope.drawCircle(
          color = stroke.color,
          radius = (stroke.width * 1.5f).coerceAtLeast(4f),
          center = pt.offset,
          alpha = (effectiveAlpha * 0.15f).coerceIn(0f, 1f),
          blendMode = blendMode
        )
      }
      DrawingToolType.BLENDER -> {
        drawScope.drawCircle(
          color = stroke.color.copy(alpha = 0.25f),
          radius = (stroke.width * 1.5f),
          center = pt.offset,
          alpha = (effectiveAlpha * 0.4f).coerceIn(0f, 1f),
          blendMode = blendMode
        )
      }
      DrawingToolType.NEON_GLOW -> {
        drawScope.drawCircle(
          color = stroke.color,
          radius = (stroke.width * 2.2f).coerceAtLeast(6f),
          center = pt.offset,
          alpha = (effectiveAlpha * 0.25f).coerceIn(0f, 1f),
          blendMode = blendMode
        )
        drawScope.drawCircle(
          color = stroke.color,
          radius = (stroke.width * 1.2f).coerceAtLeast(3f),
          center = pt.offset,
          alpha = (effectiveAlpha * 0.65f).coerceIn(0f, 1f),
          blendMode = blendMode
        )
        drawScope.drawCircle(
          color = Color.White,
          radius = (stroke.width * 0.45f).coerceAtLeast(1.2f),
          center = pt.offset,
          alpha = (effectiveAlpha * 0.95f).coerceIn(0f, 1f),
          blendMode = blendMode
        )
      }
      else -> {
        // 1. Soft Graphite Shadow under-dot
        drawScope.drawCircle(
          color = stroke.color,
          radius = (r * grade.shadowWidthMultiplier).coerceAtLeast(1.2f),
          center = pt.offset,
          alpha = (effectiveAlpha * grade.shadowAlphaMultiplier).coerceIn(0f, 1f),
          blendMode = blendMode
        )
        // 2. Main Dot Body
        drawScope.drawCircle(
          color = stroke.color,
          radius = r.coerceAtLeast(0.8f),
          center = pt.offset,
          alpha = (effectiveAlpha * 0.85f).coerceIn(0f, 1f),
          blendMode = blendMode
        )
        // 3. Dense Core Dot
        drawScope.drawCircle(
          color = stroke.color,
          radius = (r * 0.52f).coerceAtLeast(0.5f),
          center = pt.offset,
          alpha = (effectiveAlpha * grade.coreAlpha).coerceIn(0f, 1f),
          blendMode = blendMode
        )
      }
    }
    return
  }

  val path = Path()
  val pts = stroke.points
  if (ptCount == 2) {
    path.moveTo(pts[0].offset.x, pts[0].offset.y)
    path.lineTo(pts[1].offset.x, pts[1].offset.y)
  } else {
    path.moveTo(pts[0].offset.x, pts[0].offset.y)
    for (i in 1 until ptCount - 1) {
      val p0 = pts[i].offset
      val p1 = pts[i + 1].offset
      val mid = Offset((p0.x + p1.x) / 2f, (p0.y + p1.y) / 2f)
      path.quadraticTo(p0.x, p0.y, mid.x, mid.y)
    }
    path.lineTo(pts.last().offset.x, pts.last().offset.y)
  }

  if (stroke.isEraser) {
    drawScope.drawPath(
      path = path,
      color = stroke.color,
      alpha = effectiveAlpha,
      style = Stroke(
        width = stroke.width.coerceAtLeast(1.0f),
        cap = StrokeCap.Round,
        join = StrokeJoin.Round
      )
    )
    return
  }

  when (grade.toolType) {
    DrawingToolType.TECH_PEN -> {
      // 0.3mm Fine Technical Pen for clean crisp portrait contours (eyes, lips, signature)
      drawScope.drawPath(
        path = path,
        color = stroke.color,
        alpha = effectiveAlpha,
        style = Stroke(
          width = stroke.width.coerceAtLeast(0.8f),
          cap = StrokeCap.Round,
          join = StrokeJoin.Round
        )
      )
    }

    DrawingToolType.HAIR_PEN -> {
      // Ultra-fine 0.15mm hairline pen for individual hair strands and delicate eyelashes
      drawScope.drawPath(
        path = path,
        color = stroke.color,
        alpha = effectiveAlpha,
        style = Stroke(
          width = (stroke.width * 0.75f).coerceIn(0.5f, 2.5f),
          cap = StrokeCap.Round,
          join = StrokeJoin.Round
        )
      )
    }

    DrawingToolType.HIGHLIGHT_PEN -> {
      // White Gel Highlight Pen: Luminous white core with subtle outer glow for eyes and lips
      drawScope.drawPath(
        path = path,
        color = Color.White,
        alpha = (effectiveAlpha * 0.40f).coerceIn(0f, 1f),
        style = Stroke(
          width = (stroke.width * 1.55f).coerceAtLeast(2.0f),
          cap = StrokeCap.Round,
          join = StrokeJoin.Round
        )
      )
      drawScope.drawPath(
        path = path,
        color = Color.White,
        alpha = effectiveAlpha,
        style = Stroke(
          width = stroke.width.coerceAtLeast(1.0f),
          cap = StrokeCap.Round,
          join = StrokeJoin.Round
        )
      )
    }

    DrawingToolType.WATERCOLOR -> {
      // Authentic Watercolor Wash: multi-layer translucent diffusion with bleeding edge
      drawScope.drawPath(
        path = path,
        color = stroke.color,
        alpha = (effectiveAlpha * 0.14f).coerceIn(0f, 1f),
        style = Stroke(
          width = (stroke.width * 2.2f).coerceAtLeast(8.0f),
          cap = StrokeCap.Round,
          join = StrokeJoin.Round
        )
      )
      drawScope.drawPath(
        path = path,
        color = stroke.color,
        alpha = (effectiveAlpha * 0.28f).coerceIn(0f, 1f),
        style = Stroke(
          width = (stroke.width * 1.4f).coerceAtLeast(4.5f),
          cap = StrokeCap.Round,
          join = StrokeJoin.Round
        )
      )
      drawScope.drawPath(
        path = path,
        color = stroke.color,
        alpha = (effectiveAlpha * 0.48f).coerceIn(0f, 1f),
        style = Stroke(
          width = stroke.width.coerceAtLeast(2.5f),
          cap = StrokeCap.Round,
          join = StrokeJoin.Round
        )
      )
      // Delicate wet watercolor granulation speckles along the stroke
      val step = (ptCount / 10).coerceAtLeast(2)
      for (i in 0 until ptCount step step) {
        val pt = stroke.points[i].offset
        val seed = ((pt.x * 43 + pt.y * 23).toInt() and 0x7FFFFFFF)
        val jx = ((seed % 100) / 100f - 0.5f) * stroke.width * 0.9f
        val jy = (((seed / 100) % 100) / 100f - 0.5f) * stroke.width * 0.9f
        drawScope.drawCircle(
          color = stroke.color,
          radius = (stroke.width * 0.22f).coerceIn(0.8f, 3.5f),
          center = Offset(pt.x + jx, pt.y + jy),
          alpha = (effectiveAlpha * 0.22f).coerceIn(0f, 1f)
        )
      }
    }

    DrawingToolType.AIRBRUSH -> {
      // Soft diffuse airbrush spray: 3-pass gaussian dispersion with fine mist dots
      drawScope.drawPath(
        path = path,
        color = stroke.color,
        alpha = (effectiveAlpha * 0.08f).coerceIn(0f, 1f),
        style = Stroke(
          width = (stroke.width * 2.6f).coerceAtLeast(14.0f),
          cap = StrokeCap.Round,
          join = StrokeJoin.Round
        )
      )
      drawScope.drawPath(
        path = path,
        color = stroke.color,
        alpha = (effectiveAlpha * 0.16f).coerceIn(0f, 1f),
        style = Stroke(
          width = (stroke.width * 1.6f).coerceAtLeast(8.0f),
          cap = StrokeCap.Round,
          join = StrokeJoin.Round
        )
      )
      drawScope.drawPath(
        path = path,
        color = stroke.color,
        alpha = (effectiveAlpha * 0.32f).coerceIn(0f, 1f),
        style = Stroke(
          width = stroke.width.coerceAtLeast(4.0f),
          cap = StrokeCap.Round,
          join = StrokeJoin.Round
        )
      )
      // Fine airbrush spray mist particles
      val step = (ptCount / 12).coerceAtLeast(2)
      for (i in 0 until ptCount step step) {
        val pt = stroke.points[i].offset
        val seed = ((pt.x * 29 + pt.y * 37).toInt() and 0x7FFFFFFF)
        val jx = ((seed % 100) / 100f - 0.5f) * stroke.width * 1.4f
        val jy = (((seed / 100) % 100) / 100f - 0.5f) * stroke.width * 1.4f
        drawScope.drawCircle(
          color = stroke.color,
          radius = (stroke.width * 0.12f).coerceIn(0.5f, 2.0f),
          center = Offset(pt.x + jx, pt.y + jy),
          alpha = (effectiveAlpha * 0.18f).coerceIn(0f, 1f)
        )
      }
    }

    DrawingToolType.NEON_GLOW -> {
      // Vibrant Neon Glow Pen: Outer ambient bloom, middle neon halo, and intense white-hot core
      drawScope.drawPath(
        path = path,
        color = stroke.color,
        alpha = (effectiveAlpha * 0.18f).coerceIn(0f, 1f),
        style = Stroke(
          width = (stroke.width * 3.4f).coerceAtLeast(12.0f),
          cap = StrokeCap.Round,
          join = StrokeJoin.Round
        )
      )
      drawScope.drawPath(
        path = path,
        color = stroke.color,
        alpha = (effectiveAlpha * 0.42f).coerceIn(0f, 1f),
        style = Stroke(
          width = (stroke.width * 2.0f).coerceAtLeast(7.0f),
          cap = StrokeCap.Round,
          join = StrokeJoin.Round
        )
      )
      drawScope.drawPath(
        path = path,
        color = stroke.color,
        alpha = (effectiveAlpha * 0.85f).coerceIn(0f, 1f),
        style = Stroke(
          width = (stroke.width * 1.15f).coerceAtLeast(3.5f),
          cap = StrokeCap.Round,
          join = StrokeJoin.Round
        )
      )
      // Bright luminous white-hot core inside the glowing stroke
      drawScope.drawPath(
        path = path,
        color = Color.White,
        alpha = (effectiveAlpha * 0.95f).coerceIn(0f, 1f),
        style = Stroke(
          width = (stroke.width * 0.45f).coerceAtLeast(1.2f),
          cap = StrokeCap.Round,
          join = StrokeJoin.Round
        )
      )
    }

    DrawingToolType.DIP_PEN -> {
      // Dynamic Spring G-Pen for expressive comic & portrait inking
      drawScope.drawPath(
        path = path,
        color = stroke.color,
        alpha = (effectiveAlpha * 0.25f).coerceIn(0f, 1f),
        style = Stroke(
          width = (stroke.width * 1.25f).coerceAtLeast(1.2f),
          cap = StrokeCap.Round,
          join = StrokeJoin.Round
        )
      )
      drawScope.drawPath(
        path = path,
        color = stroke.color,
        alpha = effectiveAlpha,
        style = Stroke(
          width = stroke.width.coerceAtLeast(0.9f),
          cap = StrokeCap.Round,
          join = StrokeJoin.Round
        )
      )
    }

    DrawingToolType.HATCHING -> {
      // Academic cross-hatch shading pencil
      drawScope.drawPath(
        path = path,
        color = stroke.color,
        alpha = (effectiveAlpha * 0.85f).coerceIn(0f, 1f),
        style = Stroke(
          width = stroke.width.coerceAtLeast(1.0f),
          cap = StrokeCap.Square,
          join = StrokeJoin.Miter
        )
      )
    }

    DrawingToolType.BLENDER -> {
      // Soft Blending Stump for smooth skin/shadow shading without harsh lines
      drawScope.drawPath(
        path = path,
        color = stroke.color,
        alpha = (effectiveAlpha * 0.28f).coerceIn(0f, 1f),
        style = Stroke(
          width = (stroke.width * 1.8f).coerceAtLeast(4.0f),
          cap = StrokeCap.Round,
          join = StrokeJoin.Round
        )
      )
      drawScope.drawPath(
        path = path,
        color = stroke.color,
        alpha = (effectiveAlpha * 0.45f).coerceIn(0f, 1f),
        style = Stroke(
          width = (stroke.width * 1.1f).coerceAtLeast(2.0f),
          cap = StrokeCap.Round,
          join = StrokeJoin.Round
        )
      )
    }

    DrawingToolType.BRUSH_PEN -> {
      // Dynamic calligraphy / hair brush pen
      drawScope.drawPath(
        path = path,
        color = stroke.color,
        alpha = (effectiveAlpha * 0.35f).coerceIn(0f, 1f),
        style = Stroke(
          width = (stroke.width * 1.35f).coerceAtLeast(1.5f),
          cap = StrokeCap.Round,
          join = StrokeJoin.Round
        )
      )
      drawScope.drawPath(
        path = path,
        color = stroke.color,
        alpha = effectiveAlpha,
        style = Stroke(
          width = stroke.width.coerceAtLeast(1.0f),
          cap = StrokeCap.Round,
          join = StrokeJoin.Round
        )
      )
    }

    DrawingToolType.MARKER -> {
      // Chisel Marker with broad flat edge
      drawScope.drawPath(
        path = path,
        color = stroke.color,
        alpha = (effectiveAlpha * 0.65f).coerceIn(0f, 1f),
        style = Stroke(
          width = stroke.width.coerceAtLeast(4.0f),
          cap = StrokeCap.Square,
          join = StrokeJoin.Bevel
        )
      )
    }

    DrawingToolType.PEN -> {
      // Solid clean inking pen
      drawScope.drawPath(
        path = path,
        color = stroke.color,
        alpha = effectiveAlpha,
        style = Stroke(
          width = stroke.width.coerceAtLeast(1.0f),
          cap = StrokeCap.Round,
          join = StrokeJoin.Round
        )
      )
    }

    DrawingToolType.CHARCOAL -> {
      // Deep matte velvety carbon charcoal with rich tooth & grain for hair shading
      val shadowWidth = (stroke.width * 1.55f).coerceAtLeast(2.0f)
      drawScope.drawPath(
        path = path,
        color = stroke.color,
        alpha = (effectiveAlpha * 0.35f).coerceIn(0f, 1f),
        style = Stroke(width = shadowWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
      )
      drawScope.drawPath(
        path = path,
        color = stroke.color,
        alpha = (effectiveAlpha * 0.88f).coerceIn(0f, 1f),
        style = Stroke(width = stroke.width.coerceAtLeast(1.2f), cap = StrokeCap.Round, join = StrokeJoin.Round)
      )
      drawScope.drawPath(
        path = path,
        color = stroke.color,
        alpha = (effectiveAlpha * 0.98f).coerceIn(0f, 1f),
        style = Stroke(width = (stroke.width * 0.65f).coerceAtLeast(0.9f), cap = StrokeCap.Round, join = StrokeJoin.Round)
      )
      // Charcoal grain dots along the stroke
      val step = (ptCount / 12).coerceAtLeast(2)
      for (i in 0 until ptCount step step) {
        val pt = stroke.points[i].offset
        val seed = ((pt.x * 37 + pt.y * 19).toInt() and 0x7FFFFFFF)
        val jx = ((seed % 100) / 100f - 0.5f) * stroke.width * 0.8f
        val jy = (((seed / 100) % 100) / 100f - 0.5f) * stroke.width * 0.8f
        drawScope.drawCircle(
          color = stroke.color,
          radius = (stroke.width * 0.18f).coerceIn(0.6f, 2.5f),
          center = Offset(pt.x + jx, pt.y + jy),
          alpha = (effectiveAlpha * 0.55f).coerceIn(0f, 1f)
        )
      }
    }

    else -> {
      // 1. Realistic Graphite Powder Halo / Velvet Sheen (বাস্তব আর্ট পেপারে গ্রাফাইট ছড়িয়ে যাওয়ার নরম ভাব)
      val shadowWidth = (stroke.width * (grade.shadowWidthMultiplier + grade.grain * 0.35f)).coerceAtLeast(1.8f)
      drawScope.drawPath(
        path = path,
        color = stroke.color,
        alpha = (effectiveAlpha * (grade.shadowAlphaMultiplier * 0.9f + 0.08f)).coerceIn(0f, 1f),
        style = Stroke(
          width = shadowWidth,
          cap = StrokeCap.Round,
          join = StrokeJoin.Round
        ),
        blendMode = blendMode
      )

      // 2. Main Textured Graphite Body (আসল গ্রাফাইট সীসার বডি ও টেক্সচার)
      drawScope.drawPath(
        path = path,
        color = stroke.color,
        alpha = (effectiveAlpha * 0.88f).coerceIn(0f, 1f),
        style = Stroke(
          width = stroke.width.coerceAtLeast(1.0f),
          cap = StrokeCap.Round,
          join = StrokeJoin.Round
        ),
        blendMode = blendMode
      )

      // 3. Dense Sharp Core (শার্প ডার্ক গ্রাফাইট কোর - চোখের পাপড়ি, ভ্রু ও কনট্যুর)
      drawScope.drawPath(
        path = path,
        color = stroke.color,
        alpha = (effectiveAlpha * grade.coreAlpha).coerceIn(0f, 1f),
        style = Stroke(
          width = (stroke.width * 0.48f).coerceAtLeast(0.7f),
          cap = StrokeCap.Round,
          join = StrokeJoin.Round
        ),
        blendMode = blendMode
      )

      // 4. Authentic Multi-Frequency Graphite Paper Tooth Micro-Speckles (আপলোড করা ছবির মতো বাস্তব কাগজের খাঁজে গ্রাফাইট কণার নিখুঁত বুনট)
      val step = (ptCount / 26).coerceIn(1, 3)
      for (i in 0 until ptCount step step) {
        val pt = stroke.points[i].offset
        val seed = ((pt.x * 37 + pt.y * 19 + i * 23).toInt() and 0x7FFFFFFF)
        val jx = ((seed % 100) / 100f - 0.5f) * stroke.width * 0.72f
        val jy = (((seed / 100) % 100) / 100f - 0.5f) * stroke.width * 0.72f
        val r = (stroke.width * 0.14f).coerceIn(0.45f, 2.0f)

        // Micro-particle
        drawScope.drawCircle(
          color = stroke.color,
          radius = r,
          center = Offset(pt.x + jx, pt.y + jy),
          alpha = (effectiveAlpha * (0.38f + grade.grain * 0.40f)).coerceIn(0f, 1f),
          blendMode = blendMode
        )

        // Secondary tiny tooth flake for high-grade pencils (2B to 9B)
        if (grade.grain > 0.12f && (seed % 3 == 0)) {
          val jx2 = (((seed / 1000) % 100) / 100f - 0.5f) * stroke.width * 0.9f
          val jy2 = (((seed / 10000) % 100) / 100f - 0.5f) * stroke.width * 0.9f
          drawScope.drawCircle(
            color = stroke.color,
            radius = (r * 0.75f).coerceAtLeast(0.35f),
            center = Offset(pt.x + jx2, pt.y + jy2),
            alpha = (effectiveAlpha * 0.28f).coerceIn(0f, 1f),
            blendMode = blendMode
          )
        }
      }

      // 5. Tapered tip dynamics at endpoints for eyelashes and eyebrow flicks
      if (ptCount >= 3) {
        val lastPt = pts.last().offset
        drawScope.drawCircle(
          color = stroke.color,
          radius = (stroke.width * 0.28f).coerceIn(0.35f, 1.2f),
          center = lastPt,
          alpha = (effectiveAlpha * 0.85f).coerceIn(0f, 1f),
          blendMode = blendMode
        )
      }
    }
  }
}

fun drawShapeLayer(drawScope: DrawScope, layer: Layer, alpha: Float) {
  val rectSize = Size(layer.width, layer.height)
  when (layer.shapeType) {
    ShapeType.ROUNDED_RECT -> {
      drawScope.drawRoundRect(
        color = layer.shapeFill,
        size = rectSize,
        cornerRadius = CornerRadius(24f, 24f),
        alpha = alpha
      )
      drawScope.drawRoundRect(
        color = layer.shapeStroke,
        size = rectSize,
        cornerRadius = CornerRadius(24f, 24f),
        style = Stroke(width = 3f),
        alpha = alpha
      )
    }
    ShapeType.CIRCLE -> {
      drawScope.drawOval(
        color = layer.shapeFill,
        size = rectSize,
        alpha = alpha
      )
      drawScope.drawOval(
        color = layer.shapeStroke,
        size = rectSize,
        style = Stroke(width = 3f),
        alpha = alpha
      )
    }
    ShapeType.RECTANGLE, ShapeType.STAR, ShapeType.LINE -> {
      drawScope.drawRect(
        color = layer.shapeFill,
        size = rectSize,
        alpha = alpha
      )
      drawScope.drawRect(
        color = layer.shapeStroke,
        size = rectSize,
        style = Stroke(width = 3f),
        alpha = alpha
      )
    }
  }
}

fun drawTextLayer(
  drawScope: DrawScope,
  layer: Layer,
  alpha: Float,
  paperWidth: Float = layer.width,
  paperHeight: Float = layer.height,
  typefaceMap: Map<TracingFontStyle, Typeface> = emptyMap(),
  textMeasurer: TextMeasurer? = null,
  fontFamilyMap: Map<TracingFontStyle, FontFamily> = emptyMap(),
  isDarkBackground: Boolean = false
) {
  if (layer.text.isBlank()) return

  val effectiveAlpha = alpha.coerceIn(0f, 1f)
  if (effectiveAlpha <= 0.005f) return

  val resolvedColor = if (isDarkBackground && layer.textColor.luminance() < 0.35f) {
    Color.White
  } else {
    layer.textColor
  }

  val horizontalPadding = 64f
  val layoutWidth = (paperWidth - horizontalPadding * 2f).toInt().coerceAtLeast(120)
  val fontSizePx = layer.textSize.coerceIn(28f, 240f)
  val spacingMult = layer.textLineSpacing.coerceIn(1.0f, 2.5f)

  if (textMeasurer != null) {
    val fontFamily = fontFamilyMap[layer.textFontStyle] ?: FontFamily.Default
    val textAlign = if (layer.textAlignCenter) TextAlign.Center else TextAlign.Start
    // Convert px size cleanly to sp relative to DrawScope density so text matches exact canvas coordinates
    val fontSizeSp = (fontSizePx / drawScope.density / drawScope.fontScale).sp
    val lineHeightSp = ((fontSizePx * spacingMult) / drawScope.density / drawScope.fontScale).sp
    val result = textMeasurer.measure(
      text = layer.text,
      style = TextStyle(
        color = resolvedColor.copy(alpha = effectiveAlpha),
        fontFamily = fontFamily,
        fontSize = fontSizeSp,
        lineHeight = lineHeightSp,
        textAlign = textAlign
      ),
      constraints = Constraints(
        minWidth = layoutWidth,
        maxWidth = layoutWidth
      )
    )
    val drawX = horizontalPadding + layer.textOffsetX
    val drawY = ((paperHeight - result.size.height) / 2f) + layer.textOffsetY
    drawScope.drawText(
      textLayoutResult = result,
      topLeft = Offset(drawX, drawY)
    )
    return
  }

  val paint = TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
    color = resolvedColor.toArgb()
    this.alpha = (effectiveAlpha * 255).toInt().coerceIn(0, 255)
    textSize = fontSizePx
    typeface = typefaceMap[layer.textFontStyle] ?: Typeface.DEFAULT
  }
  val alignment = if (layer.textAlignCenter) {
    Layout.Alignment.ALIGN_CENTER
  } else {
    Layout.Alignment.ALIGN_NORMAL
  }
  val staticLayout = StaticLayout.Builder
    .obtain(layer.text, 0, layer.text.length, paint, layoutWidth)
    .setAlignment(alignment)
    .setLineSpacing(0f, spacingMult)
    .setIncludePad(true)
    .build()

  val drawX = horizontalPadding + layer.textOffsetX
  val drawY = ((paperHeight - staticLayout.height) / 2f) + layer.textOffsetY

  drawScope.drawIntoCanvas { canvas ->
    val native = canvas.nativeCanvas
    native.save()
    native.translate(drawX, drawY)
    staticLayout.draw(native)
    native.restore()
  }
}

enum class ImageDragMode {
  NONE,
  MOVE,
  RESIZE_CORNER,
  ROTATE
}

@Composable
fun SketchbookCanvas(
  modifier: Modifier = Modifier,
  canvasSize: CanvasSize,
  layers: List<Layer>,
  activeLayer: Layer?,
  activePencil: PencilGrade,
  brushColor: Color,
  brushSize: Float,
  onUpdateBrushSize: (Float) -> Unit,
  brushOpacity: Float,
  onUpdateBrushOpacity: (Float) -> Unit,
  isEraser: Boolean,
  canUndo: Boolean,
  canRedo: Boolean,
  onUndoClick: () -> Unit,
  onRedoClick: () -> Unit,
  onUndoLongClick: () -> Unit = {},
  onRedoLongClick: () -> Unit = {},
  isPanMode: Boolean,
  onTogglePanMode: (Boolean) -> Unit,
  isImageEditMode: Boolean,
  onExitImageEditMode: () -> Unit,
  onUpdateImageTransform: (offsetX: Float, offsetY: Float, scale: Float, rotation: Float) -> Unit,
  onOpenImageTransformDialog: () -> Unit,
  soloMode: Boolean,
  currentTime: Float,
  canvasRevision: Long = 0L,
  onStrokeCompleted: (PencilStroke) -> Unit,
  onStrokeErased: (PencilStroke) -> Unit,
  zoomScale: Float,
  panOffset: Offset,
  canvasRotation: Float,
  onTransformChange: (zoom: Float, pan: Offset, rotation: Float) -> Unit,
  onFitClick: () -> Unit = {},
  symmetryMode: com.example.model.SymmetryMode = com.example.model.SymmetryMode.OFF,
  stabilizerStrength: com.example.model.StabilizerStrength = com.example.model.StabilizerStrength.SMOOTH,
  artistGridConfig: ArtistGridConfig = ArtistGridConfig(),
  paperTexture: PaperTextureType = PaperTextureType.COLD_PRESS
) {
  val activeStrokePoints = remember { mutableStateListOf<StrokePoint>() }
  var liveStrokeStartTime by remember { mutableLongStateOf(0L) }
  val paperWidth = canvasSize.width
  val paperHeight = canvasSize.height
  val context = LocalContext.current
  val textMeasurer = rememberTextMeasurer()
  val tracingFontFamilyMap = remember {
    TracingFontStyle.values().associateWith { style ->
      try {
        FontFamily(Font(style.fontResId))
      } catch (_: Exception) {
        FontFamily.Default
      }
    }
  }
  val tracingTypefaceMap = remember(context) {
    TracingFontStyle.values().associateWith { style ->
      try {
        ResourcesCompat.getFont(context, style.fontResId) ?: Typeface.DEFAULT
      } catch (_: Exception) {
        Typeface.DEFAULT
      }
    }
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .clipToBounds()
      .background(Color(0xFF888E99)) // Studio sketchbook desk
      .pointerInput(
        activeLayer?.id,
        activePencil.code,
        brushColor,
        brushSize,
        brushOpacity,
        isEraser,
        isPanMode,
        isImageEditMode,
        zoomScale,
        panOffset,
        canvasRotation,
        paperWidth,
        paperHeight
      ) {
        awaitPointerEventScope {
          var prevDist = 0f
          var prevCentroid = Offset.Zero
          var prevAngle = 0f
          var prevSinglePos = Offset.Zero
          var prevCanvasPos = Offset.Zero
          var isMultiTouch = false
          var imageDragMode = ImageDragMode.NONE
          var strokeStartTimeMs = 0L
          var strokeStartPos = Offset.Zero
          var strokeMaxDist = 0f
          var lastRecordedPos = Offset.Zero

          while (true) {
            val event = awaitPointerEvent()
            val changes = event.changes

            if (changes.size >= 2) {
              isMultiTouch = true
              activeStrokePoints.clear()
              liveStrokeStartTime = 0L
              strokeStartTimeMs = 0L
              strokeStartPos = Offset.Zero
              strokeMaxDist = 0f
              lastRecordedPos = Offset.Zero

              val p1 = changes[0].position
              val p2 = changes[1].position
              val dx = p1.x - p2.x
              val dy = p1.y - p2.y
              val currentDist = sqrt((dx * dx + dy * dy).toDouble()).toFloat()
              val currentCentroid = Offset((p1.x + p2.x) / 2f, (p1.y + p2.y) / 2f)
              val currentAngle = (atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat()

              if (isImageEditMode && activeLayer != null && activeLayer.type == LayerType.IMAGE) {
                // Two-finger pinch: Smooth scale & rotate photo
                if (prevDist > 10f) {
                  val scaleRatio = currentDist / prevDist
                  val newScale = (activeLayer.imageScale * scaleRatio).coerceIn(0.1f, 6.0f)
                  val angleDelta = currentAngle - prevAngle

                  // Center pan
                  val panDelta = (currentCentroid - prevCentroid) / zoomScale

                  onUpdateImageTransform(
                    activeLayer.imageOffsetX + panDelta.x,
                    activeLayer.imageOffsetY + panDelta.y,
                    newScale,
                    activeLayer.imageRotation + angleDelta
                  )
                }
              } else {
                // Pinpoint focal zoom & smooth rotation for canvas
                if (prevDist > 10f && prevCentroid != Offset.Zero) {
                  val zoomRatio = currentDist / prevDist
                  val newZoom = (zoomScale * zoomRatio).coerceIn(0.10f, 15.0f)
                  val effectiveRatio = newZoom / zoomScale
                  val newPan = currentCentroid - (prevCentroid - panOffset) * effectiveRatio

                  val angleDelta = currentAngle - prevAngle
                  val newRot = canvasRotation + angleDelta

                  onTransformChange(newZoom, newPan, newRot)
                }
              }

              prevDist = currentDist
              prevCentroid = currentCentroid
              prevAngle = currentAngle

              activeStrokePoints.clear()
              changes.forEach { it.consume() }
            } else if (changes.size == 1) {
              val change = changes[0]

              if (isImageEditMode && activeLayer != null && activeLayer.type == LayerType.IMAGE && activeLayer.imageBitmap != null) {
                // Single-touch photo manipulation: Corner drag resize, Rotation stick, or Move
                val canvasPos = screenToCanvas(
                  change.position,
                  panOffset,
                  zoomScale,
                  canvasRotation,
                  paperWidth,
                  paperHeight
                )

                val bmp = activeLayer.imageBitmap!!
                val origW = if (activeLayer.imageOriginalWidth > 0f) activeLayer.imageOriginalWidth else bmp.width.toFloat()
                val origH = if (activeLayer.imageOriginalHeight > 0f) activeLayer.imageOriginalHeight else bmp.height.toFloat()
                val baseFit = (paperWidth / origW).coerceAtMost(paperHeight / origH)
                val targetW = origW * baseFit * activeLayer.imageScale
                val targetH = origH * baseFit * activeLayer.imageScale
                val centerX = paperWidth / 2f + activeLayer.imageOffsetX
                val centerY = paperHeight / 2f + activeLayer.imageOffsetY

                if (change.pressed) {
                  if (prevSinglePos == Offset.Zero) {
                    // Decide drag mode based on touch start location
                    val dx = canvasPos.x - centerX
                    val dy = canvasPos.y - centerY
                    val rad = -Math.toRadians(activeLayer.imageRotation.toDouble())
                    val unrotX = (dx * cos(rad) - dy * sin(rad)).toFloat()
                    val unrotY = (dx * sin(rad) + dy * cos(rad)).toFloat()

                    val halfW = targetW / 2f
                    val halfH = targetH / 2f
                    val tolerance = (44f / zoomScale).coerceAtLeast(30f)

                    val isNearRotationHandle = kotlin.math.abs(unrotX) <= tolerance &&
                      kotlin.math.abs(unrotY - (-halfH - 45f / zoomScale)) <= tolerance

                    val isNearCorner = (kotlin.math.abs(kotlin.math.abs(unrotX) - halfW) <= tolerance &&
                      kotlin.math.abs(kotlin.math.abs(unrotY) - halfH) <= tolerance)

                    imageDragMode = if (isNearRotationHandle) {
                      ImageDragMode.ROTATE
                    } else if (isNearCorner) {
                      ImageDragMode.RESIZE_CORNER
                    } else {
                      ImageDragMode.MOVE
                    }
                  } else {
                    when (imageDragMode) {
                      ImageDragMode.RESIZE_CORNER -> {
                        // Smooth corner drag resizing!
                        val distFromCenter = sqrt(((canvasPos.x - centerX) * (canvasPos.x - centerX) + (canvasPos.y - centerY) * (canvasPos.y - centerY)).toDouble()).toFloat()
                        val baseHalfDiag = sqrt(((origW * baseFit / 2f) * (origW * baseFit / 2f) + (origH * baseFit / 2f) * (origH * baseFit / 2f)).toDouble()).toFloat()
                        if (baseHalfDiag > 1f) {
                          val newScale = (distFromCenter / baseHalfDiag).coerceIn(0.1f, 6.0f)
                          onUpdateImageTransform(activeLayer.imageOffsetX, activeLayer.imageOffsetY, newScale, activeLayer.imageRotation)
                        }
                      }
                      ImageDragMode.ROTATE -> {
                        // Smooth rotation handle dragging
                        val angleRad = atan2((canvasPos.y - centerY).toDouble(), (canvasPos.x - centerX).toDouble())
                        val deg = (angleRad * 180.0 / PI).toFloat() + 90f
                        onUpdateImageTransform(activeLayer.imageOffsetX, activeLayer.imageOffsetY, activeLayer.imageScale, deg)
                      }
                      ImageDragMode.MOVE -> {
                        // Smooth translation in canvas coordinates
                        val deltaX = canvasPos.x - prevCanvasPos.x
                        val deltaY = canvasPos.y - prevCanvasPos.y
                        onUpdateImageTransform(
                          activeLayer.imageOffsetX + deltaX,
                          activeLayer.imageOffsetY + deltaY,
                          activeLayer.imageScale,
                          activeLayer.imageRotation
                        )
                      }
                      ImageDragMode.NONE -> {}
                    }
                  }
                  prevSinglePos = change.position
                  prevCanvasPos = canvasPos
                } else {
                  prevSinglePos = Offset.Zero
                  prevCanvasPos = Offset.Zero
                  imageDragMode = ImageDragMode.NONE
                }
                change.consume()
              } else if (isPanMode) {
                // Pan Canvas Mode
                if (change.pressed) {
                  if (prevSinglePos != Offset.Zero) {
                    val delta = change.position - prevSinglePos
                    onTransformChange(zoomScale, panOffset + delta, canvasRotation)
                  }
                  prevSinglePos = change.position
                } else {
                  prevSinglePos = Offset.Zero
                }
                change.consume()
              } else if (!isMultiTouch && activeLayer != null && !activeLayer.locked && activeLayer.visible) {
                // Drawing / Erasing Mode with 100% accurate coordinate alignment
                val canvasPos = screenToCanvas(
                  change.position,
                  panOffset,
                  zoomScale,
                  canvasRotation,
                  paperWidth,
                  paperHeight
                )

                if (isEraser) {
                  if (change.pressed) {
                    eraseStrokesUnderPoint(
                      layer = activeLayer,
                      point = canvasPos,
                      eraserRadius = (brushSize * 2.2f).coerceAtLeast(10f),
                      onStrokeErased = onStrokeErased
                    )
                  }
                  change.consume()
                } else {
                  val isStylus = change.type == PointerType.Stylus
                  val pressure = if (isStylus) {
                    change.pressure.coerceIn(0.1f, 1.0f)
                  } else {
                    0.5f
                  }

                  if (change.pressed) {
                    if (activeStrokePoints.isEmpty()) {
                      strokeStartTimeMs = System.currentTimeMillis()
                      liveStrokeStartTime = strokeStartTimeMs
                      strokeStartPos = canvasPos
                      strokeMaxDist = 0f
                      lastRecordedPos = canvasPos
                      activeStrokePoints.add(StrokePoint(canvasPos, pressure, strokeStartTimeMs))
                    } else {
                      val dx = canvasPos.x - lastRecordedPos.x
                      val dy = canvasPos.y - lastRecordedPos.y
                      val distFromLast = kotlin.math.hypot(dx, dy)
                      val distFromStart = kotlin.math.hypot(canvasPos.x - strokeStartPos.x, canvasPos.y - strokeStartPos.y)
                      if (distFromStart > strokeMaxDist) {
                        strokeMaxDist = distFromStart
                      }

                      // Professional Streamline Stabilizer algorithm: eliminates hand & stylus jitter
                      val minThresh = when (stabilizerStrength) {
                        com.example.model.StabilizerStrength.OFF -> 1.5f
                        com.example.model.StabilizerStrength.LIGHT -> 2.0f
                        com.example.model.StabilizerStrength.SMOOTH -> 2.6f
                        com.example.model.StabilizerStrength.STREAMLINE -> 3.2f
                      }
                      if (distFromLast >= minThresh) {
                        val w = stabilizerStrength.weight // 0.0f, 0.35f, 0.65f, 0.85f
                        val smoothX = if (w > 0.05f) lastRecordedPos.x * w + canvasPos.x * (1f - w) else (lastRecordedPos.x * 0.20f + canvasPos.x * 0.80f)
                        val smoothY = if (w > 0.05f) lastRecordedPos.y * w + canvasPos.y * (1f - w) else (lastRecordedPos.y * 0.20f + canvasPos.y * 0.80f)
                        val smoothedPos = Offset(smoothX, smoothY)
                        activeStrokePoints.add(StrokePoint(smoothedPos, pressure, System.currentTimeMillis()))
                        lastRecordedPos = smoothedPos
                      }
                    }
                    change.consume()
                  } else {
                    // Finger lifted: evaluate if this was an accidental contact or a deliberate stroke
                    val durationMs = if (strokeStartTimeMs > 0L) System.currentTimeMillis() - strokeStartTimeMs else 0L

                    // অনাকাঙ্ক্ষিত ফোটা ও ছোট ছোট ডট পড়া সম্পূর্ণ বন্ধ করার ইন্টেলিজেন্ট ফিল্টার:
                    // ১. সাধারণ আঙুলের ক্ষণিক স্পর্শ (< 300ms) যাতে কোনো দাগ/ফোটা না পড়ে
                    // ২. ইচ্ছাকৃত ডট আঁকতে চাইলে আঙুল ধরে রাখতে হবে (>= 320ms) অথবা স্টাইলাস ব্যবহার করতে হবে
                    val isAccidentalTap = if (isStylus) {
                      activeStrokePoints.isEmpty()
                    } else {
                      (strokeMaxDist < 7.5f && durationMs < 300L) ||
                      (activeStrokePoints.size <= 2 && strokeMaxDist < 4.5f && durationMs < 450L) ||
                      (strokeMaxDist < 2.5f && durationMs < 600L)
                    }

                    if (!isAccidentalTap && activeStrokePoints.isNotEmpty()) {
                      val newStroke = PencilStroke(
                        points = activeStrokePoints.toList(),
                        color = brushColor,
                        width = brushSize * (activePencil.baseWidth / 4.0f),
                        opacity = brushOpacity * activePencil.baseOpacity,
                        pencilGrade = activePencil.code,
                        isEraser = false,
                        startTimeMs = strokeStartTimeMs
                      )
                      onStrokeCompleted(newStroke)

                      // Automatic Symmetrical Mirrored Strokes!
                      if (symmetryMode != com.example.model.SymmetryMode.OFF) {
                        val symmetricSets = com.example.model.SymmetryCalculator.computeSymmetricSets(
                          activeStrokePoints.toList(),
                          symmetryMode,
                          paperWidth,
                          paperHeight
                        )
                        for (symPts in symmetricSets) {
                          val symStroke = newStroke.copy(
                            id = java.util.UUID.randomUUID().toString(),
                            points = symPts
                          )
                          onStrokeCompleted(symStroke)
                        }
                      }
                    }
                    activeStrokePoints.clear()
                    liveStrokeStartTime = 0L
                    strokeStartTimeMs = 0L
                    strokeStartPos = Offset.Zero
                    strokeMaxDist = 0f
                    lastRecordedPos = Offset.Zero
                    change.consume()
                  }
                }
              }

              if (!change.pressed) {
                isMultiTouch = false
                prevDist = 0f
                prevCentroid = Offset.Zero
                prevSinglePos = Offset.Zero
                prevCanvasPos = Offset.Zero
                imageDragMode = ImageDragMode.NONE
                strokeStartTimeMs = 0L
                strokeStartPos = Offset.Zero
                strokeMaxDist = 0f
                lastRecordedPos = Offset.Zero
              }
            } else {
              isMultiTouch = false
              prevDist = 0f
              prevCentroid = Offset.Zero
              prevSinglePos = Offset.Zero
              prevCanvasPos = Offset.Zero
              imageDragMode = ImageDragMode.NONE
            }
          }
        }
      }
  ) {
    // 1. Canvas Paper Drawing Area
    Canvas(modifier = Modifier.fillMaxSize().clipToBounds()) {
      // Observe revision counter so any undo/redo/stroke change invalidates canvas immediately
      val _revisionInvalidator = canvasRevision

      translate(panOffset.x, panOffset.y) {
        scale(zoomScale, pivot = Offset.Zero) {
          rotate(canvasRotation, pivot = Offset(paperWidth / 2f, paperHeight / 2f)) {
            // Paper Drop Shadow
            drawRoundRect(
              color = Color(0x33000000),
              topLeft = Offset(8f, 16f),
              size = Size(paperWidth, paperHeight),
              cornerRadius = CornerRadius(8f, 8f)
            )

            // Paper Base Color (রঙ)
            val bgLayer = layers.find { it.type == LayerType.BACKGROUND }
            val paperColor = bgLayer?.backgroundColor ?: Color.White
            drawRect(
              color = paperColor,
              topLeft = Offset(0f, 0f),
              size = Size(paperWidth, paperHeight)
            )

            // =========================================================
            // TEXTURED CANVAS PAPER BACKGROUND (Cold-Press & Charcoal)
            // =========================================================
            val effectivePaperTexture = bgLayer?.paperTexture ?: paperTexture
            when (effectivePaperTexture) {
              PaperTextureType.COLD_PRESS -> {
                // Cold-press Watercolour Paper with organic tooth fibers and valleys
                val step = 16f
                val countX = (paperWidth / step).toInt().coerceAtMost(90)
                val countY = (paperHeight / step).toInt().coerceAtMost(140)
                for (gx in 0 until countX) {
                  for (gy in 0 until countY) {
                    val hash = (gx * 31337 + gy * 7919 + 17)
                    val ox = (hash % 11 - 5) * 1.2f
                    val oy = ((hash / 11) % 11 - 5) * 1.2f
                    val px = gx * step + ox
                    val py = gy * step + oy

                    // Dark tooth indentation
                    val toothDepth = (hash % 5)
                    if (toothDepth > 1) {
                      val alpha = (0.04f + (toothDepth * 0.015f)).coerceIn(0.02f, 0.12f)
                      drawCircle(
                        color = Color.Black.copy(alpha = alpha),
                        radius = (1.2f + (hash % 3) * 0.4f),
                        center = Offset(px, py)
                      )
                    } else if (toothDepth == 1) {
                      // Crisp paper fiber crest highlight
                      drawCircle(
                        color = Color.White.copy(alpha = 0.14f),
                        radius = 1.0f,
                        center = Offset(px + 1.2f, py + 1.2f)
                      )
                    }

                    // Occasional watercolor paper pulp fiber streak
                    if (hash % 19 == 0) {
                      val fiberLen = 4f + (hash % 5) * 1.5f
                      drawLine(
                        color = Color(0x18000000),
                        start = Offset(px, py),
                        end = Offset(px + fiberLen, py + (hash % 3 - 1) * 2f),
                        strokeWidth = 0.9f
                      )
                    }
                  }
                }
              }

              PaperTextureType.ROUGH_CHARCOAL -> {
                // Rough Charcoal Sheet: Heavy textured tooth with dense micro-pits
                val step = 13f
                val countX = (paperWidth / step).toInt().coerceAtMost(100)
                val countY = (paperHeight / step).toInt().coerceAtMost(160)
                for (gx in 0 until countX) {
                  for (gy in 0 until countY) {
                    val hash = (gx * 65537 + gy * 1301081 + 31)
                    val px = gx * step + (hash % 9 - 4) * 1.4f
                    val py = gy * step + ((hash / 9) % 9 - 4) * 1.4f
                    val pitType = (hash % 6)
                    if (pitType in 1..3) {
                      // Deep charcoal bite pit
                      drawCircle(
                        color = Color(0x18000000),
                        radius = (0.9f + (hash % 4) * 0.45f),
                        center = Offset(px, py)
                      )
                    } else if (pitType == 4) {
                      // Elevated tooth grain ridge
                      drawCircle(
                        color = Color.White.copy(alpha = 0.16f),
                        radius = 1.1f,
                        center = Offset(px + 0.8f, py + 0.8f)
                      )
                    }
                    if (hash % 13 == 0) {
                      // Cross tooth texture
                      drawLine(
                        color = Color(0x10000000),
                        start = Offset(px - 2.5f, py),
                        end = Offset(px + 2.5f, py),
                        strokeWidth = 0.8f
                      )
                    }
                  }
                }
              }

              PaperTextureType.VINTAGE_KRAFT -> {
                // Vintage Kraft Paper: Organic wood pulp flecks and antique streaks
                val step = 18f
                val countX = (paperWidth / step).toInt().coerceAtMost(80)
                val countY = (paperHeight / step).toInt().coerceAtMost(120)
                for (gx in 0 until countX) {
                  for (gy in 0 until countY) {
                    val hash = (gx * 48271 + gy * 99991 + 101)
                    val px = gx * step + (hash % 13 - 6) * 1.3f
                    val py = gy * step + ((hash / 13) % 13 - 6) * 1.3f
                    if (hash % 7 == 0) {
                      // Wood pulp fiber
                      val angle = (hash % 8) * 45f
                      val length = 5f + (hash % 7) * 2f
                      val rad = Math.toRadians(angle.toDouble())
                      val dx = (Math.cos(rad) * length).toFloat()
                      val dy = (Math.sin(rad) * length).toFloat()
                      drawLine(
                        color = Color(0x205C4033),
                        start = Offset(px, py),
                        end = Offset(px + dx, py + dy),
                        strokeWidth = 1.0f
                      )
                    } else if (hash % 9 == 0) {
                      drawCircle(
                        color = Color(0x153E2723),
                        radius = 1.2f,
                        center = Offset(px, py)
                      )
                    }
                  }
                }
              }

              PaperTextureType.CANVAS_GRAIN -> {
                // Linen Canvas Board: Cross-woven warp & weft weave threads
                val weaveStep = 10f
                val countX = (paperWidth / weaveStep).toInt().coerceAtMost(120)
                val countY = (paperHeight / weaveStep).toInt().coerceAtMost(200)
                for (gx in 0 until countX) {
                  val x = gx * weaveStep
                  val threadAlpha = if (gx % 2 == 0) 0.05f else 0.025f
                  drawLine(
                    color = Color.Black.copy(alpha = threadAlpha),
                    start = Offset(x, 0f),
                    end = Offset(x, paperHeight),
                    strokeWidth = 1.2f
                  )
                }
                for (gy in 0 until countY) {
                  val y = gy * weaveStep
                  val threadAlpha = if (gy % 2 == 0) 0.05f else 0.025f
                  drawLine(
                    color = Color.Black.copy(alpha = threadAlpha),
                    start = Offset(0f, y),
                    end = Offset(paperWidth, y),
                    strokeWidth = 1.2f
                  )
                }
              }

              PaperTextureType.SMOOTH -> {
                // Smooth Fine Art Paper: Ultra-subtle satin tooth
                val step = 32f
                val countX = (paperWidth / step).toInt().coerceAtMost(50)
                val countY = (paperHeight / step).toInt().coerceAtMost(70)
                for (gx in 0 until countX) {
                  for (gy in 0 until countY) {
                    val hash = (gx * 17 + gy * 31)
                    if (hash % 5 == 0) {
                      val px = gx * step + (hash % 7 - 3) * 1.5f
                      val py = gy * step + ((hash / 7) % 7 - 3) * 1.5f
                      drawCircle(
                        color = Color(0x06000000),
                        radius = 0.8f,
                        center = Offset(px, py)
                      )
                    }
                  }
                }
              }
            }

            // Paper Background Image (যদি ব্যাকগ্রাউন্ড ছবি নির্বাচন করা থাকে)
            bgLayer?.backgroundImageBitmap?.let { bgBmp ->
              drawImage(
                image = bgBmp,
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(paperWidth.toInt(), paperHeight.toInt())
              )
            }

            // Paper Border Outline
            drawRect(
              color = Color(0xFFD1D5DB),
              topLeft = Offset(0f, 0f),
              size = Size(paperWidth, paperHeight),
              style = Stroke(width = 1.5f)
            )

            // Dynamic Symmetry Guidelines
            when (symmetryMode) {
              com.example.model.SymmetryMode.VERTICAL -> {
                val midX = paperWidth / 2f
                drawLine(
                  color = Color(0x990284C7),
                  start = Offset(midX, 0f),
                  end = Offset(midX, paperHeight),
                  strokeWidth = 1.8f / zoomScale,
                  pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(12f / zoomScale, 8f / zoomScale))
                )
                drawCircle(color = Color(0xFF0284C7), radius = 4.5f / zoomScale, center = Offset(midX, paperHeight / 2f))
              }
              com.example.model.SymmetryMode.HORIZONTAL -> {
                val midY = paperHeight / 2f
                drawLine(
                  color = Color(0x990284C7),
                  start = Offset(0f, midY),
                  end = Offset(paperWidth, midY),
                  strokeWidth = 1.8f / zoomScale,
                  pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(12f / zoomScale, 8f / zoomScale))
                )
                drawCircle(color = Color(0xFF0284C7), radius = 4.5f / zoomScale, center = Offset(paperWidth / 2f, midY))
              }
              com.example.model.SymmetryMode.QUAD -> {
                val midX = paperWidth / 2f
                val midY = paperHeight / 2f
                drawLine(
                  color = Color(0x990284C7),
                  start = Offset(midX, 0f),
                  end = Offset(midX, paperHeight),
                  strokeWidth = 1.8f / zoomScale,
                  pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(12f / zoomScale, 8f / zoomScale))
                )
                drawLine(
                  color = Color(0x990284C7),
                  start = Offset(0f, midY),
                  end = Offset(paperWidth, midY),
                  strokeWidth = 1.8f / zoomScale,
                  pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(12f / zoomScale, 8f / zoomScale))
                )
                drawCircle(color = Color(0xFF0284C7), radius = 5f / zoomScale, center = Offset(midX, midY))
              }
              com.example.model.SymmetryMode.RADIAL_8 -> {
                val midX = paperWidth / 2f
                val midY = paperHeight / 2f
                for (angleDeg in listOf(0f, 45f, 90f, 135f)) {
                  rotate(angleDeg, Offset(midX, midY)) {
                    drawLine(
                      color = Color(0x887C3AED),
                      start = Offset(midX, -paperHeight),
                      end = Offset(midX, paperHeight * 2f),
                      strokeWidth = 1.4f / zoomScale,
                      pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f / zoomScale, 8f / zoomScale))
                    )
                  }
                }
                drawCircle(
                  color = Color(0x887C3AED),
                  radius = (paperWidth * 0.16f).coerceAtLeast(30f),
                  center = Offset(midX, midY),
                  style = Stroke(width = 1.2f / zoomScale, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f / zoomScale, 6f / zoomScale)))
                )
                drawCircle(color = Color(0xFF7C3AED), radius = 5f / zoomScale, center = Offset(midX, midY))
              }
              com.example.model.SymmetryMode.OFF -> {}
            }

            // Canvas Bounds Clipping: Drawings and images outside canvas are cleanly clipped
            val isDarkPaper = paperColor.luminance() < 0.35f
            clipRect(left = 0f, top = 0f, right = paperWidth, bottom = paperHeight) {
              if (soloMode && activeLayer != null) {
                // Keep visible tracing text guides visible even in Solo Mode so user can still trace!
                layers.reversed().filter { it.visible && it.type == LayerType.TEXT && it.isTracingGuide && it.id != activeLayer.id }.forEach { guideLayer ->
                  drawSingleLayerIsolated(this, guideLayer, currentTime, paperWidth, paperHeight, tracingTypefaceMap, textMeasurer, tracingFontFamilyMap, isDarkPaper)
                }
                drawSingleLayerIsolated(this, activeLayer, currentTime, paperWidth, paperHeight, tracingTypefaceMap, textMeasurer, tracingFontFamilyMap, isDarkPaper)
              } else {
                for (layer in layers.reversed()) {
                  if (!layer.visible) continue
                  drawSingleLayerIsolated(this, layer, currentTime, paperWidth, paperHeight, tracingTypefaceMap, textMeasurer, tracingFontFamilyMap, isDarkPaper)
                }
              }

              // Live drawing stroke (same transform space!)
              if (activeStrokePoints.isNotEmpty() && activeLayer != null && !isEraser) {
                val liveDuration = if (liveStrokeStartTime > 0L) System.currentTimeMillis() - liveStrokeStartTime else 0L
                val shouldRenderLive = activeStrokePoints.size >= 2 || liveDuration >= 280L
                if (shouldRenderLive) {
                  val liveStroke = PencilStroke(
                    points = activeStrokePoints.toList(),
                    color = brushColor,
                    width = brushSize * (activePencil.baseWidth / 4.0f),
                    opacity = brushOpacity * activePencil.baseOpacity,
                    pencilGrade = activePencil.code,
                    isEraser = false
                  )
                  val liveBlend = if (activeLayer.isAlphaLocked && activeLayer.strokes.isNotEmpty()) androidx.compose.ui.graphics.BlendMode.SrcAtop else androidx.compose.ui.graphics.BlendMode.SrcOver
                  drawSharpPencilStroke(this, liveStroke, activeLayer.opacity, blendMode = liveBlend)

                  // Live Symmetrical Mirror Rendering!
                  if (symmetryMode != com.example.model.SymmetryMode.OFF) {
                    val symmetricSets = com.example.model.SymmetryCalculator.computeSymmetricSets(
                      activeStrokePoints.toList(),
                      symmetryMode,
                      paperWidth,
                      paperHeight
                    )
                    for (symPts in symmetricSets) {
                      val symStroke = liveStroke.copy(points = symPts)
                      drawSharpPencilStroke(this, symStroke, activeLayer.opacity, blendMode = liveBlend)
                    }
                  }
                }
              }
            }

            // Visual Bounding Box with Corner Drag Handles and Rotation Stick
            if (isImageEditMode && activeLayer != null && activeLayer.type == LayerType.IMAGE && activeLayer.imageBitmap != null) {
              val bmp = activeLayer.imageBitmap!!
              val origW = if (activeLayer.imageOriginalWidth > 0f) activeLayer.imageOriginalWidth else bmp.width.toFloat()
              val origH = if (activeLayer.imageOriginalHeight > 0f) activeLayer.imageOriginalHeight else bmp.height.toFloat()
              val baseFit = (paperWidth / origW).coerceAtMost(paperHeight / origH)
              val targetW = origW * baseFit * activeLayer.imageScale
              val targetH = origH * baseFit * activeLayer.imageScale
              val centerX = paperWidth / 2f + activeLayer.imageOffsetX
              val centerY = paperHeight / 2f + activeLayer.imageOffsetY

              rotate(activeLayer.imageRotation, Offset(centerX, centerY)) {
                // Bounding rect
                drawRect(
                  color = Color(0xFF007ACC),
                  topLeft = Offset(centerX - targetW / 2f, centerY - targetH / 2f),
                  size = Size(targetW, targetH),
                  style = Stroke(width = 2.5f / zoomScale)
                )

                // Rotation Stick & Handle at top
                val rotStickY = centerY - targetH / 2f - 40f / zoomScale
                drawLine(
                  color = Color(0xFF007ACC),
                  start = Offset(centerX, centerY - targetH / 2f),
                  end = Offset(centerX, rotStickY),
                  strokeWidth = 2f / zoomScale
                )
                drawCircle(color = Color(0xFF007ACC), radius = 10f / zoomScale, center = Offset(centerX, rotStickY))
                drawCircle(color = Color.White, radius = 6f / zoomScale, center = Offset(centerX, rotStickY))

                // 4 Interactive Corner Handles
                val corners = listOf(
                  Offset(centerX - targetW / 2f, centerY - targetH / 2f),
                  Offset(centerX + targetW / 2f, centerY - targetH / 2f),
                  Offset(centerX - targetW / 2f, centerY + targetH / 2f),
                  Offset(centerX + targetW / 2f, centerY + targetH / 2f)
                )
                corners.forEach { corner ->
                  drawCircle(color = Color(0xFF007ACC), radius = 10f / zoomScale, center = corner)
                  drawCircle(color = Color.White, radius = 7f / zoomScale, center = corner)
                  drawCircle(color = Color(0xFF007ACC), radius = 3.5f / zoomScale, center = corner)
                }

                // Center crosshair
                drawLine(
                  color = Color(0x88007ACC),
                  start = Offset(centerX - 10f / zoomScale, centerY),
                  end = Offset(centerX + 10f / zoomScale, centerY),
                  strokeWidth = 1.5f / zoomScale
                )
                drawLine(
                  color = Color(0x88007ACC),
                  start = Offset(centerX, centerY - 10f / zoomScale),
                  end = Offset(centerX, centerY + 10f / zoomScale),
                  strokeWidth = 1.5f / zoomScale
                )
              }
            }

            // -------------------------------------------------------------
            // WRITING & CALLIGRAPHY GRIDS + PORTRAIT PROPORTION GRIDS
            // Drawn OUTSIDE isImageEditMode so always visible when enabled!
            // (NEVER rendered into exported PNG or MP4 video!)
            // -------------------------------------------------------------
            if (artistGridConfig.type != ProportionGridType.OFF) {
              clipRect(left = 0f, top = 0f, right = paperWidth, bottom = paperHeight) {
                val safeZoom = zoomScale.coerceAtLeast(0.15f)
                val gridAlpha = artistGridConfig.opacity.coerceIn(0.10f, 0.95f)
                val gridStrokeColor = artistGridConfig.color.copy(alpha = gridAlpha)
                val gridLineWidth = (2.1f / safeZoom).coerceAtLeast(1.8f)
                val majorLineWidth = (2.8f / safeZoom).coerceAtLeast(2.4f)
                val minorLineWidth = (1.6f / safeZoom).coerceAtLeast(1.4f)
                val pathEffect = when (artistGridConfig.lineStyle) {
                  GridLineStyle.DOTTED -> PathEffect.dashPathEffect(floatArrayOf(4f / safeZoom, 7f / safeZoom))
                  GridLineStyle.DASHED -> PathEffect.dashPathEffect(floatArrayOf(14f / safeZoom, 9f / safeZoom))
                  GridLineStyle.SOLID -> null
                }
                val fineDash = PathEffect.dashPathEffect(floatArrayOf(9f / safeZoom, 8f / safeZoom))
                val marginColor = Color(0xFFE11D48).copy(alpha = (gridAlpha * 1.15f).coerceAtMost(0.92f))

                when (artistGridConfig.type) {
                  ProportionGridType.RULED_WIDE, ProportionGridType.RULED_FINE -> {
                    val baseRows = artistGridConfig.type.divisionsY.coerceAtLeast(4)
                    val rowHeight = (paperHeight / (baseRows + 1f)) * artistGridConfig.lineSpacingScale.coerceIn(0.65f, 1.65f)
                    val startY = rowHeight
                    var y = startY
                    while (y < paperHeight - 16f) {
                      drawLine(
                        color = gridStrokeColor,
                        start = Offset(0f, y),
                        end = Offset(paperWidth, y),
                        strokeWidth = gridLineWidth,
                        pathEffect = pathEffect
                      )
                      y += rowHeight
                    }
                    if (artistGridConfig.showMarginLine) {
                      val marginX = (paperWidth * 0.105f).coerceIn(54f, 120f)
                      drawLine(
                        color = marginColor,
                        start = Offset(marginX, 0f),
                        end = Offset(marginX, paperHeight),
                        strokeWidth = majorLineWidth
                      )
                    }
                  }

                  ProportionGridType.BANGLA_MATRA -> {
                    // Repeating Bangla handwriting band:
                    // 1. Top Matra line (stronger), 2. Mid body guide (dashed), 3. Bottom baseline/kar line
                    val bandHeight = (paperHeight / 7.5f) * artistGridConfig.lineSpacingScale.coerceIn(0.65f, 1.65f)
                    val bodyHeight = bandHeight * 0.44f
                    val lowerHeight = bandHeight * 0.68f
                    var yTop = bandHeight * 0.45f
                    while (yTop + lowerHeight < paperHeight - 12f) {
                      // Top Matra Line (মাত্রা রেখা)
                      drawLine(
                        color = gridStrokeColor.copy(alpha = (gridAlpha * 1.15f).coerceAtMost(0.95f)),
                        start = Offset(0f, yTop),
                        end = Offset(paperWidth, yTop),
                        strokeWidth = majorLineWidth,
                        pathEffect = pathEffect
                      )
                      // Main character body base line
                      drawLine(
                        color = gridStrokeColor.copy(alpha = (gridAlpha * 0.88f).coerceAtMost(0.90f)),
                        start = Offset(0f, yTop + bodyHeight),
                        end = Offset(paperWidth, yTop + bodyHeight),
                        strokeWidth = minorLineWidth,
                        pathEffect = fineDash
                      )
                      // Bottom kar/fala (ু-কার / ৃ-কার / হসন্ত) line
                      drawLine(
                        color = gridStrokeColor.copy(alpha = (gridAlpha * 0.65f).coerceAtMost(0.80f)),
                        start = Offset(0f, yTop + lowerHeight),
                        end = Offset(paperWidth, yTop + lowerHeight),
                        strokeWidth = minorLineWidth,
                        pathEffect = fineDash
                      )
                      yTop += bandHeight
                    }
                    if (artistGridConfig.showMarginLine) {
                      val marginX = (paperWidth * 0.095f).coerceIn(54f, 110f)
                      drawLine(
                        color = marginColor,
                        start = Offset(marginX, 0f),
                        end = Offset(marginX, paperHeight),
                        strokeWidth = majorLineWidth
                      )
                    }
                  }

                  ProportionGridType.ENGLISH_FOUR_LINE -> {
                    // Classic 4-line English handwriting / calligraphy guide:
                    // Ascender, x-height (dashed), Baseline (stronger red), Descender
                    val bandHeight = (paperHeight / 6.5f) * artistGridConfig.lineSpacingScale.coerceIn(0.65f, 1.65f)
                    val xHeightOff = bandHeight * 0.24f
                    val baseOff = bandHeight * 0.50f
                    val descOff = bandHeight * 0.72f
                    var yTop = bandHeight * 0.35f
                    while (yTop + descOff < paperHeight - 12f) {
                      // Ascender line (top)
                      drawLine(
                        color = gridStrokeColor.copy(alpha = (gridAlpha * 0.68f).coerceAtMost(0.85f)),
                        start = Offset(0f, yTop),
                        end = Offset(paperWidth, yTop),
                        strokeWidth = minorLineWidth,
                        pathEffect = pathEffect
                      )
                      // x-height guide (dashed midline)
                      drawLine(
                        color = gridStrokeColor.copy(alpha = (gridAlpha * 0.85f).coerceAtMost(0.90f)),
                        start = Offset(0f, yTop + xHeightOff),
                        end = Offset(paperWidth, yTop + xHeightOff),
                        strokeWidth = minorLineWidth,
                        pathEffect = fineDash
                      )
                      // Baseline (bold anchor line)
                      drawLine(
                        color = Color(0xFFDC2626).copy(alpha = (gridAlpha * 1.05f).coerceAtMost(0.92f)),
                        start = Offset(0f, yTop + baseOff),
                        end = Offset(paperWidth, yTop + baseOff),
                        strokeWidth = majorLineWidth
                      )
                      // Descender line (bottom)
                      drawLine(
                        color = gridStrokeColor.copy(alpha = (gridAlpha * 0.68f).coerceAtMost(0.85f)),
                        start = Offset(0f, yTop + descOff),
                        end = Offset(paperWidth, yTop + descOff),
                        strokeWidth = minorLineWidth,
                        pathEffect = pathEffect
                      )
                      yTop += bandHeight
                    }
                    if (artistGridConfig.showMarginLine) {
                      val marginX = (paperWidth * 0.095f).coerceIn(54f, 110f)
                      drawLine(
                        color = marginColor,
                        start = Offset(marginX, 0f),
                        end = Offset(marginX, paperHeight),
                        strokeWidth = majorLineWidth
                      )
                    }
                  }

                  ProportionGridType.CALLIGRAPHY_SLANT -> {
                    // Horizontal x-height + baseline guides + 55-degree diagonal slant lines
                    val bandHeight = (paperHeight / 7.0f) * artistGridConfig.lineSpacingScale.coerceIn(0.65f, 1.65f)
                    val xOff = bandHeight * 0.25f
                    val baseOff = bandHeight * 0.56f
                    var yTop = bandHeight * 0.40f
                    while (yTop + baseOff < paperHeight - 12f) {
                      drawLine(
                        color = gridStrokeColor.copy(alpha = (gridAlpha * 0.80f).coerceAtMost(0.88f)),
                        start = Offset(0f, yTop + xOff),
                        end = Offset(paperWidth, yTop + xOff),
                        strokeWidth = minorLineWidth,
                        pathEffect = fineDash
                      )
                      drawLine(
                        color = gridStrokeColor.copy(alpha = (gridAlpha * 1.12f).coerceAtMost(0.95f)),
                        start = Offset(0f, yTop + baseOff),
                        end = Offset(paperWidth, yTop + baseOff),
                        strokeWidth = majorLineWidth
                      )
                      yTop += bandHeight
                    }
                    // 55-degree slant guides across the sheet
                    val dx = paperHeight / tan(55.0 * PI / 180.0).toFloat()
                    val slantStep = (paperWidth / 9f).coerceIn(80f, 140f)
                    var startX = -dx
                    while (startX < paperWidth + dx) {
                      drawLine(
                        color = gridStrokeColor.copy(alpha = (gridAlpha * 0.55f).coerceAtMost(0.75f)),
                        start = Offset(startX, paperHeight),
                        end = Offset(startX + dx, 0f),
                        strokeWidth = minorLineWidth
                      )
                      startX += slantStep
                    }
                  }

                  ProportionGridType.DIAGONAL -> {
                    // Diagonal cross guides from corners & midpoint cross
                    drawLine(
                      color = gridStrokeColor,
                      start = Offset(0f, 0f),
                      end = Offset(paperWidth, paperHeight),
                      strokeWidth = gridLineWidth,
                      pathEffect = pathEffect
                    )
                    drawLine(
                      color = gridStrokeColor,
                      start = Offset(0f, paperHeight),
                      end = Offset(paperWidth, 0f),
                      strokeWidth = gridLineWidth,
                      pathEffect = pathEffect
                    )
                    drawLine(
                      color = gridStrokeColor,
                      start = Offset(paperWidth / 2f, 0f),
                      end = Offset(paperWidth / 2f, paperHeight),
                      strokeWidth = gridLineWidth,
                      pathEffect = pathEffect
                    )
                    drawLine(
                      color = gridStrokeColor,
                      start = Offset(0f, paperHeight / 2f),
                      end = Offset(paperWidth, paperHeight / 2f),
                      strokeWidth = gridLineWidth,
                      pathEffect = pathEffect
                    )
                  }

                  else -> {
                    val divX = artistGridConfig.type.divisionsX.coerceAtLeast(1)
                    val divY = artistGridConfig.type.divisionsY.coerceAtLeast(1)
                    val cellW = paperWidth / divX
                    val cellH = paperHeight / divY

                    for (i in 1 until divX) {
                      val x = i * cellW
                      drawLine(
                        color = gridStrokeColor,
                        start = Offset(x, 0f),
                        end = Offset(x, paperHeight),
                        strokeWidth = gridLineWidth,
                        pathEffect = pathEffect
                      )
                    }
                    for (j in 1 until divY) {
                      val y = j * cellH
                      drawLine(
                        color = gridStrokeColor,
                        start = Offset(0f, y),
                        end = Offset(paperWidth, y),
                        strokeWidth = gridLineWidth,
                        pathEffect = pathEffect
                      )
                    }

                    val crossLen = 8f / safeZoom
                    for (i in 1 until divX) {
                      for (j in 1 until divY) {
                        val ix = i * cellW
                        val iy = j * cellH
                        drawLine(
                          color = gridStrokeColor.copy(alpha = (gridAlpha * 1.3f).coerceAtMost(1f)),
                          start = Offset(ix - crossLen, iy),
                          end = Offset(ix + crossLen, iy),
                          strokeWidth = majorLineWidth
                        )
                        drawLine(
                          color = gridStrokeColor.copy(alpha = (gridAlpha * 1.3f).coerceAtMost(1f)),
                          start = Offset(ix, iy - crossLen),
                          end = Offset(ix, iy + crossLen),
                          strokeWidth = majorLineWidth
                        )
                      }
                    }

                    if (artistGridConfig.showCoordinates) {
                      for (i in 0 until divX) {
                        val cx = i * cellW + cellW / 2f
                        drawCircle(
                          color = gridStrokeColor.copy(alpha = (gridAlpha * 0.85f).coerceAtMost(1f)),
                          radius = 3.5f / safeZoom,
                          center = Offset(cx, 12f / safeZoom)
                        )
                      }
                      for (j in 0 until divY) {
                        val cy = j * cellH + cellH / 2f
                        drawCircle(
                          color = gridStrokeColor.copy(alpha = (gridAlpha * 0.85f).coerceAtMost(1f)),
                          radius = 3.5f / safeZoom,
                          center = Offset(12f / safeZoom, cy)
                        )
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    }

    // 2. Persistent Floating Quick Undo / Redo / History on Canvas
    Row(
      modifier = Modifier
        .align(Alignment.BottomStart)
        .padding(start = 12.dp, bottom = 12.dp)
        .clip(RoundedCornerShape(20.dp))
        .background(Color(0xF0FFFFFF))
        .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(20.dp))
        .padding(horizontal = 4.dp, vertical = 2.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      @OptIn(ExperimentalFoundationApi::class)
      Box(
        modifier = Modifier
          .size(36.dp)
          .clip(CircleShape)
          .combinedClickable(
            enabled = canUndo,
            onClick = { onUndoClick() },
            onLongClick = { onUndoLongClick() }
          ),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          Icons.AutoMirrored.Filled.Undo,
          contentDescription = "Quick Undo",
          tint = if (canUndo) Color(0xFF0F172A) else Color(0xFFCBD5E1),
          modifier = Modifier.size(20.dp)
        )
      }

      Box(modifier = Modifier.width(1.dp).height(20.dp).background(Color(0xFFE2E8F0)))

      @OptIn(ExperimentalFoundationApi::class)
      Box(
        modifier = Modifier
          .size(36.dp)
          .clip(CircleShape)
          .combinedClickable(
            enabled = canRedo,
            onClick = { onRedoClick() },
            onLongClick = { onRedoLongClick() }
          ),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          Icons.AutoMirrored.Filled.Redo,
          contentDescription = "Quick Redo",
          tint = if (canRedo) Color(0xFF0F172A) else Color(0xFFCBD5E1),
          modifier = Modifier.size(20.dp)
        )
      }

      Box(modifier = Modifier.width(1.dp).height(20.dp).background(Color(0xFFE2E8F0)))

      // Dedicated Multi-Undo History Menu
      Box(
        modifier = Modifier
          .size(36.dp)
          .clip(CircleShape)
          .clickable(enabled = canUndo, onClick = onUndoLongClick),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          Icons.Default.History,
          contentDescription = "Undo History",
          tint = if (canUndo) Color(0xFF0284C7) else Color(0xFFCBD5E1),
          modifier = Modifier.size(19.dp)
        )
      }
    }

    // 3. Hand Image Resize & Move Quick Action Bar (Floating at Top Center)
    if (isImageEditMode && activeLayer != null && activeLayer.type == LayerType.IMAGE) {
      Column(
        modifier = Modifier
          .align(Alignment.TopCenter)
          .padding(top = 8.dp)
          .clip(RoundedCornerShape(16.dp))
          .background(Color(0xF20F172A))
          .border(1.dp, Color(0xFF007ACC), RoundedCornerShape(16.dp))
          .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        // Status & Hint Row
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text(
            "ছবি রিসাইজ: কোণ ধরে টানুন বা বাটনে চাপুন",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF38BDF8)
          )
          Text(
            "${(activeLayer.imageScale * 100).toInt()}%",
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            modifier = Modifier
              .background(Color(0xFF007ACC), RoundedCornerShape(4.dp))
              .padding(horizontal = 6.dp, vertical = 1.dp)
          )
        }

        // Quick Touch Buttons: Zoom In/Out, Rotate, Fit, Slider, Done
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          // Scale Down (- 10%)
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(Color(0xFF334155))
              .clickable {
                val newS = (activeLayer.imageScale * 0.90f).coerceIn(0.1f, 6.0f)
                onUpdateImageTransform(activeLayer.imageOffsetX, activeLayer.imageOffsetY, newS, activeLayer.imageRotation)
              }
              .padding(horizontal = 8.dp, vertical = 4.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
              Icon(Icons.Default.ZoomOut, contentDescription = "Smaller", tint = Color.White, modifier = Modifier.size(13.dp))
              Text("ছোট", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold)
            }
          }

          // Scale Up (+ 10%)
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(Color(0xFF334155))
              .clickable {
                val newS = (activeLayer.imageScale * 1.10f).coerceIn(0.1f, 6.0f)
                onUpdateImageTransform(activeLayer.imageOffsetX, activeLayer.imageOffsetY, newS, activeLayer.imageRotation)
              }
              .padding(horizontal = 8.dp, vertical = 4.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
              Icon(Icons.Default.ZoomIn, contentDescription = "Bigger", tint = Color.White, modifier = Modifier.size(13.dp))
              Text("বড়", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold)
            }
          }

          // Rotate 90°
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(Color(0xFF334155))
              .clickable {
                val newRot = (activeLayer.imageRotation + 90f) % 360f
                onUpdateImageTransform(activeLayer.imageOffsetX, activeLayer.imageOffsetY, activeLayer.imageScale, newRot)
              }
              .padding(horizontal = 8.dp, vertical = 4.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
              Icon(Icons.Default.RotateRight, contentDescription = "Rotate", tint = Color.White, modifier = Modifier.size(13.dp))
              Text("ঘোরান", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold)
            }
          }

          // Center Image
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(Color(0xFF334155))
              .clickable {
                onUpdateImageTransform(0f, 0f, activeLayer.imageScale, activeLayer.imageRotation)
              }
              .padding(horizontal = 8.dp, vertical = 4.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
              Icon(Icons.Default.CenterFocusStrong, contentDescription = "Center", tint = Color.White, modifier = Modifier.size(13.dp))
              Text("মাঝে", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold)
            }
          }

          // Detailed Sliders Dialog button
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(Color(0xFF0284C7))
              .clickable(onClick = onOpenImageTransformDialog)
              .padding(horizontal = 8.dp, vertical = 4.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
              Icon(Icons.Default.Tune, contentDescription = "Sliders", tint = Color.White, modifier = Modifier.size(13.dp))
              Text("স্লাইডার", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold)
            }
          }

          // Done (সম্পন্ন)
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(Color(0xFF16A34A))
              .clickable(onClick = onExitImageEditMode)
              .padding(horizontal = 10.dp, vertical = 4.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
              Icon(Icons.Default.Check, contentDescription = "Done", tint = Color.White, modifier = Modifier.size(13.dp))
              Text("সম্পন্ন", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
          }
        }
      }
    }

    // 4. Floating Zoom & Rotation Controls (Far Top-Right Corner)
    Row(
      modifier = Modifier
        .align(Alignment.TopEnd)
        .padding(top = 8.dp, end = 10.dp)
        .clip(RoundedCornerShape(20.dp))
        .background(Color(0xE6FFFFFF))
        .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(20.dp))
        .padding(horizontal = 6.dp, vertical = 3.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      if (kotlin.math.abs(canvasRotation) > 1f) {
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFFEF3C7))
            .clickable { onTransformChange(zoomScale, panOffset, 0f) }
            .padding(horizontal = 6.dp, vertical = 3.dp)
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Icon(Icons.Default.Refresh, contentDescription = "Reset Rotation", tint = Color(0xFFB45309), modifier = Modifier.size(12.dp))
            Text("${canvasRotation.toInt()}°", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB45309))
          }
        }
      }

      // Zoom Out (-)
      Box(
        modifier = Modifier
          .size(28.dp)
          .clip(CircleShape)
          .clickable {
            val newZoom = (zoomScale / 1.35f).coerceIn(0.10f, 15.0f)
            onTransformChange(newZoom, panOffset, canvasRotation)
          },
        contentAlignment = Alignment.Center
      ) {
        Icon(Icons.Default.Remove, contentDescription = "Zoom Out", tint = Color(0xFF334155), modifier = Modifier.size(16.dp))
      }

      // Zoom Percentage
      Text(
        text = "${(zoomScale * 100).toInt()}%",
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = Color(0xFF1E293B),
        modifier = Modifier
          .clickable {
            onTransformChange(1.0f, Offset(24f, 32f), 0f)
          }
          .padding(horizontal = 4.dp)
      )

      // Zoom In (+)
      Box(
        modifier = Modifier
          .size(28.dp)
          .clip(CircleShape)
          .clickable {
            val newZoom = (zoomScale * 1.35f).coerceIn(0.10f, 15.0f)
            onTransformChange(newZoom, panOffset, canvasRotation)
          },
        contentAlignment = Alignment.Center
      ) {
        Icon(Icons.Default.Add, contentDescription = "Zoom In", tint = Color(0xFF334155), modifier = Modifier.size(16.dp))
      }

      // Fit Button (📐 ফিট)
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(12.dp))
          .background(Color(0xFFE2E8F0))
          .clickable {
            onFitClick()
          }
          .padding(horizontal = 6.dp, vertical = 3.dp)
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
          Icon(Icons.Default.CropFree, contentDescription = "Fit", tint = Color(0xFF0F172A), modifier = Modifier.size(12.dp))
          Text("ফিট", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
        }
      }

      // Move / Pan Hand Toggle Button (✋ মুভ)
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(12.dp))
          .background(if (isPanMode) Color(0xFF007ACC) else Color(0xFFF1F5F9))
          .clickable { onTogglePanMode(!isPanMode) }
          .padding(horizontal = 6.dp, vertical = 3.dp)
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
          Icon(
            Icons.Default.PanTool,
            contentDescription = "Pan Mode",
            tint = if (isPanMode) Color.White else Color(0xFF0F172A),
            modifier = Modifier.size(12.dp)
          )
          Text(
            if (isPanMode) "মুভিং" else "মুভ",
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = if (isPanMode) Color.White else Color(0xFF0F172A)
          )
        }
      }
    }
  }
}
