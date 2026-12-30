package com.example.data

import android.content.Context
import com.example.model.ExportCameraMode
import com.example.model.ExportSpeed
import com.example.model.FinalHoldMotionStyle
import com.example.model.OutroCardConfig
import com.example.model.OverlayFontStyle
import com.example.model.PenStyle
import com.example.model.ReelHookConfig
import com.example.model.StudioAudioConfig
import com.example.model.StudioDeskStyle
import com.example.model.TargetDurationPreset
import com.example.model.WatermarkConfig
import com.example.model.WatermarkPosition

/**
 * Persists Reels Studio preferences (watermark, artist signature, handle, audio mix,
 * camera mode, pen/desk style, and live canvas sound toggle) locally via SharedPreferences.
 */
data class SavedStudioSettings(
  val durationPreset: TargetDurationPreset = TargetDurationPreset.REEL_30S,
  val selectedSpeed: ExportSpeed = ExportSpeed.SPEED_1X,
  val selectedCameraMode: ExportCameraMode = ExportCameraMode.CINEMATIC_SMART,
  val finalHoldMotion: FinalHoldMotionStyle = FinalHoldMotionStyle.CINEMATIC_ZOOM_IN,
  val enableSpeedRamp: Boolean = true,
  val enableLightSweepReveal: Boolean = true,
  val saveCoverThumbnail: Boolean = true,
  val showSafeZoneGuide: Boolean = false,
  val hookConfig: ReelHookConfig = ReelHookConfig(),
  val outroConfig: OutroCardConfig = OutroCardConfig(),
  val audioConfig: StudioAudioConfig = StudioAudioConfig(),
  val isPenAnimationEnabled: Boolean = true,
  val selectedPenStyle: PenStyle = PenStyle.DIGITAL_STYLUS,
  val autoMatchBrushTool: Boolean = true,
  val penScale: Float = 1.0f,
  val penAngle: Float = 318f,
  val selectedDeskStyle: StudioDeskStyle = StudioDeskStyle.WARM_WOOD,
  val isStudioLightingEnabled: Boolean = true,
  val isWetInkSheenEnabled: Boolean = true,
  val enableDynamicHandShadow: Boolean = true,
  val enablePaperParallax: Boolean = true,
  val enableAnimatedDeskProps: Boolean = true,
  val videoResolution: com.example.model.VideoResolution = com.example.model.VideoResolution.FULL_HD_1080P,
  val videoColorGrade: com.example.model.VideoColorGrade = com.example.model.VideoColorGrade.ORIGINAL,
  val watermarkConfig: WatermarkConfig = WatermarkConfig(),
  val thumbnailTextConfig: com.example.model.ThumbnailTextConfig = com.example.model.ThumbnailTextConfig()
)

object StudioPreferences {
  private const val PREFS_NAME = "mahfuj_reels_studio_prefs"

  private fun prefs(context: Context) =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun loadLiveCanvasSoundEnabled(context: Context): Boolean {
    return prefs(context).getBoolean("live_canvas_sound", true)
  }

  fun saveLiveCanvasSoundEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean("live_canvas_sound", enabled).apply()
  }

  fun hasCompletedOnboarding(context: Context): Boolean {
    return prefs(context).getBoolean("onboarding_completed", false)
  }

  fun setOnboardingCompleted(context: Context, completed: Boolean) {
    prefs(context).edit().putBoolean("onboarding_completed", completed).apply()
  }

  fun loadLastDraftId(context: Context): String? {
    return prefs(context).getString("last_draft_id", null)
  }

  fun saveLastDraftId(context: Context, draftId: String) {
    prefs(context).edit().putString("last_draft_id", draftId).apply()
  }

  fun loadRecentColors(context: Context): List<Int> {
    val raw = prefs(context).getString("recent_colors_csv", null) ?: return emptyList()
    return raw.split(",").mapNotNull { it.trim().toIntOrNull() }.take(10)
  }

  fun saveRecentColors(context: Context, colorsArgb: List<Int>) {
    val csv = colorsArgb.distinct().take(10).joinToString(",")
    prefs(context).edit().putString("recent_colors_csv", csv).apply()
  }

  fun loadStudioSettings(context: Context): SavedStudioSettings {
    val p = prefs(context)
    val defaultHook = ReelHookConfig()
    val defaultOutro = OutroCardConfig()
    val defaultAudio = StudioAudioConfig()
    val defaultWm = WatermarkConfig()
    val defaultThumb = com.example.model.ThumbnailTextConfig()

    return SavedStudioSettings(
      durationPreset = enumOrDefault(p.getString("duration_preset", null), TargetDurationPreset.REEL_30S),
      selectedSpeed = enumOrDefault(p.getString("export_speed", null), ExportSpeed.SPEED_1X),
      selectedCameraMode = enumOrDefault(p.getString("camera_mode", null), ExportCameraMode.CINEMATIC_SMART),
      finalHoldMotion = enumOrDefault(p.getString("final_hold_motion", null), FinalHoldMotionStyle.CINEMATIC_ZOOM_IN),
      enableSpeedRamp = p.getBoolean("speed_ramp", true),
      enableLightSweepReveal = p.getBoolean("light_sweep", true),
      saveCoverThumbnail = p.getBoolean("save_cover_thumb", true),
      showSafeZoneGuide = p.getBoolean("safe_zone_guide", false),
      hookConfig = ReelHookConfig(
        enableFinalFlashHook = p.getBoolean("hook_flash", defaultHook.enableFinalFlashHook),
        enableTitleOverlay = p.getBoolean("hook_title_enabled", defaultHook.enableTitleOverlay),
        titleText = p.getString("hook_title_text", defaultHook.titleText) ?: defaultHook.titleText,
        titleFont = enumOrDefault(p.getString("hook_title_font", null), defaultHook.titleFont),
        hookStyle = enumOrDefault(p.getString("hook_style", null), defaultHook.hookStyle),
        questionText = p.getString("hook_question_text", defaultHook.questionText) ?: defaultHook.questionText,
        enableLoopEnding = p.getBoolean("hook_loop_ending", defaultHook.enableLoopEnding)
      ),
      outroConfig = OutroCardConfig(
        enabled = p.getBoolean("outro_enabled", defaultOutro.enabled),
        artistName = p.getString("outro_artist_name", defaultOutro.artistName) ?: defaultOutro.artistName,
        socialHandle = p.getString("outro_handle", defaultOutro.socialHandle) ?: defaultOutro.socialHandle,
        ctaText = p.getString("outro_cta", defaultOutro.ctaText) ?: defaultOutro.ctaText,
        signatureFont = enumOrDefault(p.getString("outro_font", null), defaultOutro.signatureFont)
      ),
      audioConfig = StudioAudioConfig(
        enableToolSpecificAsmr = p.getBoolean("audio_asmr_enabled", defaultAudio.enableToolSpecificAsmr),
        asmrVolume = p.getFloat("audio_asmr_vol", defaultAudio.asmrVolume),
        customMusicUriString = p.getString("audio_music_uri", null),
        customMusicName = p.getString("audio_music_name", null),
        musicVolume = p.getFloat("audio_music_vol", defaultAudio.musicVolume),
        enableMusicFadeOut = p.getBoolean("audio_music_fade", defaultAudio.enableMusicFadeOut)
      ),
      isPenAnimationEnabled = p.getBoolean("pen_anim_enabled", true),
      selectedPenStyle = enumOrDefault(p.getString("pen_style", null), PenStyle.DIGITAL_STYLUS),
      autoMatchBrushTool = p.getBoolean("auto_match_brush", true),
      penScale = p.getFloat("pen_scale", 1.0f),
      penAngle = p.getFloat("pen_angle", 318f),
      selectedDeskStyle = enumOrDefault(p.getString("desk_style", null), StudioDeskStyle.WARM_WOOD),
      isStudioLightingEnabled = p.getBoolean("studio_lighting", true),
      isWetInkSheenEnabled = p.getBoolean("wet_ink_sheen", true),
      enableDynamicHandShadow = p.getBoolean("dynamic_hand_shadow", true),
      enablePaperParallax = p.getBoolean("paper_parallax", true),
      enableAnimatedDeskProps = p.getBoolean("animated_desk_props", true),
      videoResolution = enumOrDefault(p.getString("video_resolution", null), com.example.model.VideoResolution.FULL_HD_1080P),
      videoColorGrade = enumOrDefault(p.getString("video_color_grade", null), com.example.model.VideoColorGrade.ORIGINAL),
      watermarkConfig = WatermarkConfig(
        enabled = p.getBoolean("wm_enabled", defaultWm.enabled),
        text = p.getString("wm_text", defaultWm.text) ?: defaultWm.text,
        position = enumOrDefault(p.getString("wm_position", null), defaultWm.position),
        opacity = p.getFloat("wm_opacity", defaultWm.opacity)
      ),
      thumbnailTextConfig = com.example.model.ThumbnailTextConfig(
        enabled = p.getBoolean("thumb_text_enabled", defaultThumb.enabled),
        text = p.getString("thumb_text_value", defaultThumb.text) ?: defaultThumb.text,
        position = enumOrDefault(p.getString("thumb_text_pos", null), defaultThumb.position),
        style = enumOrDefault(p.getString("thumb_text_style", null), defaultThumb.style)
      )
    )
  }

  fun saveStudioSettings(context: Context, s: SavedStudioSettings) {
    prefs(context).edit().apply {
      putString("duration_preset", s.durationPreset.name)
      putString("export_speed", s.selectedSpeed.name)
      putString("camera_mode", s.selectedCameraMode.name)
      putString("final_hold_motion", s.finalHoldMotion.name)
      putBoolean("speed_ramp", s.enableSpeedRamp)
      putBoolean("light_sweep", s.enableLightSweepReveal)
      putBoolean("save_cover_thumb", s.saveCoverThumbnail)
      putBoolean("safe_zone_guide", s.showSafeZoneGuide)
      putBoolean("hook_flash", s.hookConfig.enableFinalFlashHook)
      putBoolean("hook_title_enabled", s.hookConfig.enableTitleOverlay)
      putString("hook_title_text", s.hookConfig.titleText)
      putString("hook_title_font", s.hookConfig.titleFont.name)
      putString("hook_style", s.hookConfig.hookStyle.name)
      putString("hook_question_text", s.hookConfig.questionText)
      putBoolean("hook_loop_ending", s.hookConfig.enableLoopEnding)
      putBoolean("outro_enabled", s.outroConfig.enabled)
      putString("outro_artist_name", s.outroConfig.artistName)
      putString("outro_handle", s.outroConfig.socialHandle)
      putString("outro_cta", s.outroConfig.ctaText)
      putString("outro_font", s.outroConfig.signatureFont.name)
      putBoolean("audio_asmr_enabled", s.audioConfig.enableToolSpecificAsmr)
      putFloat("audio_asmr_vol", s.audioConfig.asmrVolume)
      putString("audio_music_uri", s.audioConfig.customMusicUriString)
      putString("audio_music_name", s.audioConfig.customMusicName)
      putFloat("audio_music_vol", s.audioConfig.musicVolume)
      putBoolean("audio_music_fade", s.audioConfig.enableMusicFadeOut)
      putBoolean("pen_anim_enabled", s.isPenAnimationEnabled)
      putString("pen_style", s.selectedPenStyle.name)
      putBoolean("auto_match_brush", s.autoMatchBrushTool)
      putFloat("pen_scale", s.penScale)
      putFloat("pen_angle", s.penAngle)
      putString("desk_style", s.selectedDeskStyle.name)
      putBoolean("studio_lighting", s.isStudioLightingEnabled)
      putBoolean("wet_ink_sheen", s.isWetInkSheenEnabled)
      putBoolean("dynamic_hand_shadow", s.enableDynamicHandShadow)
      putBoolean("paper_parallax", s.enablePaperParallax)
      putBoolean("animated_desk_props", s.enableAnimatedDeskProps)
      putString("video_resolution", s.videoResolution.name)
      putString("video_color_grade", s.videoColorGrade.name)
      putBoolean("wm_enabled", s.watermarkConfig.enabled)
      putString("wm_text", s.watermarkConfig.text)
      putString("wm_position", s.watermarkConfig.position.name)
      putFloat("wm_opacity", s.watermarkConfig.opacity)
      putBoolean("thumb_text_enabled", s.thumbnailTextConfig.enabled)
      putString("thumb_text_value", s.thumbnailTextConfig.text)
      putString("thumb_text_pos", s.thumbnailTextConfig.position.name)
      putString("thumb_text_style", s.thumbnailTextConfig.style.name)
    }.apply()
  }

  /**
   * Persists offline post-text generator state per draft ID (falling back to global key if blank)
   * so reopening Creator Studio restores user's topic, category, and edited outputs.
   */
  fun savePostTextPackJson(context: Context, draftKey: String, json: String) {
    val safeKey = draftKey.ifBlank { "default" }
    prefs(context).edit().putString("post_text_pack_$safeKey", json).apply()
  }

  fun loadPostTextPackJson(context: Context, draftKey: String): String? {
    val safeKey = draftKey.ifBlank { "default" }
    return prefs(context).getString("post_text_pack_$safeKey", null)
  }

  // Phase 1: Brush favorites, recent 8 brushes, custom brushes, favorite gradients & predictive stroke
  fun loadFavoriteBrushCodes(context: Context): List<String> {
    val raw = prefs(context).getString("favorite_brush_codes_csv", null) ?: return emptyList()
    return raw.split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct()
  }

  fun saveFavoriteBrushCodes(context: Context, codes: List<String>) {
    prefs(context).edit().putString("favorite_brush_codes_csv", codes.distinct().joinToString(",")).apply()
  }

  fun loadRecentBrushCodes(context: Context): List<String> {
    val raw = prefs(context).getString("recent_brush_codes_csv", null) ?: return emptyList()
    return raw.split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct().take(8)
  }

  fun saveRecentBrushCodes(context: Context, codes: List<String>) {
    prefs(context).edit().putString("recent_brush_codes_csv", codes.distinct().take(8).joinToString(",")).apply()
  }

  fun loadCustomBrushesJson(context: Context): String? =
    prefs(context).getString("custom_brushes_json", null)

  fun saveCustomBrushesJson(context: Context, json: String) {
    prefs(context).edit().putString("custom_brushes_json", json).apply()
  }

  fun loadFavoriteGradientsJson(context: Context): String? =
    prefs(context).getString("favorite_gradients_json", null)

  fun saveFavoriteGradientsJson(context: Context, json: String) {
    prefs(context).edit().putString("favorite_gradients_json", json).apply()
  }

  fun loadPredictiveStrokeEnabled(context: Context): Boolean =
    prefs(context).getBoolean("predictive_stroke_enabled", true)

  fun savePredictiveStrokeEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean("predictive_stroke_enabled", enabled).apply()
  }

  // Phase 3: Color palettes, gesture settings, UI customization & custom canvas presets
  fun loadColorPalettesJson(context: Context): String? =
    prefs(context).getString("color_palettes_json", null)

  fun saveColorPalettesJson(context: Context, json: String) {
    prefs(context).edit().putString("color_palettes_json", json).apply()
  }

  fun loadCustomCanvasPresetsJson(context: Context): String? =
    prefs(context).getString("custom_canvas_presets_json", null)

  fun saveCustomCanvasPresetsJson(context: Context, json: String) {
    prefs(context).edit().putString("custom_canvas_presets_json", json).apply()
  }

  fun loadGestureSettings(context: Context): com.example.model.GestureSettings {
    val p = prefs(context)
    return com.example.model.GestureSettings(
      twoFingerTapUndo = p.getBoolean("gesture_2f_undo", true),
      threeFingerTapRedo = p.getBoolean("gesture_3f_redo", true),
      longPressEyedropper = p.getBoolean("gesture_lp_eyedropper", true),
      pinchZoom = p.getBoolean("gesture_pinch_zoom", true),
      twoFingerRotateView = p.getBoolean("gesture_2f_rotate", true),
      twoFingerDoubleTapFit = p.getBoolean("gesture_2f_double_fit", true),
      palmRejection = p.getBoolean("gesture_palm_rejection", true)
    )
  }

  fun saveGestureSettings(context: Context, g: com.example.model.GestureSettings) {
    prefs(context).edit().apply {
      putBoolean("gesture_2f_undo", g.twoFingerTapUndo)
      putBoolean("gesture_3f_redo", g.threeFingerTapRedo)
      putBoolean("gesture_lp_eyedropper", g.longPressEyedropper)
      putBoolean("gesture_pinch_zoom", g.pinchZoom)
      putBoolean("gesture_2f_rotate", g.twoFingerRotateView)
      putBoolean("gesture_2f_double_fit", g.twoFingerDoubleTapFit)
      putBoolean("gesture_palm_rejection", g.palmRejection)
    }.apply()
  }

  fun loadUiCustomization(context: Context): com.example.model.UiCustomizationSettings {
    val p = prefs(context)
    val pinnedRaw = p.getString("ui_pinned_more_tools_csv", null)
    val pinned = if (pinnedRaw.isNullOrBlank()) {
      emptyList()
    } else {
      pinnedRaw.split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct()
        .take(com.example.model.UiCustomizationSettings.MAX_PINNED_TOOLS)
    }
    return com.example.model.UiCustomizationSettings(
      autoHideWhileDrawing = p.getBoolean("ui_auto_hide_drawing", true),
      dockPosition = enumOrDefault(p.getString("ui_dock_position", null), com.example.model.DockPosition.BOTTOM),
      pinnedMoreTools = pinned
    )
  }

  fun saveUiCustomization(context: Context, ui: com.example.model.UiCustomizationSettings) {
    val csv = ui.pinnedMoreTools.distinct()
      .take(com.example.model.UiCustomizationSettings.MAX_PINNED_TOOLS)
      .joinToString(",")
    prefs(context).edit().apply {
      putBoolean("ui_auto_hide_drawing", ui.autoHideWhileDrawing)
      putString("ui_dock_position", ui.dockPosition.name)
      putString("ui_pinned_more_tools_csv", csv)
    }.apply()
  }

  fun loadBatteryOptCardDismissed(context: Context): Boolean =
    prefs(context).getBoolean("battery_opt_card_dismissed", false)

  fun saveBatteryOptCardDismissed(context: Context, dismissed: Boolean) {
    prefs(context).edit().putBoolean("battery_opt_card_dismissed", dismissed).apply()
  }

  // ---- Board Class (Classroom Teaching Mode) Preferences ----
  fun loadBoardSeriesTitle(context: Context, template: com.example.model.BoardTemplateType): String =
    prefs(context).getString("board_title_${template.name}", null)
      ?.takeIf { it.isNotBlank() }
      ?: template.defaultSeriesTitle

  fun saveBoardSeriesTitle(context: Context, template: com.example.model.BoardTemplateType, title: String) {
    if (!template.isBoardTemplate) return
    prefs(context).edit().putString("board_title_${template.name}", title.trim()).apply()
  }

  fun loadBoardShowHand(context: Context): Boolean =
    prefs(context).getBoolean("board_show_hand", true)

  fun saveBoardShowHand(context: Context, show: Boolean) {
    prefs(context).edit().putBoolean("board_show_hand", show).apply()
  }

  fun loadBoardShowSubtitles(context: Context): Boolean =
    prefs(context).getBoolean("board_show_subtitles", true)

  fun saveBoardShowSubtitles(context: Context, show: Boolean) {
    prefs(context).edit().putBoolean("board_show_subtitles", show).apply()
  }

  fun loadBoardSubtitleSize(context: Context): com.example.model.BoardSubtitleSize =
    com.example.model.BoardSubtitleSize.fromNameOrDefault(
      prefs(context).getString("board_subtitle_size", null)
    )

  fun saveBoardSubtitleSize(context: Context, size: com.example.model.BoardSubtitleSize) {
    prefs(context).edit().putString("board_subtitle_size", size.name).apply()
  }

  fun loadBoardHighlightWord(context: Context): Boolean =
    prefs(context).getBoolean("board_highlight_word", true)

  fun saveBoardHighlightWord(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean("board_highlight_word", enabled).apply()
  }

  fun loadCustomHandPhotoConfig(context: Context): com.example.model.CustomHandPhotoConfig {
    val p = prefs(context)
    return com.example.model.CustomHandPhotoConfig(
      chalkPhotoPath = p.getString("hand_chalk_path", null)?.ifBlank { null },
      markerPhotoPath = p.getString("hand_marker_path", null)?.ifBlank { null },
      chalkScale = p.getFloat("hand_chalk_scale", 1.0f).coerceIn(0.45f, 2.2f),
      chalkTipX = p.getFloat("hand_chalk_tip_x", 0.16f).coerceIn(0f, 1f),
      chalkTipY = p.getFloat("hand_chalk_tip_y", 0.14f).coerceIn(0f, 1f),
      markerScale = p.getFloat("hand_marker_scale", 1.0f).coerceIn(0.45f, 2.2f),
      markerTipX = p.getFloat("hand_marker_tip_x", 0.14f).coerceIn(0f, 1f),
      markerTipY = p.getFloat("hand_marker_tip_y", 0.12f).coerceIn(0f, 1f)
    )
  }

  fun saveCustomHandPhotoConfig(context: Context, cfg: com.example.model.CustomHandPhotoConfig) {
    prefs(context).edit().apply {
      putString("hand_chalk_path", cfg.chalkPhotoPath ?: "")
      putString("hand_marker_path", cfg.markerPhotoPath ?: "")
      putFloat("hand_chalk_scale", cfg.chalkScale.coerceIn(0.45f, 2.2f))
      putFloat("hand_chalk_tip_x", cfg.chalkTipX.coerceIn(0f, 1f))
      putFloat("hand_chalk_tip_y", cfg.chalkTipY.coerceIn(0f, 1f))
      putFloat("hand_marker_scale", cfg.markerScale.coerceIn(0.45f, 2.2f))
      putFloat("hand_marker_tip_x", cfg.markerTipX.coerceIn(0f, 1f))
      putFloat("hand_marker_tip_y", cfg.markerTipY.coerceIn(0f, 1f))
    }.apply()
  }

  /**
   * Stores metadata for videos exported by this app into MediaStore ("mahfujdrawing")
   * so Home can display and share them without requesting READ_MEDIA_VIDEO.
   */
  fun loadExportedVideos(context: Context): List<ExportedVideoItem> {
    val raw = prefs(context).getString("exported_videos_json", null) ?: return emptyList()
    return try {
      val arr = org.json.JSONArray(raw)
      val list = mutableListOf<ExportedVideoItem>()
      for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val uri = obj.optString("uri", "")
        if (uri.isNotBlank()) {
          list.add(
            ExportedVideoItem(
              uriString = uri,
              title = obj.optString("title", "আঁকিবুঁকি ভিডিও"),
              timestampMs = obj.optLong("timestampMs", 0L),
              resolutionLabel = obj.optString("resolution", "1080p"),
              durationLabel = obj.optString("duration", "")
            )
          )
        }
      }
      list.sortedByDescending { it.timestampMs }
    } catch (_: Exception) {
      emptyList()
    }
  }

  fun addExportedVideo(context: Context, item: ExportedVideoItem) {
    val updated = (listOf(item) + loadExportedVideos(context).filterNot { it.uriString == item.uriString })
      .take(40)
    saveExportedVideos(context, updated)
  }

  fun removeExportedVideo(context: Context, uriString: String) {
    val updated = loadExportedVideos(context).filterNot { it.uriString == uriString }
    saveExportedVideos(context, updated)
  }

  private fun saveExportedVideos(context: Context, items: List<ExportedVideoItem>) {
    val arr = org.json.JSONArray()
    items.forEach { item ->
      val obj = org.json.JSONObject().apply {
        put("uri", item.uriString)
        put("title", item.title)
        put("timestampMs", item.timestampMs)
        put("resolution", item.resolutionLabel)
        put("duration", item.durationLabel)
      }
      arr.put(obj)
    }
    prefs(context).edit().putString("exported_videos_json", arr.toString()).apply()
  }

  private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T {
    if (raw.isNullOrBlank()) return default
    return try {
      enumValueOf<T>(raw)
    } catch (_: Exception) {
      default
    }
  }
}

data class ExportedVideoItem(
  val uriString: String,
  val title: String,
  val timestampMs: Long,
  val resolutionLabel: String,
  val durationLabel: String = ""
)
