package com.example.model

import android.graphics.Color as AndroidColor
import android.graphics.RectF
import java.util.UUID

/**
 * Classroom Board Class templates for handmade offline teaching videos (9:16 default).
 * Every template shares the same structural layout in the editor, preview, and exported MP4:
 * top editable series title bar -> straight-on center board -> tray -> dedicated bottom subtitle
 * band (never overlapping the board writing) -> corner page indicator & Akibuki logo.
 */
enum class BoardTemplateType(
    val displayName: String,
    val subtitle: String,
    val defaultSeriesTitle: String,
    val defaultBrushName: String,
    val defaultInkColorArgb: Int,
    val boardSurfaceColorArgb: Int,
    val isDarkSurface: Boolean,
    val defaultPageLabelPrefix: String = "পেজ"
) {
    NONE(
        displayName = "সাধারণ ক্যানভাস",
        subtitle = "স্বাভাবিক আঁকার ক্যানভাস",
        defaultSeriesTitle = "",
        defaultBrushName = "BRUSH_PEN",
        defaultInkColorArgb = 0xFF1F2421.toInt(),
        boardSurfaceColorArgb = 0xFFFFFFFF.toInt(),
        isDarkSurface = false
    ),
    BLACKBOARD(
        displayName = "কালো বোর্ড",
        subtitle = "হাদিস ও পাঠের জন্য চকবোর্ড",
        defaultSeriesTitle = "প্রতিদিনের হাদিস • ১ম দিন",
        defaultBrushName = "SOFT_CHALK",
        defaultInkColorArgb = 0xFFF7F6EC.toInt(),
        boardSurfaceColorArgb = 0xFF163A2B.toInt(),
        isDarkSurface = true
    ),
    WHITEBOARD(
        displayName = "সাদা বোর্ড",
        subtitle = "আরবি শব্দ ও কুইজের জন্য",
        defaultSeriesTitle = "প্রতিদিনের আরবি • ১ম দিন",
        defaultBrushName = "MARKER",
        defaultInkColorArgb = 0xFF17202A.toInt(),
        boardSurfaceColorArgb = 0xFFFAFBFC.toInt(),
        isDarkSurface = false
    ),
    NOTEBOOK(
        displayName = "খাতার পাতা",
        subtitle = "রুলটানা পাতায় সহজ নোট",
        defaultSeriesTitle = "আজকের পাঠ • ১ম পাতা",
        defaultBrushName = "FINELINER",
        defaultInkColorArgb = 0xFF1B3A6B.toInt(),
        boardSurfaceColorArgb = 0xFFFAF6EB.toInt(),
        isDarkSurface = false
    ),
    PARCHMENT(
        displayName = "ক্যালিগ্রাফি কাগজ",
        subtitle = "আরবি-বাংলা ক্যালিগ্রাফির জন্য",
        defaultSeriesTitle = "ক্যালিগ্রাফি চর্চা • ১ম দিন",
        defaultBrushName = "DIP_PEN",
        defaultInkColorArgb = 0xFF2B1D12.toInt(),
        boardSurfaceColorArgb = 0xFFF0E3C7.toInt(),
        isDarkSurface = false
    );

    val isBoardTemplate: Boolean
        get() = this != NONE

    companion object {
        fun fromNameOrNone(name: String?): BoardTemplateType {
            if (name.isNullOrBlank()) return NONE
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: NONE
        }
    }
}

enum class BoardSubtitleSize(
    val shortLabel: String,
    val displayLabel: String,
    val scaleFactor: Float
) {
    S("S", "ছোট", 0.85f),
    M("M", "মাঝারি", 1.0f),
    L("L", "বড়", 1.22f);

    companion object {
        fun fromNameOrDefault(name: String?): BoardSubtitleSize {
            if (name.isNullOrBlank()) return M
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: M
        }
    }
}

/**
 * Single subtitle cue row (Bangla / Arabic / English).
 * Timings are preserved even if the user edits text or re-records voice audio.
 */
data class SubtitleLine(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val startMs: Long = 0L,
    val endMs: Long? = null
)

/**
 * Independent canvas page inside a multi-page board lesson / recording take.
 */
data class BoardPage(
    val id: String = UUID.randomUUID().toString(),
    val label: String = "পেজ ১",
    val strokes: List<PencilStroke> = emptyList(),
    val backgroundColorArgb: Int = AndroidColor.WHITE,
    val createdAtMs: Long = System.currentTimeMillis()
)

enum class BoardTimelineActionType {
    PAGE_TURN,
    BOARD_WIPE
}

/**
 * Recorded timeline event for multi-page transitions or full-board sweep wipe.
 * Kept strictly in timeline order inside a take; undo/redo is never recorded here.
 */
data class BoardTimelineAction(
    val id: String = UUID.randomUUID().toString(),
    val type: BoardTimelineActionType,
    val fromPageIndex: Int = 0,
    val toPageIndex: Int = 0,
    val timestampMs: Long = 0L,
    val durationMs: Long = 650L
)

/**
 * Custom user-provided hand photo configuration stored in preferences (separate Chalk & Marker).
 */
data class CustomHandPhotoConfig(
    val chalkPhotoPath: String? = null,
    val markerPhotoPath: String? = null,
    val chalkScale: Float = 1.0f,
    val chalkTipX: Float = 0.16f,
    val chalkTipY: Float = 0.14f,
    val markerScale: Float = 1.0f,
    val markerTipX: Float = 0.14f,
    val markerTipY: Float = 0.12f
) {
    fun pathForDarkChalkSurface(isChalk: Boolean): String? =
        if (isChalk) chalkPhotoPath else markerPhotoPath

    fun tipX(isChalk: Boolean): Float = if (isChalk) chalkTipX else markerTipX
    fun tipY(isChalk: Boolean): Float = if (isChalk) chalkTipY else markerTipY
    fun scale(isChalk: Boolean): Float = if (isChalk) chalkScale else markerScale
}

/**
 * Complete board-class lesson state persisted optionally inside draft JSON and recording takes.
 * Legacy drafts without this object deserialize to null and keep working identically.
 */
data class BoardLessonConfig(
    val template: BoardTemplateType = BoardTemplateType.NONE,
    val seriesTitle: String = "",
    val showBookNameProp: Boolean = false,
    val bookName: String = "",
    val showHand: Boolean = true,
    val showSubtitles: Boolean = true,
    val subtitleSize: BoardSubtitleSize = BoardSubtitleSize.M,
    val highlightCurrentWord: Boolean = true,
    val pages: List<BoardPage> = emptyList(),
    val activePageIndex: Int = 0,
    val subtitles: List<SubtitleLine> = emptyList(),
    val voiceAudioPath: String? = null,
    val voiceDurationMs: Long = 0L,
    val voiceVolume: Float = 1.0f,
    val boardActions: List<BoardTimelineAction> = emptyList()
) {
    val isActiveBoardClass: Boolean
        get() = template.isBoardTemplate

    val pageCount: Int
        get() = pages.size.coerceAtLeast(1)

    val safeActivePageIndex: Int
        get() = activePageIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0))

    fun effectiveSeriesTitle(): String =
        seriesTitle.ifBlank { template.defaultSeriesTitle }

    fun toPageIndicatorText(pageIdx: Int = safeActivePageIndex): String {
        val total = pageCount
        val current = (pageIdx + 1).coerceIn(1, total)
        return "পেজ ${toBanglaBoardDigits(current)}/${toBanglaBoardDigits(total)}"
    }

    /** Returns normalized strokes list for a given page index. */
    fun strokesForPage(index: Int): List<PencilStroke> =
        pages.getOrNull(index)?.strokes ?: emptyList()

    /** Ensures pages list contains at least one entry synced with current canvas strokes. */
    fun ensureAtLeastOnePage(fallbackStrokes: List<PencilStroke> = emptyList()): BoardLessonConfig {
        if (pages.isNotEmpty()) return this
        return copy(
            pages = listOf(
                BoardPage(
                    label = "পেজ ১",
                    strokes = fallbackStrokes,
                    backgroundColorArgb = template.boardSurfaceColorArgb
                )
            ),
            activePageIndex = 0
        )
    }

    /** Returns an independent copy with synced active page strokes for immutable export snapshots. */
    fun syncActivePageStrokes(currentStrokes: List<PencilStroke>): BoardLessonConfig {
        val ensured = ensureAtLeastOnePage(currentStrokes)
        val idx = ensured.safeActivePageIndex
        val updatedPages = ensured.pages.mapIndexed { i, page ->
            if (i == idx) page.copy(strokes = currentStrokes.map { it.copy(points = it.points.toList()) })
            else page.copy(strokes = page.strokes.map { it.copy(points = it.points.toList()) })
        }
        return ensured.copy(
            pages = updatedPages,
            subtitles = ensured.subtitles.map { it.copy() },
            boardActions = ensured.boardActions.map { it.copy() }
        )
    }

    /** Creates a deep immutable copy so concurrent draft edits cannot mutate export snapshots. */
    fun deepCopy(): BoardLessonConfig = copy(
        pages = pages.map { p ->
            p.copy(strokes = p.strokes.map { s -> s.copy(points = s.points.toList()) })
        },
        subtitles = subtitles.map { it.copy() },
        boardActions = boardActions.map { it.copy() }
    )
}

/**
 * Shared geometry for board-class layout so editor, live preview, cover thumbnail, and exported MP4
 * align pixel-for-pixel.
 *
 * Guarantees:
 * - Straight-on center board surface
 * - Top series title bar clearly above board
 * - Dedicated bottom subtitle band BELOW tray (never overlaps board writing)
 * - Right-edge margin left free for social-media icons (safe zone)
 */
data class BoardLayoutMetrics(
    val frameWidth: Float,
    val frameHeight: Float,
    val titleBarRect: RectF,
    val frameOuterRect: RectF,
    val boardRect: RectF,
    val trayRect: RectF,
    val subtitleBandRect: RectF,
    val safeRightX: Float,
    val pageIndicatorX: Float,
    val pageIndicatorY: Float,
    val logoRect: RectF,
    val bookPropRect: RectF
) {
    companion object {
        fun compute(
            frameWidth: Float,
            frameHeight: Float,
            template: BoardTemplateType = BoardTemplateType.BLACKBOARD
        ): BoardLayoutMetrics {
            val w = frameWidth.coerceAtLeast(100f)
            val h = frameHeight.coerceAtLeast(100f)
            val isPortrait = h >= w

            val sidePad = w * if (isPortrait) 0.055f else 0.08f
            // Reserve right margin for Reels/TikTok/Shorts icons while keeping board generous & straight-on
            val rightSafeReserve = w * if (isPortrait) 0.085f else 0.05f
            val safeRightX = w - rightSafeReserve

            val titleTop = h * if (isPortrait) 0.055f else 0.04f
            val titleHeight = h * if (isPortrait) 0.058f else 0.085f
            val titleBarRect = RectF(sidePad, titleTop, w - sidePad, titleTop + titleHeight)

            val subtitleHeight = h * if (isPortrait) 0.135f else 0.16f
            val subtitleBottom = h * if (isPortrait) 0.965f else 0.96f
            val subtitleTop = subtitleBottom - subtitleHeight
            val subtitleBandRect = RectF(
                sidePad * 0.8f,
                subtitleTop,
                w - sidePad * 0.8f,
                subtitleBottom
            )

            val frameThickness = when (template) {
                BoardTemplateType.BLACKBOARD -> w * if (isPortrait) 0.028f else 0.018f
                BoardTemplateType.WHITEBOARD -> w * if (isPortrait) 0.016f else 0.012f
                BoardTemplateType.NOTEBOOK -> w * 0.008f
                BoardTemplateType.PARCHMENT -> w * 0.010f
                BoardTemplateType.NONE -> 0f
            }
            val trayHeight = when (template) {
                BoardTemplateType.BLACKBOARD -> h * if (isPortrait) 0.032f else 0.04f
                BoardTemplateType.WHITEBOARD -> h * if (isPortrait) 0.026f else 0.034f
                else -> 0f
            }

            val outerTop = titleBarRect.bottom + h * 0.018f
            val outerBottom = (subtitleTop - h * 0.026f - trayHeight).coerceAtLeast(outerTop + h * 0.30f)
            val outerLeft = sidePad * 0.9f
            val outerRight = (safeRightX + w * 0.02f).coerceAtMost(w - sidePad * 0.7f)
            val frameOuterRect = RectF(outerLeft, outerTop, outerRight, outerBottom)

            val boardRect = RectF(
                frameOuterRect.left + frameThickness,
                frameOuterRect.top + frameThickness,
                frameOuterRect.right - frameThickness,
                frameOuterRect.bottom - frameThickness
            )

            val trayRect = if (trayHeight > 0f) {
                RectF(
                    frameOuterRect.left - frameThickness * 0.25f,
                    frameOuterRect.bottom - frameThickness * 0.2f,
                    frameOuterRect.right + frameThickness * 0.25f,
                    frameOuterRect.bottom + trayHeight
                )
            } else {
                RectF(boardRect.left, boardRect.bottom, boardRect.right, boardRect.bottom)
            }

            val badgeMargin = boardRect.width() * 0.032f
            val pageIndicatorX = boardRect.left + badgeMargin
            val pageIndicatorY = boardRect.top + badgeMargin + h * 0.022f

            val logoW = (boardRect.width() * 0.20f).coerceIn(24f, 220f)
            val logoH = logoW * 0.48f
            val logoRect = RectF(
                boardRect.right - badgeMargin - logoW,
                boardRect.bottom - badgeMargin * 0.75f - logoH,
                boardRect.right - badgeMargin,
                boardRect.bottom - badgeMargin * 0.75f
            )

            val bookW = boardRect.width() * 0.44f
            val bookH = h * 0.036f
            val bookPropRect = RectF(
                boardRect.left + badgeMargin,
                boardRect.bottom - badgeMargin * 0.75f - bookH,
                boardRect.left + badgeMargin + bookW,
                boardRect.bottom - badgeMargin * 0.75f
            )

            return BoardLayoutMetrics(
                frameWidth = w,
                frameHeight = h,
                titleBarRect = titleBarRect,
                frameOuterRect = frameOuterRect,
                boardRect = boardRect,
                trayRect = trayRect,
                subtitleBandRect = subtitleBandRect,
                safeRightX = safeRightX,
                pageIndicatorX = pageIndicatorX,
                pageIndicatorY = pageIndicatorY,
                logoRect = logoRect,
                bookPropRect = bookPropRect
            )
        }
    }
}

fun toBanglaBoardDigits(value: Int): String {
    val map = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
    return value.toString().map { ch ->
        if (ch in '0'..'9') map[ch - '0'] else ch
    }.joinToString("")
}

/**
 * Pure helper to determine the active subtitle line and highlighted word index at [elapsedMs].
 * Works identically on JVM unit tests, Compose preview, and Android Canvas MP4 export.
 */
data class ActiveSubtitleState(
    val lineIndex: Int,
    val line: SubtitleLine,
    val words: List<String>,
    val activeWordIndex: Int
)

fun computeActiveSubtitleAndWordIndex(
    subtitles: List<SubtitleLine>,
    elapsedMs: Long,
    totalDurationMs: Long = 0L
): ActiveSubtitleState? {
    if (subtitles.isEmpty()) return null
    val sorted = subtitles.sortedBy { it.startMs }
    val activeIdx = sorted.indexOfLast { it.startMs <= elapsedMs }
    if (activeIdx < 0) return null
    val line = sorted[activeIdx]
    val explicitEnd = line.endMs
    val nextStart = sorted.getOrNull(activeIdx + 1)?.startMs
    val endMs = when {
        explicitEnd != null && explicitEnd > line.startMs -> explicitEnd
        nextStart != null && nextStart > line.startMs -> nextStart
        totalDurationMs > line.startMs -> totalDurationMs
        else -> line.startMs + 4000L
    }
    if (elapsedMs > endMs) return null
    val words = line.text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return null
    val span = (endMs - line.startMs).coerceAtLeast(1L)
    val frac = ((elapsedMs - line.startMs).toFloat() / span.toFloat()).coerceIn(0f, 0.9999f)
    val wordIdx = (frac * words.size).toInt().coerceIn(0, words.lastIndex)
    return ActiveSubtitleState(
        lineIndex = activeIdx,
        line = line,
        words = words,
        activeWordIndex = wordIdx
    )
}

/**
 * Pure helper for board page CRUD operations (add / duplicate / reorder / delete).
 */
object BoardPageOps {
    fun addPage(config: BoardLessonConfig): BoardLessonConfig {
        val ensured = config.ensureAtLeastOnePage()
        val nextNum = ensured.pages.size + 1
        val newPage = BoardPage(
            label = "পেজ ${toBanglaBoardDigits(nextNum)}",
            strokes = emptyList(),
            backgroundColorArgb = ensured.template.boardSurfaceColorArgb
        )
        val updatedPages = ensured.pages + newPage
        return ensured.copy(
            pages = updatedPages,
            activePageIndex = updatedPages.lastIndex
        )
    }

    fun duplicatePage(config: BoardLessonConfig, index: Int): BoardLessonConfig {
        val ensured = config.ensureAtLeastOnePage()
        if (index !in ensured.pages.indices) return ensured
        val src = ensured.pages[index]
        val clone = src.copy(
            id = UUID.randomUUID().toString(),
            label = "${src.label} (কপি)",
            strokes = src.strokes.map { it.copy() },
            createdAtMs = System.currentTimeMillis()
        )
        val mutable = ensured.pages.toMutableList()
        mutable.add(index + 1, clone)
        return ensured.copy(
            pages = renumberDefaultLabels(mutable),
            activePageIndex = index + 1
        )
    }

    fun reorderPage(config: BoardLessonConfig, fromIndex: Int, toIndex: Int): BoardLessonConfig {
        val ensured = config.ensureAtLeastOnePage()
        if (fromIndex !in ensured.pages.indices || toIndex !in ensured.pages.indices || fromIndex == toIndex) {
            return ensured
        }
        val mutable = ensured.pages.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        val newActive = when (ensured.activePageIndex) {
            fromIndex -> toIndex
            in (fromIndex + 1)..toIndex -> ensured.activePageIndex - 1
            in toIndex until fromIndex -> ensured.activePageIndex + 1
            else -> ensured.activePageIndex
        }.coerceIn(0, mutable.lastIndex)
        return ensured.copy(
            pages = renumberDefaultLabels(mutable),
            activePageIndex = newActive
        )
    }

    fun deletePage(config: BoardLessonConfig, index: Int): BoardLessonConfig {
        val ensured = config.ensureAtLeastOnePage()
        if (ensured.pages.size <= 1 || index !in ensured.pages.indices) return ensured
        val mutable = ensured.pages.toMutableList()
        mutable.removeAt(index)
        val newActive = ensured.activePageIndex.coerceIn(0, mutable.lastIndex)
        return ensured.copy(
            pages = renumberDefaultLabels(mutable),
            activePageIndex = newActive
        )
    }

    private fun renumberDefaultLabels(pages: List<BoardPage>): List<BoardPage> =
        pages.mapIndexed { idx, page ->
            val defaultLabel = "পেজ ${toBanglaBoardDigits(idx + 1)}"
            if (page.label.startsWith("পেজ ")) page.copy(label = defaultLabel) else page
        }
}
