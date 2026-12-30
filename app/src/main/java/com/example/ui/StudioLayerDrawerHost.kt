package com.example.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.model.CanvasStateSnapshot
import com.example.model.Layer
import com.example.model.LayerType
import com.example.model.PencilStroke
import com.example.model.TimelineLayerEvent
import com.example.model.TimelineLayerEventType
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.HindSiliguri
import java.util.UUID

/**
 * Isolated host composable for the right-side Layer Drawer (including all Phase 2 group,
 * label, adjustment, and tracing-reference actions). Extracted from SketchbookAppScreen
 * to keep bytecode well under JVM's 64KB method size limit.
 */
@Composable
fun StudioLayerDrawerHost(
  layers: SnapshotStateList<Layer>,
  activeLayerId: String,
  recTargetLayerId: String,
  isLiveRecording: Boolean,
  recordedStrokesForTarget: SnapshotStateList<PencilStroke>,
  timelineEvents: SnapshotStateList<TimelineLayerEvent>,
  captureFullSnapshot: () -> CanvasStateSnapshot,
  pushFullSnapshotUndo: (CanvasStateSnapshot, CanvasStateSnapshot, String) -> Unit,
  onSetActiveLayerId: (String) -> Unit,
  onSetRecTargetLayerId: (String) -> Unit,
  onStartRecording: () -> Unit,
  onSetCanvasBackgroundColor: (Color) -> Unit,
  onAddImageLayer: () -> Unit,
  onTransformImageLayer: () -> Unit,
  onOpenColorWheel: () -> Unit,
  onOpenLayerAdjustment: (String) -> Unit,
  onCanvasRevisionBump: () -> Unit,
  onClose: () -> Unit
) {
  val context = LocalContext.current
  androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxSize().zIndex(35f)) {
    val panelWidth = (maxWidth - 40.dp).coerceIn(272.dp, 356.dp)
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.25f))
        .clickable(onClick = onClose)
    )

    Row(
      modifier = Modifier
        .align(Alignment.CenterEnd)
        .fillMaxHeight(),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(topStart = 14.dp, bottomStart = 14.dp))
          .shadow(elevation = 4.dp, shape = RoundedCornerShape(topStart = 14.dp, bottomStart = 14.dp))
          .background(AkibukiColors.LightSurface)
          .border(
            width = 1.dp,
            color = AkibukiColors.LightBorder,
            shape = RoundedCornerShape(topStart = 14.dp, bottomStart = 14.dp)
          )
          .clickable(onClick = onClose)
          .padding(horizontal = 6.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Text("▶", fontSize = 14.sp, color = AkibukiColors.LightPrimary, fontWeight = FontWeight.Bold)
          Text("বন্ধ", fontFamily = HindSiliguri, fontSize = 11.sp, color = AkibukiColors.LightInk, fontWeight = FontWeight.Bold)
        }
      }

      SketchbookLayerPanel(
        modifier = Modifier.width(panelWidth),
        layers = layers,
        activeLayerId = activeLayerId,
        recTargetLayerId = recTargetLayerId,
        onSelectLayer = onSetActiveLayerId,
        onSetRecTarget = { targetId ->
          onSetRecTargetLayerId(targetId)
          layers.forEach { it.isRecTarget = (it.id == targetId) }
          recordedStrokesForTarget.clear()
          onStartRecording()
          Toast.makeText(
            context,
            "রেকর্ডিং শুরু: শুধুমাত্র '${layers.find { it.id == targetId }?.name}' রেকর্ড হবে!",
            Toast.LENGTH_SHORT
          ).show()
        },
        onToggleVisibility = { id ->
          val idx = layers.indexOfFirst { it.id == id }
          if (idx >= 0) {
            val prev = layers[idx]
            val nextVis = !prev.visible
            layers[idx] = prev.copy(visible = nextVis)
            if (isLiveRecording) {
              timelineEvents.add(
                TimelineLayerEvent(
                  type = TimelineLayerEventType.GROUP_VISIBILITY,
                  layerId = id,
                  timestampMs = System.currentTimeMillis(),
                  visible = nextVis
                )
              )
            }
            onCanvasRevisionBump()
          }
        },
        onUpdateOpacity = { id, newOpacity ->
          val idx = layers.indexOfFirst { it.id == id }
          if (idx >= 0) {
            val prev = layers[idx]
            layers[idx] = prev.copy(opacity = newOpacity)
            if (isLiveRecording) {
              timelineEvents.add(
                TimelineLayerEvent(
                  type = TimelineLayerEventType.GROUP_OPACITY,
                  layerId = id,
                  timestampMs = System.currentTimeMillis(),
                  opacity = newOpacity,
                  previousOpacity = prev.opacity
                )
              )
            }
            onCanvasRevisionBump()
          }
        },
        onSelectBackgroundColor = { color ->
          val idx = layers.indexOfFirst { it.type == LayerType.BACKGROUND }
          if (idx >= 0) {
            layers[idx] = layers[idx].copy(backgroundColor = color)
            onSetCanvasBackgroundColor(color)
            onCanvasRevisionBump()
          }
        },
        onAddLayer = {
          val newL = Layer(name = "Layer ${layers.size + 1}", type = LayerType.DRAWING)
          layers.add(0, newL)
          onSetActiveLayerId(newL.id)
          onCanvasRevisionBump()
        },
        onAddImageLayer = onAddImageLayer,
        onTransformImageLayer = onTransformImageLayer,
        onDeleteLayer = { id ->
          if (layers.size > 1) {
            layers.removeAll { it.id == id }
            if (activeLayerId == id) onSetActiveLayerId(layers.first().id)
            if (recTargetLayerId == id) onSetRecTargetLayerId(layers.first().id)
            onCanvasRevisionBump()
          }
        },
        onColorWheelClick = onOpenColorWheel,
        onToggleAlphaLock = { id ->
          val idx = layers.indexOfFirst { it.id == id }
          if (idx >= 0) {
            val updated = layers[idx].copy(isAlphaLocked = !layers[idx].isAlphaLocked)
            layers[idx] = updated
            onCanvasRevisionBump()
            Toast.makeText(
              context,
              if (updated.isAlphaLocked) "🔒 আলফা লক চালু: শুধুমাত্র আঁকা রেখার ভেতরে রঙ থাকবে" else "🔓 আলফা লক বন্ধ",
              Toast.LENGTH_SHORT
            ).show()
          }
        },
        onToggleClippingMask = { id ->
          val idx = layers.indexOfFirst { it.id == id }
          if (idx >= 0) {
            val updated = layers[idx].copy(isClippingMask = !layers[idx].isClippingMask)
            layers[idx] = updated
            onCanvasRevisionBump()
            Toast.makeText(
              context,
              if (updated.isClippingMask) "✂️ ক্লিপিং মাস্ক চালু" else "✂️ ক্লিপিং মাস্ক বন্ধ",
              Toast.LENGTH_SHORT
            ).show()
          }
        },
        onMoveLayerUp = { id ->
          val idx = layers.indexOfFirst { it.id == id }
          if (idx > 0 && layers[idx].type != LayerType.BACKGROUND) {
            val item = layers.removeAt(idx)
            layers.add(idx - 1, item)
            onCanvasRevisionBump()
          }
        },
        onMoveLayerDown = { id ->
          val idx = layers.indexOfFirst { it.id == id }
          if (idx >= 0 && idx + 1 < layers.size &&
            layers[idx].type != LayerType.BACKGROUND &&
            layers[idx + 1].type != LayerType.BACKGROUND
          ) {
            val item = layers.removeAt(idx)
            layers.add(idx + 1, item)
            onCanvasRevisionBump()
          }
        },
        onRenameLayer = { id, newName ->
          val idx = layers.indexOfFirst { it.id == id }
          val trimmed = newName.trim()
          if (idx >= 0 && trimmed.isNotEmpty()) {
            layers[idx] = layers[idx].copy(name = trimmed)
            onCanvasRevisionBump()
            Toast.makeText(context, "নাম পরিবর্তন: '$trimmed'", Toast.LENGTH_SHORT).show()
          }
        },
        onDuplicateLayer = { id ->
          val idx = layers.indexOfFirst { it.id == id }
          if (idx >= 0) {
            val src = layers[idx]
            val copiedStrokes = mutableStateListOf<PencilStroke>().apply {
              addAll(src.strokes.map { it.copy(id = UUID.randomUUID().toString()) })
            }
            val dup = src.copy(
              id = UUID.randomUUID().toString(),
              name = "${src.name} Copy",
              isRecTarget = false,
              strokes = copiedStrokes
            )
            layers.add(idx, dup)
            onSetActiveLayerId(dup.id)
            onCanvasRevisionBump()
            Toast.makeText(context, "ডুপ্লিকেট তৈরি: '${dup.name}'", Toast.LENGTH_SHORT).show()
          }
        },
        onToggleLayerLock = { id ->
          val idx = layers.indexOfFirst { it.id == id }
          if (idx >= 0) {
            val updated = layers[idx].copy(locked = !layers[idx].locked)
            layers[idx] = updated
            onCanvasRevisionBump()
            Toast.makeText(
              context,
              if (updated.locked) "🔒 '${updated.name}' লক করা হয়েছে" else "🔓 '${updated.name}' আনলক হয়েছে",
              Toast.LENGTH_SHORT
            ).show()
          }
        },
        onMergeLayerDown = { id ->
          val idx = layers.indexOfFirst { it.id == id }
          if (idx >= 0 && idx + 1 < layers.size) {
            val upper = layers[idx]
            val lower = layers[idx + 1]
            if (upper.type == LayerType.DRAWING && lower.type == LayerType.DRAWING && !lower.locked) {
              lower.strokes.addAll(upper.strokes)
              layers.removeAt(idx)
              onSetActiveLayerId(lower.id)
              if (recTargetLayerId == id) onSetRecTargetLayerId(lower.id)
              onCanvasRevisionBump()
              Toast.makeText(
                context,
                "'${upper.name}' নিচের '${lower.name}' লেয়ারে মার্জ হয়েছে",
                Toast.LENGTH_SHORT
              ).show()
            } else if (lower.locked) {
              Toast.makeText(context, "নিচের লেয়ারটি লক করা আছে!", Toast.LENGTH_SHORT).show()
            }
          }
        },
        onUpdateBlendMode = { id, newMode ->
          val idx = layers.indexOfFirst { it.id == id }
          if (idx >= 0) {
            layers[idx] = layers[idx].copy(blendMode = newMode)
            if (isLiveRecording) {
              timelineEvents.add(
                TimelineLayerEvent(
                  type = TimelineLayerEventType.GROUP_BLEND,
                  layerId = id,
                  timestampMs = System.currentTimeMillis(),
                  blendMode = newMode
                )
              )
            }
            onCanvasRevisionBump()
            Toast.makeText(context, "ব্লেন্ড মোড: ${newMode.label}", Toast.LENGTH_SHORT).show()
          }
        },
        onClose = onClose,
        onCreateGroup = {
          val before = captureFullSnapshot()
          val (updated, group) = LayerGroupOps.createGroup(layers.toList(), insertBeforeLayerId = activeLayerId)
          layers.clear()
          layers.addAll(updated)
          onSetActiveLayerId(group.id)
          pushFullSnapshotUndo(before, captureFullSnapshot(), "গ্রুপ তৈরি")
          onCanvasRevisionBump()
          Toast.makeText(context, "নতুন গ্রুপ '${group.name}' তৈরি হয়েছে", Toast.LENGTH_SHORT).show()
        },
        onToggleGroupExpanded = { groupId ->
          val updated = LayerGroupOps.toggleGroupExpanded(layers.toList(), groupId)
          layers.clear()
          layers.addAll(updated)
        },
        onMoveLayerIntoGroup = { layerId, groupId ->
          val before = captureFullSnapshot()
          val updated = LayerGroupOps.moveLayerIntoGroup(layers.toList(), layerId, groupId)
          layers.clear()
          layers.addAll(updated)
          pushFullSnapshotUndo(before, captureFullSnapshot(), "গ্রুপে স্থানান্তর")
          onCanvasRevisionBump()
          Toast.makeText(context, "লেয়ার গ্রুপে রাখা হয়েছে", Toast.LENGTH_SHORT).show()
        },
        onMoveLayerOutOfGroup = { layerId ->
          val before = captureFullSnapshot()
          val updated = LayerGroupOps.moveLayerOutOfGroup(layers.toList(), layerId)
          layers.clear()
          layers.addAll(updated)
          pushFullSnapshotUndo(before, captureFullSnapshot(), "গ্রুপ থেকে বের করা")
          onCanvasRevisionBump()
          Toast.makeText(context, "লেয়ার গ্রুপ থেকে বের করা হয়েছে", Toast.LENGTH_SHORT).show()
        },
        onDuplicateGroup = { groupId ->
          val before = captureFullSnapshot()
          val (updated, dup) = LayerGroupOps.duplicateGroup(layers.toList(), groupId)
          if (dup != null) {
            layers.clear()
            layers.addAll(updated)
            onSetActiveLayerId(dup.id)
            pushFullSnapshotUndo(before, captureFullSnapshot(), "গ্রুপ ডুপ্লিকেট")
            onCanvasRevisionBump()
            Toast.makeText(context, "গ্রুপ কপি হয়েছে: '${dup.name}'", Toast.LENGTH_SHORT).show()
          }
        },
        onDeleteGroupKeepLayers = { groupId ->
          val before = captureFullSnapshot()
          val updated = LayerGroupOps.deleteGroupKeepLayers(layers.toList(), groupId)
          layers.clear()
          layers.addAll(updated)
          if (activeLayerId == groupId) onSetActiveLayerId(layers.firstOrNull()?.id.orEmpty())
          pushFullSnapshotUndo(before, captureFullSnapshot(), "শুধু গ্রুপ মুছে ফেলা")
          onCanvasRevisionBump()
          Toast.makeText(context, "গ্রুপ মুছে ফেলা হয়েছে, লেয়ারগুলো রাখা হয়েছে", Toast.LENGTH_SHORT).show()
        },
        onDeleteGroupWithLayers = { groupId ->
          val before = captureFullSnapshot()
          val updated = LayerGroupOps.deleteGroupWithLayers(layers.toList(), groupId)
          if (updated.isNotEmpty()) {
            layers.clear()
            layers.addAll(updated)
            if (layers.none { it.id == activeLayerId }) onSetActiveLayerId(layers.first().id)
            if (layers.none { it.id == recTargetLayerId }) onSetRecTargetLayerId(layers.first().id)
            pushFullSnapshotUndo(before, captureFullSnapshot(), "লেয়ারসহ গ্রুপ মুছে ফেলা")
            onCanvasRevisionBump()
            Toast.makeText(context, "লেয়ারসহ গ্রুপ মুছে ফেলা হয়েছে", Toast.LENGTH_SHORT).show()
          }
        },
        onMergeGroup = { groupId ->
          val before = captureFullSnapshot()
          val (updated, merged) = LayerGroupOps.mergeGroup(layers.toList(), groupId)
          if (merged != null) {
            layers.clear()
            layers.addAll(updated)
            onSetActiveLayerId(merged.id)
            pushFullSnapshotUndo(before, captureFullSnapshot(), "গ্রুপ এক করা")
            onCanvasRevisionBump()
            Toast.makeText(context, "গ্রুপ এক করা হয়েছে: '${merged.name}'", Toast.LENGTH_SHORT).show()
          } else {
            Toast.makeText(context, "মার্জ করার মতো ড্রয়িং লেয়ার নেই", Toast.LENGTH_SHORT).show()
          }
        },
        onSetLabelColor = { layerId, colorHex ->
          val idx = layers.indexOfFirst { it.id == layerId }
          if (idx >= 0) {
            layers[idx] = layers[idx].copy(labelColorHex = colorHex)
            onCanvasRevisionBump()
          }
        },
        onOpenLayerAdjustment = onOpenLayerAdjustment,
        onToggleIncludeRefInExport = { layerId ->
          val idx = layers.indexOfFirst { it.id == layerId }
          if (idx >= 0) {
            val next = !layers[idx].includeRefInExport
            layers[idx] = layers[idx].copy(includeRefInExport = next)
            onCanvasRevisionBump()
            Toast.makeText(
              context,
              if (next) "রেফারেন্স লেয়ার এক্সপোর্টে থাকবে" else "রেফারেন্স লেয়ার এক্সপোর্ট থেকে বাদ",
              Toast.LENGTH_SHORT
            ).show()
          }
        }
      )
    }
  }
}
