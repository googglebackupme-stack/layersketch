package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SelectionModeTopPill(
  selectionMode: SelectionMode,
  selectedCount: Int,
  onSelectMode: (SelectionMode) -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier
) {
  Row(
    modifier = modifier
      .shadow(6.dp, RoundedCornerShape(24.dp))
      .clip(RoundedCornerShape(24.dp))
      .background(Color(0xF00F172A))
      .border(1.dp, Color(0xFF38BDF8), RoundedCornerShape(24.dp))
      .padding(horizontal = 8.dp, vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp)
  ) {
    ModeChip(
      label = "ল্যাসো",
      icon = Icons.Default.Gesture,
      selected = selectionMode == SelectionMode.LASSO,
      onClick = { onSelectMode(SelectionMode.LASSO) }
    )
    ModeChip(
      label = "বক্স",
      icon = Icons.Default.CropSquare,
      selected = selectionMode == SelectionMode.RECTANGLE,
      onClick = { onSelectMode(SelectionMode.RECTANGLE) }
    )
    if (selectedCount > 0) {
      Text(
        text = "${selectedCount}টি",
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        color = Color(0xFF7DD3FC),
        modifier = Modifier.padding(horizontal = 4.dp)
      )
    }
    Box(
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(16.dp))
        .clickable(onClick = onClose)
        .padding(8.dp),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        Icons.Default.Close,
        contentDescription = "সিলেকশন বন্ধ করুন",
        tint = Color(0xFFE2E8F0),
        modifier = Modifier.size(16.dp)
      )
    }
  }
}

@Composable
private fun ModeChip(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  onClick: () -> Unit
) {
  Row(
    modifier = Modifier
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(16.dp))
      .background(if (selected) Color(0xFF0284C7) else Color.Transparent)
      .clickable(onClick = onClick)
      .padding(horizontal = 10.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp)
  ) {
    Icon(
      icon,
      contentDescription = label,
      tint = if (selected) Color.White else Color(0xFFCBD5E1),
      modifier = Modifier.size(15.dp)
    )
    Text(
      text = label,
      fontSize = 10.5.sp,
      fontWeight = FontWeight.Bold,
      color = if (selected) Color.White else Color(0xFFE2E8F0)
    )
  }
}

@Composable
fun SelectionTransformBottomBar(
  onFlipH: () -> Unit,
  onFlipV: () -> Unit,
  onDuplicate: () -> Unit,
  onDelete: () -> Unit,
  onCancel: () -> Unit,
  onApply: () -> Unit,
  modifier: Modifier = Modifier
) {
  Row(
    modifier = modifier
      .shadow(8.dp, RoundedCornerShape(16.dp))
      .clip(RoundedCornerShape(16.dp))
      .background(Color(0xF50F172A))
      .border(1.dp, Color(0xFF334155), RoundedCornerShape(16.dp))
      .horizontalScroll(rememberScrollState())
      .padding(horizontal = 6.dp, vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp)
  ) {
    ActionBtn("ফ্লিপ H", Icons.Default.Flip, Color(0xFF334155), onFlipH)
    ActionBtn("ফ্লিপ V", Icons.Default.SwapVert, Color(0xFF334155), onFlipV)
    ActionBtn("কপি", Icons.Default.ContentCopy, Color(0xFF0284C7), onDuplicate)
    ActionBtn("মুছুন", Icons.Default.Delete, Color(0xFFDC2626), onDelete)
    ActionBtn("বাতিল", Icons.Default.Close, Color(0xFF475569), onCancel)
    ActionBtn("প্রয়োগ", Icons.Default.Check, Color(0xFF16A34A), onApply)
  }
}

@Composable
private fun ActionBtn(
  label: String,
  icon: ImageVector,
  bgColor: Color,
  onClick: () -> Unit
) {
  Row(
    modifier = Modifier
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(10.dp))
      .background(bgColor)
      .clickable(onClick = onClick)
      .padding(horizontal = 9.dp, vertical = 7.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(3.dp)
  ) {
    Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(14.dp))
    Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
  }
}
