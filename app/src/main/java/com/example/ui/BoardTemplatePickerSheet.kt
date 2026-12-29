package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StudioPreferences
import com.example.model.BoardLayoutMetrics
import com.example.model.BoardLessonConfig
import com.example.model.BoardTemplateType
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.HindSiliguri

/**
 * Bangla modal sheet letting the user pick one of the 4 Board Class templates (all 9:16 default)
 * and customize the remembered series title before launching the board classroom editor.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardTemplatePickerSheet(
    onDismiss: () -> Unit,
    onSelectTemplate: (template: BoardTemplateType, seriesTitle: String) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val templates = remember {
        listOf(
            BoardTemplateType.BLACKBOARD,
            BoardTemplateType.WHITEBOARD,
            BoardTemplateType.NOTEBOOK,
            BoardTemplateType.PARCHMENT
        )
    }
    var selectedTemplate by remember { mutableStateOf(BoardTemplateType.BLACKBOARD) }
    var seriesTitle by remember(selectedTemplate) {
        mutableStateOf(StudioPreferences.loadBoardSeriesTitle(context, selectedTemplate))
    }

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
                .padding(bottom = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AkibukiColors.LightPrimaryContainer,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.School,
                            contentDescription = null,
                            tint = AkibukiColors.LightPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "বোর্ড ক্লাস",
                        fontFamily = HindSiliguri,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = AkibukiColors.LightInk
                    )
                    Text(
                        text = "৯:১৬ ক্লাসরুম বোর্ড বেছে নিন — সম্পূর্ণ অফলাইন",
                        fontFamily = HindSiliguri,
                        fontSize = 12.sp,
                        color = AkibukiColors.LightSecondary
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("board_picker_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "বন্ধ করুন",
                        tint = AkibukiColors.LightSecondary
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
            ) {
                items(templates, key = { it.name }) { tpl ->
                    BoardTemplatePreviewCard(
                        template = tpl,
                        selected = tpl == selectedTemplate,
                        onClick = { selectedTemplate = tpl }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = seriesTitle,
                onValueChange = { seriesTitle = it },
                label = {
                    Text(
                        text = "উপরের শিরোনাম (মনে রাখা হবে)",
                        fontFamily = HindSiliguri,
                        fontSize = 12.sp
                    )
                },
                placeholder = {
                    Text(
                        text = selectedTemplate.defaultSeriesTitle,
                        fontFamily = HindSiliguri
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AkibukiColors.LightPrimary,
                    unfocusedBorderColor = AkibukiColors.LightBorder,
                    focusedTextColor = AkibukiColors.LightInk,
                    unfocusedTextColor = AkibukiColors.LightInk
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("board_series_title_input")
            )

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = {
                    val finalTitle = seriesTitle.trim().ifBlank { selectedTemplate.defaultSeriesTitle }
                    StudioPreferences.saveBoardSeriesTitle(context, selectedTemplate, finalTitle)
                    onSelectTemplate(selectedTemplate, finalTitle)
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AkibukiColors.LightPrimary,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("board_class_start_button")
            ) {
                Text(
                    text = "${selectedTemplate.displayName} দিয়ে শুরু করুন",
                    fontFamily = HindSiliguri,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )
            }
        }
    }
}

@Composable
private fun BoardTemplatePreviewCard(
    template: BoardTemplateType,
    selected: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightSurface,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder
        ),
        shadowElevation = if (selected) 3.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("board_template_card_${template.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(9f / 11f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(template.boardSurfaceColorArgb))
                    .drawBehind {
                        drawIntoCanvas { canvas ->
                            val metrics = BoardLayoutMetrics.compute(size.width, size.height, template)
                            BoardSceneRenderer.drawSceneBackground(
                                canvas = canvas.nativeCanvas,
                                context = context,
                                metrics = metrics,
                                config = BoardLessonConfig(
                                    template = template,
                                    seriesTitle = template.defaultSeriesTitle
                                ),
                                activePageIndex = 0,
                                drawBadgesAndTitle = true
                            )
                        }
                    }
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = template.displayName,
                fontFamily = HindSiliguri,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = AkibukiColors.LightInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = template.subtitle,
                fontFamily = HindSiliguri,
                fontSize = 11.sp,
                color = AkibukiColors.LightSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
