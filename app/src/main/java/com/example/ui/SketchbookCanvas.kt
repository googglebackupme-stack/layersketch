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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CanvasSize
import com.example.model.DrawingToolType
import com.example.model.GestureSettings
import com.example.model.Layer
import com.example.model.LayerBlendMode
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
import androidx.compose.ui.graphics.Brush
import com.example.model.ActiveCanvasTool
import com.example.model.BrushParamSnapshot
import com.example.model.GradientFillConfig
import com.example.model.GradientFillType
import com.example.model.GuideType
import com.example.model.PrecisionGuideState
import com.example.model.TracingFontStyle
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

private data class LayerStrokeCacheEntry(
  val signature: Int,
  val bitmap: ImageBitmap
)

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
  paperHeight: Float,
  isFlipped: Boolean = false
): Offset {
  val pRot = (screenPos - panOffset) / zoomScale

  val unrotated = if (rotation == 0f) {
    pRot
  } else {
    val cx = paperWidth / 2f
    val cy = paperHeight / 2f
    val dx = pRot.x - cx
    val dy = pRot.y - cy
    val rad = -Math.toRadians(rotation.toDouble())
    val cosR = cos(rad).toFloat()
    val sinR = sin(rad).toFloat()
    Offset(
      dx * cosR - dy * sinR + cx,
      dx * sinR + dy * cosR + cy
    )
  }
  return if (isFlipped) Offset(paperWidth - unrotated.x, unrotated.y) else unrotated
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
  isDarkBackground: Boolean = false,
  cachedBitmap: ImageBitmap? = null,
  paperTexture: PaperTextureType = PaperTextureType.COLD_PRESS,
  selectionSession: SelectionSessionState? = null,
  colorFilterOverride: androidx.compose.ui.graphics.ColorFilter? = null
) {
  val anim = calculateLayerAnimatedTransform(layer, timeSeconds)

  drawScope.scale(anim.scale, Offset(paperWidth / 2f, paperHeight / 2f)) {
    drawScope.rotate(anim.rotation, Offset(paperWidth / 2f, paperHeight / 2f)) {
      drawScope.translate(anim.offsetX, anim.offsetY) {
        val layerAlpha = anim.opacity.coerceIn(0f, 1f)
        val layerBlend = layer.blendMode.composeBlendMode

        when (layer.type) {
          LayerType.DRAWING -> {
            val activeSel = selectionSession?.takeIf { it.hasSelection }
            if (activeSel != null) {
              for (stroke in layer.strokes) {
                val drawS = if (stroke.id in activeSel.selectedStrokeIds) {
                  SelectionTransformEngine.transformStroke(stroke, activeSel)
                } else stroke
                drawSharpPencilStroke(drawScope, drawS, layerAlpha, blendMode = layerBlend, paperTexture = paperTexture)
              }
            } else if (cachedBitmap != null && !layer.isAlphaLocked) {
              drawScope.drawImage(
                image = cachedBitmap,
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(paperWidth.toInt().coerceAtLeast(1), paperHeight.toInt().coerceAtLeast(1)),
                alpha = layerAlpha,
                blendMode = layerBlend,
                colorFilter = colorFilterOverride
              )
            } else if (layer.isAlphaLocked && layer.strokes.size > 1) {
              // Base stroke drawn normally to define silhouette
              drawSharpPencilStroke(drawScope, layer.strokes[0], layerAlpha, blendMode = layerBlend, paperTexture = paperTexture)
              // Subsequent shading strokes constrained to drawn alpha mask
              for (i in 1 until layer.strokes.size) {
                drawSharpPencilStroke(
                  drawScope,
                  layer.strokes[i],
                  layerAlpha,
                  blendMode = androidx.compose.ui.graphics.BlendMode.SrcAtop,
                  paperTexture = paperTexture
                )
              }
            } else {
              for (stroke in layer.strokes) {
                drawSharpPencilStroke(drawScope, stroke, layerAlpha, blendMode = layerBlend, paperTexture = paperTexture)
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
                  image = cachedBitmap ?: bmp,
                  dstOffset = IntOffset((centerX - targetW / 2f).toInt(), (centerY - targetH / 2f).toInt()),
                  dstSize = IntSize(targetW.toInt(), targetH.toInt()),
                  alpha = layerAlpha,
                  blendMode = layerBlend,
                  colorFilter = colorFilterOverride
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
private fun toPorterDuffXfermode(blendMode: androidx.compose.ui.graphics.BlendMode): android.graphics.PorterDuffXfermode? {
  val mode = when (blendMode) {
    androidx.compose.ui.graphics.BlendMode.SrcAtop -> android.graphics.PorterDuff.Mode.SRC_ATOP
    androidx.compose.ui.graphics.BlendMode.Multiply -> android.graphics.PorterDuff.Mode.MULTIPLY
    androidx.compose.ui.graphics.BlendMode.Screen -> android.graphics.PorterDuff.Mode.SCREEN
    androidx.compose.ui.graphics.BlendMode.Overlay -> android.graphics.PorterDuff.Mode.OVERLAY
    androidx.compose.ui.graphics.BlendMode.Darken -> android.graphics.PorterDuff.Mode.DARKEN
    androidx.compose.ui.graphics.BlendMode.Lighten -> android.graphics.PorterDuff.Mode.LIGHTEN
    else -> return null
  }
  return android.graphics.PorterDuffXfermode(mode)
}

/**
 * Delegates directly to RealisticPencilEngine so live strokes, cached layers,
 * brush previews, and exported Reels MP4 frames share identical realistic graphite physics.
 */
fun drawSharpPencilStroke(
  drawScope: DrawScope,
  stroke: PencilStroke,
  parentAlpha: Float,
  blendMode: androidx.compose.ui.graphics.BlendMode = androidx.compose.ui.graphics.BlendMode.SrcOver,
  paperTexture: PaperTextureType = PaperTextureType.COLD_PRESS,
  fillReveal: Float = 1.0f
) {
  if (!stroke.isFillOperation && stroke.points.isEmpty()) return
  val xfer = toPorterDuffXfermode(blendMode)
  drawScope.drawIntoCanvas { canvas ->
    RealisticPencilEngine.drawStroke(
      canvas = canvas.nativeCanvas,
      stroke = stroke,
      scale = 1.0f,
      layerAlpha = parentAlpha,
      paperTexture = paperTexture,
      xfermode = xfer,
      fillReveal = fillReveal
    )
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
  val isRtl = layer.textFontStyle.isRtl

  val guideLinePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
    style = android.graphics.Paint.Style.STROKE
    strokeWidth = 2f
    color = if (isDarkBackground) android.graphics.Color.argb(85, 125, 211, 252)
    else android.graphics.Color.argb(95, 2, 132, 199)
  }

  // Use StaticLayout for Hollow Outline mode (preserves Bangla & Arabic ligatures!) or when textMeasurer is unavailable
  if (layer.isOutlineMode || textMeasurer == null) {
    val paint = TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
      color = resolvedColor.toArgb()
      this.alpha = (effectiveAlpha * 255).toInt().coerceIn(0, 255)
      textSize = fontSizePx
      typeface = typefaceMap[layer.textFontStyle] ?: Typeface.DEFAULT
      if (layer.isOutlineMode) {
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = (fontSizePx * 0.030f).coerceIn(1.8f, 4.8f)
        strokeJoin = android.graphics.Paint.Join.ROUND
      }
    }
    val alignment = when {
      layer.textAlignCenter -> Layout.Alignment.ALIGN_CENTER
      isRtl -> Layout.Alignment.ALIGN_OPPOSITE
      else -> Layout.Alignment.ALIGN_NORMAL
    }
    val builder = StaticLayout.Builder
      .obtain(layer.text, 0, layer.text.length, paint, layoutWidth)
      .setAlignment(alignment)
      .setLineSpacing(0f, spacingMult)
      .setIncludePad(true)
    if (isRtl) {
      builder.setTextDirection(android.text.TextDirectionHeuristics.RTL)
    }
    val staticLayout = builder.build()

    val drawX = horizontalPadding + layer.textOffsetX
    val drawY = ((paperHeight - staticLayout.height) / 2f) + layer.textOffsetY

    drawScope.drawIntoCanvas { canvas ->
      val native = canvas.nativeCanvas
      native.save()
      native.translate(drawX, drawY)
      if (layer.showBaselineGuide) {
        for (line in 0 until staticLayout.lineCount) {
          val baseY = staticLayout.getLineBaseline(line).toFloat()
          val matraY = baseY - fontSizePx * 0.62f
          native.drawLine(0f, baseY, layoutWidth.toFloat(), baseY, guideLinePaint)
          native.drawLine(0f, matraY, layoutWidth.toFloat(), matraY, guideLinePaint)
        }
      }
      staticLayout.draw(native)
      native.restore()
    }
    return
  }

  val fontFamily = fontFamilyMap[layer.textFontStyle] ?: FontFamily.Default
  val textAlign = when {
    layer.textAlignCenter -> TextAlign.Center
    isRtl -> TextAlign.Right
    else -> TextAlign.Start
  }
  val fontSizeSp = (fontSizePx / drawScope.density / drawScope.fontScale).sp
  val lineHeightSp = ((fontSizePx * spacingMult) / drawScope.density / drawScope.fontScale).sp
  val result = textMeasurer.measure(
    text = layer.text,
    style = TextStyle(
      color = resolvedColor.copy(alpha = effectiveAlpha),
      fontFamily = fontFamily,
      fontSize = fontSizeSp,
      lineHeight = lineHeightSp,
      textAlign = textAlign,
      textDirection = if (isRtl) androidx.compose.ui.text.style.TextDirection.Rtl else androidx.compose.ui.text.style.TextDirection.Content
    ),
    constraints = Constraints(
      minWidth = layoutWidth,
      maxWidth = layoutWidth
    )
  )
  val drawX = horizontalPadding + layer.textOffsetX
  val drawY = ((paperHeight - result.size.height) / 2f) + layer.textOffsetY
  if (layer.showBaselineGuide) {
    drawScope.drawIntoCanvas { canvas ->
      val native = canvas.nativeCanvas
      native.save()
      native.translate(drawX, drawY)
      for (line in 0 until result.lineCount) {
        val baseY = result.getLineBaseline(line)
        val matraY = baseY - fontSizePx * 0.62f
        native.drawLine(0f, baseY, layoutWidth.toFloat(), baseY, guideLinePaint)
        native.drawLine(0f, matraY, layoutWidth.toFloat(), matraY, guideLinePaint)
      }
      native.restore()
    }
  }
  drawScope.drawText(
    textLayoutResult = result,
    topLeft = Offset(drawX, drawY)
  )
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
  paperTexture: PaperTextureType = PaperTextureType.COLD_PRESS,
  paperFrameStyle: com.example.model.PaperFrameStyle = com.example.model.PaperFrameStyle.NONE,
  isLiveCanvasSoundEnabled: Boolean = true,
  onToggleLiveCanvasSound: (Boolean) -> Unit = {},
  isEyedropperMode: Boolean = false,
  onColorPicked: (Color) -> Unit = {},
  isCanvasFlipped: Boolean = false,
  selectionMode: SelectionMode = SelectionMode.OFF,
  onSelectionModeChange: (SelectionMode) -> Unit = {},
  onApplySelectionBatch: (layerId: String, before: List<PencilStroke>, after: List<PencilStroke>) -> Unit = { _, _, _ -> },
  onDrawingActiveChange: (Boolean) -> Unit = {},
  // Phase 1: Fill tools, precision guides, predictive stroke, and brush parameter snapshots
  activeCanvasTool: ActiveCanvasTool = ActiveCanvasTool.BRUSH,
  activeBrushSnapshot: BrushParamSnapshot? = null,
  gradientFillConfig: GradientFillConfig = GradientFillConfig(),
  onFloodFillTap: (Offset) -> Unit = {},
  onLassoFillCompleted: (List<Offset>) -> Unit = {},
  onGradientFillCompleted: (start: Offset, end: Offset, clipPoly: List<Offset>) -> Unit = { _, _, _ -> },
  onLockedLayerAttempt: () -> Unit = {},
  guideState: PrecisionGuideState = PrecisionGuideState(),
  onGuideStateChange: (PrecisionGuideState) -> Unit = {},
  predictiveStrokeEnabled: Boolean = true,
  onPredictiveStrokeCompleted: (rawOriginal: PencilStroke, cleanShape: PencilStroke) -> Unit = { _, c -> onStrokeCompleted(c) },
  onPredictiveShapeRecognized: (RecognizedShapeKind) -> Unit = {},
  // Phase 2: Clipboard cut/copy/paste & feedback
  onPasteToNewLayer: (List<PencilStroke>) -> Unit = {},
  onSelectionMessage: (String) -> Unit = {},
  onRecordPasteEvent: (layerId: String, strokeIds: List<String>) -> Unit = { _, _ -> },
  // Phase 3: Customizable gestures, palm rejection & long-press eyedropper
  gestureSettings: GestureSettings = GestureSettings(),
  onEyedropperColorPicked: (Color) -> Unit = onColorPicked
) {
  val paperWidth = canvasSize.width
  val paperHeight = canvasSize.height
  val currentLiveSoundEnabled by rememberUpdatedState(isLiveCanvasSoundEnabled)
  val currentPaperTexture by rememberUpdatedState(paperTexture)
  val currentEyedropperMode by rememberUpdatedState(isEyedropperMode)
  val currentOnColorPicked by rememberUpdatedState(onColorPicked)
  val currentCanvasFlipped by rememberUpdatedState(isCanvasFlipped)
  val currentSelectionMode by rememberUpdatedState(selectionMode)
  val currentOnDrawingActiveChange by rememberUpdatedState(onDrawingActiveChange)
  val currentActiveCanvasTool by rememberUpdatedState(activeCanvasTool)
  val currentActiveBrushSnapshot by rememberUpdatedState(activeBrushSnapshot)
  val currentGradientFillConfig by rememberUpdatedState(gradientFillConfig)
  val currentOnFloodFillTap by rememberUpdatedState(onFloodFillTap)
  val currentOnLassoFillCompleted by rememberUpdatedState(onLassoFillCompleted)
  val currentOnGradientFillCompleted by rememberUpdatedState(onGradientFillCompleted)
  val currentOnLockedLayerAttempt by rememberUpdatedState(onLockedLayerAttempt)
  val currentGuideState by rememberUpdatedState(guideState)
  val currentOnGuideStateChange by rememberUpdatedState(onGuideStateChange)
  val currentPredictiveStrokeEnabled by rememberUpdatedState(predictiveStrokeEnabled)
  val currentOnPredictiveStrokeCompleted by rememberUpdatedState(onPredictiveStrokeCompleted)
  val currentOnPredictiveShapeRecognized by rememberUpdatedState(onPredictiveShapeRecognized)
  val currentSymmetryMode by rememberUpdatedState(symmetryMode)
  val currentStabilizerStrength by rememberUpdatedState(stabilizerStrength)
  val currentGestureSettings by rememberUpdatedState(gestureSettings)
  val currentOnUndoClick by rememberUpdatedState(onUndoClick)
  val currentOnRedoClick by rememberUpdatedState(onRedoClick)
  val currentOnFitClick by rememberUpdatedState(onFitClick)
  val currentOnEyedropperColorPicked by rememberUpdatedState(onEyedropperColorPicked)
  val gestureScope = androidx.compose.runtime.rememberCoroutineScope()
  var lastReportedDrawingActive by remember { mutableStateOf(false) }
  val notifyDrawingActive: (Boolean) -> Unit = { active ->
    if (lastReportedDrawingActive != active) {
      lastReportedDrawingActive = active
      currentOnDrawingActiveChange(active)
    }
  }
  val lassoFillPoints = remember { mutableStateListOf<Offset>() }
  var gradientDragStart by remember { mutableStateOf<Offset?>(null) }
  var gradientDragEnd by remember { mutableStateOf<Offset?>(null) }
  var isRotatingGuide by remember { mutableStateOf(false) }
  LaunchedEffect(guideState.activeType, paperWidth, paperHeight) {
    if (guideState.activeType != GuideType.NONE && !guideState.initializedForSize) {
      currentOnGuideStateChange(guideState.ensureInitialized(paperWidth, paperHeight))
    }
  }
  LaunchedEffect(activeCanvasTool) {
    lassoFillPoints.clear()
    gradientDragStart = null
    gradientDragEnd = null
  }
  var selectionSession by remember { mutableStateOf(SelectionSessionState()) }
  var selectionDragHandle by remember { mutableStateOf(SelectionDragHandle.NONE) }
  var selDragStartCanvas by remember { mutableStateOf(Offset.Zero) }
  var selBaseSession by remember { mutableStateOf(SelectionSessionState()) }
  LaunchedEffect(selectionMode, activeLayer?.id) {
    if (selectionMode == SelectionMode.OFF) {
      selectionSession = SelectionSessionState()
      selectionDragHandle = SelectionDragHandle.NONE
    }
  }
  LaunchedEffect(activeLayer?.id) {
    selectionSession = SelectionSessionState()
    selectionDragHandle = SelectionDragHandle.NONE
  }
  var eyedropperTouchPos by remember { mutableStateOf<Offset?>(null) }
  var eyedropperColor by remember { mutableStateOf<Color?>(null) }
  var isLongPressEyedropperActive by remember { mutableStateOf(false) }
  val currentLongPressEyedropperActive by rememberUpdatedState(isLongPressEyedropperActive)
  var longPressCandidateScreenPos by remember { mutableStateOf<Offset?>(null) }

  // Cached composite bitmap for instant O(1) eyedropper color sampling
  val eyedropperActive = isEyedropperMode || isLongPressEyedropperActive
  val eyedropperSnapshot = remember(eyedropperActive, canvasRevision, paperWidth.toInt(), paperHeight.toInt()) {
    if (eyedropperActive) {
      val bgLayer = layers.find { it.type == LayerType.BACKGROUND }
      try {
        com.example.data.DraftSerializer.renderCompositeBitmap(
          layers = layers,
          paperWidth = paperWidth,
          paperHeight = paperHeight,
          canvasBackgroundColor = bgLayer?.backgroundColor ?: Color.White,
          paperTexture = bgLayer?.paperTexture ?: paperTexture,
          maxDimension = 540
        )
      } catch (_: Exception) { null }
    } else null
  }
  val currentEyedropperSnapshot by rememberUpdatedState(eyedropperSnapshot)

  // Cached static paper texture ImageBitmap (eliminates 10,000-16,000 per-frame draw calls!)
  val bgPaperLayer = layers.find { it.type == LayerType.BACKGROUND }
  val cachedEffectivePaperTexture = bgPaperLayer?.paperTexture ?: paperTexture
  val cachedPaperTextureBitmap = remember(paperWidth.toInt(), paperHeight.toInt(), cachedEffectivePaperTexture) {
    val texW = paperWidth.toInt().coerceIn(64, 1440)
    val texH = paperHeight.toInt().coerceIn(64, 2560)
    try {
      val bmp = android.graphics.Bitmap.createBitmap(texW, texH, android.graphics.Bitmap.Config.ARGB_8888)
      val c = android.graphics.Canvas(bmp)
      GalleryExporter.renderPaperTextureToCanvas(
        canvas = c,
        paperWidth = texW,
        paperHeight = texH,
        textureType = cachedEffectivePaperTexture
      )
      bmp.asImageBitmap()
    } catch (_: Exception) { null }
  }

  // Per-layer completed stroke bitmap cache (single-blit rendering for smooth drawing)
  val layerStrokeCache = remember { mutableStateMapOf<String, LayerStrokeCacheEntry>() }
  SideEffect {
    val activeIds = layers.mapTo(HashSet(layers.size)) { it.id }
    layerStrokeCache.keys.retainAll(activeIds)
  }
  val cachedLayerBitmaps: Map<String, ImageBitmap> = remember(
    canvasRevision,
    layers.size,
    layers.map { "${it.id}_${it.adjustment.hashCode()}" },
    paperWidth.toInt(),
    paperHeight.toInt(),
    cachedEffectivePaperTexture
  ) {
    val pw = paperWidth.toInt().coerceAtLeast(1)
    val ph = paperHeight.toInt().coerceAtLeast(1)
    val cacheScale = (1440f / maxOf(pw, ph)).coerceAtMost(1.0f)
    val bw = (pw * cacheScale).toInt().coerceAtLeast(1)
    val bh = (ph * cacheScale).toInt().coerceAtLeast(1)
    val result = HashMap<String, ImageBitmap>()
    for (layer in layers) {
      if (layer.isGroup) continue
      if (layer.type == LayerType.IMAGE && layer.imageBitmap != null && !layer.adjustment.isIdentity) {
        val sig = layer.imageBitmap.hashCode() xor layer.adjustment.hashCode()
        val existing = layerStrokeCache[layer.id]
        if (existing != null && existing.signature == sig) {
          result[layer.id] = existing.bitmap
        } else {
          try {
            val adj = LayerAdjustmentEngine.applyAdjustmentsToBitmap(
              layer.imageBitmap!!.asAndroidBitmap(),
              layer.adjustment
            )
            val img = adj.asImageBitmap()
            layerStrokeCache[layer.id] = LayerStrokeCacheEntry(sig, img)
            result[layer.id] = img
          } catch (_: Exception) {}
        }
        continue
      }
      if (layer.type != LayerType.DRAWING || layer.isAlphaLocked || layer.strokes.isEmpty()) continue
      val sig = layer.strokes.fold(layer.strokes.size) { acc, s -> acc * 31 + s.id.hashCode() } xor
        (pw * 7919 + ph) xor
        (cachedEffectivePaperTexture.ordinal * 1000033) xor
        layer.adjustment.hashCode()
      val existing = layerStrokeCache[layer.id]
      if (existing != null && existing.signature == sig) {
        result[layer.id] = existing.bitmap
      } else {
        try {
          val bmp = android.graphics.Bitmap.createBitmap(bw, bh, android.graphics.Bitmap.Config.ARGB_8888)
          val c = android.graphics.Canvas(bmp)
          GalleryExporter.renderStrokesToCanvas(
            canvas = c,
            strokes = layer.strokes,
            scale = cacheScale,
            count = layer.strokes.size,
            layerAlpha = 1.0f,
            paperTexture = cachedEffectivePaperTexture,
            eraseAsClear = true
          )
          val finalBmp = if (!layer.adjustment.isIdentity) {
            val adjusted = LayerAdjustmentEngine.applyAdjustmentsToBitmap(bmp, layer.adjustment)
            bmp.recycle()
            adjusted
          } else bmp
          val img = finalBmp.asImageBitmap()
          layerStrokeCache[layer.id] = LayerStrokeCacheEntry(sig, img)
          result[layer.id] = img
        } catch (_: Exception) {
          // Fallback to direct stroke drawing if bitmap allocation fails
        }
      }
    }
    result
  }

  LaunchedEffect(isEyedropperMode, isLongPressEyedropperActive) {
    if (!isEyedropperMode && !isLongPressEyedropperActive) {
      eyedropperTouchPos = null
      eyedropperColor = null
    }
  }
  LaunchedEffect(longPressCandidateScreenPos, gestureSettings.longPressEyedropper, isEyedropperMode, isPanMode, isImageEditMode, selectionMode, activeCanvasTool) {
    val startPos = longPressCandidateScreenPos ?: return@LaunchedEffect
    if (!gestureSettings.longPressEyedropper ||
      isEyedropperMode ||
      isPanMode ||
      isImageEditMode ||
      selectionMode != SelectionMode.OFF ||
      activeCanvasTool != ActiveCanvasTool.BRUSH
    ) {
      return@LaunchedEffect
    }
    kotlinx.coroutines.delay(480L)
    if (longPressCandidateScreenPos != null) {
      isLongPressEyedropperActive = true
      eyedropperTouchPos = startPos
      val snap = currentEyedropperSnapshot
      val canvasPos = screenToCanvas(
        startPos, panOffset, zoomScale, canvasRotation, paperWidth, paperHeight, isFlipped = currentCanvasFlipped
      )
      eyedropperColor = if (snap != null) {
        val sx = ((canvasPos.x / paperWidth.coerceAtLeast(1f)) * (snap.width - 1)).toInt().coerceIn(0, snap.width - 1)
        val sy = ((canvasPos.y / paperHeight.coerceAtLeast(1f)) * (snap.height - 1)).toInt().coerceIn(0, snap.height - 1)
        Color(snap.getPixel(sx, sy))
      } else {
        bgPaperLayer?.backgroundColor ?: Color.White
      }
    }
  }
  LaunchedEffect(isLiveCanvasSoundEnabled) {
    if (!isLiveCanvasSoundEnabled) {
      AsmrSketchAudioGenerator.pausePreviewSound()
    }
  }
  DisposableEffect(Unit) {
    onDispose {
      AsmrSketchAudioGenerator.pausePreviewSound()
    }
  }

  val activeStrokePoints = remember { mutableStateListOf<StrokePoint>() }
  var liveStrokeStartTime by remember { mutableLongStateOf(0L) }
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
      .background(Color(0xFFE8EDF2)) // Light Modern studio stone desk
      .pointerInput(
        activeLayer?.id,
        activeLayer?.locked,
        activeLayer?.visible,
        activePencil.code,
        brushColor,
        brushSize,
        brushOpacity,
        isEraser,
        isPanMode,
        isImageEditMode,
        activeCanvasTool,
        guideState.activeType,
        guideState.isVisible,
        guideState.snapEnabled,
        predictiveStrokeEnabled,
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
          var lastPointTimeMs = 0L
          var lastEstimatedPressure = 0.44f
          var activeGuideHandle = GuideHandle.NONE
          var lockedPerspectiveRayDir: Offset? = null
          var lockedAttemptNotified = false
          var floodTapDownCanvas = Offset.Zero
          var multiTouchMaxCount = 0
          var multiTouchStartMs = 0L
          var multiTouchMovedPx = 0f
          var multiTouchStartPositions = emptyMap<Long, Offset>()
          var lastTwoFingerTapUpMs = 0L
          var pendingTwoFingerUndoJob: kotlinx.coroutines.Job? = null
          var lastStylusSeenMs = 0L
          var longPressDownScreenPos = Offset.Zero

          while (true) {
            val event = awaitPointerEvent()
            val changes = event.changes
            val nowLoopMs = System.currentTimeMillis()
            if (changes.any { it.type == PointerType.Stylus && it.pressed }) {
              lastStylusSeenMs = nowLoopMs
            }

            if (changes.size >= 2) {
              longPressCandidateScreenPos = null
              isLongPressEyedropperActive = false
              val gSettings = currentGestureSettings
              if (!isMultiTouch) {
                multiTouchStartMs = nowLoopMs
                multiTouchMovedPx = 0f
                multiTouchMaxCount = changes.size
                multiTouchStartPositions = changes.associate { it.id.value to it.position }
              } else {
                if (changes.size > multiTouchMaxCount) multiTouchMaxCount = changes.size
                changes.forEach { ch ->
                  val start = multiTouchStartPositions[ch.id.value]
                  if (start != null) {
                    val d = kotlin.math.hypot(ch.position.x - start.x, ch.position.y - start.y)
                    if (d > multiTouchMovedPx) multiTouchMovedPx = d
                  }
                }
              }
              isMultiTouch = true
              activeStrokePoints.clear()
              lassoFillPoints.clear()
              gradientDragStart = null
              gradientDragEnd = null
              activeGuideHandle = GuideHandle.NONE
              isRotatingGuide = false
              lockedPerspectiveRayDir = null
              liveStrokeStartTime = 0L
              strokeStartTimeMs = 0L
              strokeStartPos = Offset.Zero
              strokeMaxDist = 0f
              lastRecordedPos = Offset.Zero
              if (currentLiveSoundEnabled) {
                AsmrSketchAudioGenerator.pausePreviewSound()
              }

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
                // Pinpoint focal zoom & smooth rotation respecting gesture customization
                if (prevDist > 10f && prevCentroid != Offset.Zero) {
                  val canZoom = gSettings.pinchZoom
                  val canRotate = gSettings.twoFingerRotateView
                  if (canZoom || canRotate) {
                    val newZoom = if (canZoom) {
                      (zoomScale * (currentDist / prevDist)).coerceIn(0.10f, 15.0f)
                    } else zoomScale
                    val effectiveRatio = newZoom / zoomScale
                    val newPan = if (canZoom) {
                      currentCentroid - (prevCentroid - panOffset) * effectiveRatio
                    } else panOffset
                    val angleDelta = currentAngle - prevAngle
                    val newRot = if (canRotate) canvasRotation + angleDelta else canvasRotation
                    onTransformChange(newZoom, newPan, newRot)
                  }
                }
              }

              prevDist = currentDist
              prevCentroid = currentCentroid
              prevAngle = currentAngle

              // Trigger multi-finger tap undo / redo / double-tap fit when gesture completes
              val anyStillPressed = changes.any { it.pressed }
              if (!anyStillPressed && !isImageEditMode) {
                val tapDuration = nowLoopMs - multiTouchStartMs
                if (tapDuration in 1L..290L && multiTouchMovedPx <= 30f) {
                  when (multiTouchMaxCount) {
                    3 -> if (gSettings.threeFingerTapRedo) {
                      pendingTwoFingerUndoJob?.cancel()
                      currentOnRedoClick()
                    }
                    2 -> {
                      val deltaSincePrev = nowLoopMs - lastTwoFingerTapUpMs
                      if (gSettings.twoFingerDoubleTapFit && deltaSincePrev in 40L..380L) {
                        pendingTwoFingerUndoJob?.cancel()
                        lastTwoFingerTapUpMs = 0L
                        currentOnFitClick()
                      } else {
                        lastTwoFingerTapUpMs = nowLoopMs
                        if (gSettings.twoFingerTapUndo) {
                          pendingTwoFingerUndoJob?.cancel()
                          if (gSettings.twoFingerDoubleTapFit) {
                            pendingTwoFingerUndoJob = gestureScope.launch {
                              kotlinx.coroutines.delay(260L)
                              currentOnUndoClick()
                            }
                          } else {
                            currentOnUndoClick()
                          }
                        }
                      }
                    }
                  }
                }
                multiTouchMaxCount = 0
                multiTouchMovedPx = 0f
                multiTouchStartPositions = emptyMap()
              }

              activeStrokePoints.clear()
              changes.forEach { it.consume() }
            } else if (changes.size == 1) {
              val change = changes[0]
              // Basic palm rejection: ignore non-stylus touch while stylus is active or immediately after stylus lift
              val rejectedPalm = currentGestureSettings.palmRejection &&
                change.type == PointerType.Touch &&
                !isPanMode &&
                !isImageEditMode &&
                !currentEyedropperMode &&
                !currentLongPressEyedropperActive &&
                lastStylusSeenMs > 0L &&
                (nowLoopMs - lastStylusSeenMs) < 500L
              if (rejectedPalm) {
                change.consume()
                continue
              }

              if (isImageEditMode && activeLayer != null && activeLayer.type == LayerType.IMAGE && activeLayer.imageBitmap != null) {
                // Single-touch photo manipulation: Corner drag resize, Rotation stick, or Move
                val canvasPos = screenToCanvas(
                  change.position,
                  panOffset,
                  zoomScale,
                  canvasRotation,
                  paperWidth,
                  paperHeight,
                  isFlipped = currentCanvasFlipped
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
              } else if (currentEyedropperMode || currentLongPressEyedropperActive) {
                // O(1) Eyedropper sampling from cached composite snapshot (supports both mode & long-press)
                val canvasPos = screenToCanvas(
                  change.position,
                  panOffset,
                  zoomScale,
                  canvasRotation,
                  paperWidth,
                  paperHeight,
                  isFlipped = currentCanvasFlipped
                )
                val snap = currentEyedropperSnapshot
                val sampledColor = if (snap != null) {
                  val sx = ((canvasPos.x / paperWidth.coerceAtLeast(1f)) * (snap.width - 1)).toInt().coerceIn(0, snap.width - 1)
                  val sy = ((canvasPos.y / paperHeight.coerceAtLeast(1f)) * (snap.height - 1)).toInt().coerceIn(0, snap.height - 1)
                  Color(snap.getPixel(sx, sy))
                } else {
                  bgPaperLayer?.backgroundColor ?: Color.White
                }
                if (change.pressed) {
                  eyedropperTouchPos = change.position
                  eyedropperColor = sampledColor
                } else {
                  val wasLongPress = currentLongPressEyedropperActive
                  isLongPressEyedropperActive = false
                  longPressCandidateScreenPos = null
                  eyedropperTouchPos = null
                  eyedropperColor = null
                  activeStrokePoints.clear()
                  if (wasLongPress) {
                    currentOnEyedropperColorPicked(sampledColor)
                  } else {
                    currentOnColorPicked(sampledColor)
                  }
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
              } else if (currentSelectionMode != SelectionMode.OFF && activeLayer != null && activeLayer.type == LayerType.DRAWING && !activeLayer.locked) {
                val canvasPos = screenToCanvas(
                  change.position,
                  panOffset,
                  zoomScale,
                  canvasRotation,
                  paperWidth,
                  paperHeight,
                  isFlipped = currentCanvasFlipped
                )
                if (change.pressed) {
                  if (prevSinglePos == Offset.Zero) {
                    val hit = if (selectionSession.hasSelection) {
                      SelectionTransformEngine.hitTestHandle(canvasPos, selectionSession, zoomScale)
                    } else SelectionDragHandle.NONE
                    if (hit != SelectionDragHandle.NONE) {
                      selectionDragHandle = hit
                      selDragStartCanvas = canvasPos
                      selBaseSession = selectionSession
                    } else {
                      selectionDragHandle = SelectionDragHandle.NONE
                      selectionSession = SelectionSessionState(
                        pathPoints = listOf(canvasPos),
                        isDrawingSelection = true
                      )
                    }
                  } else if (selectionDragHandle != SelectionDragHandle.NONE && selectionSession.baseBounds != null) {
                    val b = selBaseSession.baseBounds ?: selectionSession.baseBounds!!
                    val center = b.center
                    val curCenter = Offset(center.x + selBaseSession.tx, center.y + selBaseSession.ty)
                    when (selectionDragHandle) {
                      SelectionDragHandle.MOVE -> {
                        val d = canvasPos - selDragStartCanvas
                        selectionSession = selBaseSession.copy(
                          tx = selBaseSession.tx + d.x,
                          ty = selBaseSession.ty + d.y
                        )
                      }
                      SelectionDragHandle.ROTATE -> {
                        val startAng = SelectionTransformEngine.angleDegFromCenter(selDragStartCanvas, curCenter)
                        val curAng = SelectionTransformEngine.angleDegFromCenter(canvasPos, curCenter)
                        selectionSession = selBaseSession.copy(
                          rotationDeg = selBaseSession.rotationDeg + (curAng - startAng)
                        )
                      }
                      SelectionDragHandle.SCALE_TL, SelectionDragHandle.SCALE_TR,
                      SelectionDragHandle.SCALE_BL, SelectionDragHandle.SCALE_BR -> {
                        val startDist = kotlin.math.hypot(selDragStartCanvas.x - curCenter.x, selDragStartCanvas.y - curCenter.y).coerceAtLeast(12f)
                        val curDist = kotlin.math.hypot(canvasPos.x - curCenter.x, canvasPos.y - curCenter.y).coerceAtLeast(8f)
                        val factor = (curDist / startDist).coerceIn(0.2f, 5.0f)
                        selectionSession = selBaseSession.copy(
                          scaleX = (selBaseSession.scaleX * factor).coerceIn(0.2f, 5.0f),
                          scaleY = (selBaseSession.scaleY * factor).coerceIn(0.2f, 5.0f)
                        )
                      }
                      SelectionDragHandle.NONE -> Unit
                    }
                  } else if (selectionSession.isDrawingSelection) {
                    val pts = if (currentSelectionMode == SelectionMode.RECTANGLE) {
                      listOf(selectionSession.pathPoints.first(), canvasPos)
                    } else {
                      selectionSession.pathPoints + canvasPos
                    }
                    selectionSession = selectionSession.copy(pathPoints = pts)
                  }
                  prevSinglePos = change.position
                  prevCanvasPos = canvasPos
                } else {
                  if (selectionSession.isDrawingSelection && selectionSession.pathPoints.size >= 2) {
                    val ids = if (currentSelectionMode == SelectionMode.RECTANGLE) {
                      val r = SelectionTransformEngine.rectFromDrag(
                        selectionSession.pathPoints.first(),
                        selectionSession.pathPoints.last()
                      )
                      SelectionTransformEngine.findStrokesInRect(activeLayer.strokes, r)
                    } else {
                      SelectionTransformEngine.findStrokesInLasso(activeLayer.strokes, selectionSession.pathPoints)
                    }
                    val bounds = if (ids.isNotEmpty()) SelectionTransformEngine.computeBounds(activeLayer.strokes, ids) else null
                    selectionSession = SelectionSessionState(
                      selectedStrokeIds = ids,
                      baseBounds = bounds
                    )
                  }
                  selectionDragHandle = SelectionDragHandle.NONE
                  prevSinglePos = Offset.Zero
                  prevCanvasPos = Offset.Zero
                }
                change.consume()
              } else if (activeGuideHandle != GuideHandle.NONE || (prevSinglePos == Offset.Zero && change.pressed && currentGuideState.activeType != GuideType.NONE && currentGuideState.isVisible && run {
                  val cp = screenToCanvas(
                    change.position,
                    panOffset,
                    zoomScale,
                    canvasRotation,
                    paperWidth,
                    paperHeight,
                    isFlipped = currentCanvasFlipped
                  )
                  val hit = PrecisionGuidesEngine.hitTestHandle(cp, currentGuideState, zoomScale)
                  if (hit != GuideHandle.NONE) {
                    activeGuideHandle = hit
                    true
                  } else false
                })) {
                val canvasPos = screenToCanvas(
                  change.position,
                  panOffset,
                  zoomScale,
                  canvasRotation,
                  paperWidth,
                  paperHeight,
                  isFlipped = currentCanvasFlipped
                )
                if (change.pressed) {
                  val updated = PrecisionGuidesEngine.applyHandleDrag(currentGuideState, activeGuideHandle, canvasPos)
                  isRotatingGuide = activeGuideHandle == GuideHandle.RULER_ROTATE ||
                    activeGuideHandle == GuideHandle.ELLIPSE_ROTATE ||
                    activeGuideHandle == GuideHandle.FREE_SYM_ROTATE
                  currentOnGuideStateChange(updated)
                  prevSinglePos = change.position
                  prevCanvasPos = canvasPos
                } else {
                  activeGuideHandle = GuideHandle.NONE
                  isRotatingGuide = false
                  prevSinglePos = Offset.Zero
                  prevCanvasPos = Offset.Zero
                }
                change.consume()
              } else if (!isMultiTouch && activeLayer != null && activeLayer.locked && activeLayer.visible &&
                (currentActiveCanvasTool == ActiveCanvasTool.FLOOD_FILL ||
                  currentActiveCanvasTool == ActiveCanvasTool.LASSO_FILL ||
                  currentActiveCanvasTool == ActiveCanvasTool.GRADIENT_FILL)
              ) {
                if (change.pressed && !lockedAttemptNotified) {
                  lockedAttemptNotified = true
                  currentOnLockedLayerAttempt()
                }
                if (!change.pressed) {
                  lockedAttemptNotified = false
                  prevSinglePos = Offset.Zero
                } else {
                  prevSinglePos = change.position
                }
                change.consume()
              } else if (!isMultiTouch && activeLayer != null && !activeLayer.locked && activeLayer.visible &&
                currentActiveCanvasTool == ActiveCanvasTool.FLOOD_FILL
              ) {
                val canvasPos = screenToCanvas(
                  change.position,
                  panOffset,
                  zoomScale,
                  canvasRotation,
                  paperWidth,
                  paperHeight,
                  isFlipped = currentCanvasFlipped
                )
                if (change.pressed) {
                  if (prevSinglePos == Offset.Zero) {
                    floodTapDownCanvas = canvasPos
                  }
                  prevSinglePos = change.position
                  prevCanvasPos = canvasPos
                } else {
                  val dragDist = kotlin.math.hypot(
                    canvasPos.x - floodTapDownCanvas.x,
                    canvasPos.y - floodTapDownCanvas.y
                  )
                  if (dragDist < 28f / zoomScale.coerceAtLeast(0.2f)) {
                    currentOnFloodFillTap(floodTapDownCanvas)
                  }
                  prevSinglePos = Offset.Zero
                  prevCanvasPos = Offset.Zero
                }
                change.consume()
              } else if (!isMultiTouch && activeLayer != null && !activeLayer.locked && activeLayer.visible &&
                currentActiveCanvasTool == ActiveCanvasTool.LASSO_FILL
              ) {
                val canvasPos = screenToCanvas(
                  change.position,
                  panOffset,
                  zoomScale,
                  canvasRotation,
                  paperWidth,
                  paperHeight,
                  isFlipped = currentCanvasFlipped
                )
                if (change.pressed) {
                  notifyDrawingActive(true)
                  if (lassoFillPoints.isEmpty()) {
                    lassoFillPoints.add(canvasPos)
                  } else {
                    val last = lassoFillPoints.last()
                    if (kotlin.math.hypot(canvasPos.x - last.x, canvasPos.y - last.y) >= 3f) {
                      lassoFillPoints.add(canvasPos)
                    }
                  }
                  prevSinglePos = change.position
                  prevCanvasPos = canvasPos
                } else {
                  notifyDrawingActive(false)
                  if (lassoFillPoints.size >= 3) {
                    currentOnLassoFillCompleted(lassoFillPoints.toList())
                  }
                  lassoFillPoints.clear()
                  prevSinglePos = Offset.Zero
                  prevCanvasPos = Offset.Zero
                }
                change.consume()
              } else if (!isMultiTouch && activeLayer != null && !activeLayer.locked && activeLayer.visible &&
                currentActiveCanvasTool == ActiveCanvasTool.GRADIENT_FILL
              ) {
                val canvasPos = screenToCanvas(
                  change.position,
                  panOffset,
                  zoomScale,
                  canvasRotation,
                  paperWidth,
                  paperHeight,
                  isFlipped = currentCanvasFlipped
                )
                if (change.pressed) {
                  notifyDrawingActive(true)
                  if (gradientDragStart == null) {
                    gradientDragStart = canvasPos
                  }
                  gradientDragEnd = canvasPos
                  prevSinglePos = change.position
                  prevCanvasPos = canvasPos
                } else {
                  notifyDrawingActive(false)
                  val s = gradientDragStart
                  val e = gradientDragEnd ?: canvasPos
                  if (s != null && kotlin.math.hypot(e.x - s.x, e.y - s.y) >= 8f) {
                    val clipPoly = if (selectionSession.pathPoints.size >= 3) selectionSession.pathPoints else emptyList()
                    currentOnGradientFillCompleted(s, e, clipPoly)
                  }
                  gradientDragStart = null
                  gradientDragEnd = null
                  prevSinglePos = Offset.Zero
                  prevCanvasPos = Offset.Zero
                }
                change.consume()
              } else if (!isMultiTouch && activeLayer != null && !activeLayer.locked && activeLayer.visible) {
                // Drawing / Erasing Mode with 100% accurate coordinate alignment
                val rawCanvasPos = screenToCanvas(
                  change.position,
                  panOffset,
                  zoomScale,
                  canvasRotation,
                  paperWidth,
                  paperHeight,
                  isFlipped = currentCanvasFlipped
                )
                val guideSnapResult = if (!isEraser && currentGuideState.activeType != GuideType.NONE && currentGuideState.snapEnabled) {
                  PrecisionGuidesEngine.snapPoint(
                    point = rawCanvasPos,
                    state = currentGuideState,
                    strokeStart = if (activeStrokePoints.isNotEmpty()) strokeStartPos else rawCanvasPos,
                    lockedPerspectiveRayDir = lockedPerspectiveRayDir
                  )
                } else {
                  rawCanvasPos to null
                }
                val canvasPos = guideSnapResult.first
                if (guideSnapResult.second != null && lockedPerspectiveRayDir == null) {
                  lockedPerspectiveRayDir = guideSnapResult.second
                }

                if (isEraser) {
                  if (change.pressed) {
                    notifyDrawingActive(true)
                    eraseStrokesUnderPoint(
                      layer = activeLayer,
                      point = rawCanvasPos,
                      eraserRadius = (brushSize * 2.2f).coerceAtLeast(10f),
                      onStrokeErased = onStrokeErased
                    )
                    if (currentLiveSoundEnabled) {
                      AsmrSketchAudioGenerator.updateLiveStrokeState(
                        isTouching = true,
                        speedNorm = 0.55f,
                        pressure = 0.65f,
                        toolType = DrawingToolType.ERASER,
                        paperTexture = currentPaperTexture,
                        isStrokeStart = false,
                        volume = 0.55f,
                        holdMs = 150L
                      )
                    }
                  } else {
                    notifyDrawingActive(false)
                    if (currentLiveSoundEnabled) {
                      AsmrSketchAudioGenerator.pausePreviewSound()
                    }
                  }
                  change.consume()
                } else {
                  val isStylus = change.type == PointerType.Stylus
                  val nowMs = System.currentTimeMillis()
                  val stylusPressure = change.pressure.coerceIn(0.12f, 1.0f)

                  if (change.pressed) {
                    notifyDrawingActive(true)
                    if (activeStrokePoints.isEmpty()) {
                      strokeStartTimeMs = nowMs
                      lastPointTimeMs = nowMs
                      liveStrokeStartTime = strokeStartTimeMs
                      strokeStartPos = canvasPos
                      longPressDownScreenPos = change.position
                      if (currentGestureSettings.longPressEyedropper && !isEraser) {
                        longPressCandidateScreenPos = change.position
                      }
                      lockedPerspectiveRayDir = null
                      strokeMaxDist = 0f
                      lastRecordedPos = canvasPos
                      val startPressure = if (isStylus) stylusPressure else 0.42f
                      lastEstimatedPressure = startPressure
                      activeStrokePoints.add(StrokePoint(canvasPos, startPressure, strokeStartTimeMs))
                      if (currentLiveSoundEnabled) {
                        AsmrSketchAudioGenerator.updateLiveStrokeState(
                          isTouching = true,
                          speedNorm = 0.28f,
                          pressure = startPressure,
                          toolType = activePencil.toolType,
                          paperTexture = currentPaperTexture,
                          isStrokeStart = true,
                          volume = 0.65f,
                          holdMs = 180L
                        )
                      }
                    } else {
                      if (longPressCandidateScreenPos != null) {
                        val moveScreen = kotlin.math.hypot(
                          change.position.x - longPressDownScreenPos.x,
                          change.position.y - longPressDownScreenPos.y
                        )
                        if (moveScreen > 16f) {
                          longPressCandidateScreenPos = null
                        }
                      }
                      val dx = canvasPos.x - lastRecordedPos.x
                      val dy = canvasPos.y - lastRecordedPos.y
                      val distFromLast = kotlin.math.hypot(dx, dy)
                      val distFromStart = kotlin.math.hypot(canvasPos.x - strokeStartPos.x, canvasPos.y - strokeStartPos.y)
                      if (distFromStart > strokeMaxDist) {
                        strokeMaxDist = distFromStart
                      }

                      val minThresh = when (currentStabilizerStrength) {
                        com.example.model.StabilizerStrength.OFF -> 1.5f
                        com.example.model.StabilizerStrength.LIGHT -> 2.0f
                        com.example.model.StabilizerStrength.SMOOTH -> 2.6f
                        com.example.model.StabilizerStrength.STREAMLINE -> 3.2f
                      }
                      if (distFromLast >= minThresh) {
                        val dtMs = (nowMs - lastPointTimeMs).coerceAtLeast(4L)
                        val pressure = if (isStylus) {
                          stylusPressure
                        } else {
                          RealisticPencilEngine.estimateFingerPressure(
                            distPx = distFromLast,
                            dtMs = dtMs,
                            prevPressure = lastEstimatedPressure,
                            velocitySensitivity = activePencil.velocitySensitivity
                          )
                        }
                        lastEstimatedPressure = pressure
                        lastPointTimeMs = nowMs

                        val smoothedPos = if (currentGuideState.activeType != GuideType.NONE &&
                          currentGuideState.activeType != GuideType.FREE_SYMMETRY &&
                          currentGuideState.snapEnabled
                        ) {
                          canvasPos
                        } else {
                          val w = currentStabilizerStrength.weight
                          val smoothX = if (w > 0.05f) lastRecordedPos.x * w + canvasPos.x * (1f - w) else (lastRecordedPos.x * 0.20f + canvasPos.x * 0.80f)
                          val smoothY = if (w > 0.05f) lastRecordedPos.y * w + canvasPos.y * (1f - w) else (lastRecordedPos.y * 0.20f + canvasPos.y * 0.80f)
                          Offset(smoothX, smoothY)
                        }
                        activeStrokePoints.add(StrokePoint(smoothedPos, pressure, nowMs))
                        lastRecordedPos = smoothedPos
                        if (currentLiveSoundEnabled) {
                          val velNorm = (distFromLast / 28f).coerceIn(0.10f, 1.0f)
                          AsmrSketchAudioGenerator.updateLiveStrokeState(
                            isTouching = true,
                            speedNorm = velNorm,
                            pressure = pressure,
                            toolType = activePencil.toolType,
                            paperTexture = currentPaperTexture,
                            isStrokeStart = false,
                            volume = 0.65f,
                            holdMs = 160L
                          )
                        }
                      }
                    }
                    change.consume()
                  } else {
                    if (currentLiveSoundEnabled) {
                      AsmrSketchAudioGenerator.pausePreviewSound()
                    }
                    val durationMs = if (strokeStartTimeMs > 0L) System.currentTimeMillis() - strokeStartTimeMs else 0L
                    val isAccidentalTap = if (isStylus) {
                      activeStrokePoints.isEmpty()
                    } else {
                      (strokeMaxDist < 7.5f && durationMs < 300L) ||
                      (activeStrokePoints.size <= 2 && strokeMaxDist < 4.5f && durationMs < 450L) ||
                      (strokeMaxDist < 2.5f && durationMs < 600L)
                    }

                    if (!isAccidentalTap && activeStrokePoints.isNotEmpty()) {
                      val baseGrade = PencilPalette.getGrade(activePencil.code)
                      val snapshot = currentActiveBrushSnapshot ?: BrushParamSnapshot.fromGrade(activePencil)
                      val rawPoints = activeStrokePoints.toList()
                      val rawStroke = PencilStroke(
                        points = rawPoints,
                        color = brushColor,
                        width = brushSize * (activePencil.baseWidth / 4.0f),
                        opacity = brushOpacity * activePencil.baseOpacity,
                        pencilGrade = activePencil.code,
                        isEraser = false,
                        startTimeMs = strokeStartTimeMs,
                        taperStartOverride = if (kotlin.math.abs(activePencil.taperStart - baseGrade.taperStart) > 0.005f) activePencil.taperStart else null,
                        taperEndOverride = if (kotlin.math.abs(activePencil.taperEnd - baseGrade.taperEnd) > 0.005f) activePencil.taperEnd else null,
                        toothOverride = if (kotlin.math.abs(activePencil.toothSensitivity - baseGrade.toothSensitivity) > 0.005f) activePencil.toothSensitivity else null,
                        buildupOverride = if (kotlin.math.abs(activePencil.buildupRate - baseGrade.buildupRate) > 0.005f) activePencil.buildupRate else null,
                        brushSnapshot = snapshot
                      )

                      // Predictive Stroke: convert rough shapes when enabled & no precision guide active
                      val recognized = if (currentPredictiveStrokeEnabled &&
                        currentGuideState.activeType == GuideType.NONE &&
                        currentSymmetryMode == com.example.model.SymmetryMode.OFF &&
                        rawPoints.size >= 6
                      ) {
                        PredictiveStrokeRecognizer.recognize(rawPoints)
                      } else null

                      if (recognized != null) {
                        val cleanStroke = rawStroke.copy(
                          id = java.util.UUID.randomUUID().toString(),
                          points = recognized.points
                        )
                        currentOnPredictiveStrokeCompleted(rawStroke, cleanStroke)
                        currentOnPredictiveShapeRecognized(recognized.kind)
                      } else {
                        onStrokeCompleted(rawStroke)
                      }

                      // Free Symmetry arbitrary axis reflection
                      if (currentGuideState.activeType == GuideType.FREE_SYMMETRY) {
                        val reflectedPts = PrecisionGuidesEngine.reflectAcrossFreeAxis(
                          points = rawPoints,
                          axisCenter = currentGuideState.freeSymCenter,
                          axisAngleDeg = currentGuideState.freeSymAngleDeg
                        )
                        onStrokeCompleted(
                          rawStroke.copy(
                            id = java.util.UUID.randomUUID().toString(),
                            points = reflectedPts
                          )
                        )
                      } else if (currentSymmetryMode != com.example.model.SymmetryMode.OFF) {
                        val symmetricSets = com.example.model.SymmetryCalculator.computeSymmetricSets(
                          rawPoints,
                          currentSymmetryMode,
                          paperWidth,
                          paperHeight
                        )
                        for (symPts in symmetricSets) {
                          val symStroke = rawStroke.copy(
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
                    lockedPerspectiveRayDir = null
                    strokeMaxDist = 0f
                    lastRecordedPos = Offset.Zero
                    change.consume()
                  }
                }
              }

              if (!change.pressed) {
                notifyDrawingActive(false)
                longPressCandidateScreenPos = null
                isLongPressEyedropperActive = false
                if (isMultiTouch && !isImageEditMode) {
                  val gSettings = currentGestureSettings
                  val tapDuration = nowLoopMs - multiTouchStartMs
                  if (tapDuration in 1L..290L && multiTouchMovedPx <= 30f && multiTouchMaxCount >= 2) {
                    when (multiTouchMaxCount) {
                      3 -> if (gSettings.threeFingerTapRedo) {
                        pendingTwoFingerUndoJob?.cancel()
                        currentOnRedoClick()
                      }
                      2 -> {
                        val deltaSincePrev = nowLoopMs - lastTwoFingerTapUpMs
                        if (gSettings.twoFingerDoubleTapFit && deltaSincePrev in 40L..380L) {
                          pendingTwoFingerUndoJob?.cancel()
                          lastTwoFingerTapUpMs = 0L
                          currentOnFitClick()
                        } else {
                          lastTwoFingerTapUpMs = nowLoopMs
                          if (gSettings.twoFingerTapUndo) {
                            pendingTwoFingerUndoJob?.cancel()
                            if (gSettings.twoFingerDoubleTapFit) {
                              pendingTwoFingerUndoJob = gestureScope.launch {
                                kotlinx.coroutines.delay(260L)
                                currentOnUndoClick()
                              }
                            } else {
                              currentOnUndoClick()
                            }
                          }
                        }
                      }
                    }
                  }
                }
                multiTouchMaxCount = 0
                multiTouchMovedPx = 0f
                multiTouchStartPositions = emptyMap()
                isMultiTouch = false
                activeGuideHandle = GuideHandle.NONE
                isRotatingGuide = false
                lockedPerspectiveRayDir = null
                lockedAttemptNotified = false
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
              notifyDrawingActive(false)
              isMultiTouch = false
              activeGuideHandle = GuideHandle.NONE
              isRotatingGuide = false
              lockedPerspectiveRayDir = null
              lockedAttemptNotified = false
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
            scale(
              scaleX = if (isCanvasFlipped) -1f else 1f,
              scaleY = 1f,
              pivot = Offset(paperWidth / 2f, paperHeight / 2f)
            ) {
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
            // TEXTURED CANVAS PAPER BACKGROUND (Cached ImageBitmap — 60fps fast!)
            // =========================================================
            cachedPaperTextureBitmap?.let { texBmp ->
              drawImage(
                image = texBmp,
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(paperWidth.toInt(), paperHeight.toInt())
              )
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
                  color = Color(0x990E6B4F),
                  start = Offset(midX, 0f),
                  end = Offset(midX, paperHeight),
                  strokeWidth = 1.8f / zoomScale,
                  pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(12f / zoomScale, 8f / zoomScale))
                )
                drawCircle(color = Color(0xFF0E6B4F), radius = 4.5f / zoomScale, center = Offset(midX, paperHeight / 2f))
              }
              com.example.model.SymmetryMode.HORIZONTAL -> {
                val midY = paperHeight / 2f
                drawLine(
                  color = Color(0x990E6B4F),
                  start = Offset(0f, midY),
                  end = Offset(paperWidth, midY),
                  strokeWidth = 1.8f / zoomScale,
                  pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(12f / zoomScale, 8f / zoomScale))
                )
                drawCircle(color = Color(0xFF0E6B4F), radius = 4.5f / zoomScale, center = Offset(paperWidth / 2f, midY))
              }
              com.example.model.SymmetryMode.QUAD -> {
                val midX = paperWidth / 2f
                val midY = paperHeight / 2f
                drawLine(
                  color = Color(0x990E6B4F),
                  start = Offset(midX, 0f),
                  end = Offset(midX, paperHeight),
                  strokeWidth = 1.8f / zoomScale,
                  pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(12f / zoomScale, 8f / zoomScale))
                )
                drawLine(
                  color = Color(0x990E6B4F),
                  start = Offset(0f, midY),
                  end = Offset(paperWidth, midY),
                  strokeWidth = 1.8f / zoomScale,
                  pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(12f / zoomScale, 8f / zoomScale))
                )
                drawCircle(color = Color(0xFF0E6B4F), radius = 5f / zoomScale, center = Offset(midX, midY))
              }
              com.example.model.SymmetryMode.RADIAL_8 -> {
                val midX = paperWidth / 2f
                val midY = paperHeight / 2f
                for (angleDeg in listOf(0f, 45f, 90f, 135f)) {
                  rotate(angleDeg, Offset(midX, midY)) {
                    drawLine(
                      color = Color(0x88D97706),
                      start = Offset(midX, -paperHeight),
                      end = Offset(midX, paperHeight * 2f),
                      strokeWidth = 1.4f / zoomScale,
                      pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f / zoomScale, 8f / zoomScale))
                    )
                  }
                }
                drawCircle(
                  color = Color(0x88D97706),
                  radius = (paperWidth * 0.16f).coerceAtLeast(30f),
                  center = Offset(midX, midY),
                  style = Stroke(width = 1.2f / zoomScale, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f / zoomScale, 6f / zoomScale)))
                )
                drawCircle(color = Color(0xFFD97706), radius = 5f / zoomScale, center = Offset(midX, midY))
              }
              com.example.model.SymmetryMode.OFF -> {}
            }

            // Canvas Bounds Clipping: Drawings and images outside canvas are cleanly clipped
            val isDarkPaper = paperColor.luminance() < 0.35f
            clipRect(left = 0f, top = 0f, right = paperWidth, bottom = paperHeight) {
              if (soloMode && activeLayer != null) {
                // Keep visible tracing text guides visible even in Solo Mode so user can still trace!
                layers.reversed().filter { it.visible && it.type == LayerType.TEXT && it.isTracingGuide && it.id != activeLayer.id }.forEach { guideLayer ->
                  drawSingleLayerIsolated(this, guideLayer, currentTime, paperWidth, paperHeight, tracingTypefaceMap, textMeasurer, tracingFontFamilyMap, isDarkPaper, paperTexture = cachedEffectivePaperTexture)
                }
                drawSingleLayerIsolated(
                  this,
                  activeLayer,
                  currentTime,
                  paperWidth,
                  paperHeight,
                  tracingTypefaceMap,
                  textMeasurer,
                  tracingFontFamilyMap,
                  isDarkPaper,
                  cachedBitmap = if (selectionSession.hasSelection) null else cachedLayerBitmaps[activeLayer.id],
                  paperTexture = cachedEffectivePaperTexture,
                  selectionSession = if (selectionSession.hasSelection) selectionSession else null
                )
              } else {
                val units = LayerGroupOps.buildBottomToTopRenderUnits(layers, includeHidden = false)
                for (unit in units) {
                  when (unit) {
                    is LayerGroupOps.RenderUnit.Single -> {
                      val layer = unit.layer
                      val isSelTarget = selectionSession.hasSelection && layer.id == activeLayer?.id
                      val cf = if (layer.adjustment.hasColorFilter && layer.type == LayerType.DRAWING && (isSelTarget || layer.isAlphaLocked)) {
                        androidx.compose.ui.graphics.ColorFilter.colorMatrix(
                          androidx.compose.ui.graphics.ColorMatrix(LayerAdjustmentEngine.buildColorMatrix(layer.adjustment).array)
                        )
                      } else null
                      drawSingleLayerIsolated(
                        this,
                        layer,
                        currentTime,
                        paperWidth,
                        paperHeight,
                        tracingTypefaceMap,
                        textMeasurer,
                        tracingFontFamilyMap,
                        isDarkPaper,
                        cachedBitmap = if (isSelTarget) null else cachedLayerBitmaps[layer.id],
                        paperTexture = cachedEffectivePaperTexture,
                        selectionSession = if (isSelTarget) selectionSession else null,
                        colorFilterOverride = cf
                      )
                    }
                    is LayerGroupOps.RenderUnit.Group -> {
                      val grp = unit.group
                      val needsLayer = LayerGroupOps.needsOffscreenComposite(grp)
                      if (needsLayer) {
                        val grpPaint = androidx.compose.ui.graphics.Paint().apply {
                          alpha = grp.opacity.coerceIn(0f, 1f)
                          blendMode = grp.blendMode.composeBlendMode
                          if (grp.adjustment.hasColorFilter) {
                            colorFilter = androidx.compose.ui.graphics.ColorFilter.colorMatrix(
                              androidx.compose.ui.graphics.ColorMatrix(LayerAdjustmentEngine.buildColorMatrix(grp.adjustment).array)
                            )
                          }
                        }
                        val bounds = androidx.compose.ui.geometry.Rect(0f, 0f, paperWidth, paperHeight)
                        drawContext.canvas.saveLayer(bounds, grpPaint)
                        for (child in unit.childrenBottomToTop) {
                          val isSelTarget = selectionSession.hasSelection && child.id == activeLayer?.id
                          drawSingleLayerIsolated(
                            this,
                            child,
                            currentTime,
                            paperWidth,
                            paperHeight,
                            tracingTypefaceMap,
                            textMeasurer,
                            tracingFontFamilyMap,
                            isDarkPaper,
                            cachedBitmap = if (isSelTarget) null else cachedLayerBitmaps[child.id],
                            paperTexture = cachedEffectivePaperTexture,
                            selectionSession = if (isSelTarget) selectionSession else null
                          )
                        }
                        drawContext.canvas.restore()
                      } else {
                        for (child in unit.childrenBottomToTop) {
                          val isSelTarget = selectionSession.hasSelection && child.id == activeLayer?.id
                          drawSingleLayerIsolated(
                            this,
                            child,
                            currentTime,
                            paperWidth,
                            paperHeight,
                            tracingTypefaceMap,
                            textMeasurer,
                            tracingFontFamilyMap,
                            isDarkPaper,
                            cachedBitmap = if (isSelTarget) null else cachedLayerBitmaps[child.id],
                            paperTexture = cachedEffectivePaperTexture,
                            selectionSession = if (isSelTarget) selectionSession else null
                          )
                        }
                      }
                    }
                  }
                }
              }

              // Live drawing stroke (same transform space!)
              if (activeStrokePoints.isNotEmpty() && activeLayer != null && !isEraser) {
                val liveDuration = if (liveStrokeStartTime > 0L) System.currentTimeMillis() - liveStrokeStartTime else 0L
                val shouldRenderLive = activeStrokePoints.size >= 2 || liveDuration >= 280L
                if (shouldRenderLive) {
                  val baseGrade = PencilPalette.getGrade(activePencil.code)
                  val liveStroke = PencilStroke(
                    points = activeStrokePoints.toList(),
                    color = brushColor,
                    width = brushSize * (activePencil.baseWidth / 4.0f),
                    opacity = brushOpacity * activePencil.baseOpacity,
                    pencilGrade = activePencil.code,
                    isEraser = false,
                    taperStartOverride = if (kotlin.math.abs(activePencil.taperStart - baseGrade.taperStart) > 0.005f) activePencil.taperStart else null,
                    taperEndOverride = if (kotlin.math.abs(activePencil.taperEnd - baseGrade.taperEnd) > 0.005f) activePencil.taperEnd else null,
                    toothOverride = if (kotlin.math.abs(activePencil.toothSensitivity - baseGrade.toothSensitivity) > 0.005f) activePencil.toothSensitivity else null,
                    buildupOverride = if (kotlin.math.abs(activePencil.buildupRate - baseGrade.buildupRate) > 0.005f) activePencil.buildupRate else null,
                    brushSnapshot = currentActiveBrushSnapshot ?: BrushParamSnapshot.fromGrade(activePencil)
                  )
                  val liveBlend = if (activeLayer.isAlphaLocked && activeLayer.strokes.isNotEmpty()) androidx.compose.ui.graphics.BlendMode.SrcAtop else androidx.compose.ui.graphics.BlendMode.SrcOver
                  drawSharpPencilStroke(this, liveStroke, activeLayer.opacity, blendMode = liveBlend, paperTexture = cachedEffectivePaperTexture)

                  // Live Free Symmetry Mirror Rendering
                  if (guideState.activeType == GuideType.FREE_SYMMETRY) {
                    val reflectedPts = PrecisionGuidesEngine.reflectAcrossFreeAxis(
                      points = activeStrokePoints.toList(),
                      axisCenter = guideState.freeSymCenter,
                      axisAngleDeg = guideState.freeSymAngleDeg
                    )
                    drawSharpPencilStroke(this, liveStroke.copy(points = reflectedPts), activeLayer.opacity, blendMode = liveBlend, paperTexture = cachedEffectivePaperTexture)
                  } else if (symmetryMode != com.example.model.SymmetryMode.OFF) {
                    val symmetricSets = com.example.model.SymmetryCalculator.computeSymmetricSets(
                      activeStrokePoints.toList(),
                      symmetryMode,
                      paperWidth,
                      paperHeight
                    )
                    for (symPts in symmetricSets) {
                      val symStroke = liveStroke.copy(points = symPts)
                      drawSharpPencilStroke(this, symStroke, activeLayer.opacity, blendMode = liveBlend, paperTexture = cachedEffectivePaperTexture)
                    }
                  }
                }
              }

              // Live Lasso Fill translucent preview polygon
              if (lassoFillPoints.size >= 2) {
                val lassoPath = Path().apply {
                  moveTo(lassoFillPoints.first().x, lassoFillPoints.first().y)
                  for (i in 1 until lassoFillPoints.size) {
                    lineTo(lassoFillPoints[i].x, lassoFillPoints[i].y)
                  }
                  close()
                }
                drawPath(path = lassoPath, color = brushColor.copy(alpha = (brushOpacity * 0.45f).coerceIn(0.12f, 0.55f)))
                drawPath(
                  path = lassoPath,
                  color = Color(0xFF0E6B4F),
                  style = Stroke(
                    width = (2.0f / zoomScale.coerceAtLeast(0.2f)),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f / zoomScale.coerceAtLeast(0.2f), 7f / zoomScale.coerceAtLeast(0.2f)))
                  )
                )
              }

              // Live Gradient Fill drag preview
              val gStart = gradientDragStart
              val gEnd = gradientDragEnd
              if (gStart != null && gEnd != null && kotlin.math.hypot(gEnd.x - gStart.x, gEnd.y - gStart.y) >= 8f) {
                val stops = gradientFillConfig.toStops()
                val previewBrush = if (gradientFillConfig.type == GradientFillType.LINEAR) {
                  Brush.linearGradient(
                    colorStops = stops.map { it.position to Color(it.colorArgb) }.toTypedArray(),
                    start = gStart,
                    end = gEnd
                  )
                } else {
                  Brush.radialGradient(
                    colorStops = stops.map { it.position to Color(it.colorArgb) }.toTypedArray(),
                    center = gStart,
                    radius = kotlin.math.hypot(gEnd.x - gStart.x, gEnd.y - gStart.y).coerceAtLeast(8f)
                  )
                }
                drawRect(brush = previewBrush, topLeft = Offset.Zero, size = Size(paperWidth, paperHeight), alpha = brushOpacity.coerceIn(0.15f, 0.85f))
                drawLine(
                  color = Color(0xFF0E6B4F),
                  start = gStart,
                  end = gEnd,
                  strokeWidth = 2.4f / zoomScale.coerceAtLeast(0.2f),
                  pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f / zoomScale.coerceAtLeast(0.2f), 6f / zoomScale.coerceAtLeast(0.2f)))
                )
                drawCircle(color = Color.White, radius = 9f / zoomScale.coerceAtLeast(0.2f), center = gStart)
                drawCircle(color = Color(0xFF0E6B4F), radius = 5f / zoomScale.coerceAtLeast(0.2f), center = gStart)
                drawCircle(color = Color.White, radius = 9f / zoomScale.coerceAtLeast(0.2f), center = gEnd)
                drawCircle(color = Color(0xFFD97706), radius = 5f / zoomScale.coerceAtLeast(0.2f), center = gEnd)
              }
            }

            // Precision Guide Overlay (never exported to PNG or video!)
            if (guideState.activeType != GuideType.NONE && guideState.isVisible) {
              drawPrecisionGuideOverlay(
                state = guideState,
                paperWidth = paperWidth,
                paperHeight = paperHeight,
                zoomScale = zoomScale
              )
            }

            // Sketchbook Frame Overlay (Ring-Bound metal coils or Washi Tape corner strips)
            if (paperFrameStyle != com.example.model.PaperFrameStyle.NONE) {
              StudioSceneRenderer.drawPaperFrameToDrawScope(
                drawScope = this,
                left = 0f,
                top = 0f,
                width = paperWidth,
                height = paperHeight,
                frameStyle = paperFrameStyle
              )
            }

            // Selection & Transform Lasso / Rect / Bounding Box Overlay
            if (currentSelectionMode != SelectionMode.OFF) {
              SelectionTransformEngine.drawSelectionOverlay(
                ds = this,
                mode = currentSelectionMode,
                session = selectionSession,
                zoomScale = zoomScale
              )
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
                  color = Color(0xFF0E6B4F),
                  topLeft = Offset(centerX - targetW / 2f, centerY - targetH / 2f),
                  size = Size(targetW, targetH),
                  style = Stroke(width = 2.5f / zoomScale)
                )

                // Rotation Stick & Handle at top
                val rotStickY = centerY - targetH / 2f - 40f / zoomScale
                drawLine(
                  color = Color(0xFF0E6B4F),
                  start = Offset(centerX, centerY - targetH / 2f),
                  end = Offset(centerX, rotStickY),
                  strokeWidth = 2f / zoomScale
                )
                drawCircle(color = Color(0xFF0E6B4F), radius = 10f / zoomScale, center = Offset(centerX, rotStickY))
                drawCircle(color = Color.White, radius = 6f / zoomScale, center = Offset(centerX, rotStickY))

                // 4 Interactive Corner Handles
                val corners = listOf(
                  Offset(centerX - targetW / 2f, centerY - targetH / 2f),
                  Offset(centerX + targetW / 2f, centerY - targetH / 2f),
                  Offset(centerX - targetW / 2f, centerY + targetH / 2f),
                  Offset(centerX + targetW / 2f, centerY + targetH / 2f)
                )
                corners.forEach { corner ->
                  drawCircle(color = Color(0xFF0E6B4F), radius = 10f / zoomScale, center = corner)
                  drawCircle(color = Color.White, radius = 7f / zoomScale, center = corner)
                  drawCircle(color = Color(0xFF0E6B4F), radius = 3.5f / zoomScale, center = corner)
                }

                // Center crosshair
                drawLine(
                  color = Color(0x880E6B4F),
                  start = Offset(centerX - 10f / zoomScale, centerY),
                  end = Offset(centerX + 10f / zoomScale, centerY),
                  strokeWidth = 1.5f / zoomScale
                )
                drawLine(
                  color = Color(0x880E6B4F),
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
          tint = if (canUndo) Color(0xFF0E6B4F) else Color(0xFFE5DDD0),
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
          .background(Color(0xF5FFFFFF))
          .border(1.dp, Color(0xFF0E6B4F), RoundedCornerShape(16.dp))
          .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text(
            "কোণ ধরে টানুন বা বাটনে চাপুন",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF17352B)
          )
          Text(
            "${(activeLayer.imageScale * 100).toInt()}%",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier
              .background(Color(0xFF0E6B4F), RoundedCornerShape(6.dp))
              .padding(horizontal = 6.dp, vertical = 2.dp)
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Box(
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(10.dp))
              .background(Color(0xFFF3EEE3))
              .clickable {
                val newS = (activeLayer.imageScale * 0.90f).coerceIn(0.1f, 6.0f)
                onUpdateImageTransform(activeLayer.imageOffsetX, activeLayer.imageOffsetY, newS, activeLayer.imageRotation)
              }
              .padding(horizontal = 8.dp, vertical = 6.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
              Icon(Icons.Default.ZoomOut, contentDescription = "ছোট করুন", tint = Color(0xFF17352B), modifier = Modifier.size(14.dp))
              Text("ছোট", fontSize = 11.sp, color = Color(0xFF17352B), fontWeight = FontWeight.Bold)
            }
          }

          Box(
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(10.dp))
              .background(Color(0xFFF3EEE3))
              .clickable {
                val newS = (activeLayer.imageScale * 1.10f).coerceIn(0.1f, 6.0f)
                onUpdateImageTransform(activeLayer.imageOffsetX, activeLayer.imageOffsetY, newS, activeLayer.imageRotation)
              }
              .padding(horizontal = 8.dp, vertical = 6.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
              Icon(Icons.Default.ZoomIn, contentDescription = "বড় করুন", tint = Color(0xFF17352B), modifier = Modifier.size(14.dp))
              Text("বড়", fontSize = 11.sp, color = Color(0xFF17352B), fontWeight = FontWeight.Bold)
            }
          }

          Box(
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(10.dp))
              .background(Color(0xFFF3EEE3))
              .clickable {
                val newRot = (activeLayer.imageRotation + 90f) % 360f
                onUpdateImageTransform(activeLayer.imageOffsetX, activeLayer.imageOffsetY, activeLayer.imageScale, newRot)
              }
              .padding(horizontal = 8.dp, vertical = 6.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
              Icon(Icons.Default.RotateRight, contentDescription = "ঘোরান", tint = Color(0xFF17352B), modifier = Modifier.size(14.dp))
              Text("ঘোরান", fontSize = 11.sp, color = Color(0xFF17352B), fontWeight = FontWeight.Bold)
            }
          }

          Box(
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(10.dp))
              .background(Color(0xFFF3EEE3))
              .clickable {
                onUpdateImageTransform(0f, 0f, activeLayer.imageScale, activeLayer.imageRotation)
              }
              .padding(horizontal = 8.dp, vertical = 6.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
              Icon(Icons.Default.CenterFocusStrong, contentDescription = "মাঝে আনুন", tint = Color(0xFF17352B), modifier = Modifier.size(14.dp))
              Text("মাঝে", fontSize = 11.sp, color = Color(0xFF17352B), fontWeight = FontWeight.Bold)
            }
          }

          Box(
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(10.dp))
              .background(Color(0xFFFEF3E2))
              .clickable(onClick = onOpenImageTransformDialog)
              .padding(horizontal = 8.dp, vertical = 6.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
              Icon(Icons.Default.Tune, contentDescription = "স্লাইডার", tint = Color(0xFFD97706), modifier = Modifier.size(14.dp))
              Text("স্লাইডার", fontSize = 11.sp, color = Color(0xFFD97706), fontWeight = FontWeight.Bold)
            }
          }

          Box(
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(10.dp))
              .background(Color(0xFF0E6B4F))
              .clickable(onClick = onExitImageEditMode)
              .padding(horizontal = 10.dp, vertical = 6.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
              Icon(Icons.Default.Check, contentDescription = "সম্পন্ন", tint = Color.White, modifier = Modifier.size(14.dp))
              Text("সম্পন্ন", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
          }
        }
      }
    }

    // 3b. Active Eyedropper Mode Banner & Floating Live Color Loupe (also shown on long-press eyedropper)
    if (isEyedropperMode || isLongPressEyedropperActive) {
      if (isEyedropperMode) {
        Box(
          modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(top = 10.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xF217352B))
            .border(1.dp, Color(0xFF0E6B4F), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
          Text(
            text = "রঙ তুলতে ক্যানভাসে স্পর্শ করে টানুন",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
          )
        }
      }
      val touch = eyedropperTouchPos
      val sampled = eyedropperColor
      if (touch != null && sampled != null) {
        val hex = String.format("#%06X", 0xFFFFFF and sampled.toArgb())
        Row(
          modifier = Modifier
            .offset {
              IntOffset(
                x = (touch.x - 110f).toInt().coerceAtLeast(12),
                y = (touch.y - 165f).toInt().coerceAtLeast(12)
              )
            }
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xF00F172A))
            .border(2.dp, Color.White, RoundedCornerShape(22.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Box(
            modifier = Modifier
              .size(28.dp)
              .clip(CircleShape)
              .background(sampled)
              .border(2.dp, Color.White, CircleShape)
          )
          Text(
            text = hex,
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White
          )
        }
      }
    }

    // 3c. Selection & Transform Floating Top Mode Pill and Bottom Action Bar
    if (selectionMode != SelectionMode.OFF) {
      val clipboardReady = com.example.model.SketchClipboard.hasContent()
      SelectionModeTopPill(
        selectionMode = selectionMode,
        selectedCount = selectionSession.selectedStrokeIds.size,
        hasClipboard = clipboardReady,
        onPaste = if (clipboardReady && activeLayer != null && activeLayer.type == LayerType.DRAWING && !activeLayer.locked) {
          {
            val pasted = com.example.model.SketchClipboard.instantiateForPaste(28f)
            if (!pasted.isNullOrEmpty()) {
              val before = activeLayer.strokes.toList()
              val after = before + pasted
              onApplySelectionBatch(activeLayer.id, before, after)
              val pastedIds = pasted.map { it.id }.toSet()
              onRecordPasteEvent(activeLayer.id, pasted.map { it.id })
              selectionSession = SelectionSessionState(
                selectedStrokeIds = pastedIds,
                baseBounds = SelectionTransformEngine.computeBounds(after, pastedIds)
              )
              onSelectionMessage("${toBanglaDigits(pasted.size)}টি অংশ বসানো হয়েছে — সরিয়ে প্রয়োগ করুন")
            }
          }
        } else null,
        onSelectMode = { onSelectionModeChange(it) },
        onClose = {
          selectionSession = SelectionSessionState()
          onSelectionModeChange(SelectionMode.OFF)
        },
        modifier = Modifier
          .align(Alignment.TopCenter)
          .padding(top = 10.dp)
      )
      if (selectionSession.hasSelection && activeLayer != null && activeLayer.type == LayerType.DRAWING) {
        SelectionTransformBottomBar(
          onFlipH = { selectionSession = selectionSession.copy(isFlippedH = !selectionSession.isFlippedH) },
          onFlipV = { selectionSession = selectionSession.copy(isFlippedV = !selectionSession.isFlippedV) },
          onCut = {
            val before = activeLayer.strokes.toList()
            val (after, cutCount) = SelectionTransformEngine.cutSelectionToClipboard(
              strokes = before,
              session = selectionSession,
              sourceLayerName = activeLayer.name
            )
            if (cutCount > 0) {
              onApplySelectionBatch(activeLayer.id, before, after)
              onSelectionMessage("${toBanglaDigits(cutCount)}টি অংশ কাটা হয়েছে — অন্য লেয়ার বা ড্রাফটে বসাতে পারবেন")
            }
            selectionSession = SelectionSessionState()
          },
          onCopy = {
            val count = SelectionTransformEngine.copySelectionToClipboard(
              strokes = activeLayer.strokes.toList(),
              session = selectionSession,
              sourceLayerName = activeLayer.name
            )
            if (count > 0) {
              onSelectionMessage("${toBanglaDigits(count)}টি অংশ কপি হয়েছে")
            }
          },
          hasClipboard = clipboardReady,
          onPaste = {
            val pasted = com.example.model.SketchClipboard.instantiateForPaste(28f)
            if (!pasted.isNullOrEmpty()) {
              val before = activeLayer.strokes.toList()
              val after = before + pasted
              onApplySelectionBatch(activeLayer.id, before, after)
              val pastedIds = pasted.map { it.id }.toSet()
              onRecordPasteEvent(activeLayer.id, pasted.map { it.id })
              selectionSession = SelectionSessionState(
                selectedStrokeIds = pastedIds,
                baseBounds = SelectionTransformEngine.computeBounds(after, pastedIds)
              )
            }
          },
          onPasteToNewLayer = {
            val pasted = com.example.model.SketchClipboard.instantiateForPaste(28f)
            if (!pasted.isNullOrEmpty()) {
              onPasteToNewLayer(pasted)
              selectionSession = SelectionSessionState()
              onSelectionModeChange(SelectionMode.OFF)
            }
          },
          onDuplicate = {
            val before = activeLayer.strokes.toList()
            val (after, newSel) = SelectionTransformEngine.duplicateSelectedStrokes(before, selectionSession)
            onApplySelectionBatch(activeLayer.id, before, after)
            selectionSession = newSel
          },
          onDelete = {
            val before = activeLayer.strokes.toList()
            val after = before.filterNot { it.id in selectionSession.selectedStrokeIds }
            onApplySelectionBatch(activeLayer.id, before, after)
            selectionSession = SelectionSessionState()
          },
          onCancel = { selectionSession = SelectionSessionState() },
          onApply = {
            if (selectionSession.hasTransformDelta) {
              val before = activeLayer.strokes.toList()
              val after = before.map { s ->
                if (s.id in selectionSession.selectedStrokeIds) {
                  SelectionTransformEngine.transformStroke(s, selectionSession)
                } else s
              }
              onApplySelectionBatch(activeLayer.id, before, after)
            }
            selectionSession = SelectionSessionState()
            onSelectionModeChange(SelectionMode.OFF)
          },
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 14.dp, start = 12.dp, end = 12.dp)
        )
      }
    }

    // 3d. Precision Guide Floating Pill (hide/show, snap toggle, perspective grid toggle, live rotation angle)
    if (guideState.activeType != GuideType.NONE) {
      ActiveGuideFloatingPill(
        state = guideState,
        isRotating = isRotatingGuide,
        onToggleVisible = { onGuideStateChange(guideState.copy(isVisible = !guideState.isVisible)) },
        onToggleSnap = { onGuideStateChange(guideState.copy(snapEnabled = !guideState.snapEnabled)) },
        onTogglePerspectiveGrid = { onGuideStateChange(guideState.copy(showPerspectiveGrid = !guideState.showPerspectiveGrid)) },
        onClose = { onGuideStateChange(guideState.copy(activeType = GuideType.NONE)) },
        modifier = Modifier
          .align(Alignment.TopCenter)
          .padding(top = if (selectionMode != SelectionMode.OFF || isImageEditMode || isEyedropperMode) 58.dp else 10.dp)
      )
    }

    // 4. Floating Zoom & Rotation Controls (Far Top-Right Corner)
    Row(
      modifier = Modifier
        .align(Alignment.TopEnd)
        .padding(top = 8.dp, end = 10.dp)
        .clip(RoundedCornerShape(20.dp))
        .background(Color(0xF0FFFFFF))
        .border(1.dp, Color(0xFFE5DDD0), RoundedCornerShape(20.dp))
        .padding(horizontal = 6.dp, vertical = 3.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      if (kotlin.math.abs(canvasRotation) > 0.5f) {
        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFFEF3E2))
            .clickable { onTransformChange(zoomScale, panOffset, 0f) }
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag("straighten_canvas_pill")
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(Icons.Default.Refresh, contentDescription = "সোজা করুন", tint = Color(0xFFD97706), modifier = Modifier.size(13.dp))
            Text(
              text = "সোজা করুন ${canvasRotation.toInt()}°",
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              color = Color(0xFFD97706)
            )
          }
        }
      }

      Box(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .size(30.dp)
          .clip(CircleShape)
          .clickable {
            val newZoom = (zoomScale / 1.35f).coerceIn(0.10f, 15.0f)
            onTransformChange(newZoom, panOffset, canvasRotation)
          },
        contentAlignment = Alignment.Center
      ) {
        Icon(Icons.Default.Remove, contentDescription = "ছোট করুন", tint = Color(0xFF17352B), modifier = Modifier.size(17.dp))
      }

      Text(
        text = "${(zoomScale * 100).toInt()}%",
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = Color(0xFF17352B),
        modifier = Modifier
          .clickable {
            onTransformChange(1.0f, Offset(24f, 32f), 0f)
          }
          .padding(horizontal = 4.dp)
      )

      Box(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .size(30.dp)
          .clip(CircleShape)
          .clickable {
            val newZoom = (zoomScale * 1.35f).coerceIn(0.10f, 15.0f)
            onTransformChange(newZoom, panOffset, canvasRotation)
          },
        contentAlignment = Alignment.Center
      ) {
        Icon(Icons.Default.Add, contentDescription = "বড় করুন", tint = Color(0xFF17352B), modifier = Modifier.size(17.dp))
      }

      Box(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .clip(RoundedCornerShape(12.dp))
          .background(Color(0xFFF3EEE3))
          .clickable { onFitClick() }
          .padding(horizontal = 8.dp, vertical = 4.dp)
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
          Icon(Icons.Default.CropFree, contentDescription = "ফিট করুন", tint = Color(0xFF17352B), modifier = Modifier.size(13.dp))
          Text("ফিট", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF17352B))
        }
      }

      Box(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .clip(RoundedCornerShape(12.dp))
          .background(if (isPanMode) Color(0xFF0E6B4F) else Color(0xFFF3EEE3))
          .clickable { onTogglePanMode(!isPanMode) }
          .padding(horizontal = 8.dp, vertical = 4.dp)
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
          Icon(
            Icons.Default.PanTool,
            contentDescription = "প্যান মোড",
            tint = if (isPanMode) Color.White else Color(0xFF17352B),
            modifier = Modifier.size(13.dp)
          )
          Text(
            if (isPanMode) "সরানো" else "মুভ",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (isPanMode) Color.White else Color(0xFF17352B)
          )
        }
      }

      Box(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .clip(RoundedCornerShape(12.dp))
          .background(if (isLiveCanvasSoundEnabled) Color(0xFFE1F2EC) else Color(0xFFF3EEE3))
          .clickable { onToggleLiveCanvasSound(!isLiveCanvasSoundEnabled) }
          .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = if (isLiveCanvasSoundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
          contentDescription = if (isLiveCanvasSoundEnabled) "লাইভ সাউন্ড বন্ধ করুন" else "লাইভ সাউন্ড চালু করুন",
          tint = if (isLiveCanvasSoundEnabled) Color(0xFF0E6B4F) else Color(0xFF6B7A72),
          modifier = Modifier.size(16.dp)
        )
      }
    }
  }
}
