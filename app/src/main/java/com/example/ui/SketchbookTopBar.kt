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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.FiberManualRecord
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
 * Concept A — Slim light canvas-first top bar with EXACTLY 5 controls:
 * 1) Back/Home, 2) Draft title (tap to rename), 3) Undo (long-press for history),
 * 4) Redo (long-press for redo 3), 5) Record pill button (switches to timer + stop while recording).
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
  onBackClick: () -> Unit,
  onRenameClick: () -> Unit,
  onUndoClick: () -> Unit,
  onRedoClick: () -> Unit,
  onUndoLongClick: () -> Unit = {},
  onRedoLongClick: () -> Unit = {},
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
          .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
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
            modifier = Modifier.size(22.dp)
          )
        }

        // 2. Draft Name (tappable to rename) + subtle auto-save dot
        Row(
          modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onRenameClick)
            .padding(horizontal = 8.dp, vertical = 10.dp)
            .testTag("draw_draft_title_btn"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Text(
            text = draftTitle,
            fontFamily = HindSiliguri,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          if (isAutoSaved) {
            Box(
              modifier = Modifier
                .size(7.dp)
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
            modifier = Modifier.size(22.dp)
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
            modifier = Modifier.size(22.dp)
          )
        }

        // 5. Record Pill Button (Red #DC2626 strictly reserved for recording!)
        val recTimeText = toBanglaDigits(
          String.format(
            java.util.Locale.US,
            "%d:%02d",
            recordingElapsedSeconds / 60,
            recordingElapsedSeconds % 60
          )
        )
        Surface(
          onClick = onRecordClick,
          shape = RoundedCornerShape(20.dp),
          color = if (isRecording) AkibukiColors.RecordRed else AkibukiColors.RecordRedContainer,
          border = if (isRecording) null else BorderStroke(1.dp, AkibukiColors.RecordRed.copy(alpha = 0.25f)),
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .padding(start = 4.dp)
            .testTag("draw_record_btn")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
          ) {
            Icon(
              imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.FiberManualRecord,
              contentDescription = if (isRecording) "রেকর্ডিং থামান" else "রেকর্ডিং শুরু করুন",
              tint = if (isRecording) Color.White else AkibukiColors.RecordRed,
              modifier = Modifier.size(14.dp)
            )
            Text(
              text = if (isRecording) recTimeText else "রেকর্ড",
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              color = if (isRecording) Color.White else AkibukiColors.RecordRed,
              maxLines = 1
            )
          }
        }
      }
      HorizontalDivider(thickness = 1.dp, color = AkibukiColors.LightBorder)
    }
  }
}
