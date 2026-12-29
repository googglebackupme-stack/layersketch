package com.example.data

import android.content.Context
import android.graphics.Bitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Repository abstracting Room draft metadata + local file JSON/thumbnail persistence.
 * Never touches the main thread for disk or database work.
 */
class DraftRepository(context: Context) {
  private val appContext = context.applicationContext
  private val draftDao = AppDatabase.getInstance(appContext).draftDao()
  private val draftsDir = File(appContext.filesDir, "drafts").apply { mkdirs() }
  private val assetsDir = File(draftsDir, "assets").apply { mkdirs() }

  val allDrafts: Flow<List<DraftEntity>> = draftDao.observeAllDrafts()

  suspend fun saveDraft(snapshot: DraftSnapshot): DraftEntity = withContext(Dispatchers.IO) {
    val payloadFile = File(draftsDir, "${snapshot.draftId}.json")
    val tempFile = File(draftsDir, "${snapshot.draftId}.json.tmp")
    val json = DraftSerializer.encodeToJson(snapshot, assetsDir)
    tempFile.writeText(json, Charsets.UTF_8)
    if (payloadFile.exists()) payloadFile.delete()
    if (!tempFile.renameTo(payloadFile)) {
      payloadFile.writeText(json, Charsets.UTF_8)
      tempFile.delete()
    }

    val thumbFile = File(draftsDir, "${snapshot.draftId}_thumb.png")
    try {
      val thumbBmp = DraftSerializer.renderCompositeBitmap(
        layers = snapshot.layers,
        paperWidth = snapshot.canvasSize.width,
        paperHeight = snapshot.canvasSize.height,
        canvasBackgroundColor = snapshot.canvasBackgroundColor,
        paperTexture = snapshot.paperTexture,
        maxDimension = 360
      )
      FileOutputStream(thumbFile).use { out ->
        thumbBmp.compress(Bitmap.CompressFormat.PNG, 86, out)
      }
      thumbBmp.recycle()
    } catch (_: Exception) {}

    val strokeCount = snapshot.layers.sumOf { it.strokes.size }
    val entity = DraftEntity(
      id = snapshot.draftId,
      title = snapshot.title.trim().ifBlank { "Untitled Sketch" },
      canvasName = snapshot.canvasSize.name,
      canvasWidth = snapshot.canvasSize.width,
      canvasHeight = snapshot.canvasSize.height,
      layerCount = snapshot.layers.size,
      strokeCount = strokeCount,
      thumbnailPath = if (thumbFile.exists()) thumbFile.absolutePath else null,
      payloadPath = payloadFile.absolutePath,
      updatedAtMs = System.currentTimeMillis()
    )
    draftDao.upsertDraft(entity)
    entity
  }

  suspend fun loadDraft(draftId: String): DraftSnapshot? = withContext(Dispatchers.IO) {
    val meta = draftDao.getDraftById(draftId) ?: return@withContext null
    val file = File(meta.payloadPath)
    if (!file.exists()) return@withContext null
    return@withContext try {
      val decoded = DraftSerializer.decodeFromJson(file.readText(Charsets.UTF_8))
      decoded.copy(title = meta.title)
    } catch (_: Exception) {
      null
    }
  }

  suspend fun renameDraft(draftId: String, newTitle: String) = withContext(Dispatchers.IO) {
    val meta = draftDao.getDraftById(draftId) ?: return@withContext
    val cleanTitle = newTitle.trim().ifBlank { "Untitled Sketch" }
    draftDao.upsertDraft(meta.copy(title = cleanTitle, updatedAtMs = System.currentTimeMillis()))
  }

  suspend fun duplicateDraft(draftId: String): DraftEntity? = withContext(Dispatchers.IO) {
    val original = loadDraft(draftId) ?: return@withContext null
    val copyId = UUID.randomUUID().toString()
    val copySnapshot = original.copy(
      draftId = copyId,
      title = "${original.title} (Copy)"
    )
    saveDraft(copySnapshot)
  }

  suspend fun deleteDraft(draftId: String) = withContext(Dispatchers.IO) {
    val meta = draftDao.getDraftById(draftId)
    if (meta != null) {
      try { File(meta.payloadPath).delete() } catch (_: Exception) {}
      meta.thumbnailPath?.let { path ->
        try { File(path).delete() } catch (_: Exception) {}
      }
      assetsDir.listFiles()?.filter { it.name.startsWith("${draftId}_") }?.forEach {
        try { it.delete() } catch (_: Exception) {}
      }
    }
    draftDao.deleteDraftById(draftId)
    try {
      TakeRepository(appContext).deleteAllTakesForDraft(draftId)
    } catch (_: Exception) {}
  }
}
