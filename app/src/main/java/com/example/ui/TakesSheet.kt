package com.example.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.RecordingTakeMeta
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Single-screen recording history sheet ("রেকর্ডিং" / Takes) listing a draft's saved takes
 * newest-first with Continue/Append, Export, Duplicate, Rename, and Delete actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TakesSheet(
  draftTitle: String,
  takes: List<RecordingTakeMeta>,
  activeAppendTakeId: String?,
  onContinueTake: (take: RecordingTakeMeta, isNewest: Boolean) -> Unit,
  onDuplicateTake: (RecordingTakeMeta) -> Unit,
  onExportTake: (RecordingTakeMeta) -> Unit,
  onRenameTake: (RecordingTakeMeta, String) -> Unit,
  onDeleteTake: (RecordingTakeMeta) -> Unit,
  onDismiss: () -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var renameTarget by remember { mutableStateOf<RecordingTakeMeta?>(null) }
  var renameInput by remember { mutableStateOf("") }
  var deleteTarget by remember { mutableStateOf<RecordingTakeMeta?>(null) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = AkibukiColors.LightBackground,
    shape = AkibukiRadii.SheetTop,
    dragHandle = {
      Box(
        modifier = Modifier
          .padding(top = 10.dp, bottom = 4.dp)
          .width(40.dp)
          .height(4.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(AkibukiColors.LightBorder)
      )
    }
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(bottom = 16.dp)
    ) {
      // Compact Header
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 16.dp, end = 6.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "রেকর্ডিং (${toBanglaDigits(takes.size)})",
            fontFamily = HindSiliguri,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightInk
          )
          Text(
            text = draftTitle,
            fontFamily = HindSiliguri,
            fontSize = 12.sp,
            color = AkibukiColors.LightSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.testTag("takes_sheet_close_btn")
        ) {
          Icon(
            imageVector = Icons.Default.Close,
            contentDescription = "বন্ধ করুন",
            tint = AkibukiColors.LightInk
          )
        }
      }

      HorizontalDivider(color = AkibukiColors.LightBorder)

      if (takes.isEmpty()) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 34.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Icon(
            imageVector = Icons.Default.VideoLibrary,
            contentDescription = null,
            tint = AkibukiColors.LightPrimary,
            modifier = Modifier.size(36.dp)
          )
          Text(
            text = "এখনো কোনো টেক সেভ হয়নি — রেকর্ড করলেই এখানে জমা হবে।",
            fontFamily = HindSiliguri,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = AkibukiColors.LightInk,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
          )
          OutlinedButton(
            onClick = onDismiss,
            shape = AkibukiRadii.Button,
            border = BorderStroke(1.dp, AkibukiColors.LightPrimary),
            modifier = Modifier.heightIn(min = 48.dp).testTag("takes_empty_back_btn")
          ) {
            Text(
              text = "আঁকায় ফিরুন",
              fontFamily = HindSiliguri,
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightPrimary
            )
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 520.dp),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          itemsIndexed(takes, key = { _, item -> item.id }) { index, take ->
            val isNewest = index == 0
            val isBeingAppended = take.id == activeAppendTakeId
            TakeItemCard(
              take = take,
              isNewest = isNewest,
              isBeingAppended = isBeingAppended,
              onContinue = { onContinueTake(take, isNewest) },
              onDuplicate = { onDuplicateTake(take) },
              onExport = { onExportTake(take) },
              onRename = {
                renameInput = take.name
                renameTarget = take
              },
              onDelete = { deleteTarget = take }
            )
          }
        }
      }
    }
  }

  renameTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      containerColor = AkibukiColors.LightSurface,
      shape = AkibukiRadii.Card,
      title = {
        Text(
          text = "টেকের নাম পরিবর্তন",
          fontFamily = HindSiliguri,
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk
        )
      },
      text = {
        OutlinedTextField(
          value = renameInput,
          onValueChange = { renameInput = it },
          singleLine = true,
          label = { Text("নতুন নাম", fontFamily = HindSiliguri, fontSize = 12.sp) },
          modifier = Modifier.fillMaxWidth()
        )
      },
      confirmButton = {
        Button(
          onClick = {
            if (renameInput.isNotBlank()) {
              onRenameTake(target, renameInput.trim())
            }
            renameTarget = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
          shape = AkibukiRadii.Button,
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("সংরক্ষণ করুন", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { renameTarget = null },
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("বাতিল", fontFamily = HindSiliguri, color = AkibukiColors.LightSecondary)
        }
      }
    )
  }

  deleteTarget?.let { target ->
    val isLockedForAppend = target.id == activeAppendTakeId
    AlertDialog(
      onDismissRequest = { deleteTarget = null },
      containerColor = AkibukiColors.LightSurface,
      shape = AkibukiRadii.Card,
      title = {
        Text(
          text = if (isLockedForAppend) "এখন মুছে ফেলা যাবে না" else "টেক মুছে ফেলবেন?",
          fontFamily = HindSiliguri,
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk
        )
      },
      text = {
        Text(
          text = if (isLockedForAppend) {
            "“${target.name}”-এ এখন নতুন স্ট্রোক যোগ করা হচ্ছে। আগে যোগ করা শেষ বা বাতিল করুন।"
          } else {
            "“${target.name}” স্থায়ীভাবে মুছে যাবে। অন্য টেক বা মূল ড্রাফট অক্ষত থাকবে।"
          },
          fontFamily = HindSiliguri,
          fontSize = 13.sp,
          color = AkibukiColors.LightSecondary
        )
      },
      confirmButton = {
        if (isLockedForAppend) {
          Button(
            onClick = { deleteTarget = null },
            colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
            shape = AkibukiRadii.Button,
            modifier = Modifier.heightIn(min = 48.dp)
          ) {
            Text("ঠিক আছে", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold)
          }
        } else {
          Button(
            onClick = {
              onDeleteTake(target)
              deleteTarget = null
            },
            colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.RecordRed),
            shape = AkibukiRadii.Button,
            modifier = Modifier.heightIn(min = 48.dp)
          ) {
            Text("মুছে ফেলুন", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold)
          }
        }
      },
      dismissButton = {
        if (!isLockedForAppend) {
          TextButton(
            onClick = { deleteTarget = null },
            modifier = Modifier.heightIn(min = 48.dp)
          ) {
            Text("বাতিল", fontFamily = HindSiliguri, color = AkibukiColors.LightSecondary)
          }
        }
      }
    )
  }
}

@Composable
private fun TakeItemCard(
  take: RecordingTakeMeta,
  isNewest: Boolean,
  isBeingAppended: Boolean,
  onContinue: () -> Unit,
  onDuplicate: () -> Unit,
  onExport: () -> Unit,
  onRename: () -> Unit,
  onDelete: () -> Unit
) {
  val thumbBitmap = remember(take.thumbnailPath, take.updatedAtMs) {
    take.thumbnailPath?.let { path ->
      try {
        val f = File(path)
        if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
      } catch (_: Exception) {
        null
      }
    }
  }
  val dateLabel = remember(take.createdAtMs) {
    try {
      SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(Date(take.createdAtMs))
    } catch (_: Exception) {
      ""
    }
  }
  val durationSec = (take.durationMs / 1000L).coerceAtLeast(if (take.strokeCount > 0) 1L else 0L)
  val borderColor = when {
    take.isCorrupt -> AkibukiColors.RecordRed.copy(alpha = 0.45f)
    isBeingAppended -> AkibukiColors.LightAmber
    isNewest -> AkibukiColors.LightPrimary.copy(alpha = 0.45f)
    else -> AkibukiColors.LightBorder
  }

  Surface(
    shape = AkibukiRadii.Card,
    color = AkibukiColors.LightSurface,
    border = BorderStroke(if (isBeingAppended || isNewest) 1.5.dp else 1.dp, borderColor),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("take_card_${take.id}")
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        // Thumbnail
        Box(
          modifier = Modifier
            .size(width = 56.dp, height = 72.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(AkibukiColors.LightSurfaceSoft)
            .border(1.dp, AkibukiColors.LightBorder, RoundedCornerShape(10.dp)),
          contentAlignment = Alignment.Center
        ) {
          if (take.isCorrupt) {
            Icon(
              imageVector = Icons.Default.ErrorOutline,
              contentDescription = "টেক পড়া যায়নি",
              tint = AkibukiColors.RecordRed,
              modifier = Modifier.size(22.dp)
            )
          } else if (thumbBitmap != null) {
            Image(
              bitmap = thumbBitmap,
              contentDescription = take.name,
              contentScale = ContentScale.Crop,
              modifier = Modifier.matchParentSize()
            )
          } else {
            Icon(
              imageVector = Icons.Default.PlayArrow,
              contentDescription = null,
              tint = AkibukiColors.LightSecondary,
              modifier = Modifier.size(22.dp)
            )
          }
        }

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Text(
              text = take.name,
              fontFamily = HindSiliguri,
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightInk,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false)
            )
            if (isBeingAppended) {
              TakeBadge(text = "যোগ হচ্ছে", bg = AkibukiColors.LightAmberContainer, fg = AkibukiColors.LightAmber)
            } else if (take.hasBeenExported) {
              TakeBadge(text = "এক্সপোর্টেড", bg = AkibukiColors.LightPrimaryContainer, fg = AkibukiColors.LightPrimary)
            } else if (isNewest && !take.isCorrupt) {
              TakeBadge(text = "সর্বশেষ", bg = AkibukiColors.LightSurfaceSoft, fg = AkibukiColors.LightInk)
            }
          }

          if (take.isCorrupt) {
            Text(
              text = "এই টেকটি পড়া যায়নি — চাইলে মুছে ফেলতে পারেন।",
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              color = AkibukiColors.RecordRed
            )
          } else {
            Text(
              text = "${toBanglaDigits(durationSec.toInt())} সেকেন্ড • ${toBanglaDigits(take.strokeCount)} স্ট্রোক",
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              fontWeight = FontWeight.SemiBold,
              color = AkibukiColors.LightSecondary
            )
            if (dateLabel.isNotBlank()) {
              Text(
                text = dateLabel,
                fontFamily = HindSiliguri,
                fontSize = 11.sp,
                color = AkibukiColors.LightSecondary
              )
            }
          }
        }
      }

      if (take.isCorrupt) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End
        ) {
          OutlinedButton(
            onClick = onDelete,
            border = BorderStroke(1.dp, AkibukiColors.RecordRed.copy(alpha = 0.45f)),
            shape = AkibukiRadii.Button,
            modifier = Modifier.heightIn(min = 48.dp)
          ) {
            Icon(Icons.Default.Delete, contentDescription = null, tint = AkibukiColors.RecordRed, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("মুছে ফেলুন", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.RecordRed)
          }
        }
      } else {
        // Primary Action: Continue / Append
        Button(
          onClick = onContinue,
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
          shape = AkibukiRadii.Button,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("take_continue_btn")
        ) {
          Icon(Icons.Default.FiberManualRecord, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
          Spacer(Modifier.width(6.dp))
          Text(
            text = "এই রেকর্ডে আরও আঁকুন",
            fontFamily = HindSiliguri,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
          )
        }

        // Secondary Row: Video Export, Duplicate, Rename, Delete
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          OutlinedButton(
            onClick = onExport,
            border = BorderStroke(1.dp, AkibukiColors.LightPrimary.copy(alpha = 0.45f)),
            shape = AkibukiRadii.Button,
            contentPadding = PaddingValues(horizontal = 10.dp),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("take_export_btn")
          ) {
            Icon(Icons.Default.MovieCreation, contentDescription = null, tint = AkibukiColors.LightPrimary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("ভিডিও বানান", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightPrimary, maxLines = 1)
          }

          OutlinedButton(
            onClick = onDuplicate,
            border = BorderStroke(1.dp, AkibukiColors.LightBorder),
            shape = AkibukiRadii.Button,
            contentPadding = PaddingValues(horizontal = 10.dp),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("take_duplicate_btn")
          ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, tint = AkibukiColors.LightInk, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text("কপি করুন", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AkibukiColors.LightInk, maxLines = 1)
          }

          IconButton(
            onClick = onRename,
            modifier = Modifier.testTag("take_rename_btn")
          ) {
            Icon(Icons.Default.Edit, contentDescription = "নাম পরিবর্তন", tint = AkibukiColors.LightInk, modifier = Modifier.size(18.dp))
          }

          IconButton(
            onClick = onDelete,
            modifier = Modifier.testTag("take_delete_btn")
          ) {
            Icon(Icons.Default.Delete, contentDescription = "মুছে ফেলুন", tint = AkibukiColors.RecordRed, modifier = Modifier.size(18.dp))
          }
        }
      }
    }
  }
}

@Composable
private fun TakeBadge(text: String, bg: Color, fg: Color) {
  Box(
    modifier = Modifier
      .clip(RoundedCornerShape(6.dp))
      .background(bg)
      .padding(horizontal = 6.dp, vertical = 2.dp)
  ) {
    Text(
      text = text,
      fontFamily = HindSiliguri,
      fontSize = 11.sp,
      fontWeight = FontWeight.Bold,
      color = fg,
      maxLines = 1
    )
  }
}
