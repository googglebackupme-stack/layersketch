package com.example.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.DraftEntity
import java.io.File

/**
 * Local offline Draft Gallery modal (English + Bengali bilingual style)
 * displaying auto-saved sketches with thumbnails, Open, Rename, Duplicate, Delete, and New Canvas.
 */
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
  onDismiss: () -> Unit
) {
  var renameTarget by remember { mutableStateOf<DraftEntity?>(null) }
  var renameText by remember { mutableStateOf("") }
  var deleteTarget by remember { mutableStateOf<DraftEntity?>(null) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      modifier = Modifier
        .fillMaxWidth(0.94f)
        .heightIn(max = 640.dp),
      shape = RoundedCornerShape(18.dp),
      color = Color.White,
      shadowElevation = 12.dp
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
          ) {
            Box(
              modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFFE0F2FE)),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                Icons.Default.FolderOpen,
                contentDescription = "Drafts",
                tint = Color(0xFF0284C7),
                modifier = Modifier.size(22.dp)
              )
            }
            Column {
              Text(
                text = "Drafts / ড্রাফট গ্যালারি",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0F172A)
              )
              Text(
                text = if (lastAutoSaveLabel.isNotBlank()) "Auto-saved • $lastAutoSaveLabel" else "Offline local storage",
                fontSize = 10.5.sp,
                color = Color(0xFF059669),
                fontWeight = FontWeight.Medium
              )
            }
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("close_draft_gallery_button")
          ) {
            Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন / Close", tint = Color(0xFF64748B))
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Quick Actions: Save Now + New Canvas
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Button(
            onClick = onSaveNow,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("draft_save_now_button"),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7))
          ) {
            Icon(Icons.Default.Save, contentDescription = "Save Draft", modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("সেভ করুন / Save", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
          }
          OutlinedButton(
            onClick = {
              onNewCanvas()
              onDismiss()
            },
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("draft_new_canvas_button"),
            shape = RoundedCornerShape(10.dp)
          ) {
            Icon(Icons.Default.Add, contentDescription = "New Canvas", modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("নতুন / New", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (drafts.isEmpty()) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(200.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(Color(0xFFF8FAFC))
              .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text("🎨", fontSize = 28.sp)
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                "No saved drafts yet",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF334155)
              )
              Text(
                "আঁকা শুরু করলেই এখানে অটো-সেভ হবে",
                fontSize = 11.sp,
                color = Color(0xFF64748B)
              )
            }
          }
        } else {
          LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 440.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 6.dp)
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

              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .background(if (isCurrent) Color(0xFFF0F9FF) else Color(0xFFF8FAFC))
                  .border(
                    width = if (isCurrent) 2.dp else 1.dp,
                    color = if (isCurrent) Color(0xFF0284C7) else Color(0xFFE2E8F0),
                    shape = RoundedCornerShape(12.dp)
                  )
                  .clickable {
                    onOpenDraft(draft)
                    onDismiss()
                  }
                  .testTag("draft_card_${draft.id}")
              ) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.85f)
                    .background(Color(0xFFE2E8F0))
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
                      Text("🖼️", fontSize = 24.sp)
                    }
                  }
                  if (isCurrent) {
                    Box(
                      modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF0284C7))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                      Text(
                        "Active / চালু",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                      )
                    }
                  }
                }

                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                  Text(
                    text = draft.title,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Text(
                    text = "${draft.layerCount}L • ${draft.strokeCount} strokes • ${formatRelativeTime(draft.updatedAtMs)}",
                    fontSize = 9.sp,
                    color = Color(0xFF64748B),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    IconButton(
                      onClick = {
                        renameTarget = draft
                        renameText = draft.title
                      }
                    ) {
                      Icon(
                        Icons.Default.Edit,
                        contentDescription = "Rename",
                        tint = Color(0xFF475569),
                        modifier = Modifier.size(16.dp)
                      )
                    }
                    IconButton(
                      onClick = { onDuplicateDraft(draft) }
                    ) {
                      Icon(
                        Icons.Default.ContentCopy,
                        contentDescription = "Duplicate",
                        tint = Color(0xFF0284C7),
                        modifier = Modifier.size(16.dp)
                      )
                    }
                    IconButton(
                      onClick = { deleteTarget = draft }
                    ) {
                      Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete",
                        tint = Color(0xFFDC2626),
                        modifier = Modifier.size(16.dp)
                      )
                    }
                  }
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
      title = { Text("Rename Draft / নাম পরিবর্তন", fontWeight = FontWeight.Bold, fontSize = 15.sp) },
      text = {
        OutlinedTextField(
          value = renameText,
          onValueChange = { renameText = it },
          singleLine = true,
          label = { Text("Title / শিরোনাম") },
          modifier = Modifier.fillMaxWidth()
        )
      },
      confirmButton = {
        Button(onClick = {
          onRenameDraft(target, renameText)
          renameTarget = null
        }) {
          Text("Save / সেভ")
        }
      },
      dismissButton = {
        OutlinedButton(onClick = { renameTarget = null }) {
          Text("Cancel / বাতিল")
        }
      }
    )
  }

  deleteTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { deleteTarget = null },
      title = { Text("Delete Draft? / ড্রাফট মুছবেন?", fontWeight = FontWeight.Bold, fontSize = 15.sp) },
      text = { Text("'${target.title}' স্থায়ীভাবে মুছে যাবে। আপনি কি নিশ্চিত?") },
      confirmButton = {
        Button(
          onClick = {
            onDeleteDraft(target)
            deleteTarget = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
        ) {
          Text("Delete / মুছুন")
        }
      },
      dismissButton = {
        OutlinedButton(onClick = { deleteTarget = null }) {
          Text("Cancel / বাতিল")
        }
      }
    )
  }
}

private fun formatRelativeTime(timestampMs: Long): String {
  val diffSec = ((System.currentTimeMillis() - timestampMs) / 1000L).coerceAtLeast(0L)
  return when {
    diffSec < 60L -> "just now"
    diffSec < 3600L -> "${diffSec / 60L}m ago"
    diffSec < 86400L -> "${diffSec / 3600L}h ago"
    else -> "${diffSec / 86400L}d ago"
  }
}
