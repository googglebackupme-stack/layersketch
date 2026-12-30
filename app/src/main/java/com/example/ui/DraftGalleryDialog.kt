package com.example.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DraftEntity
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri
import java.io.File

/**
 * Light "আঁকিবুঁকি" Draft Gallery bottom sheet matching Concept C cards.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DraftGalleryDialog(
  drafts: List<DraftEntity>,
  currentDraftId: String,
  lastAutoSaveLabel: String,
  onSaveNow: () -> Unit,
  onNewCanvas: () -> Unit,
  onOpenDraft: (DraftEntity) -> Unit,
  onRenameDraft: (DraftEntity, String) -> Unit,
  onDuplicateDraft: (DraftEntity) -> Unit,
  onDeleteDraft: (DraftEntity) -> Unit,
  onDismiss: () -> Unit,
  onExportDraft: (DraftEntity) -> Unit = {}
) {
  var renameTarget by remember { mutableStateOf<DraftEntity?>(null) }
  var renameText by remember { mutableStateOf("") }
  var deleteTarget by remember { mutableStateOf<DraftEntity?>(null) }
  var isSelectionMode by remember { mutableStateOf(false) }
  var selectedIds by remember { mutableStateOf(setOf<String>()) }
  var showBatchDialog by remember { mutableStateOf(false) }
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    shape = AkibukiRadii.SheetTop,
    containerColor = AkibukiColors.LightBackground,
    contentColor = AkibukiColors.LightInk
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 16.dp)
        .padding(bottom = 16.dp)
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.weight(1f)
        ) {
          Box(
            modifier = Modifier
              .size(44.dp)
              .clip(AkibukiRadii.Chip)
              .background(AkibukiColors.LightPrimaryContainer),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              Icons.Default.FolderOpen,
              contentDescription = "খসড়া গ্যালারি",
              tint = AkibukiColors.LightPrimary,
              modifier = Modifier.size(22.dp)
            )
          }
          Column {
            Text(
              text = "খসড়া গ্যালারি",
              fontFamily = HindSiliguri,
              fontSize = 17.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightInk
            )
            Text(
              text = if (lastAutoSaveLabel.isNotBlank()) "অটো-সংরক্ষিত • $lastAutoSaveLabel" else "ফোনেই নিরাপদে সংরক্ষিত",
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              color = AkibukiColors.LightPrimary,
              fontWeight = FontWeight.Medium
            )
          }
        }
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.testTag("close_draft_gallery_button")
        ) {
          Icon(
            Icons.Default.Close,
            contentDescription = "বন্ধ করুন",
            tint = AkibukiColors.LightSecondary
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      // Quick Actions: Save Now + New Canvas (or Batch Multi-Select Bar)
      if (isSelectionMode) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          OutlinedButton(
            onClick = {
              selectedIds = if (selectedIds.size == drafts.size) emptySet() else drafts.map { it.id }.toSet()
            },
            shape = AkibukiRadii.Button,
            modifier = Modifier.heightIn(min = 48.dp).testTag("draft_select_all_btn")
          ) {
            Icon(Icons.Default.SelectAll, contentDescription = null, modifier = Modifier.size(18.dp), tint = AkibukiColors.LightPrimary)
            Spacer(Modifier.width(4.dp))
            Text(
              if (selectedIds.size == drafts.size) "বাদ দিন" else "সব (${toBanglaDigits(drafts.size)})",
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightPrimary
            )
          }
          Button(
            onClick = { if (selectedIds.isNotEmpty()) showBatchDialog = true },
            enabled = selectedIds.isNotEmpty(),
            shape = AkibukiRadii.Button,
            colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("draft_batch_export_btn")
          ) {
            Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
              "একসঙ্গে রপ্তানি (${toBanglaDigits(selectedIds.size)})",
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold
            )
          }
          IconButton(
            onClick = {
              isSelectionMode = false
              selectedIds = emptySet()
            }
          ) {
            Icon(Icons.Default.Close, contentDescription = "বাছাই বন্ধ করুন", tint = AkibukiColors.LightSecondary)
          }
        }
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Button(
            onClick = onSaveNow,
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("draft_save_now_button"),
            shape = AkibukiRadii.Button,
            colors = ButtonDefaults.buttonColors(
              containerColor = AkibukiColors.LightPrimary,
              contentColor = Color.White
            )
          ) {
            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              "সংরক্ষণ করুন",
              fontFamily = HindSiliguri,
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold
            )
          }
          OutlinedButton(
            onClick = {
              onNewCanvas()
              onDismiss()
            },
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("draft_new_canvas_button"),
            shape = AkibukiRadii.Button,
            colors = ButtonDefaults.outlinedButtonColors(
              containerColor = AkibukiColors.LightSurface,
              contentColor = AkibukiColors.LightInk
            ),
            border = androidx.compose.foundation.BorderStroke(1.dp, AkibukiColors.LightBorder)
          ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              "নতুন ক্যানভাস",
              fontFamily = HindSiliguri,
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold
            )
          }
        }
        if (drafts.isNotEmpty()) {
          Spacer(modifier = Modifier.height(6.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "একাধিক বাছাই করতে কার্ড দীর্ঘ চেপে ধরুন",
              fontFamily = HindSiliguri,
              fontSize = 11.sp,
              color = AkibukiColors.LightSecondary
            )
            androidx.compose.material3.TextButton(
              onClick = {
                isSelectionMode = true
                selectedIds = setOf(drafts.first().id)
              },
              modifier = Modifier.testTag("draft_enter_batch_mode_btn")
            ) {
              Text("একসঙ্গে রপ্তানি", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightPrimary)
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      if (drafts.isEmpty()) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .clip(AkibukiRadii.Card)
            .background(AkibukiColors.LightSurface)
            .border(1.dp, AkibukiColors.LightBorder, AkibukiRadii.Card)
            .padding(horizontal = 20.dp, vertical = 26.dp),
          contentAlignment = Alignment.Center
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Box(
              modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(AkibukiColors.LightAmberContainer),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                Icons.Default.Palette,
                contentDescription = null,
                tint = AkibukiColors.LightAmber,
                modifier = Modifier.size(24.dp)
              )
            }
            Text(
              "এখনো কোনো খসড়া জমা নেই — আঁকলেই অটো-সংরক্ষিত হবে।",
              fontFamily = HindSiliguri,
              fontSize = 14.sp,
              fontWeight = FontWeight.SemiBold,
              color = AkibukiColors.LightInk,
              textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            OutlinedButton(
              onClick = {
                onNewCanvas()
                onDismiss()
              },
              shape = AkibukiRadii.Button,
              border = androidx.compose.foundation.BorderStroke(1.dp, AkibukiColors.LightPrimary),
              modifier = Modifier.heightIn(min = 48.dp).testTag("draft_empty_new_canvas_btn")
            ) {
              Text(
                "নতুন আঁকা শুরু করুন",
                fontFamily = HindSiliguri,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = AkibukiColors.LightPrimary
              )
            }
          }
        }
      } else {
        LazyVerticalGrid(
          columns = GridCells.Fixed(2),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 180.dp, max = 440.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          contentPadding = PaddingValues(bottom = 8.dp)
        ) {
          items(drafts, key = { it.id }) { draft ->
            val isCurrent = draft.id == currentDraftId
            val thumbBitmap = remember(draft.id, draft.updatedAtMs, draft.thumbnailPath) {
              val path = draft.thumbnailPath
              if (!path.isNullOrBlank()) {
                val f = File(path)
                if (f.exists()) {
                  try { BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() } catch (_: Exception) { null }
                } else null
              } else null
            }

            val isChecked = draft.id in selectedIds
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .clip(AkibukiRadii.Card)
                .background(
                  when {
                    isSelectionMode && isChecked -> AkibukiColors.LightPrimaryContainer
                    isCurrent -> AkibukiColors.LightPrimaryContainer
                    else -> AkibukiColors.LightSurface
                  }
                )
                .border(
                  width = if ((isSelectionMode && isChecked) || isCurrent) 2.dp else 1.dp,
                  color = if ((isSelectionMode && isChecked) || isCurrent) AkibukiColors.LightPrimary else AkibukiColors.LightBorder,
                  shape = AkibukiRadii.Card
                )
                .combinedClickable(
                  onClick = {
                    if (isSelectionMode) {
                      selectedIds = if (isChecked) selectedIds - draft.id else selectedIds + draft.id
                    } else {
                      onOpenDraft(draft)
                      onDismiss()
                    }
                  },
                  onLongClick = {
                    if (!isSelectionMode) {
                      isSelectionMode = true
                      selectedIds = setOf(draft.id)
                    } else {
                      selectedIds = if (isChecked) selectedIds - draft.id else selectedIds + draft.id
                    }
                  }
                )
                .testTag("draft_card_${draft.id}")
            ) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .aspectRatio(0.95f)
                  .background(AkibukiColors.LightSurfaceSoft)
              ) {
                if (thumbBitmap != null) {
                  Image(
                    bitmap = thumbBitmap,
                    contentDescription = draft.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                  )
                } else {
                  Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                      Icons.Default.Palette,
                      contentDescription = null,
                      tint = AkibukiColors.LightSecondary,
                      modifier = Modifier.size(28.dp)
                    )
                  }
                }
                if (isSelectionMode) {
                  Box(
                    modifier = Modifier
                      .align(Alignment.TopEnd)
                      .padding(8.dp)
                      .size(26.dp)
                      .clip(CircleShape)
                      .background(if (isChecked) Color.White else AkibukiColors.LightInk.copy(alpha = 0.4f)),
                    contentAlignment = Alignment.Center
                  ) {
                    Icon(
                      imageVector = if (isChecked) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                      contentDescription = if (isChecked) "নির্বাচিত" else "অনির্বাচিত",
                      tint = if (isChecked) AkibukiColors.LightPrimary else Color.White,
                      modifier = Modifier.size(22.dp)
                    )
                  }
                }
                if (isCurrent) {
                  Box(
                    modifier = Modifier
                      .align(Alignment.TopStart)
                      .padding(8.dp)
                      .clip(RoundedCornerShape(8.dp))
                      .background(AkibukiColors.LightPrimary)
                      .padding(horizontal = 8.dp, vertical = 3.dp)
                  ) {
                    Text(
                      "চালু আছে",
                      fontFamily = HindSiliguri,
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Bold,
                      color = Color.White
                    )
                  }
                }
              }

              Column(
                modifier = Modifier
                  .padding(horizontal = 10.dp)
                  .padding(top = 8.dp, bottom = 2.dp)
              ) {
                Text(
                  text = draft.title,
                  fontFamily = HindSiliguri,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.Bold,
                  color = AkibukiColors.LightInk,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Text(
                  text = "${toBanglaDigits(draft.layerCount)} লেয়ার • ${toBanglaDigits(draft.strokeCount)} স্ট্রোক • ${formatRelativeTimeBangla(draft.updatedAtMs)}",
                  fontFamily = HindSiliguri,
                  fontSize = 11.sp,
                  color = AkibukiColors.LightSecondary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
              ) {
                IconButton(
                  onClick = { onExportDraft(draft) },
                  modifier = Modifier.testTag("draft_export_btn_${draft.id}")
                ) {
                  Icon(
                    Icons.Default.FileDownload,
                    contentDescription = "রপ্তানি করুন",
                    tint = AkibukiColors.LightPrimary,
                    modifier = Modifier.size(18.dp)
                  )
                }
                IconButton(
                  onClick = {
                    renameTarget = draft
                    renameText = draft.title
                  }
                ) {
                  Icon(
                    Icons.Default.Edit,
                    contentDescription = "নাম বদলান",
                    tint = AkibukiColors.LightInk,
                    modifier = Modifier.size(18.dp)
                  )
                }
                IconButton(onClick = { onDuplicateDraft(draft) }) {
                  Icon(
                    Icons.Default.ContentCopy,
                    contentDescription = "কপি করুন",
                    tint = AkibukiColors.LightAmber,
                    modifier = Modifier.size(18.dp)
                  )
                }
                IconButton(onClick = { deleteTarget = draft }) {
                  Icon(
                    Icons.Default.Delete,
                    contentDescription = "মুছুন",
                    tint = AkibukiColors.RecordRed,
                    modifier = Modifier.size(18.dp)
                  )
                }
              }
            }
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
          "খসড়ার নাম বদলান",
          fontFamily = HindSiliguri,
          fontWeight = FontWeight.Bold,
          fontSize = 17.sp,
          color = AkibukiColors.LightInk
        )
      },
      text = {
        OutlinedTextField(
          value = renameText,
          onValueChange = { renameText = it },
          singleLine = true,
          label = { Text("শিরোনাম", fontFamily = HindSiliguri, fontSize = 12.sp) },
          modifier = Modifier.fillMaxWidth(),
          shape = AkibukiRadii.Chip,
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = AkibukiColors.LightPrimary,
            focusedLabelColor = AkibukiColors.LightPrimary,
            cursorColor = AkibukiColors.LightPrimary
          )
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onRenameDraft(target, renameText)
            renameTarget = null
          },
          shape = AkibukiRadii.Button,
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("সংরক্ষণ", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
      },
      dismissButton = {
        OutlinedButton(
          onClick = { renameTarget = null },
          shape = AkibukiRadii.Button,
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("বাতিল", fontFamily = HindSiliguri, fontSize = 13.sp, color = AkibukiColors.LightSecondary)
        }
      }
    )
  }

  deleteTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { deleteTarget = null },
      containerColor = AkibukiColors.LightSurface,
      shape = AkibukiRadii.Card,
      title = {
        Text(
          "খসড়া মুছবেন?",
          fontFamily = HindSiliguri,
          fontWeight = FontWeight.Bold,
          fontSize = 17.sp,
          color = AkibukiColors.LightInk
        )
      },
      text = {
        Text(
          "'${target.title}' স্থায়ীভাবে মুছে যাবে। আপনি কি নিশ্চিত?",
          fontFamily = HindSiliguri,
          fontSize = 14.sp,
          color = AkibukiColors.LightSecondary
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteDraft(target)
            deleteTarget = null
          },
          shape = AkibukiRadii.Button,
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.RecordRed),
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("মুছুন", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
      },
      dismissButton = {
        OutlinedButton(
          onClick = { deleteTarget = null },
          shape = AkibukiRadii.Button,
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("বাতিল", fontFamily = HindSiliguri, fontSize = 13.sp, color = AkibukiColors.LightSecondary)
        }
      }
    )
  }

  if (showBatchDialog) {
    BatchExportDialog(
      selectedDrafts = drafts.filter { it.id in selectedIds },
      onDismiss = {
        showBatchDialog = false
        isSelectionMode = false
        selectedIds = emptySet()
      }
    )
  }
}

private fun formatRelativeTimeBangla(timestampMs: Long): String {
  val diffSec = ((System.currentTimeMillis() - timestampMs) / 1000L).coerceAtLeast(0L)
  return when {
    diffSec < 60L -> "এইমাত্র"
    diffSec < 3600L -> "${toBanglaDigits((diffSec / 60L).toInt())} মি. আগে"
    diffSec < 86400L -> "${toBanglaDigits((diffSec / 3600L).toInt())} ঘণ্টা আগে"
    else -> "${toBanglaDigits((diffSec / 86400L).toInt())} দিন আগে"
  }
}
