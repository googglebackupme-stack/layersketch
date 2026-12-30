package com.example.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import com.example.data.DraftSerializer
import com.example.model.CanvasSize
import com.example.model.ExportCameraMode
import com.example.model.FinalHoldMotionStyle
import com.example.model.HookStyle
import com.example.model.Layer
import com.example.model.LayerType
import com.example.model.OutroCardConfig
import com.example.model.OverlayFontStyle
import com.example.model.PaperTextureType
import com.example.model.PenStyle
import com.example.model.PencilStroke
import com.example.model.PipCorner
import com.example.model.PipSize
import com.example.model.ReelExportPackage
import com.example.model.ReelHookConfig
import com.example.model.ReferencePipConfig
import com.example.model.StudioAudioConfig
import com.example.model.StudioDeskStyle
import com.example.model.StudioExportEffects
import com.example.model.TargetDurationPreset
import com.example.model.ThumbnailPosition
import com.example.model.ThumbnailStyle
import com.example.model.ThumbnailTextConfig
import com.example.model.TimelineLayerEvent
import com.example.model.VideoColorGrade
import com.example.model.VideoResolution
import com.example.model.WatermarkConfig
import com.example.model.WatermarkPosition
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/**
 * Fully detached, immutable snapshot of everything required to encode a video.
 * Captured once when export starts so subsequent canvas edits cannot affect the running export.
 */
data class ImmutableExportSnapshot(
  val draftTitle: String,
  val layerName: String,
  val strokes: List<PencilStroke>,
  val canvasSize: CanvasSize,
  val canvasColorArgb: Int,
  val paperTexture: PaperTextureType,
  val bgBitmapCopy: Bitmap?,
  val includePenAnimation: Boolean,
  val penScale: Float,
  val penAngle: Float,
  val penStyle: PenStyle,
  val autoMatchBrushTool: Boolean,
  val speedMultiplier: Float,
  val includeAsmrAudio: Boolean,
  val watermarkConfig: WatermarkConfig,
  val cameraMode: ExportCameraMode,
  val studioEffects: StudioExportEffects,
  val reelConfig: ReelExportPackage,
  val durationLabel: String,
  val startedAtMs: Long = System.currentTimeMillis(),
  val timelineEvents: List<TimelineLayerEvent> = emptyList(),
  val draftId: String? = null,
  val takeId: String? = null,
  val boardConfig: com.example.model.BoardLessonConfig? = null,
  val customHandConfig: com.example.model.CustomHandPhotoConfig? = null
) {
  fun toBgLayerList(): List<Layer> = listOf(
    Layer(
      id = "snapshot_bg",
      name = "Background",
      type = LayerType.BACKGROUND,
      backgroundColor = Color(canvasColorArgb),
      paperTexture = paperTexture,
      backgroundImageBitmap = bgBitmapCopy?.asImageBitmap()
    )
  )

  fun recycleBgCopy() {
    try {
      if (bgBitmapCopy != null && !bgBitmapCopy.isRecycled) {
        bgBitmapCopy.recycle()
      }
    } catch (_: Exception) {}
  }

  companion object {
    fun from(
      draftTitle: String,
      layerName: String,
      strokes: List<PencilStroke>,
      canvasSize: CanvasSize,
      canvasColor: Color,
      canvasBgImage: ImageBitmap?,
      layers: List<Layer>,
      includePenAnimation: Boolean,
      penScale: Float,
      penAngle: Float,
      penStyle: PenStyle,
      autoMatchBrushTool: Boolean,
      speedMultiplier: Float,
      includeAsmrAudio: Boolean,
      watermarkConfig: WatermarkConfig,
      cameraMode: ExportCameraMode,
      studioEffects: StudioExportEffects,
      reelConfig: ReelExportPackage,
      durationLabel: String,
      timelineEvents: List<TimelineLayerEvent> = emptyList(),
      draftId: String? = null,
      takeId: String? = null,
      boardConfig: com.example.model.BoardLessonConfig? = null,
      customHandConfig: com.example.model.CustomHandPhotoConfig? = null
    ): ImmutableExportSnapshot {
      val bgLayer = layers.find { it.type == LayerType.BACKGROUND }
      val resolvedTex = bgLayer?.paperTexture ?: PaperTextureType.COLD_PRESS
      val resolvedImg = canvasBgImage ?: bgLayer?.backgroundImageBitmap
      val copiedBg = try {
        resolvedImg?.asAndroidBitmap()?.let { src ->
          if (!src.isRecycled) src.copy(Bitmap.Config.ARGB_8888, false) else null
        }
      } catch (t: Throwable) {
        Log.e("ExportSnapshotStore", "Failed to copy background bitmap for export snapshot", t)
        null
      }
      // Deep-copy stroke point lists so concurrent drawing/clear/undo never mutates export input
      val immutableStrokes = strokes.map { s ->
        s.copy(points = s.points.toList())
      }
      return ImmutableExportSnapshot(
        draftTitle = draftTitle.ifBlank { "আঁকিবুঁকি ভিডিও" },
        layerName = layerName,
        strokes = immutableStrokes,
        canvasSize = canvasSize.copy(),
        canvasColorArgb = canvasColor.toArgb(),
        paperTexture = resolvedTex,
        bgBitmapCopy = copiedBg,
        includePenAnimation = includePenAnimation,
        penScale = penScale,
        penAngle = penAngle,
        penStyle = penStyle,
        autoMatchBrushTool = autoMatchBrushTool,
        speedMultiplier = speedMultiplier,
        includeAsmrAudio = includeAsmrAudio,
        watermarkConfig = watermarkConfig.copy(),
        cameraMode = cameraMode,
        studioEffects = studioEffects.copy(),
        reelConfig = reelConfig.copy(
          hookConfig = reelConfig.hookConfig.copy(),
          outroConfig = reelConfig.outroConfig.copy(),
          pipConfig = reelConfig.pipConfig.copy(),
          audioConfig = reelConfig.audioConfig.copy(),
          thumbnailTextConfig = reelConfig.thumbnailTextConfig.copy()
        ),
        durationLabel = durationLabel,
        startedAtMs = System.currentTimeMillis(),
        timelineEvents = timelineEvents.toList(),
        draftId = draftId,
        takeId = takeId,
        boardConfig = boardConfig?.deepCopy(),
        customHandConfig = customHandConfig?.copy()
      )
    }
  }
}

/**
 * Persists an in-progress export marker + snapshot JSON to app cache so if the process dies
 * mid-export, the next launch honestly alerts the user and offers restart from the snapshot.
 */
object ExportSnapshotStore {
  const val STATE_IDLE = "IDLE"
  const val STATE_IN_PROGRESS = "IN_PROGRESS"
  const val STATE_COMPLETED = "COMPLETED"
  const val STATE_CANCELLED = "CANCELLED"
  const val STATE_FAILED = "FAILED"

  private const val PREFS_NAME = "mahfuj_export_recovery_prefs"
  private const val KEY_IN_PROGRESS = "export_in_progress"
  private const val KEY_JOB_STATE = "export_job_state"
  private const val KEY_JOB_ID = "export_job_id"
  private const val KEY_DRAFT_TITLE = "export_draft_title"
  private const val KEY_LAST_PROGRESS_PCT = "export_last_progress_pct"
  private const val KEY_LAST_STATUS_TEXT = "export_last_status_text"
  private const val KEY_PENDING_MEDIA_URI = "export_pending_media_uri"
  private const val KEY_UPDATED_AT_MS = "export_updated_at_ms"
  private const val SNAPSHOT_FILE = "pending_export_snapshot.json"
  private const val BG_FILE = "pending_export_bg.png"

  private fun prefs(context: Context) =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private fun snapshotFile(context: Context) = File(context.applicationContext.cacheDir, SNAPSHOT_FILE)
  private fun snapshotTempFile(context: Context) = File(context.applicationContext.cacheDir, "$SNAPSHOT_FILE.tmp")
  private fun bgFile(context: Context) = File(context.applicationContext.cacheDir, BG_FILE)

  fun saveInProgress(context: Context, snapshot: ImmutableExportSnapshot) {
    try {
      val bgPath = if (snapshot.bgBitmapCopy != null && !snapshot.bgBitmapCopy.isRecycled) {
        val f = bgFile(context)
        FileOutputStream(f).use { out ->
          snapshot.bgBitmapCopy.compress(Bitmap.CompressFormat.PNG, 85, out)
        }
        f.absolutePath
      } else {
        bgFile(context).delete()
        null
      }

      val root = JSONObject().apply {
        put("draftTitle", snapshot.draftTitle)
        put("layerName", snapshot.layerName)
        put("canvasName", snapshot.canvasSize.name)
        put("canvasWidth", snapshot.canvasSize.width.toDouble())
        put("canvasHeight", snapshot.canvasSize.height.toDouble())
        put("canvasDescription", snapshot.canvasSize.description)
        put("canvasColorArgb", snapshot.canvasColorArgb)
        put("paperTexture", snapshot.paperTexture.name)
        if (bgPath != null) put("bgPath", bgPath)
        put("includePenAnimation", snapshot.includePenAnimation)
        put("penScale", snapshot.penScale.toDouble())
        put("penAngle", snapshot.penAngle.toDouble())
        put("penStyle", snapshot.penStyle.name)
        put("autoMatchBrushTool", snapshot.autoMatchBrushTool)
        put("speedMultiplier", snapshot.speedMultiplier.toDouble())
        put("includeAsmrAudio", snapshot.includeAsmrAudio)
        put("cameraMode", snapshot.cameraMode.name)
        put("durationLabel", snapshot.durationLabel)
        put("startedAtMs", snapshot.startedAtMs)
        snapshot.draftId?.let { put("draftId", it) }
        snapshot.takeId?.let { put("takeId", it) }
        snapshot.boardConfig?.let { put("boardConfig", DraftSerializer.encodeBoardConfig(it)) }
        snapshot.customHandConfig?.let { ch ->
          put("customHand", JSONObject().apply {
            ch.chalkPhotoPath?.let { put("chalkPath", it) }
            ch.markerPhotoPath?.let { put("markerPath", it) }
            put("chalkScale", ch.chalkScale.toDouble())
            put("chalkTipX", ch.chalkTipX.toDouble())
            put("chalkTipY", ch.chalkTipY.toDouble())
            put("markerScale", ch.markerScale.toDouble())
            put("markerTipX", ch.markerTipX.toDouble())
            put("markerTipY", ch.markerTipY.toDouble())
          })
        }

        put("wm", JSONObject().apply {
          put("enabled", snapshot.watermarkConfig.enabled)
          put("text", snapshot.watermarkConfig.text)
          put("position", snapshot.watermarkConfig.position.name)
          put("opacity", snapshot.watermarkConfig.opacity.toDouble())
        })
        put("fx", JSONObject().apply {
          put("deskStyle", snapshot.studioEffects.deskStyle.name)
          put("lighting", snapshot.studioEffects.enableStudioLighting)
          put("wetSheen", snapshot.studioEffects.enableWetInkSheen)
          put("handShadow", snapshot.studioEffects.enableDynamicHandShadow)
          put("parallax", snapshot.studioEffects.enablePaperParallax)
          put("deskProps", snapshot.studioEffects.enableAnimatedDeskProps)
          put("colorGrade", snapshot.studioEffects.colorGrade.name)
        })
        put("reel", JSONObject().apply {
          val r = snapshot.reelConfig
          put("durationPreset", r.durationPreset.name)
          put("finalHoldMotion", r.finalHoldMotion.name)
          put("enableSpeedRamp", r.enableSpeedRamp)
          put("enableLightSweep", r.enableLightSweepReveal)
          put("saveCover", r.saveCoverThumbnail)
          put("safeZone", r.showSafeZoneGuide)
          put("resolution", r.resolution.name)
          put("hook", JSONObject().apply {
            put("flash", r.hookConfig.enableFinalFlashHook)
            put("titleEnabled", r.hookConfig.enableTitleOverlay)
            put("titleText", r.hookConfig.titleText)
            put("titleFont", r.hookConfig.titleFont.name)
            put("hookStyle", r.hookConfig.hookStyle.name)
            put("questionText", r.hookConfig.questionText)
            put("loopEnding", r.hookConfig.enableLoopEnding)
          })
          put("outro", JSONObject().apply {
            put("enabled", r.outroConfig.enabled)
            put("artistName", r.outroConfig.artistName)
            put("socialHandle", r.outroConfig.socialHandle)
            put("ctaText", r.outroConfig.ctaText)
            put("signatureFont", r.outroConfig.signatureFont.name)
          })
          put("pip", JSONObject().apply {
            put("enabled", r.pipConfig.enabled)
            put("uri", r.pipConfig.imageUriString ?: "")
            put("corner", r.pipConfig.corner.name)
            put("size", r.pipConfig.size.name)
          })
          put("audio", JSONObject().apply {
            put("asmrEnabled", r.audioConfig.enableToolSpecificAsmr)
            put("asmrVol", r.audioConfig.asmrVolume.toDouble())
            put("musicUri", r.audioConfig.customMusicUriString ?: "")
            put("musicName", r.audioConfig.customMusicName ?: "")
            put("musicVol", r.audioConfig.musicVolume.toDouble())
            put("musicFade", r.audioConfig.enableMusicFadeOut)
          })
          put("thumb", JSONObject().apply {
            put("enabled", r.thumbnailTextConfig.enabled)
            put("text", r.thumbnailTextConfig.text)
            put("position", r.thumbnailTextConfig.position.name)
            put("style", r.thumbnailTextConfig.style.name)
          })
        })

        val strokesArr = JSONArray()
        for (stroke in snapshot.strokes) {
          strokesArr.put(DraftSerializer.encodeStroke(stroke))
        }
        put("strokes", strokesArr)
        if (snapshot.timelineEvents.isNotEmpty()) {
          val evArr = JSONArray()
          for (ev in snapshot.timelineEvents) {
            evArr.put(DraftSerializer.encodeTimelineEvent(ev))
          }
          put("timelineEvents", evArr)
        }
      }

      val targetFile = snapshotFile(context)
      val tmpFile = snapshotTempFile(context)
      tmpFile.writeText(root.toString())
      if (targetFile.exists()) targetFile.delete()
      if (!tmpFile.renameTo(targetFile)) {
        targetFile.writeText(root.toString())
        tmpFile.delete()
      }
      prefs(context).edit()
        .putBoolean(KEY_IN_PROGRESS, true)
        .putString(KEY_JOB_STATE, STATE_IN_PROGRESS)
        .putString(KEY_JOB_ID, "${snapshot.startedAtMs}")
        .putString(KEY_DRAFT_TITLE, snapshot.draftTitle)
        .putInt(KEY_LAST_PROGRESS_PCT, 0)
        .putString(KEY_LAST_STATUS_TEXT, "শুরু হচ্ছে...")
        .remove(KEY_PENDING_MEDIA_URI)
        .putLong(KEY_UPDATED_AT_MS, System.currentTimeMillis())
        .commit()
    } catch (t: Throwable) {
      Log.e("ExportSnapshotStore", "saveInProgress failed to write snapshot", t)
      // Keep app safe even if cache disk is temporarily tight
      try {
        prefs(context).edit()
          .putBoolean(KEY_IN_PROGRESS, true)
          .putString(KEY_JOB_STATE, STATE_IN_PROGRESS)
          .putString(KEY_DRAFT_TITLE, snapshot.draftTitle)
          .putLong(KEY_UPDATED_AT_MS, System.currentTimeMillis())
          .commit()
      } catch (pt: Throwable) {
        Log.e("ExportSnapshotStore", "saveInProgress prefs fallback failed", pt)
      }
    }
  }

  fun updateCheckpoint(context: Context, progressPct: Int, statusText: String) {
    try {
      prefs(context).edit()
        .putInt(KEY_LAST_PROGRESS_PCT, progressPct.coerceIn(0, 100))
        .putString(KEY_LAST_STATUS_TEXT, statusText)
        .putLong(KEY_UPDATED_AT_MS, System.currentTimeMillis())
        .apply()
    } catch (t: Throwable) {
      Log.e("ExportSnapshotStore", "updateCheckpoint failed", t)
    }
  }

  fun savePendingMediaUri(context: Context, uriString: String) {
    try {
      prefs(context).edit()
        .putString(KEY_PENDING_MEDIA_URI, uriString)
        .putLong(KEY_UPDATED_AT_MS, System.currentTimeMillis())
        .commit()
    } catch (t: Throwable) {
      Log.e("ExportSnapshotStore", "savePendingMediaUri failed", t)
    }
  }

  fun clearPendingMediaUri(context: Context) {
    try {
      prefs(context).edit().remove(KEY_PENDING_MEDIA_URI).apply()
    } catch (t: Throwable) {
      Log.e("ExportSnapshotStore", "clearPendingMediaUri failed", t)
    }
  }

  fun deleteOrphanedPendingMedia(context: Context) {
    try {
      val uriStr = prefs(context).getString(KEY_PENDING_MEDIA_URI, null) ?: return
      if (uriStr.isNotBlank()) {
        try {
          context.applicationContext.contentResolver.delete(android.net.Uri.parse(uriStr), null, null)
        } catch (dt: Throwable) {
          Log.e("ExportSnapshotStore", "deleteOrphanedPendingMedia delete failed", dt)
        }
      }
    } catch (t: Throwable) {
      Log.e("ExportSnapshotStore", "deleteOrphanedPendingMedia lookup failed", t)
    } finally {
      clearPendingMediaUri(context)
    }
  }

  fun hasOrphanedExport(context: Context): Boolean {
    return try {
      val p = prefs(context)
      val state = p.getString(KEY_JOB_STATE, null)
      if (state != null) {
        state == STATE_IN_PROGRESS
      } else {
        p.getBoolean(KEY_IN_PROGRESS, false)
      }
    } catch (t: Throwable) {
      Log.e("ExportSnapshotStore", "hasOrphanedExport failed", t)
      false
    }
  }

  fun loadOrphanedTitle(context: Context): String {
    return try {
      prefs(context).getString(KEY_DRAFT_TITLE, null)?.ifBlank { null } ?: "আগের ভিডিও"
    } catch (t: Throwable) {
      Log.e("ExportSnapshotStore", "loadOrphanedTitle failed", t)
      "আগের ভিডিও"
    }
  }

  fun loadLastCheckpointPct(context: Context): Int {
    return try {
      prefs(context).getInt(KEY_LAST_PROGRESS_PCT, 0).coerceIn(0, 100)
    } catch (t: Throwable) {
      Log.e("ExportSnapshotStore", "loadLastCheckpointPct failed", t)
      0
    }
  }

  fun loadRecoverySnapshot(context: Context): ImmutableExportSnapshot? {
    val file = snapshotFile(context)
    if (!file.exists()) return null
    return try {
      val root = JSONObject(file.readText())
      val bgPath = root.optString("bgPath", "")
      val bgBmp = if (bgPath.isNotBlank()) {
        val f = File(bgPath)
        if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
      } else null

      val wmObj = root.optJSONObject("wm")
      val fxObj = root.optJSONObject("fx")
      val rObj = root.optJSONObject("reel")
      val hObj = rObj?.optJSONObject("hook")
      val oObj = rObj?.optJSONObject("outro")
      val pObj = rObj?.optJSONObject("pip")
      val aObj = rObj?.optJSONObject("audio")
      val tObj = rObj?.optJSONObject("thumb")

      val strokesArr = root.optJSONArray("strokes") ?: JSONArray()
      val strokes = ArrayList<PencilStroke>(strokesArr.length())
      for (i in 0 until strokesArr.length()) {
        val sObj = strokesArr.optJSONObject(i) ?: continue
        strokes.add(DraftSerializer.decodeStroke(sObj))
      }
      val evArr = root.optJSONArray("timelineEvents") ?: JSONArray()
      val timelineEvents = ArrayList<TimelineLayerEvent>(evArr.length())
      for (i in 0 until evArr.length()) {
        val eObj = evArr.optJSONObject(i) ?: continue
        DraftSerializer.decodeTimelineEvent(eObj)?.let { timelineEvents.add(it) }
      }

      ImmutableExportSnapshot(
        draftTitle = root.optString("draftTitle", "আঁকিবুঁকি ভিডিও"),
        layerName = root.optString("layerName", "লেয়ার"),
        strokes = strokes,
        canvasSize = CanvasSize(
          name = root.optString("canvasName", "9:16"),
          width = root.optDouble("canvasWidth", 1080.0).toFloat(),
          height = root.optDouble("canvasHeight", 1920.0).toFloat(),
          description = root.optString("canvasDescription", "")
        ),
        canvasColorArgb = root.optInt("canvasColorArgb", android.graphics.Color.WHITE),
        paperTexture = enumOrDefault(root.optString("paperTexture", null), PaperTextureType.COLD_PRESS),
        bgBitmapCopy = bgBmp,
        includePenAnimation = root.optBoolean("includePenAnimation", true),
        penScale = root.optDouble("penScale", 1.0).toFloat(),
        penAngle = root.optDouble("penAngle", 318.0).toFloat(),
        penStyle = enumOrDefault(root.optString("penStyle", null), PenStyle.DIGITAL_STYLUS),
        autoMatchBrushTool = root.optBoolean("autoMatchBrushTool", true),
        speedMultiplier = root.optDouble("speedMultiplier", 1.0).toFloat(),
        includeAsmrAudio = root.optBoolean("includeAsmrAudio", true),
        watermarkConfig = WatermarkConfig(
          enabled = wmObj?.optBoolean("enabled", false) ?: false,
          text = wmObj?.optString("text", "") ?: "",
          position = enumOrDefault(wmObj?.optString("position", null), WatermarkPosition.BOTTOM_RIGHT),
          opacity = wmObj?.optDouble("opacity", 0.85)?.toFloat() ?: 0.85f
        ),
        cameraMode = enumOrDefault(root.optString("cameraMode", null), ExportCameraMode.CINEMATIC_SMART),
        studioEffects = StudioExportEffects(
          deskStyle = enumOrDefault(fxObj?.optString("deskStyle", null), StudioDeskStyle.WARM_WOOD),
          enableStudioLighting = fxObj?.optBoolean("lighting", true) ?: true,
          enableWetInkSheen = fxObj?.optBoolean("wetSheen", true) ?: true,
          enableDynamicHandShadow = fxObj?.optBoolean("handShadow", true) ?: true,
          enablePaperParallax = fxObj?.optBoolean("parallax", true) ?: true,
          enableAnimatedDeskProps = fxObj?.optBoolean("deskProps", true) ?: true,
          colorGrade = enumOrDefault(fxObj?.optString("colorGrade", null), VideoColorGrade.ORIGINAL)
        ),
        reelConfig = ReelExportPackage(
          durationPreset = enumOrDefault(rObj?.optString("durationPreset", null), TargetDurationPreset.REEL_30S),
          hookConfig = ReelHookConfig(
            enableFinalFlashHook = hObj?.optBoolean("flash", true) ?: true,
            enableTitleOverlay = hObj?.optBoolean("titleEnabled", false) ?: false,
            titleText = hObj?.optString("titleText", "") ?: "",
            titleFont = enumOrDefault(hObj?.optString("titleFont", null), OverlayFontStyle.HIND_SILIGURI),
            hookStyle = enumOrDefault(hObj?.optString("hookStyle", null), HookStyle.FINAL_FLASH),
            questionText = hObj?.optString("questionText", "শেষে কী হবে, দেখুন!") ?: "শেষে কী হবে, দেখুন!",
            enableLoopEnding = hObj?.optBoolean("loopEnding", false) ?: false
          ),
          outroConfig = OutroCardConfig(
            enabled = oObj?.optBoolean("enabled", true) ?: true,
            artistName = oObj?.optString("artistName", "Art by Mahfuj") ?: "Art by Mahfuj",
            socialHandle = oObj?.optString("socialHandle", "@mahfujdrawing") ?: "@mahfujdrawing",
            ctaText = oObj?.optString("ctaText", "ফলো করুন") ?: "ফলো করুন",
            signatureFont = enumOrDefault(oObj?.optString("signatureFont", null), OverlayFontStyle.DANCING_SCRIPT)
          ),
          pipConfig = ReferencePipConfig(
            enabled = pObj?.optBoolean("enabled", false) ?: false,
            imageUriString = pObj?.optString("uri", "")?.ifBlank { null },
            corner = enumOrDefault(pObj?.optString("corner", null), PipCorner.TOP_RIGHT),
            size = enumOrDefault(pObj?.optString("size", null), PipSize.SMALL)
          ),
          audioConfig = StudioAudioConfig(
            enableToolSpecificAsmr = aObj?.optBoolean("asmrEnabled", true) ?: true,
            asmrVolume = aObj?.optDouble("asmrVol", 0.85)?.toFloat() ?: 0.85f,
            customMusicUriString = aObj?.optString("musicUri", "")?.ifBlank { null },
            customMusicName = aObj?.optString("musicName", "")?.ifBlank { null },
            musicVolume = aObj?.optDouble("musicVol", 0.55)?.toFloat() ?: 0.55f,
            enableMusicFadeOut = aObj?.optBoolean("musicFade", true) ?: true
          ),
          finalHoldMotion = enumOrDefault(rObj?.optString("finalHoldMotion", null), FinalHoldMotionStyle.CINEMATIC_ZOOM_IN),
          enableSpeedRamp = rObj?.optBoolean("enableSpeedRamp", true) ?: true,
          enableLightSweepReveal = rObj?.optBoolean("enableLightSweep", true) ?: true,
          saveCoverThumbnail = rObj?.optBoolean("saveCover", true) ?: true,
          showSafeZoneGuide = rObj?.optBoolean("safeZone", false) ?: false,
          resolution = enumOrDefault(rObj?.optString("resolution", null), VideoResolution.FULL_HD_1080P),
          thumbnailTextConfig = ThumbnailTextConfig(
            enabled = tObj?.optBoolean("enabled", false) ?: false,
            text = tObj?.optString("text", "") ?: "",
            position = enumOrDefault(tObj?.optString("position", null), ThumbnailPosition.BOTTOM),
            style = enumOrDefault(tObj?.optString("style", null), ThumbnailStyle.DARK)
          )
        ),
        durationLabel = root.optString("durationLabel", ""),
        startedAtMs = root.optLong("startedAtMs", System.currentTimeMillis()),
        timelineEvents = timelineEvents,
        draftId = root.optString("draftId", "").ifBlank { null },
        takeId = root.optString("takeId", "").ifBlank { null },
        boardConfig = DraftSerializer.decodeBoardConfig(root.optJSONObject("boardConfig")),
        customHandConfig = root.optJSONObject("customHand")?.let { ch ->
          com.example.model.CustomHandPhotoConfig(
            chalkPhotoPath = ch.optString("chalkPath", "").ifBlank { null },
            markerPhotoPath = ch.optString("markerPath", "").ifBlank { null },
            chalkScale = ch.optDouble("chalkScale", 1.0).toFloat().coerceIn(0.45f, 2.2f),
            chalkTipX = ch.optDouble("chalkTipX", 0.16).toFloat().coerceIn(0f, 1f),
            chalkTipY = ch.optDouble("chalkTipY", 0.14).toFloat().coerceIn(0f, 1f),
            markerScale = ch.optDouble("markerScale", 1.0).toFloat().coerceIn(0.45f, 2.2f),
            markerTipX = ch.optDouble("markerTipX", 0.14).toFloat().coerceIn(0f, 1f),
            markerTipY = ch.optDouble("markerTipY", 0.12).toFloat().coerceIn(0f, 1f)
          )
        }
      )
    } catch (_: Exception) {
      null
    }
  }

  fun clear(context: Context, terminalState: String = STATE_IDLE) {
    try {
      prefs(context).edit()
        .putBoolean(KEY_IN_PROGRESS, false)
        .putString(KEY_JOB_STATE, terminalState)
        .remove(KEY_DRAFT_TITLE)
        .remove(KEY_LAST_PROGRESS_PCT)
        .remove(KEY_LAST_STATUS_TEXT)
        .remove(KEY_PENDING_MEDIA_URI)
        .putLong(KEY_UPDATED_AT_MS, System.currentTimeMillis())
        .commit()
    } catch (t: Throwable) {
      Log.e("ExportSnapshotStore", "clear prefs failed", t)
    }
    try { snapshotFile(context).delete() } catch (_: Throwable) {}
    try { snapshotTempFile(context).delete() } catch (_: Throwable) {}
    try { bgFile(context).delete() } catch (_: Throwable) {}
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
