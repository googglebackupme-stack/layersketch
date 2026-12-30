package com.example.model

/**
 * Pen / Hand visual styles for drawing overlay animation in video and preview.
 */
enum class PenStyle(
  val id: String,
  val title: String,
  val icon: String,
  val description: String
) {
  DIGITAL_STYLUS(
    id = "digital_stylus",
    title = "ডিজিটাল স্টাইলাস",
    icon = "✒️",
    description = "চকচকে ক্রোম ও গোল্ডেন এক্সেন্টসহ আধুনিক স্টাইলাস পেন"
  ),
  GRAPHITE_PENCIL(
    id = "graphite_pencil",
    title = "কাঠের পেনসিল",
    icon = "✏️",
    description = "ক্লাসিক সিডার কাঠের বডি, গ্রাফাইট লেড ও পিংক রাবার"
  ),
  FOUNTAIN_PEN(
    id = "fountain_pen",
    title = "ফাউন্টেন পেন",
    icon = "🖋️",
    description = "রাজকীয় ডার্ক ল্যাকার ও সোনালী খোদাইকৃত নিব"
  ),
  ART_MARKER(
    id = "art_marker",
    title = "কালার মার্কার",
    icon = "🖍️",
    description = "ডিজাইনার চিজেল-টিপ আর্ট মার্কার পেন"
  ),
  ARTIST_HAND(
    id = "artist_hand",
    title = "শিল্পী হাত ও কলম",
    icon = "✍️",
    description = "বাস্তব মানুষের হাত দিয়ে আর্ট করার ভাইরাল ভিজ্যুয়াল"
  ),
  CALLIGRAPHY_BRUSH(
    id = "calligraphy_brush",
    title = "ক্যালিগ্রাফি ব্রাশ",
    icon = "🖌️",
    description = "নমনীয় ওয়েট ব্রিসলযুক্ত কালো/সোনালী ক্যালিগ্রাফি ব্রাশ পেন"
  ),
  BAMBOO_QALAM(
    id = "bamboo_qalam",
    title = "বাঁশের কলম (Qalam)",
    icon = "🎋",
    description = "ঐতিহ্যবাহী চিজেল-কাট বাঁশের ক্যালিগ্রাফি কলম"
  ),
  CHARCOAL_STICK(
    id = "charcoal_stick",
    title = "চারকোল স্টিক",
    icon = "🪨",
    description = "ম্যাট কালো খসখসে চারকোল ও কয়লা স্কেচিং স্টিক"
  ),
  MECHANICAL_PENCIL(
    id = "mechanical_pencil",
    title = "মেকানিক্যাল পেন্সিল",
    icon = "📐",
    description = "সূক্ষ্ম ০.৩/০.৫ মিমি ড্রাফটিং লিড পেন্সিল ও ধাতব গ্রিপ"
  ),
  BLENDING_STUMP(
    id = "blending_stump",
    title = "ব্লেন্ডিং স্টাম্প",
    icon = "🌫️",
    description = "পেপার টর্টিলন ও স্মাজ ব্লেন্ডিং স্টিক (নরম শেডিং)"
  ),
  DIP_GPEN(
    id = "dip_gpen",
    title = "জি-পেন (G-Pen Nib)",
    icon = "🪶",
    description = "মাঙ্গা ও ইঙ্ক স্কেচিংয়ের জন্য ক্লাসিক ডিপ জি-পেন নিব"
  ),
  SANGUINE_CRAYON(
    id = "sanguine_crayon",
    title = "স্যাঙ্গুইন ক্রেয়ন",
    icon = "🧱",
    description = "রেনেসাঁস পোর্ট্রেটের উষ্ণ টেরাকোটা ও লালচে চক স্টিক"
  );

  companion object {
    fun fromDrawingTool(toolType: DrawingToolType): PenStyle = when (toolType) {
      DrawingToolType.BRUSH_PEN, DrawingToolType.WATERCOLOR, DrawingToolType.FLAT_BRISTLE, DrawingToolType.DRY_FAN_BRUSH -> CALLIGRAPHY_BRUSH
      DrawingToolType.DIP_PEN, DrawingToolType.METALLIC_GOLD_PEN -> DIP_GPEN
      DrawingToolType.CHARCOAL, DrawingToolType.CHARCOAL_STICK, DrawingToolType.CONTE, DrawingToolType.SOFT_CHALK -> CHARCOAL_STICK
      DrawingToolType.MECH_PENCIL, DrawingToolType.TECH_PEN, DrawingToolType.HAIR_PEN -> MECHANICAL_PENCIL
      DrawingToolType.BLENDER, DrawingToolType.AIRBRUSH, DrawingToolType.PALETTE_KNIFE -> BLENDING_STUMP
      DrawingToolType.SANGUINE, DrawingToolType.OIL_PASTEL -> SANGUINE_CRAYON
      DrawingToolType.MARKER, DrawingToolType.HIGHLIGHT_PEN, DrawingToolType.NEON_GLOW -> ART_MARKER
      DrawingToolType.PEN -> FOUNTAIN_PEN
      DrawingToolType.PENCIL, DrawingToolType.HATCHING, DrawingToolType.GRAPHITE_STICK, DrawingToolType.COLORED_PENCIL -> GRAPHITE_PENCIL
      DrawingToolType.ERASER -> DIGITAL_STYLUS
    }
  }
}

/**
 * Playback & video export speed options for TikTok, Reels, Shorts and detailed tutorials.
 */
enum class ExportSpeed(
  val multiplier: Float,
  val label: String,
  val tag: String
) {
  SPEED_0_2X(0.2f, "০.২x", "আল্ট্রা স্লো-মোশন"),
  SPEED_0_35X(0.35f, "০.৩৫x", "স্লো টিউটোরিয়াল"),
  SPEED_0_5X(0.5f, "০.৫x", "ধীর ও নিখুঁত"),
  SPEED_0_75X(0.75f, "০.৭৫x", "রিল্যাক্সড ড্রয়িং"),
  SPEED_1X(1.0f, "১.০x", "স্বাভাবিক স্পিড"),
  SPEED_2X(2.0f, "২.০x", "দ্রুত আর্ট"),
  SPEED_5X(5.0f, "৫.০x", "টাইমল্যাপস"),
  SPEED_10X(10.0f, "১০.০x", "রিলস / শর্টস")
}

/**
 * Watermark position placement corners.
 */
enum class WatermarkPosition(
  val label: String
) {
  BOTTOM_RIGHT("নিচে ডানে (Bottom Right)"),
  BOTTOM_LEFT("নিচে বামে (Bottom Left)"),
  TOP_RIGHT("উপরে ডানে (Top Right)"),
  TOP_LEFT("উপরে বামে (Top Left)")
}

/**
 * Watermark / Artist Signature configuration for video branding and protection.
 */
data class WatermarkConfig(
  val enabled: Boolean = false,
  val text: String = "Art by Mahfuj",
  val position: WatermarkPosition = WatermarkPosition.BOTTOM_RIGHT,
  val opacity: Float = 0.85f
)

/**
 * Smooth camera zoom behavior for video preview and MP4 export.
 * Designed to avoid jarring jumps, black borders, or viewer fatigue.
 */
enum class ExportCameraMode(
  val id: String,
  val title: String,
  val shortLabel: String,
  val icon: String,
  val maxZoom: Float,
  val description: String
) {
  FIXED(
    id = "fixed",
    title = "ফিক্সড (১.০x)",
    shortLabel = "ফিক্সড",
    icon = "🖼️",
    maxZoom = 1.0f,
    description = "পুরো ক্যানভাস শুরু থেকে শেষ পর্যন্ত স্থির থাকবে"
  ),
  GENTLE_ZOOM(
    id = "gentle",
    title = "সিনেমাটিক (মৃদু)",
    shortLabel = "সিনেমাটিক",
    icon = "🎥",
    maxZoom = 1.24f,
    description = "লেখার ওপর নরম জুম হয়ে শেষে পুরো পেজ দেখাবে"
  ),
  PEN_FOLLOW(
    id = "follow",
    title = "কলম ফলো (স্মুথ)",
    shortLabel = "কলম ফলো",
    icon = "🎯",
    maxZoom = 1.48f,
    description = "ঝাঁকুনি ছাড়া কলমের কাছাকাছি ফলো করবে ও শেষে জুম-আউট করবে"
  ),
  CINEMATIC_SMART(
    id = "smart",
    title = "স্মার্ট অটো (ডিটেইল জুম)",
    shortLabel = "স্মার্ট অটো",
    icon = "✨",
    maxZoom = 1.62f,
    description = "সূক্ষ্ম অক্ষর/চোখে ধীরে জুম-ইন, বড় রেখায় জুম-আউট ও শেষে স্লো রিভিল"
  )
}

/**
 * Overhead desk environment framing the drawing sheet in preview & exported MP4 videos.
 */
enum class StudioDeskStyle(
  val id: String,
  val label: String,
  val icon: String,
  val paperScaleFactor: Float
) {
  NONE("none", "শুধু কাগজ", "📄", 1.0f),
  WARM_WOOD("warm_wood", "কাঠের টেবিল", "🪵", 0.86f),
  DARK_STUDIO("dark_studio", "ডার্ক ডেস্ক", "🖤", 0.86f)
}

/**
 * Export video resolution options with balanced macroblock-aligned bitrate targets.
 */
enum class VideoResolution(
  val id: String,
  val label: String,
  val shortLabel: String,
  val maxDimensionPx: Float,
  val bitrateBps: Int
) {
  HD_720P("720p", "HD 720p (দ্রুত)", "720p", 1280f, 3_200_000),
  FULL_HD_1080P("1080p", "Full HD 1080p", "1080p", 1920f, 6_000_000)
}

/**
 * Native 4x5 ColorMatrix studio grading presets applied identically in live preview and MP4 export.
 */
enum class VideoColorGrade(
  val id: String,
  val label: String,
  val icon: String,
  val matrixValues: FloatArray?
) {
  ORIGINAL("original", "অরিজিনাল", "🎨", null),
  WARM_LAMP(
    "warm_lamp", "ওয়ার্ম ল্যাম্প", "🪔",
    floatArrayOf(
      1.06f, 0.02f, 0.00f, 0f, 8f,
      0.01f, 1.01f, 0.00f, 0f, 2f,
      0.00f, 0.00f, 0.90f, 0f, -6f,
      0f, 0f, 0f, 1f, 0f
    )
  ),
  COOL_DAYLIGHT(
    "cool_daylight", "ডেলাইট", "🌤️",
    floatArrayOf(
      0.95f, 0.00f, 0.00f, 0f, -4f,
      0.00f, 1.01f, 0.01f, 0f, 2f,
      0.00f, 0.02f, 1.08f, 0f, 8f,
      0f, 0f, 0f, 1f, 0f
    )
  ),
  VINTAGE_SEPIA(
    "vintage_sepia", "ভিন্টেজ", "📜",
    floatArrayOf(
      0.86f, 0.24f, 0.08f, 0f, 10f,
      0.16f, 0.78f, 0.08f, 0f, 2f,
      0.10f, 0.14f, 0.56f, 0f, -10f,
      0f, 0f, 0f, 1f, 0f
    )
  ),
  CRISP_BW(
    "crisp_bw", "সাদা-কালো", "🖤",
    floatArrayOf(
      0.33f, 0.59f, 0.11f, 0f, -6f,
      0.33f, 0.59f, 0.11f, 0f, -6f,
      0.33f, 0.59f, 0.11f, 0f, -6f,
      0f, 0f, 0f, 1f, 0f
    )
  )
}

/**
 * One-tap Reels/Shorts production presets applying timing, camera, audio, and look settings atomically.
 */
enum class ReelsExportPreset(
  val id: String,
  val label: String,
  val icon: String,
  val durationPreset: TargetDurationPreset,
  val cameraMode: ExportCameraMode,
  val colorGrade: VideoColorGrade,
  val enableSpeedRamp: Boolean,
  val enableLightSweep: Boolean,
  val enableFlashHook: Boolean,
  val asmrVolume: Float
) {
  VIRAL_ASMR_30S(
    id = "viral_asmr_30s",
    label = "ASMR ৩০s",
    icon = "🎧",
    durationPreset = TargetDurationPreset.REEL_30S,
    cameraMode = ExportCameraMode.CINEMATIC_SMART,
    colorGrade = VideoColorGrade.WARM_LAMP,
    enableSpeedRamp = true,
    enableLightSweep = true,
    enableFlashHook = true,
    asmrVolume = 0.95f
  ),
  CALM_TUTORIAL_60S(
    id = "calm_tutorial_60s",
    label = "টিউটোরিয়াল ৬০s",
    icon = "📚",
    durationPreset = TargetDurationPreset.REEL_60S,
    cameraMode = ExportCameraMode.PEN_FOLLOW,
    colorGrade = VideoColorGrade.COOL_DAYLIGHT,
    enableSpeedRamp = false,
    enableLightSweep = true,
    enableFlashHook = false,
    asmrVolume = 0.72f
  ),
  FAST_TIMELAPSE_15S(
    id = "fast_timelapse_15s",
    label = "টাইমল্যাপস ১৫s",
    icon = "⚡",
    durationPreset = TargetDurationPreset.REEL_15S,
    cameraMode = ExportCameraMode.FIXED,
    colorGrade = VideoColorGrade.ORIGINAL,
    enableSpeedRamp = true,
    enableLightSweep = true,
    enableFlashHook = true,
    asmrVolume = 0.50f
  )
}

/**
 * Combined visual realism settings for preview & MP4 export.
 */
data class StudioExportEffects(
  val deskStyle: StudioDeskStyle = StudioDeskStyle.WARM_WOOD,
  val enableStudioLighting: Boolean = true,
  val enableWetInkSheen: Boolean = true,
  val enableDynamicHandShadow: Boolean = true,
  val enablePaperParallax: Boolean = true,
  val enableAnimatedDeskProps: Boolean = true,
  val colorGrade: VideoColorGrade = VideoColorGrade.ORIGINAL
)

/**
 * One-tap Reels/Shorts target duration presets with automatic drawing speed fitting.
 */
enum class TargetDurationPreset(
  val id: String,
  val shortLabel: String,
  val targetTotalSeconds: Int?
) {
  REEL_15S("15s", "১৫ সে.", 15),
  REEL_30S("30s", "৩০ সে.", 30),
  REEL_60S("60s", "৬০ সে.", 60),
  AUTO_CUSTOM("custom", "কাস্টম", null)
}

/**
 * Bundled font options for hook titles and outro signature cards.
 */
enum class OverlayFontStyle(
  val id: String,
  val label: String,
  val resName: String
) {
  HIND_SILIGURI("hind_siliguri", "হিন্দ শিলিগুড়ি", "hind_siliguri"),
  TIRO_BANGLA("tiro_bangla", "তিরো বাংলা", "tiro_bangla"),
  GALADA("galada", "গলাদা", "galada"),
  DANCING_SCRIPT("dancing_script", "ড্যান্সিং", "dancing_script"),
  CAVEAT("caveat", "ক্যাভিয়েট", "caveat"),
  PLAYFAIR_DISPLAY("playfair_display", "প্লেফেয়ার", "playfair_display")
}

/**
 * Placement corner for the Reference Photo Picture-in-Picture box.
 */
enum class PipCorner(val label: String) {
  TOP_RIGHT("উপরে ডানে"),
  TOP_LEFT("উপরে বামে"),
  BOTTOM_RIGHT("নিচে ডানে"),
  BOTTOM_LEFT("নিচে বামে")
}

/**
 * Size multiplier for the Reference Photo PiP box.
 */
enum class PipSize(val label: String, val widthFraction: Float) {
  SMALL("ছোট", 0.22f),
  MEDIUM("মাঝারি", 0.30f)
}

/**
 * Selectable opening hook styles shared identically between live preview and MP4 export.
 */
enum class HookStyle(
  val id: String,
  val label: String,
  val durationSec: Float
) {
  FINAL_FLASH("final_flash", "শেষ ছবির ঝলক", 1.0f),
  QUESTION("question", "প্রশ্ন", 2.0f),
  BEFORE_AFTER("before_after", "আগে-পরে", 2.0f)
}

/**
 * Vertical placement for custom cover thumbnail text overlay.
 */
enum class ThumbnailPosition(val label: String) {
  TOP("উপরে"),
  BOTTOM("নিচে")
}

/**
 * Contrast style for custom cover thumbnail text overlay.
 */
enum class ThumbnailStyle(val label: String) {
  DARK("ডার্ক"),
  LIGHT("লাইট")
}

/**
 * Optional cover thumbnail text overlay configuration.
 * When disabled or text is blank, automatic cover saving behaves identically to before.
 */
data class ThumbnailTextConfig(
  val enabled: Boolean = false,
  val text: String = "",
  val position: ThumbnailPosition = ThumbnailPosition.BOTTOM,
  val style: ThumbnailStyle = ThumbnailStyle.DARK
)

/**
 * Opening retention hooks + optional seamless loop ending.
 * All new fields have defaults matching the previous behavior.
 */
data class ReelHookConfig(
  val enableFinalFlashHook: Boolean = true,
  val enableTitleOverlay: Boolean = false,
  val titleText: String = "শেষ পর্যন্ত দেখুন ✨",
  val titleFont: OverlayFontStyle = OverlayFontStyle.HIND_SILIGURI,
  val hookStyle: HookStyle = HookStyle.FINAL_FLASH,
  val questionText: String = "শেষে কী হবে, দেখুন!",
  val enableLoopEnding: Boolean = false
)

/**
 * Outro artist signature & Follow CTA card displayed during the final showcase hold.
 */
data class OutroCardConfig(
  val enabled: Boolean = true,
  val artistName: String = "Art by Mahfuj",
  val socialHandle: String = "@mahfujdrawing",
  val ctaText: String = "ফলো করুন",
  val signatureFont: OverlayFontStyle = OverlayFontStyle.DANCING_SCRIPT
)

/**
 * Corner Reference Photo Picture-in-Picture configuration (uses zero-permission Photo Picker).
 */
data class ReferencePipConfig(
  val enabled: Boolean = false,
  val imageUriString: String? = null,
  val corner: PipCorner = PipCorner.TOP_RIGHT,
  val size: PipSize = PipSize.SMALL
)

/**
 * Audio mixer configuration: tool-specific procedural ASMR + custom user music track.
 */
data class StudioAudioConfig(
  val enableToolSpecificAsmr: Boolean = true,
  val asmrVolume: Float = 0.85f,
  val customMusicUriString: String? = null,
  val customMusicName: String? = null,
  val musicVolume: Float = 0.55f,
  val enableMusicFadeOut: Boolean = true
)

/**
 * Motion behavior during the final canvas showcase hold.
 */
enum class FinalHoldMotionStyle(val label: String) {
  CINEMATIC_ZOOM_IN("সিনেমাটিক জুম"),
  STATIC("স্থির ক্যানভাস")
}

/**
 * Complete Reels/Shorts studio export bundle shared between live preview and MP4 exporter.
 */
data class ReelExportPackage(
  val durationPreset: TargetDurationPreset = TargetDurationPreset.AUTO_CUSTOM,
  val hookConfig: ReelHookConfig = ReelHookConfig(),
  val outroConfig: OutroCardConfig = OutroCardConfig(),
  val pipConfig: ReferencePipConfig = ReferencePipConfig(),
  val audioConfig: StudioAudioConfig = StudioAudioConfig(),
  val finalHoldMotion: FinalHoldMotionStyle = FinalHoldMotionStyle.CINEMATIC_ZOOM_IN,
  val enableSpeedRamp: Boolean = true,
  val enableLightSweepReveal: Boolean = true,
  val saveCoverThumbnail: Boolean = true,
  val showSafeZoneGuide: Boolean = false,
  val resolution: VideoResolution = VideoResolution.FULL_HD_1080P,
  val thumbnailTextConfig: ThumbnailTextConfig = ThumbnailTextConfig()
)

/**
 * Shared math to compute exact drawing frames for both manual speed and 15/30/60s auto-fit presets.
 * Hook duration and optional 0.8s loop ending are included inside target presets, never added on top.
 */
object ReelTimingCalculator {
  const val VIDEO_FPS = 30
  const val HOOK_FLASH_SECONDS = 1.0f
  const val HOOK_QUESTION_SECONDS = 2.0f
  const val HOOK_BEFORE_AFTER_SECONDS = 2.0f
  const val TITLE_OVERLAY_SECONDS = 2.0f
  const val FINAL_HOLD_SECONDS = 10
  const val LOOP_ENDING_SECONDS = 0.8f
  const val LIGHT_SWEEP_SECONDS = 1.35f

  data class Breakdown(
    val hookFrames: Int,
    val drawFrames: Int,
    val holdFrames: Int,
    val effectiveSpeedMultiplier: Float,
    val loopFrames: Int = 0
  ) {
    val totalFrames: Int get() = hookFrames + drawFrames + holdFrames + loopFrames
    val hookSec: Float get() = hookFrames / VIDEO_FPS.toFloat()
    val drawSec: Float get() = drawFrames / VIDEO_FPS.toFloat()
    val holdSec: Float get() = holdFrames / VIDEO_FPS.toFloat()
    val loopSec: Float get() = loopFrames / VIDEO_FPS.toFloat()
    val totalSec: Float get() = totalFrames / VIDEO_FPS.toFloat()
  }

  /**
   * Smooth monotonic Speed Ramp curve mapping linear time u in [0..1] to timeline progress [0..1].
   * Starts gentle (~0.52x), accelerates through the middle (~1.38x), and eases smoothly at the end (~0.52x).
   */
  fun applySpeedRamp(linearProgress: Float, enabled: Boolean): Float {
    val u = linearProgress.coerceIn(0f, 1f)
    if (!enabled) return u
    val amp = 0.45f / (2f * Math.PI.toFloat())
    return (u - amp * kotlin.math.sin(2f * Math.PI * u).toFloat()).coerceIn(0f, 1f)
  }

  fun compute(
    baseDrawFrames: Int,
    manualSpeedMultiplier: Float,
    preset: TargetDurationPreset,
    enableFinalFlashHook: Boolean,
    hookStyle: HookStyle = HookStyle.FINAL_FLASH,
    enableLoopEnding: Boolean = false
  ): Breakdown {
    val hookDurSec = if (enableFinalFlashHook) {
      when (hookStyle) {
        HookStyle.FINAL_FLASH -> HOOK_FLASH_SECONDS
        HookStyle.QUESTION -> HOOK_QUESTION_SECONDS
        HookStyle.BEFORE_AFTER -> HOOK_BEFORE_AFTER_SECONDS
      }
    } else 0f
    val hookFrames = (VIDEO_FPS * hookDurSec).toInt()
    val loopFrames = if (enableLoopEnding) (VIDEO_FPS * LOOP_ENDING_SECONDS).toInt() else 0
    val safeBase = baseDrawFrames.coerceAtLeast(30)
    val targetTotal = preset.targetTotalSeconds

    return if (targetTotal != null) {
      val targetFrames = targetTotal * VIDEO_FPS
      val minDrawFrames = VIDEO_FPS * 4
      val defaultHoldFrames = VIDEO_FPS * FINAL_HOLD_SECONDS
      // Reserve hook + loop inside target preset; if 15s gets tight, gently shorten hold to keep drawing visible
      val availableForDrawAndHold = (targetFrames - hookFrames - loopFrames).coerceAtLeast(minDrawFrames + VIDEO_FPS)
      val holdFrames = defaultHoldFrames.coerceAtMost((availableForDrawAndHold - minDrawFrames).coerceAtLeast(VIDEO_FPS * 2))
      val drawFrames = (availableForDrawAndHold - holdFrames).coerceIn(minDrawFrames, 2400)
      val effectiveSpeed = (safeBase.toFloat() / drawFrames.toFloat()).coerceIn(0.15f, 20.0f)
      Breakdown(hookFrames, drawFrames, holdFrames, effectiveSpeed, loopFrames)
    } else {
      val holdFrames = VIDEO_FPS * FINAL_HOLD_SECONDS
      val clampedSpeed = manualSpeedMultiplier.coerceIn(0.15f, 15.0f)
      val drawFrames = (safeBase.toFloat() / clampedSpeed).toInt().coerceIn(30, 2400)
      Breakdown(hookFrames, drawFrames, holdFrames, clampedSpeed, loopFrames)
    }
  }
}
