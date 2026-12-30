package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BoardLessonConfig
import com.example.model.Layer
import com.example.model.PencilStroke
import com.example.model.TimelineLayerEvent
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri

const val MSG_RECORD_FIRST_FOR_PREVIEW = "আগে রেকর্ড করুন, তারপর ভিডিও দেখতে পারবেন"

enum class PreviewTapAction {
  SHOW_NEED_RECORDING_MESSAGE,
  FINISH_APPEND_AND_PREVIEW,
  STOP_SAVE_TAKE_AND_PREVIEW,
  OPEN_EXISTING_PREVIEW
}

enum class CanvasLeaveReason {
  RECORDING,
  UNSAVED_BOARD_LESSON,
  UNSAVED_STROKES
}

enum class PendingLeaveAction {
  GO_HOME,
  OPEN_CREATOR,
  OPEN_SETTINGS
}

/**
 * Pure decision helper determining what tapping "ভিডিও দেখুন" should do so
 * previewing repeatedly never duplicates takes or loses active strokes.
 */
fun resolvePreviewTapAction(
  isLiveRecording: Boolean,
  hasAppendSession: Boolean,
  liveRecordedStrokeCount: Int,
  hasSavedTakeForDraft: Boolean,
  hasBoundTakeForDraft: Boolean
): PreviewTapAction {
  return when {
    hasAppendSession -> PreviewTapAction.FINISH_APPEND_AND_PREVIEW
    isLiveRecording && liveRecordedStrokeCount > 0 -> PreviewTapAction.STOP_SAVE_TAKE_AND_PREVIEW
    isLiveRecording && liveRecordedStrokeCount == 0 -> PreviewTapAction.SHOW_NEED_RECORDING_MESSAGE
    hasBoundTakeForDraft || liveRecordedStrokeCount > 0 || hasSavedTakeForDraft ->
      PreviewTapAction.OPEN_EXISTING_PREVIEW
    else -> PreviewTapAction.SHOW_NEED_RECORDING_MESSAGE
  }
}

/**
 * Pure decision helper for whether leaving the canvas/board editor should prompt
 * the Bangla "পিছনে যাবেন?" warning dialog.
 */
fun resolveCanvasLeaveReason(
  isLiveRecording: Boolean,
  hasAppendSession: Boolean,
  hasUnsavedChanges: Boolean,
  isBoardLesson: Boolean
): CanvasLeaveReason? {
  return when {
    isLiveRecording || hasAppendSession -> CanvasLeaveReason.RECORDING
    hasUnsavedChanges && isBoardLesson -> CanvasLeaveReason.UNSAVED_BOARD_LESSON
    hasUnsavedChanges -> CanvasLeaveReason.UNSAVED_STROKES
    else -> null
  }
}

/**
 * Fast deterministic fingerprint covering strokes, layer state, recorded strokes,
 * timeline events, and board-lesson metadata (pages, voice, subtitles, title).
 */
fun computeDraftContentFingerprint(
  draftId: String,
  draftTitle: String,
  canvasColorArgb: Int,
  paperTextureName: String,
  layers: List<Layer>,
  recordedStrokes: List<PencilStroke>,
  timelineEvents: List<TimelineLayerEvent>,
  boardConfig: BoardLessonConfig?
): Int {
  var h = 17
  h = 31 * h + draftId.hashCode()
  h = 31 * h + draftTitle.hashCode()
  h = 31 * h + canvasColorArgb
  h = 31 * h + paperTextureName.hashCode()
  h = 31 * h + layers.size
  for (layer in layers) {
    h = 31 * h + layer.id.hashCode()
    h = 31 * h + layer.name.hashCode()
    h = 31 * h + (if (layer.visible) 1 else 0)
    h = 31 * h + (if (layer.locked) 1 else 0)
    h = 31 * h + (layer.opacity * 1000f).toInt()
    h = 31 * h + layer.strokes.size
    val last = layer.strokes.lastOrNull()
    if (last != null) {
      h = 31 * h + last.id.hashCode()
      h = 31 * h + last.points.size
    }
    var ptSum = 0
    for (s in layer.strokes) ptSum += s.points.size
    h = 31 * h + ptSum
  }
  h = 31 * h + recordedStrokes.size
  h = 31 * h + (recordedStrokes.firstOrNull()?.id?.hashCode() ?: 0)
  h = 31 * h + (recordedStrokes.lastOrNull()?.id?.hashCode() ?: 0)
  h = 31 * h + timelineEvents.size
  h = 31 * h + (timelineEvents.lastOrNull()?.id?.hashCode() ?: 0)
  if (boardConfig != null) {
    h = 31 * h + boardConfig.template.name.hashCode()
    h = 31 * h + boardConfig.seriesTitle.hashCode()
    h = 31 * h + boardConfig.bookName.hashCode()
    h = 31 * h + (if (boardConfig.showBookNameProp) 1 else 0)
    h = 31 * h + (if (boardConfig.showHand) 1 else 0)
    h = 31 * h + (if (boardConfig.showSubtitles) 1 else 0)
    h = 31 * h + boardConfig.subtitleSize.name.hashCode()
    h = 31 * h + (if (boardConfig.highlightCurrentWord) 1 else 0)
    h = 31 * h + (boardConfig.voiceAudioPath?.hashCode() ?: 0)
    h = 31 * h + (boardConfig.voiceVolume * 100f).toInt()
    h = 31 * h + boardConfig.subtitles.size
    for (sub in boardConfig.subtitles) {
      h = 31 * h + sub.id.hashCode()
      h = 31 * h + sub.text.hashCode()
      h = 31 * h + sub.startMs.hashCode()
      h = 31 * h + sub.endMs.hashCode()
    }
    h = 31 * h + boardConfig.activePageIndex
    h = 31 * h + boardConfig.pages.size
    for (page in boardConfig.pages) {
      h = 31 * h + page.id.hashCode()
      h = 31 * h + page.label.hashCode()
      h = 31 * h + page.strokes.size
      h = 31 * h + (page.strokes.lastOrNull()?.id?.hashCode() ?: 0)
    }
    h = 31 * h + boardConfig.boardActions.size
    h = 31 * h + (boardConfig.boardActions.lastOrNull()?.id?.hashCode() ?: 0)
  }
  return h
}

/**
 * Slim top utility strip placed directly beneath SketchbookTopBar (never covers canvas center or dock).
 * In board-class mode it hosts the editable board title/page pill alongside "ভিডিও দেখুন" in one row.
 */
@Composable
fun CanvasPreviewActionBar(
  boardConfig: BoardLessonConfig?,
  hasRecordingToPreview: Boolean,
  isLiveRecording: Boolean,
  onOpenBoardTitleEditor: () -> Unit,
  onPreviewVideoClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val isBoardMode = boardConfig != null && boardConfig.isActiveBoardClass
  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 10.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    if (isBoardMode && boardConfig != null) {
      Surface(
        onClick = onOpenBoardTitleEditor,
        shape = RoundedCornerShape(12.dp),
        color = Color(boardConfig.template.boardSurfaceColorArgb).copy(alpha = 0.94f),
        border = BorderStroke(1.dp, AkibukiColors.LightBorder),
        modifier = Modifier
          .weight(1f)
          .heightIn(min = 48.dp)
          .testTag("board_top_title_chip")
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "${boardConfig.effectiveSeriesTitle()}  •  ${boardConfig.toPageIndicatorText()}",
            fontFamily = HindSiliguri,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = if (boardConfig.template.isDarkSurface) Color(0xFFFAF6EA) else AkibukiColors.LightInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
    } else {
      Spacer(modifier = Modifier.weight(1f))
    }

    val isHighlighted = hasRecordingToPreview || isLiveRecording
    Surface(
      onClick = onPreviewVideoClick,
      shape = RoundedCornerShape(24.dp),
      color = if (isHighlighted) AkibukiColors.LightPrimary else AkibukiColors.LightSurface,
      border = if (isHighlighted) null else BorderStroke(1.dp, AkibukiColors.LightPrimary.copy(alpha = 0.45f)),
      shadowElevation = if (isHighlighted) 2.dp else 0.dp,
      modifier = Modifier
        .heightIn(min = 48.dp)
        .testTag("canvas_preview_video_btn")
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
      ) {
        Icon(
          imageVector = Icons.Default.PlayArrow,
          contentDescription = null,
          tint = if (isHighlighted) Color.White else AkibukiColors.LightPrimary,
          modifier = Modifier.size(18.dp)
        )
        Text(
          text = "ভিডিও দেখুন",
          fontFamily = HindSiliguri,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          color = if (isHighlighted) Color.White else AkibukiColors.LightPrimary,
          maxLines = 1
        )
      }
    }
  }
}

/**
 * Confirmation dialog shown when pressing Back or leaving via bottom navigation
 * while recording, or when there are unsaved strokes or board-lesson edits.
 */
@Composable
fun CanvasBackWarningDialog(
  reason: CanvasLeaveReason,
  recordedStrokesCount: Int,
  recordingElapsedSeconds: Int,
  onStay: () -> Unit,
  onSaveAndLeave: () -> Unit,
  onDiscardAndLeave: () -> Unit
) {
  var showDiscardConfirm by remember { mutableStateOf(false) }

  if (showDiscardConfirm) {
    AlertDialog(
      onDismissRequest = { showDiscardConfirm = false },
      containerColor = AkibukiColors.LightSurface,
      shape = AkibukiRadii.Card,
      title = {
        Text(
          text = "সত্যিই সেভ না করে যাবেন?",
          fontFamily = HindSiliguri,
          fontWeight = FontWeight.Bold,
          fontSize = 17.sp,
          color = AkibukiColors.LightInk
        )
      },
      text = {
        Text(
          text = if (reason == CanvasLeaveReason.RECORDING) {
            "চলমান রেকর্ডিং ও সেভ না করা পরিবর্তনগুলো বাদ পড়বে। এটি আর ফিরিয়ে আনা যাবে না।"
          } else {
            "শেষবার সেভ করার পরের পরিবর্তনগুলো বাদ পড়বে।"
          },
          fontFamily = HindSiliguri,
          fontSize = 14.sp,
          color = AkibukiColors.LightSecondary
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showDiscardConfirm = false
            onDiscardAndLeave()
          },
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.RecordRed),
          shape = AkibukiRadii.Button,
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("leave_discard_confirm_btn")
        ) {
          Text(
            text = "হ্যাঁ, বাদ দিন",
            fontFamily = HindSiliguri,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
          )
        }
      },
      dismissButton = {
        OutlinedButton(
          onClick = { showDiscardConfirm = false },
          shape = AkibukiRadii.Button,
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("leave_discard_cancel_btn")
        ) {
          Text(
            text = "ফিরে থাকুন",
            fontFamily = HindSiliguri,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightInk
          )
        }
      }
    )
    return
  }

  val message = when (reason) {
    CanvasLeaveReason.RECORDING -> {
      val strokesLabel = toBanglaDigits(recordedStrokesCount)
      val secLabel = toBanglaDigits(recordingElapsedSeconds)
      "রেকর্ডিং চলছে ($strokesLabel স্ট্রোক, $secLabel সে.) — পিছনে গেলে রেকর্ডিং থেমে সেভ হবে।"
    }
    CanvasLeaveReason.UNSAVED_BOARD_LESSON ->
      "বোর্ড ক্লাসের অসম্পূর্ণ পরিবর্তন (পেজ/ভয়েস/সাবটাইটেল) সেভ করা হয়নি।"
    CanvasLeaveReason.UNSAVED_STROKES ->
      "সেভ না করা আঁকা আছে — পিছনে যাওয়ার আগে সেভ করে নিতে পারেন।"
  }

  AlertDialog(
    onDismissRequest = onStay,
    containerColor = AkibukiColors.LightSurface,
    shape = AkibukiRadii.Card,
    title = {
      Text(
        text = "পিছনে যাবেন?",
        fontFamily = HindSiliguri,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        color = AkibukiColors.LightInk
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = message,
          fontFamily = HindSiliguri,
          fontSize = 14.sp,
          color = AkibukiColors.LightSecondary,
          lineHeight = 21.sp
        )
        // Primary action: Stay on canvas
        Button(
          onClick = onStay,
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
          shape = AkibukiRadii.Button,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("leave_dialog_stay_btn")
        ) {
          Text(
            text = "থাকুন",
            fontFamily = HindSiliguri,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
          )
        }
        // Safe leave action: Save draft/take then leave
        OutlinedButton(
          onClick = onSaveAndLeave,
          border = BorderStroke(1.2.dp, AkibukiColors.LightPrimary),
          shape = AkibukiRadii.Button,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(
              if (reason == CanvasLeaveReason.RECORDING) "leave_dialog_stop_save_btn"
              else "leave_dialog_save_btn"
            )
        ) {
          Text(
            text = if (reason == CanvasLeaveReason.RECORDING) "রেকর্ডিং থামিয়ে যান" else "সেভ করে যান",
            fontFamily = HindSiliguri,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightPrimary
          )
        }
      }
    },
    confirmButton = {},
    dismissButton = {
      TextButton(
        onClick = { showDiscardConfirm = true },
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("leave_dialog_discard_btn")
      ) {
        Text(
          text = "সেভ না করে যান",
          fontFamily = HindSiliguri,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.RecordRed
        )
      }
    }
  )
}

fun syncBoardWithStrokes(
  boardConfig: BoardLessonConfig?,
  activeLayerStrokes: List<PencilStroke>
): BoardLessonConfig? {
  if (boardConfig == null) return null
  val ensured = boardConfig.ensureAtLeastOnePage(activeLayerStrokes)
  val pages = ensured.pages.toMutableList()
  pages[ensured.safeActivePageIndex] = pages[ensured.safeActivePageIndex].copy(
    strokes = activeLayerStrokes.toList()
  )
  return ensured.copy(pages = pages)
}

fun dispatchCanvasPreviewTap(
  isLiveRecording: Boolean,
  hasAppendSession: Boolean,
  liveRecordedStrokeCount: Int,
  hasSavedTakeForDraft: Boolean,
  hasBoundTakeForDraft: Boolean,
  onNeedRecording: () -> Unit,
  onFinishAppend: () -> Unit,
  onStopAndSaveTake: () -> Unit,
  onOpenExisting: () -> Unit
) {
  when (
    resolvePreviewTapAction(
      isLiveRecording = isLiveRecording,
      hasAppendSession = hasAppendSession,
      liveRecordedStrokeCount = liveRecordedStrokeCount,
      hasSavedTakeForDraft = hasSavedTakeForDraft,
      hasBoundTakeForDraft = hasBoundTakeForDraft
    )
  ) {
    PreviewTapAction.SHOW_NEED_RECORDING_MESSAGE -> onNeedRecording()
    PreviewTapAction.FINISH_APPEND_AND_PREVIEW -> onFinishAppend()
    PreviewTapAction.STOP_SAVE_TAKE_AND_PREVIEW -> onStopAndSaveTake()
    PreviewTapAction.OPEN_EXISTING_PREVIEW -> onOpenExisting()
  }
}

fun hasUnsavedCanvasWork(
  hasAutoSaved: Boolean,
  hasAnyStrokesOrBoard: Boolean,
  currentFingerprint: Int,
  savedFingerprint: Int
): Boolean {
  val differs = currentFingerprint != savedFingerprint
  return (hasAutoSaved && differs) || (!hasAutoSaved && hasAnyStrokesOrBoard && differs)
}

@Composable
fun CanvasBackWarningHost(
  pendingReason: CanvasLeaveReason?,
  pendingAction: PendingLeaveAction?,
  recordedStrokesCount: Int,
  recordingElapsedSeconds: Int,
  onClearPending: () -> Unit,
  onSaveAndExecute: (PendingLeaveAction) -> Unit,
  onDiscardAndExecute: (PendingLeaveAction) -> Unit
) {
  if (pendingReason == null) return
  val actionAfter = pendingAction ?: PendingLeaveAction.GO_HOME
  CanvasBackWarningDialog(
    reason = pendingReason,
    recordedStrokesCount = recordedStrokesCount,
    recordingElapsedSeconds = recordingElapsedSeconds,
    onStay = onClearPending,
    onSaveAndLeave = {
      onClearPending()
      onSaveAndExecute(actionAfter)
    },
    onDiscardAndLeave = {
      onClearPending()
      onDiscardAndExecute(actionAfter)
    }
  )
}

