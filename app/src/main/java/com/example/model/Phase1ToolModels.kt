package com.example.model

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import java.util.UUID
import kotlin.math.pow

/**
 * Top-level canvas interaction mode while keeping the bottom dock at exactly 6 tools.
 */
enum class ActiveCanvasTool(val labelBn: String) {
  BRUSH("ব্রাশ"),
  ERASER("মুছনি"),
  VISIBLE_ERASER("ডাস্টার মুছনি"),
  FLOOD_FILL("বালতি ভরাট"),
  LASSO_FILL("ল্যাসো ভরাট"),
  GRADIENT_FILL("গ্রেডিয়েন্ট")
}

// =====================================================================
// A) FILL TOOLS MODELS
// =====================================================================

enum class FillOpKind {
  FLOOD,
  LASSO,
  GRADIENT
}

enum class GradientFillType(val labelBn: String) {
  LINEAR("লিনিয়ার"),
  RADIAL("রেডিয়াল")
}

data class GradientStopData(
  val position: Float, // 0f..1f
  val colorArgb: Int
)

data class FloodFillConfig(
  val tolerance: Int = 32,          // 0..100
  val contiguous: Boolean = true,   // true = "শুধু ছোঁয়া জায়গা"
  val gapClosePx: Int = 1           // 0..5 px
)

data class GradientFillConfig(
  val type: GradientFillType = GradientFillType.LINEAR,
  val startColorArgb: Int = Color(0xFF0E6B4F).toArgb(),
  val endColorArgb: Int = Color(0x000E6B4F).toArgb(),
  val useMiddleStop: Boolean = false,
  val middleColorArgb: Int = Color(0xFFD97706).toArgb(),
  val middleStopPos: Float = 0.5f
) {
  fun toStops(): List<GradientStopData> = if (useMiddleStop) {
    listOf(
      GradientStopData(0f, startColorArgb),
      GradientStopData(middleStopPos.coerceIn(0.1f, 0.9f), middleColorArgb),
      GradientStopData(1f, endColorArgb)
    )
  } else {
    listOf(
      GradientStopData(0f, startColorArgb),
      GradientStopData(1f, endColorArgb)
    )
  }
}

data class FavoriteGradientPreset(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val config: GradientFillConfig
)

/**
 * Timestamped fill operation stored directly on a PencilStroke so fills live
 * inside the exact same layer stack, undo history, draft JSON, and video timeline.
 */
data class FillOperationData(
  val kind: FillOpKind,
  val sourceWidth: Float,
  val sourceHeight: Float,
  val tapX: Float = 0f,
  val tapY: Float = 0f,
  // Flood fill lossless anti-aliased PNG mask encoded as Base64 (self-contained in drafts & recovery snapshots)
  val maskPngBase64: String? = null,
  // Gradient fill geometry
  val gradientType: GradientFillType = GradientFillType.LINEAR,
  val gradStartX: Float = 0f,
  val gradStartY: Float = 0f,
  val gradEndX: Float = 0f,
  val gradEndY: Float = 0f,
  val gradStops: List<GradientStopData> = emptyList(),
  // Optional selection polygon clipping gradient fills to an active lasso/rectangle selection
  val clipPolygon: List<Offset> = emptyList(),
  // Alpha-lock flag captured at fill time so video replay matches canvas identically
  val respectAlphaLock: Boolean = false
)

// =====================================================================
// B) PRECISION GUIDES MODELS
// =====================================================================

enum class GuideType(val labelBn: String) {
  NONE("বন্ধ"),
  STRAIGHT_RULER("সোজা রুলার"),
  CIRCLE("বৃত্ত রুলার"),
  ELLIPSE("উপবৃত্ত রুলার"),
  CURVE_BEZIER("বক্র রুলার"),
  PERSPECTIVE_1PT("১-পয়েন্ট"),
  PERSPECTIVE_2PT("২-পয়েন্ট"),
  PERSPECTIVE_3PT("৩-পয়েন্ট"),
  FREE_SYMMETRY("মুক্ত সিমেট্রি")
}

data class PrecisionGuideState(
  val activeType: GuideType = GuideType.NONE,
  val isVisible: Boolean = true,
  val snapEnabled: Boolean = true,
  val showPerspectiveGrid: Boolean = true,
  // Straight ruler (center + angle in degrees)
  val rulerCenter: Offset = Offset(540f, 960f),
  val rulerAngleDeg: Float = 0f,
  // Circle & Ellipse guide
  val circleCenter: Offset = Offset(540f, 960f),
  val circleRadius: Float = 280f,
  val ellipseCenter: Offset = Offset(540f, 960f),
  val ellipseRx: Float = 320f,
  val ellipseRy: Float = 200f,
  val ellipseAngleDeg: Float = 0f,
  // Cubic Bézier curve ruler
  val bezierP0: Offset = Offset(180f, 1100f),
  val bezierP1: Offset = Offset(400f, 680f),
  val bezierP2: Offset = Offset(680f, 1220f),
  val bezierP3: Offset = Offset(900f, 780f),
  // Perspective vanishing points (1, 2, 3 point)
  val vp1: Offset = Offset(540f, 660f),
  val vp2: Offset = Offset(90f, 660f),
  val vp3: Offset = Offset(990f, 660f),
  val vpTop: Offset = Offset(540f, 120f),
  // Free symmetry arbitrary axis (center + angle in degrees)
  val freeSymCenter: Offset = Offset(540f, 960f),
  val freeSymAngleDeg: Float = 90f,
  val initializedForSize: Boolean = false
) {
  fun ensureInitialized(paperWidth: Float, paperHeight: Float): PrecisionGuideState {
    if (initializedForSize) return this
    val cx = paperWidth / 2f
    val cy = paperHeight / 2f
    val minDim = minOf(paperWidth, paperHeight)
    return copy(
      rulerCenter = Offset(cx, cy),
      circleCenter = Offset(cx, cy),
      circleRadius = minDim * 0.28f,
      ellipseCenter = Offset(cx, cy),
      ellipseRx = minDim * 0.34f,
      ellipseRy = minDim * 0.20f,
      bezierP0 = Offset(paperWidth * 0.16f, paperHeight * 0.60f),
      bezierP1 = Offset(paperWidth * 0.36f, paperHeight * 0.34f),
      bezierP2 = Offset(paperWidth * 0.64f, paperHeight * 0.70f),
      bezierP3 = Offset(paperWidth * 0.84f, paperHeight * 0.42f),
      vp1 = Offset(cx, paperHeight * 0.42f),
      vp2 = Offset(paperWidth * 0.10f, paperHeight * 0.42f),
      vp3 = Offset(paperWidth * 0.90f, paperHeight * 0.42f),
      vpTop = Offset(cx, paperHeight * 0.10f),
      freeSymCenter = Offset(cx, cy),
      freeSymAngleDeg = 90f,
      initializedForSize = true
    )
  }
}

// =====================================================================
// C) CUSTOM BRUSH & SNAPSHOT MODELS
// =====================================================================

enum class PressureCurvePreset(val labelBn: String, val controlY: List<Float>) {
  SOFT("নরম", listOf(0.45f, 0.75f, 0.92f)),
  NORMAL("স্বাভাবিক", listOf(0.25f, 0.50f, 0.75f)),
  HARD("শক্ত", listOf(0.10f, 0.28f, 0.60f)),
  OFF("বন্ধ", listOf(1.0f, 1.0f, 1.0f))
}

/**
 * Full immutable snapshot of brush parameters attached to every recorded stroke
 * so editing/deleting a custom brush never alters existing artwork or recordings.
 */
data class BrushParamSnapshot(
  val baseToolType: DrawingToolType = DrawingToolType.PENCIL,
  val baseWidth: Float = 4.2f,
  val baseOpacity: Float = 0.85f,
  val flow: Float = 1.0f,              // 0.1..1.0
  val spacing: Float = 0.22f,          // 0.05..1.5
  val scatter: Float = 0.0f,           // 0.0..1.0
  val rotationDeg: Float = 0.0f,       // 0..180
  val taperStart: Float = 0.14f,       // 0..0.44
  val taperEnd: Float = 0.22f,         // 0..0.44
  val toothSensitivity: Float = 0.65f, // 0..1 (paper texture strength)
  val buildupRate: Float = 0.72f,      // 0.15..1
  val velocitySensitivity: Float = 0.65f,
  // Calligraphy nib parameters (0..90 deg angle, ratio 0.12..1.0 for flat qalam edge)
  val nibAngleDeg: Float = 45f,
  val nibWidthRatio: Float = 1.0f,     // 1.0 = round nib, < 0.85 = flat/chisel qalam nib
  val pressurePreset: PressureCurvePreset = PressureCurvePreset.NORMAL,
  val pressureControlY: List<Float> = listOf(0.25f, 0.50f, 0.75f), // 3 draggable points
  val pressureToSize: Boolean = true,
  val pressureToOpacity: Boolean = false,
  val isCustomBrush: Boolean = false,
  val customBrushName: String? = null
) {
  /**
   * Evaluates the 3-point smooth pressure response curve (input 0..1 -> output 0..1).
   */
  fun evalPressure(rawPressure: Float): Float {
    if (pressurePreset == PressureCurvePreset.OFF) return 1.0f
    val x = rawPressure.coerceIn(0f, 1f)
    val c1 = (pressureControlY.getOrNull(0) ?: 0.25f).coerceIn(0.05f, 1f)
    val c2 = (pressureControlY.getOrNull(1) ?: 0.50f).coerceIn(0.05f, 1f)
    val c3 = (pressureControlY.getOrNull(2) ?: 0.75f).coerceIn(0.05f, 1f)
    return when {
      x <= 0.25f -> {
        val t = x / 0.25f
        0.04f + (c1 - 0.04f) * t
      }
      x <= 0.50f -> {
        val t = (x - 0.25f) / 0.25f
        c1 + (c2 - c1) * t
      }
      x <= 0.75f -> {
        val t = (x - 0.50f) / 0.25f
        c2 + (c3 - c2) * t
      }
      else -> {
        val t = (x - 0.75f) / 0.25f
        c3 + (1.0f - c3) * t.pow(0.85f)
      }
    }.coerceIn(0.05f, 1.0f)
  }

  val usesCalligraphyNib: Boolean
    get() = nibWidthRatio < 0.88f

  companion object {
    fun fromGrade(grade: PencilGrade): BrushParamSnapshot {
      val isFlatCallig = grade.toolType == DrawingToolType.DIP_PEN ||
        grade.toolType == DrawingToolType.BRUSH_PEN ||
        grade.toolType == DrawingToolType.FLAT_BRISTLE ||
        grade.toolType == DrawingToolType.METALLIC_GOLD_PEN
      return BrushParamSnapshot(
        baseToolType = grade.toolType,
        baseWidth = grade.baseWidth,
        baseOpacity = grade.baseOpacity,
        flow = 1.0f,
        spacing = if (isFlatCallig) 0.14f else 0.22f,
        scatter = 0f,
        rotationDeg = 0f,
        taperStart = grade.taperStart,
        taperEnd = grade.taperEnd,
        toothSensitivity = grade.toothSensitivity,
        buildupRate = grade.buildupRate,
        velocitySensitivity = grade.velocitySensitivity,
        nibAngleDeg = if (isFlatCallig) 45f else 0f,
        nibWidthRatio = 1.0f,
        pressurePreset = PressureCurvePreset.NORMAL,
        pressureControlY = PressureCurvePreset.NORMAL.controlY,
        pressureToSize = true,
        pressureToOpacity = false,
        isCustomBrush = false,
        customBrushName = null
      )
    }

    fun supportsCalligraphyNib(toolType: DrawingToolType): Boolean = when (toolType) {
      DrawingToolType.DIP_PEN,
      DrawingToolType.BRUSH_PEN,
      DrawingToolType.FLAT_BRISTLE,
      DrawingToolType.METALLIC_GOLD_PEN,
      DrawingToolType.PEN,
      DrawingToolType.MARKER -> true
      else -> false
    }
  }
}

/**
 * User-created editable custom brush persisted across app restarts and exportable/importable as JSON.
 */
data class CustomBrushPreset(
  val id: String = "custom_${UUID.randomUUID().toString().take(8)}",
  val name: String,
  val baseGradeCode: String,
  val params: BrushParamSnapshot
) {
  fun toPencilGrade(): PencilGrade {
    val base = PencilPalette.getGrade(baseGradeCode)
    return base.copy(
      code = id,
      name = name,
      hardness = "কাস্টম ব্রাশ",
      baseWidth = params.baseWidth,
      baseOpacity = params.baseOpacity,
      toolType = params.baseToolType,
      taperStart = params.taperStart,
      taperEnd = params.taperEnd,
      toothSensitivity = params.toothSensitivity,
      buildupRate = params.buildupRate,
      velocitySensitivity = params.velocitySensitivity
    )
  }
}
