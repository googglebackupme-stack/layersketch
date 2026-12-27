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
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.data.ExportedVideoItem
import com.example.data.StudioPreferences
import com.example.ui.GalleryExporter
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
 * Shows live Bangla progress notification with a "বাতিল করুন" action and a completion
 * notification that opens/shares the finished MP4.
 */
class VideoExportService : Service() {

  companion object {
    const val ACTION_START = "com.example.export.ACTION_START"
    const val ACTION_CANCEL = "com.example.export.ACTION_CANCEL"

    private const val CHANNEL_ID = "akibuki_video_export"
    private const val NOTIF_ID_PROGRESS = 4101
    private const val NOTIF_ID_RESULT = 4102
  }

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var activeJob: Job? = null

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
        val snapshot = ExportJobManager.activeSnapshot ?: ExportSnapshotStore.loadRecoverySnapshot(this)
        if (snapshot == null) {
          ExportSnapshotStore.clear(this)
          ExportJobManager.markFailed("এক্সপোর্ট ডেটা পাওয়া যায়নি")
          stopSelf()
          return START_NOT_STICKY
        }
        if (activeJob?.isActive == true) {
          return START_NOT_STICKY
        }
        ExportJobManager.isServiceRunning = true
        promoteToForeground(buildProgressNotification(snapshot.draftTitle, 0.02f, "শুরু হচ্ছে..."))
        startEncodingJob(snapshot)
      }
    }
    return START_NOT_STICKY
  }

  override fun onTimeout(startId: Int, fgsType: Int) {
    handleCancel(timeout = true)
  }

  override fun onDestroy() {
    activeJob?.cancel()
    serviceScope.cancel()
    ExportJobManager.isServiceRunning = false
    super.onDestroy()
  }

  private fun promoteToForeground(notification: Notification) {
    val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
    } else 0
    ServiceCompat.startForeground(this, NOTIF_ID_PROGRESS, notification, type)
  }

  private fun startEncodingJob(snapshot: ImmutableExportSnapshot) {
    activeJob = serviceScope.launch {
      var lastNotifPct = -1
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
          onProgress = { status, frac ->
            val pct = (frac * 100f).roundToInt().coerceIn(0, 100)
            ExportJobManager.updateProgress(frac, status, snapshot.draftTitle)
            if (pct != lastNotifPct && (pct == 100 || pct - lastNotifPct >= 3 || lastNotifPct < 0)) {
              lastNotifPct = pct
              updateNotification(
                NOTIF_ID_PROGRESS,
                buildProgressNotification(snapshot.draftTitle, frac, status)
              )
            }
          }
        )

        ExportSnapshotStore.clear(applicationContext)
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
        ExportSnapshotStore.clear(applicationContext)
        stopForegroundCompat()
        val msg = "ভিডিও তৈরি বাতিল করা হয়েছে"
        ExportJobManager.markCancelled(msg)
        updateNotification(NOTIF_ID_RESULT, buildSimpleResultNotification("এক্সপোর্ট বাতিল", msg))
      } catch (e: Exception) {
        e.printStackTrace()
        ExportSnapshotStore.clear(applicationContext)
        stopForegroundCompat()
        val msg = "ভিডিও তৈরি করতে সমস্যা হয়েছে। আবার চেষ্টা করুন।"
        ExportJobManager.markFailed(msg)
        updateNotification(NOTIF_ID_RESULT, buildSimpleResultNotification("ভিডিও তৈরি ব্যর্থ হয়েছে", msg))
      } finally {
        stopSelf()
      }
    }
  }

  private fun handleCancel(timeout: Boolean = false) {
    activeJob?.cancel()
    ExportSnapshotStore.clear(applicationContext)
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
      .setContentTitle("ভিডিও তৈরি হচ্ছে ($pct%)")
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
