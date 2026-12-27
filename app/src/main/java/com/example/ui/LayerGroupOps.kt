package com.example.ui

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.toMutableStateList
import com.example.model.Layer
import com.example.model.LayerAdjustmentParams
import com.example.model.LayerBlendMode
import com.example.model.LayerType
import com.example.model.PencilStroke
import java.util.UUID

/**
 * Pure operations for single-level layer groups.
 *
 * Layer ordering convention in the app:
 * - Index 0 = TOP-most visual layer in the panel and on canvas.
 * - Last index = BACKGROUND layer (bottom-most).
 * - Children of a group have `parentGroupId == group.id` and are kept immediately
 *   after their group header in the list so the panel & compositor stay consistent.
 */
object LayerGroupOps {

  fun deepCopyLayer(layer: Layer, newId: String = layer.id, newParentGroupId: String? = layer.parentGroupId): Layer {
    return layer.copy(
      id = newId,
      parentGroupId = newParentGroupId,
      strokes = layer.strokes.map { s ->
        s.copy(
          points = s.points.toList(),
          fillOp = s.fillOp?.copy(
            clipPolygon = s.fillOp.clipPolygon.toList(),
            gradStops = s.fillOp.gradStops.toList()
          )
        )
      }.toMutableStateList(),
      keyframes = layer.keyframes.toMutableList()
    )
  }

  fun deepCopyLayers(layers: List<Layer>): List<Layer> = layers.map { deepCopyLayer(it) }

  /**
   * Inserts a new empty group right above [insertBeforeLayerId] (or at top index 0).
   */
  fun createGroup(
    layers: List<Layer>,
    name: String? = null,
    insertBeforeLayerId: String? = null
  ): Pair<List<Layer>, Layer> {
    val existingGroupCount = layers.count { it.isGroup }
    val group = Layer(
      id = UUID.randomUUID().toString(),
      name = name?.ifBlank { null } ?: "গ্রুপ ${toBanglaDigits(existingGroupCount + 1)}",
      type = LayerType.DRAWING,
      isGroup = true,
      isGroupExpanded = true,
      strokes = mutableStateListOf()
    )
    val result = layers.toMutableList()
    val insertIdx = if (insertBeforeLayerId != null) {
      val idx = result.indexOfFirst { it.id == insertBeforeLayerId }
      if (idx >= 0) {
        val target = result[idx]
        if (target.parentGroupId != null) {
          // Place new group just above the target's parent group (enforces 1-level nesting)
          val parentIdx = result.indexOfFirst { it.id == target.parentGroupId }
          if (parentIdx >= 0) parentIdx else 0
        } else {
          idx
        }
      } else 0
    } else 0
    result.add(insertIdx.coerceIn(0, result.size), group)
    return result to group
  }

  /**
   * Moves a non-group, non-background layer into [targetGroupId].
   * Strictly enforces 1 level of nesting (groups cannot be placed inside groups).
   */
  fun moveLayerIntoGroup(
    layers: List<Layer>,
    layerId: String,
    targetGroupId: String
  ): List<Layer> {
    val layer = layers.find { it.id == layerId } ?: return layers
    val group = layers.find { it.id == targetGroupId && it.isGroup } ?: return layers
    if (layer.isGroup || layer.type == LayerType.BACKGROUND) return layers
    if (layer.id == group.id) return layers

    val mutable = layers.toMutableList()
    mutable.removeAll { it.id == layerId }
    val updated = layer.copy(
      parentGroupId = group.id,
      strokes = layer.strokes.toList().toMutableStateList(),
      keyframes = layer.keyframes.toMutableList()
    )
    val groupIdx = mutable.indexOfFirst { it.id == targetGroupId }
    if (groupIdx < 0) return layers
    mutable.add(groupIdx + 1, updated)
    return mutable
  }

  /**
   * Removes a layer from its parent group, placing it just above the group header.
   */
  fun moveLayerOutOfGroup(layers: List<Layer>, layerId: String): List<Layer> {
    val layer = layers.find { it.id == layerId } ?: return layers
    val parentId = layer.parentGroupId ?: return layers

    val mutable = layers.toMutableList()
    mutable.removeAll { it.id == layerId }
    val updated = layer.copy(
      parentGroupId = null,
      strokes = layer.strokes.toList().toMutableStateList(),
      keyframes = layer.keyframes.toMutableList()
    )
    val parentIdx = mutable.indexOfFirst { it.id == parentId }
    if (parentIdx >= 0) {
      mutable.add(parentIdx, updated)
    } else {
      mutable.add(0, updated)
    }
    return mutable
  }

  fun toggleGroupExpanded(layers: List<Layer>, groupId: String): List<Layer> {
    return layers.map { l ->
      if (l.id == groupId && l.isGroup) {
        l.copy(
          isGroupExpanded = !l.isGroupExpanded,
          strokes = l.strokes.toList().toMutableStateList(),
          keyframes = l.keyframes.toMutableList()
        )
      } else l
    }
  }

  /**
   * Duplicates a group along with all of its child layers and strokes.
   */
  fun duplicateGroup(layers: List<Layer>, groupId: String): Pair<List<Layer>, Layer?> {
    val groupIdx = layers.indexOfFirst { it.id == groupId && it.isGroup }
    if (groupIdx < 0) return layers to null
    val group = layers[groupIdx]
    val newGroupId = UUID.randomUUID().toString()
    val copiedGroup = deepCopyLayer(group, newId = newGroupId, newParentGroupId = null).copy(
      name = "${group.name} (কপি)"
    )
    val children = layers.filter { it.parentGroupId == groupId }
    val copiedChildren = children.map { child ->
      deepCopyLayer(child, newId = UUID.randomUUID().toString(), newParentGroupId = newGroupId)
    }
    val mutable = layers.toMutableList()
    val blockToInsert = buildList {
      add(copiedGroup)
      addAll(copiedChildren)
    }
    mutable.addAll(groupIdx, blockToInsert)
    return mutable to copiedGroup
  }

  /**
   * Deletes the group container while keeping all child layers as standalone top-level layers.
   */
  fun deleteGroupKeepLayers(layers: List<Layer>, groupId: String): List<Layer> {
    return layers.filterNot { it.id == groupId && it.isGroup }.map { l ->
      if (l.parentGroupId == groupId) {
        l.copy(
          parentGroupId = null,
          strokes = l.strokes.toList().toMutableStateList(),
          keyframes = l.keyframes.toMutableList()
        )
      } else l
    }
  }

  /**
   * Deletes the group and every child layer inside it. Ensures at least one drawing layer survives.
   */
  fun deleteGroupWithLayers(layers: List<Layer>, groupId: String): List<Layer> {
    val remaining = layers.filterNot { it.id == groupId || it.parentGroupId == groupId }.toMutableList()
    val hasDrawingOrContent = remaining.any { it.type != LayerType.BACKGROUND && !it.isGroup }
    if (!hasDrawingOrContent) {
      val bgIdx = remaining.indexOfFirst { it.type == LayerType.BACKGROUND }
      val fallback = Layer(name = "লেয়ার ১", type = LayerType.DRAWING, strokes = mutableStateListOf())
      if (bgIdx >= 0) remaining.add(bgIdx, fallback) else remaining.add(0, fallback)
    }
    return remaining
  }

  /**
   * Merges all visible drawing child layers inside a group into a single drawing layer,
   * preserving exact bottom-to-top stroke order and carrying the group's opacity/blend/adjustment.
   * Non-drawing children (e.g., tracing text or image) stay intact as ungrouped layers just above.
   */
  fun mergeGroup(layers: List<Layer>, groupId: String): Pair<List<Layer>, Layer?> {
    val groupIdx = layers.indexOfFirst { it.id == groupId && it.isGroup }
    if (groupIdx < 0) return layers to null
    val group = layers[groupIdx]
    val children = layers.filter { it.parentGroupId == groupId }
    val drawableChildren = children.filter { it.type == LayerType.DRAWING }
    val nonDrawableChildren = children.filter { it.type != LayerType.DRAWING }.map { child ->
      deepCopyLayer(child, newParentGroupId = null)
    }

    val mergedStrokes = mutableListOf<PencilStroke>()
    // Children list is top-to-bottom; reverse so bottom strokes render first
    for (child in drawableChildren.reversed()) {
      if (!child.visible) continue
      for (stroke in child.strokes) {
        mergedStrokes.add(
          stroke.copy(
            opacity = (stroke.opacity * child.opacity).coerceIn(0.01f, 1f),
            points = stroke.points.toList()
          )
        )
      }
    }

    val mergedLayer = Layer(
      id = UUID.randomUUID().toString(),
      name = group.name,
      type = LayerType.DRAWING,
      visible = group.visible,
      locked = group.locked,
      opacity = group.opacity,
      blendMode = group.blendMode,
      labelColorHex = group.labelColorHex,
      adjustment = group.adjustment,
      isGroup = false,
      parentGroupId = null,
      strokes = mergedStrokes.toMutableStateList()
    )

    val mutable = layers.toMutableList()
    val insertAt = groupIdx.coerceIn(0, mutable.size)
    mutable.removeAll { it.id == groupId || it.parentGroupId == groupId }
    val safeInsert = insertAt.coerceIn(0, mutable.size)
    val replacements = buildList {
      addAll(nonDrawableChildren)
      add(mergedLayer)
    }
    mutable.addAll(safeInsert, replacements)
    return mutable to mergedLayer
  }

  /**
   * Returns only rows that should be displayed in the Layers Panel (respecting group collapse).
   */
  fun visiblePanelRows(layers: List<Layer>): List<Layer> {
    val expandedMap = layers.filter { it.isGroup }.associate { it.id to it.isGroupExpanded }
    return layers.filter { layer ->
      val pid = layer.parentGroupId
      if (pid == null) true else (expandedMap[pid] ?: true)
    }
  }

  /**
   * Represents a render unit in bottom-to-top painter's order.
   * Either a standalone layer or a composited group (rendered offscreen first, then blended).
   */
  sealed class RenderUnit {
    data class Single(val layer: Layer) : RenderUnit()
    data class Group(
      val group: Layer,
      val childrenBottomToTop: List<Layer>
    ) : RenderUnit()
  }

  /**
   * Builds bottom-to-top compositing units so group opacity, blend mode, and adjustment
   * apply to the **composited group** rather than individually to each child.
   */
  fun buildBottomToTopRenderUnits(layers: List<Layer>, includeHidden: Boolean = false): List<RenderUnit> {
    val groupMap = layers.filter { it.isGroup }.associateBy { it.id }
    val childrenByGroup = mutableMapOf<String, MutableList<Layer>>()
    for (layer in layers) {
      val pid = layer.parentGroupId ?: continue
      if (pid in groupMap) {
        childrenByGroup.getOrPut(pid) { mutableListOf() }.add(layer)
      }
    }

    val units = mutableListOf<RenderUnit>()
    // Walk top-to-bottom reversed => bottom-to-top
    for (layer in layers.reversed()) {
      if (layer.parentGroupId != null && layer.parentGroupId in groupMap) {
        // Rendered inside its parent group unit
        continue
      }
      if (layer.isGroup) {
        if (!includeHidden && !layer.visible) continue
        val kids = (childrenByGroup[layer.id] ?: emptyList())
          .reversed() // bottom-to-top inside group
          .filter { includeHidden || it.visible }
        if (kids.isNotEmpty()) {
          units.add(RenderUnit.Group(layer, kids))
        }
      } else {
        if (!includeHidden && !layer.visible) continue
        units.add(RenderUnit.Single(layer))
      }
    }
    return units
  }

  fun childCount(layers: List<Layer>, groupId: String): Int =
    layers.count { it.parentGroupId == groupId }

  fun isEffectivelyVisible(layers: List<Layer>, layer: Layer): Boolean {
    if (!layer.visible) return false
    val pid = layer.parentGroupId ?: return true
    val parent = layers.find { it.id == pid } ?: return true
    return parent.visible
  }

  fun effectiveOpacity(layers: List<Layer>, layer: Layer): Float {
    val pid = layer.parentGroupId ?: return layer.opacity
    val parent = layers.find { it.id == pid } ?: return layer.opacity
    return (layer.opacity * parent.opacity).coerceIn(0f, 1f)
  }

  fun needsOffscreenComposite(group: Layer): Boolean {
    return group.opacity < 0.999f ||
      group.blendMode != LayerBlendMode.NORMAL ||
      !group.adjustment.isIdentity
  }
}
