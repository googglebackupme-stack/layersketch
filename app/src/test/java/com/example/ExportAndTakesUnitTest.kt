package com.example

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.test.core.app.ApplicationProvider
import com.example.data.DraftSerializer
import com.example.data.DraftSnapshot
import com.example.data.StudioPreferences
import com.example.data.TakeRepository
import com.example.export.ExportSnapshotStore
import com.example.export.ImmutableExportSnapshot
import com.example.model.AppendSessionState
import com.example.model.CanvasSize
import com.example.model.CanvasStateSnapshot
import com.example.model.ExportCameraMode
import com.example.model.Layer
import com.example.model.LayerType
import com.example.model.PaperTextureType
import com.example.model.PenStyle
import com.example.model.PencilStroke
import com.example.model.PrecisionGuideState
import com.example.model.ReelExportPackage
import com.example.model.StrokePoint
import com.example.model.StudioExportEffects
import com.example.model.WatermarkConfig
import com.example.ui.ExportCameraEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExportAndTakesUnitTest {

  private lateinit var context: Context

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    ExportSnapshotStore.clear(context, ExportSnapshotStore.STATE_IDLE)
    File(context.filesDir, "takes").deleteRecursively()
  }

  private fun makeStroke(
    id: String,
    startTimeMs: Long,
    x0: Float = 10f,
    y0: Float = 10f,
    x1: Float = 120f,
    y1: Float = 60f,
    deliberatePauseBeforeMs: Long = 0L
  ): PencilStroke = PencilStroke(
    id = id,
    points = listOf(
      StrokePoint(Offset(x0, y0), pressure = 0.6f, timestampMs = startTimeMs),
      StrokePoint(Offset(x1, y1), pressure = 0.8f, timestampMs = startTimeMs + 120L)
    ),
    color = Color.Black,
    width = 6f,
    opacity = 1f,
    pencilGrade = "2B",
    startTimeMs = startTimeMs,
    deliberatePauseBeforeMs = deliberatePauseBeforeMs
  )

  private fun makeLayers(strokes: List<PencilStroke> = emptyList()): List<Layer> {
    val drawLayer = Layer(
      id = "layer_draw_1",
      name = "লেয়ার ১",
      type = LayerType.DRAWING,
      isRecTarget = true,
      strokes = mutableStateListOf<PencilStroke>().apply { addAll(strokes) }
    )
    val bgLayer = Layer(
      id = "layer_bg_1",
      name = "কাগজ",
      type = LayerType.BACKGROUND,
      backgroundColor = Color.White,
      paperTexture = PaperTextureType.COLD_PRESS
    )
    return listOf(drawLayer, bgLayer)
  }

  private fun makeSnapshot(
    draftId: String = "draft_abc",
    takeId: String? = "take_123",
    strokes: List<PencilStroke> = listOf(makeStroke("s1", 1000L, deliberatePauseBeforeMs = 1000L))
  ): ImmutableExportSnapshot = ImmutableExportSnapshot(
    draftTitle = "পরীক্ষামূলক আঁকা",
    layerName = "লেয়ার ১",
    strokes = strokes,
    canvasSize = CanvasSize("9:16", 1080f, 1920f, "Reels"),
    canvasColorArgb = Color.White.toArgb(),
    paperTexture = PaperTextureType.COLD_PRESS,
    bgBitmapCopy = null,
    includePenAnimation = true,
    penScale = 1f,
    penAngle = 318f,
    penStyle = PenStyle.DIGITAL_STYLUS,
    autoMatchBrushTool = true,
    speedMultiplier = 1f,
    includeAsmrAudio = false,
    watermarkConfig = WatermarkConfig(),
    cameraMode = ExportCameraMode.FIXED,
    studioEffects = StudioExportEffects(),
    reelConfig = ReelExportPackage(),
    durationLabel = "0:05",
    startedAtMs = 5000L,
    timelineEvents = emptyList(),
    draftId = draftId,
    takeId = takeId
  )

  @Test
  fun `export snapshot store checkpoints and terminal states prevent resurrection`() {
    val snap = makeSnapshot()
    ExportSnapshotStore.saveInProgress(context, snap)
    ExportSnapshotStore.updateCheckpoint(context, 42, "ভিডিও তৈরি হচ্ছে ৪২%")

    assertTrue(ExportSnapshotStore.hasOrphanedExport(context))
    assertEquals(42, ExportSnapshotStore.loadLastCheckpointPct(context))
    assertEquals("পরীক্ষামূলক আঁকা", ExportSnapshotStore.loadOrphanedTitle(context))

    val recovered = ExportSnapshotStore.loadRecoverySnapshot(context)
    assertNotNull(recovered)
    assertEquals("draft_abc", recovered?.draftId)
    assertEquals("take_123", recovered?.takeId)
    assertEquals(1, recovered?.strokes?.size)
    assertEquals(1000L, recovered?.strokes?.first()?.deliberatePauseBeforeMs)

    // Cancelled, completed, and failed exports must never resurrect
    ExportSnapshotStore.clear(context, ExportSnapshotStore.STATE_CANCELLED)
    assertFalse(ExportSnapshotStore.hasOrphanedExport(context))
    assertNull(ExportSnapshotStore.loadRecoverySnapshot(context))

    ExportSnapshotStore.saveInProgress(context, snap)
    assertTrue(ExportSnapshotStore.hasOrphanedExport(context))
    ExportSnapshotStore.clear(context, ExportSnapshotStore.STATE_COMPLETED)
    assertFalse(ExportSnapshotStore.hasOrphanedExport(context))

    ExportSnapshotStore.saveInProgress(context, snap)
    ExportSnapshotStore.clear(context, ExportSnapshotStore.STATE_FAILED)
    assertFalse(ExportSnapshotStore.hasOrphanedExport(context))
  }

  @Test
  fun `battery optimization card dismissal persists`() {
    assertFalse(StudioPreferences.loadBatteryOptCardDismissed(context))
    StudioPreferences.saveBatteryOptCardDismissed(context, true)
    assertTrue(StudioPreferences.loadBatteryOptCardDismissed(context))
  }

  @Test
  fun `take repository migrates legacy draft once and never resurrects deleted take`() = runBlocking {
    val repo = TakeRepository(context)
    val s1 = makeStroke("legacy_s1", 1000L)
    val legacySnap = DraftSnapshot(
      draftId = "draft_legacy_1",
      title = "পুরনো আঁকা",
      canvasSize = CanvasSize("9:16", 1080f, 1920f, "Reels"),
      canvasBackgroundColor = Color.White,
      paperTexture = PaperTextureType.COLD_PRESS,
      layers = makeLayers(listOf(s1)),
      activeLayerId = "layer_draw_1",
      recTargetLayerId = "layer_draw_1",
      recordedStrokes = listOf(s1),
      timelineEvents = emptyList()
    )

    val firstList = repo.listTakes("draft_legacy_1", legacySnap)
    assertEquals(1, firstList.size)
    assertEquals("টেক ১", firstList.first().name)
    assertEquals(1, firstList.first().strokeCount)

    // Deleting টেক ১ must NOT trigger re-migration on next list
    assertTrue(repo.deleteTake("draft_legacy_1", firstList.first().id))
    val afterDelete = repo.listTakes("draft_legacy_1", legacySnap)
    assertTrue(afterDelete.isEmpty())
  }

  @Test
  fun `zero stroke recording creates no take`() = runBlocking {
    val repo = TakeRepository(context)
    val result = repo.createTakeFromRecording(
      draftId = "draft_empty",
      canvasSize = CanvasSize("9:16", 1080f, 1920f, "Reels"),
      canvasBackgroundColor = Color.White,
      paperTexture = PaperTextureType.COLD_PRESS,
      layers = makeLayers(),
      activeLayerId = "layer_draw_1",
      recTargetLayerId = "layer_draw_1",
      recordedStrokes = emptyList(),
      timelineEvents = emptyList()
    )
    assertNull(result)
  }

  @Test
  fun `duplicate take creates independent deep copy unaffected by append`() = runBlocking {
    val repo = TakeRepository(context)
    val s1 = makeStroke("s1", 1000L)
    val origMeta = repo.createTakeFromRecording(
      draftId = "draft_dup",
      canvasSize = CanvasSize("9:16", 1080f, 1920f, "Reels"),
      canvasBackgroundColor = Color.White,
      paperTexture = PaperTextureType.COLD_PRESS,
      layers = makeLayers(listOf(s1)),
      activeLayerId = "layer_draw_1",
      recTargetLayerId = "layer_draw_1",
      recordedStrokes = listOf(s1),
      timelineEvents = emptyList()
    )
    assertNotNull(origMeta)

    val dupMeta = repo.duplicateTake("draft_dup", origMeta!!.id)
    assertNotNull(dupMeta)
    assertTrue(dupMeta!!.name.contains("কপি"))

    val s2 = makeStroke("s2", 2500L, deliberatePauseBeforeMs = 1000L)
    repo.updateTakeAfterAppend(
      draftId = "draft_dup",
      takeId = origMeta.id,
      canvasSize = CanvasSize("9:16", 1080f, 1920f, "Reels"),
      canvasBackgroundColor = Color.White,
      paperTexture = PaperTextureType.COLD_PRESS,
      layers = makeLayers(listOf(s1, s2)),
      activeLayerId = "layer_draw_1",
      recTargetLayerId = "layer_draw_1",
      recordedStrokes = listOf(s1, s2),
      timelineEvents = emptyList()
    )

    val reloadedOrig = repo.loadTake("draft_dup", origMeta.id)
    val reloadedDup = repo.loadTake("draft_dup", dupMeta.id)
    assertEquals(2, reloadedOrig?.recordedStrokes?.size)
    assertEquals(1, reloadedDup?.recordedStrokes?.size)

    // Delete all takes for draft wipes folder
    repo.deleteAllTakesForDraft("draft_dup")
    assertTrue(repo.listTakes("draft_dup").isEmpty())
  }

  @Test
  fun `corrupt take payload is handled gracefully without crash`() = runBlocking {
    val repo = TakeRepository(context)
    val s1 = makeStroke("s1", 1000L)
    val meta = repo.createTakeFromRecording(
      draftId = "draft_corrupt",
      canvasSize = CanvasSize("9:16", 1080f, 1920f, "Reels"),
      canvasBackgroundColor = Color.White,
      paperTexture = PaperTextureType.COLD_PRESS,
      layers = makeLayers(listOf(s1)),
      activeLayerId = "layer_draw_1",
      recTargetLayerId = "layer_draw_1",
      recordedStrokes = listOf(s1),
      timelineEvents = emptyList()
    )!!

    File(meta.payloadPath).writeText("{not valid json!!!")
    val loaded = repo.loadTake("draft_corrupt", meta.id)
    assertNull(loaded)

    val list = repo.listTakes("draft_corrupt")
    assertEquals(1, list.size)
    assertTrue(list.first().isCorrupt)
  }

  @Test
  fun `append session produces strictly monotonic timestamps and consumes pause once`() {
    val s1 = makeStroke("s1", 1000L)
    val lastTs = TakeRepository.computeLastTimestampMs(listOf(s1))
    assertEquals(1120L, lastTs)

    val baseSnap = CanvasStateSnapshot(
      layers = makeLayers(listOf(s1)),
      activeLayerId = "layer_draw_1",
      recordedStrokes = listOf(s1),
      timelineEvents = emptyList(),
      canvasSize = CanvasSize("9:16", 1080f, 1920f, "Reels"),
      guideState = PrecisionGuideState()
    )
    val session = AppendSessionState(
      takeId = "t1",
      takeName = "টেক ১",
      baseStrokeIds = setOf("s1"),
      baseTimelineEventIds = emptySet(),
      baseUndoDepth = 0,
      lastTakeTimestampMs = lastTs,
      sessionStartWallMs = 10_000L,
      pendingGapMs = 1000L,
      hasAddedFirstStroke = false,
      baseCanvasSnapshot = baseSnap
    )

    val (pause1, afterFirst) = session.consumeInitialPauseMs()
    val ts1 = afterFirst.nextTimestampMs(10_500L)
    assertEquals(1000L, pause1)
    assertTrue(ts1 > lastTs + 1000L)

    val (pause2, _) = afterFirst.copy(lastTakeTimestampMs = ts1, pendingGapMs = 0L, sessionStartWallMs = 10_500L)
      .consumeInitialPauseMs()
    val ts2 = afterFirst.copy(lastTakeTimestampMs = ts1, pendingGapMs = 0L, sessionStartWallMs = 10_500L)
      .nextTimestampMs(10_800L)
    assertEquals(0L, pause2)
    assertTrue(ts2 > ts1)
  }

  @Test
  fun `draft serializer round trips deliberate pause before stroke`() {
    val sWithPause = makeStroke("sp", 2000L, deliberatePauseBeforeMs = 1000L)
    val sLegacy = makeStroke("sl", 3000L, deliberatePauseBeforeMs = 0L)
    val snapshot = DraftSnapshot(
      draftId = "draft_ser",
      title = "Pause Roundtrip",
      canvasSize = CanvasSize("9:16", 1080f, 1920f, "Reels"),
      canvasBackgroundColor = Color.White,
      paperTexture = PaperTextureType.COLD_PRESS,
      layers = makeLayers(listOf(sWithPause, sLegacy)),
      activeLayerId = "layer_draw_1",
      recTargetLayerId = "layer_draw_1",
      recordedStrokes = listOf(sWithPause, sLegacy),
      timelineEvents = emptyList()
    )

    val json = DraftSerializer.encodeToJson(snapshot, context.cacheDir)
    val decoded = DraftSerializer.decodeFromJson(json)
    assertEquals(2, decoded.recordedStrokes.size)
    assertEquals(1000L, decoded.recordedStrokes[0].deliberatePauseBeforeMs)
    assertEquals(0L, decoded.recordedStrokes[1].deliberatePauseBeforeMs)
  }

  @Test
  fun `export camera engine preserves deliberate pause as pen lifted hold interval`() {
    val s1 = makeStroke("s1", 1000L, x0 = 50f, y0 = 100f, x1 = 250f, y1 = 100f)
    val s2NoPause = makeStroke("s2", 20_000L, x0 = 50f, y0 = 200f, x1 = 250f, y1 = 200f, deliberatePauseBeforeMs = 0L)
    val s2WithPause = makeStroke("s2", 20_000L, x0 = 50f, y0 = 200f, x1 = 250f, y1 = 200f, deliberatePauseBeforeMs = 1000L)

    val noPauseTimeline = ExportCameraEngine.prepareTimeline(
      rawStrokes = listOf(s1, s2NoPause),
      paperWidth = 1080f,
      paperHeight = 1920f
    )
    val withPauseTimeline = ExportCameraEngine.prepareTimeline(
      rawStrokes = listOf(s1, s2WithPause),
      paperWidth = 1080f,
      paperHeight = 1920f
    )

    val normalGap = noPauseTimeline.strokes[1].startWeight - noPauseTimeline.strokes[0].endWeight
    val deliberateGap = withPauseTimeline.strokes[1].startWeight - withPauseTimeline.strokes[0].endWeight
    assertTrue("Normal idle gap should be tiny/trimmed", normalGap < 50f)
    assertTrue("Deliberate pause should insert a meaningful hold interval", deliberateGap >= 180f)

    // Sampling strictly inside the deliberate pause must show pen lifted and s1 completed
    val midGapWeight = (withPauseTimeline.strokes[0].endWeight + withPauseTimeline.strokes[1].startWeight) / 2f
    val sample = withPauseTimeline.sampleAt(midGapWeight / withPauseTimeline.totalWeight)
    assertEquals(1, sample.completedStrokes.size)
    assertNull(sample.activePartialStroke)
    assertFalse(sample.isPenTouching)
  }

  @Test
  fun `foreground service type candidates follow API-level fallback order`() {
    val api35 = com.example.export.ExportJobManager.buildForegroundTypeCandidates(35)
    assertEquals(
      listOf(
        android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING,
        android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        0
      ),
      api35
    )

    val api30 = com.example.export.ExportJobManager.buildForegroundTypeCandidates(30)
    assertEquals(
      listOf(android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC, 0),
      api30
    )

    val api28 = com.example.export.ExportJobManager.buildForegroundTypeCandidates(28)
    assertEquals(listOf(0), api28)
  }

  @Test
  fun `foreground fallback catches SecurityException and IllegalArgumentException and succeeds on type 0`() {
    val tried = mutableListOf<Int>()
    val candidates = com.example.export.ExportJobManager.buildForegroundTypeCandidates(35)
    val chosen = com.example.export.ExportJobManager.tryStartForegroundWithFallback(candidates) { type ->
      tried.add(type)
      when (type) {
        android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING ->
          throw SecurityException("mediaProcessing blocked by OEM")
        android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC ->
          throw IllegalArgumentException("dataSync rejected")
        else -> Unit
      }
    }
    assertEquals(0, chosen)
    assertEquals(candidates, tried)
  }

  @Test
  fun `foreground fallback returns null instead of crashing when every type throws`() {
    val candidates = com.example.export.ExportJobManager.buildForegroundTypeCandidates(35)
    val chosen = com.example.export.ExportJobManager.tryStartForegroundWithFallback(candidates) { _ ->
      throw IllegalStateException("ForegroundServiceStartNotAllowedException simulation")
    }
    assertNull(chosen)
  }

  @Test
  fun `rapid double tap export rejects second job with ALREADY_RUNNING`() {
    com.example.export.ExportJobManager.markFailed("reset")
    com.example.export.ExportJobManager.dismissBanner()

    val first = com.example.export.ExportJobManager.startExportWithOutcome(context, makeSnapshot())
    assertTrue(
      first == com.example.export.StartExportOutcome.STARTED_SERVICE ||
        first == com.example.export.StartExportOutcome.STARTED_IN_PROCESS
    )
    val second = com.example.export.ExportJobManager.startExportWithOutcome(context, makeSnapshot())
    assertEquals(com.example.export.StartExportOutcome.ALREADY_RUNNING, second)

    // Clean up state for other tests
    com.example.export.ExportJobManager.cancelExport(context)
    com.example.export.ExportJobManager.markCancelled("cleanup")
    com.example.export.ExportJobManager.dismissBanner()
  }

  @Test
  fun `battery optimization helper never throws`() {
    val exempt = com.example.export.BatteryOptimizationHelper.isIgnoringBatteryOptimizations(context)
    assertTrue(exempt || !exempt)
  }
}
