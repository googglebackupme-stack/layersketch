package com.example.model

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import java.util.UUID

enum class LayerType {
  DRAWING,
  IMAGE,
  BACKGROUND,
  TEXT,
  SHAPE
}

enum class LayerBlendMode(
  val label: String,
  val shortLabel: String,
  val composeBlendMode: BlendMode
) {
  NORMAL("Normal", "Norm", BlendMode.SrcOver),
  MULTIPLY("Multiply", "Mult", BlendMode.Multiply),
  SCREEN("Screen", "Scrn", BlendMode.Screen),
  OVERLAY("Overlay", "Ovr", BlendMode.Overlay),
  DARKEN("Darken", "Dark", BlendMode.Darken),
  LIGHTEN("Lighten", "Lght", BlendMode.Lighten)
}

enum class ShapeType {
  RECTANGLE,
  ROUNDED_RECT,
  CIRCLE,
  STAR,
  LINE
}

data class CanvasSize(
  val name: String,
  val width: Float,
  val height: Float,
  val description: String = ""
)

object CanvasPresets {
  val SQUARE = CanvasSize("Square (১:১)", 1080f, 1080f, "1080 × 1080 px")
  val A4_PORTRAIT = CanvasSize("A4 লম্বালম্বি (Portrait)", 1240f, 1754f, "1240 × 1754 px")
  val A4_LANDSCAPE = CanvasSize("A4 আড়াআড়ি (Landscape)", 1754f, 1240f, "1754 × 1240 px")
  val A5_PORTRAIT = CanvasSize("A5 লম্বালম্বি (Portrait)", 874f, 1240f, "874 × 1240 px")
  val A5_LANDSCAPE = CanvasSize("A5 আড়াআড়ি (Landscape)", 1240f, 874f, "1240 × 874 px")
  val STORY_HD = CanvasSize("মোবাইল / রিল (Story)", 1080f, 1920f, "1080 × 1920 px (9:16)")
  val YOUTUBE_HD = CanvasSize("ইউটিউব / ফুল এইচডি", 1920f, 1080f, "1920 × 1080 px (16:9)")

  val ALL = listOf(
    STORY_HD,
    SQUARE,
    A4_PORTRAIT,
    A4_LANDSCAPE,
    A5_PORTRAIT,
    A5_LANDSCAPE,
    YOUTUBE_HD
  )
}

data class PaperColorPreset(
  val name: String,
  val color: Color,
  val description: String
)

object PaperColorPresets {
  val PURE_WHITE = PaperColorPreset("সাদা (White)", Color(0xFFFFFFFF), "ক্রিস্প আর্ট পেপার")
  val WARM_IVORY = PaperColorPreset("আইভরি পেপার (Ivory)", Color(0xFFFDFBF7), "ন্যাচারাল ড্রয়িং পেপার")
  val SKETCH_CREAM = PaperColorPreset("স্কেচ ক্রিম (Cream)", Color(0xFFF9F6EE), "ড্রয়িং পেপার টোন")
  val KRAFT_PAPER = PaperColorPreset("ক্রাফট পেপার (Kraft)", Color(0xFFE8D8C3), "ভিন্টেজ খাকি আর্ট শিট")
  val WARM_PARCHMENT = PaperColorPreset("পার্চমেন্ট (Parchment)", Color(0xFFF4EBD9), "অ্যান্টিক পার্চমেন্ট")
  val COOL_GRAY = PaperColorPreset("ড্রাফটিং গ্রে (Cool Gray)", Color(0xFFE2E8F0), "প্রফেশনাল ড্রাফটিং শিট")
  val SLATE_DARK = PaperColorPreset("ডার্ক স্লেট (Slate Dark)", Color(0xFF1E293B), "ডার্ক স্কেচিং বোর্ড")
  val CHARCOAL_BLACK = PaperColorPreset("চারকোল (Charcoal)", Color(0xFF121212), "ব্ল্যাক আর্ট বোর্ড")

  val ALL = listOf(
    PURE_WHITE,
    WARM_IVORY,
    SKETCH_CREAM,
    KRAFT_PAPER,
    WARM_PARCHMENT,
    COOL_GRAY,
    SLATE_DARK,
    CHARCOAL_BLACK
  )
}

enum class DryMediaKind {
  GRAPHITE,
  MECHANICAL,
  CHARCOAL,
  WAX_COLOR,
  CHALK_SANGUINE,
  CONTE,
  INK,
  WASH,
  MARKER,
  AIRBRUSH,
  BLEND,
  GLOW,
  ERASER
}

enum class DrawingToolType {
  PENCIL,
  MECH_PENCIL,
  GRAPHITE_STICK,
  COLORED_PENCIL,
  SANGUINE,
  CHARCOAL_STICK,
  CONTE,
  TECH_PEN,
  HAIR_PEN,
  BRUSH_PEN,
  CHARCOAL,
  BLENDER,
  WATERCOLOR,
  HIGHLIGHT_PEN,
  AIRBRUSH,
  DIP_PEN,
  HATCHING,
  MARKER,
  PEN,
  NEON_GLOW,
  FLAT_BRISTLE,
  DRY_FAN_BRUSH,
  PALETTE_KNIFE,
  OIL_PASTEL,
  SOFT_CHALK,
  METALLIC_GOLD_PEN,
  ERASER
}

data class PencilGrade(
  val code: String,
  val name: String,
  val hardness: String,
  val baseWidth: Float,
  val baseOpacity: Float,
  val graphiteColor: Color,
  val grain: Float,
  val shadowWidthMultiplier: Float = 1.35f,
  val shadowAlphaMultiplier: Float = 0.22f,
  val coreAlpha: Float = 0.95f,
  val isEraser: Boolean = false,
  val toolType: DrawingToolType = DrawingToolType.PENCIL,
  // Realistic pencil physics properties (defaults ensure backward compatibility)
  val taperStart: Float = 0.14f,
  val taperEnd: Float = 0.22f,
  val toothSensitivity: Float = 0.65f,
  val buildupRate: Float = 0.72f,
  val flatAspectRatio: Float = 1.0f,
  val velocitySensitivity: Float = 0.65f,
  val dryMediaKind: DryMediaKind = DryMediaKind.GRAPHITE
)

object PencilPalette {
  val ERASER = PencilGrade(
    code = "ERASER",
    name = "Eraser (মুছনি)",
    hardness = "Eraser",
    baseWidth = 22.0f,
    baseOpacity = 1.0f,
    graphiteColor = Color.White,
    grain = 0f,
    shadowWidthMultiplier = 1.0f,
    shadowAlphaMultiplier = 0f,
    isEraser = true,
    toolType = DrawingToolType.ERASER,
    taperStart = 0f,
    taperEnd = 0f,
    toothSensitivity = 0f,
    buildupRate = 1.0f,
    velocitySensitivity = 0f,
    dryMediaKind = DryMediaKind.ERASER
  )

  val KNEADED_ERASER = PencilGrade(
    code = "KNEADED",
    name = "Kneaded Eraser (হাইলাইট ইরেজার)",
    hardness = "Precision Highlight",
    baseWidth = 8.0f,
    baseOpacity = 0.75f,
    graphiteColor = Color.White,
    grain = 0f,
    shadowWidthMultiplier = 1.0f,
    shadowAlphaMultiplier = 0f,
    isEraser = true,
    toolType = DrawingToolType.ERASER,
    taperStart = 0.12f,
    taperEnd = 0.16f,
    toothSensitivity = 0.45f,
    buildupRate = 0.65f,
    velocitySensitivity = 0.3f,
    dryMediaKind = DryMediaKind.ERASER
  )

  // Mechanical Pencils (0.3mm & 0.5mm)
  val MECH_03 = PencilGrade(
    code = "M0.3",
    name = "Mechanical 0.3mm (মেকানিক্যাল ০.৩)",
    hardness = "0.3mm Precision Lead",
    baseWidth = 1.5f,
    baseOpacity = 0.88f,
    graphiteColor = Color(0xFF1F2733),
    grain = 0.18f,
    shadowWidthMultiplier = 1.22f,
    shadowAlphaMultiplier = 0.14f,
    coreAlpha = 0.96f,
    toolType = DrawingToolType.MECH_PENCIL,
    taperStart = 0.10f,
    taperEnd = 0.28f,
    toothSensitivity = 0.42f,
    buildupRate = 0.76f,
    flatAspectRatio = 1.0f,
    velocitySensitivity = 0.55f,
    dryMediaKind = DryMediaKind.MECHANICAL
  )

  val MECH_05 = PencilGrade(
    code = "M0.5",
    name = "Mechanical 0.5mm (মেকানিক্যাল ০.৫)",
    hardness = "0.5mm Drafting Lead",
    baseWidth = 2.4f,
    baseOpacity = 0.90f,
    graphiteColor = Color(0xFF1A222D),
    grain = 0.24f,
    shadowWidthMultiplier = 1.28f,
    shadowAlphaMultiplier = 0.18f,
    coreAlpha = 0.97f,
    toolType = DrawingToolType.MECH_PENCIL,
    taperStart = 0.12f,
    taperEnd = 0.25f,
    toothSensitivity = 0.50f,
    buildupRate = 0.74f,
    flatAspectRatio = 1.0f,
    velocitySensitivity = 0.58f,
    dryMediaKind = DryMediaKind.MECHANICAL
  )

  // Flat Shading & Graphite Stick
  val GRAPHITE_STICK = PencilGrade(
    code = "GSTK",
    name = "Graphite Stick (গ্রাফাইট স্টিক)",
    hardness = "Broad Soft 6B Bar",
    baseWidth = 15.0f,
    baseOpacity = 0.46f,
    graphiteColor = Color(0xFF141922),
    grain = 0.82f,
    shadowWidthMultiplier = 1.48f,
    shadowAlphaMultiplier = 0.28f,
    coreAlpha = 0.72f,
    toolType = DrawingToolType.GRAPHITE_STICK,
    taperStart = 0.18f,
    taperEnd = 0.24f,
    toothSensitivity = 0.94f,
    buildupRate = 0.48f,
    flatAspectRatio = 2.6f,
    velocitySensitivity = 0.75f,
    dryMediaKind = DryMediaKind.GRAPHITE
  )

  val FLAT_SHADING = PencilGrade(
    code = "FLAT",
    name = "Flat Shading (চ্যাপ্টা শেডিং পেন্সিল)",
    hardness = "Chisel Side-Tilt Lead",
    baseWidth = 11.0f,
    baseOpacity = 0.50f,
    graphiteColor = Color(0xFF1D2430),
    grain = 0.68f,
    shadowWidthMultiplier = 1.38f,
    shadowAlphaMultiplier = 0.24f,
    coreAlpha = 0.76f,
    toolType = DrawingToolType.GRAPHITE_STICK,
    taperStart = 0.16f,
    taperEnd = 0.22f,
    toothSensitivity = 0.86f,
    buildupRate = 0.52f,
    flatAspectRatio = 2.2f,
    velocitySensitivity = 0.70f,
    dryMediaKind = DryMediaKind.GRAPHITE
  )

  // Colored Pencil & Sanguine Crayon
  val COLORED_PENCIL = PencilGrade(
    code = "COLP",
    name = "Colored Pencil (কালার্ড পেন্সিল)",
    hardness = "Soft Wax Pigment",
    baseWidth = 5.6f,
    baseOpacity = 0.78f,
    graphiteColor = Color(0xFF1D4ED8),
    grain = 0.52f,
    shadowWidthMultiplier = 1.32f,
    shadowAlphaMultiplier = 0.22f,
    coreAlpha = 0.82f,
    toolType = DrawingToolType.COLORED_PENCIL,
    taperStart = 0.16f,
    taperEnd = 0.24f,
    toothSensitivity = 0.80f,
    buildupRate = 0.58f,
    flatAspectRatio = 1.2f,
    velocitySensitivity = 0.62f,
    dryMediaKind = DryMediaKind.WAX_COLOR
  )

  val SANGUINE = PencilGrade(
    code = "SANG",
    name = "Sanguine Crayon (স্যাঙ্গুইন ক্রেয়ন)",
    hardness = "Terracotta Chalk",
    baseWidth = 7.8f,
    baseOpacity = 0.72f,
    graphiteColor = Color(0xFF9A3412),
    grain = 0.80f,
    shadowWidthMultiplier = 1.45f,
    shadowAlphaMultiplier = 0.26f,
    coreAlpha = 0.80f,
    toolType = DrawingToolType.SANGUINE,
    taperStart = 0.18f,
    taperEnd = 0.26f,
    toothSensitivity = 0.92f,
    buildupRate = 0.54f,
    flatAspectRatio = 1.65f,
    velocitySensitivity = 0.68f,
    dryMediaKind = DryMediaKind.CHALK_SANGUINE
  )

  // Charcoal Stick & Conté Pencil
  val CHARCOAL_STICK = PencilGrade(
    code = "CSTK",
    name = "Charcoal Stick (চারকোল স্টিক)",
    hardness = "Willow Compressed Block",
    baseWidth = 14.5f,
    baseOpacity = 0.76f,
    graphiteColor = Color(0xFF0A0C10),
    grain = 0.94f,
    shadowWidthMultiplier = 1.55f,
    shadowAlphaMultiplier = 0.34f,
    coreAlpha = 0.88f,
    toolType = DrawingToolType.CHARCOAL_STICK,
    taperStart = 0.18f,
    taperEnd = 0.24f,
    toothSensitivity = 0.98f,
    buildupRate = 0.60f,
    flatAspectRatio = 2.4f,
    velocitySensitivity = 0.76f,
    dryMediaKind = DryMediaKind.CHARCOAL
  )

  val CONTE = PencilGrade(
    code = "CONT",
    name = "Conté Pencil (কন্টে পেন্সিল)",
    hardness = "Creamy Atelier Crayon",
    baseWidth = 6.4f,
    baseOpacity = 0.86f,
    graphiteColor = Color(0xFF1F1612),
    grain = 0.70f,
    shadowWidthMultiplier = 1.38f,
    shadowAlphaMultiplier = 0.28f,
    coreAlpha = 0.92f,
    toolType = DrawingToolType.CONTE,
    taperStart = 0.15f,
    taperEnd = 0.24f,
    toothSensitivity = 0.84f,
    buildupRate = 0.64f,
    flatAspectRatio = 1.35f,
    velocitySensitivity = 0.66f,
    dryMediaKind = DryMediaKind.CONTE
  )

  // 1. Technical Inking Pen (০.৩ মিমি ফাইন কলম)
  val TECH_PEN = PencilGrade(
    code = "TECH_PEN",
    name = "Technical Pen (০.৩ মিমি ফাইন কলম)",
    hardness = "0.3mm Fine Nib",
    baseWidth = 2.0f,
    baseOpacity = 1.0f,
    graphiteColor = Color(0xFF0F172A),
    grain = 0f,
    shadowWidthMultiplier = 1.0f,
    shadowAlphaMultiplier = 0f,
    coreAlpha = 1.0f,
    toolType = DrawingToolType.TECH_PEN,
    taperStart = 0.03f,
    taperEnd = 0.05f,
    toothSensitivity = 0f,
    buildupRate = 1.0f,
    velocitySensitivity = 0.12f,
    dryMediaKind = DryMediaKind.INK
  )

  // 2. Hair & Fine Lash Pen (০.১৫ মিমি হেয়ার ও ল্যাশ পেন)
  val HAIR_PEN = PencilGrade(
    code = "HAIR_PEN",
    name = "Hair & Lash Pen (হেয়ার ও ল্যাশ পেন ০.১৫ মিমি)",
    hardness = "0.15mm Micro Hairline",
    baseWidth = 1.2f,
    baseOpacity = 1.0f,
    graphiteColor = Color(0xFF090D14),
    grain = 0f,
    shadowWidthMultiplier = 1.05f,
    shadowAlphaMultiplier = 0.08f,
    coreAlpha = 1.0f,
    toolType = DrawingToolType.HAIR_PEN,
    taperStart = 0.14f,
    taperEnd = 0.34f,
    toothSensitivity = 0.06f,
    buildupRate = 1.0f,
    velocitySensitivity = 0.45f,
    dryMediaKind = DryMediaKind.INK
  )

  // 3. Calligraphy / Hair Brush Pen (ব্রাশ পেন)
  val BRUSH_PEN = PencilGrade(
    code = "BRUSH_PEN",
    name = "Hair Brush Pen (ব্রাশ পেন)",
    hardness = "Flexible Tapered",
    baseWidth = 5.5f,
    baseOpacity = 0.95f,
    graphiteColor = Color(0xFF111827),
    grain = 0.05f,
    shadowWidthMultiplier = 1.15f,
    shadowAlphaMultiplier = 0.15f,
    coreAlpha = 0.98f,
    toolType = DrawingToolType.BRUSH_PEN,
    taperStart = 0.22f,
    taperEnd = 0.36f,
    toothSensitivity = 0.08f,
    buildupRate = 0.96f,
    velocitySensitivity = 0.72f,
    dryMediaKind = DryMediaKind.INK
  )

  // 4. Charcoal Pencil (চারকোল পেন্সিল)
  val CHARCOAL = PencilGrade(
    code = "CHARCOAL",
    name = "Charcoal Pencil (চারকোল পেন্সিল)",
    hardness = "Matte Carbon Black",
    baseWidth = 6.2f,
    baseOpacity = 0.92f,
    graphiteColor = Color(0xFF05070A),
    grain = 0.84f,
    shadowWidthMultiplier = 1.48f,
    shadowAlphaMultiplier = 0.32f,
    coreAlpha = 0.96f,
    toolType = DrawingToolType.CHARCOAL,
    taperStart = 0.16f,
    taperEnd = 0.24f,
    toothSensitivity = 0.92f,
    buildupRate = 0.66f,
    flatAspectRatio = 1.35f,
    velocitySensitivity = 0.70f,
    dryMediaKind = DryMediaKind.CHARCOAL
  )

  // 5. Blending Stump (ব্লেন্ডিং স্টাম্প / শ্যাডো)
  val BLENDER = PencilGrade(
    code = "BLENDER",
    name = "Blending Stump (ব্লেন্ডিং স্টাম্প)",
    hardness = "Soft Paper Tortillon",
    baseWidth = 14.0f,
    baseOpacity = 0.35f,
    graphiteColor = Color(0xFF475569),
    grain = 0.22f,
    shadowWidthMultiplier = 1.6f,
    shadowAlphaMultiplier = 0.45f,
    coreAlpha = 0.5f,
    toolType = DrawingToolType.BLENDER,
    taperStart = 0.18f,
    taperEnd = 0.22f,
    toothSensitivity = 0.36f,
    buildupRate = 0.35f,
    velocitySensitivity = 0.40f,
    dryMediaKind = DryMediaKind.BLEND
  )

  // 6. Watercolor Wash Brush (ওয়াটারকালার সফট ব্রাশ)
  val WATERCOLOR = PencilGrade(
    code = "WATERCOLOR",
    name = "Watercolor Brush (ওয়াটারকালার ব্রাশ)",
    hardness = "Soft Translucent Wash",
    baseWidth = 24.0f,
    baseOpacity = 0.25f,
    graphiteColor = Color(0xFFE11D48),
    grain = 0.08f,
    shadowWidthMultiplier = 1.6f,
    shadowAlphaMultiplier = 0.30f,
    coreAlpha = 0.55f,
    toolType = DrawingToolType.WATERCOLOR,
    toothSensitivity = 0.35f,
    buildupRate = 0.38f,
    dryMediaKind = DryMediaKind.WASH
  )

  // 7. White Gel Highlight Pen (হোয়াইট জেল পেন)
  val HIGHLIGHT_PEN = PencilGrade(
    code = "HIGHLIGHT_PEN",
    name = "White Gel Pen (চোখ ও ঠোঁটের হাইলাইট পেন)",
    hardness = "Opaque Gloss Highlight",
    baseWidth = 2.4f,
    baseOpacity = 1.0f,
    graphiteColor = Color(0xFFFFFFFF),
    grain = 0f,
    shadowWidthMultiplier = 1.35f,
    shadowAlphaMultiplier = 0.45f,
    coreAlpha = 1.0f,
    toolType = DrawingToolType.HIGHLIGHT_PEN,
    taperStart = 0.08f,
    taperEnd = 0.14f,
    toothSensitivity = 0f,
    buildupRate = 1.0f,
    dryMediaKind = DryMediaKind.INK
  )

  // 8. Soft Airbrush (সফট এয়ারব্রাশ)
  val AIRBRUSH = PencilGrade(
    code = "AIRBRUSH",
    name = "Soft Airbrush (স্কিন এয়ারব্রাশ)",
    hardness = "Diffuse Gradient",
    baseWidth = 32.0f,
    baseOpacity = 0.20f,
    graphiteColor = Color(0xFF334155),
    grain = 0.05f,
    shadowWidthMultiplier = 1.8f,
    shadowAlphaMultiplier = 0.25f,
    coreAlpha = 0.45f,
    toolType = DrawingToolType.AIRBRUSH,
    toothSensitivity = 0.08f,
    buildupRate = 0.25f,
    dryMediaKind = DryMediaKind.AIRBRUSH
  )

  // 9. Manga Dip Pen / G-Pen (জি-পেন / ডিপ কলম)
  val DIP_PEN = PencilGrade(
    code = "DIP_PEN",
    name = "G-Pen / Dip Pen (জি-পেন / ডিপ কলম)",
    hardness = "Dynamic Spring Nib",
    baseWidth = 3.6f,
    baseOpacity = 1.0f,
    graphiteColor = Color(0xFF0F172A),
    grain = 0f,
    shadowWidthMultiplier = 1.1f,
    shadowAlphaMultiplier = 0.10f,
    coreAlpha = 1.0f,
    toolType = DrawingToolType.DIP_PEN,
    taperStart = 0.18f,
    taperEnd = 0.34f,
    toothSensitivity = 0f,
    buildupRate = 1.0f,
    velocitySensitivity = 0.78f,
    dryMediaKind = DryMediaKind.INK
  )

  // 10. Cross-Hatching Shading Pencil (হ্যাচিং শেডিং পেন্সিল)
  val HATCHING = PencilGrade(
    code = "HATCHING",
    name = "Hatching Pencil (হ্যাচিং শেডিং পেন্সিল)",
    hardness = "Academic Cross-Hatch",
    baseWidth = 5.4f,
    baseOpacity = 0.76f,
    graphiteColor = Color(0xFF1E293B),
    grain = 0.48f,
    shadowWidthMultiplier = 1.25f,
    shadowAlphaMultiplier = 0.16f,
    coreAlpha = 0.90f,
    toolType = DrawingToolType.HATCHING,
    taperStart = 0.18f,
    taperEnd = 0.28f,
    toothSensitivity = 0.78f,
    buildupRate = 0.62f,
    flatAspectRatio = 1.8f,
    velocitySensitivity = 0.65f,
    dryMediaKind = DryMediaKind.GRAPHITE
  )

  val PEN = PencilGrade(
    code = "PEN",
    name = "Inking Pen (কলম)",
    hardness = "Razor Ink",
    baseWidth = 3.2f,
    baseOpacity = 1.0f,
    graphiteColor = Color(0xFF0F172A),
    grain = 0f,
    shadowWidthMultiplier = 1.15f,
    shadowAlphaMultiplier = 0.12f,
    coreAlpha = 1.0f,
    toolType = DrawingToolType.PEN,
    taperStart = 0.08f,
    taperEnd = 0.18f,
    toothSensitivity = 0f,
    buildupRate = 1.0f,
    velocitySensitivity = 0.32f,
    dryMediaKind = DryMediaKind.INK
  )

  val MARKER = PencilGrade(
    code = "MARKER",
    name = "Chisel Marker (মার্কার)",
    hardness = "Broad Chisel",
    baseWidth = 14.0f,
    baseOpacity = 0.55f,
    graphiteColor = Color(0xFF334155),
    grain = 0.08f,
    shadowWidthMultiplier = 1.2f,
    shadowAlphaMultiplier = 0.18f,
    coreAlpha = 0.85f,
    toolType = DrawingToolType.MARKER,
    toothSensitivity = 0.10f,
    buildupRate = 0.68f,
    dryMediaKind = DryMediaKind.MARKER
  )

  // 11. Neon Glow Pen (নিয়ন গ্লো পেন)
  val NEON_GLOW = PencilGrade(
    code = "NEON_GLOW",
    name = "Neon Glow Pen (নিয়ন গ্লো পেন)",
    hardness = "Luminescent Glow",
    baseWidth = 4.8f,
    baseOpacity = 1.0f,
    graphiteColor = Color(0xFF00FFCC),
    grain = 0f,
    shadowWidthMultiplier = 2.4f,
    shadowAlphaMultiplier = 0.45f,
    coreAlpha = 1.0f,
    toolType = DrawingToolType.NEON_GLOW,
    taperStart = 0.08f,
    taperEnd = 0.16f,
    toothSensitivity = 0f,
    buildupRate = 1.0f,
    dryMediaKind = DryMediaKind.GLOW
  )

  // 12. Flat / Filbert Oil & Acrylic Bristle Brush
  val FLAT_BRISTLE = PencilGrade(
    code = "FLAT_BRISTLE",
    name = "Flat Oil Bristle (ফ্ল্যাট/ফিলবার্ট ব্রাশ)",
    hardness = "Thick Split-Bristle",
    baseWidth = 22.0f,
    baseOpacity = 0.92f,
    graphiteColor = Color(0xFF1D4ED8),
    grain = 0.62f,
    shadowWidthMultiplier = 1.2f,
    shadowAlphaMultiplier = 0.25f,
    coreAlpha = 0.95f,
    toolType = DrawingToolType.FLAT_BRISTLE,
    taperStart = 0.05f,
    taperEnd = 0.12f,
    toothSensitivity = 0.58f,
    buildupRate = 0.88f,
    flatAspectRatio = 2.2f,
    velocitySensitivity = 0.52f,
    dryMediaKind = DryMediaKind.WASH
  )

  // 13. Dry-Brush & Fan Brush (foliage, clouds, whiskers, hair)
  val DRY_FAN_BRUSH = PencilGrade(
    code = "DRY_FAN_BRUSH",
    name = "Dry / Fan Brush (ড্রাই ও ফ্যান ব্রাশ)",
    hardness = "Broken Airy Bristles",
    baseWidth = 26.0f,
    baseOpacity = 0.72f,
    graphiteColor = Color(0xFF166534),
    grain = 0.86f,
    shadowWidthMultiplier = 1.3f,
    shadowAlphaMultiplier = 0.20f,
    coreAlpha = 0.85f,
    toolType = DrawingToolType.DRY_FAN_BRUSH,
    taperStart = 0.06f,
    taperEnd = 0.20f,
    toothSensitivity = 0.90f,
    buildupRate = 0.55f,
    flatAspectRatio = 2.5f,
    velocitySensitivity = 0.65f,
    dryMediaKind = DryMediaKind.CHARCOAL
  )

  // 14. Palette Knife Impasto Scraper
  val PALETTE_KNIFE = PencilGrade(
    code = "PALETTE_KNIFE",
    name = "Palette Knife (প্যালেট নাইফ)",
    hardness = "Heavy Impasto Edge",
    baseWidth = 28.0f,
    baseOpacity = 0.96f,
    graphiteColor = Color(0xFFC2410C),
    grain = 0.44f,
    shadowWidthMultiplier = 1.15f,
    shadowAlphaMultiplier = 0.28f,
    coreAlpha = 1.0f,
    toolType = DrawingToolType.PALETTE_KNIFE,
    taperStart = 0.03f,
    taperEnd = 0.14f,
    toothSensitivity = 0.45f,
    buildupRate = 0.96f,
    flatAspectRatio = 3.0f,
    velocitySensitivity = 0.40f,
    dryMediaKind = DryMediaKind.WASH
  )

  // 15. Oil Pastel / Wax Crayon
  val OIL_PASTEL = PencilGrade(
    code = "OIL_PASTEL",
    name = "Oil Pastel (অয়েল প্যাস্টেল)",
    hardness = "Heavy Waxy Tooth",
    baseWidth = 16.0f,
    baseOpacity = 0.88f,
    graphiteColor = Color(0xFFDB2777),
    grain = 0.92f,
    shadowWidthMultiplier = 1.28f,
    shadowAlphaMultiplier = 0.26f,
    coreAlpha = 0.92f,
    toolType = DrawingToolType.OIL_PASTEL,
    taperStart = 0.06f,
    taperEnd = 0.12f,
    toothSensitivity = 0.98f,
    buildupRate = 0.86f,
    flatAspectRatio = 1.35f,
    velocitySensitivity = 0.58f,
    dryMediaKind = DryMediaKind.WAX_COLOR
  )

  // 16. Soft Chalk Pastel
  val SOFT_CHALK = PencilGrade(
    code = "SOFT_CHALK",
    name = "Soft Chalk (সফট চক প্যাস্টেল)",
    hardness = "Velvety Powdery Dust",
    baseWidth = 20.0f,
    baseOpacity = 0.72f,
    graphiteColor = Color(0xFFFDE68A),
    grain = 0.94f,
    shadowWidthMultiplier = 1.55f,
    shadowAlphaMultiplier = 0.34f,
    coreAlpha = 0.82f,
    toolType = DrawingToolType.SOFT_CHALK,
    taperStart = 0.12f,
    taperEnd = 0.20f,
    toothSensitivity = 0.96f,
    buildupRate = 0.62f,
    flatAspectRatio = 1.50f,
    velocitySensitivity = 0.62f,
    dryMediaKind = DryMediaKind.CHALK_SANGUINE
  )

  // 17. Metallic Gold Calligraphy Ink Pen
  val METALLIC_GOLD_PEN = PencilGrade(
    code = "METALLIC_GOLD",
    name = "Metallic Gold Ink (গোল্ড ইঙ্ক পেন)",
    hardness = "Shimmering Foil Ink",
    baseWidth = 4.2f,
    baseOpacity = 1.0f,
    graphiteColor = Color(0xFFD4AF37),
    grain = 0.08f,
    shadowWidthMultiplier = 1.4f,
    shadowAlphaMultiplier = 0.26f,
    coreAlpha = 1.0f,
    toolType = DrawingToolType.METALLIC_GOLD_PEN,
    taperStart = 0.14f,
    taperEnd = 0.26f,
    toothSensitivity = 0.04f,
    buildupRate = 1.0f,
    velocitySensitivity = 0.64f,
    dryMediaKind = DryMediaKind.INK
  )

  val STUDIO_REAL_BRUSHES = listOf(
    FLAT_BRISTLE,
    DRY_FAN_BRUSH,
    PALETTE_KNIFE,
    OIL_PASTEL,
    SOFT_CHALK,
    HIGHLIGHT_PEN,
    METALLIC_GOLD_PEN
  )

  // Calibrated realistic graphite grades: hard H-series stays fine & pale, soft B-series catches rich paper tooth
  val PENCILS = listOf(
    PencilGrade("4H", "4H Pencil", "Extra Fine Hard", 1.5f, 0.36f, Color(0xFF6B7380), 0.18f, 1.18f, 0.10f, 0.72f, taperStart = 0.14f, taperEnd = 0.28f, toothSensitivity = 0.52f, buildupRate = 0.42f, velocitySensitivity = 0.58f),
    PencilGrade("3H", "3H Pencil", "Very Hard & Sharp", 1.8f, 0.42f, Color(0xFF5D6673), 0.22f, 1.20f, 0.12f, 0.75f, taperStart = 0.14f, taperEnd = 0.27f, toothSensitivity = 0.56f, buildupRate = 0.46f, velocitySensitivity = 0.60f),
    PencilGrade("2H", "2H Pencil", "Technical Hard", 2.1f, 0.48f, Color(0xFF505966), 0.26f, 1.22f, 0.14f, 0.78f, taperStart = 0.14f, taperEnd = 0.26f, toothSensitivity = 0.60f, buildupRate = 0.50f, velocitySensitivity = 0.62f),
    PencilGrade("H",  "H Pencil",  "Medium Hard", 2.5f, 0.54f, Color(0xFF434C5A), 0.31f, 1.25f, 0.16f, 0.80f, taperStart = 0.15f, taperEnd = 0.26f, toothSensitivity = 0.64f, buildupRate = 0.54f, velocitySensitivity = 0.64f),
    PencilGrade("F",  "F Pencil",  "Fine Point", 2.8f, 0.60f, Color(0xFF394250), 0.36f, 1.28f, 0.18f, 0.82f, taperStart = 0.15f, taperEnd = 0.26f, toothSensitivity = 0.67f, buildupRate = 0.58f, velocitySensitivity = 0.65f),
    PencilGrade("HB", "HB Pencil", "Classic Drafting", 3.3f, 0.68f, Color(0xFF2D3542), 0.42f, 1.32f, 0.20f, 0.84f, taperStart = 0.15f, taperEnd = 0.25f, toothSensitivity = 0.72f, buildupRate = 0.62f, velocitySensitivity = 0.66f),
    PencilGrade("B",  "B Pencil",  "Soft Sketching", 3.7f, 0.74f, Color(0xFF242B37), 0.48f, 1.36f, 0.22f, 0.86f, taperStart = 0.16f, taperEnd = 0.25f, toothSensitivity = 0.76f, buildupRate = 0.66f, velocitySensitivity = 0.68f),
    PencilGrade("2B", "2B Pencil", "Artist Standard", 4.2f, 0.80f, Color(0xFF1B222C), 0.55f, 1.40f, 0.25f, 0.88f, taperStart = 0.16f, taperEnd = 0.24f, toothSensitivity = 0.80f, buildupRate = 0.70f, velocitySensitivity = 0.70f),
    PencilGrade("3B", "3B Pencil", "Rich Soft", 4.8f, 0.84f, Color(0xFF151C25), 0.62f, 1.44f, 0.27f, 0.90f, taperStart = 0.16f, taperEnd = 0.24f, toothSensitivity = 0.84f, buildupRate = 0.72f, velocitySensitivity = 0.71f),
    PencilGrade("4B", "4B Pencil", "Deep Graphite", 5.4f, 0.88f, Color(0xFF10151E), 0.69f, 1.48f, 0.29f, 0.92f, taperStart = 0.17f, taperEnd = 0.24f, toothSensitivity = 0.87f, buildupRate = 0.74f, velocitySensitivity = 0.72f),
    PencilGrade("5B", "5B Pencil", "Intense Dark", 6.0f, 0.90f, Color(0xFF0C1017), 0.76f, 1.52f, 0.31f, 0.94f, taperStart = 0.17f, taperEnd = 0.23f, toothSensitivity = 0.90f, buildupRate = 0.76f, velocitySensitivity = 0.73f),
    PencilGrade("6B", "6B Pencil", "Velvety Dark", 6.6f, 0.92f, Color(0xFF080B10), 0.82f, 1.56f, 0.33f, 0.95f, taperStart = 0.18f, taperEnd = 0.23f, toothSensitivity = 0.92f, buildupRate = 0.78f, velocitySensitivity = 0.74f),
    PencilGrade("7B", "7B Pencil", "Heavy Soft", 7.3f, 0.94f, Color(0xFF05070B), 0.87f, 1.60f, 0.35f, 0.97f, taperStart = 0.18f, taperEnd = 0.22f, toothSensitivity = 0.94f, buildupRate = 0.80f, velocitySensitivity = 0.75f),
    PencilGrade("8B", "8B Pencil", "Ebony Graphite", 8.0f, 0.96f, Color(0xFF030406), 0.92f, 1.64f, 0.37f, 0.98f, taperStart = 0.19f, taperEnd = 0.22f, toothSensitivity = 0.96f, buildupRate = 0.82f, velocitySensitivity = 0.76f),
    PencilGrade("9B", "9B Pencil", "Maximum Black", 8.8f, 0.98f, Color(0xFF010203), 0.96f, 1.68f, 0.39f, 1.00f, taperStart = 0.20f, taperEnd = 0.22f, toothSensitivity = 0.98f, buildupRate = 0.84f, velocitySensitivity = 0.78f)
  )

  val SPECIAL_PENCILS = listOf(
    MECH_03,
    MECH_05,
    GRAPHITE_STICK,
    FLAT_SHADING,
    COLORED_PENCIL,
    SANGUINE,
    CHARCOAL_STICK,
    CONTE
  )

  val ALL_QUICK_PENCILS = PENCILS + SPECIAL_PENCILS

  fun isPencilTool(toolType: DrawingToolType): Boolean = when (toolType) {
    DrawingToolType.PENCIL,
    DrawingToolType.MECH_PENCIL,
    DrawingToolType.GRAPHITE_STICK,
    DrawingToolType.COLORED_PENCIL,
    DrawingToolType.SANGUINE,
    DrawingToolType.CHARCOAL_STICK,
    DrawingToolType.CONTE,
    DrawingToolType.HATCHING -> true
    else -> false
  }

  fun getGrade(code: String): PencilGrade {
    return when (code) {
      "ERASER" -> ERASER
      "KNEADED" -> KNEADED_ERASER
      "M0.3" -> MECH_03
      "M0.5" -> MECH_05
      "GSTK" -> GRAPHITE_STICK
      "FLAT" -> FLAT_SHADING
      "COLP" -> COLORED_PENCIL
      "SANG" -> SANGUINE
      "CSTK" -> CHARCOAL_STICK
      "CONT" -> CONTE
      "TECH_PEN" -> TECH_PEN
      "HAIR_PEN" -> HAIR_PEN
      "BRUSH_PEN" -> BRUSH_PEN
      "CHARCOAL" -> CHARCOAL
      "BLENDER" -> BLENDER
      "WATERCOLOR" -> WATERCOLOR
      "HIGHLIGHT_PEN" -> HIGHLIGHT_PEN
      "AIRBRUSH" -> AIRBRUSH
      "DIP_PEN" -> DIP_PEN
      "HATCHING" -> HATCHING
      "PEN" -> PEN
      "MARKER" -> MARKER
      "NEON_GLOW" -> NEON_GLOW
      "FLAT_BRISTLE" -> FLAT_BRISTLE
      "DRY_FAN_BRUSH" -> DRY_FAN_BRUSH
      "PALETTE_KNIFE" -> PALETTE_KNIFE
      "OIL_PASTEL" -> OIL_PASTEL
      "SOFT_CHALK" -> SOFT_CHALK
      "METALLIC_GOLD" -> METALLIC_GOLD_PEN
      else -> PENCILS.find { it.code == code } ?: PENCILS[7] // default 2B
    }
  }
}

data class StrokePoint(
  val offset: Offset,
  val pressure: Float = 0.5f,
  val timestampMs: Long = 0L
)

data class PencilStroke(
  val id: String = UUID.randomUUID().toString(),
  val points: List<StrokePoint>,
  val color: Color,
  val width: Float,
  val opacity: Float,
  val pencilGrade: String,
  val isEraser: Boolean = false,
  val startTimeMs: Long = 0L,
  val taperStartOverride: Float? = null,
  val taperEndOverride: Float? = null,
  val toothOverride: Float? = null,
  val buildupOverride: Float? = null,
  // Phase 1: full immutable brush parameter snapshot + timestamped fill operation
  val brushSnapshot: BrushParamSnapshot? = null,
  val fillOp: FillOperationData? = null,
  // Phase 2: paste reveal group & timestamp for smooth video replay at paste moment
  val pasteRevealGroupId: String? = null,
  val pasteTimestampMs: Long = 0L,
  // Intentional beat preserved before this stroke (used when continuing a Take with "ছোট্ট বিরতি")
  val deliberatePauseBeforeMs: Long = 0L,
  // Classroom Update 2: visible performance eraser / duster metadata (works on boards and normal canvas)
  val isVisibleEraser: Boolean = false,
  val eraserStyle: String? = null
) {
  val isFillOperation: Boolean get() = fillOp != null
}

data class UndoActionItem(
  val layerId: String,
  val stroke: PencilStroke? = null,
  val isErased: Boolean = false,
  val batchLayerBefore: List<PencilStroke>? = null,
  val batchLayerAfter: List<PencilStroke>? = null,
  // When predictive stroke converts a rough stroke into a clean shape, 1st undo restores this exact original
  val replacedOriginalStroke: PencilStroke? = null,
  // Phase 2: full canvas/layer snapshot for single-step undo of group ops, adjustments, crop & resize
  val snapshotBefore: CanvasStateSnapshot? = null,
  val snapshotAfter: CanvasStateSnapshot? = null,
  val actionLabelBn: String? = null
) {
  val isBatch: Boolean get() = batchLayerBefore != null && batchLayerAfter != null
  val isFullSnapshot: Boolean get() = snapshotBefore != null && snapshotAfter != null
}

data class Keyframe(
  val time: Float,
  val offsetX: Float,
  val offsetY: Float,
  val scale: Float = 1f,
  val rotation: Float = 0f,
  val opacity: Float = 1f
)

data class Layer(
  val id: String = UUID.randomUUID().toString(),
  var name: String,
  var type: LayerType = LayerType.DRAWING,
  var visible: Boolean = true,
  var locked: Boolean = false,
  var opacity: Float = 1.0f,
  var isRecTarget: Boolean = false,
  val strokes: SnapshotStateList<PencilStroke> = mutableStateListOf(),

  // Image Layer Specific: Original Dimensions & Interactive Transform
  var imageBitmap: ImageBitmap? = null,
  var imageOriginalWidth: Float = 0f,
  var imageOriginalHeight: Float = 0f,
  var imageOffsetX: Float = 0f,
  var imageOffsetY: Float = 0f,
  var imageScale: Float = 1.0f,
  var imageRotation: Float = 0f,

  // Text Layer Specific (Tracing Text Guide — excluded from export)
  var text: String = "",
  var textColor: Color = Color(0xFF0F172A),
  var textSize: Float = 108f,
  var textFontStyle: TracingFontStyle = TracingFontStyle.HIND_SILIGURI,
  var isTracingGuide: Boolean = true,
  var textLineSpacing: Float = 1.42f,
  var textAlignCenter: Boolean = true,
  var textOffsetX: Float = 0f,
  var textOffsetY: Float = 0f,
  var isOutlineMode: Boolean = false,
  var showBaselineGuide: Boolean = false,

  // Shape Layer Specific
  var shapeType: ShapeType = ShapeType.RECTANGLE,
  var shapeFill: Color = Color(0xFF3B82F6),
  var shapeStroke: Color = Color(0xFF1E293B),

  // Background Layer Specific
  var backgroundColor: Color = Color.White,
  var backgroundImageBitmap: ImageBitmap? = null,
  var backgroundImageUri: String? = null,
  var paperTexture: PaperTextureType = PaperTextureType.COLD_PRESS,

  // Global Layer Transform
  var offsetX: Float = 0f,
  var offsetY: Float = 0f,
  var width: Float = 1080f,
  var height: Float = 1080f,
  var scale: Float = 1f,
  var rotation: Float = 0f,
  val keyframes: MutableList<Keyframe> = mutableListOf(),

  // Alpha Lock, Clipping Mask & Blend Mode
  var isAlphaLocked: Boolean = false,
  var isClippingMask: Boolean = false,
  var blendMode: LayerBlendMode = LayerBlendMode.NORMAL,

  // Phase 2: Pro Layer Tools (groups, color labels, adjustments) & Scanned Sketch Metadata
  var isGroup: Boolean = false,
  var parentGroupId: String? = null,
  var isGroupExpanded: Boolean = true,
  var labelColorHex: Long? = null,
  var adjustment: LayerAdjustmentParams = LayerAdjustmentParams(),
  var isScannedLayer: Boolean = false,
  var isTracingReference: Boolean = false,
  var includeRefInExport: Boolean = false,
  var addedAtMs: Long = 0L
)

enum class TracingFontStyle(
  val id: String,
  val label: String,
  val categoryLabel: String,
  val sampleText: String,
  val fontResId: Int,
  val isRtl: Boolean = false
) {
  HIND_SILIGURI(
    id = "hind_siliguri",
    label = "হিন্দ শিলিগুড়ি",
    categoryLabel = "বাংলা পরিষ্কার",
    sampleText = "আমার সোনার বাংলা",
    fontResId = com.example.R.font.hind_siliguri,
    isRtl = false
  ),
  TIRO_BANGLA(
    id = "tiro_bangla",
    label = "তিরো বাংলা",
    categoryLabel = "বাংলা ক্লাসিক",
    sampleText = "সুন্দর হাতের লেখা",
    fontResId = com.example.R.font.tiro_bangla,
    isRtl = false
  ),
  GALADA(
    id = "galada",
    label = "গালাদা ক্যালিগ্রাফি",
    categoryLabel = "বাংলা আর্টিস্টিক",
    sampleText = "কলমের জাদু",
    fontResId = com.example.R.font.galada,
    isRtl = false
  ),
  AMIRI(
    id = "amiri",
    label = "Amiri Naskh",
    categoryLabel = "আরবি ক্লাসিক",
    sampleText = "بسم الله الرحمن الرحيم",
    fontResId = com.example.R.font.amiri,
    isRtl = true
  ),
  AREF_RUQAA(
    id = "aref_ruqaa",
    label = "Aref Ruqaa",
    categoryLabel = "আরবি রুকআহ",
    sampleText = "فن الخط العربي",
    fontResId = com.example.R.font.aref_ruqaa,
    isRtl = true
  ),
  REEM_KUFI(
    id = "reem_kufi",
    label = "Reem Kufi",
    categoryLabel = "আরবি কুফি",
    sampleText = "سلام و جمال",
    fontResId = com.example.R.font.reem_kufi,
    isRtl = true
  ),
  CAVEAT(
    id = "caveat",
    label = "Caveat",
    categoryLabel = "English Hand",
    sampleText = "Beautiful Writing",
    fontResId = com.example.R.font.caveat,
    isRtl = false
  ),
  DANCING_SCRIPT(
    id = "dancing_script",
    label = "Dancing Script",
    categoryLabel = "English Cursive",
    sampleText = "Calligraphy Art",
    fontResId = com.example.R.font.dancing_script,
    isRtl = false
  ),
  PLAYFAIR_DISPLAY(
    id = "playfair_display",
    label = "Playfair Display",
    categoryLabel = "English Serif",
    sampleText = "Classic Letters",
    fontResId = com.example.R.font.playfair_display,
    isRtl = false
  )
}

enum class PaperTextureType(
  val id: String,
  val title: String,
  val icon: String,
  val subtitle: String,
  val toothGrain: Float,
  val fiberDensity: Float,
  val suggestedTintHex: Long? = null
) {
  SMOOTH("smooth", "ক্রিস্প আর্ট পেপার (Smooth)", "📄", "মসৃণ হট-প্রেস আর্ট পেপার", 0f, 0f),
  COLD_PRESS("cold_press", "কোল্ড-প্রেস ওয়াটারকালার (Cold-Press)", "🎨", "রাফ ওয়াটারকালার পেপারের বুনট ও খাঁজ", 0.65f, 0.45f),
  ROUGH_CHARCOAL("rough_charcoal", "খসখসে চারকোল শিট (Charcoal Sheet)", "✏️", "ভারী দানাদার গ্রাফাইট ও কয়লা স্কেচিং শিট", 0.85f, 0.65f),
  VINTAGE_KRAFT("vintage_kraft", "ভিন্টেজ খাকি পার্চমেন্ট (Kraft Sheet)", "📜", "অ্যান্টিক ফাইবার ও ভিন্টেজ আর্ট টেক্সচার", 0.50f, 0.70f, 0xFFD9C3A1),
  CANVAS_GRAIN("canvas_grain", "লিলেন ক্যানভাস বোর্ড (Linen Canvas)", "🖼️", "ভারী বোনা লিলেন আর্ট ক্যানভাস বোর্ড", 0.75f, 0.80f),
  TONED_TAN("toned_tan", "টোন্ড ট্যান স্কেচবুক (Toned Tan)", "🟤", "সাদা চক ও গোল্ড হাইলাইটের জন্য উষ্ণ বাদামি কাগজ", 0.58f, 0.60f, 0xFFCDB494),
  TONED_GRAY("toned_gray", "টোন্ড মিড-গ্রে শিট (Toned Gray)", "🪨", "পোর্ট্রেট ও লাইট শেডিংয়ের জন্য ধূসর কাগজ", 0.60f, 0.52f, 0xFFA3AAB2),
  DECKLE_COTTON("deckle_cotton", "ডেক্‌ল-এজ কটন রাগ (Deckle Cotton)", "🧵", "ছেঁড়া প্রাকৃতিক কিনারাযুক্ত হাতে বানানো কাগজ", 0.78f, 0.82f, 0xFFF7F2E8),
  DOT_GRID("dot_grid", "ডট-গ্রিড জার্নাল (Dot Grid)", "⠿", "বুলেট জার্নাল ও মিনিমালিস্ট স্কেচবুক ডট", 0.14f, 0.10f, 0xFFFCFBF8),
  ISOMETRIC_GRID("isometric_grid", "আইসোমেট্রিক গ্রিড (Isometric)", "◇", "আর্কিটেকচারাল ও থ্রি-ডি ডিজাইন ত্রিভুজ গ্রিড", 0.12f, 0.08f, 0xFFF9FAFB)
}

enum class PaperFrameStyle(
  val id: String,
  val title: String,
  val icon: String
) {
  NONE("none", "সাধারণ", "▭"),
  RING_BOUND("ring_bound", "রিং-বাউন্ড", "📓"),
  WASHI_TAPE("washi_tape", "ওয়াশি টেপ", "🩹")
}

enum class PaperFormatPreset(
  val id: String,
  val label: String,
  val subtitle: String,
  val aspectW: Int,
  val aspectH: Int
) {
  REELS_9_16("9_16", "9:16", "Reels / Shorts", 9, 16),
  PORTRAIT_4_5("4_5", "4:5", "Instagram", 4, 5),
  SQUARE_1_1("1_1", "1:1", "Square", 1, 1),
  PRINT_A4("a4", "A4", "Print Sheet", 210, 297);

  val ratio: Float get() = aspectW.toFloat() / aspectH.toFloat()
}

enum class ProportionGridType(
  val id: String,
  val title: String,
  val icon: String,
  val description: String,
  val divisionsX: Int,
  val divisionsY: Int,
  val isWritingGrid: Boolean = false
) {
  OFF("off", "গ্রিড বন্ধ (Off)", "✕", "কোনো গ্রিড প্রদর্শিত হবে না", 0, 0, false),
  // Writing & Calligraphy Ruled Guides (বাংলা ও ইংরেজি লেখালেখি)
  RULED_WIDE("ruled_wide", "রুলড লাইন — চওড়া", "📝", "বড় বাংলা ও ইংরেজি লেখার সোজা খাতার দাগ", 0, 8, true),
  RULED_FINE("ruled_fine", "নোটবুক লাইন — সরু", "📓", "ছোট ও পরিপাটি লেখার ঘন সোজা দাগ", 0, 13, true),
  BANGLA_MATRA("bangla_matra", "বাংলা মাত্রা ও বেসলাইন", "অ", "উপরে মাত্রা, মাঝের বডি ও নিচে কার/ফলার মাপ", 0, 6, true),
  ENGLISH_FOUR_LINE("english_four", "ইংরেজি ফোর-লাইন", "Aa", "হ্যান্ডরাইটিং ও ক্যালিগ্রাফির ৪-দাগ গাইড", 0, 5, true),
  CALLIGRAPHY_SLANT("slant_55", "ক্যালিগ্রাফি স্ল্যান্ট (৫৫°)", "✒️", "বাঁকা ও স্টাইলিশ অক্ষর লেখার কোণ গাইড", 0, 6, true),
  // Classic Drawing & Portrait Proportion Grids
  RULE_OF_THIRDS("thirds", "৩x৩ রুল অব থার্ডস (Rule of Thirds)", "📐", "পোর্ট্রেট ফোকাস ও ৩ ভাগে ৩ ভাগ অনুপাত", 3, 3, false),
  GRID_4X4("grid_4", "৪x৪ ক্লাসিক গ্রিড (16 Blocks)", "▦", "মুখের অ্যানাটমি ও চোখের মাপ (১৬ ঘর)", 4, 4, false),
  GRID_8X8("grid_8", "৮x৮ হাই-ডিটেইল গ্রিড (64 Blocks)", "▦", "চোখ, নাক, ঠোঁট নিখুঁত মাপার ফাইন গ্রিড (৬৪ ঘর)", 8, 8, false),
  DIAGONAL("diagonal", "ডায়াগনাল ক্রস গাইড (Diagonal Cross)", "⤢", "পার্সপেক্টিভ ও ব্যালান্স ক্রস অক্ষ", 2, 2, false)
}

enum class GridLineStyle(val label: String) {
  DOTTED("মৃদু ডটেড ফোটা"),
  DASHED("ড্যাশড সূক্ষ্ম রেখা"),
  SOLID("হালকা সলিড লাইন")
}

data class ArtistGridConfig(
  val type: ProportionGridType = ProportionGridType.OFF,
  val opacity: Float = 0.55f,
  val lineStyle: GridLineStyle = GridLineStyle.SOLID,
  val showCoordinates: Boolean = true,
  val showMarginLine: Boolean = true,
  val lineSpacingScale: Float = 1.0f,
  val color: Color = Color(0xFF2563EB)
)

enum class SymmetryMode(val displayName: String, val icon: String, val description: String) {
  OFF("অফ (Off)", "✕", "সাধারণ ফ্রিহ্যান্ড ড্রয়িং"),
  VERTICAL("ভার্টিক্যাল (পোর্ট্রেট মিরর)", "🪞", "বাম পাশে চোখ/নাক আঁকলে ডানে নিখুঁত তৈরি হবে"),
  HORIZONTAL("হরাইজন্টাল (আড়াআড়ি)", "⬍", "উপর-নিচে সমান মিরর"),
  QUAD("৪-অক্ষ (Quad Mirror)", "✚", "চার কোণে একযোগে ৪টি প্রতিবিম্ব"),
  RADIAL_8("রেডিয়াল মান্ডালা (Mandala 8x)", "☸", "৮-অক্ষে অপূর্ব সার্কুলার মান্ডালা আর্ট")
}

enum class StabilizerStrength(val displayName: String, val levelPercent: Int, val weight: Float) {
  OFF("অফ (Raw Freehand)", 0, 0.0f),
  LIGHT("হালকা স্ট্যাবিলাইজার (Light 30%)", 30, 0.35f),
  SMOOTH("মাখনের মতো স্মুথ (Smooth 65%)", 65, 0.65f),
  STREAMLINE("আল্ট্রা স্ট্রিমলাইন (Streamline 85%)", 85, 0.85f)
}

/**
 * Generates symmetric stroke points for mirroring and mandala drawing
 */
object SymmetryCalculator {
  fun computeSymmetricSets(
    points: List<StrokePoint>,
    mode: SymmetryMode,
    canvasWidth: Float,
    canvasHeight: Float
  ): List<List<StrokePoint>> {
    if (points.isEmpty() || mode == SymmetryMode.OFF) return emptyList()

    val cx = canvasWidth / 2f
    val cy = canvasHeight / 2f
    val result = mutableListOf<List<StrokePoint>>()

    when (mode) {
      SymmetryMode.OFF -> {}
      SymmetryMode.VERTICAL -> {
        // Vertical Mirror: Left <-> Right (Perfect for portrait faces, eyes, and eyebrows)
        result.add(points.map { pt ->
          val mirroredX = 2 * cx - pt.offset.x
          pt.copy(offset = Offset(mirroredX, pt.offset.y))
        })
      }
      SymmetryMode.HORIZONTAL -> {
        // Horizontal Mirror: Top <-> Bottom
        result.add(points.map { pt ->
          val mirroredY = 2 * cy - pt.offset.y
          pt.copy(offset = Offset(pt.offset.x, mirroredY))
        })
      }
      SymmetryMode.QUAD -> {
        // 4-Quadrant Symmetry
        // 1. Mirror X
        result.add(points.map { pt ->
          pt.copy(offset = Offset(2 * cx - pt.offset.x, pt.offset.y))
        })
        // 2. Mirror Y
        result.add(points.map { pt ->
          pt.copy(offset = Offset(pt.offset.x, 2 * cy - pt.offset.y))
        })
        // 3. Mirror Both X & Y
        result.add(points.map { pt ->
          pt.copy(offset = Offset(2 * cx - pt.offset.x, 2 * cy - pt.offset.y))
        })
      }
      SymmetryMode.RADIAL_8 -> {
        // 8-Fold Radial Mandala Symmetry (Rotations & Reflections around center)
        for (step in 1 until 8) {
          result.add(points.map { pt ->
            val dx = pt.offset.x - cx
            val dy = pt.offset.y - cy

            val (nx, ny) = when (step) {
              1 -> Pair(-dx, dy)      // Mirror X
              2 -> Pair(dx, -dy)      // Mirror Y
              3 -> Pair(-dx, -dy)     // Invert Both (180 deg)
              4 -> Pair(-dy, dx)      // 90 deg Rotate
              5 -> Pair(dy, -dx)      // 270 deg Rotate
              6 -> Pair(dy, dx)       // Diagonal Mirror 1
              else -> Pair(-dy, -dx)  // Diagonal Mirror 2
            }
            pt.copy(offset = Offset(cx + nx, cy + ny))
          })
        }
      }
    }
    return result
  }
}
