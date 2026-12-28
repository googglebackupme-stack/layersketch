package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri
import kotlin.math.roundToInt

/**
 * Concept A — Floating 6-slot light bottom dock ("ব্রাশ", "মুছনি", "রঙ", "সাইজ", "লেয়ার", "আরও")
 * paired with a compact active tool/size/color pill anchored bottom-start right above the dock.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StudioToolDock(
  modifier: Modifier = Modifier,
  activeToolLabel: String,
  brushColor: Color,
  brushSize: Float,
  isEraser: Boolean,
  isLayerPanelOpen: Boolean,
  layersCount: Int,
  isMoreOpen: Boolean = false,
  isColorOpen: Boolean = false,
  isSizeOpen: Boolean = false,
  onBrushClick: () -> Unit,
  onEraserClick: () -> Unit,
  onEraserLongClick: () -> Unit,
  onColorClick: () -> Unit,
  onSizeClick: () -> Unit,
  onLayersClick: () -> Unit,
  onMoreClick: () -> Unit,
  dockPosition: com.example.model.DockPosition = com.example.model.DockPosition.BOTTOM
) {
  if (dockPosition != com.example.model.DockPosition.BOTTOM) {
    Surface(
      shape = AkibukiRadii.Dock,
      color = AkibukiColors.LightSurface,
      border = BorderStroke(1.dp, AkibukiColors.LightBorder),
      shadowElevation = 6.dp,
      modifier = modifier
        .padding(horizontal = 8.dp, vertical = 10.dp)
        .width(68.dp)
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        DockSlotItem(
          label = "ব্রাশ",
          description = "ব্রাশ নির্বাচন করুন",
          icon = Icons.Default.Brush,
          isSelected = !isEraser && !isLayerPanelOpen && !isMoreOpen && !isColorOpen && !isSizeOpen,
          onClick = onBrushClick,
          modifier = Modifier.fillMaxWidth().testTag("dock_brush")
        )
        DockSlotItem(
          label = "মুছনি",
          description = "মুছনি ব্যবহার করুন",
          icon = Icons.Default.AutoFixHigh,
          isSelected = isEraser,
          onClick = onEraserClick,
          onLongClick = onEraserLongClick,
          modifier = Modifier.fillMaxWidth().testTag("dock_eraser")
        )
        DockColorSlot(
          label = "রঙ",
          color = brushColor,
          isSelected = isColorOpen,
          onClick = onColorClick,
          modifier = Modifier.fillMaxWidth().testTag("dock_color")
        )
        DockSlotItem(
          label = "সাইজ",
          description = "সাইজ ও অপ্যাসিটি বদলান",
          icon = Icons.Default.Tune,
          isSelected = isSizeOpen,
          onClick = onSizeClick,
          modifier = Modifier.fillMaxWidth().testTag("dock_size")
        )
        DockSlotItem(
          label = "লেয়ার",
          description = "লেয়ার প্যানেল খুলুন ($layersCount)",
          icon = Icons.Default.Layers,
          badgeText = toBanglaDigits(layersCount),
          isSelected = isLayerPanelOpen,
          onClick = onLayersClick,
          modifier = Modifier.fillMaxWidth().testTag("dock_layers")
        )
        DockSlotItem(
          label = "আরও",
          description = "আরও সরঞ্জাম দেখুন",
          icon = Icons.Default.MoreHoriz,
          isSelected = isMoreOpen,
          onClick = onMoreClick,
          modifier = Modifier.fillMaxWidth().testTag("dock_more")
        )
      }
    }
    return
  }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 12.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    // Floating active tool + size + color chip (e.g., "কলম • ৮")
    Surface(
      onClick = onSizeClick,
      shape = RoundedCornerShape(20.dp),
      color = AkibukiColors.LightSurface.copy(alpha = 0.96f),
      border = BorderStroke(1.dp, AkibukiColors.LightBorder),
      shadowElevation = 3.dp,
      modifier = Modifier.testTag("draw_tool_status_chip")
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Box(
          modifier = Modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(if (isEraser) AkibukiColors.LightSurfaceSoft else brushColor)
            .border(1.5.dp, AkibukiColors.LightBorder, CircleShape)
        )
        Text(
          text = "${if (isEraser) "মুছনি" else activeToolLabel} • ${toBanglaDigits(brushSize.roundToInt())}",
          fontFamily = HindSiliguri,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk
        )
      }
    }

    // Floating rounded 24dp 6-slot dock
    Surface(
      shape = AkibukiRadii.Dock,
      color = AkibukiColors.LightSurface,
      border = BorderStroke(1.dp, AkibukiColors.LightBorder),
      shadowElevation = 6.dp,
      modifier = Modifier.fillMaxWidth()
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
      ) {
        DockSlotItem(
          label = "ব্রাশ",
          description = "ব্রাশ নির্বাচন করুন",
          icon = Icons.Default.Brush,
          isSelected = !isEraser && !isLayerPanelOpen && !isMoreOpen && !isColorOpen && !isSizeOpen,
          onClick = onBrushClick,
          modifier = Modifier.weight(1f).testTag("dock_brush")
        )
        DockSlotItem(
          label = "মুছনি",
          description = "মুছনি ব্যবহার করুন",
          icon = Icons.Default.AutoFixHigh,
          isSelected = isEraser,
          onClick = onEraserClick,
          onLongClick = onEraserLongClick,
          modifier = Modifier.weight(1f).testTag("dock_eraser")
        )
        DockColorSlot(
          label = "রঙ",
          color = brushColor,
          isSelected = isColorOpen,
          onClick = onColorClick,
          modifier = Modifier.weight(1f).testTag("dock_color")
        )
        DockSlotItem(
          label = "সাইজ",
          description = "সাইজ ও অপ্যাসিটি বদলান",
          icon = Icons.Default.Tune,
          isSelected = isSizeOpen,
          onClick = onSizeClick,
          modifier = Modifier.weight(1f).testTag("dock_size")
        )
        DockSlotItem(
          label = "লেয়ার",
          description = "লেয়ার প্যানেল খুলুন ($layersCount)",
          icon = Icons.Default.Layers,
          badgeText = toBanglaDigits(layersCount),
          isSelected = isLayerPanelOpen,
          onClick = onLayersClick,
          modifier = Modifier.weight(1f).testTag("dock_layers")
        )
        DockSlotItem(
          label = "আরও",
          description = "আরও সরঞ্জাম দেখুন",
          icon = Icons.Default.MoreHoriz,
          isSelected = isMoreOpen,
          onClick = onMoreClick,
          modifier = Modifier.weight(1f).testTag("dock_more")
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DockSlotItem(
  label: String,
  description: String,
  icon: ImageVector,
  isSelected: Boolean,
  badgeText: String? = null,
  onClick: () -> Unit,
  onLongClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(16.dp))
      .combinedClickable(
        onClick = onClick,
        onLongClick = onLongClick
      )
      .padding(vertical = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center
  ) {
    Box(
      modifier = Modifier
        .width(44.dp)
        .height(32.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(if (isSelected) AkibukiColors.LightPrimary else Color.Transparent),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = icon,
        contentDescription = description,
        tint = if (isSelected) Color.White else AkibukiColors.LightInk,
        modifier = Modifier.size(21.dp)
      )
      if (badgeText != null && !isSelected) {
        Box(
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(top = 1.dp, end = 3.dp)
            .clip(CircleShape)
            .background(AkibukiColors.LightAmberContainer)
            .padding(horizontal = 4.dp),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = badgeText,
            fontFamily = HindSiliguri,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightAmber,
            lineHeight = 12.sp
          )
        }
      }
    }
    Spacer(Modifier.height(2.dp))
    Text(
      text = label,
      fontFamily = HindSiliguri,
      fontSize = 12.sp,
      fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
      color = if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightSecondary,
      maxLines = 1
    )
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DockColorSlot(
  label: String,
  color: Color,
  isSelected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(16.dp))
      .combinedClickable(onClick = onClick)
      .padding(vertical = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center
  ) {
    Box(
      modifier = Modifier
        .width(44.dp)
        .height(32.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(if (isSelected) AkibukiColors.LightPrimaryContainer else Color.Transparent),
      contentAlignment = Alignment.Center
    ) {
      Box(
        modifier = Modifier
          .size(22.dp)
          .clip(CircleShape)
          .border(2.dp, if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder, CircleShape)
          .padding(2.dp)
          .clip(CircleShape)
          .background(color)
      )
    }
    Spacer(Modifier.height(2.dp))
    Text(
      text = label,
      fontFamily = HindSiliguri,
      fontSize = 12.sp,
      fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
      color = if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightSecondary,
      maxLines = 1
    )
  }
}
