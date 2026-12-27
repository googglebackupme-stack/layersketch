package com.example.model

import org.json.JSONArray
import org.json.JSONObject

/**
 * Categories for offline Bangla social post-text generation.
 */
enum class PostCategory(val id: String, val label: String) {
  CALLIGRAPHY("calligraphy", "ক্যালিগ্রাফি"),
  PENCIL_SKETCH("pencil_sketch", "পেন্সিল স্কেচ"),
  COLOR_ART("color_art", "রঙিন আঁকা"),
  TUTORIAL("tutorial", "টিউটোরিয়াল"),
  OTHER("other", "অন্যান্য")
}

/**
 * Generated & editable post-text fields tracked for manual-edit overwrite protection.
 */
enum class PostTextField {
  FACEBOOK_CAPTION,
  YOUTUBE_TITLE,
  YOUTUBE_DESCRIPTION,
  YOUTUBE_TAGS,
  PINNED_COMMENT,
  THUMBNAIL_TEXT
}

/**
 * Complete persisted state of the offline post-text generator.
 */
data class PostTextPackState(
  val topic: String = "",
  val category: PostCategory = PostCategory.CALLIGRAPHY,
  val variationIndex: Int = 0,
  val facebookCaption: String = "",
  val youtubeTitle: String = "",
  val youtubeDescription: String = "",
  val youtubeTags: String = "",
  val pinnedComment: String = "",
  val thumbnailText: String = "",
  val dirtyFields: Set<PostTextField> = emptySet()
) {
  val hasGeneratedContent: Boolean
    get() = facebookCaption.isNotBlank() ||
      youtubeTitle.isNotBlank() ||
      youtubeDescription.isNotBlank() ||
      youtubeTags.isNotBlank() ||
      pinnedComment.isNotBlank() ||
      thumbnailText.isNotBlank()

  val hasManualEdits: Boolean
    get() = dirtyFields.isNotEmpty()

  fun toCombinedCopyText(): String = buildString {
    if (facebookCaption.isNotBlank()) {
      appendLine("【ফেসবুক ক্যাপশন】")
      appendLine(facebookCaption.trim())
      appendLine()
    }
    if (youtubeTitle.isNotBlank()) {
      appendLine("【ইউটিউব টাইটেল】")
      appendLine(youtubeTitle.trim())
      appendLine()
    }
    if (youtubeDescription.isNotBlank()) {
      appendLine("【ইউটিউব বিবরণ】")
      appendLine(youtubeDescription.trim())
      appendLine()
    }
    if (youtubeTags.isNotBlank()) {
      appendLine("【ইউটিউব ট্যাগ】")
      appendLine(youtubeTags.trim())
      appendLine()
    }
    if (pinnedComment.isNotBlank()) {
      appendLine("【পিন করা কমেন্ট】")
      appendLine(pinnedComment.trim())
      appendLine()
    }
    if (thumbnailText.isNotBlank()) {
      appendLine("【থাম্বনেইলের লেখা】")
      append(thumbnailText.trim())
    }
  }.trim()

  fun toJson(): String {
    val obj = JSONObject()
    obj.put("topic", topic)
    obj.put("category", category.name)
    obj.put("variationIndex", variationIndex)
    obj.put("facebookCaption", facebookCaption)
    obj.put("youtubeTitle", youtubeTitle)
    obj.put("youtubeDescription", youtubeDescription)
    obj.put("youtubeTags", youtubeTags)
    obj.put("pinnedComment", pinnedComment)
    obj.put("thumbnailText", thumbnailText)
    val dirtyArr = JSONArray()
    dirtyFields.forEach { dirtyArr.put(it.name) }
    obj.put("dirtyFields", dirtyArr)
    return obj.toString()
  }

  companion object {
    fun fromJson(raw: String?): PostTextPackState {
      if (raw.isNullOrBlank()) return PostTextPackState()
      return try {
        val obj = JSONObject(raw)
        val cat = try {
          PostCategory.valueOf(obj.optString("category", PostCategory.CALLIGRAPHY.name))
        } catch (_: Exception) {
          PostCategory.CALLIGRAPHY
        }
        val dirtySet = mutableSetOf<PostTextField>()
        val arr = obj.optJSONArray("dirtyFields")
        if (arr != null) {
          for (i in 0 until arr.length()) {
            try {
              dirtySet.add(PostTextField.valueOf(arr.getString(i)))
            } catch (_: Exception) {}
          }
        }
        PostTextPackState(
          topic = obj.optString("topic", ""),
          category = cat,
          variationIndex = obj.optInt("variationIndex", 0),
          facebookCaption = obj.optString("facebookCaption", ""),
          youtubeTitle = obj.optString("youtubeTitle", ""),
          youtubeDescription = obj.optString("youtubeDescription", ""),
          youtubeTags = obj.optString("youtubeTags", ""),
          pinnedComment = obj.optString("pinnedComment", ""),
          thumbnailText = obj.optString("thumbnailText", ""),
          dirtyFields = dirtySet
        )
      } catch (_: Exception) {
        PostTextPackState()
      }
    }
  }
}

/**
 * 100% offline Bangla post-text template generator.
 * 5 categories x 3 distinct template variations each — no network, no API key.
 */
object PostTextGenerator {

  private const val CHANNEL_NAME = "আঁকিবুঁকি | Shuvoa Drawing"
  const val VARIATIONS_PER_CATEGORY = 3

  private data class Template(
    val fbLines: (String) -> String,
    val ytTitle: (String) -> String,
    val ytDesc: (String) -> String,
    val ytTags: (String) -> String,
    val pinnedComment: (String) -> String,
    val thumbText: (String) -> String
  )

  fun generate(
    topicInput: String,
    category: PostCategory,
    variationIndex: Int
  ): PostTextPackState {
    val cleanTopic = topicInput.trim().ifBlank { defaultTopicFor(category) }
    val vIdx = ((variationIndex % VARIATIONS_PER_CATEGORY) + VARIATIONS_PER_CATEGORY) % VARIATIONS_PER_CATEGORY
    val tpl = templatesFor(category)[vIdx]

    return PostTextPackState(
      topic = topicInput,
      category = category,
      variationIndex = vIdx,
      facebookCaption = tpl.fbLines(cleanTopic),
      youtubeTitle = clampYoutubeTitle(tpl.ytTitle(cleanTopic)),
      youtubeDescription = tpl.ytDesc(cleanTopic),
      youtubeTags = tpl.ytTags(cleanTopic),
      pinnedComment = tpl.pinnedComment(cleanTopic),
      thumbnailText = limitWords(tpl.thumbText(cleanTopic), 5),
      dirtyFields = emptySet()
    )
  }

  private fun defaultTopicFor(category: PostCategory): String = when (category) {
    PostCategory.CALLIGRAPHY -> "সুন্দর ক্যালিগ্রাফি"
    PostCategory.PENCIL_SKETCH -> "পেন্সিল স্কেচ"
    PostCategory.COLOR_ART -> "রঙিন আর্ট"
    PostCategory.TUTORIAL -> "আঁকার সহজ কৌশল"
    PostCategory.OTHER -> "আজকের আঁকা"
  }

  private fun clampYoutubeTitle(title: String): String {
    val cleaned = title.replace(Regex("\\s+"), " ").trim()
    return if (cleaned.length <= 98) cleaned else cleaned.take(95).trimEnd() + "..."
  }

  private fun limitWords(text: String, maxWords: Int): String {
    val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return words.take(maxWords).joinToString(" ")
  }

  private fun templatesFor(category: PostCategory): List<Template> = when (category) {
    PostCategory.CALLIGRAPHY -> listOf(
      Template(
        fbLines = { t ->
          "আজ কলমের টানে লিখলাম: $t।\nপ্রতিটি বাঁক আর অক্ষরের ভারসাম্যে মন ভরে গেল।\nপুরো লেখাটি কেমন লাগলো?\n\n#ক্যালিগ্রাফি #হাতেরলেখা #আঁকিবুঁকি #Calligraphy #ArtVideo #HandLettering"
        },
        ytTitle = { t -> "$t | ক্যালিগ্রাফি ভিডিও" },
        ytDesc = { t ->
          "আজকের ভিডিওতে দেখুন $t লেখার পুরো প্রক্রিয়া।\nধাপে ধাপে শান্তভাবে অক্ষরগুলো ফুটিয়ে তোলা হয়েছে।\nআরও ক্যালিগ্রাফি ও আঁকার ভিডিও দেখতে সাবস্ক্রাইব করুন $CHANNEL_NAME।\n\n#ক্যালিগ্রাফি #আঁকিবুঁকি #Calligraphy #HandLettering #ArtReels"
        },
        ytTags = { t -> "$t, ক্যালিগ্রাফি, বাংলা ক্যালিগ্রাফি, calligraphy art, hand lettering, drawing video, আঁকিবুঁকি, Shuvoa Drawing" },
        pinnedComment = { _ -> "পরের ভিডিওতে কোন শব্দ বা লাইনটি ক্যালিগ্রাফিতে দেখতে চান?" },
        thumbText = { _ -> "কলমের টানে সুন্দর ক্যালিগ্রাফি" }
      ),
      Template(
        fbLines = { t ->
          "শুরু থেকে শেষ পর্যন্ত দেখুন—$t।\nধীর ও স্থির টানে লেখাটি কেমন হয়েছে?\nআপনার পছন্দের ফন্ট বা স্টাইল কোনটি?\n\n#ক্যালিগ্রাফি #শিল্পকলা #বাংলাআর্ট #CalligraphyArt #SatisfyingArt #PenArt"
        },
        ytTitle = { t -> "$t — শুরু থেকে শেষ ক্যালিগ্রাফি" },
        ytDesc = { t ->
          "সাদা কাগজে $t লেখার শান্ত ও আরামদায়ক ভিডিও।\nASMR সাউন্ডসহ পুরো প্রক্রিয়াটি উপভোগ করুন।\nনতুন আঁকা ও ক্যালিগ্রাফির জন্য সাবস্ক্রাইব করুন $CHANNEL_NAME।\n\n#ক্যালিগ্রাফি #ASMRArt #Calligraphy #BanglaArt #Lettering"
        },
        ytTags = { t -> "$t, calligraphy process, satisfying calligraphy, বাংলা আর্ট, কলমের লেখা, আঁকিবুঁকি, Shuvoa Drawing" },
        pinnedComment = { _ -> "এই লেখার কোন অংশটি আপনার সবচেয়ে ভালো লেগেছে?" },
        thumbText = { _ -> "শান্ত ক্যালিগ্রাফি শুরু থেকে শেষ" }
      ),
      Template(
        fbLines = { t ->
          "আজকের চর্চা: $t।\nসহজ কালি আর নিখুঁত চাপের ছোঁয়ায় তৈরি।\nএ ধরনের ক্যালিগ্রাফি ভিডিও কি আপনার ভালো লাগে?\n\n#হাতেরলেখা #ক্যালিগ্রাফি #শিল্প #LetteringArt #CalligraphyShorts #ArtBD"
        },
        ytTitle = { t -> "সহজভাবে $t লেখার দৃশ্য" },
        ytDesc = { t ->
          "আজ শেয়ার করলাম $t এর একটি পরিচ্ছন্ন ক্যালিগ্রাফি সেশন।\nঅক্ষরের গঠন ও মোটা-সরু টানের মজা দেখতে পুরো ভিডিওটি দেখুন।\nপাশে থাকতে সাবস্ক্রাইব করুন $CHANNEL_NAME।\n\n#ক্যালিগ্রাফি #হাতেরলেখা #CalligraphyShorts #ArtVideo #ShuvoaDrawing"
        },
        ytTags = { t -> "$t, calligraphy practice, arabic bangla calligraphy, art reels, আঁকিবুঁকি, Shuvoa Drawing" },
        pinnedComment = { _ -> "আপনি কি ক্যালিগ্রাফি শেখার ভিডিও দেখতে চান?" },
        thumbText = { _ -> "সহজ ও সুন্দর ক্যালিগ্রাফি" }
      )
    )

    PostCategory.PENCIL_SKETCH -> listOf(
      Template(
        fbLines = { t ->
          "শুধু পেন্সিল আর কাগজে আঁকলাম: $t।\nআলো-ছায়া আর শেডিং মিলিয়ে ধীরে ধীরে ফুটে উঠলো ছবিটি।\nএই স্কেচটি ১০-এ কত দেবেন?\n\n#পেন্সিলস্কেচ #আঁকা #আঁকিবুঁকি #PencilSketch #Drawing #SketchArt"
        },
        ytTitle = { t -> "$t | পেন্সিল স্কেচ ভিডিও" },
        ytDesc = { t ->
          "আজকের পেন্সিল স্কেচ: $t।\nহালকা লাইন থেকে শুরু করে ধীরে ধীরে শেডিং ও ডিটেইল যোগ করা হয়েছে।\nএমন আরও স্কেচ ভিডিও দেখতে সাবস্ক্রাইব করুন $CHANNEL_NAME।\n\n#পেন্সিলস্কেচ #আঁকিবুঁকি #PencilDrawing #Sketching #ArtShorts"
        },
        ytTags = { t -> "$t, পেন্সিল স্কেচ, pencil sketch, realistic drawing, shading art, আঁকিবুঁকি, Shuvoa Drawing" },
        pinnedComment = { _ -> "পরের স্কেচে কী আঁকলে আপনার ভালো লাগবে?" },
        thumbText = { _ -> "পেন্সিলের টানে বাস্তব স্কেচ" }
      ),
      Template(
        fbLines = { t ->
          "একটি সাদা কাগজ থেকে $t হয়ে ওঠার গল্প।\nগ্রাফাইটের নরম শেডিং আর সূক্ষ্ম দাগে তৈরি আজকের কাজ।\nপুরো প্রক্রিয়ার কোন ধাপটি সবচেয়ে পছন্দ হলো?\n\n#স্কেচ #ছবিআঁকা #শিল্প #GraphiteDrawing #PencilArt #Sketchbook"
        },
        ytTitle = { t -> "সাদা কাগজে $t — পেন্সিল ড্রয়িং" },
        ytDesc = { t ->
          "সাদা কাগজ থেকে ধীরে ধীরে $t কীভাবে তৈরি হলো, দেখুন এই ভিডিওতে।\nনরম শেডিং আর পরিষ্কার লাইনে স্কেচটি সাজানো হয়েছে।\nনিয়মিত আঁকার ভিডিও পেতে সাবস্ক্রাইব করুন $CHANNEL_NAME।\n\n#স্কেচ #PencilArt #GraphiteSketch #DrawingReels #BanglaArt"
        },
        ytTags = { t -> "$t, graphite sketch, pencil shading, drawing timelapse, ছবি আঁকা, আঁকিবুঁকি, Shuvoa Drawing" },
        pinnedComment = { _ -> "আপনি কি পেন্সিল স্কেচ করতে পছন্দ করেন?" },
        thumbText = { _ -> "ধাপে ধাপে পেন্সিল স্কেচ" }
      ),
      Template(
        fbLines = { t ->
          "আজকের শান্ত স্কেচিং সময়: $t।\nকলম-পেন্সিল চলার মৃদু শব্দের সাথে দেখুন পুরো আঁকা।\nছবিটি কেমন হয়েছে কমেন্টে জানান?\n\n#ড্রয়িং #পেন্সিলআর্ট #আঁকিবুঁকি #SketchProcess #DrawingASMR #ArtLover"
        },
        ytTitle = { t -> "$t স্কেচিং ও শেডিং | ASMR আর্ট" },
        ytDesc = { t ->
          "পেন্সিলের মৃদু খসখসে শব্দের সাথে দেখুন $t এর সম্পূর্ণ স্কেচ।\nশান্ত মনে দেখার মতো একটি ছোট্ট আর্ট সেশন।\nআরও ভিডিওর জন্য সাবস্ক্রাইব করুন $CHANNEL_NAME।\n\n#DrawingASMR #PencilSketch #RelaxingArt #আঁকিবুঁকি #ShuvoaDrawing"
        },
        ytTags = { t -> "$t, sketching asmr, pencil drawing video, relax art, পেন্সিল আর্ট, আঁকিবুঁকি, Shuvoa Drawing" },
        pinnedComment = { _ -> "ASMR সাউন্ডসহ আঁকা দেখতে কেমন লাগে?" },
        thumbText = { _ -> "শান্ত স্কেচিং ও শেডিং" }
      )
    )

    PostCategory.COLOR_ART -> listOf(
      Template(
        fbLines = { t ->
          "রঙের ছোঁয়ায় আজ আঁকলাম: $t।\nপ্রতিটি রঙ মিশে গিয়ে ছবিটিতে নতুন প্রাণ এনেছে।\nকোন রঙের ব্যবহার সবচেয়ে ভালো লেগেছে?\n\n#রঙিনআঁকা #আর্ট #আঁকিবুঁকি #ColorArt #Painting #ArtVideo"
        },
        ytTitle = { t -> "$t | রঙিন আঁকার ভিডিও" },
        ytDesc = { t ->
          "আজকের রঙিন চিত্রকর্ম: $t।\nরঙ নির্বাচন, ব্লেন্ডিং আর ফাইনাল হাইলাইটের পুরো প্রক্রিয়া দেখুন।\nনতুন রঙিন আর্ট দেখতে সাবস্ক্রাইব করুন $CHANNEL_NAME।\n\n#রঙিনআঁকা #Painting #ColorfulArt #আঁকিবুঁকি #ArtShorts"
        },
        ytTags = { t -> "$t, রঙিন আঁকা, painting video, color blending, watercolor art, আঁকিবুঁকি, Shuvoa Drawing" },
        pinnedComment = { _ -> "এই ছবিতে আপনার প্রিয় রঙ কোনটি?" },
        thumbText = { _ -> "রঙের ছোঁয়ায় দারুণ আঁকা" }
      ),
      Template(
        fbLines = { t ->
          "সাদা কাগজ ধীরে ধীরে ভরে উঠলো রঙে—$t।\nশান্তভাবে রঙ মিশানোর দৃশ্যটি দেখতে দারুণ লাগে।\nএই আঁকাটি আপনার কাছে কেমন লাগলো?\n\n#পেইন্টিং #রঙ #বাংলাআর্ট #ArtProcess #Watercolor #SatisfyingPainting"
        },
        ytTitle = { t -> "$t — শুরু থেকে রঙের কাজ" },
        ytDesc = { t ->
          "সহজ স্কেচ থেকে রঙিন ফিনিশিং—$t এর পুরো যাত্রা।\nপ্রতিটি ব্রাশ স্ট্রোকে ফুটে উঠেছে রঙের উজ্জ্বলতা।\nআরও আর্ট ভিডিও পেতে সাবস্ক্রাইব করুন $CHANNEL_NAME।\n\n#পেইন্টিং #ArtProcess #ColorDrawing #BanglaArt #ShuvoaDrawing"
        },
        ytTags = { t -> "$t, painting process, colorful drawing, art timelapse, ছবি আঁকা, আঁকিবুঁকি, Shuvoa Drawing" },
        pinnedComment = { _ -> "পরবর্তী রঙিন আঁকায় কোন বিষয় দেখতে চান?" },
        thumbText = { _ -> "সাদা থেকে রঙিন আর্ট" }
      ),
      Template(
        fbLines = { t ->
          "আজকের রঙিন সেশন: $t।\nহালকা থেকে গাঢ় শেডে ছবিটি সাজানো হয়েছে।\nএরকম আরও রঙিন ভিডিও দেখতে চান কি?\n\n#আর্টভিডিও #রঙতুলি #আঁকিবুঁকি #BrushArt #PaintingReels #CreativeBD"
        },
        ytTitle = { t -> "$t রঙিন পেইন্টিং | আঁকার ভিডিও" },
        ytDesc = { t ->
          "আজ আঁকলাম $t—রঙ ও তুলির নরম ছোঁয়ায়।\nশুরু থেকে শেষ পর্যন্ত পুরো ব্লেন্ডিং দেখানো হয়েছে।\nআমাদের সাথে থাকতে সাবস্ক্রাইব করুন $CHANNEL_NAME।\n\n#রঙতুলি #PaintingReels #BrushArt #আঁকিবুঁকি #ShuvoaDrawing"
        },
        ytTags = { t -> "$t, brush painting, color art reels, drawing bangla, আঁকিবুঁকি, Shuvoa Drawing" },
        pinnedComment = { _ -> "জলরঙ নাকি অ্যাক্রিলিক—কোনটি আপনার বেশি পছন্দ?" },
        thumbText = { _ -> "উজ্জ্বল রঙের সহজ আঁকা" }
      )
    )

    PostCategory.TUTORIAL -> listOf(
      Template(
        fbLines = { t ->
          "ধাপে ধাপে শিখুন: $t।\nখুব সহজ কয়েকটি লাইনে আপনিও নিজে চেষ্টা করতে পারবেন।\nকোথাও বুঝতে অসুবিধা হলে কমেন্টে জানান?\n\n#টিউটোরিয়াল #আঁকাশিখি #আঁকিবুঁকি #DrawingTutorial #HowToDraw #StepByStep"
        },
        ytTitle = { t -> "সহজ নিয়মে $t | ধাপে ধাপে টিউটোরিয়াল" },
        ytDesc = { t ->
          "নতুনদের জন্য সহজভাবে দেখানো হলো: $t।\nধাপে ধাপে লাইন, অনুপাত আর শেডিং অনুসরণ করলে আপনিও পারবেন।\nআরও আঁকার টিউটোরিয়াল পেতে সাবস্ক্রাইব করুন $CHANNEL_NAME।\n\n#DrawingTutorial #আঁকাশিখি #HowToDraw #BanglaTutorial #ShuvoaDrawing"
        },
        ytTags = { t -> "$t, আঁকা শিখি, drawing tutorial, how to draw, step by step drawing, বাংলা টিউটোরিয়াল, আঁকিবুঁকি, Shuvoa Drawing" },
        pinnedComment = { _ -> "পরের পর্বে কোন জিনিসটি ধাপে ধাপে শেখাতে বলবেন?" },
        thumbText = { _ -> "ধাপে ধাপে আঁকা শিখুন" }
      ),
      Template(
        fbLines = { t ->
          "নতুনদের জন্য সহজ কৌশল: $t।\nএকবার নিয়মটি ধরতে পারলে আঁকা অনেক সহজ হয়ে যায়।\nআপনি কি আজ এটা এঁকে দেখবেন?\n\n#ড্রয়িংটিপস #ছবিআঁকা #আঁকিবুঁকি #ArtTips #BeginnerDrawing #LearnToDraw"
        },
        ytTitle = { t -> "$t আঁকার সহজ কৌশল (নতুনদের জন্য)" },
        ytDesc = { t ->
          "নতুন শিল্পীদের কথা ভেবে তৈরি $t এর সহজ গাইড।\nধীরে ধীরে দেখে অনুশীলন করলে হাতের নিয়ন্ত্রণ দ্রুত ভালো হবে।\nনিয়মিত শেখার ভিডিও পেতে সাবস্ক্রাইব করুন $CHANNEL_NAME।\n\n#LearnToDraw #ArtTips #BeginnerArt #আঁকিবুঁকি #ShuvoaDrawing"
        },
        ytTags = { t -> "$t, beginner drawing tips, learn to draw, সহজ আঁকা, আঁকিবুঁকি, Shuvoa Drawing" },
        pinnedComment = { _ -> "আঁকতে গিয়ে আপনার সবচেয়ে কঠিন কোন অংশ মনে হয়?" },
        thumbText = { _ -> "নতুনদের সহজ আঁকার কৌশল" }
      ),
      Template(
        fbLines = { t ->
          "ছোট্ট একটি ক্লাস: $t।\nবেসিক শেপ থেকে ফাইনাল লুক পর্যন্ত পরিষ্কারভাবে দেখানো হয়েছে।\nপরের টিউটোরিয়ালে কী শিখতে চান?\n\n#আঁকারক্লাস #টিউটোরিয়াল #আঁকিবুঁকি #DrawingLesson #ArtGuide #SketchTutorial"
        },
        ytTitle = { t -> "$t — সহজ ধাপে আঁকার গাইড" },
        ytDesc = { t ->
          "এই ভিডিওতে সহজ কয়েকটি ধাপে $t আঁকা দেখানো হয়েছে।\nকোনো জটিল নিয়ম ছাড়াই পরিষ্কারভাবে বুঝতে পারবেন।\nআরও টিউটোরিয়াল দেখতে সাবস্ক্রাইব করুন $CHANNEL_NAME।\n\n#SketchTutorial #DrawingLesson #ArtGuide #আঁকিবুঁকি #ShuvoaDrawing"
        },
        ytTags = { t -> "$t, sketch tutorial, art lesson bangla, drawing guide, আঁকিবুঁকি, Shuvoa Drawing" },
        pinnedComment = { _ -> "এই টিউটোরিয়ালটি কি আপনার কাজে এসেছে?" },
        thumbText = { _ -> "সহজ ধাপে আঁকার গাইড" }
      )
    )

    PostCategory.OTHER -> listOf(
      Template(
        fbLines = { t ->
          "আজকের নতুন কাজ: $t।\nসাদা কাগজে একটু একটু করে তৈরি হলো এই ছবিটি।\nআপনার কাছে কেমন লাগলো কমেন্টে জানান?\n\n#আঁকিবুঁকি #আর্ট #ছবিআঁকা #Drawing #ArtVideo #CreativeArt"
        },
        ytTitle = { t -> "$t | আঁকিবুঁকি আর্ট ভিডিও" },
        ytDesc = { t ->
          "আজ শেয়ার করছি আমার নতুন আঁকা: $t।\nশুরু থেকে শেষ পর্যন্ত পুরো প্রক্রিয়াটি দেখুন।\nনতুন ভিডিও পেতে সাবস্ক্রাইব করুন $CHANNEL_NAME।\n\n#আঁকিবুঁকি #Drawing #ArtVideo #BanglaArt #ShuvoaDrawing"
        },
        ytTags = { t -> "$t, drawing video, bangla art, sketchbook, আঁকিবুঁকি, Shuvoa Drawing" },
        pinnedComment = { _ -> "পরবর্তী ভিডিওতে নতুন কী আঁকা দেখতে চান?" },
        thumbText = { _ -> "আজকের নতুন আঁকার গল্প" }
      ),
      Template(
        fbLines = { t ->
          "শান্ত কিছু সময় নিয়ে আঁকলাম: $t।\nড্রয়িংয়ের প্রতিটি মুহূর্তেই অন্যরকম আনন্দ আছে।\nআপনি কি অবসরে আঁকাআঁকি করতে ভালোবাসেন?\n\n#ড্রয়িং #শিল্প #আঁকিবুঁকি #Sketchbook #ArtReels #DrawingLove"
        },
        ytTitle = { t -> "$t — শুরু থেকে শেষ আঁকা" },
        ytDesc = { t ->
          "একটি সাদা কাগজ থেকে $t তৈরির পুরো সেশন।\nধীরস্থির ও আরামদায়ক আর্ট ভিডিও উপভোগ করুন।\nপাশে থাকতে সাবস্ক্রাইব করুন $CHANNEL_NAME।\n\n#ArtReels #Sketchbook #RelaxingDrawing #আঁকিবুঁকি #ShuvoaDrawing"
        },
        ytTags = { t -> "$t, art reels, sketchbook video, relaxing drawing, আঁকিবুঁকি, Shuvoa Drawing" },
        pinnedComment = { _ -> "এই ভিডিওটি কোথা থেকে দেখছেন জানাবেন কি?" },
        thumbText = { _ -> "শান্ত সময়ে নতুন আঁকা" }
      ),
      Template(
        fbLines = { t ->
          "সাদা কাগজে ছোট্ট একটা চেষ্টা: $t।\nভুল-ত্রুটি পেরিয়ে শেষমেশ ভালোই লাগলো।\nআরও কেমন ধরনের কাজ দেখতে চান?\n\n#বাংলাআর্ট #আঁকা #আঁকিবুঁকি #ArtLife #DrawingShorts #HandmadeArt"
        },
        ytTitle = { t -> "$t | সাদা কাগজে আঁকার দৃশ্য" },
        ytDesc = { t ->
          "আজকের সৃষ্টিশীল প্রচেষ্টা: $t।\nসম্পূর্ণ প্রক্রিয়াটি দেখতে ভিডিওটি শেষ পর্যন্ত দেখুন।\nনতুন আঁকার আপডেট পেতে সাবস্ক্রাইব করুন $CHANNEL_NAME।\n\n#HandmadeArt #DrawingShorts #BanglaArt #আঁকিবুঁকি #ShuvoaDrawing"
        },
        ytTags = { t -> "$t, handmade art, drawing shorts, creative drawing, আঁকিবুঁকি, Shuvoa Drawing" },
        pinnedComment = { _ -> "ভিডিওটি ভালো লাগলে পরের আঁকার একটি আইডিয়া দিন!" },
        thumbText = { _ -> "ছোট্ট চেষ্টায় সুন্দর আঁকা" }
      )
    )
  }
}
