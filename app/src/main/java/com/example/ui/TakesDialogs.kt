package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.model.RecordingTakeMeta
import com.example.model.RecordingTakePayload
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri

/**
 * Safety choice shown before continuing a Take that has already been exported
 * or is not the newest take, so the original is never silently overwritten.
 */
@Composable
fun AppendSafetyChoiceDialog(
  takeName: String,
  wasExported: Boolean,
  onDuplicateAndAppend: () -> Unit,
  onAppendDirectly: () -> Unit,
  onDismiss: () -> Unit
) {
  val reason = if (wasExported) {
    "“$takeName” ইতিমধ্যে ভিডিওতে এক্সপোর্ট করা হয়েছে। মূল রেকর্ডিং অক্ষত রাখতে কপিতে আঁকা নিরাপদ।"
  } else {
    "“$takeName” সর্বশেষ টেক নয়। মূল রেকর্ডিং অক্ষত রাখতে কপিতে আঁকা নিরাপদ।"
  }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = AkibukiColors.LightSurface,
    shape = AkibukiRadii.Card,
    title = {
      Text(
        text = "কীভাবে যোগ করবেন?",
        fontFamily = HindSiliguri,
        fontSize = 17.sp,
        fontWeight = FontWeight.Bold,
        color = AkibukiColors.LightInk
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = reason,
          fontFamily = HindSiliguri,
          fontSize = 13.sp,
          color = AkibukiColors.LightSecondary
        )
        Button(
          onClick = onDuplicateAndAppend,
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
          shape = AkibukiRadii.Button,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("append_duplicate_recommended_btn")
        ) {
          Icon(Icons.Default.ContentCopy, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text(
            text = "আগেরটা রেখে কপিতে আঁকুন",
            fontFamily = HindSiliguri,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
          )
        }
        OutlinedButton(
          onClick = onAppendDirectly,
          border = BorderStroke(1.dp, AkibukiColors.LightBorder),
          shape = AkibukiRadii.Button,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("append_directly_btn")
        ) {
          Text(
            text = "এই টেকেই যোগ করুন",
            fontFamily = HindSiliguri,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = AkibukiColors.LightInk
          )
        }
      }
    },
    confirmButton = {},
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.heightIn(min = 48.dp)
      ) {
        Text("বাতিল", fontFamily = HindSiliguri, color = AkibukiColors.LightSecondary)
      }
    }
  )
}

/**
 * Simple gap choice before starting an append session.
 * "ছোট্ট বিরতি" inserts a deliberate ~1s pause marker that survives idle-pause trimming.
 */
@Composable
fun AppendGapChoiceDialog(
  takeName: String,
  onSelectGap: (gapMs: Long) -> Unit,
  onDismiss: () -> Unit
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = AkibukiColors.LightSurface,
    shape = AkibukiRadii.Card,
    title = {
      Text(
        text = "নতুন অংশ কখন শুরু হবে?",
        fontFamily = HindSiliguri,
        fontSize = 17.sp,
        fontWeight = FontWeight.Bold,
        color = AkibukiColors.LightInk
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "“$takeName”-এর শেষ থেকে নতুন স্ট্রোকগুলো যোগ হবে।",
          fontFamily = HindSiliguri,
          fontSize = 13.sp,
          color = AkibukiColors.LightSecondary
        )
        Surface(
          onClick = { onSelectGap(0L) },
          shape = RoundedCornerShape(12.dp),
          color = AkibukiColors.LightPrimaryContainer,
          border = BorderStroke(1.dp, AkibukiColors.LightPrimary.copy(alpha = 0.4f)),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .testTag("append_gap_none_btn")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = AkibukiColors.LightPrimary, modifier = Modifier.size(22.dp))
            Column {
              Text("সঙ্গে সঙ্গে", fontFamily = HindSiliguri, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightInk)
              Text("কোনো বিরতি ছাড়াই একটানা চলবে", fontFamily = HindSiliguri, fontSize = 11.sp, color = AkibukiColors.LightSecondary)
            }
          }
        }
        Surface(
          onClick = { onSelectGap(1000L) },
          shape = RoundedCornerShape(12.dp),
          color = AkibukiColors.LightSurfaceSoft,
          border = BorderStroke(1.dp, AkibukiColors.LightBorder),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .testTag("append_gap_pause_btn")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Icon(Icons.Default.PauseCircleOutline, contentDescription = null, tint = AkibukiColors.LightAmber, modifier = Modifier.size(22.dp))
            Column {
              Text("ছোট্ট বিরতি", fontFamily = HindSiliguri, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightInk)
              Text("নতুন স্ট্রোকের আগে ~১ সেকেন্ড বিরতি থাকবে", fontFamily = HindSiliguri, fontSize = 11.sp, color = AkibukiColors.LightSecondary)
            }
          }
        }
      }
    },
    confirmButton = {},
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.heightIn(min = 48.dp)
      ) {
        Text("বাতিল", fontFamily = HindSiliguri, color = AkibukiColors.LightSecondary)
      }
    }
  )
}

/**
 * Slim banner shown on the Draw screen while appending strokes to an existing Take.
 */
@Composable
fun AppendRecordingBanner(
  takeName: String,
  onDone: () -> Unit,
  onCancel: () -> Unit,
  modifier: Modifier = Modifier
) {
  Surface(
    color = AkibukiColors.LightAmberContainer,
    border = BorderStroke(1.dp, AkibukiColors.LightAmber.copy(alpha = 0.45f)),
    modifier = modifier
      .fillMaxWidth()
      .testTag("append_recording_banner")
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 12.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Box(
        modifier = Modifier
          .size(10.dp)
          .clip(CircleShape)
          .background(AkibukiColors.RecordRed)
      )
      Icon(
        imageVector = Icons.Default.FiberManualRecord,
        contentDescription = null,
        tint = AkibukiColors.RecordRed,
        modifier = Modifier.size(0.dp)
      )
      Text(
        text = "$takeName-এ যোগ হচ্ছে",
        fontFamily = HindSiliguri,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = AkibukiColors.LightInk,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f)
      )
      TextButton(
        onClick = onCancel,
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("append_cancel_btn")
      ) {
        Text(
          text = "বাতিল",
          fontFamily = HindSiliguri,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.RecordRed
        )
      }
      Button(
        onClick = onDone,
        colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
        shape = AkibukiRadii.Button,
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("append_done_btn")
      ) {
        Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(
          text = "সম্পন্ন",
          fontFamily = HindSiliguri,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          color = Color.White
        )
      }
    }
  }
}

/**
 * Extracted modal host for TakesSheet, AppendSafetyChoiceDialog, and AppendGapChoiceDialog
 * to keep SketchbookAppScreen bytecode comfortably under the JVM 64KB method limit.
 */
@Composable
fun TakesModalsHost(
  isTakesSheetOpen: Boolean,
  draftTitle: String,
  takes: List<RecordingTakeMeta>,
  activeAppendTakeId: String?,
  pendingAppendSafetyTarget: RecordingTakePayload?,
  pendingAppendGapTarget: RecordingTakePayload?,
  onContinueTake: (take: RecordingTakeMeta, isNewest: Boolean) -> Unit,
  onDuplicateTake: (RecordingTakeMeta) -> Unit,
  onExportTake: (RecordingTakeMeta) -> Unit,
  onRenameTake: (RecordingTakeMeta, String) -> Unit,
  onDeleteTake: (RecordingTakeMeta) -> Unit,
  onDismissTakesSheet: () -> Unit,
  onDuplicateAndAppend: (RecordingTakePayload) -> Unit,
  onAppendDirectly: (RecordingTakePayload) -> Unit,
  onDismissAppendSafety: () -> Unit,
  onSelectAppendGap: (RecordingTakePayload, Long) -> Unit,
  onDismissAppendGap: () -> Unit
) {
  if (isTakesSheetOpen) {
    TakesSheet(
      draftTitle = draftTitle,
      takes = takes,
      activeAppendTakeId = activeAppendTakeId,
      onContinueTake = onContinueTake,
      onDuplicateTake = onDuplicateTake,
      onExportTake = onExportTake,
      onRenameTake = onRenameTake,
      onDeleteTake = onDeleteTake,
      onDismiss = onDismissTakesSheet
    )
  }

  pendingAppendSafetyTarget?.let { target ->
    AppendSafetyChoiceDialog(
      takeName = target.meta.name,
      wasExported = target.meta.hasBeenExported,
      onDuplicateAndAppend = { onDuplicateAndAppend(target) },
      onAppendDirectly = { onAppendDirectly(target) },
      onDismiss = onDismissAppendSafety
    )
  }

  pendingAppendGapTarget?.let { target ->
    AppendGapChoiceDialog(
      takeName = target.meta.name,
      onSelectGap = { gapMs -> onSelectAppendGap(target, gapMs) },
      onDismiss = onDismissAppendGap
    )
  }
}
