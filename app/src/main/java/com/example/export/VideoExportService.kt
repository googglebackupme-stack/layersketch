package com.example.export

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.ui.toBanglaDigits
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Foreground Service encoding the exported MP4 video independently of Activity lifecycle.
 * - Calls startForeground() FIRST with zero disk I/O and a generic Bangla title.
 * - Tries mediaProcessing (API 35+) -> dataSync (API 29+) -> type 0, catching ALL throwables.
 * - If foreground promotion still fails on a restricted OEM ROM, seamlessly hands off to
 *   in-process export via ExportJobManager instead of crashing.
 * - Holds a PARTIAL_WAKE_LOCK strictly during active encoding and releases it on finish/cancel/error.
 * - Survives minimize, screen off, rotation, and swipe-from-Recents (onTaskRemoved).
 * - Persists checkpoint + pending MediaStore URI and never resurrects completed/cancelled jobs.
 */
class VideoExportService : Service() {

  companion object {
    private const val TAG = "VideoExportService"

    const val ACTION_START = "com.example.export.ACTION_START"
    const val ACTION_CANCEL = "com.example.export.ACTION_CANCEL"
    const val EXTRA_AUTO_RECOVERED = "extra_auto_recovered"

    private const val CHANNEL_ID = "akibuki_video_export"
    private const val NOTIF_ID_PROGRESS = 4101
    private const val NOTIF_ID_RESULT = 4102
    private const val WAKE_LOCK_TAG = "Akibuki:VideoExportWakeLock"
    private const val WAKE_LOCK_TIMEOUT_MS = 15L * 60L * 1000L
    private const val GENERIC_NOTIF_TITLE = "ভিডিও তৈরি হচ্ছে"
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
    return try {
      when (intent?.action) {
        ACTION_CANCEL -> {
          handleCancel()
          START_NOT_STICKY
        }
        ACTION_START, null -> handleStart(intent)
        else -> START_NOT_STICKY
      }
    } catch (t: Throwable) {
      Log.e(TAG, "Unexpected error in onStartCommand", t)
      try {
        ExportSnapshotStore.deleteOrphanedPendingMedia(applicationContext)
        ExportSnapshotStore.clear(applicationContext, ExportSnapshotStore.STATE_FAILED)
      } catch (_: Throwable) {}
      releaseWakeLock()
      stopForegroundCompat()
      ExportJobManager.markFailed(ExportJobManager.GENERIC_ERROR_BN)
      try { stopSelf() } catch (_: Throwable) {}
      START_NOT_STICKY
    }
  }

  private fun handleStart(intent: Intent?): Int {
    // 1. Promote to foreground FIRST — zero disk I/O, generic Bangla title
    val promoted = promoteToForeground(
      buildSafeGenericProgressNotification()
    )

    val isAutoRecoveredFromRestart = (intent == null) || try {
      intent.getBooleanExtra(EXTRA_AUTO_RECOVERED, false)
    } catch (_: Throwable) {
      false
    }

    if (activeJob?.isActive == true) {
      return if (promoted) START_STICKY else START_NOT_STICKY
    }

    // 2. Now safely resolve snapshot from memory or recovery store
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
      try { stopSelf() } catch (_: Throwable) {}
      return START_NOT_STICKY
    }

    // 3. If foreground promotion failed across all types, fall back to in-process without crashing
    if (!promoted) {
      Log.e(TAG, "All startForeground() fallbacks failed; handing off to in-process export")
      ExportJobManager.handoffToInProcessFallback(applicationContext, snapshot, isAutoRecoveredFromRestart)
      try { stopSelf() } catch (_: Throwable) {}
      return START_NOT_STICKY
    }

    // 4. Foreground active — update notification title/status with real draft title and start encoding
    cancelRequested = false
    ExportJobManager.isServiceRunning = true
    ExportJobManager.isActiveAutoRecovered = isAutoRecoveredFromRestart
    ExportJobManager.activeFallbackNotice = null
    val initialStatus = if (isAutoRecoveredFromRestart) "আগের এক্সপোর্ট আবার শুরু হয়েছে" else "শুরু হচ্ছে..."
    updateNotification(
      NOTIF_ID_PROGRESS,
      buildProgressNotification(snapshot.draftTitle, 0.02f, initialStatus)
    )
    if (isAutoRecoveredFromRestart) {
      ExportJobManager.updateProgress(0.02f, initialStatus, snapshot.draftTitle)
    }
    startEncodingJob(snapshot)
    return START_STICKY
  }

  /**
   * Keep encoding alive when the user swipes the app away from Recents.
   */
  override fun onTaskRemoved(rootIntent: Intent?) {
    try {
      if (activeJob?.isActive == true || ExportJobManager.isRunning) {
        return
      }
      super.onTaskRemoved(rootIntent)
    } catch (t: Throwable) {
      Log.e(TAG, "onTaskRemoved error", t)
    }
  }

  override fun onTimeout(startId: Int, fgsType: Int) {
    try {
      handleCancel(timeout = true)
    } catch (t: Throwable) {
      Log.e(TAG, "onTimeout error", t)
      try { stopSelf() } catch (_: Throwable) {}
    }
  }

  override fun onDestroy() {
    cancelRequested = true
    try { activeJob?.cancel() } catch (_: Throwable) {}
    releaseWakeLock()
    try { serviceScope.cancel() } catch (_: Throwable) {}
    ExportJobManager.isServiceRunning = false
    super.onDestroy()
  }

  /**
   * Tries mediaProcessing (API 35+) -> dataSync (API 29+) -> type 0 (no type).
   * Catches ALL throwables so OEM ROM restrictions never crash the process.
   * Returns true if foreground promotion succeeded, false if caller must fall back to in-process.
   */
  private fun promoteToForeground(notification: Notification): Boolean {
    val candidates = ExportJobManager.buildForegroundTypeCandidates(Build.VERSION.SDK_INT)
    val chosenType = ExportJobManager.tryStartForegroundWithFallback(candidates) { fgsType ->
      ServiceCompat.startForeground(this, NOTIF_ID_PROGRESS, notification, fgsType)
    }
    return chosenType != null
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
    } catch (t: Throwable) {
      Log.e(TAG, "acquireWakeLock failed", t)
    }
  }

  private fun releaseWakeLock() {
    try {
      if (wakeLock?.isHeld == true) {
        wakeLock?.release()
      }
    } catch (t: Throwable) {
      Log.e(TAG, "releaseWakeLock failed", t)
    }
  }

  private fun startEncodingJob(snapshot: ImmutableExportSnapshot) {
    activeJob = serviceScope.launch {
      acquireWakeLock()
      try {
        ExportJobManager.executeExportPipeline(
          appContext = applicationContext,
          snapshot = snapshot,
          isCancelled = { cancelRequested },
          onProgressNotif = { frac, status ->
            updateNotification(
              NOTIF_ID_PROGRESS,
              buildProgressNotification(snapshot.draftTitle, frac, status)
            )
          },
          onResultNotif = { videoUri, message ->
            if (videoUri != null) {
              updateNotification(
                NOTIF_ID_RESULT,
                buildCompletedNotification(videoUri, snapshot.draftTitle)
              )
            } else if (cancelRequested) {
              updateNotification(
                NOTIF_ID_RESULT,
                buildSimpleResultNotification("এক্সপোর্ট বাতিল", message)
              )
            } else {
              updateNotification(
                NOTIF_ID_RESULT,
                buildSimpleResultNotification("ভিডিও তৈরি ব্যর্থ হয়েছে", message)
              )
            }
          },
          onFinishForeground = {
            stopForegroundCompat()
          }
        )
      } finally {
        activeJob = null
        releaseWakeLock()
        try { stopSelf() } catch (_: Throwable) {}
      }
    }
  }

  private fun handleCancel(timeout: Boolean = false) {
    cancelRequested = true
    // Mark terminal state immediately so any sudden restart never resurrects a cancelled job
    ExportSnapshotStore.deleteOrphanedPendingMedia(applicationContext)
    ExportSnapshotStore.clear(applicationContext, ExportSnapshotStore.STATE_CANCELLED)
    try { activeJob?.cancel() } catch (_: Throwable) {}
    releaseWakeLock()
    stopForegroundCompat()
    val msg = if (timeout) {
      "সময় শেষ হওয়ায় ভিডিও তৈরি বন্ধ হয়েছে। আবার চেষ্টা করুন।"
    } else {
      ExportJobManager.CANCELLED_BN
    }
    ExportJobManager.markCancelled(msg)
    updateNotification(NOTIF_ID_RESULT, buildSimpleResultNotification("এক্সপোর্ট বাতিল", msg))
    try { stopSelf() } catch (_: Throwable) {}
  }

  private fun stopForegroundCompat() {
    try {
      ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    } catch (t: Throwable) {
      Log.e(TAG, "stopForegroundCompat failed", t)
    }
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      try {
        val channel = NotificationChannel(
          CHANNEL_ID,
          "ভিডিও এক্সপোর্ট",
          NotificationManager.IMPORTANCE_LOW
        ).apply {
          description = "ব্যাকগ্রাউন্ডে ভিডিও তৈরির অগ্রগতি ও ফলাফল"
        }
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
      } catch (t: Throwable) {
        Log.e(TAG, "createNotificationChannel failed", t)
      }
    }
  }

  /**
   * Minimal notification with zero disk I/O used immediately in startForeground().
   */
  private fun buildSafeGenericProgressNotification(): Notification {
    return try {
      buildProgressNotification(GENERIC_NOTIF_TITLE, 0f, "শুরু হচ্ছে...")
    } catch (t: Throwable) {
      Log.e(TAG, "buildProgressNotification failed; using bare fallback notification", t)
      NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(android.R.drawable.stat_sys_upload)
        .setContentTitle(GENERIC_NOTIF_TITLE)
        .setOngoing(true)
        .build()
    }
  }

  private fun buildProgressNotification(title: String, progress: Float, statusText: String): Notification {
    val pct = (progress * 100f).roundToInt().coerceIn(0, 100)
    val builder = NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle(if (pct > 0) "ভিডিও তৈরি হচ্ছে ${toBanglaDigits(pct)}%" else GENERIC_NOTIF_TITLE)
      .setContentText(if (title == GENERIC_NOTIF_TITLE) statusText else "$title • $statusText")
      .setProgress(100, pct, pct == 0)
      .setOngoing(true)
      .setOnlyAlertOnce(true)

    try {
      val openAppIntent = Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
      val openPending = PendingIntent.getActivity(
        this,
        1,
        openAppIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )
      builder.setContentIntent(openPending)
    } catch (t: Throwable) {
      Log.e(TAG, "Failed to attach open PendingIntent", t)
    }

    try {
      val cancelIntent = Intent(this, VideoExportService::class.java).apply {
        action = ACTION_CANCEL
      }
      val cancelPending = PendingIntent.getService(
        this,
        2,
        cancelIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )
      builder.addAction(0, "বাতিল করুন", cancelPending)
    } catch (t: Throwable) {
      Log.e(TAG, "Failed to attach cancel PendingIntent", t)
    }

    return builder.build()
  }

  private fun buildCompletedNotification(videoUri: Uri, title: String): Notification {
    val builder = NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle("ভিডিও তৈরি হয়ে গেছে")
      .setContentText("$title — দেখতে ট্যাপ করুন")
      .setAutoCancel(true)

    try {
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
      builder.setContentIntent(viewPending)
    } catch (t: Throwable) {
      Log.e(TAG, "Failed to attach view PendingIntent", t)
    }

    try {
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
      builder.addAction(0, "শেয়ার করুন", sharePending)
    } catch (t: Throwable) {
      Log.e(TAG, "Failed to attach share PendingIntent", t)
    }

    return builder.build()
  }

  private fun buildSimpleResultNotification(title: String, message: String): Notification {
    val builder = NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle(title)
      .setContentText(message)
      .setAutoCancel(true)

    try {
      val openAppIntent = Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
      val openPending = PendingIntent.getActivity(
        this,
        5,
        openAppIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )
      builder.setContentIntent(openPending)
    } catch (t: Throwable) {
      Log.e(TAG, "Failed to attach result PendingIntent", t)
    }

    return builder.build()
  }

  private fun updateNotification(id: Int, notification: Notification) {
    try {
      val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      nm?.notify(id, notification)
    } catch (t: Throwable) {
      Log.e(TAG, "updateNotification failed", t)
    }
  }
}
