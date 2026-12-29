package com.example.model

import androidx.compose.ui.graphics.Color
import java.util.UUID

/**
 * Lightweight metadata for a saved recording Take belonging to a draft.
 * Stored in context.filesDir/takes/<draftId>/index.json so listing takes is instant
 * without loading full stroke arrays into memory.
 */
data class RecordingTakeMeta(
  val id: String = UUID.randomUUID().toString(),
  val draftId: String,
  val name: String,
  val createdAtMs: Long,
  val updatedAtMs: Long,
  val durationMs: Long,
  val strokeCount: Int,
  val thumbnailPath: String? = null,
  val hasBeenExported: Boolean = false,
  val lastExportedAtMs: Long? = null,
  val payloadPath: String,
  val isCorrupt: Boolean = false
)

/**
 * Full deterministic payload for a single Take.
 * Reuses DraftSerializer's existing JSON encoding for layers, strokes, brush snapshots,
 * fill ops, and timeline events (no parallel stroke format).
 */
data class RecordingTakePayload(
  val meta: RecordingTakeMeta,
  val canvasSize: CanvasSize,
  val canvasBackgroundColor: Color,
  val paperTexture: PaperTextureType,
  val layersSnapshot: List<Layer>,
  val activeLayerId: String,
  val recTargetLayerId: String,
  val recordedStrokes: List<PencilStroke>,
  val timelineEvents: List<TimelineLayerEvent> = emptyList(),
  val boardConfig: BoardLessonConfig? = null
)

/**
 * Active recording-append session state when continuing an existing Take.
 * Tracks the exact boundary between original take data and newly appended operations
 * so Undo and Cancel never touch the original take.
 */
data class AppendSessionState(
  val takeId: String,
  val takeName: String,
  val baseStrokeIds: Set<String>,
  val baseTimelineEventIds: Set<String>,
  val baseUndoDepth: Int,
  val lastTakeTimestampMs: Long,
  val sessionStartWallMs: Long,
  val pendingGapMs: Long,
  val hasAddedFirstStroke: Boolean = false,
  val baseCanvasSnapshot: CanvasStateSnapshot
) {
  /**
   * Computes a strictly monotonic timestamp positioned AFTER the take's last timestamp
   * plus the optional deliberate pause gap chosen by the user.
   */
  fun nextTimestampMs(nowWallMs: Long = System.currentTimeMillis()): Long {
    val elapsed = (nowWallMs - sessionStartWallMs).coerceAtLeast(1L)
    return lastTakeTimestampMs + pendingGapMs + elapsed
  }

  /**
   * Returns the deliberatePauseBeforeMs to attach to the next newly appended stroke
   * (non-zero only for the very first stroke of the append session).
   */
  fun consumeInitialPauseMs(): Pair<Long, AppendSessionState> {
    return if (!hasAddedFirstStroke && pendingGapMs > 0L) {
      pendingGapMs to copy(hasAddedFirstStroke = true)
    } else {
      0L to copy(hasAddedFirstStroke = true)
    }
  }
}

/**
 * Bound Take snapshot when exporting or previewing a specific Take from TakesSheet
 * without disturbing the live drawing canvas.
 */
data class ActiveExportTakeContext(
  val draftId: String,
  val takeId: String,
  val takeName: String,
  val layerName: String,
  val canvasSize: CanvasSize,
  val canvasColor: Color,
  val paperTexture: PaperTextureType,
  val layers: List<Layer>,
  val strokes: List<PencilStroke>,
  val timelineEvents: List<TimelineLayerEvent>,
  val boardConfig: BoardLessonConfig? = null
)
