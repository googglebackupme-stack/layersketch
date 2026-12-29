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
