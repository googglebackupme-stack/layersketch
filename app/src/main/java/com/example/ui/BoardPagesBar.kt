package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BoardLessonConfig
import com.example.model.toBanglaBoardDigits
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.HindSiliguri

/**
 * Compact board-lesson toolbar anchored cleanly above the dock while in Board Class mode.
 * Provides instant access to page counter/manager, "পরের পেজ", and "পুরো বোর্ড মুছুন".
 */
@Composable
fun BoardPagesBar(
    config: BoardLessonConfig,
    onOpenPageManager: () -> Unit,
    onNextOrAddPage: () -> Unit,
    onWipeBoard: () -> Unit,
    onOpenVoiceSubtitles: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Page indicator / manager trigger (>=48dp touch target)
        Surface(
            onClick = onOpenPageManager,
            shape = RoundedCornerShape(12.dp),
            color = AkibukiColors.LightSurface,
            border = BorderStroke(1.dp, AkibukiColors.LightBorder),
            modifier = Modifier
                .height(48.dp)
                .testTag("board_pages_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Layers,
                    contentDescription = "পেজ তালিকা",
                    tint = AkibukiColors.LightPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = config.toPageIndicatorText(),
                    fontFamily = HindSiliguri,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = AkibukiColors.LightInk
                )
            }
        }

        // "পরের পেজ"
        Surface(
            onClick = onNextOrAddPage,
            shape = RoundedCornerShape(12.dp),
            color = AkibukiColors.LightPrimary,
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("board_next_page_btn")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "পরের পেজ",
                    fontFamily = HindSiliguri,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // "পুরো বোর্ড মুছুন"
        Surface(
            onClick = onWipeBoard,
            shape = RoundedCornerShape(12.dp),
            color = AkibukiColors.LightSurfaceSoft,
            border = BorderStroke(1.dp, AkibukiColors.LightBorder),
            modifier = Modifier
                .height(48.dp)
                .testTag("board_wipe_all_btn")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CleaningServices,
                    contentDescription = "পুরো বোর্ড মুছুন",
                    tint = AkibukiColors.LightInk,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "মুছুন",
                    fontFamily = HindSiliguri,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    color = AkibukiColors.LightInk
                )
            }
        }

        // Quick entry to "গলা যোগ করুন"
        Surface(
            onClick = onOpenVoiceSubtitles,
            shape = RoundedCornerShape(12.dp),
            color = AkibukiColors.LightPrimaryContainer,
            border = BorderStroke(1.dp, AkibukiColors.LightPrimary.copy(alpha = 0.25f)),
            modifier = Modifier
                .height(48.dp)
                .testTag("board_voice_subtitles_btn")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "গলা ও সাবটাইটেল",
                    tint = AkibukiColors.LightPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "গলা",
                    fontFamily = HindSiliguri,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = AkibukiColors.LightPrimary
                )
            }
        }
    }
}

/**
 * Full Bangla Page Manager sheet allowing jump, add, duplicate, reorder, and delete (with confirm).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardPageManagerSheet(
    config: BoardLessonConfig,
    onDismiss: () -> Unit,
    onSelectPage: (Int) -> Unit,
    onAddPage: () -> Unit,
    onDuplicatePage: (Int) -> Unit,
    onReorderPage: (fromIndex: Int, toIndex: Int) -> Unit,
    onDeletePage: (Int) -> Unit
) {
    val ensured = remember(config) { config.ensureAtLeastOnePage() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pendingDeleteIndex by remember { mutableStateOf<Int?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AkibukiColors.LightBackground,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "বোর্ডের পেজসমূহ (${toBanglaBoardDigits(ensured.pages.size)})",
                        fontFamily = HindSiliguri,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp,
                        color = AkibukiColors.LightInk
                    )
                    Text(
                        text = "ধাপে ধাপে পাঠের জন্য পেজ যোগ, কপি বা সাজিয়ে নিন",
                        fontFamily = HindSiliguri,
                        fontSize = 12.sp,
                        color = AkibukiColors.LightSecondary
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("board_pages_close_btn")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "বন্ধ করুন", tint = AkibukiColors.LightSecondary)
                }
            }

            Spacer(Modifier.height(10.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
            ) {
                itemsIndexed(ensured.pages, key = { _, p -> p.id }) { idx, page ->
                    val isCurrent = idx == ensured.safeActivePageIndex
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isCurrent) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightSurface,
                        border = BorderStroke(
                            width = if (isCurrent) 1.5.dp else 1.dp,
                            color = if (isCurrent) AkibukiColors.LightPrimary else AkibukiColors.LightBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectPage(idx)
                                onDismiss()
                            }
                            .testTag("board_page_row_$idx")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(page.backgroundColorArgb)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = toBanglaBoardDigits(idx + 1),
                                    fontFamily = HindSiliguri,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = if (ensured.template.isDarkSurface) Color.White else AkibukiColors.LightInk
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = page.label,
                                    fontFamily = HindSiliguri,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = AkibukiColors.LightInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${toBanglaBoardDigits(page.strokes.size)} স্ট্রোক" +
                                        if (isCurrent) " • চালু" else "",
                                    fontFamily = HindSiliguri,
                                    fontSize = 11.sp,
                                    color = if (isCurrent) AkibukiColors.LightPrimary else AkibukiColors.LightSecondary
                                )
                            }
                            IconButton(
                                onClick = { if (idx > 0) onReorderPage(idx, idx - 1) },
                                enabled = idx > 0,
                                modifier = Modifier.testTag("board_page_up_$idx")
                            ) {
                                Icon(
                                    Icons.Rounded.ArrowUpward,
                                    contentDescription = "উপরে তুলুন",
                                    tint = if (idx > 0) AkibukiColors.LightInk else AkibukiColors.LightBorder
                                )
                            }
                            IconButton(
                                onClick = { if (idx < ensured.pages.lastIndex) onReorderPage(idx, idx + 1) },
                                enabled = idx < ensured.pages.lastIndex,
                                modifier = Modifier.testTag("board_page_down_$idx")
                            ) {
                                Icon(
                                    Icons.Rounded.ArrowDownward,
                                    contentDescription = "নিচে নামান",
                                    tint = if (idx < ensured.pages.lastIndex) AkibukiColors.LightInk else AkibukiColors.LightBorder
                                )
                            }
                            IconButton(
                                onClick = { onDuplicatePage(idx) },
                                modifier = Modifier.testTag("board_page_dup_$idx")
                            ) {
                                Icon(
                                    Icons.Rounded.ContentCopy,
                                    contentDescription = "কপি করুন",
                                    tint = AkibukiColors.LightPrimary
                                )
                            }
                            IconButton(
                                onClick = { pendingDeleteIndex = idx },
                                enabled = ensured.pages.size > 1,
                                modifier = Modifier.testTag("board_page_del_$idx")
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "মুছে ফেলুন",
                                    tint = if (ensured.pages.size > 1) Color(0xFFDC2626) else AkibukiColors.LightBorder
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Button(
                onClick = {
                    onAddPage()
                    onDismiss()
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AkibukiColors.LightPrimary,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("board_add_page_sheet_btn")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "নতুন পেজ যোগ করুন",
                    fontFamily = HindSiliguri,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )
            }
        }
    }

    pendingDeleteIndex?.let { delIdx ->
        val pageLabel = ensured.pages.getOrNull(delIdx)?.label ?: "এই পেজ"
        AlertDialog(
            onDismissRequest = { pendingDeleteIndex = null },
            title = {
                Text(
                    text = "পেজ মুছে ফেলবেন?",
                    fontFamily = HindSiliguri,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "\"$pageLabel\" এবং এর সব লেখা স্থায়ীভাবে মুছে যাবে।",
                    fontFamily = HindSiliguri,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePage(delIdx)
                        pendingDeleteIndex = null
                    },
                    modifier = Modifier.testTag("board_page_delete_confirm")
                ) {
                    Text(
                        text = "মুছে ফেলুন",
                        fontFamily = HindSiliguri,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFDC2626)
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteIndex = null }) {
                    Text(text = "বাতিল", fontFamily = HindSiliguri)
                }
            }
        )
    }
}
