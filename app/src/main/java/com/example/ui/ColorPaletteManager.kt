package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import com.example.data.StudioPreferences
import com.example.model.ColorPalette
import com.example.model.HarmonyKind
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

sealed class PaletteImportResult {
  data class Success(val palettes: List<ColorPalette>) : PaletteImportResult()
  data class Error(val messageBn: String) : PaletteImportResult()
}

/**
 * Offline color palette manager, photo quantization/clustering extractor,
 * HSV harmony generator, and validated JSON / hex-list importer & exporter.
 */
object ColorPaletteManager {
  const val EXPORT_SCHEMA = "akibuki_color_palettes"
  const val EXPORT_VERSION = 1

  val BUILT_IN_PALETTES: List<ColorPalette> = listOf(
    ColorPalette(
      id = "builtin_calligraphy",
      name = "ক্যালিগ্রাফি",
      isBuiltIn = true,
      colorsArgb = listOf(
        0xFF0F1D18.toInt(),
        0xFF17352B.toInt(),
        0xFF3B2618.toInt(),
        0xFF9E2A2B.toInt(),
        0xFFC9932B.toInt(),
        0xFFE8B84B.toInt(),
        0xFFF4EBD9.toInt(),
        0xFFFDFBF7.toInt()
      )
    ),
    ColorPalette(
      id = "builtin_mosque_nature",
      name = "মসজিদ ও প্রকৃতি",
      isBuiltIn = true,
      colorsArgb = listOf(
        0xFF0E6B4F.toInt(),
        0xFF1E7A7A.toInt(),
        0xFF2FA37C.toInt(),
        0xFF3B82C4.toInt(),
        0xFF89C2D9.toInt(),
        0xFF5C7A42.toInt(),
        0xFFD9C2A3.toInt(),
        0xFFC16E4A.toInt()
      )
    ),
    ColorPalette(
      id = "builtin_pencil_sketch",
      name = "পেন্সিল স্কেচ",
      isBuiltIn = true,
      colorsArgb = listOf(
        0xFF181A1D.toInt(),
        0xFF2E3136.toInt(),
        0xFF555961.toInt(),
        0xFF7D828A.toInt(),
        0xFFA8ADB5.toInt(),
        0xFF8E8071.toInt(),
        0xFFEAE2D3.toInt(),
        0xFFFFFFFF.toInt()
      )
    ),
    ColorPalette(
      id = "builtin_festive",
      name = "উৎসব",
      isBuiltIn = true,
      colorsArgb = listOf(
        0xFFD62828.toInt(),
        0xFFF77F00.toInt(),
        0xFFFCBF49.toInt(),
        0xFF007F5F.toInt(),
        0xFF3A0CA3.toInt(),
        0xFFC9184A.toInt(),
        0xFFFFF3D6.toInt(),
        0xFF1B1B3A.toInt()
      )
    )
  )

  fun formatHex(argb: Int): String = String.format("#%06X", 0xFFFFFF and argb)

  fun parseHexColor(raw: String): Int? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val hex = if (trimmed.startsWith("#")) trimmed.substring(1) else trimmed
    val normalized = when (hex.length) {
      3 -> "${hex[0]}${hex[0]}${hex[1]}${hex[1]}${hex[2]}${hex[2]}"
      6 -> hex
      8 -> hex.substring(2) // strip AA -> opaque RGB
      else -> return null
    }
    if (!normalized.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
    return try {
      (0xFF000000.toInt()) or normalized.toInt(16)
    } catch (_: Exception) {
      null
    }
  }

  // ---- Persistence ----

  fun loadPalettes(context: Context): List<ColorPalette> {
    val raw = StudioPreferences.loadColorPalettesJson(context)
    val userPalettes = if (raw.isNullOrBlank()) emptyList() else decodeUserPalettesJson(raw)
    return BUILT_IN_PALETTES + userPalettes
  }

  fun saveUserPalettes(context: Context, allPalettes: List<ColorPalette>) {
    val userOnly = allPalettes.filterNot { it.isBuiltIn }
    val arr = JSONArray()
    for (p in userOnly) {
      arr.put(encodePaletteObj(p))
    }
    StudioPreferences.saveColorPalettesJson(context, arr.toString())
  }

  fun loadUserPalettesOnly(context: Context): List<ColorPalette> {
    val raw = StudioPreferences.loadColorPalettesJson(context) ?: return emptyList()
    return decodeUserPalettesJson(raw)
  }

  fun createPalette(all: List<ColorPalette>, name: String, initialColors: List<Int> = emptyList()): Pair<List<ColorPalette>, ColorPalette> {
    val cleanName = name.trim().ifBlank { "নতুন প্যালেট" }
    val p = ColorPalette(
      id = "pal_${UUID.randomUUID().toString().take(8)}",
      name = cleanName,
      colorsArgb = initialColors.map { 0xFF000000.toInt() or (it and 0x00FFFFFF) }.distinct().take(48),
      isBuiltIn = false
    )
    return (all + p) to p
  }

  fun renamePalette(all: List<ColorPalette>, id: String, newName: String): List<ColorPalette> {
    val clean = newName.trim().ifBlank { return all }
    return all.map { p -> if (p.id == id && !p.isBuiltIn) p.copy(name = clean) else p }
  }

  fun duplicatePalette(all: List<ColorPalette>, id: String): Pair<List<ColorPalette>, ColorPalette?> {
    val src = all.find { it.id == id } ?: return all to null
    val copy = ColorPalette(
      id = "pal_${UUID.randomUUID().toString().take(8)}",
      name = "${src.name} (কপি)",
      colorsArgb = src.colorsArgb.toList(),
      isBuiltIn = false
    )
    return (all + copy) to copy
  }

  fun deletePalette(all: List<ColorPalette>, id: String): List<ColorPalette> {
    return all.filterNot { it.id == id && !it.isBuiltIn }
  }

  fun addColorToPalette(all: List<ColorPalette>, id: String, argb: Int): List<ColorPalette> {
    val opaque = 0xFF000000.toInt() or (argb and 0x00FFFFFF)
    return all.map { p ->
      if (p.id == id && !p.isBuiltIn) {
        if (opaque in p.colorsArgb) p else p.copy(colorsArgb = (p.colorsArgb + opaque).take(48))
      } else p
    }
  }

  fun removeColorFromPalette(all: List<ColorPalette>, id: String, index: Int): List<ColorPalette> {
    return all.map { p ->
      if (p.id == id && !p.isBuiltIn && index in p.colorsArgb.indices) {
        p.copy(colorsArgb = p.colorsArgb.filterIndexed { i, _ -> i != index })
      } else p
    }
  }

  // ---- JSON Export / Import (plus simple hex-list text files) ----

  fun encodePaletteObj(p: ColorPalette): JSONObject = JSONObject().apply {
    put("id", p.id)
    put("name", p.name)
    put("colors", JSONArray().apply { p.colorsArgb.forEach { put(formatHex(it)) } })
  }

  fun decodePaletteObj(obj: JSONObject): ColorPalette? {
    val name = obj.optString("name", "").trim()
    if (name.isEmpty()) return null
    val arr = obj.optJSONArray("colors") ?: return null
    val colors = mutableListOf<Int>()
    for (i in 0 until arr.length()) {
      val item = arr.opt(i)
      val argb = when (item) {
        is String -> parseHexColor(item)
        is Number -> 0xFF000000.toInt() or (item.toInt() and 0x00FFFFFF)
        else -> null
      }
      if (argb != null && argb !in colors) colors.add(argb)
    }
    if (colors.isEmpty()) return null
    return ColorPalette(
      id = obj.optString("id", "").ifBlank { "pal_${UUID.randomUUID().toString().take(8)}" },
      name = name.take(40),
      colorsArgb = colors.take(48),
      isBuiltIn = false
    )
  }

  fun decodeUserPalettesJson(raw: String): List<ColorPalette> {
    return try {
      val arr = JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) {
          val obj = arr.optJSONObject(i) ?: continue
          decodePaletteObj(obj)?.let { add(it) }
        }
      }
    } catch (_: Exception) {
      emptyList()
    }
  }

  fun exportPalettesToJson(palettes: List<ColorPalette>): String {
    val root = JSONObject().apply {
      put("schema", EXPORT_SCHEMA)
      put("version", EXPORT_VERSION)
      put("exportedAtMs", System.currentTimeMillis())
      put("palettes", JSONArray().apply {
        palettes.forEach { p -> put(encodePaletteObj(p.copy(isBuiltIn = false))) }
      })
    }
    return root.toString(2)
  }

  fun importPalettesFromText(raw: String, fallbackName: String = "ইমপোর্ট প্যালেট"): PaletteImportResult {
    val trimmed = raw.trim().removePrefix("\uFEFF")
    if (trimmed.isEmpty()) {
      return PaletteImportResult.Error("ফাইলটি খালি। সঠিক JSON বা হেক্স রঙের টেক্সট ফাইল দিন।")
    }

    // Attempt JSON import first when content starts with '{' or '['
    if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
      return try {
        val list = if (trimmed.startsWith("{")) {
          val root = JSONObject(trimmed)
          val schema = root.optString("schema", "")
          if (schema.isNotBlank() && schema != EXPORT_SCHEMA) {
            return PaletteImportResult.Error("এই JSON ফাইলটি আঁকিবুঁকি রঙের প্যালেট নয়।")
          }
          val version = root.optInt("version", EXPORT_VERSION)
          if (version > EXPORT_VERSION + 2) {
            return PaletteImportResult.Error("ফাইলটি নতুন ভার্সনের। অনুগ্রহ করে অ্যাপ আপডেট করুন।")
          }
          val arr = root.optJSONArray("palettes")
            ?: return PaletteImportResult.Error("ফাইলে কোনো প্যালেট তালিকা পাওয়া যায়নি।")
          buildList {
            for (i in 0 until arr.length()) {
              val obj = arr.optJSONObject(i) ?: continue
              decodePaletteObj(obj)?.let { add(it) }
            }
          }
        } else {
          decodeUserPalettesJson(trimmed)
        }
        if (list.isEmpty()) {
          PaletteImportResult.Error("ফাইলে কোনো বৈধ রঙের প্যালেট পাওয়া যায়নি।")
        } else {
          PaletteImportResult.Success(list)
        }
      } catch (_: Exception) {
        PaletteImportResult.Error("JSON ফাইলটি পড়া যায়নি। ফরম্যাটটি সঠিক নয়।")
      }
    }

    // Otherwise parse simple hex-list text file (one or more #RRGGBB per line)
    val parsedColors = mutableListOf<Int>()
    for (line in trimmed.lineSequence()) {
      val clean = line.substringBefore("//").substringBefore(";").trim()
      if (clean.isEmpty()) continue
      for (token in clean.split(Regex("[\\s,]+"))) {
        if (token.isBlank()) continue
        val argb = parseHexColor(token)
        if (argb != null && argb !in parsedColors) {
          parsedColors.add(argb)
        }
      }
    }
    return if (parsedColors.isEmpty()) {
      PaletteImportResult.Error("ফাইলে কোনো সঠিক হেক্স রঙ (#RRGGBB) পাওয়া যায়নি।")
    } else {
      PaletteImportResult.Success(
        listOf(
          ColorPalette(
            id = "pal_${UUID.randomUUID().toString().take(8)}",
            name = fallbackName.take(40).ifBlank { "ইমপোর্ট প্যালেট" },
            colorsArgb = parsedColors.take(48),
            isBuiltIn = false
          )
        )
      )
    }
  }

  /**
   * Merges imported palettes without clobbering existing palettes; renames duplicates.
   */
  fun mergePalettes(existing: List<ColorPalette>, incoming: List<ColorPalette>): List<ColorPalette> {
    val result = existing.toMutableList()
    val usedNames = result.map { it.name.lowercase() }.toMutableSet()
    for (p in incoming) {
      var candidate = p.name.trim().ifBlank { "প্যালেট" }
      var counter = 2
      while (candidate.lowercase() in usedNames) {
        candidate = "${p.name} ($counter)"
        counter++
      }
      usedNames.add(candidate.lowercase())
      result.add(
        p.copy(
          id = "pal_${UUID.randomUUID().toString().take(8)}",
          name = candidate,
          isBuiltIn = false
        )
      )
    }
    return result
  }

  // ---- On-Device Dominant Color Extraction (Deterministic K-Means Clustering) ----

  fun extractDominantColors(bitmap: Bitmap, desiredCount: Int = 8): List<Int> {
    val k = desiredCount.coerceIn(5, 12)
    val maxSide = 96
    val scale = min(1f, maxSide.toFloat() / max(bitmap.width, bitmap.height).coerceAtLeast(1))
    val sw = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
    val sh = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
    val sampleBmp = if (sw == bitmap.width && sh == bitmap.height) bitmap
    else Bitmap.createScaledBitmap(bitmap, sw, sh, true)

    val pixels = IntArray(sw * sh)
    sampleBmp.getPixels(pixels, 0, sw, 0, 0, sw, sh)
    if (sampleBmp !== bitmap) sampleBmp.recycle()

    // Collect opaque RGB pixels quantized to 5 bits/channel to accelerate clustering & count weights
    val bucketCounts = HashMap<Int, Int>()
    for (c in pixels) {
      val a = (c ushr 24) and 0xFF
      if (a < 128) continue
      val r = ((c ushr 16) and 0xFF) and 0xF8
      val g = ((c ushr 8) and 0xFF) and 0xF8
      val b = (c and 0xFF) and 0xF8
      val key = (r shl 16) or (g shl 8) or b
      bucketCounts[key] = (bucketCounts[key] ?: 0) + 1
    }

    if (bucketCounts.isEmpty()) {
      return listOf(
        0xFF17352B.toInt(), 0xFF0E6B4F.toInt(), 0xFFD97706.toInt(),
        0xFFE8D8C3.toInt(), 0xFFFFFFFF.toInt()
      ).take(k)
    }

    // Sort buckets by frequency descending; take top 400 weighted points
    val entries = bucketCounts.entries.sortedByDescending { it.value }.take(400)
    val ptsR = FloatArray(entries.size)
    val ptsG = FloatArray(entries.size)
    val ptsB = FloatArray(entries.size)
    val ptsW = FloatArray(entries.size)
    for (i in entries.indices) {
      val rgb = entries[i].key
      ptsR[i] = ((rgb ushr 16) and 0xFF).toFloat()
      ptsG[i] = ((rgb ushr 8) and 0xFF).toFloat()
      ptsB[i] = (rgb and 0xFF).toFloat()
      ptsW[i] = entries[i].value.toFloat()
    }

    if (entries.size <= k) {
      val exact = entries.map { 0xFF000000.toInt() or it.key }.toMutableList()
      return exact.take(k)
    }

    // Deterministic farthest-first seeding (favors distinct chromatic hues + strong presence)
    val centR = FloatArray(k)
    val centG = FloatArray(k)
    val centB = FloatArray(k)
    centR[0] = ptsR[0]; centG[0] = ptsG[0]; centB[0] = ptsB[0]

    for (ci in 1 until k) {
      var bestIdx = 0
      var bestScore = -1f
      for (pi in entries.indices) {
        var minDistSq = Float.MAX_VALUE
        for (cj in 0 until ci) {
          val dr = ptsR[pi] - centR[cj]
          val dg = ptsG[pi] - centG[cj]
          val db = ptsB[pi] - centB[cj]
          val dSq = dr * dr + dg * dg + db * db
          if (dSq < minDistSq) minDistSq = dSq
        }
        // Balance perceptual distance against pixel frequency
        val score = minDistSq * kotlin.math.sqrt(ptsW[pi].toDouble()).toFloat()
        if (score > bestScore) {
          bestScore = score
          bestIdx = pi
        }
      }
      centR[ci] = ptsR[bestIdx]
      centG[ci] = ptsG[bestIdx]
      centB[ci] = ptsB[bestIdx]
    }

    // Weighted k-means iterations
    val sumR = FloatArray(k)
    val sumG = FloatArray(k)
    val sumB = FloatArray(k)
    val sumW = FloatArray(k)
    repeat(10) {
      sumR.fill(0f); sumG.fill(0f); sumB.fill(0f); sumW.fill(0f)
      for (pi in entries.indices) {
        var bestC = 0
        var bestD = Float.MAX_VALUE
        for (ci in 0 until k) {
          val dr = ptsR[pi] - centR[ci]
          val dg = ptsG[pi] - centG[ci]
          val db = ptsB[pi] - centB[ci]
          val d = dr * dr + dg * dg + db * db
          if (d < bestD) {
            bestD = d
            bestC = ci
          }
        }
        val w = ptsW[pi]
        sumR[bestC] += ptsR[pi] * w
        sumG[bestC] += ptsG[pi] * w
        sumB[bestC] += ptsB[pi] * w
        sumW[bestC] += w
      }
      for (ci in 0 until k) {
        if (sumW[ci] > 0f) {
          centR[ci] = sumR[ci] / sumW[ci]
          centG[ci] = sumG[ci] / sumW[ci]
          centB[ci] = sumB[ci] / sumW[ci]
        }
      }
    }

    val clustered = (0 until k).mapNotNull { ci ->
      if (sumW[ci] <= 0f) return@mapNotNull null
      val r = centR[ci].roundToInt().coerceIn(0, 255)
      val g = centG[ci].roundToInt().coerceIn(0, 255)
      val b = centB[ci].roundToInt().coerceIn(0, 255)
      Triple(AndroidColor.argb(255, r, g, b), sumW[ci], 0.299f * r + 0.587f * g + 0.114f * b)
    }

    // Deduplicate near-identical centroids then sort by weight descending
    val deduped = mutableListOf<Int>()
    for ((argb, _, _) in clustered.sortedByDescending { it.second }) {
      val tooClose = deduped.any { prev ->
        val dr = AndroidColor.red(prev) - AndroidColor.red(argb)
        val dg = AndroidColor.green(prev) - AndroidColor.green(argb)
        val db = AndroidColor.blue(prev) - AndroidColor.blue(argb)
        dr * dr + dg * dg + db * db < 16 * 16
      }
      if (!tooClose) deduped.add(argb)
    }

    // Pad with remaining distinct buckets if deduplication dropped below k on multi-color photos
    if (deduped.size < k) {
      for (entry in entries) {
        val c = 0xFF000000.toInt() or entry.key
        if (deduped.none {
            abs(AndroidColor.red(it) - AndroidColor.red(c)) +
              abs(AndroidColor.green(it) - AndroidColor.green(c)) +
              abs(AndroidColor.blue(it) - AndroidColor.blue(c)) < 18
          }) {
          deduped.add(c)
          if (deduped.size >= k) break
        }
      }
    }

    return deduped.take(k)
  }

  // ---- Color Harmonies (HSV wheel math) ----

  fun computeHarmony(baseArgb: Int, kind: HarmonyKind): List<Int> {
    val hsv = FloatArray(3)
    rgbToHsvPure(
      (baseArgb ushr 16) and 0xFF,
      (baseArgb ushr 8) and 0xFF,
      baseArgb and 0xFF,
      hsv
    )
    val h = hsv[0]
    val s = hsv[1].coerceAtLeast(0.18f)
    val v = hsv[2].coerceAtLeast(0.22f)

    fun colorAt(hue: Float, sat: Float = s, valB: Float = v): Int {
      val normH = ((hue % 360f) + 360f) % 360f
      return hsvToArgbPure(normH, sat.coerceIn(0.06f, 1f), valB.coerceIn(0.12f, 1f))
    }

    return when (kind) {
      HarmonyKind.COMPLEMENTARY -> listOf(
        0xFF000000.toInt() or (baseArgb and 0x00FFFFFF),
        colorAt(h, s * 0.55f, (v + 0.25f).coerceAtMost(0.98f)),
        colorAt(h + 180f, s, v),
        colorAt(h + 180f, s * 0.65f, (v + 0.2f).coerceAtMost(0.96f))
      )
      HarmonyKind.ANALOGOUS -> listOf(
        colorAt(h - 60f, s * 0.9f, v),
        colorAt(h - 30f, s, v),
        0xFF000000.toInt() or (baseArgb and 0x00FFFFFF),
        colorAt(h + 30f, s, v),
        colorAt(h + 60f, s * 0.9f, v)
      )
      HarmonyKind.TRIADIC -> listOf(
        0xFF000000.toInt() or (baseArgb and 0x00FFFFFF),
        colorAt(h + 120f, s, v),
        colorAt(h + 240f, s, v)
      )
      HarmonyKind.TETRADIC -> listOf(
        0xFF000000.toInt() or (baseArgb and 0x00FFFFFF),
        colorAt(h + 90f, s, v),
        colorAt(h + 180f, s, v),
        colorAt(h + 270f, s, v)
      )
      HarmonyKind.MONOCHROMATIC -> listOf(
        colorAt(h, (s + 0.12f).coerceAtMost(1f), 0.22f),
        colorAt(h, s, 0.42f),
        0xFF000000.toInt() or (baseArgb and 0x00FFFFFF),
        colorAt(h, (s * 0.65f).coerceAtLeast(0.08f), 0.80f),
        colorAt(h, (s * 0.30f).coerceAtLeast(0.05f), 0.96f)
      )
    }
  }

  /**
   * Pure Kotlin RGB -> HSV so harmony math behaves identically on Android and JVM tests.
   */
  fun rgbToHsvPure(r: Int, g: Int, b: Int, out: FloatArray) {
    val rf = r / 255f
    val gf = g / 255f
    val bf = b / 255f
    val maxC = max(rf, max(gf, bf))
    val minC = min(rf, min(gf, bf))
    val d = maxC - minC

    val h = when {
      d < 1e-5f -> 0f
      maxC == rf -> 60f * (((gf - bf) / d) % 6f)
      maxC == gf -> 60f * (((bf - rf) / d) + 2f)
      else -> 60f * (((rf - gf) / d) + 4f)
    }
    out[0] = (h + 360f) % 360f
    out[1] = if (maxC < 1e-5f) 0f else d / maxC
    out[2] = maxC
  }

  fun hsvToArgbPure(hue: Float, sat: Float, value: Float): Int {
    val h = ((hue % 360f) + 360f) % 360f
    val c = value * sat
    val x = c * (1f - abs((h / 60f) % 2f - 1f))
    val m = value - c
    val (rp, gp, bp) = when {
      h < 60f -> Triple(c, x, 0f)
      h < 120f -> Triple(x, c, 0f)
      h < 180f -> Triple(0f, c, x)
      h < 240f -> Triple(0f, x, c)
      h < 300f -> Triple(x, 0f, c)
      else -> Triple(c, 0f, x)
    }
    val r = ((rp + m) * 255f).roundToInt().coerceIn(0, 255)
    val g = ((gp + m) * 255f).roundToInt().coerceIn(0, 255)
    val b = ((bp + m) * 255f).roundToInt().coerceIn(0, 255)
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
  }
}
