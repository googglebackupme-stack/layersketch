package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreHoriz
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
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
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
import kotlin.math.abs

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
  var isMoreSheetOpen by remember { mutableStateOf(false) }

  var draggedLayerId by remember { mutableStateOf<String?>(null) }
  var dragOffsetY by remember { mutableFloatStateOf(0f) }
  val rowPitchPx = with(LocalDensity.current) { 56.dp.toPx() }

  val allGroups = remember(layers) { layers.filter { it.isGroup } }
  val visibleRows = remember(layers) { LayerGroupOps.visiblePanelRows(layers) }
  val listState = rememberLazyListState()

  // Keep selected layer visible whenever selection changes or layer is reordered
  LaunchedEffect(activeLayerId, visibleRows.size) {
    val idx = visibleRows.indexOfFirst { it.id == activeLayerId }
    if (idx >= 0) {
      val info = listState.layoutInfo
      val isVisible = info.visibleItemsInfo.any { it.index == idx }
      if (!isVisible) {
        listState.animateScrollToItem(idx)
      }
    }
  }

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
  val canDeleteSelected = activeLayer != null && (
    activeLayer.isGroup ||
      (activeLayer.type != LayerType.BACKGROUND && layers.count { !it.isGroup } > 1)
    )

  val moveUpCallback by rememberUpdatedState(onMoveLayerUp)
  val moveDownCallback by rememberUpdatedState(onMoveLayerDown)

  Box(
    modifier = modifier
      .fillMaxHeight()
      .zIndex(35f)
      .shadow(elevation = 8.dp)
      .background(AkibukiColors.LightBackground)
      .border(1.dp, AkibukiColors.LightBorder)
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .navigationBarsPadding()
    ) {
      // 1. Compact Header (~48dp)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .background(AkibukiColors.LightSurface)
          .padding(start = 12.dp, end = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.weight(1f)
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
            color = AkibukiColors.LightInk,
            maxLines = 1
          )
        }

        IconButton(
          onClick = onClose,
          modifier = Modifier.testTag("layer_panel_close_btn")
        ) {
          Icon(
            imageVector = Icons.Default.Close,
            contentDescription = "লেয়ার বন্ধ করুন",
            tint = AkibukiColors.LightSecondary,
            modifier = Modifier.size(20.dp)
          )
        }
      }

      HorizontalDivider(color = AkibukiColors.LightBorder)

      // 2. Compact Add Action Row (~56dp total with 48dp touch targets)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(AkibukiColors.LightBackground)
          .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        CompactAddChip(
          label = "লেয়ার",
          icon = Icons.Default.Add,
          contentDesc = "নতুন লেয়ার",
          bg = AkibukiColors.LightPrimaryContainer,
          borderColor = AkibukiColors.LightPrimary.copy(alpha = 0.4f),
          tint = AkibukiColors.LightPrimary,
          tag = "layer_add_btn",
          onClick = onAddLayer,
          modifier = Modifier.weight(1f)
        )
        CompactAddChip(
          label = "গ্রুপ",
          icon = Icons.Default.CreateNewFolder,
          contentDesc = "নতুন গ্রুপ",
          bg = AkibukiColors.LightSurface,
          borderColor = AkibukiColors.LightBorder,
          tint = AkibukiColors.LightInk,
          tag = "layer_add_group_btn",
          onClick = onCreateGroup,
          modifier = Modifier.weight(1f)
        )
        CompactAddChip(
          label = "ছবি",
          icon = Icons.Default.AddPhotoAlternate,
          contentDesc = "ছবি যোগ করুন",
          bg = AkibukiColors.LightAmberContainer,
          borderColor = AkibukiColors.LightAmber.copy(alpha = 0.4f),
          tint = AkibukiColors.LightAmber,
          tag = "layer_add_image_btn",
          onClick = onAddImageLayer,
          modifier = Modifier.weight(1f)
        )
      }

      HorizontalDivider(color = AkibukiColors.LightBorder)

      // 3. PRIMARY AREA: Independently Scrolling Layer List (weight 1f)
      LazyColumn(
        state = listState,
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .testTag("layer_list_lazy_column"),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        itemsIndexed(visibleRows, key = { _, l -> l.id }) { _, layer ->
          val isSelected = layer.id == activeLayerId
          val isRecTarget = layer.id == recTargetLayerId
          val isChild = layer.parentGroupId != null
          val isDragging = draggedLayerId == layer.id
          val labelColor = LayerLabelColor.fromHex(layer.labelColorHex).composeColor
          val kidCount = if (layer.isGroup) LayerGroupOps.childCount(layers, layer.id) else 0
          val canDrag = layer.type != LayerType.BACKGROUND

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(start = if (isChild) 12.dp else 0.dp)
              .zIndex(if (isDragging) 10f else 0f)
              .graphicsLayer {
                translationY = if (isDragging) dragOffsetY else 0f
                shadowElevation = if (isDragging) 12f else 0f
              },
            verticalAlignment = Alignment.CenterVertically
          ) {
            if (isChild) {
              Box(
                modifier = Modifier
                  .width(3.dp)
                  .height(44.dp)
                  .clip(RoundedCornerShape(2.dp))
                  .background(labelColor ?: AkibukiColors.LightPrimary.copy(alpha = 0.45f))
              )
              Spacer(Modifier.width(4.dp))
            }

            Row(
              modifier = Modifier
                .weight(1f)
                .height(52.dp)
                .clip(AkibukiRadii.Chip)
                .background(
                  when {
                    isSelected -> AkibukiColors.LightPrimaryContainer
                    layer.isGroup -> AkibukiColors.LightSurfaceSoft
                    else -> AkibukiColors.LightSurface
                  }
                )
                .border(
                  width = if (isSelected || isDragging) 2.dp else 1.dp,
                  color = when {
                    isDragging -> AkibukiColors.LightAmber
                    isSelected -> AkibukiColors.LightPrimary
                    else -> AkibukiColors.LightBorder
                  },
                  shape = AkibukiRadii.Chip
                )
                .combinedClickable(
                  onClick = { onSelectLayer(layer.id) },
                  onLongClick = { labelPickerTarget = layer }
                ),
              verticalAlignment = Alignment.CenterVertically
            ) {
              // Optional color label strip on left edge
              if (labelColor != null && !isChild) {
                Box(
                  modifier = Modifier
                    .width(4.dp)
                    .height(34.dp)
                    .padding(start = 1.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(labelColor)
                )
              }

              // Drag handle (48dp touch height, slim horizontal slot)
              if (canDrag) {
                Box(
                  modifier = Modifier
                    .width(26.dp)
                    .fillMaxHeight()
                    .pointerInput(layer.id) {
                      detectDragGestures(
                        onDragStart = {
                          onSelectLayer(layer.id)
                          draggedLayerId = layer.id
                          dragOffsetY = 0f
                        },
                        onDragEnd = {
                          draggedLayerId = null
                          dragOffsetY = 0f
                        },
                        onDragCancel = {
                          draggedLayerId = null
                          dragOffsetY = 0f
                        },
                        onDrag = { change, dragAmount ->
                          change.consume()
                          dragOffsetY += dragAmount.y
                          while (dragOffsetY <= -rowPitchPx) {
                            moveUpCallback(layer.id)
                            dragOffsetY += rowPitchPx
                          }
                          while (dragOffsetY >= rowPitchPx) {
                            moveDownCallback(layer.id)
                            dragOffsetY -= rowPitchPx
                          }
                        }
                      )
                    },
                  contentAlignment = Alignment.Center
                ) {
                  Icon(
                    imageVector = Icons.Default.DragHandle,
                    contentDescription = "ক্রম বদলাতে টেনে আনুন",
                    tint = if (isDragging) AkibukiColors.LightPrimary else AkibukiColors.LightSecondary.copy(alpha = 0.7f),
                    modifier = Modifier.size(16.dp)
                  )
                }
              } else {
                Spacer(Modifier.width(8.dp))
              }

              // Expand/Collapse toggle for group rows
              if (layer.isGroup) {
                Box(
                  modifier = Modifier
                    .size(32.dp)
                    .minimumInteractiveComponentSize()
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
              }

              // Compact 36dp Thumbnail
              LayerRowThumbnail(layer = layer, labelColor = labelColor)

              Spacer(Modifier.width(8.dp))

              // Layer name + compact metadata row
              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  if (labelColor != null) {
                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(labelColor))
                  }
                  Text(
                    text = if (layer.isGroup) "${layer.name} (${toBanglaDigits(kidCount)})" else layer.name,
                    fontFamily = HindSiliguri,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    color = AkibukiColors.LightInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                  )
                  if (layer.locked) {
                    Icon(
                      imageVector = Icons.Default.Lock,
                      contentDescription = "লক করা",
                      tint = AkibukiColors.LightAmber,
                      modifier = Modifier.size(13.dp)
                    )
                  }
                }

                // Compact status line (only non-default indicators + rec dot)
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  if (isRecTarget) {
                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(AkibukiColors.RecordRed))
                    Text("রেকর্ড", fontFamily = HindSiliguri, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.RecordRed)
                  } else {
                    Text(
                      text = "${toBanglaDigits((layer.opacity * 100).toInt())}%",
                      fontFamily = HindSiliguri,
                      fontSize = 11.sp,
                      color = AkibukiColors.LightSecondary
                    )
                  }
                  if (layer.blendMode != LayerBlendMode.NORMAL) {
                    Text(
                      text = blendModeBangla(layer.blendMode),
                      fontFamily = HindSiliguri,
                      fontSize = 11.sp,
                      fontWeight = FontWeight.SemiBold,
                      color = AkibukiColors.LightPrimary,
                      maxLines = 1
                    )
                  }
                  if (layer.isAlphaLocked) {
                    Text("আলফা", fontFamily = HindSiliguri, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightAmber)
                  }
                  if (layer.isClippingMask) {
                    Text("ক্লিপ", fontFamily = HindSiliguri, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightPrimary)
                  }
                  if (!layer.adjustment.isIdentity) {
                    Text("সাজানো", fontFamily = HindSiliguri, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightAmber)
                  }
                  if (layer.isTracingReference) {
                    Text("রেফ", fontFamily = HindSiliguri, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightAmber)
                  }
                }
              }

              // Visibility eye button (48dp touch target)
              IconButton(
                onClick = { onToggleVisibility(layer.id) },
                modifier = Modifier.size(48.dp)
              ) {
                Icon(
                  imageVector = if (layer.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                  contentDescription = if (layer.visible) "লেয়ার লুকান" else "লেয়ার দেখান",
                  tint = if (layer.visible) AkibukiColors.LightInk else AkibukiColors.LightSecondary.copy(alpha = 0.6f),
                  modifier = Modifier.size(18.dp)
                )
              }
            }
          }
        }
      }

      HorizontalDivider(color = AkibukiColors.LightBorder)

      // 4. COMPACT SELECTED-LAYER BAR PINNED AT THE BOTTOM (~74dp)
      if (activeLayer != null) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .background(AkibukiColors.LightSurface)
            .pointerInput(activeLayer.id) {
              var accY = 0f
              detectVerticalDragGestures(
                onDragStart = { accY = 0f },
                onVerticalDrag = { _, dragAmount ->
                  accY += dragAmount
                  if (accY < -36f && !isMoreSheetOpen) {
                    isMoreSheetOpen = true
                    accY = 0f
                  }
                }
              )
            }
            .testTag("layer_compact_bottom_bar")
        ) {
          // Tiny swipe indicator + selected layer name + mini color wheel trigger
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .height(26.dp)
              .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.weight(1f)
            ) {
              Box(
                modifier = Modifier
                  .width(20.dp)
                  .height(3.dp)
                  .clip(RoundedCornerShape(2.dp))
                  .background(AkibukiColors.LightBorder)
              )
              Text(
                text = "${activeLayer.name} • ${toBanglaDigits((activeLayer.opacity * 100).toInt())}%",
                fontFamily = HindSiliguri,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = AkibukiColors.LightInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            Box(
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(22.dp)
                .clip(CircleShape)
                .background(
                  Brush.sweepGradient(
                    listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                  )
                )
                .border(1.dp, AkibukiColors.LightBorder, CircleShape)
                .clickable(onClick = onColorWheelClick),
              contentAlignment = Alignment.Center
            ) {
              Box(
                modifier = Modifier
                  .size(8.dp)
                  .clip(CircleShape)
                  .background(AkibukiColors.LightSurface)
              )
            }
          }

          // One row of 48dp icon buttons + pinned "আরও" button
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(
              modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
              verticalAlignment = Alignment.CenterVertically
            ) {
              CompactBarIcon(
                icon = Icons.Default.ArrowUpward,
                contentDescription = "উপরে নিন",
                enabled = canMoveUp,
                tint = AkibukiColors.LightPrimary,
                onClick = { onMoveLayerUp(activeLayer.id) }
              )
              CompactBarIcon(
                icon = Icons.Default.ArrowDownward,
                contentDescription = "নিচে নিন",
                enabled = canMoveDown,
                tint = AkibukiColors.LightPrimary,
                onClick = { onMoveLayerDown(activeLayer.id) }
              )
              CompactBarIcon(
                icon = Icons.Default.Edit,
                contentDescription = "নাম বদলান",
                enabled = true,
                tint = AkibukiColors.LightInk,
                onClick = {
                  renameTarget = activeLayer
                  renameDraft = activeLayer.name
                }
              )
              CompactBarIcon(
                icon = Icons.Default.ContentCopy,
                contentDescription = if (activeLayer.isGroup) "গ্রুপ কপি করুন" else "কপি করুন",
                enabled = activeLayer.type != LayerType.BACKGROUND,
                tint = AkibukiColors.LightPrimary,
                onClick = {
                  if (activeLayer.isGroup) onDuplicateGroup(activeLayer.id) else onDuplicateLayer(activeLayer.id)
                }
              )
              CompactBarIcon(
                icon = if (activeLayer.locked) Icons.Default.Lock else Icons.Default.LockOpen,
                contentDescription = if (activeLayer.locked) "লক খুলুন" else "লক করুন",
                enabled = activeLayer.type != LayerType.BACKGROUND,
                tint = if (activeLayer.locked) AkibukiColors.LightAmber else AkibukiColors.LightSecondary,
                onClick = { onToggleLayerLock(activeLayer.id) }
              )
              CompactBarIcon(
                icon = Icons.Default.Delete,
                contentDescription = if (activeLayer.isGroup) "গ্রুপ মুছুন" else "লেয়ার মুছুন",
                enabled = canDeleteSelected,
                tint = AkibukiColors.RecordRed,
                onClick = {
                  if (activeLayer.isGroup) deleteGroupTarget = activeLayer else onDeleteLayer(activeLayer.id)
                }
              )
            }

            // Pinned "আরও" button (always reachable without horizontal scrolling)
            Row(
              modifier = Modifier
                .heightIn(min = 48.dp)
                .padding(end = 4.dp)
                .clip(AkibukiRadii.Chip)
                .background(if (isMoreSheetOpen) AkibukiColors.LightPrimary else AkibukiColors.LightPrimaryContainer)
                .clickable { isMoreSheetOpen = !isMoreSheetOpen }
                .padding(horizontal = 10.dp)
                .testTag("layer_more_options_btn"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
              Icon(
                imageVector = Icons.Default.MoreHoriz,
                contentDescription = "আরও লেয়ার অপশন",
                tint = if (isMoreSheetOpen) Color.White else AkibukiColors.LightPrimary,
                modifier = Modifier.size(16.dp)
              )
              Text(
                text = "আরও",
                fontFamily = HindSiliguri,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (isMoreSheetOpen) Color.White else AkibukiColors.LightPrimary,
                maxLines = 1
              )
            }
          }
        }
      }
    }

    // Dismissible overlay backdrop when secondary sheet is expanded
    AnimatedVisibility(
      visible = isMoreSheetOpen && activeLayer != null,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.fillMaxSize().zIndex(40f)
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color.Black.copy(alpha = 0.28f))
          .clickable { isMoreSheetOpen = false }
      )
    }

    // Expandable Secondary Controls Sheet (overlaid at bottom; dismissing restores full list height)
    AnimatedVisibility(
      visible = isMoreSheetOpen && activeLayer != null,
      enter = slideInVertically(initialOffsetY = { it }),
      exit = slideOutVertically(targetOffsetY = { it }),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .navigationBarsPadding()
        .zIndex(45f)
        .pointerInput(Unit) {
          var accY = 0f
          detectVerticalDragGestures(
            onDragStart = { accY = 0f },
            onVerticalDrag = { _, dragAmount ->
              accY += dragAmount
              if (accY > 60f) {
                isMoreSheetOpen = false
                accY = 0f
              }
            }
          )
        }
    ) {
      activeLayer?.let { layer ->
        LayerPanelSecondarySheet(
          activeLayer = layer,
          layers = layers,
          allGroups = allGroups,
          canMergeDown = canMergeDown,
          isRecTarget = layer.id == recTargetLayerId,
          onSetRecTarget = onSetRecTarget,
          onUpdateOpacity = onUpdateOpacity,
          onUpdateBlendMode = onUpdateBlendMode,
          onToggleAlphaLock = onToggleAlphaLock,
          onToggleClippingMask = onToggleClippingMask,
          onOpenLayerAdjustment = onOpenLayerAdjustment,
          onSetLabelColor = onSetLabelColor,
          onMergeLayerDown = onMergeLayerDown,
          onMergeGroup = onMergeGroup,
          onMoveLayerOutOfGroup = onMoveLayerOutOfGroup,
          onOpenMoveToGroupPicker = { moveToGroupTarget = it },
          onSelectBackgroundColor = onSelectBackgroundColor,
          onTransformImageLayer = onTransformImageLayer,
          onToggleIncludeRefInExport = onToggleIncludeRefInExport,
          onColorWheelClick = onColorWheelClick,
          onDismiss = { isMoreSheetOpen = false }
        )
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
          Text(target.name, fontFamily = HindSiliguri, fontSize = 13.sp, color = AkibukiColors.LightSecondary)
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

  // Delete Group Choice Dialog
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
private fun CompactAddChip(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  contentDesc: String,
  bg: Color,
  borderColor: Color,
  tint: Color,
  tag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  Row(
    modifier = modifier
      .height(48.dp)
      .clip(AkibukiRadii.Chip)
      .background(bg)
      .border(1.dp, borderColor, AkibukiRadii.Chip)
      .clickable(onClick = onClick)
      .testTag(tag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center
  ) {
    Icon(icon, contentDescription = contentDesc, tint = tint, modifier = Modifier.size(15.dp))
    Spacer(modifier = Modifier.width(3.dp))
    Text(
      text = label,
      fontFamily = HindSiliguri,
      fontSize = 11.sp,
      fontWeight = FontWeight.Bold,
      color = tint,
      maxLines = 1
    )
  }
}

@Composable
private fun LayerRowThumbnail(
  layer: Layer,
  labelColor: Color?
) {
  Box(
    modifier = Modifier
      .size(36.dp)
      .clip(RoundedCornerShape(8.dp))
      .background(
        when {
          layer.isGroup -> AkibukiColors.LightPrimaryContainer
          layer.type == LayerType.BACKGROUND -> layer.backgroundColor
          else -> Color.White
        }
      )
      .border(1.dp, AkibukiColors.LightBorder, RoundedCornerShape(8.dp)),
    contentAlignment = Alignment.Center
  ) {
    when {
      layer.isGroup -> {
        Icon(
          imageVector = Icons.Default.Folder,
          contentDescription = "গ্রুপ",
          tint = labelColor ?: AkibukiColors.LightPrimary,
          modifier = Modifier.size(20.dp)
        )
      }
      layer.type == LayerType.IMAGE && layer.imageBitmap != null -> {
        Image(
          bitmap = layer.imageBitmap!!,
          contentDescription = layer.name,
          modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(7.dp)),
          contentScale = ContentScale.Crop
        )
      }
      layer.type == LayerType.DRAWING -> {
        Canvas(modifier = Modifier.fillMaxSize().padding(2.dp)) {
          val scale = size.width / 1080f
          for (stroke in layer.strokes.take(80)) {
            if (stroke.points.size > 1) {
              val path = Path()
              path.moveTo(stroke.points[0].offset.x * scale, stroke.points[0].offset.y * scale)
              for (p in stroke.points) {
                path.lineTo(p.offset.x * scale, p.offset.y * scale)
              }
              drawPath(
                path = path,
                color = if (stroke.isEraser) Color.White else stroke.color,
                style = Stroke(width = (stroke.width * scale * 2.2f).coerceAtLeast(1.0f), cap = StrokeCap.Round)
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CompactBarIcon(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  contentDescription: String,
  enabled: Boolean,
  tint: Color,
  onClick: () -> Unit
) {
  IconButton(
    onClick = onClick,
    enabled = enabled,
    modifier = Modifier.size(48.dp)
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = if (enabled) tint else AkibukiColors.LightBorder,
      modifier = Modifier.size(19.dp)
    )
  }
}
