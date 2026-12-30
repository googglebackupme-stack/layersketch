package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.HindSiliguri

/**
 * Concept A — Slim light canvas-first top bar:
 * Back/Home, Draft title (tap to rename), Undo (long-press for history),
 * Redo (long-press for redo 3), "ভিডিও দেখুন" preview pill, and Record pill.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SketchbookTopBar(
  modifier: Modifier = Modifier,
  draftTitle: String = "নতুন আঁকা",
  isAutoSaved: Boolean = false,
  canUndo: Boolean,
  canRedo: Boolean,
  isRecording: Boolean = false,
  recordingElapsedSeconds: Int = 0,
  hasRecordingToPreview: Boolean = false,
  onBackClick: () -> Unit,
  onRenameClick: () -> Unit,
  onUndoClick: () -> Unit,
  onRedoClick: () -> Unit,
  onUndoLongClick: () -> Unit = {},
  onRedoLongClick: () -> Unit = {},
  onPreviewVideoClick: () -> Unit = {},
  onRecordClick: () -> Unit
) {
  Surface(
    modifier = modifier
      .fillMaxWidth()
      .zIndex(30f),
    color = AkibukiColors.LightBackground,
    shadowElevation = 0.dp
  ) {
    androidx.compose.foundation.layout.Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(56.dp)
          .padding(start = 2.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(0.dp)
      ) {
        // 1. Back / Home
        IconButton(
          onClick = onBackClick,
          modifier = Modifier.testTag("draw_back_home_btn")
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "হোম পর্দায় ফিরুন",
            tint = AkibukiColors.LightInk,
            modifier = Modifier.size(21.dp)
          )
        }

        // 2. Draft Name (tappable to rename) + subtle auto-save dot
        Row(
          modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onRenameClick)
            .padding(horizontal = 4.dp, vertical = 10.dp)
            .testTag("draw_draft_title_btn"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Text(
            text = draftTitle,
            fontFamily = HindSiliguri,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
          )
          if (isAutoSaved) {
            Box(
              modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(AkibukiColors.LightPrimary)
            )
          }
        }

        // 3. Undo (tap = 1 step, long-press = multi-step history)
        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(CircleShape)
            .combinedClickable(
              enabled = canUndo,
              onClick = onUndoClick,
              onLongClick = onUndoLongClick
            )
            .testTag("draw_undo_btn"),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Undo,
            contentDescription = "আগের ধাপে ফিরুন",
            tint = if (canUndo) AkibukiColors.LightInk else AkibukiColors.LightBorder,
            modifier = Modifier.size(20.dp)
          )
        }

        // 4. Redo (tap = 1 step, long-press = 3 steps)
        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(CircleShape)
            .combinedClickable(
              enabled = canRedo,
              onClick = onRedoClick,
              onLongClick = onRedoLongClick
            )
            .testTag("draw_redo_btn"),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Redo,
            contentDescription = "পরের ধাপে যান",
            tint = if (canRedo) AkibukiColors.LightInk else AkibukiColors.LightBorder,
            modifier = Modifier.size(20.dp)
          )
        }

        // 5. Preview Video Pill ("ভিডিও দেখুন") — sleek visual pill inside 48dp touch target
        val isPreviewHighlighted = hasRecordingToPreview || isRecording
        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onPreviewVideoClick)
            .padding(end = 3.dp)
            .testTag("canvas_preview_video_btn"),
          contentAlignment = Alignment.Center
        ) {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (isPreviewHighlighted) AkibukiColors.LightPrimary else AkibukiColors.LightSurface,
            border = if (isPreviewHighlighted) null else BorderStroke(1.dp, AkibukiColors.LightPrimary.copy(alpha = 0.45f)),
            shadowElevation = if (isPreviewHighlighted) 1.dp else 0.dp
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
              Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = "ভিডিও দেখুন",
                tint = if (isPreviewHighlighted) Color.White else AkibukiColors.LightPrimary,
                modifier = Modifier.size(15.dp)
              )
              Text(
                text = "ভিডিও দেখুন",
                fontFamily = HindSiliguri,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (isPreviewHighlighted) Color.White else AkibukiColors.LightPrimary,
                maxLines = 1,
                softWrap = false
              )
            }
          }
        }

        // 6. Record Pill Button (Red #DC2626 strictly reserved for recording!)
        val recTimeText = toBanglaDigits(
          String.format(
            java.util.Locale.US,
            "%d:%02d",
            recordingElapsedSeconds / 60,
            recordingElapsedSeconds % 60
          )
        )
        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onRecordClick)
            .testTag("draw_record_btn"),
          contentAlignment = Alignment.Center
        ) {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (isRecording) AkibukiColors.RecordRed else AkibukiColors.RecordRedContainer,
            border = if (isRecording) null else BorderStroke(1.dp, AkibukiColors.RecordRed.copy(alpha = 0.25f))
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
              Icon(
                imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.FiberManualRecord,
                contentDescription = if (isRecording) "রেকর্ডিং থামান" else "রেকর্ডিং শুরু করুন",
                tint = if (isRecording) Color.White else AkibukiColors.RecordRed,
                modifier = Modifier.size(12.dp)
              )
              Text(
                text = if (isRecording) recTimeText else "রেকর্ড",
                fontFamily = HindSiliguri,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (isRecording) Color.White else AkibukiColors.RecordRed,
                maxLines = 1,
                softWrap = false
              )
            }
          }
        }
      }
      HorizontalDivider(thickness = 1.dp, color = AkibukiColors.LightBorder)
    }
  }
}
