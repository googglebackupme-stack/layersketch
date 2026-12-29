package com.example.export

import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.example.data.ExportedVideoItem
import com.example.data.StudioPreferences
import com.example.data.TakeRepository
import com.example.ui.GalleryExporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * UI state of the single active video export (foreground service or in-process fallback).
 */
sealed class ExportUiState {
  data object Idle : ExportUiState()
  data class Running(
    val progress: Float,
    val statusText: String,
    val draftTitle: String,
    val isAutoRecovered: Boolean = false,
    val fallbackNotice: String? = null
  ) : ExportUiState()
  data class Success(
    val videoUri: Uri,
    val draftTitle: String,
    val resolutionLabel: String,
    val durationLabel: String
  ) : ExportUiState()
  data class Cancelled(val message: String) : ExportUiState()
  data class Failed(val message: String) : ExportUiState()
}

/**
 * Result of attempting to start an export.
 */
enum class StartExportOutcome {
  STARTED_SERVICE,
  STARTED_IN_PROCESS,
  ALREADY_RUNNING,
  FAILED
}

/**
 * Orphaned export discovered on app relaunch after process death.
 */
data class InterruptedExportInfo(
  val draftTitle: String,
  val lastProgressPct: Int,
  val snapshot: ImmutableExportSnapshot?
)

/**
 * Process-wide singleton bridging VideoExportService (and the crash-proof in-process fallback)
 * with the Compose UI. Guarantees at most one active export at a time and keeps HomeScreen synced.
 */
object ExportJobManager {
  private const val TAG = "ExportJobManager"

  const val FALLBACK_NOTICE_BN =
    "এই ডিভাইসে ব্যাকগ্রাউন্ড এক্সপোর্ট চালু করা যায়নি — অ্যাপ খোলা রেখে ভিডিও তৈরি হচ্ছে।"
  const val GENERIC_ERROR_BN = "ভিডিও তৈরি করতে সমস্যা হয়েছে। আবার চেষ্টা করুন।"
  const val CANCELLED_BN = "ভিডিও তৈরি বাতিল করা হয়েছে"

  private val _state = MutableStateFlow<ExportUiState>(ExportUiState.Idle)
  val state: StateFlow<ExportUiState> = _state.asStateFlow()

  private val _exportedVideosVersion = MutableStateFlow(0L)
  val exportedVideosVersion: StateFlow<Long> = _exportedVideosVersion.asStateFlow()

  private val _takesVersion = MutableStateFlow(0L)
  val takesVersion: StateFlow<Long> = _takesVersion.asStateFlow()

  private val inProcessScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  @Volatile
  internal var activeSnapshot: ImmutableExportSnapshot? = null

  @Volatile
  var isServiceRunning: Boolean = false
    internal set

  @Volatile
  var isActiveAutoRecovered: Boolean = false
    internal set

  @Volatile
  internal var activeFallbackNotice: String? = null

  @Volatile
  private var activeInProcessJob: Job? = null

  @Volatile
  private var inProcessCancelRequested = false

  val isRunning: Boolean
    get() = _state.value is ExportUiState.Running ||
      isServiceRunning ||
      activeInProcessJob?.isActive == true

  /**
   * Returns ordered foreground service types to try for the given Android API level.
   * All returned types (> 0) are declared in AndroidManifest.xml.
   */
  internal fun buildForegroundTypeCandidates(sdkInt: Int): List<Int> = when {
    sdkInt >= 35 -> listOf(
      ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING,
      ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
      0
    )
    sdkInt >= Build.VERSION_CODES.Q -> listOf(
      ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
      0
    )
    else -> listOf(0)
  }

  /**
   * Attempts foreground promotion across candidates in order, catching ALL throwables
   * (SecurityException, ForegroundServiceStartNotAllowedException, InvalidForegroundServiceTypeException,
   * IllegalArgumentException, OEM-specific exceptions, etc.).
   * Returns the type that succeeded, or null if every candidate failed.
   */
  internal fun tryStartForegroundWithFallback(
    candidates: List<Int>,
    attempt: (Int) -> Unit
  ): Int? {
    for (type in candidates) {
      try {
        attempt(type)
        return type
      } catch (t: Throwable) {
        Log.e(TAG, "startForeground failed for fgsType=$type; trying next fallback", t)
      }
    }
    return null
  }

  /**
   * Starts a background export using an immutable snapshot.
   * If starting the foreground service throws on a restricted OEM ROM, seamlessly falls back
   * to in-process encoding with the in-app progress bar instead of crashing.
   */
  @Synchronized
  fun startExport(
    context: Context,
    snapshot: ImmutableExportSnapshot,
    isAutoRecovered: Boolean = false
  ): Boolean {
    val outcome = startExportWithOutcome(context, snapshot, isAutoRecovered)
    return outcome == StartExportOutcome.STARTED_SERVICE ||
      outcome == StartExportOutcome.STARTED_IN_PROCESS
  }

  @Synchronized
  fun startExportWithOutcome(
    context: Context,
    snapshot: ImmutableExportSnapshot,
    isAutoRecovered: Boolean = false
  ): StartExportOutcome {
    if (isRunning) {
      snapshot.recycleBgCopy()
      return StartExportOutcome.ALREADY_RUNNING
    }
    val appCtx = try {
      context.applicationContext
    } catch (_: Throwable) {
      context
    }
    return try {
      // Remove any leftover IS_PENDING MediaStore entry from a previously killed run
      ExportSnapshotStore.deleteOrphanedPendingMedia(appCtx)

      activeSnapshot?.recycleBgCopy()
      activeSnapshot = snapshot
      isServiceRunning = true
      isActiveAutoRecovered = isAutoRecovered
      activeFallbackNotice = null
      inProcessCancelRequested = false
      _state.value = ExportUiState.Running(
        progress = 0.02f,
        statusText = if (isAutoRecovered) "আগের এক্সপোর্ট আবার শুরু হয়েছে" else "শুরু হচ্ছে...",
        draftTitle = snapshot.draftTitle,
        isAutoRecovered = isAutoRecovered,
        fallbackNotice = null
      )
      ExportSnapshotStore.saveInProgress(appCtx, snapshot)

      val startIntent = Intent(appCtx, VideoExportService::class.java).apply {
        action = VideoExportService.ACTION_START
        putExtra(VideoExportService.EXTRA_AUTO_RECOVERED, isAutoRecovered)
      }
      try {
        ContextCompat.startForegroundService(appCtx, startIntent)
        StartExportOutcome.STARTED_SERVICE
      } catch (t: Throwable) {
        Log.e(TAG, "startForegroundService failed; falling back to in-process export", t)
        isServiceRunning = false
        handoffToInProcessFallbackLocked(appCtx, snapshot, isAutoRecovered)
        StartExportOutcome.STARTED_IN_PROCESS
      }
    } catch (t: Throwable) {
      Log.e(TAG, "startExportWithOutcome failed unexpectedly", t)
      isServiceRunning = false
      isActiveAutoRecovered = false
      activeFallbackNotice = null
      ExportSnapshotStore.clear(appCtx, ExportSnapshotStore.STATE_FAILED)
      activeSnapshot?.recycleBgCopy()
      activeSnapshot = null
      _state.value = ExportUiState.Failed(GENERIC_ERROR_BN)
      StartExportOutcome.FAILED
    }
  }

  /**
   * Called when VideoExportService starts but the OS/OEM ROM rejects every startForeground() type.
   * Keeps the export alive in-process with the in-app progress bar and displays a Bangla notice.
   */
  @Synchronized
  internal fun handoffToInProcessFallback(
    context: Context,
    snapshot: ImmutableExportSnapshot,
    isAutoRecovered: Boolean = false
  ) {
    val appCtx = try {
      context.applicationContext
    } catch (_: Throwable) {
      context
    }
    if (activeInProcessJob?.isActive == true) {
      return
    }
    isServiceRunning = false
    handoffToInProcessFallbackLocked(appCtx, snapshot, isAutoRecovered)
  }

  private fun handoffToInProcessFallbackLocked(
    appCtx: Context,
    snapshot: ImmutableExportSnapshot,
    isAutoRecovered: Boolean
  ) {
    activeSnapshot = snapshot
    isActiveAutoRecovered = isAutoRecovered
    activeFallbackNotice = FALLBACK_NOTICE_BN
    inProcessCancelRequested = false
    _state.value = ExportUiState.Running(
      progress = 0.02f,
      statusText = "শুরু হচ্ছে...",
      draftTitle = snapshot.draftTitle,
      isAutoRecovered = isAutoRecovered,
      fallbackNotice = FALLBACK_NOTICE_BN
    )
    postToastOnMain(appCtx, FALLBACK_NOTICE_BN)
    activeInProcessJob = inProcessScope.launch {
      try {
        executeExportPipeline(
          appContext = appCtx,
          snapshot = snapshot,
          isCancelled = { inProcessCancelRequested },
          onProgressNotif = { _, _ -> },
          onResultNotif = { _, _ -> },
          onFinishForeground = {}
        )
      } finally {
        activeInProcessJob = null
      }
    }
  }

  fun cancelExport(context: Context) {
    if (!isRunning) return
    val appCtx = try {
      context.applicationContext
    } catch (_: Throwable) {
      context
    }
    val inProc = activeInProcessJob
    if (inProc != null && inProc.isActive) {
      inProcessCancelRequested = true
      ExportSnapshotStore.deleteOrphanedPendingMedia(appCtx)
      ExportSnapshotStore.clear(appCtx, ExportSnapshotStore.STATE_CANCELLED)
      inProc.cancel()
      activeInProcessJob = null
      markCancelled(CANCELLED_BN)
      return
    }
    val cancelIntent = Intent(appCtx, VideoExportService::class.java).apply {
      action = VideoExportService.ACTION_CANCEL
    }
    try {
      appCtx.startService(cancelIntent)
    } catch (t: Throwable) {
      Log.e(TAG, "cancelExport startService failed; forcing cancel cleanup", t)
      ExportSnapshotStore.deleteOrphanedPendingMedia(appCtx)
      ExportSnapshotStore.clear(appCtx, ExportSnapshotStore.STATE_CANCELLED)
      markCancelled(CANCELLED_BN)
    }
  }

  fun dismissBanner() {
    if (_state.value !is ExportUiState.Running) {
      _state.value = ExportUiState.Idle
    }
  }

  fun notifyTakesChanged() {
    _takesVersion.value = _takesVersion.value + 1L
  }

  internal fun updateProgress(progress: Float, statusText: String, draftTitle: String) {
    _state.value = ExportUiState.Running(
      progress = progress.coerceIn(0f, 1f),
      statusText = statusText,
      draftTitle = draftTitle,
      isAutoRecovered = isActiveAutoRecovered,
      fallbackNotice = activeFallbackNotice
    )
  }

  internal fun markSuccess(
    videoUri: Uri,
    draftTitle: String,
    resolutionLabel: String,
    durationLabel: String
  ) {
    isServiceRunning = false
    isActiveAutoRecovered = false
    activeFallbackNotice = null
    activeSnapshot?.recycleBgCopy()
    activeSnapshot = null
    _exportedVideosVersion.value = _exportedVideosVersion.value + 1L
    _state.value = ExportUiState.Success(
      videoUri = videoUri,
      draftTitle = draftTitle,
      resolutionLabel = resolutionLabel,
      durationLabel = durationLabel
    )
  }

  internal fun markCancelled(message: String) {
    isServiceRunning = false
    isActiveAutoRecovered = false
    activeFallbackNotice = null
    activeSnapshot?.recycleBgCopy()
    activeSnapshot = null
    _state.value = ExportUiState.Cancelled(message)
  }

  internal fun markFailed(message: String) {
    isServiceRunning = false
    isActiveAutoRecovered = false
    activeFallbackNotice = null
    activeSnapshot?.recycleBgCopy()
    activeSnapshot = null
    _state.value = ExportUiState.Failed(message)
  }

  /**
   * Shared encoding pipeline used by both VideoExportService and the in-process fallback.
   * Handles checkpoint persistence, clean cancellation, MediaStore cleanup, Take export marking,
   * and error handling without ever throwing out of the coroutine.
   */
  internal suspend fun executeExportPipeline(
    appContext: Context,
    snapshot: ImmutableExportSnapshot,
    isCancelled: () -> Boolean,
    onProgressNotif: (Float, String) -> Unit,
    onResultNotif: (Uri?, String) -> Unit,
    onFinishForeground: () -> Unit
  ) {
    var lastNotifPct = -1
    var lastCheckpointPct = -1
    try {
      val videoUri = GalleryExporter.saveLayerRecordingToGallery(
        context = appContext,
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
        boardConfig = snapshot.boardConfig,
        customHandConfig = snapshot.customHandConfig,
        onMediaStoreUriCreated = { uri ->
          ExportSnapshotStore.savePendingMediaUri(appContext, uri.toString())
        },
        onProgress = { status, frac ->
          if (!isCancelled()) {
            val pct = (frac * 100f).roundToInt().coerceIn(0, 100)
            updateProgress(frac, status, snapshot.draftTitle)
            if (pct != lastCheckpointPct && (pct == 100 || pct - lastCheckpointPct >= 5 || lastCheckpointPct < 0)) {
              lastCheckpointPct = pct
              ExportSnapshotStore.updateCheckpoint(appContext, pct, status)
            }
            if (pct != lastNotifPct && (pct == 100 || pct - lastNotifPct >= 3 || lastNotifPct < 0)) {
              lastNotifPct = pct
              onProgressNotif(frac, status)
            }
          }
        }
      )

      if (isCancelled()) {
        ExportSnapshotStore.deleteOrphanedPendingMedia(appContext)
        ExportSnapshotStore.clear(appContext, ExportSnapshotStore.STATE_CANCELLED)
        onFinishForeground()
        markCancelled(CANCELLED_BN)
        return
      }

      ExportSnapshotStore.clearPendingMediaUri(appContext)
      ExportSnapshotStore.clear(appContext, ExportSnapshotStore.STATE_COMPLETED)
      onFinishForeground()

      if (videoUri != null) {
        try {
          StudioPreferences.addExportedVideo(
            appContext,
            ExportedVideoItem(
              uriString = videoUri.toString(),
              title = snapshot.draftTitle,
              timestampMs = System.currentTimeMillis(),
              resolutionLabel = snapshot.reelConfig.resolution.label,
              durationLabel = snapshot.durationLabel
            )
          )
        } catch (t: Throwable) {
          Log.e(TAG, "Failed to record exported video metadata", t)
        }
        // Mark the exported take even if the UI was closed
        if (!snapshot.draftId.isNullOrBlank() && !snapshot.takeId.isNullOrBlank()) {
          try {
            TakeRepository(appContext).markTakeExported(snapshot.draftId, snapshot.takeId)
            notifyTakesChanged()
          } catch (t: Throwable) {
            Log.e(TAG, "Failed to mark take exported", t)
          }
        }
        markSuccess(
          videoUri = videoUri,
          draftTitle = snapshot.draftTitle,
          resolutionLabel = snapshot.reelConfig.resolution.label,
          durationLabel = snapshot.durationLabel
        )
        onResultNotif(videoUri, "ভিডিও তৈরি হয়ে গেছে")
      } else {
        markFailed(GENERIC_ERROR_BN)
        onResultNotif(null, GENERIC_ERROR_BN)
      }
    } catch (_: CancellationException) {
      ExportSnapshotStore.deleteOrphanedPendingMedia(appContext)
      ExportSnapshotStore.clear(appContext, ExportSnapshotStore.STATE_CANCELLED)
      onFinishForeground()
      markCancelled(CANCELLED_BN)
      onResultNotif(null, CANCELLED_BN)
    } catch (t: Throwable) {
      Log.e(TAG, "Export pipeline failed", t)
      ExportSnapshotStore.deleteOrphanedPendingMedia(appContext)
      ExportSnapshotStore.clear(appContext, ExportSnapshotStore.STATE_FAILED)
      onFinishForeground()
      markFailed(GENERIC_ERROR_BN)
      onResultNotif(null, GENERIC_ERROR_BN)
    }
  }

  /**
   * Checks if a previous export was interrupted (e.g. process killed) while not currently running.
   * Cancelled/completed/failed jobs never trigger recovery.
   */
  fun checkInterruptedExport(context: Context): InterruptedExportInfo? {
    if (isRunning) return null
    return try {
      val appCtx = context.applicationContext
      if (!ExportSnapshotStore.hasOrphanedExport(appCtx)) return null
      InterruptedExportInfo(
        draftTitle = ExportSnapshotStore.loadOrphanedTitle(appCtx),
        lastProgressPct = ExportSnapshotStore.loadLastCheckpointPct(appCtx),
        snapshot = ExportSnapshotStore.loadRecoverySnapshot(appCtx)
      )
    } catch (t: Throwable) {
      Log.e(TAG, "checkInterruptedExport failed", t)
      null
    }
  }

  fun clearInterruptedMarker(context: Context) {
    try {
      val appCtx = context.applicationContext
      ExportSnapshotStore.deleteOrphanedPendingMedia(appCtx)
      ExportSnapshotStore.clear(appCtx, ExportSnapshotStore.STATE_CANCELLED)
    } catch (t: Throwable) {
      Log.e(TAG, "clearInterruptedMarker failed", t)
    }
  }

  private fun postToastOnMain(appCtx: Context, message: String) {
    try {
      Handler(Looper.getMainLooper()).post {
        try {
          Toast.makeText(appCtx, message, Toast.LENGTH_LONG).show()
        } catch (_: Throwable) {}
      }
    } catch (_: Throwable) {}
  }
}
