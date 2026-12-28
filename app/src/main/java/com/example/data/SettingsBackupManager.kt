package com.example.data

import android.content.Context
import com.example.BuildConfig
import com.example.model.BackupMergeMode
import com.example.model.BackupPreviewSummary
import com.example.model.ColorPalette
import com.example.model.CustomBrushPreset
import com.example.model.DockPosition
import com.example.model.ExportCameraMode
import com.example.model.ExportSpeed
import com.example.model.FinalHoldMotionStyle
import com.example.model.GestureSettings
import com.example.model.HookStyle
import com.example.model.OutroCardConfig
import com.example.model.OverlayFontStyle
import com.example.model.PenStyle
import com.example.model.ReelHookConfig
import com.example.model.StudioAudioConfig
import com.example.model.StudioDeskStyle
import com.example.model.TargetDurationPreset
import com.example.model.ThumbnailTextConfig
import com.example.model.UiCustomizationSettings
import com.example.model.VideoColorGrade
import com.example.model.VideoResolution
import com.example.model.WatermarkConfig
import com.example.model.WatermarkPosition
import com.example.ui.ColorPaletteManager
import com.example.ui.CustomBrushManager
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed class BackupParseResult {
  data class Success(val payload: SettingsBackupPayload, val summary: BackupPreviewSummary) : BackupParseResult()
  data class Error(val messageBn: String) : BackupParseResult()
}

data class SettingsBackupPayload(
  val appVersion: String,
  val backupDateIso: String,
  val liveCanvasSound: Boolean?,
  val predictiveStrokeEnabled: Boolean?,
  val recentColors: List<Int>,
  val favoriteBrushCodes: List<String>,
  val recentBrushCodes: List<String>,
  val customBrushes: List<CustomBrushPreset>,
  val favoriteGradientsJson: String?,
  val userPalettes: List<ColorPalette>,
  val customCanvasPresetsJson: String?,
  val studioSettingsJson: JSONObject?,
  val gestureSettings: GestureSettings?,
  val uiCustomization: UiCustomizationSettings?
)

/**
 * Exports and restores all app preferences, custom brushes, favorite/recent brushes,
 * palettes, favorite gradients, custom canvas presets, gesture settings, and UI customization
 * as a single validated JSON file. Never touches drafts or recordings.
 */
object SettingsBackupManager {
  const val SCHEMA = "akibuki_settings_backup"
  const val VERSION = 1

  fun exportBackupJson(context: Context): String {
    val studio = StudioPreferences.loadStudioSettings(context)
    val customBrushes = CustomBrushManager.loadCustomBrushes(context)
    val userPalettes = ColorPaletteManager.loadUserPalettesOnly(context)
    val gesture = StudioPreferences.loadGestureSettings(context)
    val ui = StudioPreferences.loadUiCustomization(context)
    val favGrads = StudioPreferences.loadFavoriteGradientsJson(context)
    val canvasPresets = StudioPreferences.loadCustomCanvasPresetsJson(context)
    val dateIso = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

    val root = JSONObject().apply {
      put("schema", SCHEMA)
      put("version", VERSION)
      put("appVersion", BuildConfig.VERSION_NAME)
      put("backupDate", dateIso)
      put("liveCanvasSound", StudioPreferences.loadLiveCanvasSoundEnabled(context))
      put("predictiveStrokeEnabled", StudioPreferences.loadPredictiveStrokeEnabled(context))
      put("recentColors", JSONArray().apply {
        StudioPreferences.loadRecentColors(context).forEach { put(it) }
      })
      put("favoriteBrushCodes", JSONArray().apply {
        StudioPreferences.loadFavoriteBrushCodes(context).forEach { put(it) }
      })
      put("recentBrushCodes", JSONArray().apply {
        StudioPreferences.loadRecentBrushCodes(context).forEach { put(it) }
      })
      put("customBrushes", JSONArray().apply {
        customBrushes.forEach { b ->
          put(
            JSONObject().apply {
              put("id", b.id)
              put("name", b.name)
              put("baseGradeCode", b.baseGradeCode)
              put("params", CustomBrushManager.encodeBrushSnapshot(b.params))
            }
          )
        }
      })
      if (!favGrads.isNullOrBlank()) {
        put("favoriteGradients", try { JSONArray(favGrads) } catch (_: Exception) { JSONArray() })
      }
      put("userPalettes", JSONArray().apply {
        userPalettes.forEach { put(ColorPaletteManager.encodePaletteObj(it)) }
      })
      if (!canvasPresets.isNullOrBlank()) {
        put("customCanvasPresets", try { JSONArray(canvasPresets) } catch (_: Exception) { JSONArray() })
      }
      put("studioSettings", encodeStudioSettings(studio))
      put("gestureSettings", encodeGestureSettings(gesture))
      put("uiCustomization", encodeUiCustomization(ui))
    }
    return root.toString(2)
  }

  fun parseAndPreview(rawJson: String): BackupParseResult {
    val trimmed = rawJson.trim().removePrefix("\uFEFF")
    if (trimmed.isEmpty() || !trimmed.startsWith("{")) {
      return BackupParseResult.Error("ব্যাকআপ ফাইলটি সঠিক JSON ফরম্যাটে নেই।")
    }
    return try {
      val root = JSONObject(trimmed)
      val schema = root.optString("schema", "")
      if (schema != SCHEMA) {
        return BackupParseResult.Error("এই ফাইলটি আঁকিবুঁকি সেটিংস ব্যাকআপ নয়।")
      }
      val version = root.optInt("version", 0)
      if (version <= 0) {
        return BackupParseResult.Error("ব্যাকআপ ফাইলের ভার্সন তথ্য সঠিক নয়।")
      }
      if (version > VERSION) {
        return BackupParseResult.Error("এই ব্যাকআপটি নতুন অ্যাপ ভার্সনের। অনুগ্রহ করে অ্যাপ আপডেট করুন।")
      }

      val appVer = root.optString("appVersion", "1.0")
      val dateIso = root.optString("backupDate", "")
      val liveSound = if (root.has("liveCanvasSound")) root.optBoolean("liveCanvasSound") else null
      val predictive = if (root.has("predictiveStrokeEnabled")) root.optBoolean("predictiveStrokeEnabled") else null

      val recentColors = buildList {
        val arr = root.optJSONArray("recentColors")
        if (arr != null) {
          for (i in 0 until arr.length()) add(arr.optInt(i))
        }
      }
      val favBrushCodes = readStringList(root.optJSONArray("favoriteBrushCodes"))
      val recBrushCodes = readStringList(root.optJSONArray("recentBrushCodes"))

      val customBrushes = buildList {
        val arr = root.optJSONArray("customBrushes")
        if (arr != null) {
          for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val name = obj.optString("name", "").trim()
            val paramsObj = obj.optJSONObject("params") ?: continue
            if (name.isEmpty()) continue
            add(
              CustomBrushPreset(
                id = obj.optString("id", "").ifBlank { "custom_${UUID.randomUUID().toString().take(8)}" },
                name = name,
                baseGradeCode = obj.optString("baseGradeCode", "HB"),
                params = CustomBrushManager.decodeBrushSnapshot(paramsObj)
              )
            )
          }
        }
      }

      val favGradArr = root.optJSONArray("favoriteGradients")
      val favGradJson = favGradArr?.toString()
      val favGradCount = favGradArr?.length() ?: 0

      val palettes = buildList {
        val arr = root.optJSONArray("userPalettes")
        if (arr != null) {
          for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            ColorPaletteManager.decodePaletteObj(obj)?.let { add(it) }
          }
        }
      }

      val canvasArr = root.optJSONArray("customCanvasPresets")
      val canvasJson = canvasArr?.toString()
      val canvasCount = canvasArr?.length() ?: 0

      val studioObj = root.optJSONObject("studioSettings")
      val gesture = root.optJSONObject("gestureSettings")?.let(::decodeGestureSettings)
      val ui = root.optJSONObject("uiCustomization")?.let(::decodeUiCustomization)

      val payload = SettingsBackupPayload(
        appVersion = appVer,
        backupDateIso = dateIso,
        liveCanvasSound = liveSound,
        predictiveStrokeEnabled = predictive,
        recentColors = recentColors,
        favoriteBrushCodes = favBrushCodes,
        recentBrushCodes = recBrushCodes,
        customBrushes = customBrushes,
        favoriteGradientsJson = favGradJson,
        userPalettes = palettes,
        customCanvasPresetsJson = canvasJson,
        studioSettingsJson = studioObj,
        gestureSettings = gesture,
        uiCustomization = ui
      )
      val summary = BackupPreviewSummary(
        appVersion = appVer,
        backupDateLabel = dateIso.ifBlank { "অজানা তারিখ" },
        customBrushCount = customBrushes.size,
        paletteCount = palettes.size,
        favoriteGradientCount = favGradCount,
        recentColorCount = recentColors.size,
        canvasPresetCount = canvasCount,
        hasStudioPreferences = studioObj != null,
        hasGestureSettings = gesture != null,
        hasUiCustomization = ui != null
      )
      BackupParseResult.Success(payload, summary)
    } catch (_: Exception) {
      BackupParseResult.Error("ব্যাকআপ ফাইলটি পড়া যায়নি। ফাইলটি নষ্ট বা ভুল ফরম্যাটের হতে পারে।")
    }
  }

  /**
   * Restores backup payload into StudioPreferences. Drafts & recordings are NEVER touched.
   */
  fun applyRestore(context: Context, payload: SettingsBackupPayload, mergeMode: BackupMergeMode) {
    payload.liveCanvasSound?.let { StudioPreferences.saveLiveCanvasSoundEnabled(context, it) }
    payload.predictiveStrokeEnabled?.let { StudioPreferences.savePredictiveStrokeEnabled(context, it) }

    if (payload.recentColors.isNotEmpty()) {
      val merged = if (mergeMode == BackupMergeMode.MERGE) {
        (payload.recentColors + StudioPreferences.loadRecentColors(context)).distinct().take(10)
      } else payload.recentColors.distinct().take(10)
      StudioPreferences.saveRecentColors(context, merged)
    }

    if (payload.favoriteBrushCodes.isNotEmpty() || mergeMode == BackupMergeMode.REPLACE) {
      val favs = if (mergeMode == BackupMergeMode.MERGE) {
        (StudioPreferences.loadFavoriteBrushCodes(context) + payload.favoriteBrushCodes).distinct()
      } else payload.favoriteBrushCodes.distinct()
      StudioPreferences.saveFavoriteBrushCodes(context, favs)
    }

    if (payload.recentBrushCodes.isNotEmpty() || mergeMode == BackupMergeMode.REPLACE) {
      val recs = if (mergeMode == BackupMergeMode.MERGE) {
        (payload.recentBrushCodes + StudioPreferences.loadRecentBrushCodes(context)).distinct().take(8)
      } else payload.recentBrushCodes.distinct().take(8)
      StudioPreferences.saveRecentBrushCodes(context, recs)
    }

    // Custom brushes merge (renaming duplicate names) or replace
    if (mergeMode == BackupMergeMode.REPLACE) {
      CustomBrushManager.saveCustomBrushes(context, payload.customBrushes)
    } else if (payload.customBrushes.isNotEmpty()) {
      val existing = CustomBrushManager.loadCustomBrushes(context).toMutableList()
      val usedNames = existing.map { it.name.lowercase() }.toMutableSet()
      val usedIds = existing.map { it.id }.toMutableSet()
      for (b in payload.customBrushes) {
        var name = b.name
        var counter = 2
        while (name.lowercase() in usedNames) {
          name = "${b.name} ($counter)"
          counter++
        }
        val safeId = if (b.id in usedIds) "custom_${UUID.randomUUID().toString().take(8)}" else b.id
        usedNames.add(name.lowercase())
        usedIds.add(safeId)
        existing.add(b.copy(id = safeId, name = name))
      }
      CustomBrushManager.saveCustomBrushes(context, existing)
    }

    // User palettes merge (renaming duplicate names) or replace
    if (mergeMode == BackupMergeMode.REPLACE) {
      ColorPaletteManager.saveUserPalettes(context, ColorPaletteManager.BUILT_IN_PALETTES + payload.userPalettes)
    } else if (payload.userPalettes.isNotEmpty()) {
      val currentAll = ColorPaletteManager.loadPalettes(context)
      val merged = ColorPaletteManager.mergePalettes(currentAll, payload.userPalettes)
      ColorPaletteManager.saveUserPalettes(context, merged)
    }

    payload.favoriteGradientsJson?.let { StudioPreferences.saveFavoriteGradientsJson(context, it) }
    payload.customCanvasPresetsJson?.let { StudioPreferences.saveCustomCanvasPresetsJson(context, it) }
    payload.studioSettingsJson?.let {
      val restored = decodeStudioSettings(it, StudioPreferences.loadStudioSettings(context))
      StudioPreferences.saveStudioSettings(context, restored)
    }
    payload.gestureSettings?.let { StudioPreferences.saveGestureSettings(context, it) }
    payload.uiCustomization?.let { StudioPreferences.saveUiCustomization(context, it) }
  }

  private fun readStringList(arr: JSONArray?): List<String> {
    if (arr == null) return emptyList()
    return buildList {
      for (i in 0 until arr.length()) {
        val v = arr.optString(i, "").trim()
        if (v.isNotEmpty()) add(v)
      }
    }
  }

  private fun encodeGestureSettings(g: GestureSettings): JSONObject = JSONObject().apply {
    put("twoFingerTapUndo", g.twoFingerTapUndo)
    put("threeFingerTapRedo", g.threeFingerTapRedo)
    put("longPressEyedropper", g.longPressEyedropper)
    put("pinchZoom", g.pinchZoom)
    put("twoFingerRotateView", g.twoFingerRotateView)
    put("twoFingerDoubleTapFit", g.twoFingerDoubleTapFit)
    put("palmRejection", g.palmRejection)
  }

  private fun decodeGestureSettings(o: JSONObject): GestureSettings = GestureSettings(
    twoFingerTapUndo = o.optBoolean("twoFingerTapUndo", true),
    threeFingerTapRedo = o.optBoolean("threeFingerTapRedo", true),
    longPressEyedropper = o.optBoolean("longPressEyedropper", true),
    pinchZoom = o.optBoolean("pinchZoom", true),
    twoFingerRotateView = o.optBoolean("twoFingerRotateView", true),
    twoFingerDoubleTapFit = o.optBoolean("twoFingerDoubleTapFit", true),
    palmRejection = o.optBoolean("palmRejection", true)
  )

  private fun encodeUiCustomization(ui: UiCustomizationSettings): JSONObject = JSONObject().apply {
    put("autoHideWhileDrawing", ui.autoHideWhileDrawing)
    put("dockPosition", ui.dockPosition.name)
    put("pinnedMoreTools", JSONArray().apply { ui.pinnedMoreTools.forEach { put(it) } })
  }

  private fun decodeUiCustomization(o: JSONObject): UiCustomizationSettings = UiCustomizationSettings(
    autoHideWhileDrawing = o.optBoolean("autoHideWhileDrawing", true),
    dockPosition = enumOrDefault(o.optString("dockPosition", null), DockPosition.BOTTOM),
    pinnedMoreTools = readStringList(o.optJSONArray("pinnedMoreTools"))
      .distinct()
      .take(UiCustomizationSettings.MAX_PINNED_TOOLS)
  )

  private fun encodeStudioSettings(s: SavedStudioSettings): JSONObject = JSONObject().apply {
    put("durationPreset", s.durationPreset.name)
    put("selectedSpeed", s.selectedSpeed.name)
    put("selectedCameraMode", s.selectedCameraMode.name)
    put("finalHoldMotion", s.finalHoldMotion.name)
    put("enableSpeedRamp", s.enableSpeedRamp)
    put("enableLightSweepReveal", s.enableLightSweepReveal)
    put("saveCoverThumbnail", s.saveCoverThumbnail)
    put("showSafeZoneGuide", s.showSafeZoneGuide)
    put("hookStyle", s.hookConfig.hookStyle.name)
    put("hookFlash", s.hookConfig.enableFinalFlashHook)
    put("hookTitleEnabled", s.hookConfig.enableTitleOverlay)
    put("hookTitleText", s.hookConfig.titleText)
    put("hookTitleFont", s.hookConfig.titleFont.name)
    put("hookQuestionText", s.hookConfig.questionText)
    put("hookLoopEnding", s.hookConfig.enableLoopEnding)
    put("outroEnabled", s.outroConfig.enabled)
    put("outroArtistName", s.outroConfig.artistName)
    put("outroHandle", s.outroConfig.socialHandle)
    put("outroCta", s.outroConfig.ctaText)
    put("outroFont", s.outroConfig.signatureFont.name)
    put("asmrEnabled", s.audioConfig.enableToolSpecificAsmr)
    put("asmrVol", s.audioConfig.asmrVolume.toDouble())
    put("musicVol", s.audioConfig.musicVolume.toDouble())
    put("musicFade", s.audioConfig.enableMusicFadeOut)
    put("penAnim", s.isPenAnimationEnabled)
    put("penStyle", s.selectedPenStyle.name)
    put("autoMatchBrush", s.autoMatchBrushTool)
    put("penScale", s.penScale.toDouble())
    put("penAngle", s.penAngle.toDouble())
    put("deskStyle", s.selectedDeskStyle.name)
    put("studioLighting", s.isStudioLightingEnabled)
    put("wetInkSheen", s.isWetInkSheenEnabled)
    put("dynamicHandShadow", s.enableDynamicHandShadow)
    put("paperParallax", s.enablePaperParallax)
    put("animatedDeskProps", s.enableAnimatedDeskProps)
    put("videoResolution", s.videoResolution.name)
    put("videoColorGrade", s.videoColorGrade.name)
    put("wmEnabled", s.watermarkConfig.enabled)
    put("wmText", s.watermarkConfig.text)
    put("wmPos", s.watermarkConfig.position.name)
    put("wmOpacity", s.watermarkConfig.opacity.toDouble())
    put("thumbEnabled", s.thumbnailTextConfig.enabled)
    put("thumbText", s.thumbnailTextConfig.text)
    put("thumbPos", s.thumbnailTextConfig.position.name)
    put("thumbStyle", s.thumbnailTextConfig.style.name)
  }

  private fun decodeStudioSettings(o: JSONObject, fallback: SavedStudioSettings): SavedStudioSettings {
    return fallback.copy(
      durationPreset = enumOrDefault(o.optString("durationPreset", null), fallback.durationPreset),
      selectedSpeed = enumOrDefault(o.optString("selectedSpeed", null), fallback.selectedSpeed),
      selectedCameraMode = enumOrDefault(o.optString("selectedCameraMode", null), fallback.selectedCameraMode),
      finalHoldMotion = enumOrDefault(o.optString("finalHoldMotion", null), fallback.finalHoldMotion),
      enableSpeedRamp = o.optBoolean("enableSpeedRamp", fallback.enableSpeedRamp),
      enableLightSweepReveal = o.optBoolean("enableLightSweepReveal", fallback.enableLightSweepReveal),
      saveCoverThumbnail = o.optBoolean("saveCoverThumbnail", fallback.saveCoverThumbnail),
      showSafeZoneGuide = o.optBoolean("showSafeZoneGuide", fallback.showSafeZoneGuide),
      hookConfig = ReelHookConfig(
        enableFinalFlashHook = o.optBoolean("hookFlash", fallback.hookConfig.enableFinalFlashHook),
        enableTitleOverlay = o.optBoolean("hookTitleEnabled", fallback.hookConfig.enableTitleOverlay),
        titleText = o.optString("hookTitleText", fallback.hookConfig.titleText),
        titleFont = enumOrDefault(o.optString("hookTitleFont", null), fallback.hookConfig.titleFont),
        hookStyle = enumOrDefault(o.optString("hookStyle", null), fallback.hookConfig.hookStyle),
        questionText = o.optString("hookQuestionText", fallback.hookConfig.questionText),
        enableLoopEnding = o.optBoolean("hookLoopEnding", fallback.hookConfig.enableLoopEnding)
      ),
      outroConfig = OutroCardConfig(
        enabled = o.optBoolean("outroEnabled", fallback.outroConfig.enabled),
        artistName = o.optString("outroArtistName", fallback.outroConfig.artistName),
        socialHandle = o.optString("outroHandle", fallback.outroConfig.socialHandle),
        ctaText = o.optString("outroCta", fallback.outroConfig.ctaText),
        signatureFont = enumOrDefault(o.optString("outroFont", null), fallback.outroConfig.signatureFont)
      ),
      audioConfig = StudioAudioConfig(
        enableToolSpecificAsmr = o.optBoolean("asmrEnabled", fallback.audioConfig.enableToolSpecificAsmr),
        asmrVolume = o.optDouble("asmrVol", fallback.audioConfig.asmrVolume.toDouble()).toFloat().coerceIn(0f, 1f),
        customMusicUriString = fallback.audioConfig.customMusicUriString,
        customMusicName = fallback.audioConfig.customMusicName,
        musicVolume = o.optDouble("musicVol", fallback.audioConfig.musicVolume.toDouble()).toFloat().coerceIn(0f, 1f),
        enableMusicFadeOut = o.optBoolean("musicFade", fallback.audioConfig.enableMusicFadeOut)
      ),
      isPenAnimationEnabled = o.optBoolean("penAnim", fallback.isPenAnimationEnabled),
      selectedPenStyle = enumOrDefault(o.optString("penStyle", null), fallback.selectedPenStyle),
      autoMatchBrushTool = o.optBoolean("autoMatchBrush", fallback.autoMatchBrushTool),
      penScale = o.optDouble("penScale", fallback.penScale.toDouble()).toFloat().coerceIn(0.6f, 1.8f),
      penAngle = o.optDouble("penAngle", fallback.penAngle.toDouble()).toFloat(),
      selectedDeskStyle = enumOrDefault(o.optString("deskStyle", null), fallback.selectedDeskStyle),
      isStudioLightingEnabled = o.optBoolean("studioLighting", fallback.isStudioLightingEnabled),
      isWetInkSheenEnabled = o.optBoolean("wetInkSheen", fallback.isWetInkSheenEnabled),
      enableDynamicHandShadow = o.optBoolean("dynamicHandShadow", fallback.enableDynamicHandShadow),
      enablePaperParallax = o.optBoolean("paperParallax", fallback.enablePaperParallax),
      enableAnimatedDeskProps = o.optBoolean("animatedDeskProps", fallback.enableAnimatedDeskProps),
      videoResolution = enumOrDefault(o.optString("videoResolution", null), fallback.videoResolution),
      videoColorGrade = enumOrDefault(o.optString("videoColorGrade", null), fallback.videoColorGrade),
      watermarkConfig = WatermarkConfig(
        enabled = o.optBoolean("wmEnabled", fallback.watermarkConfig.enabled),
        text = o.optString("wmText", fallback.watermarkConfig.text),
        position = enumOrDefault(o.optString("wmPos", null), fallback.watermarkConfig.position),
        opacity = o.optDouble("wmOpacity", fallback.watermarkConfig.opacity.toDouble()).toFloat().coerceIn(0.1f, 1f)
      ),
      thumbnailTextConfig = ThumbnailTextConfig(
        enabled = o.optBoolean("thumbEnabled", fallback.thumbnailTextConfig.enabled),
        text = o.optString("thumbText", fallback.thumbnailTextConfig.text),
        position = enumOrDefault(o.optString("thumbPos", null), fallback.thumbnailTextConfig.position),
        style = enumOrDefault(o.optString("thumbStyle", null), fallback.thumbnailTextConfig.style)
      )
    )
  }

  private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T {
    if (raw.isNullOrBlank()) return default
    return try { enumValueOf<T>(raw) } catch (_: Exception) { default }
  }
}
