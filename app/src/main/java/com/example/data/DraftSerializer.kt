package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import com.example.model.CanvasSize
import com.example.model.Layer
import com.example.model.LayerType
import com.example.model.PaperTextureType
import com.example.model.PencilStroke
import com.example.model.ShapeType
import com.example.model.StrokePoint
import com.example.model.TracingFontStyle
import com.example.ui.GalleryExporter
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/**
 * Snapshot of an entire drawing project that can be saved to disk and restored losslessly.
 */
data class DraftSnapshot(
  val draftId: String,
  val title: String,
  val canvasSize: CanvasSize,
  val canvasBackgroundColor: Color,
  val paperTexture: PaperTextureType,
  val layers: List<Layer>,
  val activeLayerId: String,
  val recTargetLayerId: String,
  val recordedStrokes: List<PencilStroke>,
  val timelineEvents: List<com.example.model.TimelineLayerEvent> = emptyList(),
  val boardConfig: com.example.model.BoardLessonConfig? = null
)

/**
 * Fast, reflection-free JSON serializer & thumbnail generator for drawing drafts.
 */
object DraftSerializer {

  fun encodeToJson(snapshot: DraftSnapshot, assetsDir: File): String {
    val root = JSONObject()
    root.put("draftId", snapshot.draftId)
    root.put("title", snapshot.title)
    root.put("canvasName", snapshot.canvasSize.name)
    root.put("canvasWidth", snapshot.canvasSize.width.toDouble())
    root.put("canvasHeight", snapshot.canvasSize.height.toDouble())
    root.put("canvasDescription", snapshot.canvasSize.description)
    root.put("canvasBgColor", snapshot.canvasBackgroundColor.toArgb())
    root.put("paperTexture", snapshot.paperTexture.name)
    root.put("activeLayerId", snapshot.activeLayerId)
    root.put("recTargetLayerId", snapshot.recTargetLayerId)

    val layersArr = JSONArray()
    for (layer in snapshot.layers) {
      val obj = JSONObject()
      obj.put("id", layer.id)
      obj.put("name", layer.name)
      obj.put("type", layer.type.name)
      obj.put("visible", layer.visible)
      obj.put("locked", layer.locked)
      obj.put("opacity", layer.opacity.toDouble())
      obj.put("isRecTarget", layer.isRecTarget)
      obj.put("isAlphaLocked", layer.isAlphaLocked)
      obj.put("isClippingMask", layer.isClippingMask)
      obj.put("blendMode", layer.blendMode.name)
      // Phase 2 layer metadata
      obj.put("isGroup", layer.isGroup)
      layer.parentGroupId?.let { obj.put("parentGroupId", it) }
      obj.put("isGroupExpanded", layer.isGroupExpanded)
      layer.labelColorHex?.let { obj.put("labelColorHex", it) }
      obj.put("isScannedLayer", layer.isScannedLayer)
      obj.put("isTracingReference", layer.isTracingReference)
      obj.put("includeRefInExport", layer.includeRefInExport)
      obj.put("addedAtMs", layer.addedAtMs)
      if (!layer.adjustment.isIdentity) {
        obj.put("adj", encodeAdjustment(layer.adjustment))
      }

      // Persist image layer bitmap locally so reopening draft always restores it
      if (layer.type == LayerType.IMAGE && layer.imageBitmap != null) {
        val ext = if (layer.isScannedLayer) "png" else "png"
        val imgFile = File(assetsDir, "${snapshot.draftId}_layer_${layer.id}.$ext")
        try {
          if (!imgFile.exists() || layer.isScannedLayer) {
            FileOutputStream(imgFile).use { out ->
              layer.imageBitmap!!.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 90, out)
            }
          }
          obj.put("localImagePath", imgFile.absolutePath)
        } catch (_: Exception) {}
      }
      obj.put("imageOriginalWidth", layer.imageOriginalWidth.toDouble())
      obj.put("imageOriginalHeight", layer.imageOriginalHeight.toDouble())
      obj.put("imageOffsetX", layer.imageOffsetX.toDouble())
      obj.put("imageOffsetY", layer.imageOffsetY.toDouble())
      obj.put("imageScale", layer.imageScale.toDouble())
      obj.put("imageRotation", layer.imageRotation.toDouble())

      // Text / Tracing guide
      obj.put("text", layer.text)
      obj.put("textColor", layer.textColor.toArgb())
      obj.put("textSize", layer.textSize.toDouble())
      obj.put("textFontStyle", layer.textFontStyle.name)
      obj.put("isTracingGuide", layer.isTracingGuide)
      obj.put("textLineSpacing", layer.textLineSpacing.toDouble())
      obj.put("textAlignCenter", layer.textAlignCenter)
      obj.put("textOffsetX", layer.textOffsetX.toDouble())
      obj.put("textOffsetY", layer.textOffsetY.toDouble())
      obj.put("isOutlineMode", layer.isOutlineMode)
      obj.put("showBaselineGuide", layer.showBaselineGuide)

      // Shape
      obj.put("shapeType", layer.shapeType.name)
      obj.put("shapeFill", layer.shapeFill.toArgb())
      obj.put("shapeStroke", layer.shapeStroke.toArgb())

      // Background
      obj.put("backgroundColor", layer.backgroundColor.toArgb())
      obj.put("paperTexture", layer.paperTexture.name)
      if (layer.type == LayerType.BACKGROUND && layer.backgroundImageBitmap != null) {
        val bgFile = File(assetsDir, "${snapshot.draftId}_bg.png")
        try {
          if (!bgFile.exists()) {
            FileOutputStream(bgFile).use { out ->
              layer.backgroundImageBitmap!!.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 88, out)
            }
          }
          obj.put("localBgImagePath", bgFile.absolutePath)
        } catch (_: Exception) {}
      }
      layer.backgroundImageUri?.let { obj.put("backgroundImageUri", it) }

      // Transform
      obj.put("offsetX", layer.offsetX.toDouble())
      obj.put("offsetY", layer.offsetY.toDouble())
      obj.put("width", layer.width.toDouble())
      obj.put("height", layer.height.toDouble())
      obj.put("scale", layer.scale.toDouble())
      obj.put("rotation", layer.rotation.toDouble())

      // Strokes
      val strokesArr = JSONArray()
      for (stroke in layer.strokes) {
        strokesArr.put(encodeStroke(stroke))
      }
      obj.put("strokes", strokesArr)
      layersArr.put(obj)
    }
    root.put("layers", layersArr)

    val recArr = JSONArray()
    for (stroke in snapshot.recordedStrokes) {
      recArr.put(encodeStroke(stroke))
    }
    root.put("recordedStrokes", recArr)

    if (snapshot.timelineEvents.isNotEmpty()) {
      val evArr = JSONArray()
      for (ev in snapshot.timelineEvents) {
        evArr.put(encodeTimelineEvent(ev))
      }
      root.put("timelineEvents", evArr)
    }
    snapshot.boardConfig?.let { bc ->
      root.put("boardConfig", encodeBoardConfig(bc))
    }
    return root.toString()
  }

  fun encodeBoardConfig(bc: com.example.model.BoardLessonConfig): JSONObject = JSONObject().apply {
    put("template", bc.template.name)
    put("seriesTitle", bc.seriesTitle)
    put("showBookNameProp", bc.showBookNameProp)
    put("bookName", bc.bookName)
    put("showHand", bc.showHand)
    put("showSubtitles", bc.showSubtitles)
    put("subtitleSize", bc.subtitleSize.name)
    put("highlightCurrentWord", bc.highlightCurrentWord)
    put("activePageIndex", bc.activePageIndex)
    bc.voiceAudioPath?.let { put("voiceAudioPath", it) }
    put("voiceDurationMs", bc.voiceDurationMs)
    put("voiceVolume", bc.voiceVolume.toDouble())
    if (bc.pages.isNotEmpty()) {
      val pagesArr = JSONArray()
      bc.pages.forEach { page ->
        pagesArr.put(JSONObject().apply {
          put("id", page.id)
          put("label", page.label)
          put("bgColor", page.backgroundColorArgb)
          put("createdAtMs", page.createdAtMs)
          val stArr = JSONArray()
          page.strokes.forEach { stArr.put(encodeStroke(it)) }
          put("strokes", stArr)
        })
      }
      put("pages", pagesArr)
    }
    if (bc.subtitles.isNotEmpty()) {
      val subsArr = JSONArray()
      bc.subtitles.forEach { sub ->
        subsArr.put(JSONObject().apply {
          put("id", sub.id)
          put("text", sub.text)
          put("startMs", sub.startMs)
          sub.endMs?.let { put("endMs", it) }
        })
      }
      put("subtitles", subsArr)
    }
    if (bc.boardActions.isNotEmpty()) {
      val actArr = JSONArray()
      bc.boardActions.forEach { act ->
        actArr.put(JSONObject().apply {
          put("id", act.id)
          put("type", act.type.name)
          put("fromPage", act.fromPageIndex)
          put("toPage", act.toPageIndex)
          put("ts", act.timestampMs)
          put("dur", act.durationMs)
        })
      }
      put("boardActions", actArr)
    }
  }

  fun decodeBoardConfig(obj: JSONObject?): com.example.model.BoardLessonConfig? {
    if (obj == null) return null
    val template = com.example.model.BoardTemplateType.fromNameOrNone(obj.optString("template", null))
    val subSize = com.example.model.BoardSubtitleSize.fromNameOrDefault(obj.optString("subtitleSize", null))
    val pagesArr = obj.optJSONArray("pages")
    val pages = buildList {
      if (pagesArr != null) {
        for (i in 0 until pagesArr.length()) {
          val po = pagesArr.optJSONObject(i) ?: continue
          val stArr = po.optJSONArray("strokes") ?: JSONArray()
          val pStrokes = ArrayList<PencilStroke>(stArr.length())
          for (s in 0 until stArr.length()) {
            stArr.optJSONObject(s)?.let { pStrokes.add(decodeStroke(it)) }
          }
          add(
            com.example.model.BoardPage(
              id = po.optString("id", java.util.UUID.randomUUID().toString()),
              label = po.optString("label", "পেজ ${com.example.model.toBanglaBoardDigits(i + 1)}"),
              strokes = pStrokes,
              backgroundColorArgb = po.optInt("bgColor", template.boardSurfaceColorArgb),
              createdAtMs = po.optLong("createdAtMs", 0L)
            )
          )
        }
      }
    }
    val subsArr = obj.optJSONArray("subtitles")
    val subtitles = buildList {
      if (subsArr != null) {
        for (i in 0 until subsArr.length()) {
          val so = subsArr.optJSONObject(i) ?: continue
          add(
            com.example.model.SubtitleLine(
              id = so.optString("id", java.util.UUID.randomUUID().toString()),
              text = so.optString("text", ""),
              startMs = so.optLong("startMs", 0L),
              endMs = if (so.has("endMs") && !so.isNull("endMs")) so.optLong("endMs") else null
            )
          )
        }
      }
    }
    val actArr = obj.optJSONArray("boardActions")
    val actions = buildList {
      if (actArr != null) {
        for (i in 0 until actArr.length()) {
          val ao = actArr.optJSONObject(i) ?: continue
          val actType = try {
            com.example.model.BoardTimelineActionType.valueOf(ao.optString("type", ""))
          } catch (_: Exception) { continue }
          add(
            com.example.model.BoardTimelineAction(
              id = ao.optString("id", java.util.UUID.randomUUID().toString()),
              type = actType,
              fromPageIndex = ao.optInt("fromPage", 0),
              toPageIndex = ao.optInt("toPage", 0),
              timestampMs = ao.optLong("ts", 0L),
              durationMs = ao.optLong("dur", 650L)
            )
          )
        }
      }
    }
    val rawVoicePath = if (obj.has("voiceAudioPath") && !obj.isNull("voiceAudioPath")) {
      obj.optString("voiceAudioPath").ifBlank { null }
    } else null
    return com.example.model.BoardLessonConfig(
      template = template,
      seriesTitle = obj.optString("seriesTitle", ""),
      showBookNameProp = obj.optBoolean("showBookNameProp", false),
      bookName = obj.optString("bookName", ""),
      showHand = obj.optBoolean("showHand", true),
      showSubtitles = obj.optBoolean("showSubtitles", true),
      subtitleSize = subSize,
      highlightCurrentWord = obj.optBoolean("highlightCurrentWord", true),
      pages = pages,
      activePageIndex = obj.optInt("activePageIndex", 0).coerceIn(0, (pages.size - 1).coerceAtLeast(0)),
      subtitles = subtitles,
      voiceAudioPath = rawVoicePath,
      voiceDurationMs = obj.optLong("voiceDurationMs", 0L),
      voiceVolume = obj.optDouble("voiceVolume", 1.0).toFloat().coerceIn(0f, 1.5f),
      boardActions = actions
    )
  }

  fun encodeTimelineEvent(ev: com.example.model.TimelineLayerEvent): JSONObject = JSONObject().apply {
    put("id", ev.id)
    put("type", ev.type.name)
    put("layerId", ev.layerId)
    put("ts", ev.timestampMs)
    put("dur", ev.durationMs)
    ev.adjustment?.let { put("adj", encodeAdjustment(it)) }
    ev.previousAdjustment?.let { put("prevAdj", encodeAdjustment(it)) }
    ev.visible?.let { put("vis", it) }
    ev.opacity?.let { put("op", it.toDouble()) }
    ev.previousOpacity?.let { put("prevOp", it.toDouble()) }
    ev.blendMode?.let { put("blend", it.name) }
    if (ev.strokeIds.isNotEmpty()) {
      put("sids", JSONArray(ev.strokeIds))
    }
  }

  private fun encodeAdjustment(a: com.example.model.LayerAdjustmentParams): JSONObject = JSONObject().apply {
    put("b", a.brightness.toDouble())
    put("c", a.contrast.toDouble())
    put("h", a.hueShiftDeg.toDouble())
    put("s", a.saturation.toDouble())
    put("ge", a.grayscaleEnabled)
    put("ga", a.grayscaleAmount.toDouble())
    put("inv", a.invert)
    put("bl", a.blurRadius.toDouble())
    put("sh", a.sharpenAmount.toDouble())
  }

  private fun decodeAdjustment(o: JSONObject?): com.example.model.LayerAdjustmentParams {
    if (o == null) return com.example.model.LayerAdjustmentParams()
    return com.example.model.LayerAdjustmentParams(
      brightness = o.optDouble("b", 0.0).toFloat(),
      contrast = o.optDouble("c", 0.0).toFloat(),
      hueShiftDeg = o.optDouble("h", 0.0).toFloat(),
      saturation = o.optDouble("s", 0.0).toFloat(),
      grayscaleEnabled = o.optBoolean("ge", false),
      grayscaleAmount = o.optDouble("ga", 1.0).toFloat(),
      invert = o.optBoolean("inv", false),
      blurRadius = o.optDouble("bl", 0.0).toFloat(),
      sharpenAmount = o.optDouble("sh", 0.0).toFloat()
    ).sanitize()
  }

  internal fun encodeStroke(stroke: PencilStroke): JSONObject {
    val sObj = JSONObject()
    sObj.put("id", stroke.id)
    sObj.put("color", stroke.color.toArgb())
    sObj.put("width", stroke.width.toDouble())
    sObj.put("opacity", stroke.opacity.toDouble())
    sObj.put("pencilGrade", stroke.pencilGrade)
    sObj.put("isEraser", stroke.isEraser)
    sObj.put("startTimeMs", stroke.startTimeMs)
    stroke.pasteRevealGroupId?.let { sObj.put("pasteGrp", it) }
    if (stroke.pasteTimestampMs != 0L) sObj.put("pasteTs", stroke.pasteTimestampMs)
    if (stroke.deliberatePauseBeforeMs > 0L) sObj.put("pauseBeforeMs", stroke.deliberatePauseBeforeMs)
    if (stroke.isVisibleEraser) sObj.put("visEraser", true)
    stroke.eraserStyle?.let { sObj.put("eraserStyle", it) }
    stroke.taperStartOverride?.let { sObj.put("taperStartOvr", it.toDouble()) }
    stroke.taperEndOverride?.let { sObj.put("taperEndOvr", it.toDouble()) }
    stroke.toothOverride?.let { sObj.put("toothOvr", it.toDouble()) }
    stroke.buildupOverride?.let { sObj.put("buildupOvr", it.toDouble()) }
    stroke.brushSnapshot?.let { snap ->
      sObj.put("brushSnap", com.example.ui.CustomBrushManager.encodeBrushSnapshot(snap))
    }
    stroke.fillOp?.let { fop ->
      val fObj = JSONObject().apply {
        put("kind", fop.kind.name)
        put("sw", fop.sourceWidth.toDouble())
        put("sh", fop.sourceHeight.toDouble())
        put("tx", fop.tapX.toDouble())
        put("ty", fop.tapY.toDouble())
        fop.maskPngBase64?.let { put("mask", it) }
        put("gType", fop.gradientType.name)
        put("gsx", fop.gradStartX.toDouble())
        put("gsy", fop.gradStartY.toDouble())
        put("gex", fop.gradEndX.toDouble())
        put("gey", fop.gradEndY.toDouble())
        put("alphaLock", fop.respectAlphaLock)
        if (fop.gradStops.isNotEmpty()) {
          val stopsArr = JSONArray()
          fop.gradStops.forEach { st ->
            stopsArr.put(JSONObject().apply {
              put("p", st.position.toDouble())
              put("c", st.colorArgb)
            })
          }
          put("stops", stopsArr)
        }
        if (fop.clipPolygon.isNotEmpty()) {
          val polyArr = JSONArray()
          fop.clipPolygon.forEach { pt ->
            polyArr.put(pt.x.toDouble())
            polyArr.put(pt.y.toDouble())
          }
          put("clipPoly", polyArr)
        }
      }
      sObj.put("fillOp", fObj)
    }

    // Compact flat numeric array [x, y, pressure, ts, ...] keeps JSON small and blazingly fast
    val ptsArr = JSONArray()
    for (pt in stroke.points) {
      ptsArr.put(pt.offset.x.toDouble())
      ptsArr.put(pt.offset.y.toDouble())
      ptsArr.put(pt.pressure.toDouble())
      ptsArr.put(pt.timestampMs)
    }
    sObj.put("pts", ptsArr)
    return sObj
  }

  fun decodeFromJson(json: String): DraftSnapshot {
    val root = JSONObject(json)
    val draftId = root.getString("draftId")
    val title = root.optString("title", "Untitled Sketch")
    val canvasSize = CanvasSize(
      name = root.optString("canvasName", "মোবাইল / রিল (Story)"),
      width = root.optDouble("canvasWidth", 1080.0).toFloat(),
      height = root.optDouble("canvasHeight", 1920.0).toFloat(),
      description = root.optString("canvasDescription", "")
    )
    val canvasBgColor = Color(root.optInt("canvasBgColor", android.graphics.Color.WHITE))
    val paperTexture = try {
      PaperTextureType.valueOf(root.optString("paperTexture", PaperTextureType.COLD_PRESS.name))
    } catch (_: Exception) {
      PaperTextureType.COLD_PRESS
    }

    val layersArr = root.optJSONArray("layers") ?: JSONArray()
    val layers = ArrayList<Layer>(layersArr.length())
    for (i in 0 until layersArr.length()) {
      val obj = layersArr.getJSONObject(i)
      val type = try {
        LayerType.valueOf(obj.optString("type", LayerType.DRAWING.name))
      } catch (_: Exception) {
        LayerType.DRAWING
      }
      val fontStyle = try {
        TracingFontStyle.valueOf(obj.optString("textFontStyle", TracingFontStyle.HIND_SILIGURI.name))
      } catch (_: Exception) {
        TracingFontStyle.HIND_SILIGURI
      }
      val shapeType = try {
        ShapeType.valueOf(obj.optString("shapeType", ShapeType.RECTANGLE.name))
      } catch (_: Exception) {
        ShapeType.RECTANGLE
      }
      val layerPaperTex = try {
        PaperTextureType.valueOf(obj.optString("paperTexture", paperTexture.name))
      } catch (_: Exception) {
        paperTexture
      }

      val layer = Layer(
        id = obj.getString("id"),
        name = obj.optString("name", "Layer"),
        type = type,
        visible = obj.optBoolean("visible", true),
        locked = obj.optBoolean("locked", false),
        opacity = obj.optDouble("opacity", 1.0).toFloat(),
        isRecTarget = obj.optBoolean("isRecTarget", false),
        imageOriginalWidth = obj.optDouble("imageOriginalWidth", 0.0).toFloat(),
        imageOriginalHeight = obj.optDouble("imageOriginalHeight", 0.0).toFloat(),
        imageOffsetX = obj.optDouble("imageOffsetX", 0.0).toFloat(),
        imageOffsetY = obj.optDouble("imageOffsetY", 0.0).toFloat(),
        imageScale = obj.optDouble("imageScale", 1.0).toFloat(),
        imageRotation = obj.optDouble("imageRotation", 0.0).toFloat(),
        text = obj.optString("text", ""),
        textColor = Color(obj.optInt("textColor", 0xFF0F172A.toInt())),
        textSize = obj.optDouble("textSize", 108.0).toFloat(),
        textFontStyle = fontStyle,
        isTracingGuide = obj.optBoolean("isTracingGuide", true),
        textLineSpacing = obj.optDouble("textLineSpacing", 1.42).toFloat(),
        textAlignCenter = obj.optBoolean("textAlignCenter", true),
        textOffsetX = obj.optDouble("textOffsetX", 0.0).toFloat(),
        textOffsetY = obj.optDouble("textOffsetY", 0.0).toFloat(),
        isOutlineMode = obj.optBoolean("isOutlineMode", false),
        showBaselineGuide = obj.optBoolean("showBaselineGuide", false),
        shapeType = shapeType,
        shapeFill = Color(obj.optInt("shapeFill", 0xFF3B82F6.toInt())),
        shapeStroke = Color(obj.optInt("shapeStroke", 0xFF1E293B.toInt())),
        backgroundColor = Color(obj.optInt("backgroundColor", android.graphics.Color.WHITE)),
        backgroundImageUri = if (obj.has("backgroundImageUri")) obj.optString("backgroundImageUri") else null,
        paperTexture = layerPaperTex,
        offsetX = obj.optDouble("offsetX", 0.0).toFloat(),
        offsetY = obj.optDouble("offsetY", 0.0).toFloat(),
        width = obj.optDouble("width", canvasSize.width.toDouble()).toFloat(),
        height = obj.optDouble("height", canvasSize.height.toDouble()).toFloat(),
        scale = obj.optDouble("scale", 1.0).toFloat(),
        rotation = obj.optDouble("rotation", 0.0).toFloat(),
        isAlphaLocked = obj.optBoolean("isAlphaLocked", false),
        isClippingMask = obj.optBoolean("isClippingMask", false),
        blendMode = try {
          com.example.model.LayerBlendMode.valueOf(
            obj.optString("blendMode", com.example.model.LayerBlendMode.NORMAL.name)
          )
        } catch (_: Exception) {
          com.example.model.LayerBlendMode.NORMAL
        },
        isGroup = obj.optBoolean("isGroup", false),
        parentGroupId = if (obj.has("parentGroupId") && !obj.isNull("parentGroupId")) obj.optString("parentGroupId").ifBlank { null } else null,
        isGroupExpanded = obj.optBoolean("isGroupExpanded", true),
        labelColorHex = if (obj.has("labelColorHex") && !obj.isNull("labelColorHex")) obj.optLong("labelColorHex") else null,
        adjustment = decodeAdjustment(obj.optJSONObject("adj")),
        isScannedLayer = obj.optBoolean("isScannedLayer", false),
        isTracingReference = obj.optBoolean("isTracingReference", false),
        includeRefInExport = obj.optBoolean("includeRefInExport", false),
        addedAtMs = obj.optLong("addedAtMs", 0L)
      )

      val localImgPath = obj.optString("localImagePath", "")
      if (localImgPath.isNotBlank()) {
        val f = File(localImgPath)
        if (f.exists()) {
          BitmapFactory.decodeFile(f.absolutePath)?.let { layer.imageBitmap = it.asImageBitmap() }
        }
      }

      val localBgPath = obj.optString("localBgImagePath", "")
      if (localBgPath.isNotBlank()) {
        val f = File(localBgPath)
        if (f.exists()) {
          BitmapFactory.decodeFile(f.absolutePath)?.let { layer.backgroundImageBitmap = it.asImageBitmap() }
        }
      }

      val strokesArr = obj.optJSONArray("strokes") ?: JSONArray()
      for (s in 0 until strokesArr.length()) {
        layer.strokes.add(decodeStroke(strokesArr.getJSONObject(s)))
      }
      layers.add(layer)
    }

    val recArr = root.optJSONArray("recordedStrokes") ?: JSONArray()
    val recorded = ArrayList<PencilStroke>(recArr.length())
    for (i in 0 until recArr.length()) {
      recorded.add(decodeStroke(recArr.getJSONObject(i)))
    }

    val evArr = root.optJSONArray("timelineEvents") ?: JSONArray()
    val events = ArrayList<com.example.model.TimelineLayerEvent>(evArr.length())
    for (i in 0 until evArr.length()) {
      val eo = evArr.optJSONObject(i) ?: continue
      decodeTimelineEvent(eo)?.let { events.add(it) }
    }

    return DraftSnapshot(
      draftId = draftId,
      title = title,
      canvasSize = canvasSize,
      canvasBackgroundColor = canvasBgColor,
      paperTexture = paperTexture,
      layers = layers,
      activeLayerId = root.optString("activeLayerId", layers.firstOrNull()?.id ?: ""),
      recTargetLayerId = root.optString("recTargetLayerId", layers.firstOrNull()?.id ?: ""),
      recordedStrokes = recorded,
      timelineEvents = events,
      boardConfig = decodeBoardConfig(root.optJSONObject("boardConfig"))
    )
  }

  internal fun decodeStroke(sObj: JSONObject): PencilStroke {
    val ptsArr = sObj.optJSONArray("pts") ?: JSONArray()
    val points = ArrayList<StrokePoint>(ptsArr.length() / 4)
    var idx = 0
    while (idx + 3 < ptsArr.length()) {
      val x = ptsArr.optDouble(idx, 0.0).toFloat()
      val y = ptsArr.optDouble(idx + 1, 0.0).toFloat()
      val pressure = ptsArr.optDouble(idx + 2, 0.5).toFloat()
      val ts = ptsArr.optLong(idx + 3, 0L)
      points.add(StrokePoint(Offset(x, y), pressure, ts))
      idx += 4
    }
    return PencilStroke(
      id = sObj.optString("id", java.util.UUID.randomUUID().toString()),
      points = points,
      color = Color(sObj.optInt("color", android.graphics.Color.BLACK)),
      width = sObj.optDouble("width", 4.0).toFloat(),
      opacity = sObj.optDouble("opacity", 1.0).toFloat(),
      pencilGrade = sObj.optString("pencilGrade", "2B"),
      isEraser = sObj.optBoolean("isEraser", false),
      startTimeMs = sObj.optLong("startTimeMs", 0L),
      pasteRevealGroupId = if (sObj.has("pasteGrp") && !sObj.isNull("pasteGrp")) sObj.optString("pasteGrp").ifBlank { null } else null,
      pasteTimestampMs = sObj.optLong("pasteTs", 0L),
      deliberatePauseBeforeMs = sObj.optLong("pauseBeforeMs", 0L),
      isVisibleEraser = sObj.optBoolean("visEraser", false),
      eraserStyle = if (sObj.has("eraserStyle") && !sObj.isNull("eraserStyle")) sObj.optString("eraserStyle").ifBlank { null } else null,
      taperStartOverride = if (sObj.has("taperStartOvr")) sObj.optDouble("taperStartOvr").toFloat() else null,
      taperEndOverride = if (sObj.has("taperEndOvr")) sObj.optDouble("taperEndOvr").toFloat() else null,
      toothOverride = if (sObj.has("toothOvr")) sObj.optDouble("toothOvr").toFloat() else null,
      buildupOverride = if (sObj.has("buildupOvr")) sObj.optDouble("buildupOvr").toFloat() else null,
      brushSnapshot = sObj.optJSONObject("brushSnap")?.let {
        com.example.ui.CustomBrushManager.decodeBrushSnapshot(it)
      },
      fillOp = sObj.optJSONObject("fillOp")?.let { fObj ->
        val kind = try {
          com.example.model.FillOpKind.valueOf(fObj.optString("kind", com.example.model.FillOpKind.FLOOD.name))
        } catch (_: Exception) {
          com.example.model.FillOpKind.FLOOD
        }
        val gType = try {
          com.example.model.GradientFillType.valueOf(fObj.optString("gType", com.example.model.GradientFillType.LINEAR.name))
        } catch (_: Exception) {
          com.example.model.GradientFillType.LINEAR
        }
        val stopsArr = fObj.optJSONArray("stops")
        val stops = buildList {
          if (stopsArr != null) {
            for (k in 0 until stopsArr.length()) {
              val so = stopsArr.optJSONObject(k) ?: continue
              add(com.example.model.GradientStopData(so.optDouble("p", 0.0).toFloat(), so.optInt("c", 0)))
            }
          }
        }
        val polyArr = fObj.optJSONArray("clipPoly")
        val poly = buildList {
          if (polyArr != null) {
            var k = 0
            while (k + 1 < polyArr.length()) {
              add(Offset(polyArr.optDouble(k, 0.0).toFloat(), polyArr.optDouble(k + 1, 0.0).toFloat()))
              k += 2
            }
          }
        }
        com.example.model.FillOperationData(
          kind = kind,
          sourceWidth = fObj.optDouble("sw", 1080.0).toFloat(),
          sourceHeight = fObj.optDouble("sh", 1920.0).toFloat(),
          tapX = fObj.optDouble("tx", 0.0).toFloat(),
          tapY = fObj.optDouble("ty", 0.0).toFloat(),
          maskPngBase64 = if (fObj.has("mask")) fObj.optString("mask") else null,
          gradientType = gType,
          gradStartX = fObj.optDouble("gsx", 0.0).toFloat(),
          gradStartY = fObj.optDouble("gsy", 0.0).toFloat(),
          gradEndX = fObj.optDouble("gex", 0.0).toFloat(),
          gradEndY = fObj.optDouble("gey", 0.0).toFloat(),
          gradStops = stops,
          clipPolygon = poly,
          respectAlphaLock = fObj.optBoolean("alphaLock", false)
        )
      }
    )
  }

  fun decodeTimelineEvent(eo: JSONObject): com.example.model.TimelineLayerEvent? {
    val evType = try {
      com.example.model.TimelineLayerEventType.valueOf(eo.optString("type", ""))
    } catch (_: Exception) {
      return null
    }
    val sidsArr = eo.optJSONArray("sids")
    val sids = buildList {
      if (sidsArr != null) {
        for (k in 0 until sidsArr.length()) add(sidsArr.optString(k))
      }
    }
    val blend = if (eo.has("blend")) {
      try {
        com.example.model.LayerBlendMode.valueOf(eo.optString("blend"))
      } catch (_: Exception) { null }
    } else null
    return com.example.model.TimelineLayerEvent(
      id = eo.optString("id", java.util.UUID.randomUUID().toString()),
      type = evType,
      layerId = eo.optString("layerId", ""),
      timestampMs = eo.optLong("ts", 0L),
      durationMs = eo.optLong("dur", 400L),
      adjustment = eo.optJSONObject("adj")?.let(::decodeAdjustment),
      previousAdjustment = eo.optJSONObject("prevAdj")?.let(::decodeAdjustment),
      visible = if (eo.has("vis")) eo.optBoolean("vis") else null,
      opacity = if (eo.has("op")) eo.optDouble("op").toFloat() else null,
      previousOpacity = if (eo.has("prevOp")) eo.optDouble("prevOp").toFloat() else null,
      blendMode = blend,
      strokeIds = sids
    )
  }

  /**
   * Generates a crisp lightweight composite Bitmap (used for Draft Gallery thumbnails
   * and instant O(1) Eyedropper color sampling).
   */
  fun renderCompositeBitmap(
    layers: List<Layer>,
    paperWidth: Float,
    paperHeight: Float,
    canvasBackgroundColor: Color,
    paperTexture: PaperTextureType,
    maxDimension: Int = 360
  ): Bitmap {
    val aspect = (paperWidth / paperHeight.coerceAtLeast(1f)).coerceIn(0.35f, 2.8f)
    val outW: Int
    val outH: Int
    if (aspect >= 1f) {
      outW = maxDimension
      outH = (maxDimension / aspect).toInt().coerceAtLeast(1)
    } else {
      outH = maxDimension
      outW = (maxDimension * aspect).toInt().coerceAtLeast(1)
    }
    val scale = outW.toFloat() / paperWidth.coerceAtLeast(1f)
    val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val bgLayer = layers.find { it.type == LayerType.BACKGROUND }
    val paperColor = (bgLayer?.backgroundColor ?: canvasBackgroundColor).toArgb()
    canvas.drawColor(paperColor)

    // Subtle scaled paper texture
    canvas.save()
    canvas.scale(scale, scale)
    GalleryExporter.renderPaperTextureToCanvas(
      canvas = canvas,
      paperWidth = paperWidth.toInt(),
      paperHeight = paperHeight.toInt(),
      textureType = bgLayer?.paperTexture ?: paperTexture
    )
    canvas.restore()

    bgLayer?.backgroundImageBitmap?.let { bgBmp ->
      val androidBg = bgBmp.asAndroidBitmap()
      canvas.drawBitmap(
        androidBg,
        null,
        android.graphics.RectF(0f, 0f, outW.toFloat(), outH.toFloat()),
        Paint(Paint.FILTER_BITMAP_FLAG)
      )
    }

    // Draw layers bottom-to-top respecting groups & excluding tracing guides / un-exported refs
    val units = com.example.ui.LayerGroupOps.buildBottomToTopRenderUnits(layers, includeHidden = false)
    for (unit in units) {
      val layersInUnit = when (unit) {
        is com.example.ui.LayerGroupOps.RenderUnit.Single -> listOf(unit.layer)
        is com.example.ui.LayerGroupOps.RenderUnit.Group -> unit.childrenBottomToTop
      }
      val parentOp = when (unit) {
        is com.example.ui.LayerGroupOps.RenderUnit.Single -> 1f
        is com.example.ui.LayerGroupOps.RenderUnit.Group -> unit.group.opacity
      }
      for (layer in layersInUnit) {
        if (!layer.visible || layer.type == LayerType.BACKGROUND) continue
        if (layer.isTracingReference && !layer.includeRefInExport) continue
        val effectiveAlpha = (layer.opacity * parentOp).coerceIn(0f, 1f)
        when (layer.type) {
          LayerType.DRAWING -> {
            if (layer.strokes.isNotEmpty()) {
              GalleryExporter.renderStrokesToCanvas(
                canvas = canvas,
                strokes = layer.strokes,
                scale = scale,
                count = layer.strokes.size,
                layerAlpha = effectiveAlpha
              )
            }
          }
        LayerType.IMAGE -> {
          layer.imageBitmap?.let { img ->
            val androidImg = img.asAndroidBitmap()
            val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
              alpha = (layer.opacity * 255).toInt().coerceIn(0, 255)
            }
            val origW = layer.imageOriginalWidth.takeIf { it > 0f } ?: androidImg.width.toFloat()
            val origH = layer.imageOriginalHeight.takeIf { it > 0f } ?: androidImg.height.toFloat()
            val baseFit = minOf(paperWidth / origW, paperHeight / origH)
            val drawW = origW * baseFit * layer.imageScale * scale
            val drawH = origH * baseFit * layer.imageScale * scale
            val cx = (paperWidth / 2f + layer.imageOffsetX) * scale
            val cy = (paperHeight / 2f + layer.imageOffsetY) * scale
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(layer.imageRotation)
            canvas.drawBitmap(
              androidImg,
              null,
              android.graphics.RectF(-drawW / 2f, -drawH / 2f, drawW / 2f, drawH / 2f),
              paint
            )
            canvas.restore()
          }
        }
        LayerType.SHAPE -> {
          val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = layer.shapeFill.toArgb()
            alpha = (layer.opacity * 255).toInt().coerceIn(0, 255)
            style = Paint.Style.FILL
          }
          val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = layer.shapeStroke.toArgb()
            alpha = (layer.opacity * 255).toInt().coerceIn(0, 255)
            style = Paint.Style.STROKE
            strokeWidth = (4f * scale).coerceAtLeast(1f)
          }
          val left = layer.offsetX * scale
          val top = layer.offsetY * scale
          val right = (layer.offsetX + layer.width) * scale
          val bottom = (layer.offsetY + layer.height) * scale
          when (layer.shapeType) {
            ShapeType.CIRCLE -> {
              val r = minOf(right - left, bottom - top) / 2f
              canvas.drawCircle((left + right) / 2f, (top + bottom) / 2f, r, paint)
              canvas.drawCircle((left + right) / 2f, (top + bottom) / 2f, r, strokePaint)
            }
            ShapeType.LINE -> canvas.drawLine(left, top, right, bottom, strokePaint)
            ShapeType.ROUNDED_RECT -> {
              val rect = android.graphics.RectF(left, top, right, bottom)
              canvas.drawRoundRect(rect, 18f * scale, 18f * scale, paint)
              canvas.drawRoundRect(rect, 18f * scale, 18f * scale, strokePaint)
            }
            else -> {
              canvas.drawRect(left, top, right, bottom, paint)
              canvas.drawRect(left, top, right, bottom, strokePaint)
            }
          }
        }
        LayerType.TEXT -> {
          // Tracing guides are excluded from thumbnails unless explicitly non-guide
        }
        LayerType.BACKGROUND -> {}
        }
      }
    }
    return bitmap
  }
}
