package com.example.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * UI state of the single active background video export.
 */
sealed class ExportUiState {
  data object Idle : ExportUiState()
  data class Running(
    val progress: Float,
    val statusText: String,
    val draftTitle: String,
    val isAutoRecovered: Boolean = false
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
 * Orphaned export discovered on app relaunch after process death.
 */
data class InterruptedExportInfo(
  val draftTitle: String,
  val lastProgressPct: Int,
  val snapshot: ImmutableExportSnapshot?
)

/**
 * Process-wide singleton bridging VideoExportService with the Compose UI.
 * Guarantees at most one active export at a time and keeps HomeScreen video list synced.
 */
object ExportJobManager {
  private val _state = MutableStateFlow<ExportUiState>(ExportUiState.Idle)
  val state: StateFlow<ExportUiState> = _state.asStateFlow()

  private val _exportedVideosVersion = MutableStateFlow(0L)
  val exportedVideosVersion: StateFlow<Long> = _exportedVideosVersion.asStateFlow()

  private val _takesVersion = MutableStateFlow(0L)
  val takesVersion: StateFlow<Long> = _takesVersion.asStateFlow()

  @Volatile
  internal var activeSnapshot: ImmutableExportSnapshot? = null

  @Volatile
  var isServiceRunning: Boolean = false
    internal set

  @Volatile
  var isActiveAutoRecovered: Boolean = false
    internal set

  val isRunning: Boolean
    get() = _state.value is ExportUiState.Running || isServiceRunning

  /**
   * Starts a background export using an immutable snapshot.
   * Returns false if another export is already running (single-export guard).
   */
  @Synchronized
  fun startExport(
    context: Context,
    snapshot: ImmutableExportSnapshot,
    isAutoRecovered: Boolean = false
  ): Boolean {
    if (isRunning) {
      snapshot.recycleBgCopy()
      return false
    }
    val appCtx = context.applicationContext
    // Remove any leftover IS_PENDING MediaStore entry from a previously killed run
    ExportSnapshotStore.deleteOrphanedPendingMedia(appCtx)

    activeSnapshot?.recycleBgCopy()
    activeSnapshot = snapshot
    isServiceRunning = true
    isActiveAutoRecovered = isAutoRecovered
    _state.value = ExportUiState.Running(
      progress = 0.02f,
      statusText = if (isAutoRecovered) "আগের এক্সপোর্ট আবার শুরু হয়েছে" else "এক্সপোর্ট শুরু হচ্ছে...",
      draftTitle = snapshot.draftTitle,
      isAutoRecovered = isAutoRecovered
    )
    ExportSnapshotStore.saveInProgress(appCtx, snapshot)

    val startIntent = Intent(appCtx, VideoExportService::class.java).apply {
      action = VideoExportService.ACTION_START
      putExtra(VideoExportService.EXTRA_AUTO_RECOVERED, isAutoRecovered)
    }
    return try {
      ContextCompat.startForegroundService(appCtx, startIntent)
      true
    } catch (_: Exception) {
      isServiceRunning = false
      isActiveAutoRecovered = false
      ExportSnapshotStore.clear(appCtx, ExportSnapshotStore.STATE_FAILED)
      activeSnapshot?.recycleBgCopy()
      activeSnapshot = null
      _state.value = ExportUiState.Failed("ব্যাকগ্রাউন্ড এক্সপোর্ট চালু করা যায়নি")
      false
    }
  }

  fun cancelExport(context: Context) {
    if (!isRunning) return
    val appCtx = context.applicationContext
    val cancelIntent = Intent(appCtx, VideoExportService::class.java).apply {
      action = VideoExportService.ACTION_CANCEL
    }
    try {
      appCtx.startService(cancelIntent)
    } catch (_: Exception) {
      ExportSnapshotStore.deleteOrphanedPendingMedia(appCtx)
      ExportSnapshotStore.clear(appCtx, ExportSnapshotStore.STATE_CANCELLED)
      markCancelled("ভিডিও তৈরি বাতিল করা হয়েছে")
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
      isAutoRecovered = isActiveAutoRecovered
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
    activeSnapshot?.recycleBgCopy()
    activeSnapshot = null
    _state.value = ExportUiState.Cancelled(message)
  }

  internal fun markFailed(message: String) {
    isServiceRunning = false
    isActiveAutoRecovered = false
    activeSnapshot?.recycleBgCopy()
    activeSnapshot = null
    _state.value = ExportUiState.Failed(message)
  }

  /**
   * Checks if a previous export was interrupted (e.g. process killed) while not currently running.
   * Cancelled/completed/failed jobs never trigger recovery.
   */
  fun checkInterruptedExport(context: Context): InterruptedExportInfo? {
    if (isRunning) return null
    val appCtx = context.applicationContext
    if (!ExportSnapshotStore.hasOrphanedExport(appCtx)) return null
    return InterruptedExportInfo(
      draftTitle = ExportSnapshotStore.loadOrphanedTitle(appCtx),
      lastProgressPct = ExportSnapshotStore.loadLastCheckpointPct(appCtx),
      snapshot = ExportSnapshotStore.loadRecoverySnapshot(appCtx)
    )
  }

  fun clearInterruptedMarker(context: Context) {
    val appCtx = context.applicationContext
    ExportSnapshotStore.deleteOrphanedPendingMedia(appCtx)
    ExportSnapshotStore.clear(appCtx, ExportSnapshotStore.STATE_CANCELLED)
  }
}
