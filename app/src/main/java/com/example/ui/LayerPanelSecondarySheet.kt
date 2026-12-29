package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Output
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Layer
import com.example.model.LayerBlendMode
import com.example.model.LayerLabelColor
import com.example.model.LayerType
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri

/**
 * Dismissible secondary controls sheet expanded from the compact bottom bar's "আরও" button
 * (or by swiping the bottom bar up). Never permanently shrinks the layer list.
 */
@Composable
internal fun LayerPanelSecondarySheet(
  activeLayer: Layer,
  layers: List<Layer>,
  allGroups: List<Layer>,
  canMergeDown: Boolean,
  isRecTarget: Boolean,
  onSetRecTarget: (String) -> Unit,
  onUpdateOpacity: (String, Float) -> Unit,
  onUpdateBlendMode: (String, LayerBlendMode) -> Unit,
  onToggleAlphaLock: (String) -> Unit,
  onToggleClippingMask: (String) -> Unit,
  onOpenLayerAdjustment: (String) -> Unit,
  onSetLabelColor: (String, Long?) -> Unit,
  onMergeLayerDown: (String) -> Unit,
  onMergeGroup: (String) -> Unit,
  onMoveLayerOutOfGroup: (String) -> Unit,
  onOpenMoveToGroupPicker: (Layer) -> Unit,
  onSelectBackgroundColor: (Color) -> Unit,
  onTransformImageLayer: () -> Unit,
  onToggleIncludeRefInExport: (String) -> Unit,
  onColorWheelClick: () -> Unit,
  onDismiss: () -> Unit
) {
  val bgColors = listOf(
    Color.White,
    Color(0xFFFAF6EF),
    Color(0xFFF3EEE3),
    Color(0xFFE5DDD0),
    Color(0xFF1B211C),
    Color(0xFF101410)
  )

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
      .background(AkibukiColors.LightSurface)
      .border(1.dp, AkibukiColors.LightBorder, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
  ) {
    // Handle + header
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Box(
        modifier = Modifier
          .width(36.dp)
          .height(4.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(AkibukiColors.LightBorder)
      )
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = activeLayer.name,
            fontFamily = HindSiliguri,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = "বিস্তারিত লেয়ার অপশন",
            fontFamily = HindSiliguri,
            fontSize = 11.sp,
            color = AkibukiColors.LightSecondary
          )
        }
        IconButton(onClick = onDismiss, modifier = Modifier.testTag("layer_more_sheet_close")) {
          Icon(
            imageVector = Icons.Default.Close,
            contentDescription = "অপশন বন্ধ করুন",
            tint = AkibukiColors.LightSecondary
          )
        }
      }
    }

    HorizontalDivider(color = AkibukiColors.LightBorder)

    // Scrollable secondary controls
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(max = 320.dp)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      // Opacity Slider with % label
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("স্বচ্ছতা", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AkibukiColors.LightInk)
          Text(
            "${toBanglaDigits((activeLayer.opacity * 100).toInt())}%",
            fontFamily = HindSiliguri,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightPrimary
          )
        }
        Slider(
          value = activeLayer.opacity,
          onValueChange = { onUpdateOpacity(activeLayer.id, it) },
          valueRange = 0.05f..1.0f,
          colors = SliderDefaults.colors(
            thumbColor = AkibukiColors.LightPrimary,
            activeTrackColor = AkibukiColors.LightPrimary,
            inactiveTrackColor = AkibukiColors.LightBorder
          ),
          modifier = Modifier.fillMaxWidth().testTag("layer_opacity_slider")
        )
      }

      // Blend Mode Chips
      if (activeLayer.type != LayerType.BACKGROUND) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("ব্লেন্ড মোড", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AkibukiColors.LightInk)
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            LayerBlendMode.entries.forEach { mode ->
              val selected = activeLayer.blendMode == mode
              Box(
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .heightIn(min = 40.dp)
                  .clip(AkibukiRadii.Chip)
                  .background(if (selected) AkibukiColors.LightPrimary else AkibukiColors.LightSurfaceSoft)
                  .border(
                    width = 1.dp,
                    color = if (selected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder,
                    shape = AkibukiRadii.Chip
                  )
                  .clickable { onUpdateBlendMode(activeLayer.id, mode) }
                  .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = blendModeBangla(mode),
                  fontFamily = HindSiliguri,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (selected) Color.White else AkibukiColors.LightInk,
                  maxLines = 1
                )
              }
            }
          }
        }
      }

      // Alpha lock & Clipping mask
      if (activeLayer.type == LayerType.DRAWING) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Box(
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .clip(AkibukiRadii.Chip)
              .background(if (activeLayer.isAlphaLocked) AkibukiColors.LightAmberContainer else AkibukiColors.LightSurfaceSoft)
              .border(
                width = 1.dp,
                color = if (activeLayer.isAlphaLocked) AkibukiColors.LightAmber else AkibukiColors.LightBorder,
                shape = AkibukiRadii.Chip
              )
              .clickable { onToggleAlphaLock(activeLayer.id) }
              .testTag("layer_alpha_lock_btn"),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = if (activeLayer.isAlphaLocked) "আলফা লক চালু" else "আলফা",
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              color = if (activeLayer.isAlphaLocked) AkibukiColors.LightAmber else AkibukiColors.LightInk
            )
          }

          Box(
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .clip(AkibukiRadii.Chip)
              .background(if (activeLayer.isClippingMask) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightSurfaceSoft)
              .border(
                width = 1.dp,
                color = if (activeLayer.isClippingMask) AkibukiColors.LightPrimary else AkibukiColors.LightBorder,
                shape = AkibukiRadii.Chip
              )
              .clickable { onToggleClippingMask(activeLayer.id) }
              .testTag("layer_clip_mask_btn"),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = if (activeLayer.isClippingMask) "ক্লিপ চালু" else "ক্লিপ",
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              color = if (activeLayer.isClippingMask) AkibukiColors.LightPrimary else AkibukiColors.LightInk
            )
          }
        }
      }

      // Adjustments & Merge row
      if (activeLayer.type != LayerType.BACKGROUND) {
        val hasAdj = !activeLayer.adjustment.isIdentity
        val canMerge = if (activeLayer.isGroup) LayerGroupOps.childCount(layers, activeLayer.id) > 0 else canMergeDown
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Row(
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .clip(AkibukiRadii.Chip)
              .background(if (hasAdj) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightSurfaceSoft)
              .border(1.dp, if (hasAdj) AkibukiColors.LightPrimary else AkibukiColors.LightBorder, AkibukiRadii.Chip)
              .clickable {
                onDismiss()
                onOpenLayerAdjustment(activeLayer.id)
              }
              .padding(horizontal = 8.dp)
              .testTag("layer_adjustment_btn"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
          ) {
            Icon(
              Icons.Default.Tune,
              contentDescription = "সাজানো",
              tint = if (hasAdj) AkibukiColors.LightPrimary else AkibukiColors.LightInk,
              modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
              text = "সাজানো",
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              color = if (hasAdj) AkibukiColors.LightPrimary else AkibukiColors.LightInk,
              maxLines = 1
            )
          }

          Row(
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .clip(AkibukiRadii.Chip)
              .background(if (canMerge) AkibukiColors.LightSurfaceSoft else AkibukiColors.LightBackground)
              .border(1.dp, AkibukiColors.LightBorder, AkibukiRadii.Chip)
              .clickable(enabled = canMerge) {
                if (activeLayer.isGroup) onMergeGroup(activeLayer.id) else onMergeLayerDown(activeLayer.id)
                onDismiss()
              }
              .padding(horizontal = 8.dp)
              .testTag("layer_merge_btn"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
          ) {
            Icon(
              Icons.Default.MergeType,
              contentDescription = if (activeLayer.isGroup) "গ্রুপ এক করুন" else "নিচের সাথে মেশান",
              tint = if (canMerge) AkibukiColors.LightInk else AkibukiColors.LightBorder,
              modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
              text = if (activeLayer.isGroup) "গ্রুপ মার্জ" else "মার্জিং",
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              color = if (canMerge) AkibukiColors.LightInk else AkibukiColors.LightSecondary.copy(alpha = 0.5f),
              maxLines = 1
            )
          }
        }
      }

      // Group membership action + Record target shortcut
      if (activeLayer.type != LayerType.BACKGROUND && !activeLayer.isGroup) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Box(
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .clip(AkibukiRadii.Chip)
              .background(if (isRecTarget) AkibukiColors.RecordRed else AkibukiColors.RecordRedContainer)
              .clickable {
                onSetRecTarget(activeLayer.id)
                onDismiss()
              }
              .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
              Box(
                modifier = Modifier
                  .size(7.dp)
                  .clip(CircleShape)
                  .background(if (isRecTarget) Color.White else AkibukiColors.RecordRed)
              )
              Text(
                text = if (isRecTarget) "রেকর্ড লেয়ার" else "রেকর্ডে সেট",
                fontFamily = HindSiliguri,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (isRecTarget) Color.White else AkibukiColors.RecordRed,
                maxLines = 1
              )
            }
          }

          if (allGroups.isNotEmpty() || activeLayer.parentGroupId != null) {
            Row(
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clip(AkibukiRadii.Chip)
                .background(AkibukiColors.LightSurfaceSoft)
                .border(1.dp, AkibukiColors.LightBorder, AkibukiRadii.Chip)
                .clickable {
                  if (activeLayer.parentGroupId != null) {
                    onMoveLayerOutOfGroup(activeLayer.id)
                  } else {
                    onOpenMoveToGroupPicker(activeLayer)
                  }
                  onDismiss()
                }
                .padding(horizontal = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center
            ) {
              Icon(
                if (activeLayer.parentGroupId != null) Icons.Default.Output else Icons.Default.DriveFileMove,
                contentDescription = if (activeLayer.parentGroupId != null) "গ্রুপ থেকে বের করুন" else "গ্রুপে নিন",
                tint = AkibukiColors.LightInk,
                modifier = Modifier.size(16.dp)
              )
              Spacer(Modifier.width(4.dp))
              Text(
                text = if (activeLayer.parentGroupId != null) "বের করুন" else "গ্রুপে নিন",
                fontFamily = HindSiliguri,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = AkibukiColors.LightInk,
                maxLines = 1
              )
            }
          }
        }
      }

      // Tracing reference export toggle
      if (activeLayer.isTracingReference) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(AkibukiRadii.Chip)
            .background(if (activeLayer.includeRefInExport) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightAmberContainer)
            .border(
              1.dp,
              if (activeLayer.includeRefInExport) AkibukiColors.LightPrimary else AkibukiColors.LightAmber,
              AkibukiRadii.Chip
            )
            .clickable { onToggleIncludeRefInExport(activeLayer.id) }
            .padding(horizontal = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text(
            text = if (activeLayer.includeRefInExport) "এক্সপোর্টে: থাকবে" else "এক্সপোর্টে: বাদ",
            fontFamily = HindSiliguri,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (activeLayer.includeRefInExport) AkibukiColors.LightPrimary else AkibukiColors.LightAmber
          )
          Text("বদলান", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AkibukiColors.LightInk)
        }
      }

      // Background color swatches (BACKGROUND layer)
      if (activeLayer.type == LayerType.BACKGROUND) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("কাগজের রঙ", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AkibukiColors.LightInk)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            bgColors.forEach { color ->
              Box(
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .size(30.dp)
                  .clip(CircleShape)
                  .background(color)
                  .border(1.dp, AkibukiColors.LightBorder, CircleShape)
                  .clickable { onSelectBackgroundColor(color) }
              )
            }
          }
        }
      }

      // Image transform shortcut (IMAGE layer)
      if (activeLayer.type == LayerType.IMAGE) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(AkibukiRadii.Chip)
            .background(AkibukiColors.LightPrimaryContainer)
            .clickable {
              onDismiss()
              onTransformImageLayer()
            },
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center
        ) {
          Icon(Icons.Default.Transform, contentDescription = "ছবি সাজান", tint = AkibukiColors.LightPrimary, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("ছবি সরান ও সাজান", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightPrimary)
        }
      }

      // Label Colors inline
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("লেবেল রঙ", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AkibukiColors.LightInk)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          LayerLabelColor.entries.forEach { label ->
            val selected = activeLayer.labelColorHex == label.argbHex
            Box(
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(30.dp)
                .clip(CircleShape)
                .background(label.composeColor ?: AkibukiColors.LightSurfaceSoft)
                .border(
                  width = if (selected) 3.dp else 1.dp,
                  color = if (selected) AkibukiColors.LightInk else AkibukiColors.LightBorder,
                  shape = CircleShape
                )
                .clickable { onSetLabelColor(activeLayer.id, label.argbHex) },
              contentAlignment = Alignment.Center
            ) {
              if (label == LayerLabelColor.NONE) {
                Icon(Icons.Default.Close, contentDescription = label.labelBn, tint = AkibukiColors.LightSecondary, modifier = Modifier.size(14.dp))
              }
            }
          }
        }
      }

      // Color Wheel shortcut
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .clip(AkibukiRadii.Chip)
          .background(AkibukiColors.LightBackground)
          .border(1.dp, AkibukiColors.LightBorder, AkibukiRadii.Chip)
          .clickable {
            onDismiss()
            onColorWheelClick()
          }
          .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Box(
          modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(
              Brush.sweepGradient(
                listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
              )
            )
        )
        Text("রঙের চাকা খুলুন", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightInk)
      }
    }
  }
}

internal fun blendModeBangla(mode: LayerBlendMode): String {
  return when (mode) {
    LayerBlendMode.NORMAL -> "স্বাভাবিক"
    LayerBlendMode.MULTIPLY -> "গাঢ়"
    LayerBlendMode.SCREEN -> "উজ্জ্বল"
    LayerBlendMode.OVERLAY -> "মিশ্রণ"
    LayerBlendMode.DARKEN -> "কালচে"
    LayerBlendMode.LIGHTEN -> "ফর্সা"
  }
}
