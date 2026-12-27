package com.example.ui

import android.content.Context
import com.example.data.StudioPreferences
import com.example.model.BrushParamSnapshot
import com.example.model.CustomBrushPreset
import com.example.model.DrawingToolType
import com.example.model.FavoriteGradientPreset
import com.example.model.GradientFillConfig
import com.example.model.GradientFillType
import com.example.model.PencilGrade
import com.example.model.PencilPalette
import com.example.model.PressureCurvePreset
import org.json.JSONArray
import org.json.JSONObject

sealed class BrushImportResult {
  data class Success(val brushes: List<CustomBrushPreset>) : BrushImportResult()
  data class Error(val messageBn: String) : BrushImportResult()
}

/**
 * Manages brush favorites, recent 8 brushes, custom brushes, favorite gradients,
 * and strict validated JSON export/import. Everything persists offline via StudioPreferences.
 */
object CustomBrushManager {
  private const val EXPORT_SCHEMA = "akibuki_custom_brushes"
  private const val EXPORT_VERSION = 1
  const val MAX_RECENT_BRUSHES = 8
  const val MAX_FAVORITE_GRADIENTS = 8

  fun encodeBrushSnapshot(s: BrushParamSnapshot): JSONObject = JSONObject().apply {
    put("baseToolType", s.baseToolType.name)
    put("baseWidth", s.baseWidth.toDouble())
    put("baseOpacity", s.baseOpacity.toDouble())
    put("flow", s.flow.toDouble())
    put("spacing", s.spacing.toDouble())
    put("scatter", s.scatter.toDouble())
    put("rotationDeg", s.rotationDeg.toDouble())
    put("taperStart", s.taperStart.toDouble())
    put("taperEnd", s.taperEnd.toDouble())
    put("toothSensitivity", s.toothSensitivity.toDouble())
    put("buildupRate", s.buildupRate.toDouble())
    put("velocitySensitivity", s.velocitySensitivity.toDouble())
    put("nibAngleDeg", s.nibAngleDeg.toDouble())
    put("nibWidthRatio", s.nibWidthRatio.toDouble())
    put("pressurePreset", s.pressurePreset.name)
    put("pressureControlY", JSONArray().apply {
      val pts = if (s.pressureControlY.size == 3) s.pressureControlY else PressureCurvePreset.NORMAL.controlY
      pts.forEach { put(it.toDouble()) }
    })
    put("pressureToSize", s.pressureToSize)
    put("pressureToOpacity", s.pressureToOpacity)
    put("isCustomBrush", s.isCustomBrush)
    s.customBrushName?.let { put("customBrushName", it) }
  }

  fun decodeBrushSnapshot(obj: JSONObject): BrushParamSnapshot {
    val tool = try {
      DrawingToolType.valueOf(obj.optString("baseToolType", DrawingToolType.PENCIL.name))
    } catch (_: Exception) {
      DrawingToolType.PENCIL
    }
    val preset = try {
      PressureCurvePreset.valueOf(obj.optString("pressurePreset", PressureCurvePreset.NORMAL.name))
    } catch (_: Exception) {
      PressureCurvePreset.NORMAL
    }
    val arr = obj.optJSONArray("pressureControlY")
    val controlY = if (arr != null && arr.length() >= 3) {
      listOf(
        arr.optDouble(0, 0.25).toFloat().coerceIn(0.05f, 1f),
        arr.optDouble(1, 0.50).toFloat().coerceIn(0.05f, 1f),
        arr.optDouble(2, 0.75).toFloat().coerceIn(0.05f, 1f)
      )
    } else {
      preset.controlY
    }
    return BrushParamSnapshot(
      baseToolType = tool,
      baseWidth = obj.optDouble("baseWidth", 4.2).toFloat().coerceIn(0.5f, 80f),
      baseOpacity = obj.optDouble("baseOpacity", 0.85).toFloat().coerceIn(0.05f, 1f),
      flow = obj.optDouble("flow", 1.0).toFloat().coerceIn(0.05f, 1f),
      spacing = obj.optDouble("spacing", 0.22).toFloat().coerceIn(0.05f, 1.5f),
      scatter = obj.optDouble("scatter", 0.0).toFloat().coerceIn(0f, 1f),
      rotationDeg = obj.optDouble("rotationDeg", 0.0).toFloat().coerceIn(0f, 180f),
      taperStart = obj.optDouble("taperStart", 0.14).toFloat().coerceIn(0f, 0.44f),
      taperEnd = obj.optDouble("taperEnd", 0.22).toFloat().coerceIn(0f, 0.44f),
      toothSensitivity = obj.optDouble("toothSensitivity", 0.65).toFloat().coerceIn(0f, 1f),
      buildupRate = obj.optDouble("buildupRate", 0.72).toFloat().coerceIn(0.15f, 1f),
      velocitySensitivity = obj.optDouble("velocitySensitivity", 0.65).toFloat().coerceIn(0f, 1f),
      nibAngleDeg = obj.optDouble("nibAngleDeg", 45.0).toFloat().coerceIn(0f, 90f),
      nibWidthRatio = obj.optDouble("nibWidthRatio", 1.0).toFloat().coerceIn(0.12f, 1f),
      pressurePreset = preset,
      pressureControlY = controlY,
      pressureToSize = obj.optBoolean("pressureToSize", true),
      pressureToOpacity = obj.optBoolean("pressureToOpacity", false),
      isCustomBrush = obj.optBoolean("isCustomBrush", false),
      customBrushName = if (obj.has("customBrushName")) obj.optString("customBrushName") else null
    )
  }

  fun resolveGrade(code: String, customBrushes: List<CustomBrushPreset>): PencilGrade {
    customBrushes.firstOrNull { it.id == code }?.let { return it.toPencilGrade() }
    return PencilPalette.getGrade(code)
  }

  // ---- Favorites & Recent ----

  fun loadFavoriteCodes(context: Context): List<String> = StudioPreferences.loadFavoriteBrushCodes(context)

  fun toggleFavorite(context: Context, code: String): List<String> {
    val cur = loadFavoriteCodes(context).toMutableList()
    if (code in cur) cur.remove(code) else cur.add(0, code)
    StudioPreferences.saveFavoriteBrushCodes(context, cur)
    return cur
  }

  fun loadRecentCodes(context: Context): List<String> = StudioPreferences.loadRecentBrushCodes(context)

  fun recordRecent(context: Context, code: String): List<String> {
    val updated = (listOf(code) + loadRecentCodes(context).filterNot { it == code }).take(MAX_RECENT_BRUSHES)
    StudioPreferences.saveRecentBrushCodes(context, updated)
    return updated
  }

  // ---- Custom Brushes Persistence ----

  fun loadCustomBrushes(context: Context): List<CustomBrushPreset> {
    val raw = StudioPreferences.loadCustomBrushesJson(context) ?: return emptyList()
    return try {
      val arr = JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) {
          val o = arr.optJSONObject(i) ?: continue
          val id = o.optString("id", "").ifBlank { continue }
          val name = o.optString("name", "আমার ব্রাশ").ifBlank { "আমার ব্রাশ" }
          val baseCode = o.optString("baseGradeCode", "2B")
          val pObj = o.optJSONObject("params") ?: continue
          add(CustomBrushPreset(id = id, name = name, baseGradeCode = baseCode, params = decodeBrushSnapshot(pObj)))
        }
      }
    } catch (_: Exception) {
      emptyList()
    }
  }

  fun saveCustomBrushes(context: Context, list: List<CustomBrushPreset>) {
    val arr = JSONArray()
    for (item in list) {
      arr.put(JSONObject().apply {
        put("id", item.id)
        put("name", item.name)
        put("baseGradeCode", item.baseGradeCode)
        put("params", encodeBrushSnapshot(item.params))
      })
    }
    StudioPreferences.saveCustomBrushesJson(context, arr.toString())
  }

  // ---- Export / Import JSON with strict validation ----

  fun exportBrushesToJson(brushes: List<CustomBrushPreset>): String {
    val root = JSONObject()
    root.put("schema", EXPORT_SCHEMA)
    root.put("version", EXPORT_VERSION)
    val arr = JSONArray()
    for (b in brushes) {
      arr.put(JSONObject().apply {
        put("id", b.id)
        put("name", b.name)
        put("baseGradeCode", b.baseGradeCode)
        put("params", encodeBrushSnapshot(b.params))
      })
    }
    root.put("brushes", arr)
    return root.toString(2)
  }

  fun importBrushesFromJson(rawJson: String): BrushImportResult {
    if (rawJson.isBlank()) {
      return BrushImportResult.Error("ফাইলটি খালি। সঠিক আঁকিবুঁকি ব্রাশ JSON ফাইল নির্বাচন করুন।")
    }
    return try {
      val root = JSONObject(rawJson)
      val schema = root.optString("schema", "")
      if (schema != EXPORT_SCHEMA) {
        return BrushImportResult.Error("এটি সঠিক আঁকিবুঁকি ব্রাশ ফাইল নয়।")
      }
      val arr = root.optJSONArray("brushes")
        ?: return BrushImportResult.Error("ফাইলে কোনো ব্রাশ ডেটা পাওয়া যায়নি।")
      if (arr.length() == 0) {
        return BrushImportResult.Error("ফাইলে কোনো ব্রাশ নেই।")
      }
      val imported = mutableListOf<CustomBrushPreset>()
      for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i)
          ?: return BrushImportResult.Error("ব্রাশ ফাইলের গঠন সঠিক নয় (আইটেম ${i + 1})।")
        val name = o.optString("name", "").trim()
        if (name.isBlank()) {
          return BrushImportResult.Error("ব্রাশের নাম পাওয়া যায়নি (আইটেম ${i + 1})।")
        }
        val pObj = o.optJSONObject("params")
          ?: return BrushImportResult.Error("ব্রাশ প্যারামিটার নষ্ট বা অসম্পূর্ণ (\"$name\")।")
        val toolStr = pObj.optString("baseToolType", "")
        if (toolStr.isBlank() || DrawingToolType.values().none { it.name == toolStr }) {
          return BrushImportResult.Error("অজানা ব্রাশ ধরন পাওয়া গেছে (\"$name\")।")
        }
        val baseCode = o.optString("baseGradeCode", "2B").ifBlank { "2B" }
        val newId = "custom_${java.util.UUID.randomUUID().toString().take(8)}"
        val snap = decodeBrushSnapshot(pObj).copy(isCustomBrush = true, customBrushName = name)
        imported.add(CustomBrushPreset(id = newId, name = name, baseGradeCode = baseCode, params = snap))
      }
      BrushImportResult.Success(imported)
    } catch (_: Exception) {
      BrushImportResult.Error("ফাইলটি পড়া যায়নি। সঠিক JSON ব্রাশ ব্যাকআপ ফাইল দিন।")
    }
  }

  // ---- Favorite Gradients (up to 8) ----

  fun loadFavoriteGradients(context: Context): List<FavoriteGradientPreset> {
    val raw = StudioPreferences.loadFavoriteGradientsJson(context) ?: return emptyList()
    return try {
      val arr = JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) {
          val o = arr.optJSONObject(i) ?: continue
          val gType = try {
            GradientFillType.valueOf(o.optString("type", GradientFillType.LINEAR.name))
          } catch (_: Exception) {
            GradientFillType.LINEAR
          }
          add(
            FavoriteGradientPreset(
              id = o.optString("id", java.util.UUID.randomUUID().toString()),
              name = o.optString("name", "গ্রেডিয়েন্ট ${i + 1}"),
              config = GradientFillConfig(
                type = gType,
                startColorArgb = o.optInt("start", 0xFF0E6B4F.toInt()),
                endColorArgb = o.optInt("end", 0x000E6B4F),
                useMiddleStop = o.optBoolean("useMid", false),
                middleColorArgb = o.optInt("mid", 0xFFD97706.toInt()),
                middleStopPos = o.optDouble("midPos", 0.5).toFloat().coerceIn(0.1f, 0.9f)
              )
            )
          )
        }
      }.take(MAX_FAVORITE_GRADIENTS)
    } catch (_: Exception) {
      emptyList()
    }
  }

  fun saveFavoriteGradients(context: Context, list: List<FavoriteGradientPreset>) {
    val arr = JSONArray()
    list.take(MAX_FAVORITE_GRADIENTS).forEach { g ->
      arr.put(JSONObject().apply {
        put("id", g.id)
        put("name", g.name)
        put("type", g.config.type.name)
        put("start", g.config.startColorArgb)
        put("end", g.config.endColorArgb)
        put("useMid", g.config.useMiddleStop)
        put("mid", g.config.middleColorArgb)
        put("midPos", g.config.middleStopPos.toDouble())
      })
    }
    StudioPreferences.saveFavoriteGradientsJson(context, arr.toString())
  }
}
