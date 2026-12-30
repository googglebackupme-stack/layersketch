package com.example

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.example.model.BoardLessonConfig
import com.example.model.BoardPage
import com.example.model.BoardTemplateType
import com.example.model.Layer
import com.example.model.LayerType
import com.example.model.SubtitleLine
import com.example.model.PencilPalette
import com.example.model.PencilStroke
import com.example.model.StrokePoint
import com.example.ui.CanvasLeaveReason
import com.example.ui.MSG_RECORD_FIRST_FOR_PREVIEW
import com.example.ui.PreviewTapAction
import com.example.ui.computeDraftContentFingerprint
import com.example.ui.resolveCanvasLeaveReason
import com.example.ui.resolvePreviewTapAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CanvasPreviewAndBackGuardUnitTest {

  private fun sampleStroke(id: String): PencilStroke {
    return PencilStroke(
      id = id,
      points = listOf(StrokePoint(Offset(10f, 20f), 0.8f, 100L), StrokePoint(Offset(40f, 60f), 0.9f, 150L)),
      color = Color.Black,
      width = 6f,
      opacity = 1f,
      pencilGrade = "2B"
    )
  }

  @Test
  fun previewTapWithoutRecordingShowsBanglaMessage() {
    val action = resolvePreviewTapAction(
      isLiveRecording = false,
      hasAppendSession = false,
      liveRecordedStrokeCount = 0,
      hasSavedTakeForDraft = false,
      hasBoundTakeForDraft = false
    )
    assertEquals(PreviewTapAction.SHOW_NEED_RECORDING_MESSAGE, action)
    assertEquals("আগে রেকর্ড করুন, তারপর ভিডিও দেখতে পারবেন", MSG_RECORD_FIRST_FOR_PREVIEW)
  }

  @Test
  fun previewTapWhileRecordingWithStrokesStopsAndSavesTakeOnce() {
    assertEquals(
      PreviewTapAction.STOP_SAVE_TAKE_AND_PREVIEW,
      resolvePreviewTapAction(
        isLiveRecording = true,
        hasAppendSession = false,
        liveRecordedStrokeCount = 4,
        hasSavedTakeForDraft = false,
        hasBoundTakeForDraft = false
      )
    )
    // Repeating canvas -> preview -> canvas 3 times (not recording) reuses existing preview without duplicating takes
    repeat(3) {
      assertEquals(
        PreviewTapAction.OPEN_EXISTING_PREVIEW,
        resolvePreviewTapAction(
          isLiveRecording = false,
          hasAppendSession = false,
          liveRecordedStrokeCount = 4,
          hasSavedTakeForDraft = true,
          hasBoundTakeForDraft = true
        )
      )
    }
  }

  @Test
  fun previewTapWhileRecordingWithZeroStrokesPromptsToRecordFirst() {
    assertEquals(
      PreviewTapAction.SHOW_NEED_RECORDING_MESSAGE,
      resolvePreviewTapAction(
        isLiveRecording = true,
        hasAppendSession = false,
        liveRecordedStrokeCount = 0,
        hasSavedTakeForDraft = false,
        hasBoundTakeForDraft = false
      )
    )
  }

  @Test
  fun previewTapDuringAppendFinishesAppendInsteadOfDuplicating() {
    assertEquals(
      PreviewTapAction.FINISH_APPEND_AND_PREVIEW,
      resolvePreviewTapAction(
        isLiveRecording = true,
        hasAppendSession = true,
        liveRecordedStrokeCount = 7,
        hasSavedTakeForDraft = true,
        hasBoundTakeForDraft = true
      )
    )
  }

  @Test
  fun backLeaveReasonMatchesRecordingUnsavedAndCleanStates() {
    assertEquals(
      CanvasLeaveReason.RECORDING,
      resolveCanvasLeaveReason(
        isLiveRecording = true,
        hasAppendSession = false,
        hasUnsavedChanges = false,
        isBoardLesson = false
      )
    )
    assertEquals(
      CanvasLeaveReason.RECORDING,
      resolveCanvasLeaveReason(
        isLiveRecording = false,
        hasAppendSession = true,
        hasUnsavedChanges = true,
        isBoardLesson = true
      )
    )
    assertEquals(
      CanvasLeaveReason.UNSAVED_BOARD_LESSON,
      resolveCanvasLeaveReason(
        isLiveRecording = false,
        hasAppendSession = false,
        hasUnsavedChanges = true,
        isBoardLesson = true
      )
    )
    assertEquals(
      CanvasLeaveReason.UNSAVED_STROKES,
      resolveCanvasLeaveReason(
        isLiveRecording = false,
        hasAppendSession = false,
        hasUnsavedChanges = true,
        isBoardLesson = false
      )
    )
    assertNull(
      resolveCanvasLeaveReason(
        isLiveRecording = false,
        hasAppendSession = false,
        hasUnsavedChanges = false,
        isBoardLesson = true
      )
    )
  }

  @Test
  fun contentFingerprintDetectsStrokesAndBoardLessonEdits() {
    val baseLayer = Layer(id = "l1", name = "লেয়ার ১", type = LayerType.DRAWING)
    val baseBoard = BoardLessonConfig(
      template = BoardTemplateType.BLACKBOARD,
      seriesTitle = "হাদিস ক্লাস",
      pages = listOf(BoardPage(id = "p1", label = "পেজ ১"))
    )
    val baseFp = computeDraftContentFingerprint(
      draftId = "d1",
      draftTitle = "পাঠ ১",
      canvasColorArgb = 0xFF1F3A2E.toInt(),
      paperTextureName = "COLD_PRESS",
      layers = listOf(baseLayer),
      recordedStrokes = emptyList(),
      timelineEvents = emptyList(),
      boardConfig = baseBoard
    )

    val withStrokeLayer = Layer(id = "l1", name = "লেয়ার ১", type = LayerType.DRAWING).apply {
      strokes.add(sampleStroke("s1"))
    }
    val strokeFp = computeDraftContentFingerprint(
      draftId = "d1",
      draftTitle = "পাঠ ১",
      canvasColorArgb = 0xFF1F3A2E.toInt(),
      paperTextureName = "COLD_PRESS",
      layers = listOf(withStrokeLayer),
      recordedStrokes = emptyList(),
      timelineEvents = emptyList(),
      boardConfig = baseBoard
    )
    assertNotEquals(baseFp, strokeFp)

    val withExtraPage = baseBoard.copy(
      pages = baseBoard.pages + BoardPage(id = "p2", label = "পেজ ২")
    )
    val pageFp = computeDraftContentFingerprint(
      draftId = "d1",
      draftTitle = "পাঠ ১",
      canvasColorArgb = 0xFF1F3A2E.toInt(),
      paperTextureName = "COLD_PRESS",
      layers = listOf(baseLayer),
      recordedStrokes = emptyList(),
      timelineEvents = emptyList(),
      boardConfig = withExtraPage
    )
    assertNotEquals(baseFp, pageFp)

    val withVoice = baseBoard.copy(voiceAudioPath = "/tmp/voice.wav")
    val voiceFp = computeDraftContentFingerprint(
      draftId = "d1",
      draftTitle = "পাঠ ১",
      canvasColorArgb = 0xFF1F3A2E.toInt(),
      paperTextureName = "COLD_PRESS",
      layers = listOf(baseLayer),
      recordedStrokes = emptyList(),
      timelineEvents = emptyList(),
      boardConfig = withVoice
    )
    assertNotEquals(baseFp, voiceFp)

    val withSub = baseBoard.copy(
      subtitles = listOf(SubtitleLine(id = "sub1", text = "আজকের হাদিস", startMs = 0L, endMs = 2000L))
    )
    val subFp = computeDraftContentFingerprint(
      draftId = "d1",
      draftTitle = "পাঠ ১",
      canvasColorArgb = 0xFF1F3A2E.toInt(),
      paperTextureName = "COLD_PRESS",
      layers = listOf(baseLayer),
      recordedStrokes = emptyList(),
      timelineEvents = emptyList(),
      boardConfig = withSub
    )
    assertNotEquals(baseFp, subFp)
  }
}
