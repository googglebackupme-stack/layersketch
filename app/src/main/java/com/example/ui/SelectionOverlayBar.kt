package com.example.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.PostAdd
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.HindSiliguri

@Composable
fun SelectionModeTopPill(
  selectionMode: SelectionMode,
  selectedCount: Int,
  onSelectMode: (SelectionMode) -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
  hasClipboard: Boolean = false,
  onPaste: (() -> Unit)? = null
) {
  Surface(
    shape = RoundedCornerShape(24.dp),
    color = AkibukiColors.LightSurface,
    border = BorderStroke(1.dp, AkibukiColors.LightPrimary),
    shadowElevation = 4.dp,
    modifier = modifier
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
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
          text = "${toBanglaDigits(selectedCount)}টি",
          fontFamily = HindSiliguri,
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightPrimary,
          modifier = Modifier.padding(horizontal = 4.dp)
        )
      }
      if (hasClipboard && onPaste != null) {
        ActionBtn(
          label = "বসান",
          icon = Icons.Default.ContentPaste,
          bgColor = AkibukiColors.LightPrimaryContainer,
          fgColor = AkibukiColors.LightPrimary,
          onClick = onPaste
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
          tint = AkibukiColors.LightInk,
          modifier = Modifier.size(18.dp)
        )
      }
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
      .background(if (selected) AkibukiColors.LightPrimary else Color.Transparent)
      .clickable(onClick = onClick)
      .padding(horizontal = 10.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp)
  ) {
    Icon(
      icon,
      contentDescription = label,
      tint = if (selected) Color.White else AkibukiColors.LightInk,
      modifier = Modifier.size(16.dp)
    )
    Text(
      text = label,
      fontFamily = HindSiliguri,
      fontSize = 12.sp,
      fontWeight = FontWeight.Bold,
      color = if (selected) Color.White else AkibukiColors.LightInk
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
  modifier: Modifier = Modifier,
  onCut: (() -> Unit)? = null,
  onCopy: (() -> Unit)? = null,
  hasClipboard: Boolean = false,
  onPaste: (() -> Unit)? = null,
  onPasteToNewLayer: (() -> Unit)? = null
) {
  Row(
    modifier = modifier
      .shadow(4.dp, RoundedCornerShape(18.dp))
      .clip(RoundedCornerShape(18.dp))
      .background(AkibukiColors.LightSurface)
      .border(1.dp, AkibukiColors.LightBorder, RoundedCornerShape(18.dp))
      .horizontalScroll(rememberScrollState())
      .padding(horizontal = 6.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp)
  ) {
    if (onCut != null) {
      ActionBtn("কাটুন", Icons.Default.ContentCut, AkibukiColors.LightSurfaceSoft, AkibukiColors.LightInk, onCut)
    }
    if (onCopy != null) {
      ActionBtn("কপি", Icons.Default.ContentCopy, AkibukiColors.LightAmberContainer, AkibukiColors.LightAmber, onCopy)
    } else {
      ActionBtn("কপি", Icons.Default.ContentCopy, AkibukiColors.LightAmberContainer, AkibukiColors.LightAmber, onDuplicate)
    }
    if (hasClipboard && onPaste != null) {
      ActionBtn("বসান", Icons.Default.ContentPaste, AkibukiColors.LightPrimaryContainer, AkibukiColors.LightPrimary, onPaste)
    }
    if (hasClipboard && onPasteToNewLayer != null) {
      ActionBtn("অন্য লেয়ারে বসান", Icons.Default.PostAdd, AkibukiColors.LightPrimaryContainer, AkibukiColors.LightPrimary, onPasteToNewLayer)
    }
    ActionBtn("উল্টান", Icons.Default.Flip, AkibukiColors.LightSurfaceSoft, AkibukiColors.LightInk, onFlipH)
    ActionBtn("উপর-নিচ", Icons.Default.SwapVert, AkibukiColors.LightSurfaceSoft, AkibukiColors.LightInk, onFlipV)
    ActionBtn("মুছুন", Icons.Default.Delete, AkibukiColors.RecordRedContainer, AkibukiColors.RecordRed, onDelete)
    ActionBtn("বাতিল", Icons.Default.Close, AkibukiColors.LightSurfaceSoft, AkibukiColors.LightSecondary, onCancel)
    ActionBtn("প্রয়োগ", Icons.Default.Check, AkibukiColors.LightPrimary, Color.White, onApply)
  }
}

@Composable
private fun ActionBtn(
  label: String,
  icon: ImageVector,
  bgColor: Color,
  fgColor: Color,
  onClick: () -> Unit
) {
  Row(
    modifier = Modifier
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(12.dp))
      .background(bgColor)
      .clickable(onClick = onClick)
      .padding(horizontal = 10.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp)
  ) {
    Icon(icon, contentDescription = label, tint = fgColor, modifier = Modifier.size(16.dp))
    Text(label, fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = fgColor)
  }
}
