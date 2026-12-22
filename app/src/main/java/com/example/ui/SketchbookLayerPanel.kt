package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.model.LayerType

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
  onClose: () -> Unit = {}
) {
  val activeIndex = layers.indexOfFirst { it.id == activeLayerId }
  val activeLayer = if (activeIndex >= 0) layers[activeIndex] else null
  var renameTarget by remember { mutableStateOf<Layer?>(null) }
  var renameDraft by remember { mutableStateOf("") }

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
    Color(0xFFFFFDF0), // Warm Cream
    Color(0xFFF5EBE1), // Parchment / Kraft
    Color(0xFFE2E8F0), // Muted Grey
    Color(0xFF1E293B), // Charcoal Dark
    Color(0xFF0F172A)  // Deep Midnight
  )

  Column(
    modifier = modifier
      .width(196.dp)
      .fillMaxHeight()
      .zIndex(35f)
      .shadow(elevation = 10.dp)
      .background(Color.White)
      .border(1.dp, Color(0xFFCBD5E1)),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    // 0. Header
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(44.dp)
        .background(Color(0xFF0F172A))
        .padding(horizontal = 8.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
      ) {
        Icon(
          imageVector = Icons.Default.Layers,
          contentDescription = "Layers",
          tint = Color(0xFF38BDF8),
          modifier = Modifier.size(17.dp)
        )
        Text(
          text = "Layers (${layers.size})",
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          color = Color.White
        )
      }

      IconButton(onClick = onClose) {
        Icon(
          imageVector = Icons.Default.Close,
          contentDescription = "Close Layers",
          tint = Color(0xFFE2E8F0),
          modifier = Modifier.size(18.dp)
        )
      }
    }

    // 1. Add Actions (+ Layer, + Photo)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .background(Color(0xFFF8FAFC))
        .padding(horizontal = 6.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Box(
        modifier = Modifier
          .weight(1f)
          .heightIn(min = 34.dp)
          .clip(RoundedCornerShape(6.dp))
          .background(Color(0xFFEFF6FF))
          .border(1.dp, Color(0xFFBFDBFE), RoundedCornerShape(6.dp))
          .clickable(onClick = onAddLayer),
        contentAlignment = Alignment.Center
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
          Icon(Icons.Default.Add, contentDescription = "Add Layer", tint = Color(0xFF007ACC), modifier = Modifier.size(14.dp))
          Text("লেয়ার", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF007ACC))
        }
      }

      Box(
        modifier = Modifier
          .weight(1f)
          .heightIn(min = 34.dp)
          .clip(RoundedCornerShape(6.dp))
          .background(Color(0xFFF0FDF4))
          .border(1.dp, Color(0xFFBBF7D0), RoundedCornerShape(6.dp))
          .clickable(onClick = onAddImageLayer),
        contentAlignment = Alignment.Center
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
          Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Add Photo", tint = Color(0xFF16A34A), modifier = Modifier.size(13.dp))
          Text("ছবি", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF16A34A))
        }
      }
    }

    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFE5E7EB)))

    // 2. Active Layer Controls (Opacity, Blend Mode, Reorder, Rename, Duplicate, Lock, Merge Down)
    if (activeLayer != null) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .background(Color(0xFFF8FAFC))
          .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        // Active Layer Name + Quick Actions Row
        Text(
          text = activeLayer.name,
          fontSize = 9.5.sp,
          fontWeight = FontWeight.Bold,
          color = Color(0xFF0F172A),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )

        // Pro action bar: Up, Down, Rename, Duplicate, Lock, Merge Down
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          SmallLayerActionIcon(
            icon = Icons.Default.ArrowUpward,
            contentDescription = "Move Layer Up",
            enabled = canMoveUp,
            tint = Color(0xFF0284C7),
            onClick = { onMoveLayerUp(activeLayer.id) }
          )
          SmallLayerActionIcon(
            icon = Icons.Default.ArrowDownward,
            contentDescription = "Move Layer Down",
            enabled = canMoveDown,
            tint = Color(0xFF0284C7),
            onClick = { onMoveLayerDown(activeLayer.id) }
          )
          SmallLayerActionIcon(
            icon = Icons.Default.Edit,
            contentDescription = "Rename Layer",
            enabled = true,
            tint = Color(0xFF475569),
            onClick = {
              renameTarget = activeLayer
              renameDraft = activeLayer.name
            }
          )
          SmallLayerActionIcon(
            icon = Icons.Default.ContentCopy,
            contentDescription = "Duplicate Layer",
            enabled = activeLayer.type != LayerType.BACKGROUND,
            tint = Color(0xFF059669),
            onClick = { onDuplicateLayer(activeLayer.id) }
          )
          SmallLayerActionIcon(
            icon = if (activeLayer.locked) Icons.Default.Lock else Icons.Default.LockOpen,
            contentDescription = if (activeLayer.locked) "Unlock Layer" else "Lock Layer",
            enabled = activeLayer.type != LayerType.BACKGROUND,
            tint = if (activeLayer.locked) Color(0xFFD97706) else Color(0xFF64748B),
            onClick = { onToggleLayerLock(activeLayer.id) }
          )
          SmallLayerActionIcon(
            icon = Icons.Default.MergeType,
            contentDescription = "Merge Down",
            enabled = canMergeDown,
            tint = Color(0xFF7C3AED),
            onClick = { onMergeLayerDown(activeLayer.id) }
          )
        }

        // Opacity Slider
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("অপাসিটি", fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF64748B))
          Text("${(activeLayer.opacity * 100).toInt()}%", fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF007ACC))
        }
        Slider(
          value = activeLayer.opacity,
          onValueChange = { onUpdateOpacity(activeLayer.id, it) },
          valueRange = 0.05f..1.0f,
          colors = SliderDefaults.colors(thumbColor = Color(0xFF007ACC), activeTrackColor = Color(0xFF007ACC)),
          modifier = Modifier.fillMaxWidth().height(18.dp)
        )

        // Blend Mode Selector Chips (for non-background layers)
        if (activeLayer.type != LayerType.BACKGROUND) {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
          ) {
            LayerBlendMode.values().forEach { mode ->
              val selected = activeLayer.blendMode == mode
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(4.dp))
                  .background(if (selected) Color(0xFF0F172A) else Color.White)
                  .border(
                    width = 1.dp,
                    color = if (selected) Color(0xFF0F172A) else Color(0xFFCBD5E1),
                    shape = RoundedCornerShape(4.dp)
                  )
                  .clickable { onUpdateBlendMode(activeLayer.id, mode) }
                  .padding(horizontal = 5.dp, vertical = 3.dp),
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = mode.shortLabel,
                  fontSize = 7.8.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (selected) Color.White else Color(0xFF334155)
                )
              }
            }
          }
        }

        // Alpha Lock & Clipping Mask Chips for Active Drawing Layer
        if (activeLayer.type == LayerType.DRAWING) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            Box(
              modifier = Modifier
                .weight(1f)
                .height(24.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(if (activeLayer.isAlphaLocked) Color(0xFFFEF3C7) else Color(0xFFF1F5F9))
                .border(
                  width = 1.dp,
                  color = if (activeLayer.isAlphaLocked) Color(0xFFD97706) else Color(0xFFCBD5E1),
                  shape = RoundedCornerShape(4.dp)
                )
                .clickable { onToggleAlphaLock(activeLayer.id) },
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = if (activeLayer.isAlphaLocked) "🔒 Alpha" else "Alpha",
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                color = if (activeLayer.isAlphaLocked) Color(0xFFB45309) else Color(0xFF475569)
              )
            }

            Box(
              modifier = Modifier
                .weight(1f)
                .height(24.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(if (activeLayer.isClippingMask) Color(0xFFEDE9FE) else Color(0xFFF1F5F9))
                .border(
                  width = 1.dp,
                  color = if (activeLayer.isClippingMask) Color(0xFF7C3AED) else Color(0xFFCBD5E1),
                  shape = RoundedCornerShape(4.dp)
                )
                .clickable { onToggleClippingMask(activeLayer.id) },
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = if (activeLayer.isClippingMask) "✂️ Mask" else "Clip",
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                color = if (activeLayer.isClippingMask) Color(0xFF6D28D9) else Color(0xFF475569)
              )
            }
          }
        }
      }

      if (activeLayer.type == LayerType.BACKGROUND) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFFF1F5F9))
            .padding(horizontal = 4.dp, vertical = 4.dp),
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          Text("Paper Color", fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569))
          Spacer(modifier = Modifier.height(3.dp))
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            bgColors.forEach { color ->
              Box(
                modifier = Modifier
                  .size(18.dp)
                  .clip(CircleShape)
                  .background(color)
                  .border(1.dp, Color(0xFF94A3B8), CircleShape)
                  .clickable { onSelectBackgroundColor(color) }
              )
            }
          }
        }
      }

      if (activeLayer.type == LayerType.IMAGE) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFFEFF6FF))
            .clickable(onClick = onTransformImageLayer)
            .padding(vertical = 4.dp),
          contentAlignment = Alignment.Center
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(Icons.Default.Transform, contentDescription = "Transform", tint = Color(0xFF007ACC), modifier = Modifier.size(12.dp))
            Text("Transform / ছবি মুভ", fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF007ACC))
          }
        }
      }
    }

    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFE5E7EB)))

    // 3. Layer Cards Stack
    LazyColumn(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .padding(horizontal = 4.dp, vertical = 4.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      itemsIndexed(layers, key = { _, l -> l.id }) { _, layer ->
        val isSelected = layer.id == activeLayerId
        val isRecTarget = layer.id == recTargetLayerId

        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(94.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (layer.type == LayerType.BACKGROUND) layer.backgroundColor else Color.White)
            .border(
              width = if (isSelected) 2.5.dp else 1.dp,
              color = if (isSelected) Color(0xFF007ACC) else Color(0xFFE5E7EB),
              shape = RoundedCornerShape(6.dp)
            )
            .clickable { onSelectLayer(layer.id) }
        ) {
          if (layer.type == LayerType.IMAGE && layer.imageBitmap != null) {
            Image(
              bitmap = layer.imageBitmap!!,
              contentDescription = layer.name,
              modifier = Modifier.fillMaxSize().padding(3.dp).clip(RoundedCornerShape(3.dp)),
              contentScale = ContentScale.Crop
            )
          } else {
            Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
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

          // Top-Left Visibility Icon
          Box(
            modifier = Modifier
              .align(Alignment.TopStart)
              .padding(3.dp)
              .size(22.dp)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.85f))
              .clickable { onToggleVisibility(layer.id) },
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = if (layer.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
              contentDescription = "Toggle Visibility",
              tint = if (layer.visible) Color(0xFF1E293B) else Color(0xFF94A3B8),
              modifier = Modifier.size(13.dp)
            )
          }

          // Top-Right Delete & Lock indicators
          Row(
            modifier = Modifier.align(Alignment.TopEnd).padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            if (layer.locked) {
              Box(
                modifier = Modifier
                  .size(18.dp)
                  .clip(CircleShape)
                  .background(Color(0xFFFEF3C7)),
                contentAlignment = Alignment.Center
              ) {
                Icon(Icons.Default.Lock, contentDescription = "Locked", tint = Color(0xFFB45309), modifier = Modifier.size(11.dp))
              }
            }
            if (isSelected && layers.size > 1 && layer.type != LayerType.BACKGROUND) {
              Box(
                modifier = Modifier
                  .size(20.dp)
                  .clip(CircleShape)
                  .background(Color(0xFFFEE2E2))
                  .clickable { onDeleteLayer(layer.id) },
                contentAlignment = Alignment.Center
              ) {
                Icon(Icons.Default.Delete, contentDescription = "Delete Layer", tint = Color(0xFFDC2626), modifier = Modifier.size(12.dp))
              }
            }
          }

          // Bottom Overlay: Layer Name + Blend Badge + REC Badge
          Column(
            modifier = Modifier
              .align(Alignment.BottomCenter)
              .fillMaxWidth()
              .background(Color(0xB8FFFFFF))
              .padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            Text(
              text = layer.name,
              fontSize = 7.8.sp,
              fontWeight = FontWeight.Bold,
              color = Color(0xFF0F172A),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Row(
              horizontalArrangement = Arrangement.spacedBy(3.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              if (layer.blendMode != LayerBlendMode.NORMAL) {
                Box(
                  modifier = Modifier
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color(0xFF0F172A))
                    .padding(horizontal = 3.dp, vertical = 0.5.dp)
                ) {
                  Text(layer.blendMode.shortLabel, fontSize = 6.5.sp, color = Color.White, fontWeight = FontWeight.Bold)
                }
              }
              if (layer.isAlphaLocked) {
                Text("α", fontSize = 7.5.sp, color = Color(0xFFB45309), fontWeight = FontWeight.ExtraBold)
              }
              if (layer.isClippingMask) {
                Text("✂", fontSize = 7.sp)
              }
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(3.dp))
                  .background(if (isRecTarget) Color(0xFFDC2626) else Color(0x22DC2626))
                  .clickable { onSetRecTarget(layer.id) }
                  .padding(horizontal = 4.dp, vertical = 1.dp)
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                  Box(
                    modifier = Modifier
                      .size(4.5.dp)
                      .clip(CircleShape)
                      .background(if (isRecTarget) Color.White else Color(0xFFDC2626))
                  )
                  Text(
                    text = if (isRecTarget) "REC" else "Set REC",
                    fontSize = 7.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isRecTarget) Color.White else Color(0xFFDC2626)
                  )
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
        .minimumInteractiveComponentSize()
        .padding(bottom = 6.dp)
        .size(34.dp)
        .clip(CircleShape)
        .background(
          Brush.sweepGradient(
            listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
          )
        )
        .clickable(onClick = onColorWheelClick),
      contentAlignment = Alignment.Center
    ) {
      Box(
        modifier = Modifier
          .size(16.dp)
          .clip(CircleShape)
          .background(Color.White)
      )
    }
  }

  renameTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      title = { Text("Rename Layer / লেয়ারের নাম", fontSize = 14.sp, fontWeight = FontWeight.Bold) },
      text = {
        OutlinedTextField(
          value = renameDraft,
          onValueChange = { renameDraft = it },
          singleLine = true,
          label = { Text("Layer Name") },
          modifier = Modifier.fillMaxWidth()
        )
      },
      confirmButton = {
        Button(onClick = {
          onRenameLayer(target.id, renameDraft.trim().ifBlank { target.name })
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
      .size(28.dp)
      .clip(RoundedCornerShape(6.dp))
      .background(if (enabled) tint.copy(alpha = 0.12f) else Color(0xFFF1F5F9))
      .clickable(enabled = enabled, onClick = onClick),
    contentAlignment = Alignment.Center
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = if (enabled) tint else Color(0xFFCBD5E1),
      modifier = Modifier.size(15.dp)
    )
  }
}
