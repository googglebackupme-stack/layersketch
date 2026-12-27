package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Output
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.model.Layer
import com.example.model.LayerBlendMode
import com.example.model.LayerLabelColor
import com.example.model.LayerType
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SketchbookLayerPanel(
  modifier: Modifier = Modifier,
  layers: List<Layer>,
  activeLayerId: String,
  recTargetLayerId: String,
  onSelectLayer: (String) -> Unit,
  onSetRecTarget: (String) -> Unit,
  onToggleVisibility: (String) -> Unit,
  onUpdateOpacity: (String, Float) -> Unit,
  onSelectBackgroundColor: (Color) -> Unit,
  onAddLayer: () -> Unit,
  onAddImageLayer: () -> Unit,
  onTransformImageLayer: () -> Unit,
  onDeleteLayer: (String) -> Unit,
  onColorWheelClick: () -> Unit,
  onToggleAlphaLock: (String) -> Unit = {},
  onToggleClippingMask: (String) -> Unit = {},
  onMoveLayerUp: (String) -> Unit = {},
  onMoveLayerDown: (String) -> Unit = {},
  onRenameLayer: (String, String) -> Unit = { _, _ -> },
  onDuplicateLayer: (String) -> Unit = {},
  onToggleLayerLock: (String) -> Unit = {},
  onMergeLayerDown: (String) -> Unit = {},
  onUpdateBlendMode: (String, LayerBlendMode) -> Unit = { _, _ -> },
  onClose: () -> Unit = {},
  // Phase 2: pro layer tools callbacks
  onCreateGroup: () -> Unit = {},
  onToggleGroupExpanded: (String) -> Unit = {},
  onMoveLayerIntoGroup: (layerId: String, groupId: String) -> Unit = { _, _ -> },
  onMoveLayerOutOfGroup: (layerId: String) -> Unit = {},
  onDuplicateGroup: (groupId: String) -> Unit = {},
  onDeleteGroupKeepLayers: (groupId: String) -> Unit = {},
  onDeleteGroupWithLayers: (groupId: String) -> Unit = {},
  onMergeGroup: (groupId: String) -> Unit = {},
  onSetLabelColor: (layerId: String, colorHex: Long?) -> Unit = { _, _ -> },
  onOpenLayerAdjustment: (layerId: String) -> Unit = {},
  onToggleIncludeRefInExport: (layerId: String) -> Unit = {}
) {
  val activeIndex = layers.indexOfFirst { it.id == activeLayerId }
  val activeLayer = if (activeIndex >= 0) layers[activeIndex] else null
  var renameTarget by remember { mutableStateOf<Layer?>(null) }
  var renameDraft by remember { mutableStateOf("") }
  var labelPickerTarget by remember { mutableStateOf<Layer?>(null) }
  var deleteGroupTarget by remember { mutableStateOf<Layer?>(null) }
  var moveToGroupTarget by remember { mutableStateOf<Layer?>(null) }
  val allGroups = remember(layers) { layers.filter { it.isGroup } }
  val visibleRows = remember(layers) { LayerGroupOps.visiblePanelRows(layers) }

  val canMoveUp = activeLayer != null && activeLayer.type != LayerType.BACKGROUND && activeIndex > 0
  val canMoveDown = activeLayer != null &&
    activeLayer.type != LayerType.BACKGROUND &&
    activeIndex >= 0 &&
    activeIndex < layers.lastIndex &&
    layers[activeIndex + 1].type != LayerType.BACKGROUND
  val canMergeDown = activeLayer != null &&
    activeLayer.type == LayerType.DRAWING &&
    activeIndex >= 0 &&
    activeIndex < layers.lastIndex &&
    layers[activeIndex + 1].type == LayerType.DRAWING

  val bgColors = listOf(
    Color.White,
    Color(0xFFFAF6EF),
    Color(0xFFF3EEE3),
    Color(0xFFE5DDD0),
    Color(0xFF1B211C),
    Color(0xFF101410)
  )

  Column(
    modifier = modifier
      .width(236.dp)
      .fillMaxHeight()
      .zIndex(35f)
      .shadow(elevation = 8.dp)
      .background(AkibukiColors.LightBackground)
      .border(1.dp, AkibukiColors.LightBorder),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    // 0. Header
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .background(AkibukiColors.LightSurface)
        .padding(start = 12.dp, end = 4.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Icon(
          imageVector = Icons.Default.Layers,
          contentDescription = "লেয়ার",
          tint = AkibukiColors.LightPrimary,
          modifier = Modifier.size(18.dp)
        )
        Text(
          text = "লেয়ার (${toBanglaDigits(layers.size)})",
          fontFamily = HindSiliguri,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk
        )
      }

      IconButton(onClick = onClose) {
        Icon(
          imageVector = Icons.Default.Close,
          contentDescription = "লেয়ার বন্ধ করুন",
          tint = AkibukiColors.LightSecondary,
          modifier = Modifier.size(20.dp)
        )
      }
    }

    HorizontalDivider(color = AkibukiColors.LightBorder)

    // 1. Add Actions (+ লেয়ার, + গ্রুপ, + ছবি)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .background(AkibukiColors.LightBackground)
        .padding(horizontal = 6.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(5.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(
        modifier = Modifier
          .weight(1f)
          .heightIn(min = 48.dp)
          .clip(AkibukiRadii.Chip)
          .background(AkibukiColors.LightPrimaryContainer)
          .border(1.dp, AkibukiColors.LightPrimary.copy(alpha = 0.4f), AkibukiRadii.Chip)
          .clickable(onClick = onAddLayer),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
      ) {
        Icon(Icons.Default.Add, contentDescription = "নতুন লেয়ার", tint = AkibukiColors.LightPrimary, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(2.dp))
        Text("লেয়ার", fontFamily = HindSiliguri, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightPrimary, maxLines = 1)
      }

      Row(
        modifier = Modifier
          .weight(1f)
          .heightIn(min = 48.dp)
          .clip(AkibukiRadii.Chip)
          .background(AkibukiColors.LightSurface)
          .border(1.dp, AkibukiColors.LightBorder, AkibukiRadii.Chip)
          .clickable(onClick = onCreateGroup),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
      ) {
        Icon(Icons.Default.CreateNewFolder, contentDescription = "নতুন গ্রুপ", tint = AkibukiColors.LightInk, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(2.dp))
        Text("গ্রুপ", fontFamily = HindSiliguri, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightInk, maxLines = 1)
      }

      Row(
        modifier = Modifier
          .weight(1f)
          .heightIn(min = 48.dp)
          .clip(AkibukiRadii.Chip)
          .background(AkibukiColors.LightAmberContainer)
          .border(1.dp, AkibukiColors.LightAmber.copy(alpha = 0.4f), AkibukiRadii.Chip)
          .clickable(onClick = onAddImageLayer),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
      ) {
        Icon(Icons.Default.AddPhotoAlternate, contentDescription = "ছবি যোগ করুন", tint = AkibukiColors.LightAmber, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(2.dp))
        Text("ছবি", fontFamily = HindSiliguri, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightAmber, maxLines = 1)
      }
    }

    HorizontalDivider(color = AkibukiColors.LightBorder)

    // 2. Active Layer Controls
    if (activeLayer != null) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .background(AkibukiColors.LightSurface)
          .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Text(
          text = activeLayer.name,
          fontFamily = HindSiliguri,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )

        // Action row (2 neat rows of 3 for generous touch targets)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly
        ) {
          SmallLayerActionIcon(
            icon = Icons.Default.ArrowUpward,
            contentDescription = "উপরে নিন",
            enabled = canMoveUp,
            tint = AkibukiColors.LightPrimary,
            onClick = { onMoveLayerUp(activeLayer.id) }
          )
          SmallLayerActionIcon(
            icon = Icons.Default.ArrowDownward,
            contentDescription = "নিচে নিন",
            enabled = canMoveDown,
            tint = AkibukiColors.LightPrimary,
            onClick = { onMoveLayerDown(activeLayer.id) }
          )
          SmallLayerActionIcon(
            icon = Icons.Default.Edit,
            contentDescription = "নাম বদলান",
            enabled = true,
            tint = AkibukiColors.LightInk,
            onClick = {
              renameTarget = activeLayer
              renameDraft = activeLayer.name
            }
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly
        ) {
          SmallLayerActionIcon(
            icon = Icons.Default.ContentCopy,
            contentDescription = if (activeLayer.isGroup) "গ্রুপ কপি করুন" else "কপি করুন",
            enabled = activeLayer.type != LayerType.BACKGROUND,
            tint = AkibukiColors.LightPrimary,
            onClick = {
              if (activeLayer.isGroup) onDuplicateGroup(activeLayer.id) else onDuplicateLayer(activeLayer.id)
            }
          )
          SmallLayerActionIcon(
            icon = if (activeLayer.locked) Icons.Default.Lock else Icons.Default.LockOpen,
            contentDescription = if (activeLayer.locked) "লক খুলুন" else "লক করুন",
            enabled = activeLayer.type != LayerType.BACKGROUND,
            tint = if (activeLayer.locked) AkibukiColors.LightAmber else AkibukiColors.LightSecondary,
            onClick = { onToggleLayerLock(activeLayer.id) }
          )
          SmallLayerActionIcon(
            icon = Icons.Default.MergeType,
            contentDescription = if (activeLayer.isGroup) "গ্রুপ এক করুন" else "নিচের সাথে মেশান",
            enabled = if (activeLayer.isGroup) LayerGroupOps.childCount(layers, activeLayer.id) > 0 else canMergeDown,
            tint = AkibukiColors.LightInk,
            onClick = {
              if (activeLayer.isGroup) onMergeGroup(activeLayer.id) else onMergeLayerDown(activeLayer.id)
            }
          )
        }

        // Phase 2: Adjustment & Group Membership row
        if (activeLayer.type != LayerType.BACKGROUND) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            val hasAdj = !activeLayer.adjustment.isIdentity
            Row(
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .heightIn(min = 38.dp)
                .clip(AkibukiRadii.Chip)
                .background(if (hasAdj) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightSurfaceSoft)
                .border(
                  width = 1.dp,
                  color = if (hasAdj) AkibukiColors.LightPrimary else AkibukiColors.LightBorder,
                  shape = AkibukiRadii.Chip
                )
                .clickable { onOpenLayerAdjustment(activeLayer.id) }
                .padding(horizontal = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center
            ) {
              Icon(
                Icons.Default.Tune,
                contentDescription = "অ্যাডজাস্টমেন্ট",
                tint = if (hasAdj) AkibukiColors.LightPrimary else AkibukiColors.LightInk,
                modifier = Modifier.size(14.dp)
              )
              Spacer(Modifier.width(3.dp))
              Text(
                text = "সাজানো",
                fontFamily = HindSiliguri,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (hasAdj) AkibukiColors.LightPrimary else AkibukiColors.LightInk,
                maxLines = 1
              )
            }

            if (!activeLayer.isGroup && (allGroups.isNotEmpty() || activeLayer.parentGroupId != null)) {
              Row(
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .heightIn(min = 38.dp)
                  .clip(AkibukiRadii.Chip)
                  .background(AkibukiColors.LightSurfaceSoft)
                  .border(1.dp, AkibukiColors.LightBorder, AkibukiRadii.Chip)
                  .clickable {
                    if (activeLayer.parentGroupId != null) {
                      onMoveLayerOutOfGroup(activeLayer.id)
                    } else {
                      moveToGroupTarget = activeLayer
                    }
                  }
                  .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
              ) {
                Icon(
                  if (activeLayer.parentGroupId != null) Icons.Default.Output else Icons.Default.DriveFileMove,
                  contentDescription = if (activeLayer.parentGroupId != null) "গ্রুপ থেকে বের করুন" else "গ্রুপে নিন",
                  tint = AkibukiColors.LightInk,
                  modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(3.dp))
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

        // Phase 2: Tracing reference export toggle for scanned reference layers
        if (activeLayer.isTracingReference) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .clip(AkibukiRadii.Chip)
              .background(if (activeLayer.includeRefInExport) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightAmberContainer)
              .border(
                1.dp,
                if (activeLayer.includeRefInExport) AkibukiColors.LightPrimary else AkibukiColors.LightAmber,
                AkibukiRadii.Chip
              )
              .clickable { onToggleIncludeRefInExport(activeLayer.id) }
              .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text(
              text = if (activeLayer.includeRefInExport) "এক্সপোর্টে: থাকবে" else "এক্সপোর্টে: বাদ",
              fontFamily = HindSiliguri,
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              color = if (activeLayer.includeRefInExport) AkibukiColors.LightPrimary else AkibukiColors.LightAmber
            )
            Text(
              text = "বদলান",
              fontFamily = HindSiliguri,
              fontSize = 11.sp,
              fontWeight = FontWeight.SemiBold,
              color = AkibukiColors.LightInk
            )
          }
        }

        // Opacity Slider
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("স্বচ্ছতা", fontFamily = HindSiliguri, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = AkibukiColors.LightSecondary)
          Text(
            "${toBanglaDigits((activeLayer.opacity * 100).toInt())}%",
            fontFamily = HindSiliguri,
            fontSize = 11.sp,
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
          modifier = Modifier.fillMaxWidth()
        )

        // Blend Mode Chips
        if (activeLayer.type != LayerType.BACKGROUND) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            LayerBlendMode.values().forEach { mode ->
              val selected = activeLayer.blendMode == mode
              Box(
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .clip(AkibukiRadii.Chip)
                  .background(if (selected) AkibukiColors.LightPrimary else AkibukiColors.LightSurfaceSoft)
                  .border(
                    width = 1.dp,
                    color = if (selected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder,
                    shape = AkibukiRadii.Chip
                  )
                  .clickable { onUpdateBlendMode(activeLayer.id, mode) }
                  .padding(horizontal = 10.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = blendModeBangla(mode),
                  fontFamily = HindSiliguri,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (selected) Color.White else AkibukiColors.LightInk
                )
              }
            }
          }
        }

        // Alpha Lock & Clipping Mask Chips
        if (activeLayer.type == LayerType.DRAWING) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Box(
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .heightIn(min = 38.dp)
                .clip(AkibukiRadii.Chip)
                .background(if (activeLayer.isAlphaLocked) AkibukiColors.LightAmberContainer else AkibukiColors.LightSurfaceSoft)
                .border(
                  width = 1.dp,
                  color = if (activeLayer.isAlphaLocked) AkibukiColors.LightAmber else AkibukiColors.LightBorder,
                  shape = AkibukiRadii.Chip
                )
                .clickable { onToggleAlphaLock(activeLayer.id) },
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = if (activeLayer.isAlphaLocked) "আলফা লক" else "আলফা",
                fontFamily = HindSiliguri,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (activeLayer.isAlphaLocked) AkibukiColors.LightAmber else AkibukiColors.LightInk
              )
            }

            Box(
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .heightIn(min = 38.dp)
                .clip(AkibukiRadii.Chip)
                .background(if (activeLayer.isClippingMask) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightSurfaceSoft)
                .border(
                  width = 1.dp,
                  color = if (activeLayer.isClippingMask) AkibukiColors.LightPrimary else AkibukiColors.LightBorder,
                  shape = AkibukiRadii.Chip
                )
                .clickable { onToggleClippingMask(activeLayer.id) },
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = if (activeLayer.isClippingMask) "মাস্ক চালু" else "ক্লিপ",
                fontFamily = HindSiliguri,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (activeLayer.isClippingMask) AkibukiColors.LightPrimary else AkibukiColors.LightInk
              )
            }
          }
        }
      }

      if (activeLayer.type == LayerType.BACKGROUND) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .background(AkibukiColors.LightSurfaceSoft)
            .padding(horizontal = 8.dp, vertical = 6.dp),
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          Text("কাগজের রঙ", fontFamily = HindSiliguri, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightInk)
          Spacer(modifier = Modifier.height(4.dp))
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            bgColors.forEach { color ->
              Box(
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .size(24.dp)
                  .clip(CircleShape)
                  .background(color)
                  .border(1.dp, AkibukiColors.LightBorder, CircleShape)
                  .clickable { onSelectBackgroundColor(color) }
              )
            }
          }
        }
      }

      if (activeLayer.type == LayerType.IMAGE) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .heightIn(min = 48.dp)
            .clip(AkibukiRadii.Chip)
            .background(AkibukiColors.LightPrimaryContainer)
            .clickable(onClick = onTransformImageLayer),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center
        ) {
          Icon(Icons.Default.Transform, contentDescription = "ছবি সাজান", tint = AkibukiColors.LightPrimary, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("ছবি সরান ও সাজান", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightPrimary)
        }
      }
    }

    HorizontalDivider(color = AkibukiColors.LightBorder)

    // 3. Layer Cards Stack (supports single-level groups, collapse/expand, color labels & ref badges)
    LazyColumn(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      itemsIndexed(visibleRows, key = { _, l -> l.id }) { _, layer ->
        val isSelected = layer.id == activeLayerId
        val isRecTarget = layer.id == recTargetLayerId
        val isChild = layer.parentGroupId != null
        val labelColor = LayerLabelColor.fromHex(layer.labelColorHex).composeColor
        val kidCount = if (layer.isGroup) LayerGroupOps.childCount(layers, layer.id) else 0

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (isChild) 14.dp else 0.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          if (isChild) {
            Box(
              modifier = Modifier
                .width(3.dp)
                .height(82.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(labelColor ?: AkibukiColors.LightPrimary.copy(alpha = 0.4f))
            )
            Spacer(Modifier.width(4.dp))
          }

          if (layer.isGroup) {
            // Compact Group Header Card
            Box(
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 66.dp)
                .clip(AkibukiRadii.Chip)
                .background(if (isSelected) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightSurfaceSoft)
                .border(
                  width = if (isSelected) 2.5.dp else 1.dp,
                  color = if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder,
                  shape = AkibukiRadii.Chip
                )
                .combinedClickable(
                  onClick = { onSelectLayer(layer.id) },
                  onLongClick = { labelPickerTarget = layer }
                )
                .padding(horizontal = 4.dp, vertical = 4.dp)
            ) {
              // Optional color label strip on left edge
              if (labelColor != null) {
                Box(
                  modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(4.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(labelColor)
                )
              }
              Column(
                modifier = Modifier.fillMaxWidth().padding(start = if (labelColor != null) 6.dp else 0.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                  ) {
                    Box(
                      modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable { onToggleGroupExpanded(layer.id) },
                      contentAlignment = Alignment.Center
                    ) {
                      Icon(
                        imageVector = if (layer.isGroupExpanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                        contentDescription = if (layer.isGroupExpanded) "গুটিয়ে নিন" else "খুলে দেখুন",
                        tint = AkibukiColors.LightInk,
                        modifier = Modifier.size(18.dp)
                      )
                    }
                    Icon(
                      imageVector = Icons.Default.Folder,
                      contentDescription = "গ্রুপ",
                      tint = labelColor ?: AkibukiColors.LightPrimary,
                      modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                      text = "${layer.name} (${toBanglaDigits(kidCount)})",
                      fontFamily = HindSiliguri,
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Bold,
                      color = AkibukiColors.LightInk,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                      modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(AkibukiColors.LightSurface)
                        .clickable { onToggleVisibility(layer.id) },
                      contentAlignment = Alignment.Center
                    ) {
                      Icon(
                        imageVector = if (layer.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = if (layer.visible) "গ্রুপ লুকান" else "গ্রুপ দেখান",
                        tint = if (layer.visible) AkibukiColors.LightInk else AkibukiColors.LightSecondary,
                        modifier = Modifier.size(14.dp)
                      )
                    }
                    if (!layer.adjustment.isIdentity) {
                      Box(
                        modifier = Modifier
                          .clip(RoundedCornerShape(4.dp))
                          .background(AkibukiColors.LightPrimary)
                          .padding(horizontal = 4.dp, vertical = 1.dp)
                      ) {
                        Text("সাজানো", fontFamily = HindSiliguri, fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                      }
                    }
                    if (layer.blendMode != LayerBlendMode.NORMAL) {
                      Box(
                        modifier = Modifier
                          .clip(RoundedCornerShape(4.dp))
                          .background(AkibukiColors.LightAmber)
                          .padding(horizontal = 4.dp, vertical = 1.dp)
                      ) {
                        Text(blendModeBangla(layer.blendMode), fontFamily = HindSiliguri, fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                      }
                    }
                  }
                  if (isSelected) {
                    Box(
                      modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(AkibukiColors.RecordRedContainer)
                        .clickable { deleteGroupTarget = layer },
                      contentAlignment = Alignment.Center
                    ) {
                      Icon(Icons.Default.Delete, contentDescription = "গ্রুপ মুছুন", tint = AkibukiColors.RecordRed, modifier = Modifier.size(14.dp))
                    }
                  }
                }
              }
            }
          } else {
            // Regular Layer Card
            Box(
              modifier = Modifier
                .weight(1f)
                .height(104.dp)
                .clip(AkibukiRadii.Chip)
                .background(if (layer.type == LayerType.BACKGROUND) layer.backgroundColor else AkibukiColors.LightSurface)
                .border(
                  width = if (isSelected) 2.5.dp else 1.dp,
                  color = if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder,
                  shape = AkibukiRadii.Chip
                )
                .combinedClickable(
                  onClick = { onSelectLayer(layer.id) },
                  onLongClick = { labelPickerTarget = layer }
                )
            ) {
              if (layer.type == LayerType.IMAGE && layer.imageBitmap != null) {
                Image(
                  bitmap = layer.imageBitmap!!,
                  contentDescription = layer.name,
                  modifier = Modifier
                    .fillMaxSize()
                    .padding(3.dp)
                    .clip(RoundedCornerShape(9.dp)),
                  contentScale = ContentScale.Crop
                )
              } else {
                Canvas(
                  modifier = Modifier
                    .fillMaxSize()
                    .padding(3.dp)
                ) {
                  val scale = size.width / 1080f
                  for (stroke in layer.strokes.take(120)) {
                    if (stroke.points.size > 1) {
                      val path = Path()
                      path.moveTo(stroke.points[0].offset.x * scale, stroke.points[0].offset.y * scale)
                      for (p in stroke.points) {
                        path.lineTo(p.offset.x * scale, p.offset.y * scale)
                      }
                      drawPath(
                        path = path,
                        color = if (stroke.isEraser) Color.White else stroke.color,
                        style = Stroke(width = (stroke.width * scale * 1.5f).coerceAtLeast(0.8f), cap = StrokeCap.Round)
                      )
                    }
                  }
                }
              }

              // Color label dot strip
              if (labelColor != null && !isChild) {
                Box(
                  modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 3.dp)
                    .width(4.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(labelColor)
                )
              }

              // Top-Left Visibility Icon
              Box(
                modifier = Modifier
                  .align(Alignment.TopStart)
                  .minimumInteractiveComponentSize()
                  .padding(4.dp)
                  .size(28.dp)
                  .clip(CircleShape)
                  .background(AkibukiColors.LightSurface.copy(alpha = 0.92f))
                  .border(1.dp, AkibukiColors.LightBorder, CircleShape)
                  .clickable { onToggleVisibility(layer.id) },
                contentAlignment = Alignment.Center
              ) {
                Icon(
                  imageVector = if (layer.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                  contentDescription = if (layer.visible) "লেয়ার লুকান" else "লেয়ার দেখান",
                  tint = if (layer.visible) AkibukiColors.LightInk else AkibukiColors.LightSecondary,
                  modifier = Modifier.size(16.dp)
                )
              }

              // Top-Right Delete, Ref & Lock indicators
              Row(
                modifier = Modifier
                  .align(Alignment.TopEnd)
                  .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                if (layer.isTracingReference) {
                  Box(
                    modifier = Modifier
                      .clip(RoundedCornerShape(6.dp))
                      .background(if (layer.includeRefInExport) AkibukiColors.LightPrimary else AkibukiColors.LightAmber)
                      .padding(horizontal = 5.dp, vertical = 2.dp)
                  ) {
                    Text("রেফারেন্স", fontFamily = HindSiliguri, fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                  }
                }
                if (layer.locked) {
                  Box(
                    modifier = Modifier
                      .size(24.dp)
                      .clip(CircleShape)
                      .background(AkibukiColors.LightAmberContainer),
                    contentAlignment = Alignment.Center
                  ) {
                    Icon(Icons.Default.Lock, contentDescription = "লক করা", tint = AkibukiColors.LightAmber, modifier = Modifier.size(13.dp))
                  }
                }
                if (isSelected && layers.count { !it.isGroup } > 1 && layer.type != LayerType.BACKGROUND) {
                  Box(
                    modifier = Modifier
                      .minimumInteractiveComponentSize()
                      .size(28.dp)
                      .clip(CircleShape)
                      .background(AkibukiColors.RecordRedContainer)
                      .clickable { onDeleteLayer(layer.id) },
                    contentAlignment = Alignment.Center
                  ) {
                    Icon(Icons.Default.Delete, contentDescription = "লেয়ার মুছুন", tint = AkibukiColors.RecordRed, modifier = Modifier.size(15.dp))
                  }
                }
              }

              // Bottom Overlay: Layer Name + Badges + Record Target
              Column(
                modifier = Modifier
                  .align(Alignment.BottomCenter)
                  .fillMaxWidth()
                  .background(AkibukiColors.LightSurface.copy(alpha = 0.90f))
                  .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  if (labelColor != null) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(labelColor))
                  }
                  Text(
                    text = layer.name,
                    fontFamily = HindSiliguri,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = AkibukiColors.LightInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
                Row(
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  if (!layer.adjustment.isIdentity) {
                    Box(
                      modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(AkibukiColors.LightAmber)
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                      Text("সাজানো", fontFamily = HindSiliguri, fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                  }
                  if (layer.blendMode != LayerBlendMode.NORMAL) {
                    Box(
                      modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(AkibukiColors.LightPrimary)
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                      Text(blendModeBangla(layer.blendMode), fontFamily = HindSiliguri, fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                  }
                  Box(
                    modifier = Modifier
                      .minimumInteractiveComponentSize()
                      .clip(RoundedCornerShape(6.dp))
                      .background(if (isRecTarget) AkibukiColors.RecordRed else AkibukiColors.RecordRedContainer)
                      .clickable { onSetRecTarget(layer.id) }
                      .padding(horizontal = 8.dp, vertical = 2.dp)
                  ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                      Box(
                        modifier = Modifier
                          .size(6.dp)
                          .clip(CircleShape)
                          .background(if (isRecTarget) Color.White else AkibukiColors.RecordRed)
                      )
                      Text(
                        text = if (isRecTarget) "রেকর্ড লেয়ার" else "রেকর্ডে সেট",
                        fontFamily = HindSiliguri,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isRecTarget) Color.White else AkibukiColors.RecordRed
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

    // 4. Bottom Color Wheel Button
    Box(
      modifier = Modifier
        .padding(bottom = 10.dp)
        .minimumInteractiveComponentSize()
        .size(40.dp)
        .clip(CircleShape)
        .background(
          Brush.sweepGradient(
            listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
          )
        )
        .border(2.dp, AkibukiColors.LightSurface, CircleShape)
        .clickable(onClick = onColorWheelClick),
      contentAlignment = Alignment.Center
    ) {
      Box(
        modifier = Modifier
          .size(18.dp)
          .clip(CircleShape)
          .background(AkibukiColors.LightSurface)
      )
    }
  }

  renameTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      containerColor = AkibukiColors.LightSurface,
      shape = AkibukiRadii.Card,
      title = {
        Text(
          "লেয়ারের নাম বদলান",
          fontFamily = HindSiliguri,
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk
        )
      },
      text = {
        OutlinedTextField(
          value = renameDraft,
          onValueChange = { renameDraft = it },
          singleLine = true,
          label = { Text("লেয়ারের নাম", fontFamily = HindSiliguri, fontSize = 12.sp) },
          shape = AkibukiRadii.Chip,
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = AkibukiColors.LightPrimary,
            focusedLabelColor = AkibukiColors.LightPrimary,
            cursorColor = AkibukiColors.LightPrimary
          ),
          modifier = Modifier.fillMaxWidth()
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onRenameLayer(target.id, renameDraft.trim().ifBlank { target.name })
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

  // Long-press Color Label Picker Dialog (6 colors + none)
  labelPickerTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { labelPickerTarget = null },
      containerColor = AkibukiColors.LightSurface,
      shape = AkibukiRadii.Card,
      title = {
        Text(
          "লেবেল রঙ বাছুন",
          fontFamily = HindSiliguri,
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            target.name,
            fontFamily = HindSiliguri,
            fontSize = 13.sp,
            color = AkibukiColors.LightSecondary
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
          ) {
            LayerLabelColor.entries.forEach { label ->
              val selected = target.labelColorHex == label.argbHex
              Box(
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .size(34.dp)
                  .clip(CircleShape)
                  .background(label.composeColor ?: AkibukiColors.LightSurfaceSoft)
                  .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) AkibukiColors.LightInk else AkibukiColors.LightBorder,
                    shape = CircleShape
                  )
                  .clickable {
                    onSetLabelColor(target.id, label.argbHex)
                    labelPickerTarget = null
                  },
                contentAlignment = Alignment.Center
              ) {
                if (label == LayerLabelColor.NONE) {
                  Icon(Icons.Default.Close, contentDescription = label.labelBn, tint = AkibukiColors.LightSecondary, modifier = Modifier.size(16.dp))
                }
              }
            }
          }
        }
      },
      confirmButton = {},
      dismissButton = {
        OutlinedButton(
          onClick = { labelPickerTarget = null },
          shape = AkibukiRadii.Button,
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("বন্ধ করুন", fontFamily = HindSiliguri, fontSize = 13.sp, color = AkibukiColors.LightSecondary)
        }
      }
    )
  }

  // Delete Group Choice Dialog (keep layers vs delete with layers)
  deleteGroupTarget?.let { grp ->
    val count = LayerGroupOps.childCount(layers, grp.id)
    AlertDialog(
      onDismissRequest = { deleteGroupTarget = null },
      containerColor = AkibukiColors.LightSurface,
      shape = AkibukiRadii.Card,
      title = {
        Text(
          "গ্রুপ মুছবেন?",
          fontFamily = HindSiliguri,
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk
        )
      },
      text = {
        Text(
          "“${grp.name}” গ্রুপে ${toBanglaDigits(count)}টি লেয়ার আছে। আপনি কীভাবে মুছতে চান?",
          fontFamily = HindSiliguri,
          fontSize = 14.sp,
          color = AkibukiColors.LightSecondary
        )
      },
      confirmButton = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          Button(
            onClick = {
              onDeleteGroupKeepLayers(grp.id)
              deleteGroupTarget = null
            },
            shape = AkibukiRadii.Button,
            colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
          ) {
            Text("শুধু গ্রুপ মুছুন, লেয়ার রাখুন", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold, fontSize = 13.sp)
          }
          Button(
            onClick = {
              onDeleteGroupWithLayers(grp.id)
              deleteGroupTarget = null
            },
            shape = AkibukiRadii.Button,
            colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.RecordRed),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
          ) {
            Text("লেয়ারসহ মুছুন", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold, fontSize = 13.sp)
          }
          OutlinedButton(
            onClick = { deleteGroupTarget = null },
            shape = AkibukiRadii.Button,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
          ) {
            Text("বাতিল", fontFamily = HindSiliguri, fontSize = 13.sp, color = AkibukiColors.LightSecondary)
          }
        }
      }
    )
  }

  // Move Layer Into Group Picker Dialog
  moveToGroupTarget?.let { layer ->
    AlertDialog(
      onDismissRequest = { moveToGroupTarget = null },
      containerColor = AkibukiColors.LightSurface,
      shape = AkibukiRadii.Card,
      title = {
        Text(
          "কোন গ্রুপে নেবেন?",
          fontFamily = HindSiliguri,
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          allGroups.forEach { grp ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(AkibukiRadii.Chip)
                .background(AkibukiColors.LightSurfaceSoft)
                .border(1.dp, AkibukiColors.LightBorder, AkibukiRadii.Chip)
                .clickable {
                  onMoveLayerIntoGroup(layer.id, grp.id)
                  moveToGroupTarget = null
                }
                .padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Icon(Icons.Default.Folder, contentDescription = null, tint = AkibukiColors.LightPrimary, modifier = Modifier.size(18.dp))
              Text(grp.name, fontFamily = HindSiliguri, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = AkibukiColors.LightInk)
            }
          }
        }
      },
      confirmButton = {},
      dismissButton = {
        OutlinedButton(
          onClick = { moveToGroupTarget = null },
          shape = AkibukiRadii.Button,
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("বাতিল", fontFamily = HindSiliguri, fontSize = 13.sp, color = AkibukiColors.LightSecondary)
        }
      }
    )
  }
}

@Composable
private fun SmallLayerActionIcon(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  contentDescription: String,
  enabled: Boolean,
  tint: Color,
  onClick: () -> Unit
) {
  Box(
    modifier = Modifier
      .minimumInteractiveComponentSize()
      .size(38.dp)
      .clip(AkibukiRadii.Chip)
      .background(if (enabled) tint.copy(alpha = 0.12f) else AkibukiColors.LightSurfaceSoft)
      .clickable(enabled = enabled, onClick = onClick),
    contentAlignment = Alignment.Center
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = if (enabled) tint else AkibukiColors.LightBorder,
      modifier = Modifier.size(18.dp)
    )
  }
}

private fun blendModeBangla(mode: LayerBlendMode): String {
  return when (mode) {
    LayerBlendMode.NORMAL -> "স্বাভাবিক"
    LayerBlendMode.MULTIPLY -> "গাঢ়"
    LayerBlendMode.SCREEN -> "উজ্জ্বল"
    LayerBlendMode.OVERLAY -> "মিশ্রণ"
    LayerBlendMode.DARKEN -> "কালচে"
    LayerBlendMode.LIGHTEN -> "ফর্সা"
  }
}
