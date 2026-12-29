package com.example.data

import android.content.Context
import android.graphics.Bitmap
import com.example.model.CanvasSize
import com.example.model.Layer
import com.example.model.LayerType
import com.example.model.PaperTextureType
import com.example.model.PencilStroke
import com.example.model.RecordingTakeMeta
import com.example.model.RecordingTakePayload
import com.example.model.TimelineLayerEvent
import com.example.ui.LayerGroupOps
import com.example.ui.toBanglaDigits
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.hypot
import kotlin.math.max

/**
 * File-backed per-draft repository for Recording Takes ("টেক").
 * Stores lightweight index metadata at context.filesDir/takes/<draftId>/index.json
 * and full stroke/layer payloads at <takeId>.json reusing DraftSerializer — keeping
 * AppDatabase at version 1 so existing drafts never risk destructive Room migration.
 */
class TakeRepository(context: Context) {
  private val appContext = context.applicationContext
  private val takesRootDir = File(appContext.filesDir, "takes").apply { mkdirs() }
  private val draftsDir = File(appContext.filesDir, "drafts").apply { mkdirs() }
  private val takeAssetsDir = File(takesRootDir, "assets").apply { mkdirs() }

  private fun draftTakesDir(draftId: String): File =
    File(takesRootDir, sanitizeKey(draftId)).apply { mkdirs() }

  private fun indexFile(draftId: String): File =
    File(draftTakesDir(draftId), "index.json")

  private fun payloadFile(draftId: String, takeId: String): File =
    File(draftTakesDir(draftId), "${sanitizeKey(takeId)}.json")

  private fun thumbFile(draftId: String, takeId: String): File =
    File(draftTakesDir(draftId), "${sanitizeKey(takeId)}_thumb.png")

  private fun sanitizeKey(raw: String): String =
    raw.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "default" }

  /**
   * Lists all takes for a draft newest-first.
   * Automatically migrates an old draft's existing recordedStrokes into "টেক ১" exactly once.
   */
  suspend fun listTakes(
    draftId: String,
    fallbackCurrentSnapshot: DraftSnapshot? = null
  ): List<RecordingTakeMeta> = withContext(Dispatchers.IO) {
    ensureMigratedIfNeeded(draftId, fallbackCurrentSnapshot)
    readIndex(draftId).takes.map { meta ->
      val pFile = File(meta.payloadPath)
      if (!pFile.exists()) meta.copy(isCorrupt = true) else meta
    }.sortedByDescending { it.createdAtMs }
  }

  /**
   * Creates and saves a brand-new take automatically when recording stops.
   * Returns null if there are zero strokes (empty takes are never saved).
   */
  suspend fun createTakeFromRecording(
    draftId: String,
    canvasSize: CanvasSize,
    canvasBackgroundColor: androidx.compose.ui.graphics.Color,
    paperTexture: PaperTextureType,
    layers: List<Layer>,
    activeLayerId: String,
    recTargetLayerId: String,
    recordedStrokes: List<PencilStroke>,
    timelineEvents: List<TimelineLayerEvent>,
    durationMsOverride: Long? = null,
    explicitName: String? = null,
    boardConfig: com.example.model.BoardLessonConfig? = null
  ): RecordingTakeMeta? = withContext(Dispatchers.IO) {
    val hasBoardContent = boardConfig != null && (boardConfig.boardActions.isNotEmpty() || boardConfig.pages.any { it.strokes.isNotEmpty() })
    if (recordedStrokes.isEmpty() && !hasBoardContent) return@withContext null
    ensureMigratedIfNeeded(draftId, null)

    val index = readIndex(draftId)
    val nextNum = index.nextSequenceNumber.coerceAtLeast(index.takes.size + 1)
    val now = System.currentTimeMillis()
    val takeId = UUID.randomUUID().toString()
    val name = explicitName?.trim()?.ifBlank { null } ?: "টেক ${toBanglaDigits(nextNum)}"
    val computedDuration = durationMsOverride?.takeIf { it > 0L }
      ?: estimateDurationMs(recordedStrokes, timelineEvents)

    val copiedLayers = LayerGroupOps.deepCopyLayers(layers)
    val copiedStrokes = recordedStrokes.map { it.copy(points = it.points.toList()) }
    val copiedEvents = timelineEvents.toList()
    val pFile = payloadFile(draftId, takeId)
    val tFile = thumbFile(draftId, takeId)

    val meta = RecordingTakeMeta(
      id = takeId,
      draftId = draftId,
      name = name,
      createdAtMs = now,
      updatedAtMs = now,
      durationMs = computedDuration,
      strokeCount = copiedStrokes.size,
      thumbnailPath = null,
      hasBeenExported = false,
      lastExportedAtMs = null,
      payloadPath = pFile.absolutePath,
      isCorrupt = false
    )

    val payload = RecordingTakePayload(
      meta = meta,
      canvasSize = canvasSize.copy(),
      canvasBackgroundColor = canvasBackgroundColor,
      paperTexture = paperTexture,
      layersSnapshot = copiedLayers,
      activeLayerId = activeLayerId,
      recTargetLayerId = recTargetLayerId,
      recordedStrokes = copiedStrokes,
      timelineEvents = copiedEvents,
      boardConfig = boardConfig
    )

    writePayloadAtomic(pFile, payload)
    val thumbPath = renderAndSaveThumbnail(tFile, payload)
    val savedMeta = meta.copy(thumbnailPath = thumbPath)

    val updatedIndex = TakeIndexFile(
      migrated = true,
      nextSequenceNumber = nextNum + 1,
      takes = listOf(savedMeta) + index.takes.filterNot { it.id == savedMeta.id }
    )
    writeIndexAtomic(draftId, updatedIndex)
    savedMeta
  }

  /**
   * Loads a single take payload safely. Returns null if missing or corrupt (never crashes).
   */
  suspend fun loadTake(draftId: String, takeId: String): RecordingTakePayload? =
    withContext(Dispatchers.IO) {
      val index = readIndex(draftId)
      val meta = index.takes.find { it.id == takeId } ?: return@withContext null
      val file = File(meta.payloadPath)
      if (!file.exists()) {
        markCorruptInIndex(draftId, takeId)
        return@withContext null
      }
      try {
        val root = JSONObject(file.readText(Charsets.UTF_8))
        val snapJson = root.getJSONObject("snapshot").toString()
        val snap = DraftSerializer.decodeFromJson(snapJson)
        val parsedMeta = RecordingTakeMeta(
          id = meta.id,
          draftId = meta.draftId,
          name = meta.name,
          createdAtMs = meta.createdAtMs,
          updatedAtMs = meta.updatedAtMs,
          durationMs = meta.durationMs,
          strokeCount = snap.recordedStrokes.size,
          thumbnailPath = meta.thumbnailPath?.takeIf { File(it).exists() },
          hasBeenExported = meta.hasBeenExported,
          lastExportedAtMs = meta.lastExportedAtMs,
          payloadPath = meta.payloadPath,
          isCorrupt = false
        )
        RecordingTakePayload(
          meta = parsedMeta,
          canvasSize = snap.canvasSize,
          canvasBackgroundColor = snap.canvasBackgroundColor,
          paperTexture = snap.paperTexture,
          layersSnapshot = snap.layers,
          activeLayerId = snap.activeLayerId,
          recTargetLayerId = snap.recTargetLayerId,
          recordedStrokes = snap.recordedStrokes,
          timelineEvents = snap.timelineEvents,
          boardConfig = snap.boardConfig
        )
      } catch (_: Exception) {
        markCorruptInIndex(draftId, takeId)
        null
      }
    }

  /**
   * Writes appended changes back into ONLY the specified take (called on Append "সম্পন্ন").
   */
  suspend fun updateTakeAfterAppend(
    draftId: String,
    takeId: String,
    canvasSize: CanvasSize,
    canvasBackgroundColor: androidx.compose.ui.graphics.Color,
    paperTexture: PaperTextureType,
    layers: List<Layer>,
    activeLayerId: String,
    recTargetLayerId: String,
    recordedStrokes: List<PencilStroke>,
    timelineEvents: List<TimelineLayerEvent>,
    boardConfig: com.example.model.BoardLessonConfig? = null
  ): RecordingTakeMeta? = withContext(Dispatchers.IO) {
    val index = readIndex(draftId)
    val existing = index.takes.find { it.id == takeId } ?: return@withContext null
    val now = System.currentTimeMillis()
    val copiedLayers = LayerGroupOps.deepCopyLayers(layers)
    val copiedStrokes = recordedStrokes.map { it.copy(points = it.points.toList()) }
    val copiedEvents = timelineEvents.toList()
    val newDuration = max(existing.durationMs, estimateDurationMs(copiedStrokes, copiedEvents))
    val pFile = payloadFile(draftId, takeId)
    val tFile = thumbFile(draftId, takeId)

    val updatedMeta = existing.copy(
      updatedAtMs = now,
      durationMs = newDuration,
      strokeCount = copiedStrokes.size,
      payloadPath = pFile.absolutePath,
      isCorrupt = false
    )
    val payload = RecordingTakePayload(
      meta = updatedMeta,
      canvasSize = canvasSize.copy(),
      canvasBackgroundColor = canvasBackgroundColor,
      paperTexture = paperTexture,
      layersSnapshot = copiedLayers,
      activeLayerId = activeLayerId,
      recTargetLayerId = recTargetLayerId,
      recordedStrokes = copiedStrokes,
      timelineEvents = copiedEvents,
      boardConfig = boardConfig
    )
    writePayloadAtomic(pFile, payload)
    val thumbPath = renderAndSaveThumbnail(tFile, payload) ?: existing.thumbnailPath
    val finalMeta = updatedMeta.copy(thumbnailPath = thumbPath)

    val updatedList = index.takes.map { if (it.id == takeId) finalMeta else it }
    writeIndexAtomic(draftId, index.copy(takes = updatedList))
    finalMeta
  }

  /**
   * Independent deep copy of a take. Original take bytes are never touched.
   */
  suspend fun duplicateTake(draftId: String, sourceTakeId: String): RecordingTakeMeta? =
    withContext(Dispatchers.IO) {
      val source = loadTake(draftId, sourceTakeId) ?: return@withContext null
      val index = readIndex(draftId)
      val newId = UUID.randomUUID().toString()
      val now = System.currentTimeMillis()
      val copyName = "${source.meta.name} (কপি)"
      val newPayloadFile = payloadFile(draftId, newId)
      val newThumbFile = thumbFile(draftId, newId)

      val copiedLayers = LayerGroupOps.deepCopyLayers(source.layersSnapshot)
      val copiedStrokes = source.recordedStrokes.map { it.copy(points = it.points.toList()) }
      val copiedEvents = source.timelineEvents.toList()

      val newMeta = RecordingTakeMeta(
        id = newId,
        draftId = draftId,
        name = copyName,
        createdAtMs = now,
        updatedAtMs = now,
        durationMs = source.meta.durationMs,
        strokeCount = copiedStrokes.size,
        thumbnailPath = null,
        hasBeenExported = false,
        lastExportedAtMs = null,
        payloadPath = newPayloadFile.absolutePath,
        isCorrupt = false
      )
      val newPayload = RecordingTakePayload(
        meta = newMeta,
        canvasSize = source.canvasSize.copy(),
        canvasBackgroundColor = source.canvasBackgroundColor,
        paperTexture = source.paperTexture,
        layersSnapshot = copiedLayers,
        activeLayerId = source.activeLayerId,
        recTargetLayerId = source.recTargetLayerId,
        recordedStrokes = copiedStrokes,
        timelineEvents = copiedEvents,
        boardConfig = source.boardConfig?.copy(
          pages = source.boardConfig.pages.map { p -> p.copy(strokes = p.strokes.map { it.copy(points = it.points.toList()) }) },
          subtitles = source.boardConfig.subtitles.map { it.copy() },
          boardActions = source.boardConfig.boardActions.map { it.copy() }
        )
      )
      writePayloadAtomic(newPayloadFile, newPayload)
      val thumbPath = source.meta.thumbnailPath?.let { srcPath ->
        try {
          val src = File(srcPath)
          if (src.exists()) {
            src.copyTo(newThumbFile, overwrite = true)
            newThumbFile.absolutePath
          } else null
        } catch (_: Exception) {
          null
        }
      } ?: renderAndSaveThumbnail(newThumbFile, newPayload)

      val savedMeta = newMeta.copy(thumbnailPath = thumbPath)
      val updatedIndex = index.copy(
        nextSequenceNumber = index.nextSequenceNumber + 1,
        takes = listOf(savedMeta) + index.takes
      )
      writeIndexAtomic(draftId, updatedIndex)
      savedMeta
    }

  suspend fun renameTake(draftId: String, takeId: String, newName: String): Boolean =
    withContext(Dispatchers.IO) {
      val clean = newName.trim()
      if (clean.isEmpty()) return@withContext false
      val index = readIndex(draftId)
      var found = false
      val updated = index.takes.map { meta ->
        if (meta.id == takeId) {
          found = true
          meta.copy(name = clean, updatedAtMs = System.currentTimeMillis())
        } else meta
      }
      if (found) writeIndexAtomic(draftId, index.copy(takes = updated))
      found
    }

  suspend fun deleteTake(draftId: String, takeId: String): Boolean = withContext(Dispatchers.IO) {
    val index = readIndex(draftId)
    val target = index.takes.find { it.id == takeId } ?: return@withContext false
    try { File(target.payloadPath).delete() } catch (_: Exception) {}
    target.thumbnailPath?.let { path ->
      try { File(path).delete() } catch (_: Exception) {}
    }
    try { thumbFile(draftId, takeId).delete() } catch (_: Exception) {}
    val updated = index.takes.filterNot { it.id == takeId }
    writeIndexAtomic(draftId, index.copy(takes = updated))
    true
  }

  suspend fun markTakeExported(draftId: String, takeId: String) = withContext(Dispatchers.IO) {
    val index = readIndex(draftId)
    val now = System.currentTimeMillis()
    var changed = false
    val updated = index.takes.map { meta ->
      if (meta.id == takeId) {
        changed = true
        meta.copy(hasBeenExported = true, lastExportedAtMs = now)
      } else meta
    }
    if (changed) writeIndexAtomic(draftId, index.copy(takes = updated))
  }

  fun deleteAllTakesForDraft(draftId: String) {
    try {
      draftTakesDir(draftId).deleteRecursively()
      takeAssetsDir.listFiles()?.filter { it.name.startsWith("take_${sanitizeKey(draftId)}_") }?.forEach {
        try { it.delete() } catch (_: Exception) {}
      }
    } catch (_: Exception) {}
  }

  /**
   * Migrates an existing draft's recordedStrokes into its first take ("টেক ১") exactly once.
   */
  private fun ensureMigratedIfNeeded(draftId: String, fallbackCurrentSnapshot: DraftSnapshot?) {
    val idxFile = indexFile(draftId)
    if (idxFile.exists()) {
      val existing = readIndex(draftId)
      if (existing.migrated) return
    }

    val legacySnapshot: DraftSnapshot? = try {
      val payloadOnDisk = File(draftsDir, "$draftId.json")
      when {
        fallbackCurrentSnapshot != null && fallbackCurrentSnapshot.recordedStrokes.isNotEmpty() ->
          fallbackCurrentSnapshot
        payloadOnDisk.exists() ->
          DraftSerializer.decodeFromJson(payloadOnDisk.readText(Charsets.UTF_8))
        else -> null
      }
    } catch (_: Exception) {
      null
    }

    if (legacySnapshot == null || legacySnapshot.recordedStrokes.isEmpty()) {
      // Nothing to migrate; mark migrated only if we actually found the draft file or fallback
      val existingDraftFile = File(draftsDir, "$draftId.json")
      if (existingDraftFile.exists() || fallbackCurrentSnapshot != null) {
        writeIndexAtomic(draftId, TakeIndexFile(migrated = true, nextSequenceNumber = 1, takes = emptyList()))
      }
      return
    }

    val now = System.currentTimeMillis()
    val takeId = UUID.randomUUID().toString()
    val pFile = payloadFile(draftId, takeId)
    val tFile = thumbFile(draftId, takeId)
    val durationMs = estimateDurationMs(legacySnapshot.recordedStrokes, legacySnapshot.timelineEvents)

    val meta = RecordingTakeMeta(
      id = takeId,
      draftId = draftId,
      name = "টেক ১",
      createdAtMs = now,
      updatedAtMs = now,
      durationMs = durationMs,
      strokeCount = legacySnapshot.recordedStrokes.size,
      thumbnailPath = null,
      hasBeenExported = false,
      lastExportedAtMs = null,
      payloadPath = pFile.absolutePath,
      isCorrupt = false
    )
    val payload = RecordingTakePayload(
      meta = meta,
      canvasSize = legacySnapshot.canvasSize.copy(),
      canvasBackgroundColor = legacySnapshot.canvasBackgroundColor,
      paperTexture = legacySnapshot.paperTexture,
      layersSnapshot = LayerGroupOps.deepCopyLayers(legacySnapshot.layers),
      activeLayerId = legacySnapshot.activeLayerId,
      recTargetLayerId = legacySnapshot.recTargetLayerId,
      recordedStrokes = legacySnapshot.recordedStrokes.map { it.copy(points = it.points.toList()) },
      timelineEvents = legacySnapshot.timelineEvents.toList(),
      boardConfig = legacySnapshot.boardConfig
    )
    writePayloadAtomic(pFile, payload)
    val thumbPath = renderAndSaveThumbnail(tFile, payload)
    writeIndexAtomic(
      draftId,
      TakeIndexFile(
        migrated = true,
        nextSequenceNumber = 2,
        takes = listOf(meta.copy(thumbnailPath = thumbPath))
      )
    )
  }

  private fun writePayloadAtomic(targetFile: File, payload: RecordingTakePayload) {
    val snapshot = DraftSnapshot(
      draftId = "take_${sanitizeKey(payload.meta.draftId)}_${sanitizeKey(payload.meta.id)}",
      title = payload.meta.name,
      canvasSize = payload.canvasSize,
      canvasBackgroundColor = payload.canvasBackgroundColor,
      paperTexture = payload.paperTexture,
      layers = payload.layersSnapshot,
      activeLayerId = payload.activeLayerId,
      recTargetLayerId = payload.recTargetLayerId,
      recordedStrokes = payload.recordedStrokes,
      timelineEvents = payload.timelineEvents,
      boardConfig = payload.boardConfig
    )
    val snapJson = DraftSerializer.encodeToJson(snapshot, takeAssetsDir)
    val wrapper = JSONObject().apply {
      put("version", 1)
      put("takeId", payload.meta.id)
      put("draftId", payload.meta.draftId)
      put("name", payload.meta.name)
      put("snapshot", JSONObject(snapJson))
    }
    writeTextAtomic(targetFile, wrapper.toString())
  }

  private fun renderAndSaveThumbnail(tFile: File, payload: RecordingTakePayload): String? {
    return try {
      val layersToRender = payload.layersSnapshot.ifEmpty {
        listOf(
          Layer(
            id = "bg",
            name = "bg",
            type = LayerType.BACKGROUND,
            backgroundColor = payload.canvasBackgroundColor,
            paperTexture = payload.paperTexture
          )
        )
      }
      val bmp = DraftSerializer.renderCompositeBitmap(
        layers = layersToRender,
        paperWidth = payload.canvasSize.width,
        paperHeight = payload.canvasSize.height,
        canvasBackgroundColor = payload.canvasBackgroundColor,
        paperTexture = payload.paperTexture,
        maxDimension = 200
      )
      FileOutputStream(tFile).use { out ->
        bmp.compress(Bitmap.CompressFormat.PNG, 82, out)
      }
      bmp.recycle()
      if (tFile.exists()) tFile.absolutePath else null
    } catch (_: Exception) {
      null
    }
  }

  private fun markCorruptInIndex(draftId: String, takeId: String) {
    val index = readIndex(draftId)
    val updated = index.takes.map { meta ->
      if (meta.id == takeId) meta.copy(isCorrupt = true) else meta
    }
    writeIndexAtomic(draftId, index.copy(takes = updated))
  }

  private data class TakeIndexFile(
    val migrated: Boolean,
    val nextSequenceNumber: Int,
    val takes: List<RecordingTakeMeta>
  )

  private fun readIndex(draftId: String): TakeIndexFile {
    val file = indexFile(draftId)
    if (!file.exists()) {
      return TakeIndexFile(migrated = false, nextSequenceNumber = 1, takes = emptyList())
    }
    return try {
      val root = JSONObject(file.readText(Charsets.UTF_8))
      val arr = root.optJSONArray("takes") ?: JSONArray()
      val list = ArrayList<RecordingTakeMeta>(arr.length())
      for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val id = o.optString("id", "").ifBlank { continue }
        val pPath = o.optString("payloadPath", "").ifBlank { payloadFile(draftId, id).absolutePath }
        list.add(
          RecordingTakeMeta(
            id = id,
            draftId = o.optString("draftId", draftId),
            name = o.optString("name", "টেক"),
            createdAtMs = o.optLong("createdAtMs", 0L),
            updatedAtMs = o.optLong("updatedAtMs", 0L),
            durationMs = o.optLong("durationMs", 0L),
            strokeCount = o.optInt("strokeCount", 0),
            thumbnailPath = o.optString("thumbnailPath", "").ifBlank { null },
            hasBeenExported = o.optBoolean("hasBeenExported", false),
            lastExportedAtMs = if (o.has("lastExportedAtMs") && !o.isNull("lastExportedAtMs")) o.optLong("lastExportedAtMs") else null,
            payloadPath = pPath,
            isCorrupt = o.optBoolean("isCorrupt", false)
          )
        )
      }
      TakeIndexFile(
        migrated = root.optBoolean("migrated", false),
        nextSequenceNumber = root.optInt("nextSequenceNumber", list.size + 1).coerceAtLeast(1),
        takes = list
      )
    } catch (_: Exception) {
      TakeIndexFile(migrated = true, nextSequenceNumber = 1, takes = emptyList())
    }
  }

  private fun writeIndexAtomic(draftId: String, index: TakeIndexFile) {
    val arr = JSONArray()
    for (t in index.takes) {
      arr.put(JSONObject().apply {
        put("id", t.id)
        put("draftId", t.draftId)
        put("name", t.name)
        put("createdAtMs", t.createdAtMs)
        put("updatedAtMs", t.updatedAtMs)
        put("durationMs", t.durationMs)
        put("strokeCount", t.strokeCount)
        t.thumbnailPath?.let { put("thumbnailPath", it) }
        put("hasBeenExported", t.hasBeenExported)
        t.lastExportedAtMs?.let { put("lastExportedAtMs", it) }
        put("payloadPath", t.payloadPath)
        put("isCorrupt", t.isCorrupt)
      })
    }
    val root = JSONObject().apply {
      put("version", 1)
      put("migrated", index.migrated)
      put("nextSequenceNumber", index.nextSequenceNumber)
      put("takes", arr)
    }
    writeTextAtomic(indexFile(draftId), root.toString())
  }

  private fun writeTextAtomic(target: File, text: String) {
    val tmp = File(target.parentFile, "${target.name}.tmp")
    tmp.writeText(text, Charsets.UTF_8)
    if (target.exists()) target.delete()
    if (!tmp.renameTo(target)) {
      target.writeText(text, Charsets.UTF_8)
      tmp.delete()
    }
  }

  companion object {
    /**
     * Computes recording duration from monotonic timestamps if available,
     * otherwise derives a sensible playback estimate from drawn arc length.
     */
    fun estimateDurationMs(
      strokes: List<PencilStroke>,
      timelineEvents: List<TimelineLayerEvent> = emptyList()
    ): Long {
      if (strokes.isEmpty()) return 0L
      val allTs = ArrayList<Long>(strokes.size * 2)
      for (s in strokes) {
        if (s.startTimeMs > 0L) allTs.add(s.startTimeMs)
        for (p in s.points) {
          if (p.timestampMs > 0L) allTs.add(p.timestampMs)
        }
      }
      for (e in timelineEvents) {
        if (e.timestampMs > 0L) allTs.add(e.timestampMs)
      }
      val minTs = allTs.minOrNull() ?: 0L
      val maxTs = allTs.maxOrNull() ?: 0L
      val span = maxTs - minTs
      if (span in 500L..3_600_000L) {
        return span
      }
      var len = 0f
      for (s in strokes) {
        for (i in 1 until s.points.size) {
          len += hypot(
            s.points[i].offset.x - s.points[i - 1].offset.x,
            s.points[i].offset.y - s.points[i - 1].offset.y
          )
        }
      }
      val estMs = (strokes.size * 450L) + (len * 1.2f).toLong()
      return estMs.coerceIn(1000L, 600_000L)
    }

    /**
     * Returns the highest timestamp across all strokes, stroke points, and timeline events
     * so append sessions always continue strictly after the end of the take.
     */
    fun computeLastTimestampMs(
      strokes: List<PencilStroke>,
      timelineEvents: List<TimelineLayerEvent> = emptyList()
    ): Long {
      var maxTs = 0L
      for (s in strokes) {
        if (s.startTimeMs > maxTs) maxTs = s.startTimeMs
        if (s.pasteTimestampMs > maxTs) maxTs = s.pasteTimestampMs
        for (p in s.points) {
          if (p.timestampMs > maxTs) maxTs = p.timestampMs
        }
      }
      for (e in timelineEvents) {
        if (e.timestampMs > maxTs) maxTs = e.timestampMs
      }
      return maxTs
    }
  }
}
