package com.example.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StudioPreferences
import com.example.model.BoardLessonConfig
import com.example.model.BoardPageOps
import com.example.model.BoardTemplateType
import com.example.model.BoardTimelineAction
import com.example.model.BoardTimelineActionType
import com.example.model.PencilStroke
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.HindSiliguri

/**
 * Compact modal host keeping MainActivity.kt lean while orchestrating every Board Class
 * sheet/dialog (Template Picker, Page Manager, Series Title / Book Name Prop editor,
 * and Voice + Subtitles Studio).
 */
/**
 * Compact draw-screen HUD overlay (top editable title chip + BoardPagesBar) extracted out of
 * MainActivity.SketchbookAppScreen to keep SketchbookAppScreen well under the JVM 64KB method limit.
 */
@Composable
fun BoardClassDrawOverlay(
    boardConfig: BoardLessonConfig?,
    currentCanvasStrokes: List<PencilStroke>,
    chromeAlpha: Float,
    topModifier: Modifier = Modifier,
    bottomModifier: Modifier = Modifier,
    onOpenTitleEditor: () -> Unit,
    onOpenPageManager: () -> Unit,
    onOpenVoiceSubtitles: () -> Unit,
    onBoardUpdated: (BoardLessonConfig, newCanvasStrokes: List<PencilStroke>?, toastMessage: String?) -> Unit,
    showTopTitleChip: Boolean = true
) {
    if (boardConfig == null || !boardConfig.isActiveBoardClass) return

    if (showTopTitleChip) {
        androidx.compose.material3.Surface(
            onClick = onOpenTitleEditor,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
            color = androidx.compose.ui.graphics.Color(boardConfig.template.boardSurfaceColorArgb).copy(alpha = 0.92f),
            border = androidx.compose.foundation.BorderStroke(1.dp, AkibukiColors.LightBorder),
            modifier = topModifier
                .testTag("board_top_title_chip")
        ) {
            Text(
                text = "${boardConfig.effectiveSeriesTitle()}  •  ${boardConfig.toPageIndicatorText()}",
                fontFamily = HindSiliguri,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = if (boardConfig.template.isDarkSurface) androidx.compose.ui.graphics.Color(0xFFFAF6EA) else AkibukiColors.LightInk,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
            )
        }
    }

    BoardPagesBar(
        config = boardConfig,
        onOpenPageManager = onOpenPageManager,
        onNextOrAddPage = {
            val ensured = boardConfig.ensureAtLeastOnePage(currentCanvasStrokes)
            val curIdx = ensured.safeActivePageIndex
            val pagesMut = ensured.pages.toMutableList()
            pagesMut[curIdx] = pagesMut[curIdx].copy(strokes = currentCanvasStrokes)
            val synced = ensured.copy(pages = pagesMut)
            val nextIdx = curIdx + 1
            val updated = if (nextIdx < synced.pages.size) {
                synced.copy(
                    activePageIndex = nextIdx,
                    boardActions = synced.boardActions + BoardTimelineAction(
                        type = BoardTimelineActionType.PAGE_TURN,
                        fromPageIndex = curIdx,
                        toPageIndex = nextIdx,
                        timestampMs = System.currentTimeMillis()
                    )
                )
            } else {
                val added = BoardPageOps.addPage(synced)
                added.copy(
                    boardActions = added.boardActions + BoardTimelineAction(
                        type = BoardTimelineActionType.PAGE_TURN,
                        fromPageIndex = curIdx,
                        toPageIndex = added.safeActivePageIndex,
                        timestampMs = System.currentTimeMillis()
                    )
                )
            }
            onBoardUpdated(updated, updated.strokesForPage(updated.safeActivePageIndex), updated.toPageIndicatorText())
        },
        onWipeBoard = {
            val ensured = boardConfig.ensureAtLeastOnePage(currentCanvasStrokes)
            val curIdx = ensured.safeActivePageIndex
            val pagesMut = ensured.pages.toMutableList()
            pagesMut[curIdx] = pagesMut[curIdx].copy(strokes = currentCanvasStrokes)
            val wipeAction = BoardTimelineAction(
                type = BoardTimelineActionType.BOARD_WIPE,
                fromPageIndex = curIdx,
                toPageIndex = curIdx,
                timestampMs = System.currentTimeMillis(),
                durationMs = 850L
            )
            onBoardUpdated(
                ensured.copy(pages = pagesMut, boardActions = ensured.boardActions + wipeAction),
                emptyList(),
                "বোর্ড মোছা হয়েছে (ভিডিওতে ডাস্টার অ্যানিমেশন দেখাবে)"
            )
        },
        onOpenVoiceSubtitles = onOpenVoiceSubtitles,
        modifier = bottomModifier
    )
}

@Composable
fun BoardClassModalsHost(
    draftId: String,
    activeTakeId: String?,
    boardConfig: BoardLessonConfig?,
    currentCanvasStrokes: List<PencilStroke>,
    showTemplatePicker: Boolean,
    showPageManager: Boolean,
    showVoiceStudio: Boolean,
    showTitleEditor: Boolean,
    onDismissTemplatePicker: () -> Unit,
    onStartBoardClass: (BoardTemplateType, String) -> Unit,
    onDismissPageManager: () -> Unit,
    onDismissVoiceStudio: () -> Unit,
    onDismissTitleEditor: () -> Unit,
    onUpdateBoardConfig: (BoardLessonConfig, syncCanvasStrokes: List<PencilStroke>?) -> Unit
) {
    val context = LocalContext.current

    if (showTemplatePicker) {
        BoardTemplatePickerSheet(
            onDismiss = onDismissTemplatePicker,
            onSelectTemplate = { tpl, title ->
                onDismissTemplatePicker()
                onStartBoardClass(tpl, title)
            }
        )
    }

    if (boardConfig != null && boardConfig.isActiveBoardClass) {
        val synced = remember(boardConfig, currentCanvasStrokes) {
            val ensured = boardConfig.ensureAtLeastOnePage(currentCanvasStrokes)
            val idx = ensured.safeActivePageIndex
            val pages = ensured.pages.toMutableList()
            pages[idx] = pages[idx].copy(strokes = currentCanvasStrokes.toList())
            ensured.copy(pages = pages)
        }

        if (showPageManager) {
            BoardPageManagerSheet(
                config = synced,
                onDismiss = onDismissPageManager,
                onSelectPage = { targetIdx ->
                    if (targetIdx != synced.safeActivePageIndex && targetIdx in synced.pages.indices) {
                        val action = BoardTimelineAction(
                            type = BoardTimelineActionType.PAGE_TURN,
                            fromPageIndex = synced.safeActivePageIndex,
                            toPageIndex = targetIdx,
                            timestampMs = System.currentTimeMillis(),
                            durationMs = 680L
                        )
                        val updated = synced.copy(
                            activePageIndex = targetIdx,
                            boardActions = synced.boardActions + action
                        )
                        onUpdateBoardConfig(updated, updated.strokesForPage(targetIdx))
                    }
                },
                onAddPage = {
                    val prevIdx = synced.safeActivePageIndex
                    val added = BoardPageOps.addPage(synced)
                    val action = BoardTimelineAction(
                        type = BoardTimelineActionType.PAGE_TURN,
                        fromPageIndex = prevIdx,
                        toPageIndex = added.safeActivePageIndex,
                        timestampMs = System.currentTimeMillis(),
                        durationMs = 680L
                    )
                    onUpdateBoardConfig(
                        added.copy(boardActions = added.boardActions + action),
                        emptyList()
                    )
                },
                onDuplicatePage = { idx ->
                    val dup = BoardPageOps.duplicatePage(synced, idx)
                    onUpdateBoardConfig(dup, dup.strokesForPage(dup.safeActivePageIndex))
                },
                onReorderPage = { from, to ->
                    val reordered = BoardPageOps.reorderPage(synced, from, to)
                    onUpdateBoardConfig(reordered, reordered.strokesForPage(reordered.safeActivePageIndex))
                },
                onDeletePage = { delIdx ->
                    val deleted = BoardPageOps.deletePage(synced, delIdx)
                    onUpdateBoardConfig(deleted, deleted.strokesForPage(deleted.safeActivePageIndex))
                }
            )
        }

        if (showVoiceStudio) {
            val estDurMs = (synced.pages.sumOf { it.strokes.size } * 750L).coerceAtLeast(6000L)
            VoiceSubtitleStudioDialog(
                draftId = draftId,
                takeId = activeTakeId,
                initialConfig = synced,
                estimatedBoardDurationMs = estDurMs,
                onDismiss = onDismissVoiceStudio,
                onSave = { updated ->
                    onUpdateBoardConfig(updated, null)
                    onDismissVoiceStudio()
                }
            )
        }

        if (showTitleEditor) {
            var titleText by remember(synced.seriesTitle) { mutableStateOf(synced.effectiveSeriesTitle()) }
            var showBookProp by remember(synced.showBookNameProp) { mutableStateOf(synced.showBookNameProp) }
            var bookText by remember(synced.bookName) { mutableStateOf(synced.bookName) }
            var showHand by remember(synced.showHand) { mutableStateOf(synced.showHand) }

            AlertDialog(
                onDismissRequest = onDismissTitleEditor,
                title = {
                    Text(
                        text = "বোর্ড শিরোনাম ও সেটিংস",
                        fontFamily = HindSiliguri,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = titleText,
                            onValueChange = { titleText = it },
                            label = { Text("উপরের শিরোনাম", fontFamily = HindSiliguri, fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("board_edit_title_input")
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ভিডিওতে হাত দেখান",
                                fontFamily = HindSiliguri,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = showHand,
                                onCheckedChange = { showHand = it },
                                colors = SwitchDefaults.colors(checkedTrackColor = AkibukiColors.LightPrimary)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "বইয়ের নাম দেখান (ঐচ্ছিক)",
                                fontFamily = HindSiliguri,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = showBookProp,
                                onCheckedChange = { showBookProp = it },
                                colors = SwitchDefaults.colors(checkedTrackColor = AkibukiColors.LightPrimary),
                                modifier = Modifier.testTag("board_book_prop_switch")
                            )
                        }
                        if (showBookProp) {
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = bookText,
                                onValueChange = { bookText = it },
                                label = { Text("বইয়ের নাম লিখুন", fontFamily = HindSiliguri, fontSize = 12.sp) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("board_book_prop_input")
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val cleanTitle = titleText.trim().ifBlank { synced.template.defaultSeriesTitle }
                            StudioPreferences.saveBoardSeriesTitle(context, synced.template, cleanTitle)
                            StudioPreferences.saveBoardShowHand(context, showHand)
                            onUpdateBoardConfig(
                                synced.copy(
                                    seriesTitle = cleanTitle,
                                    showBookNameProp = showBookProp,
                                    bookName = bookText.trim(),
                                    showHand = showHand
                                ),
                                null
                            )
                            onDismissTitleEditor()
                        },
                        modifier = Modifier.testTag("board_title_save_btn")
                    ) {
                        Text("সংরক্ষণ", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismissTitleEditor) {
                        Text("বাতিল", fontFamily = HindSiliguri)
                    }
                }
            )
        }
    }
}
