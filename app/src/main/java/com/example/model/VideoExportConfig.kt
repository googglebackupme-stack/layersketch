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
    description = "বাস্তব মানুষের হাত দিয়ে আর্ট করার ভাইরাল ভিজ্যুয়াল"
  )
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
    description = "লেখার ওপর নরম জুম হয়ে শেষে পুরো পেজ দেখাবে"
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
 * Combined visual realism settings for preview & MP4 export.
 */
data class StudioExportEffects(
  val deskStyle: StudioDeskStyle = StudioDeskStyle.WARM_WOOD,
  val enableStudioLighting: Boolean = true,
  val enableWetInkSheen: Boolean = true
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
 * Opening retention hooks: 1-second finished art flash + first 2-second animated title.
 */
data class ReelHookConfig(
  val enableFinalFlashHook: Boolean = true,
  val enableTitleOverlay: Boolean = false,
  val titleText: String = "শেষ পর্যন্ত দেখুন ✨",
  val titleFont: OverlayFontStyle = OverlayFontStyle.HIND_SILIGURI
)

/**
 * Outro artist signature & Follow CTA card displayed during the final 10-second showcase hold.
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
 * Motion behavior during the final 10-second canvas showcase hold.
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
  val showSafeZoneGuide: Boolean = false
)

/**
 * Shared math to compute exact drawing frames for both manual speed and 15/30/60s auto-fit presets.
 */
object ReelTimingCalculator {
  const val VIDEO_FPS = 30
  const val HOOK_FLASH_SECONDS = 1.0f
  const val TITLE_OVERLAY_SECONDS = 2.0f
  const val FINAL_HOLD_SECONDS = 10
  const val LIGHT_SWEEP_SECONDS = 1.35f

  data class Breakdown(
    val hookFrames: Int,
    val drawFrames: Int,
    val holdFrames: Int,
    val effectiveSpeedMultiplier: Float
  ) {
    val totalFrames: Int get() = hookFrames + drawFrames + holdFrames
    val hookSec: Float get() = hookFrames / VIDEO_FPS.toFloat()
    val drawSec: Float get() = drawFrames / VIDEO_FPS.toFloat()
    val holdSec: Float get() = holdFrames / VIDEO_FPS.toFloat()
    val totalSec: Float get() = totalFrames / VIDEO_FPS.toFloat()
  }

  /**
   * Smooth monotonic Speed Ramp curve mapping linear time u in [0..1] to timeline progress [0..1].
   * Starts gentle (~0.52x), accelerates through the middle (~1.38x), and eases smoothly at the end (~0.52x).
   */
  fun applySpeedRamp(linearProgress: Float, enabled: Boolean): Float {
    val u = linearProgress.coerceIn(0f, 1f)
    if (!enabled) return u
    // Integral of rate curve: 0.55 + 0.90 * sin^2(pi*u) = 1.0 - 0.45*cos(2*pi*u)
    // Exact normalized integral from 0 to u: u - (0.45 / (2*pi)) * sin(2*pi*u)
    // Always strictly monotonic because min rate = 0.55 > 0, exact 0 at 0 and 1 at 1!
    val amp = 0.45f / (2f * Math.PI.toFloat())
    return (u - amp * kotlin.math.sin(2f * Math.PI * u).toFloat()).coerceIn(0f, 1f)
  }

  fun compute(
    baseDrawFrames: Int,
    manualSpeedMultiplier: Float,
    preset: TargetDurationPreset,
    enableFinalFlashHook: Boolean
  ): Breakdown {
    val hookFrames = if (enableFinalFlashHook) (VIDEO_FPS * HOOK_FLASH_SECONDS).toInt() else 0
    val holdFrames = VIDEO_FPS * FINAL_HOLD_SECONDS
    val safeBase = baseDrawFrames.coerceAtLeast(30)
    val targetTotal = preset.targetTotalSeconds

    return if (targetTotal != null) {
      val desiredDrawSec = (targetTotal - (hookFrames / VIDEO_FPS.toFloat()) - FINAL_HOLD_SECONDS)
        .coerceAtLeast(4.0f)
      val drawFrames = (desiredDrawSec * VIDEO_FPS).toInt().coerceIn(VIDEO_FPS * 4, 2400)
      val effectiveSpeed = (safeBase.toFloat() / drawFrames.toFloat()).coerceIn(0.15f, 20.0f)
      Breakdown(hookFrames, drawFrames, holdFrames, effectiveSpeed)
    } else {
      val clampedSpeed = manualSpeedMultiplier.coerceIn(0.15f, 15.0f)
      val drawFrames = (safeBase.toFloat() / clampedSpeed).toInt().coerceIn(30, 2400)
      Breakdown(hookFrames, drawFrames, holdFrames, clampedSpeed)
    }
  }
}
