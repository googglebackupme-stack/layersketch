package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChangeHistory
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LinearScale
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Reorganized, categorized Options & Tools Menu (Canvas & Files, Drawing Aids,
 * Add Elements, and Studio & Video) with bilingual English/Bengali labels and >=48dp touch targets.
 */
@Composable
fun ToolsMenuDialog(
  onDismiss: () -> Unit,
  onRecordClick: () -> Unit,
  onClearClick: () -> Unit,
  onAddTextClick: () -> Unit,
  onAddShapeClick: () -> Unit,
  onAddPhotoClick: () -> Unit,
  onTransformPhotoClick: () -> Unit,
  onOpenCanvasSetup: () -> Unit = {},
  onOpenLayers: () -> Unit = {},
  onSymmetryClick: () -> Unit = {},
  onStabilizerClick: () -> Unit = {},
  onGridClick: () -> Unit = {},
  onPaperTextureClick: () -> Unit = {},
  onDraftsClick: () -> Unit = {},
  onEyedropperClick: () -> Unit = {},
  isCanvasFlipped: Boolean = false,
  onToggleFlipCanvas: () -> Unit = {},
  onSelectTransformClick: () -> Unit = {}
) {
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      modifier = Modifier
        .fillMaxWidth(0.92f)
        .heightIn(max = 640.dp),
      shape = RoundedCornerShape(18.dp),
      color = Color.White,
      shadowElevation = 12.dp
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(14.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column {
            Text(
              text = "Studio Menu / টুলস ও অপশন",
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold,
              color = Color(0xFF0F172A)
            )
            Text(
              text = "Grouped by workflow for faster drawing",
              fontSize = 10.sp,
              color = Color(0xFF64748B)
            )
          }
          IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_tools_menu_button")) {
            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF64748B))
          }
        }

        // 1. Canvas & Files
        MenuCategorySection(
          title = "Canvas & Files / ক্যানভাস ও ফাইল",
          accentColor = Color(0xFF0284C7),
          containerColor = Color(0xFFF0F9FF),
          borderColor = Color(0xFFBAE6FD)
        ) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MenuActionTile(
              title = "Drafts\nড্রাফট",
              icon = Icons.Default.FolderOpen,
              accent = Color(0xFF059669),
              modifier = Modifier.weight(1f)
            ) {
              onDraftsClick()
              onDismiss()
            }
            MenuActionTile(
              title = "Canvas Size\nক্যানভাস সাইজ",
              icon = Icons.Default.Straighten,
              accent = Color(0xFF0284C7),
              modifier = Modifier.weight(1f)
            ) {
              onOpenCanvasSetup()
              onDismiss()
            }
            MenuActionTile(
              title = "Paper\nপেপার টেক্সচার",
              icon = Icons.Default.Palette,
              accent = Color(0xFFD97706),
              modifier = Modifier.weight(1f)
            ) {
              onPaperTextureClick()
              onDismiss()
            }
          }
        }

        // 2. Drawing Aids & Precision
        MenuCategorySection(
          title = "Drawing Aids / ড্রয়িং সহায়ক",
          accentColor = Color(0xFF7C3AED),
          containerColor = Color(0xFFF5F3FF),
          borderColor = Color(0xFFDDD6FE)
        ) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MenuActionTile(
              title = "Grid Guide\nগ্রিড",
              icon = Icons.Default.GridOn,
              accent = Color(0xFF7C3AED),
              modifier = Modifier.weight(1f)
            ) {
              onGridClick()
              onDismiss()
            }
            MenuActionTile(
              title = "Symmetry\nসিমেট্রি",
              icon = Icons.Default.AutoAwesome,
              accent = Color(0xFF7C3AED),
              modifier = Modifier.weight(1f)
            ) {
              onSymmetryClick()
              onDismiss()
            }
            MenuActionTile(
              title = "Stabilizer\nস্মুথ স্ট্রোক",
              icon = Icons.Default.LinearScale,
              accent = Color(0xFF0D9488),
              modifier = Modifier.weight(1f)
            ) {
              onStabilizerClick()
              onDismiss()
            }
          }
          Spacer(modifier = Modifier.height(6.dp))
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MenuActionTile(
              title = "Eyedropper\nকালার পিকার",
              icon = Icons.Default.Colorize,
              accent = Color(0xFF0EA5E9),
              modifier = Modifier.weight(1f)
            ) {
              onEyedropperClick()
              onDismiss()
            }
            MenuActionTile(
              title = "Tracing Text\nট্রেসিং ফন্ট",
              icon = Icons.Default.TextFields,
              accent = Color(0xFF6366F1),
              modifier = Modifier.weight(1f)
            ) {
              onAddTextClick()
              onDismiss()
            }
            MenuActionTile(
              title = "Clear Layer\nলেয়ার মুছুন",
              icon = Icons.Default.DeleteSweep,
              accent = Color(0xFFDC2626),
              modifier = Modifier.weight(1f)
            ) {
              onClearClick()
              onDismiss()
            }
          }
          Spacer(modifier = Modifier.height(6.dp))
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MenuActionTile(
              title = if (isCanvasFlipped) "Flip: ON\nফ্লিপ বন্ধ" else "Flip View\nমিরর ফ্লিপ",
              icon = Icons.Default.Flip,
              accent = if (isCanvasFlipped) Color(0xFF007ACC) else Color(0xFF475569),
              modifier = Modifier.weight(1f)
            ) {
              onToggleFlipCanvas()
              onDismiss()
            }
            MenuActionTile(
              title = "Select\nসিলেকশন/মুভ",
              icon = Icons.Default.Gesture,
              accent = Color(0xFF0284C7),
              modifier = Modifier.weight(1f)
            ) {
              onSelectTransformClick()
              onDismiss()
            }
            Spacer(modifier = Modifier.weight(1f))
          }
        }

        // 3. Add & Transform Elements
        MenuCategorySection(
          title = "Add & Transform / ছবি ও শেপ",
          accentColor = Color(0xFF0F766E),
          containerColor = Color(0xFFF0FDFA),
          borderColor = Color(0xFF99F6E4)
        ) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MenuActionTile(
              title = "Add Photo\nছবি যোগ",
              icon = Icons.Default.AddPhotoAlternate,
              accent = Color(0xFF0F766E),
              modifier = Modifier.weight(1f)
            ) {
              onAddPhotoClick()
              onDismiss()
            }
            MenuActionTile(
              title = "Transform\nছবি সাইজ/মুভ",
              icon = Icons.Default.OpenWith,
              accent = Color(0xFF0F766E),
              modifier = Modifier.weight(1f)
            ) {
              onTransformPhotoClick()
              onDismiss()
            }
            MenuActionTile(
              title = "Add Shape\nশেপ আর্ট",
              icon = Icons.Default.ChangeHistory,
              accent = Color(0xFF0F766E),
              modifier = Modifier.weight(1f)
            ) {
              onAddShapeClick()
              onDismiss()
            }
          }
        }

        // 4. Layers & Reels Video Studio
        MenuCategorySection(
          title = "Layers & Video / লেয়ার ও রিলস স্টুডিও",
          accentColor = Color(0xFFDC2626),
          containerColor = Color(0xFFFEF2F2),
          borderColor = Color(0xFFFECACA)
        ) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MenuActionTile(
              title = "Layers Panel\nলেয়ারসমূহ",
              icon = Icons.Default.Layers,
              accent = Color(0xFF0284C7),
              modifier = Modifier.weight(1f)
            ) {
              onOpenLayers()
              onDismiss()
            }
            MenuActionTile(
              title = "Reels Record\nটাইম-ল্যাপস",
              icon = Icons.Default.Videocam,
              accent = Color(0xFFDC2626),
              modifier = Modifier.weight(1f)
            ) {
              onRecordClick()
              onDismiss()
            }
          }
        }
      }
    }
  }
}

@Composable
private fun MenuCategorySection(
  title: String,
  accentColor: Color,
  containerColor: Color,
  borderColor: Color,
  content: @Composable () -> Unit
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(containerColor)
      .border(1.dp, borderColor, RoundedCornerShape(12.dp))
      .padding(10.dp)
  ) {
    Text(
      text = title,
      fontSize = 10.5.sp,
      fontWeight = FontWeight.Bold,
      color = accentColor,
      modifier = Modifier.padding(bottom = 8.dp)
    )
    content()
  }
}

@Composable
private fun MenuActionTile(
  title: String,
  icon: ImageVector,
  accent: Color,
  modifier: Modifier = Modifier,
  onClick: () -> Unit
) {
  Column(
    modifier = modifier
      .heightIn(min = 72.dp)
      .clip(RoundedCornerShape(10.dp))
      .background(Color.White)
      .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 4.dp, vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center
  ) {
    Box(
      modifier = Modifier
        .size(30.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(accent.copy(alpha = 0.12f)),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = icon,
        contentDescription = title,
        tint = accent,
        modifier = Modifier.size(18.dp)
      )
    }
    Spacer(modifier = Modifier.height(5.dp))
    Text(
      text = title,
      fontSize = 8.8.sp,
      fontWeight = FontWeight.SemiBold,
      color = Color(0xFF1E293B),
      textAlign = TextAlign.Center,
      lineHeight = 11.sp,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis
    )
  }
}
