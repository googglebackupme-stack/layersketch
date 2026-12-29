package com.example.export

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.data.ExportedVideoItem
import com.example.data.StudioPreferences
import com.example.data.TakeRepository
import com.example.ui.GalleryExporter
import com.example.ui.toBanglaDigits
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Foreground Service encoding the exported MP4 video independently of Activity lifecycle.
 * - Uses FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING on Android 15+ (API 35+) with safe
 *   fallback to FOREGROUND_SERVICE_TYPE_DATA_SYNC on older/restricted devices.
 * - Holds a PARTIAL_WAKE_LOCK strictly during active encoding and releases it on finish/cancel/error.
 * - Survives minimize, screen off, rotation, and swipe-from-Recents (onTaskRemoved).
 * - Persists checkpoint + pending MediaStore URI and never resurrects completed/cancelled jobs.
 */
class VideoExportService : Service() {

  companion object {
    const val ACTION_START = "com.example.export.ACTION_START"
    const val ACTION_CANCEL = "com.example.export.ACTION_CANCEL"
    const val EXTRA_AUTO_RECOVERED = "extra_auto_recovered"

    private const val CHANNEL_ID = "akibuki_video_export"
    private const val NOTIF_ID_PROGRESS = 4101
    private const val NOTIF_ID_RESULT = 4102
    private const val WAKE_LOCK_TAG = "Akibuki:VideoExportWakeLock"
    private const val WAKE_LOCK_TIMEOUT_MS = 15L * 60L * 1000L
  }

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var activeJob: Job? = null
  private var wakeLock: PowerManager.WakeLock? = null

  @Volatile
  private var cancelRequested = false

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onCreate() {
    super.onCreate()
    createNotificationChannel()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_CANCEL -> {
        handleCancel()
        return START_NOT_STICKY
      }
      ACTION_START, null -> {
        // Call startForeground() immediately before any disk I/O to beat Android's 5s FGS timeout
        val isAutoRecoveredFromRestart = (intent == null) ||
          intent.getBooleanExtra(EXTRA_AUTO_RECOVERED, false)
        val quickTitle = ExportJobManager.activeSnapshot?.draftTitle
          ?: ExportSnapshotStore.loadOrphanedTitle(this)
        promoteToForeground(
          buildProgressNotification(
            title = quickTitle,
            progress = 0.02f,
            statusText = if (isAutoRecoveredFromRestart) "আগের এক্সপোর্ট আবার শুরু হয়েছে" else "শুরু হচ্ছে..."
          )
        )

        if (activeJob?.isActive == true) {
          return START_STICKY
        }

        // Guard against sticky restarts when job was already completed or cancelled
        val snapshot = ExportJobManager.activeSnapshot
          ?: if (ExportSnapshotStore.hasOrphanedExport(this)) {
            ExportSnapshotStore.deleteOrphanedPendingMedia(this)
            ExportSnapshotStore.loadRecoverySnapshot(this)
          } else null

        if (snapshot == null) {
          ExportSnapshotStore.clear(this, ExportSnapshotStore.STATE_FAILED)
          stopForegroundCompat()
          if (ExportJobManager.isRunning || isAutoRecoveredFromRestart) {
            ExportJobManager.markFailed("এক্সপোর্ট ডেটা পাওয়া যায়নি")
          }
          stopSelf()
          return START_NOT_STICKY
        }

        cancelRequested = false
        ExportJobManager.isServiceRunning = true
        ExportJobManager.isActiveAutoRecovered = isAutoRecoveredFromRestart
        if (isAutoRecoveredFromRestart) {
          ExportJobManager.updateProgress(0.02f, "আগের এক্সপোর্ট আবার শুরু হয়েছে", snapshot.draftTitle)
        }
        startEncodingJob(snapshot)
        return START_STICKY
      }
    }
    return START_NOT_STICKY
  }

  /**
   * Keep encoding alive when the user swipes the app away from Recents.
   */
  override fun onTaskRemoved(rootIntent: Intent?) {
    if (activeJob?.isActive == true || ExportJobManager.isRunning) {
      return
    }
    super.onTaskRemoved(rootIntent)
  }

  override fun onTimeout(startId: Int, fgsType: Int) {
    handleCancel(timeout = true)
  }

  override fun onDestroy() {
    cancelRequested = true
    activeJob?.cancel()
    releaseWakeLock()
    serviceScope.cancel()
    ExportJobManager.isServiceRunning = false
    super.onDestroy()
  }

  private fun promoteToForeground(notification: Notification) {
    val preferredType = when {
      Build.VERSION.SDK_INT >= 35 -> ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
      else -> 0
    }
    try {
      ServiceCompat.startForeground(this, NOTIF_ID_PROGRESS, notification, preferredType)
    } catch (_: SecurityException) {
      // Defensive fallback if an OEM ROM rejects mediaProcessing unexpectedly
      val fallbackType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
      } else 0
      ServiceCompat.startForeground(this, NOTIF_ID_PROGRESS, notification, fallbackType)
    }
  }

  private fun acquireWakeLock() {
    try {
      if (wakeLock == null) {
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG)?.apply {
          setReferenceCounted(false)
        }
      }
      if (wakeLock?.isHeld == false) {
        wakeLock?.acquire(WAKE_LOCK_TIMEOUT_MS)
      }
    } catch (_: Exception) {}
  }

  private fun releaseWakeLock() {
    try {
      if (wakeLock?.isHeld == true) {
        wakeLock?.release()
      }
    } catch (_: Exception) {}
  }

  private fun startEncodingJob(snapshot: ImmutableExportSnapshot) {
    activeJob = serviceScope.launch {
      var lastNotifPct = -1
      var lastCheckpointPct = -1
      acquireWakeLock()
      try {
        val videoUri = GalleryExporter.saveLayerRecordingToGallery(
          context = applicationContext,
          layerName = snapshot.layerName,
          strokes = snapshot.strokes,
          paperWidth = snapshot.canvasSize.width.toInt(),
          paperHeight = snapshot.canvasSize.height.toInt(),
          layers = snapshot.toBgLayerList(),
          canvasColor = androidx.compose.ui.graphics.Color(snapshot.canvasColorArgb),
          canvasBgImage = null,
          includePenAnimation = snapshot.includePenAnimation,
          penScale = snapshot.penScale,
          penAngle = snapshot.penAngle,
          penStyle = snapshot.penStyle,
          autoMatchBrushTool = snapshot.autoMatchBrushTool,
          speedMultiplier = snapshot.speedMultiplier,
          includeAsmrAudio = snapshot.includeAsmrAudio,
          watermarkConfig = snapshot.watermarkConfig,
          cameraMode = snapshot.cameraMode,
          studioEffects = snapshot.studioEffects,
          reelConfig = snapshot.reelConfig,
          showToasts = false,
          timelineEvents = snapshot.timelineEvents,
          onMediaStoreUriCreated = { uri ->
            ExportSnapshotStore.savePendingMediaUri(applicationContext, uri.toString())
          },
          onProgress = { status, frac ->
            if (!cancelRequested) {
              val pct = (frac * 100f).roundToInt().coerceIn(0, 100)
              ExportJobManager.updateProgress(frac, status, snapshot.draftTitle)
              if (pct != lastCheckpointPct && (pct == 100 || pct - lastCheckpointPct >= 5 || lastCheckpointPct < 0)) {
                lastCheckpointPct = pct
                ExportSnapshotStore.updateCheckpoint(applicationContext, pct, status)
              }
              if (pct != lastNotifPct && (pct == 100 || pct - lastNotifPct >= 3 || lastNotifPct < 0)) {
                lastNotifPct = pct
                updateNotification(
                  NOTIF_ID_PROGRESS,
                  buildProgressNotification(snapshot.draftTitle, frac, status)
                )
              }
            }
          }
        )

        if (cancelRequested) {
          ExportSnapshotStore.deleteOrphanedPendingMedia(applicationContext)
          ExportSnapshotStore.clear(applicationContext, ExportSnapshotStore.STATE_CANCELLED)
          return@launch
        }

        ExportSnapshotStore.clearPendingMediaUri(applicationContext)
        ExportSnapshotStore.clear(applicationContext, ExportSnapshotStore.STATE_COMPLETED)
        stopForegroundCompat()

        if (videoUri != null) {
          StudioPreferences.addExportedVideo(
            applicationContext,
            ExportedVideoItem(
              uriString = videoUri.toString(),
              title = snapshot.draftTitle,
              timestampMs = System.currentTimeMillis(),
              resolutionLabel = snapshot.reelConfig.resolution.label,
              durationLabel = snapshot.durationLabel
            )
          )
          // Mark the exported take even if the UI was closed
          if (!snapshot.draftId.isNullOrBlank() && !snapshot.takeId.isNullOrBlank()) {
            try {
              TakeRepository(applicationContext).markTakeExported(snapshot.draftId, snapshot.takeId)
              ExportJobManager.notifyTakesChanged()
            } catch (_: Exception) {}
          }
          ExportJobManager.markSuccess(
            videoUri = videoUri,
            draftTitle = snapshot.draftTitle,
            resolutionLabel = snapshot.reelConfig.resolution.label,
            durationLabel = snapshot.durationLabel
          )
          updateNotification(NOTIF_ID_RESULT, buildCompletedNotification(videoUri, snapshot.draftTitle))
        } else {
          val msg = "ভিডিও তৈরি করতে সমস্যা হয়েছে। আবার চেষ্টা করুন।"
          ExportJobManager.markFailed(msg)
          updateNotification(NOTIF_ID_RESULT, buildSimpleResultNotification("ভিডিও তৈরি ব্যর্থ হয়েছে", msg))
        }
      } catch (_: CancellationException) {
        ExportSnapshotStore.deleteOrphanedPendingMedia(applicationContext)
        ExportSnapshotStore.clear(applicationContext, ExportSnapshotStore.STATE_CANCELLED)
        stopForegroundCompat()
        val msg = "ভিডিও তৈরি বাতিল করা হয়েছে"
        ExportJobManager.markCancelled(msg)
        updateNotification(NOTIF_ID_RESULT, buildSimpleResultNotification("এক্সপোর্ট বাতিল", msg))
      } catch (e: Exception) {
        e.printStackTrace()
        ExportSnapshotStore.deleteOrphanedPendingMedia(applicationContext)
        ExportSnapshotStore.clear(applicationContext, ExportSnapshotStore.STATE_FAILED)
        stopForegroundCompat()
        val msg = "ভিডিও তৈরি করতে সমস্যা হয়েছে। আবার চেষ্টা করুন।"
        ExportJobManager.markFailed(msg)
        updateNotification(NOTIF_ID_RESULT, buildSimpleResultNotification("ভিডিও তৈরি ব্যর্থ হয়েছে", msg))
      } finally {
        releaseWakeLock()
        stopSelf()
      }
    }
  }

  private fun handleCancel(timeout: Boolean = false) {
    cancelRequested = true
    // Mark terminal state immediately so any sudden restart never resurrects a cancelled job
    ExportSnapshotStore.deleteOrphanedPendingMedia(applicationContext)
    ExportSnapshotStore.clear(applicationContext, ExportSnapshotStore.STATE_CANCELLED)
    activeJob?.cancel()
    releaseWakeLock()
    stopForegroundCompat()
    val msg = if (timeout) {
      "সময় শেষ হওয়ায় ভিডিও তৈরি বন্ধ হয়েছে। আবার চেষ্টা করুন।"
    } else {
      "ভিডিও তৈরি বাতিল করা হয়েছে"
    }
    ExportJobManager.markCancelled(msg)
    updateNotification(NOTIF_ID_RESULT, buildSimpleResultNotification("এক্সপোর্ট বাতিল", msg))
    stopSelf()
  }

  private fun stopForegroundCompat() {
    try {
      ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    } catch (_: Exception) {}
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel = NotificationChannel(
        CHANNEL_ID,
        "ভিডিও এক্সপোর্ট",
        NotificationManager.IMPORTANCE_LOW
      ).apply {
        description = "ব্যাকগ্রাউন্ডে ভিডিও তৈরির অগ্রগতি ও ফলাফল"
      }
      getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }
  }

  private fun buildProgressNotification(title: String, progress: Float, statusText: String): Notification {
    val pct = (progress * 100f).roundToInt().coerceIn(0, 100)
    val openAppIntent = Intent(this, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val openPending = PendingIntent.getActivity(
      this,
      1,
      openAppIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val cancelIntent = Intent(this, VideoExportService::class.java).apply {
      action = ACTION_CANCEL
    }
    val cancelPending = PendingIntent.getService(
      this,
      2,
      cancelIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle("ভিডিও তৈরি হচ্ছে ${toBanglaDigits(pct)}%")
      .setContentText("$title • $statusText")
      .setProgress(100, pct, false)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setContentIntent(openPending)
      .addAction(0, "বাতিল করুন", cancelPending)
      .build()
  }

  private fun buildCompletedNotification(videoUri: Uri, title: String): Notification {
    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(videoUri, "video/mp4")
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val viewPending = PendingIntent.getActivity(
      this,
      3,
      viewIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val shareIntent = Intent.createChooser(
      Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, videoUri)
        putExtra(Intent.EXTRA_SUBJECT, title)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      },
      "ভিডিও শেয়ার করুন"
    )
    val sharePending = PendingIntent.getActivity(
      this,
      4,
      shareIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle("ভিডিও তৈরি হয়ে গেছে")
      .setContentText("$title — দেখতে ট্যাপ করুন")
      .setAutoCancel(true)
      .setContentIntent(viewPending)
      .addAction(0, "শেয়ার করুন", sharePending)
      .build()
  }

  private fun buildSimpleResultNotification(title: String, message: String): Notification {
    val openAppIntent = Intent(this, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val openPending = PendingIntent.getActivity(
      this,
      5,
      openAppIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle(title)
      .setContentText(message)
      .setAutoCancel(true)
      .setContentIntent(openPending)
      .build()
  }

  private fun updateNotification(id: Int, notification: Notification) {
    try {
      val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      nm?.notify(id, notification)
    } catch (_: Exception) {}
  }
}
