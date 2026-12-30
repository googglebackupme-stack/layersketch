package com.example

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.example.audio.VoiceRecorderEngine
import com.example.data.DraftSerializer
import com.example.data.DraftSnapshot
import com.example.model.ActiveCanvasTool
import com.example.model.BoardLayoutMetrics
import com.example.model.BoardLessonConfig
import com.example.model.BoardPage
import com.example.model.BoardPageOps
import com.example.model.BoardSubtitleSize
import com.example.model.BoardTemplateType
import com.example.model.BoardTimelineAction
import com.example.model.BoardTimelineActionType
import com.example.model.CanvasSize
import com.example.model.CustomHandPhotoConfig
import com.example.model.Layer
import com.example.model.LayerType
import com.example.model.PaperTextureType
import com.example.model.PencilStroke
import com.example.model.StrokePoint
import com.example.model.SubtitleLine
import com.example.model.computeActiveSubtitleAndWordIndex
import com.example.model.toBanglaBoardDigits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class BoardClassUnitTest {

    @Test
    fun boardLayoutMetrics_neverOverlapsSubtitleBandAndReservesRightSafeZone() {
        val templates = listOf(
            BoardTemplateType.BLACKBOARD,
            BoardTemplateType.WHITEBOARD,
            BoardTemplateType.NOTEBOOK,
            BoardTemplateType.PARCHMENT
        )
        for (tpl in templates) {
            val m = BoardLayoutMetrics.compute(1080f, 1920f, tpl)
            assertTrue("${tpl.name}: title above board", m.titleBarRect.bottom <= m.boardRect.top)
            assertTrue("${tpl.name}: board strictly above subtitle band", m.boardRect.bottom <= m.subtitleBandRect.top)
            assertTrue("${tpl.name}: tray strictly above subtitle band", m.trayRect.bottom <= m.subtitleBandRect.top)
            assertTrue("${tpl.name}: right-edge safe zone reserved", m.safeRightX < 1080f)
            assertTrue("${tpl.name}: positive board width", m.boardRect.width() > 600f)
            assertTrue("${tpl.name}: positive board height", m.boardRect.height() > 800f)
        }
    }

    @Test
    fun boardPageOps_addDuplicateReorderDelete_updatesIndicatorAndOrder() {
        val start = BoardLessonConfig(
            template = BoardTemplateType.BLACKBOARD,
            seriesTitle = "প্রতিদিনের হাদিস • ৫ম দিন",
            pages = listOf(
                BoardPage(id = "p1", label = "পেজ ১", strokes = listOf(sampleStroke("s1")))
            ),
            activePageIndex = 0
        )
        val afterAdd = BoardPageOps.addPage(start)
        assertEquals(2, afterAdd.pages.size)
        assertEquals(1, afterAdd.safeActivePageIndex)
        assertEquals("পেজ ২/২", afterAdd.toPageIndicatorText())

        val afterDup = BoardPageOps.duplicatePage(afterAdd, 0)
        assertEquals(3, afterDup.pages.size)
        assertEquals(1, afterDup.pages[1].strokes.size)

        val afterReorder = BoardPageOps.reorderPage(afterDup, 0, 2)
        assertEquals("p1", afterReorder.pages[2].id)

        val afterDelete = BoardPageOps.deletePage(afterReorder, 2)
        assertEquals(2, afterDelete.pages.size)

        // Guard: deleting the last remaining page must not leave 0 pages
        val oneLeft = BoardPageOps.deletePage(afterDelete, 0)
        assertEquals(1, oneLeft.pages.size)
        val stillOne = BoardPageOps.deletePage(oneLeft, 0)
        assertEquals(1, stillOne.pages.size)
    }

    @Test
    fun draftSerializer_roundTripsBoardConfigAndVisibleEraser_andPreservesLegacyDrafts() {
        val context = RuntimeEnvironment.getApplication()
        val assetsDir = File(context.cacheDir, "test_board_assets").apply { mkdirs() }
        val stroke = sampleStroke("vis_er_1", isEraser = true, isVisibleEraser = true, eraserStyle = "BLACKBOARD")
        val boardCfg = BoardLessonConfig(
            template = BoardTemplateType.BLACKBOARD,
            seriesTitle = "প্রতিদিনের হাদিস • ৫ম দিন",
            showBookNameProp = true,
            bookName = "সহীহ বুখারী",
            showHand = true,
            showSubtitles = true,
            subtitleSize = BoardSubtitleSize.L,
            highlightCurrentWord = true,
            pages = listOf(
                BoardPage(id = "pg1", label = "পেজ ১", strokes = listOf(stroke)),
                BoardPage(id = "pg2", label = "পেজ ২", strokes = emptyList())
            ),
            activePageIndex = 1,
            subtitles = listOf(
                SubtitleLine(id = "l1", text = "বিসমিল্লাহির রাহমানির রাহিম", startMs = 0L, endMs = 2500L),
                SubtitleLine(id = "l2", text = "আজকের হাদিস", startMs = 2500L, endMs = 5000L)
            ),
            voiceAudioPath = "/tmp/sample_voice.wav",
            voiceDurationMs = 5000L,
            voiceVolume = 1.1f,
            boardActions = listOf(
                BoardTimelineAction(
                    id = "a1",
                    type = BoardTimelineActionType.BOARD_WIPE,
                    fromPageIndex = 0,
                    toPageIndex = 0,
                    timestampMs = 1234L,
                    durationMs = 850L
                )
            )
        )
        val snap = DraftSnapshot(
            draftId = "draft_board_1",
            title = "Board Test",
            canvasSize = CanvasSize("Reels (9:16)", 1080f, 1920f, "1080 × 1920"),
            canvasBackgroundColor = Color(BoardTemplateType.BLACKBOARD.boardSurfaceColorArgb),
            paperTexture = PaperTextureType.COLD_PRESS,
            layers = listOf(Layer(id = "l0", name = "Layer 1", type = LayerType.DRAWING, strokes = androidx.compose.runtime.mutableStateListOf(stroke))),
            activeLayerId = "l0",
            recTargetLayerId = "l0",
            recordedStrokes = listOf(stroke),
            boardConfig = boardCfg
        )
        val json = DraftSerializer.encodeToJson(snap, assetsDir)
        val decoded = DraftSerializer.decodeFromJson(json)
        assertNotNull(decoded.boardConfig)
        val bc = decoded.boardConfig!!
        assertEquals(BoardTemplateType.BLACKBOARD, bc.template)
        assertEquals("প্রতিদিনের হাদিস • ৫ম দিন", bc.seriesTitle)
        assertTrue(bc.showBookNameProp)
        assertEquals("সহীহ বুখারী", bc.bookName)
        assertEquals(BoardSubtitleSize.L, bc.subtitleSize)
        assertEquals(2, bc.pages.size)
        assertEquals(1, bc.activePageIndex)
        assertEquals(2, bc.subtitles.size)
        assertEquals("আজকের হাদিস", bc.subtitles[1].text)
        assertEquals(1, bc.boardActions.size)
        assertEquals(BoardTimelineActionType.BOARD_WIPE, bc.boardActions[0].type)
        assertTrue(decoded.recordedStrokes[0].isVisibleEraser)
        assertEquals("BLACKBOARD", decoded.recordedStrokes[0].eraserStyle)

        // Legacy draft without boardConfig must still deserialize cleanly with null boardConfig
        val legacySnap = snap.copy(boardConfig = null, recordedStrokes = listOf(sampleStroke("old_s1")))
        val legacyJson = DraftSerializer.encodeToJson(legacySnap, assetsDir)
        val legacyDecoded = DraftSerializer.decodeFromJson(legacyJson)
        assertNull(legacyDecoded.boardConfig)
        assertFalse(legacyDecoded.recordedStrokes[0].isVisibleEraser)
    }

    @Test
    fun subtitleCueComputation_highlightsWordsAndPreservesTimings() {
        val lines = listOf(
            SubtitleLine(id = "1", text = "এক দুই তিন চার", startMs = 0L, endMs = 4000L),
            SubtitleLine(id = "2", text = "পরবর্তী লাইন", startMs = 4000L, endMs = 8000L)
        )
        val early = computeActiveSubtitleAndWordIndex(lines, elapsedMs = 200L, totalDurationMs = 8000L)
        assertNotNull(early)
        assertEquals(0, early!!.lineIndex)
        assertEquals(0, early.activeWordIndex)

        val mid = computeActiveSubtitleAndWordIndex(lines, elapsedMs = 2500L, totalDurationMs = 8000L)
        assertNotNull(mid)
        assertEquals(2, mid!!.activeWordIndex)

        val second = computeActiveSubtitleAndWordIndex(lines, elapsedMs = 5000L, totalDurationMs = 8000L)
        assertNotNull(second)
        assertEquals(1, second!!.lineIndex)
        assertEquals("পরবর্তী লাইন", second.line.text)

        val afterEnd = computeActiveSubtitleAndWordIndex(lines, elapsedMs = 9500L, totalDurationMs = 8000L)
        assertNull(afterEnd)
    }

    @Test
    fun musicDuckingEnvelope_ducksMusicDuringActiveVoiceSpeech() {
        val sampleRate = 44100
        // 0.5s silence, then 0.5s strong voice tone
        val pcm = FloatArray(sampleRate) { idx ->
            if (idx < sampleRate / 2) 0f else (0.5f * sin(2.0 * Math.PI * 320.0 * idx / sampleRate)).toFloat()
        }
        val env = VoiceRecorderEngine.computeMusicDuckingEnvelope(
            voicePcm = pcm,
            sampleRate = sampleRate,
            duckedGain = 0.22f,
            threshold = 0.025f
        )
        assertEquals(pcm.size, env.size)
        val silenceGain = env[sampleRate / 4]
        val speechGain = env[(sampleRate * 0.85f).toInt()]
        assertTrue("Silence gain should stay high ($silenceGain)", silenceGain > 0.9f)
        assertTrue("Speech gain should duck cleanly ($speechGain)", speechGain < 0.35f)
    }

    @Test
    fun akibukiLogoDrawables_andVisibleEraserTool_andHandFallbackConfigExist() {
        val context = RuntimeEnvironment.getApplication()
        val greenId = context.resources.getIdentifier("logo_akibuki_green", "drawable", context.packageName)
        val whiteId = context.resources.getIdentifier("logo_akibuki_white", "drawable", context.packageName)
        assertTrue("logo_akibuki_green drawable missing", greenId != 0)
        assertTrue("logo_akibuki_white drawable missing", whiteId != 0)

        assertEquals("ডাস্টার মুছনি", ActiveCanvasTool.VISIBLE_ERASER.labelBn)
        assertEquals("পেজ ২/৩", BoardLessonConfig(template = BoardTemplateType.WHITEBOARD, pages = listOf(BoardPage(), BoardPage(), BoardPage()), activePageIndex = 1).toPageIndicatorText())
        assertEquals("১২৩", toBanglaBoardDigits(123))

        val handCfg = CustomHandPhotoConfig()
        assertNull(handCfg.pathForDarkChalkSurface(isChalk = true))
        assertNull(handCfg.pathForDarkChalkSurface(isChalk = false))
    }

    @Test
    fun boardSceneRenderer_drawSurfaceOnly_doesNotEraseRenderedStrokes() {
        val context = RuntimeEnvironment.getApplication()
        val w = 360
        val h = 640
        val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        val cfg = BoardLessonConfig(
            template = BoardTemplateType.BLACKBOARD,
            seriesTitle = "প্রতিদিনের হাদিস",
            pages = listOf(BoardPage(id = "p1", label = "পেজ ১")),
            activePageIndex = 0
        )
        val metrics = BoardLayoutMetrics.compute(w.toFloat(), h.toFloat(), BoardTemplateType.BLACKBOARD)
        com.example.ui.BoardSceneRenderer.drawSceneBackground(
            canvas = canvas,
            context = context,
            metrics = metrics,
            config = cfg,
            activePageIndex = 0,
            drawBadgesAndTitle = false
        )
        // Draw bright chalk pixel inside board center
        val cx = metrics.boardRect.centerX().toInt()
        val cy = metrics.boardRect.centerY().toInt()
        val chalkPaint = android.graphics.Paint().apply { color = android.graphics.Color.WHITE }
        canvas.drawCircle(cx.toFloat(), cy.toFloat(), 14f, chalkPaint)
        val before = bmp.getPixel(cx, cy)
        assertEquals(android.graphics.Color.WHITE, before)

        // Calling drawSceneBackground with drawSurfaceOnly = true (or drawChromeAndBadges) must NOT wipe the chalk stroke
        com.example.ui.BoardSceneRenderer.drawSceneBackground(
            canvas = canvas,
            context = context,
            metrics = metrics,
            config = cfg,
            activePageIndex = 0,
            drawBadgesAndTitle = true,
            drawSurfaceOnly = true
        )
        val after = bmp.getPixel(cx, cy)
        assertEquals("Strokes must remain visible after chrome/badges pass", android.graphics.Color.WHITE, after)
        bmp.recycle()
    }

    @Test
    fun boardVideoFrameExporter_blackboardAndWhiteboardPlansAndCoversRenderFullScene() {
        val context = RuntimeEnvironment.getApplication()
        val bigStroke = PencilStroke(
            id = "s_big",
            points = listOf(
                StrokePoint(Offset(260f, 900f), 0.9f, 100L),
                StrokePoint(Offset(540f, 900f), 0.9f, 220L),
                StrokePoint(Offset(820f, 900f), 0.9f, 340L)
            ),
            color = Color.White,
            width = 28f,
            opacity = 1f,
            pencilGrade = "SOFT_CHALK",
            startTimeMs = 100L
        )
        val bbCfg = BoardLessonConfig(
            template = BoardTemplateType.BLACKBOARD,
            seriesTitle = "হাদিস ক্লাস • ১ম পর্ব",
            showHand = true,
            showSubtitles = true,
            pages = listOf(
                BoardPage(id = "p1", label = "পেজ ১", strokes = listOf(bigStroke)),
                BoardPage(id = "p2", label = "পেজ ২", strokes = listOf(bigStroke.copy(id = "s_big_2")))
            ),
            activePageIndex = 0,
            subtitles = listOf(
                SubtitleLine(id = "sub1", text = "প্রথম লাইন", startMs = 0L, endMs = 3000L),
                SubtitleLine(id = "sub2", text = "দ্বিতীয় লাইন", startMs = 3000L, endMs = 7000L)
            ),
            voiceAudioPath = "/tmp/fake_voice.wav",
            voiceDurationMs = 7000L,
            boardActions = listOf(
                BoardTimelineAction(type = BoardTimelineActionType.BOARD_WIPE, fromPageIndex = 0, toPageIndex = 0, timestampMs = 500L)
            )
        )
        val canvasSize = CanvasSize("Board (9:16)", 1080f, 1920f, "1080 × 1920")
        val plan = com.example.ui.BoardVideoFrameExporter.buildTimelinePlan(bbCfg, emptyList(), speedMultiplier = 1f)
        assertTrue("Timeline must respect voice duration", plan.computedTotalMs >= 8200L)
        assertTrue("Plan must include wipe segment", plan.segments.any { it.isWipeAnimation && it.fromPageIndex == 0 })
        assertTrue("Plan must include page-turn transition", plan.segments.any { it.isPageTurnTransition && it.fromPageIndex == 0 && it.toPageIndex == 1 })
        assertTrue("Plan must include page 2 drawing segment", plan.segments.any { !it.isWipeAnimation && !it.isPageTurnTransition && it.pageIndex == 1 })

        val bbCover = com.example.ui.BoardVideoFrameExporter.renderBoardCoverBitmap(
            context = context,
            boardConfig = bbCfg,
            fallbackStrokes = emptyList(),
            canvasSize = canvasSize,
            outWidth = 360,
            outHeight = 640
        )
        val bbMetrics = BoardLayoutMetrics.compute(360f, 640f, BoardTemplateType.BLACKBOARD)
        val wallPx = bbCover.getPixel(4, 4)
        val boardPx = bbCover.getPixel(bbMetrics.boardRect.centerX().toInt(), (bbMetrics.boardRect.top + bbMetrics.boardRect.height() * 0.25f).toInt())
        val strokePx = bbCover.getPixel(bbMetrics.boardRect.centerX().toInt(), bbMetrics.boardRect.centerY().toInt())
        assertTrue("Wall pixel must differ from board surface", wallPx != boardPx)
        assertTrue("Stroke pixel must appear on blackboard cover", strokePx != boardPx)
        bbCover.recycle()

        val wbStroke = bigStroke.copy(id = "wb1", color = Color(0xFF0F172A), pencilGrade = "MARKER")
        val wbCfg = bbCfg.copy(
            template = BoardTemplateType.WHITEBOARD,
            seriesTitle = "আরবি শব্দ ক্লাস",
            pages = listOf(BoardPage(id = "wp1", label = "পেজ ১", strokes = listOf(wbStroke)))
        )
        val wbCover = com.example.ui.BoardVideoFrameExporter.renderBoardCoverBitmap(
            context = context,
            boardConfig = wbCfg,
            fallbackStrokes = emptyList(),
            canvasSize = canvasSize,
            outWidth = 360,
            outHeight = 640
        )
        val wbMetrics = BoardLayoutMetrics.compute(360f, 640f, BoardTemplateType.WHITEBOARD)
        val wbBoardPx = wbCover.getPixel(wbMetrics.boardRect.centerX().toInt(), (wbMetrics.boardRect.top + wbMetrics.boardRect.height() * 0.25f).toInt())
        val wbStrokePx = wbCover.getPixel(wbMetrics.boardRect.centerX().toInt(), wbMetrics.boardRect.centerY().toInt())
        assertTrue("Whiteboard ink must appear on cover", wbStrokePx != wbBoardPx)
        wbCover.recycle()
    }

    @Test
    fun exportSnapshotStore_andTakeContext_preserveDeepCopiedBoardAndHandConfig() {
        val context = RuntimeEnvironment.getApplication()
        val mutableStrokes = mutableListOf(sampleStroke("s1"))
        val srcBoard = BoardLessonConfig(
            template = BoardTemplateType.BLACKBOARD,
            seriesTitle = "স্ন্যাপশট টেস্ট",
            pages = listOf(BoardPage(id = "p1", label = "পেজ ১", strokes = mutableStrokes)),
            subtitles = listOf(SubtitleLine(id = "sub1", text = "হ্যালো", startMs = 0L, endMs = 2000L)),
            voiceAudioPath = "/tmp/test_voice.wav",
            voiceDurationMs = 2000L
        )
        val handCfg = CustomHandPhotoConfig(chalkPhotoPath = "/tmp/chalk_hand.png", chalkScale = 1.25f)
        val snap = com.example.export.ImmutableExportSnapshot.from(
            draftTitle = "Board Draft",
            layerName = "L1",
            strokes = mutableStrokes,
            canvasSize = CanvasSize("Reels (9:16)", 1080f, 1920f, "1080 × 1920"),
            canvasColor = Color(BoardTemplateType.BLACKBOARD.boardSurfaceColorArgb),
            canvasBgImage = null,
            layers = emptyList(),
            includePenAnimation = true,
            penScale = 1f,
            penAngle = 318f,
            penStyle = com.example.model.PenStyle.DIGITAL_STYLUS,
            autoMatchBrushTool = true,
            speedMultiplier = 1f,
            includeAsmrAudio = false,
            watermarkConfig = com.example.model.WatermarkConfig(),
            cameraMode = com.example.model.ExportCameraMode.FIXED,
            studioEffects = com.example.model.StudioExportEffects(),
            reelConfig = com.example.model.ReelExportPackage(),
            durationLabel = "0:05",
            boardConfig = srcBoard,
            customHandConfig = handCfg
        )
        // Mutating original list after snapshot creation must NOT affect immutable snapshot
        mutableStrokes.clear()
        assertEquals(1, snap.boardConfig?.pages?.first()?.strokes?.size)

        com.example.export.ExportSnapshotStore.saveInProgress(context, snap)
        val recovered = com.example.export.ExportSnapshotStore.loadRecoverySnapshot(context)
        assertNotNull(recovered)
        assertNotNull(recovered?.boardConfig)
        assertEquals(BoardTemplateType.BLACKBOARD, recovered?.boardConfig?.template)
        assertEquals("স্ন্যাপশট টেস্ট", recovered?.boardConfig?.seriesTitle)
        assertEquals("/tmp/test_voice.wav", recovered?.boardConfig?.voiceAudioPath)
        assertEquals(1, recovered?.boardConfig?.subtitles?.size)
        assertEquals("/tmp/chalk_hand.png", recovered?.customHandConfig?.chalkPhotoPath)
        com.example.export.ExportSnapshotStore.clear(context)

        val takeCtx = com.example.model.ActiveExportTakeContext(
            draftId = "d1",
            takeId = "t1",
            takeName = "টেক ১",
            layerName = "L1",
            canvasSize = CanvasSize("Reels (9:16)", 1080f, 1920f, "1080 × 1920"),
            canvasColor = Color(BoardTemplateType.BLACKBOARD.boardSurfaceColorArgb),
            paperTexture = PaperTextureType.COLD_PRESS,
            layers = emptyList(),
            strokes = listOf(sampleStroke("s1")),
            timelineEvents = emptyList(),
            boardConfig = srcBoard.deepCopy()
        )
        assertNotNull(takeCtx.boardConfig)
        assertTrue(takeCtx.boardConfig!!.isActiveBoardClass)
    }

    private fun sampleStroke(
        id: String,
        isEraser: Boolean = false,
        isVisibleEraser: Boolean = false,
        eraserStyle: String? = null
    ) = PencilStroke(
        id = id,
        points = listOf(
            StrokePoint(Offset(10f, 10f), 0.7f, 100L),
            StrokePoint(Offset(80f, 40f), 0.8f, 220L)
        ),
        color = Color.White,
        width = 8f,
        opacity = 1f,
        pencilGrade = "SOFT_CHALK",
        isEraser = isEraser,
        startTimeMs = 100L,
        isVisibleEraser = isVisibleEraser,
        eraserStyle = eraserStyle
    )
}
