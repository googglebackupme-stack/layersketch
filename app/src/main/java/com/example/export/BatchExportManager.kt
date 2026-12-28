package com.example.export

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.DraftEntity
import com.example.data.DraftRepository
import com.example.data.DraftSnapshot
import com.example.model.BatchExportFailure
import com.example.model.BatchExportFormat
import com.example.model.BatchExportStatus
import com.example.model.FileExportFormat
import com.example.model.PdfPageSizePreset
import com.example.ui.FileExportEngine
import com.example.ui.toBanglaDigits
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Coordinates multi-draft batch exports off the main thread.
 * Uses its own distinct notification channel and IDs (4201/4202) so it never
 * interferes with or cancels an active background VideoExportService (4101/4102).
 */
object BatchExportManager {
  private const val CHANNEL_ID = "akibuki_batch_export"
  private const val NOTIF_ID_BATCH_PROGRESS = 4201
  private const val NOTIF_ID_BATCH_RESULT = 4202

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var activeJob: Job? = null

  private val _status = MutableStateFlow<BatchExportStatus>(BatchExportStatus.Idle)
  val status: StateFlow<BatchExportStatus> = _status.asStateFlow()

  fun dismissStatus() {
    if (_status.value !is BatchExportStatus.Running) {
      _status.value = BatchExportStatus.Idle
    }
  }

  fun cancelBatch() {
    activeJob?.cancel()
  }

  fun startBatchExport(
    context: Context,
    drafts: List<DraftEntity>,
    format: BatchExportFormat,
    pdfPageSize: PdfPageSizePreset = PdfPageSizePreset.A4,
    includePdfTitles: Boolean = true,
    customTreeUri: Uri? = null,
    draftLoader: (suspend (String) -> DraftSnapshot?)? = null
  ) {
    if (drafts.isEmpty() || activeJob?.isActive == true) return
    val appContext = context.applicationContext
    ensureChannel(appContext)

    val dateTag = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    val subFolder = "${FileExportEngine.BASE_PICTURES_DIR}/Batch_$dateTag"
    val folderLabel = if (customTreeUri != null) "নির্বাচিত ফোল্ডার" else "Pictures/$subFolder"
    val repo = if (draftLoader == null) DraftRepository(appContext) else null

    activeJob = scope.launch {
      val failures = mutableListOf<BatchExportFailure>()
      var successCount = 0
      var primaryUri: String? = null

      try {
        if (format == BatchExportFormat.PDF_ALBUM) {
          val snapshots = mutableListOf<DraftSnapshot>()
          drafts.forEachIndexed { idx, draft ->
            ensureActive()
            _status.value = BatchExportStatus.Running(
              current = idx + 1,
              total = drafts.size,
              currentTitle = draft.title,
              fraction = (idx.toFloat() / drafts.size.coerceAtLeast(1)) * 0.65f
            )
            updateNotification(
              appContext,
              NOTIF_ID_BATCH_PROGRESS,
              buildProgressNotification(appContext, idx + 1, drafts.size, draft.title)
            )
            try {
              val loaded = draftLoader?.invoke(draft.id) ?: repo?.loadDraft(draft.id)
              if (loaded == null) {
                failures.add(BatchExportFailure(draft.id, draft.title, "ড্রাফট ফাইল পাওয়া যায়নি বা নষ্ট হয়ে গেছে"))
              } else {
                snapshots.add(loaded)
              }
            } catch (_: Exception) {
              failures.add(BatchExportFailure(draft.id, draft.title, "ড্রাফট পড়তে সমস্যা হয়েছে"))
            }
          }

          if (snapshots.isNotEmpty()) {
            val res = FileExportEngine.exportAlbumPdf(
              context = appContext,
              albumTitle = "আঁকিবুঁকি_অ্যালবাম_$dateTag",
              snapshots = snapshots,
              pageSizePreset = pdfPageSize,
              includeTitles = includePdfTitles,
              subFolder = subFolder,
              customTreeUri = customTreeUri,
              onPageProgress = { cur, tot, title ->
                _status.value = BatchExportStatus.Running(
                  current = cur,
                  total = tot,
                  currentTitle = title,
                  fraction = 0.65f + (cur.toFloat() / tot.coerceAtLeast(1)) * 0.35f
                )
              }
            )
            if (res.success) {
              successCount = snapshots.size
              primaryUri = res.uri?.toString()
            } else {
              snapshots.forEach { s ->
                failures.add(BatchExportFailure(s.draftId, s.title, res.errorBn ?: "PDF তৈরি ব্যর্থ"))
              }
            }
          }
        } else {
          val fileFormat = when (format) {
            BatchExportFormat.PNG -> FileExportFormat.PNG
            BatchExportFormat.JPG -> FileExportFormat.JPG
            BatchExportFormat.TRANSPARENT_PNG -> FileExportFormat.TRANSPARENT_PNG
            BatchExportFormat.PDF_ALBUM -> FileExportFormat.PDF_SINGLE
          }
          drafts.forEachIndexed { idx, draft ->
            ensureActive()
            _status.value = BatchExportStatus.Running(
              current = idx + 1,
              total = drafts.size,
              currentTitle = draft.title,
              fraction = idx.toFloat() / drafts.size.coerceAtLeast(1)
            )
            updateNotification(
              appContext,
              NOTIF_ID_BATCH_PROGRESS,
              buildProgressNotification(appContext, idx + 1, drafts.size, draft.title)
            )

            try {
              val loaded = draftLoader?.invoke(draft.id) ?: repo?.loadDraft(draft.id)
              if (loaded == null) {
                failures.add(BatchExportFailure(draft.id, draft.title, "ড্রাফট ফাইল পাওয়া যায়নি বা নষ্ট হয়ে গেছে"))
              } else {
                val res = FileExportEngine.exportLayersToFormat(
                  context = appContext,
                  title = loaded.title,
                  format = fileFormat,
                  layers = loaded.layers,
                  paperWidth = loaded.canvasSize.width.toInt(),
                  paperHeight = loaded.canvasSize.height.toInt(),
                  canvasColor = loaded.canvasBackgroundColor,
                  subFolder = subFolder,
                  customTreeUri = customTreeUri
                )
                if (res.success) {
                  successCount++
                  if (primaryUri == null) primaryUri = res.uri?.toString()
                } else {
                  failures.add(BatchExportFailure(draft.id, draft.title, res.errorBn ?: "রপ্তানি ব্যর্থ"))
                }
              }
            } catch (ce: CancellationException) {
              throw ce
            } catch (_: Exception) {
              failures.add(BatchExportFailure(draft.id, draft.title, "ড্রাফট প্রক্রিয়াকরণে ত্রুটি"))
            }
          }
        }

        cancelNotification(appContext, NOTIF_ID_BATCH_PROGRESS)
        val finished = BatchExportStatus.Finished(
          successCount = successCount,
          failedCount = failures.size,
          failures = failures,
          outputFolderLabel = folderLabel,
          primaryUriString = primaryUri,
          primaryMimeType = if (format == BatchExportFormat.PDF_ALBUM) "application/pdf"
          else if (format == BatchExportFormat.JPG) "image/jpeg" else "image/png",
          isCancelled = false,
          format = format
        )
        _status.value = finished
        val msg = "সফল: ${toBanglaDigits(successCount)}টি • ব্যর্থ: ${toBanglaDigits(failures.size)}টি"
        updateNotification(appContext, NOTIF_ID_BATCH_RESULT, buildResultNotification(appContext, "ব্যাচ রপ্তানি শেষ", msg))
      } catch (_: CancellationException) {
        cancelNotification(appContext, NOTIF_ID_BATCH_PROGRESS)
        val finished = BatchExportStatus.Finished(
          successCount = successCount,
          failedCount = failures.size,
          failures = failures,
          outputFolderLabel = folderLabel,
          primaryUriString = primaryUri,
          isCancelled = true,
          format = format
        )
        _status.value = finished
        updateNotification(
          appContext,
          NOTIF_ID_BATCH_RESULT,
          buildResultNotification(appContext, "ব্যাচ রপ্তানি বাতিল", "এখন পর্যন্ত সফল: ${toBanglaDigits(successCount)}টি")
        )
      } finally {
        activeJob = null
      }
    }
  }

  private fun ensureChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val ch = NotificationChannel(
        CHANNEL_ID,
        "ফাইল ও ব্যাচ রপ্তানি",
        NotificationManager.IMPORTANCE_LOW
      ).apply {
        description = "একসঙ্গে ছবি ও PDF রপ্তানির অগ্রগতি"
      }
      context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(ch)
    }
  }

  private fun buildProgressNotification(context: Context, current: Int, total: Int, title: String) =
    NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle("একসঙ্গে রপ্তানি চলছে (${toBanglaDigits(current)}/${toBanglaDigits(total)})")
      .setContentText(title)
      .setProgress(total, current, false)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .build()

  private fun buildResultNotification(context: Context, heading: String, text: String): android.app.Notification {
    val openIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val pi = PendingIntent.getActivity(
      context,
      42,
      openIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    return NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle(heading)
      .setContentText(text)
      .setAutoCancel(true)
      .setContentIntent(pi)
      .build()
  }

  private fun updateNotification(context: Context, id: Int, notif: android.app.Notification) {
    try {
      context.getSystemService(NotificationManager::class.java)?.notify(id, notif)
    } catch (_: Exception) {}
  }

  private fun cancelNotification(context: Context, id: Int) {
    try {
      context.getSystemService(NotificationManager::class.java)?.cancel(id)
    } catch (_: Exception) {}
  }
}
