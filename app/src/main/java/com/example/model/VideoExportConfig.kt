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

