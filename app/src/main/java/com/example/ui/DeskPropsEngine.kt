package com.example.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toArgb
import com.example.model.PenStyle
import com.example.model.PencilPalette
import com.example.model.PencilStroke
import com.example.model.TargetDurationPreset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

enum class DeskTransitionType {
  TOOL_SWAP,
  COLOR_DIP,
  BOTH_SWAP_AND_DIP
}

enum class DeskAudioCue {
  NONE,
  TRAY_WOOD,
  TRAY_METAL,
  TRAY_CHALK,
  TRAY_BRISTLE,
  WATER_SWISH,
  PAINT_DIP
}

/**
 * Auto-curated inventory of ONLY the brushes and clustered colors actually used in a recording,
 * plus shared paper-space coordinates for the Sculpted Artist Palette, Glass Water Jar,
 * and Wooden Brush Tray.
 */
data class DeskPropInventory(
  val usedTools: List<PenStyle>,
  val usedColorsArgb: List<Int>,
  val paperWidth: Float,
  val paperHeight: Float,
  val trayRect: Rect,
  val paletteRect: Rect,
  val mixingWellRect: Rect,
  val waterJarCenter: Offset,
  val waterJarRadius: Float,
  val hasAnyProps: Boolean
) {
  /** Maps any raw ARGB stroke color to the nearest clustered palette well color. */
  fun matchClusterColor(argb: Int): Int? {
    if (usedColorsArgb.isEmpty()) return null
    var best = usedColorsArgb.first()
    var bestDist = Float.MAX_VALUE
    for (c in usedColorsArgb) {
      val d = DeskPropsEngine.colorDistance(argb, c)
      if (d < bestDist) {
        bestDist = d
        best = c
      }
    }
    return best
  }

  /**
   * Computes vertical side-by-side resting column coordinates for each full-size pen/brush
   * (returns the nib tip point near the top of the brush rack so active pen swaps align 1:1).
   */
  fun slotCenterForTool(tool: PenStyle): Offset {
    if (usedTools.isEmpty()) return Offset(trayRect.center.x, trayRect.top + trayRect.height * 0.14f)
    val idx = usedTools.indexOf(tool).takeIf { it >= 0 } ?: 0
    val count = usedTools.size
    val padX = trayRect.width * 0.10f
    val innerW = (trayRect.width - padX * 2f).coerceAtLeast(1f)
    val stepX = innerW / count.toFloat()
    return Offset(
      x = trayRect.left + padX + stepX * (idx + 0.5f),
      y = trayRect.top + trayRect.height * 0.11f
    )
  }

  /** Places color wells organically inside the curved glazed outer arc of the real porcelain palette photo. */
  fun wellCenterForColor(argb: Int): Offset {
    if (usedColorsArgb.isEmpty()) return paletteRect.center
    val matched = matchClusterColor(argb) ?: usedColorsArgb.first()
    val idx = usedColorsArgb.indexOf(matched).takeIf { it >= 0 } ?: 0
    val count = usedColorsArgb.size
    val t = if (count == 1) 0.35f else idx.toFloat() / (count - 1).toFloat()
    // Normalized spline arc measured directly inside the recessed porcelain basin of img_porcelain_palette.png
    // (avoids the outer raised lip and stays completely clear of the thumb hole at (0.738, 0.304))
    val anchors = listOf(
      Offset(0.41f, 0.19f),
      Offset(0.27f, 0.29f),
      Offset(0.20f, 0.45f),
      Offset(0.23f, 0.61f),
      Offset(0.35f, 0.75f),
      Offset(0.57f, 0.80f)
    )
    val scaled = t.coerceIn(0f, 1f) * (anchors.size - 1)
    val i0 = scaled.toInt().coerceIn(0, anchors.lastIndex)
    val i1 = (i0 + 1).coerceAtMost(anchors.lastIndex)
    val frac = scaled - i0
    val nx = anchors[i0].x + (anchors[i1].x - anchors[i0].x) * frac
    val ny = anchors[i0].y + (anchors[i1].y - anchors[i0].y) * frac
    return Offset(
      x = paletteRect.left + paletteRect.width * nx,
      y = paletteRect.top + paletteRect.height * ny
    )
  }
}

/**
 * Synthetic timeline gap inserted strictly between strokes where tool or color changed.
 */
data class DeskPropTransition(
  val afterStrokeIndex: Int,
  val type: DeskTransitionType,
  val fromTool: PenStyle,
  val toTool: PenStyle,
  val fromColorArgb: Int,
  val toColorArgb: Int,
  val fromPoint: Offset,
  val toPoint: Offset,
  val needsWaterRinse: Boolean,
  val mixedColorsBefore: List<Int>,
  val waterTintBeforeArgb: Int,
  val waterTintAfterArgb: Int,
  val rinseCountBefore: Int,
  val rinseCountAfter: Int,
  val startWeight: Float,
  val endWeight: Float
) {
  val weight: Float get() = (endWeight - startWeight).coerceAtLeast(1f)
}

/**
 * Per-frame animation readout consumed identically by live preview, MP4 export, and ASMR audio.
 */
data class DeskPropFrameState(
  val activeTransition: DeskPropTransition? = null,
  val transitionProgress: Float = 0f,
  val zoomOutFactor: Float = 0f,
  val penLiftFactor: Float = 0f,
  val displayPenStyle: PenStyle? = null,
  val emptyTrayTool: PenStyle? = null,
  val overridePenTip: Offset? = null,
  val activeTrayTool: PenStyle? = null,
  val activeTrayPulse: Float = 0f,
  val activePaletteColorArgb: Int? = null,
  val activePaletteRipple: Float = 0f,
  val mixSmearPulse: Float = 0f,
  val dipTintColorArgb: Int? = null,
  val mixedColorsHistory: List<Int> = emptyList(),
  val waterTintColorArgb: Int = android.graphics.Color.rgb(186, 230, 253),
  val waterMurkiness: Float = 0f,
  val waterRipple: Float = 0f,
  val audioCue: DeskAudioCue = DeskAudioCue.NONE
) {
  val isTransitioning: Boolean get() = activeTransition != null
}

object DeskPropsEngine {
  private const val MAX_TOOLS = 6
  private const val MAX_COLORS = 8
  private const val COLOR_CLUSTER_DIST = 34f
  private const val MAX_TRANSITION_SHARE_OF_DRAW = 0.28f
  val CLEAN_WATER_ARGB = android.graphics.Color.rgb(186, 230, 253)

  fun isWetBrush(tool: PenStyle): Boolean = tool in setOf(
    PenStyle.CALLIGRAPHY_BRUSH,
    PenStyle.BAMBOO_QALAM,
    PenStyle.DIP_GPEN,
    PenStyle.FOUNTAIN_PEN,
    PenStyle.ART_MARKER
  )

  fun trayCueForTool(tool: PenStyle): DeskAudioCue = when (tool) {
    PenStyle.GRAPHITE_PENCIL, PenStyle.BAMBOO_QALAM -> DeskAudioCue.TRAY_WOOD
    PenStyle.MECHANICAL_PENCIL, PenStyle.FOUNTAIN_PEN, PenStyle.DIP_GPEN, PenStyle.DIGITAL_STYLUS -> DeskAudioCue.TRAY_METAL
    PenStyle.CHARCOAL_STICK, PenStyle.SANGUINE_CRAYON -> DeskAudioCue.TRAY_CHALK
    PenStyle.CALLIGRAPHY_BRUSH, PenStyle.BLENDING_STUMP, PenStyle.ART_MARKER, PenStyle.ARTIST_HAND -> DeskAudioCue.TRAY_BRISTLE
  }

  /**
   * Builds the shared prop layout & auto-curated inventory strictly from the recorded strokes.
   */
  fun buildInventory(
    strokes: List<PencilStroke>,
    paperWidth: Float,
    paperHeight: Float,
    defaultPenStyle: PenStyle,
    autoMatchBrushTool: Boolean
  ): DeskPropInventory {
    val tools = ArrayList<PenStyle>(MAX_TOOLS)
    val colors = ArrayList<Int>(MAX_COLORS)

    for (s in strokes) {
      val tool = resolvePenStyle(s, defaultPenStyle, autoMatchBrushTool)
      if (!tools.contains(tool) && tools.size < MAX_TOOLS) {
        tools.add(tool)
      }
      if (!s.isEraser) {
        val argb = s.color.toArgb()
        val hasClose = colors.any { colorDistance(it, argb) <= COLOR_CLUSTER_DIST }
        if (!hasClose && colors.size < MAX_COLORS) {
          colors.add(argb)
        }
      }
    }

    // Paper-space placement with generous side margins revealed at ~0.60x zoom-out:
    // Left: Photorealistic Terracotta Water Pot + Porcelain Ceramic Palette (exact 0.603 photo ratio)
    // Right: Wide vertical Brush Rest holding FULL-SIZE real pens (~46% of paper height!)
    val propW = (paperWidth * 0.258f).coerceAtLeast(52f)
    val gap = (paperWidth * 0.024f).coerceAtLeast(8f)
    val trayW = (paperWidth * 0.238f).coerceAtLeast(50f)
    val trayH = (paperHeight * 0.62f).coerceAtLeast(trayW * 2.2f)
    val trayTopY = (paperHeight - trayH) / 2f

    // Exact 386x640 aspect ratio (0.603) so the real porcelain ceramic photo never stretches!
    val paletteAspect = 386f / 640f
    val paletteH = propW / paletteAspect
    val paletteTop = (paperHeight * 0.56f - paletteH * 0.5f).coerceIn(paperHeight * 0.28f, paperHeight * 0.58f)

    // Traditional terracotta/ceramic water pot nestled cleanly above the porcelain palette
    val jarR = (propW * 0.43f).coerceAtLeast(20f)
    val jarCenter = Offset(
      x = -gap - propW * 0.50f,
      y = (paletteTop - jarR * 1.48f).coerceAtLeast(paperHeight * 0.14f)
    )

    val paletteRect = Rect(
      left = -gap - propW,
      top = paletteTop,
      right = -gap,
      bottom = paletteTop + paletteH
    )
    // Recessed wide porcelain mixing basin center area (completely clear of outer rim & thumb hole)
    val mixingWellRect = Rect(
      left = paletteRect.left + paletteRect.width * 0.37f,
      top = paletteRect.top + paletteRect.height * 0.44f,
      right = paletteRect.left + paletteRect.width * 0.78f,
      bottom = paletteRect.top + paletteRect.height * 0.76f
    )
    val trayRect = Rect(
      left = paperWidth + gap,
      top = trayTopY,
      right = paperWidth + gap + trayW,
      bottom = trayTopY + trayH
    )

    val hasMultiple = tools.size >= 2 || colors.size >= 2
    return DeskPropInventory(
      usedTools = tools,
      usedColorsArgb = colors,
      paperWidth = paperWidth,
      paperHeight = paperHeight,
      trayRect = trayRect,
      paletteRect = paletteRect,
      mixingWellRect = mixingWellRect,
      waterJarCenter = jarCenter,
      waterJarRadius = jarR,
      hasAnyProps = hasMultiple
    )
  }

  /**
   * Computes which stroke transitions deserve a zoom-out brush swap / rinse / color dip animation,
   * tracking progressive palette residue and water jar tinting across the artwork timeline.
   */
  fun planTransitions(
    preparedStrokes: List<PreparedStroke>,
    inventory: DeskPropInventory,
    drawWeightSum: Float,
    defaultPenStyle: PenStyle,
    autoMatchBrushTool: Boolean,
    durationPreset: TargetDurationPreset
  ): List<DeskPropTransition> {
    if (!inventory.hasAnyProps || preparedStrokes.size < 2 || drawWeightSum <= 1f) {
      return emptyList()
    }

    data class RawSwap(
      val afterIdx: Int,
      val type: DeskTransitionType,
      val fromTool: PenStyle,
      val toTool: PenStyle,
      val fromColor: Int,
      val toColor: Int,
      val fromPt: Offset,
      val toPt: Offset,
      val needsRinse: Boolean
    )

    val candidates = ArrayList<RawSwap>()
    var prevTool = resolvePenStyle(preparedStrokes.first().stroke, defaultPenStyle, autoMatchBrushTool)
    var prevClusterColor = inventory.matchClusterColor(preparedStrokes.first().stroke.color.toArgb())
      ?: preparedStrokes.first().stroke.color.toArgb()

    for (i in 1 until preparedStrokes.size) {
      val prev = preparedStrokes[i - 1].stroke
      val curr = preparedStrokes[i].stroke
      val nextTool = resolvePenStyle(curr, defaultPenStyle, autoMatchBrushTool)
      val nextClusterColor = if (curr.isEraser) {
        prevClusterColor
      } else {
        inventory.matchClusterColor(curr.color.toArgb()) ?: curr.color.toArgb()
      }

      val toolChanged = nextTool != prevTool && inventory.usedTools.size >= 2
      val colorChanged = !curr.isEraser && nextClusterColor != prevClusterColor && inventory.usedColorsArgb.size >= 2

      if (toolChanged || colorChanged) {
        val type = when {
          toolChanged && colorChanged -> DeskTransitionType.BOTH_SWAP_AND_DIP
          toolChanged -> DeskTransitionType.TOOL_SWAP
          else -> DeskTransitionType.COLOR_DIP
        }
        val fromPt = prev.points.lastOrNull()?.offset ?: Offset(inventory.paperWidth / 2f, inventory.paperHeight / 2f)
        val toPt = curr.points.firstOrNull()?.offset ?: fromPt
        val needsRinse = colorChanged && isWetBrush(nextTool) && colorDistance(prevClusterColor, nextClusterColor) > 48f
        candidates.add(RawSwap(i - 1, type, prevTool, nextTool, prevClusterColor, nextClusterColor, fromPt, toPt, needsRinse))
      }

      prevTool = nextTool
      prevClusterColor = nextClusterColor
    }

    if (candidates.isEmpty()) return emptyList()

    val maxSwaps = when (durationPreset) {
      TargetDurationPreset.REEL_15S -> 5
      TargetDurationPreset.REEL_30S -> 8
      TargetDurationPreset.REEL_60S -> 14
      TargetDurationPreset.AUTO_CUSTOM -> 12
    }
    val chosen = if (candidates.size <= maxSwaps) {
      candidates
    } else {
      val selected = LinkedHashSet<RawSwap>()
      val toolSwaps = candidates.filter { it.type != DeskTransitionType.COLOR_DIP }
      if (toolSwaps.size <= maxSwaps) {
        selected.addAll(toolSwaps)
      } else {
        for (k in 0 until maxSwaps) {
          val pick = (k.toFloat() / (maxSwaps - 1).coerceAtLeast(1) * toolSwaps.lastIndex).toInt()
          selected.add(toolSwaps[pick])
        }
      }
      val remaining = maxSwaps - selected.size
      if (remaining > 0) {
        val dips = candidates.filter { it.type == DeskTransitionType.COLOR_DIP }
        if (dips.isNotEmpty()) {
          for (k in 0 until min(remaining, dips.size)) {
            val pick = (k.toFloat() / (min(remaining, dips.size) - 1).coerceAtLeast(1) * dips.lastIndex).toInt()
            selected.add(dips[pick])
          }
        }
      }
      candidates.filter { it in selected }
    }

    val targetSingleShare = when (durationPreset) {
      TargetDurationPreset.REEL_15S -> 0.050f
      TargetDurationPreset.REEL_30S -> 0.040f
      TargetDurationPreset.REEL_60S -> 0.030f
      TargetDurationPreset.AUTO_CUSTOM -> 0.036f
    }
    val maxBudget = drawWeightSum * MAX_TRANSITION_SHARE_OF_DRAW
    val rawSingleW = max(160f, drawWeightSum * targetSingleShare)
    val cappedSingleW = min(rawSingleW, maxBudget / chosen.size.toFloat()).coerceAtLeast(80f)

    val runningMixed = ArrayList<Int>(MAX_COLORS)
    val firstColor = inventory.matchClusterColor(preparedStrokes.first().stroke.color.toArgb())
    if (firstColor != null && !preparedStrokes.first().stroke.isEraser) {
      runningMixed.add(firstColor)
    }
    var curWaterTint = CLEAN_WATER_ARGB
    var rinseCount = 0

    return chosen.map { swap ->
      val mixedSnap = runningMixed.toList()
      if (!runningMixed.contains(swap.toColor)) {
        runningMixed.add(swap.toColor)
      }
      val tintBefore = curWaterTint
      val countBefore = rinseCount
      if (swap.needsRinse) {
        curWaterTint = blendColorsArgb(curWaterTint, swap.fromColor, 0.28f)
        rinseCount++
      }
      val wMult = when {
        swap.type == DeskTransitionType.BOTH_SWAP_AND_DIP -> 1.25f
        swap.needsRinse -> 1.18f
        else -> 1.0f
      }
      DeskPropTransition(
        afterStrokeIndex = swap.afterIdx,
        type = swap.type,
        fromTool = swap.fromTool,
        toTool = swap.toTool,
        fromColorArgb = swap.fromColor,
        toColorArgb = swap.toColor,
        fromPoint = swap.fromPt,
        toPoint = swap.toPt,
        needsWaterRinse = swap.needsRinse,
        mixedColorsBefore = mixedSnap,
        waterTintBeforeArgb = tintBefore,
        waterTintAfterArgb = curWaterTint,
        rinseCountBefore = countBefore,
        rinseCountAfter = rinseCount,
        startWeight = 0f,
        endWeight = cappedSingleW * wMult
      )
    }
  }

  /**
   * Samples exact pen flight position, empty tray slot (place back -> pick up physics),
   * progressive palette mixing swirls, water jar tint/ripple, zoom-out factor, and ASMR cues.
   */
  fun sampleTransition(
    tr: DeskPropTransition,
    tRaw: Float,
    inventory: DeskPropInventory
  ): DeskPropFrameState {
    val t = tRaw.coerceIn(0f, 1f)
    val zoomOut = when {
      t < 0.22f -> smoothStep(t / 0.22f)
      t > 0.78f -> smoothStep((1f - t) / 0.22f)
      else -> 1f
    }

    val fromSlot = inventory.slotCenterForTool(tr.fromTool)
    val toSlot = inventory.slotCenterForTool(tr.toTool)
    val wellSlot = inventory.wellCenterForColor(tr.toColorArgb)
    val jarPt = inventory.waterJarCenter
    val baseMurk = (tr.rinseCountBefore / 5f).coerceIn(0f, 0.85f)
    val afterMurk = (tr.rinseCountAfter / 5f).coerceIn(0f, 0.85f)

    return when (tr.type) {
      DeskTransitionType.TOOL_SWAP -> {
        // Two-step physical swap: old pen returns to its slot (fills) -> hand slides -> new pen lifts (empties)
        val (tip, lift) = when {
          t < 0.34f -> arcLerp(tr.fromPoint, fromSlot, t / 0.34f, inventory.paperHeight * 0.08f)
          t < 0.44f -> fromSlot to 0.05f
          t < 0.56f -> arcLerp(fromSlot, toSlot, (t - 0.44f) / 0.12f, inventory.paperHeight * 0.03f)
          t < 0.66f -> toSlot to 0.05f
          else -> arcLerp(toSlot, tr.toPoint, (t - 0.66f) / 0.34f, inventory.paperHeight * 0.08f)
        }
        val placedOld = t >= 0.40f
        val pickedNew = t >= 0.58f
        val emptySlot = when {
          !placedOld -> tr.fromTool
          pickedNew -> tr.toTool
          else -> null // brief instant where both tools sit neatly in the tray!
        }
        val activeSlot = if (t < 0.48f) tr.fromTool else tr.toTool
        val pulse = when {
          t in 0.32f..0.48f -> sin(((t - 0.32f) / 0.16f) * PI).toFloat().coerceIn(0f, 1f)
          t in 0.52f..0.72f -> sin(((t - 0.52f) / 0.20f) * PI).toFloat().coerceIn(0f, 1f)
          else -> 0f
        }
        val cue = when {
          t in 0.36f..0.43f -> trayCueForTool(tr.fromTool)
          t in 0.56f..0.63f -> trayCueForTool(tr.toTool)
          else -> DeskAudioCue.NONE
        }
        DeskPropFrameState(
          activeTransition = tr,
          transitionProgress = t,
          zoomOutFactor = zoomOut,
          penLiftFactor = lift,
          displayPenStyle = if (pickedNew) tr.toTool else tr.fromTool,
          emptyTrayTool = emptySlot,
          overridePenTip = tip,
          activeTrayTool = activeSlot,
          activeTrayPulse = pulse,
          mixedColorsHistory = tr.mixedColorsBefore,
          waterTintColorArgb = tr.waterTintBeforeArgb,
          waterMurkiness = baseMurk,
          audioCue = cue
        )
      }

      DeskTransitionType.COLOR_DIP -> {
        if (tr.needsWaterRinse) {
          // 3-stop wet rinse dance: Paper -> Water Jar swirl -> Curved Palette well -> Paper
          val (tip, lift) = when {
            t < 0.24f -> arcLerp(tr.fromPoint, jarPt, t / 0.24f, inventory.paperHeight * 0.08f)
            t < 0.44f -> {
              // Gentle circular brush swirl inside the water jar!
              val sw = (t - 0.24f) / 0.20f
              val ang = sw * PI * 3.0
              val rad = inventory.waterJarRadius * 0.26f
              Offset(jarPt.x + cos(ang).toFloat() * rad, jarPt.y + sin(ang).toFloat() * rad) to 0.04f
            }
            t < 0.58f -> arcLerp(jarPt, wellSlot, (t - 0.44f) / 0.14f, inventory.paperHeight * 0.06f)
            t < 0.70f -> wellSlot to 0.04f
            else -> arcLerp(wellSlot, tr.toPoint, (t - 0.70f) / 0.30f, inventory.paperHeight * 0.08f)
          }
          val rinsed = t >= 0.40f
          val dipped = t >= 0.64f
          val waterRip = if (t in 0.24f..0.64f) ((t - 0.24f) / 0.40f).coerceIn(0f, 1f) else 0f
          val palRip = if (t in 0.58f..0.88f) ((t - 0.58f) / 0.30f).coerceIn(0f, 1f) else 0f
          val cue = when {
            t in 0.28f..0.38f -> DeskAudioCue.WATER_SWISH
            t in 0.60f..0.68f -> DeskAudioCue.PAINT_DIP
            else -> DeskAudioCue.NONE
          }
          val curMixed = if (dipped && !tr.mixedColorsBefore.contains(tr.toColorArgb)) {
            tr.mixedColorsBefore + tr.toColorArgb
          } else tr.mixedColorsBefore
          DeskPropFrameState(
            activeTransition = tr,
            transitionProgress = t,
            zoomOutFactor = zoomOut,
            penLiftFactor = lift,
            displayPenStyle = tr.toTool,
            emptyTrayTool = tr.toTool,
            overridePenTip = tip,
            activePaletteColorArgb = tr.toColorArgb,
            activePaletteRipple = palRip,
            mixSmearPulse = if (dipped) palRip else 0f,
            dipTintColorArgb = when {
              dipped -> tr.toColorArgb
              rinsed -> DeskPropsEngine.CLEAN_WATER_ARGB
              else -> tr.fromColorArgb
            },
            mixedColorsHistory = curMixed,
            waterTintColorArgb = if (rinsed) tr.waterTintAfterArgb else tr.waterTintBeforeArgb,
            waterMurkiness = if (rinsed) afterMurk else baseMurk,
            waterRipple = waterRip,
            audioCue = cue
          )
        } else {
          // Direct crisp palette dip for dry/same-family color change
          val (tip, lift) = when {
            t < 0.42f -> arcLerp(tr.fromPoint, wellSlot, t / 0.42f, inventory.paperHeight * 0.08f)
            t < 0.56f -> wellSlot to 0.04f
            else -> arcLerp(wellSlot, tr.toPoint, (t - 0.56f) / 0.44f, inventory.paperHeight * 0.08f)
          }
          val dipped = t >= 0.48f
          val ripple = if (t in 0.44f..0.84f) ((t - 0.44f) / 0.40f).coerceIn(0f, 1f) else 0f
          val curMixed = if (dipped && !tr.mixedColorsBefore.contains(tr.toColorArgb)) {
            tr.mixedColorsBefore + tr.toColorArgb
          } else tr.mixedColorsBefore
          DeskPropFrameState(
            activeTransition = tr,
            transitionProgress = t,
            zoomOutFactor = zoomOut,
            penLiftFactor = lift,
            displayPenStyle = tr.toTool,
            emptyTrayTool = tr.toTool,
            overridePenTip = tip,
            activePaletteColorArgb = tr.toColorArgb,
            activePaletteRipple = ripple,
            mixSmearPulse = if (dipped) ripple else 0f,
            dipTintColorArgb = if (dipped) tr.toColorArgb else tr.fromColorArgb,
            mixedColorsHistory = curMixed,
            waterTintColorArgb = tr.waterTintBeforeArgb,
            waterMurkiness = baseMurk,
            audioCue = if (t in 0.46f..0.54f) DeskAudioCue.PAINT_DIP else DeskAudioCue.NONE
          )
        }
      }

      DeskTransitionType.BOTH_SWAP_AND_DIP -> {
        // Complete studio choreography: Return old tool -> Pick up new tool -> (Optional Water Rinse) -> Dip Palette -> Draw
        val (tip, lift) = when {
          t < 0.24f -> arcLerp(tr.fromPoint, fromSlot, t / 0.24f, inventory.paperHeight * 0.07f)
          t < 0.30f -> fromSlot to 0.05f
          t < 0.38f -> arcLerp(fromSlot, toSlot, (t - 0.30f) / 0.08f, inventory.paperHeight * 0.03f)
          t < 0.44f -> toSlot to 0.05f
          tr.needsWaterRinse && t < 0.58f -> arcLerp(toSlot, jarPt, (t - 0.44f) / 0.14f, inventory.paperHeight * 0.09f)
          tr.needsWaterRinse && t < 0.66f -> jarPt to 0.04f
          tr.needsWaterRinse && t < 0.74f -> arcLerp(jarPt, wellSlot, (t - 0.66f) / 0.08f, inventory.paperHeight * 0.05f)
          !tr.needsWaterRinse && t < 0.66f -> arcLerp(toSlot, wellSlot, (t - 0.44f) / 0.22f, inventory.paperHeight * 0.09f)
          t < 0.78f -> wellSlot to 0.04f
          else -> arcLerp(wellSlot, tr.toPoint, (t - 0.78f) / 0.22f, inventory.paperHeight * 0.07f)
        }
        val placedOld = t >= 0.27f
        val pickedNew = t >= 0.40f
        val rinsed = tr.needsWaterRinse && t >= 0.62f
        val dipped = t >= 0.72f
        val emptySlot = when {
          !placedOld -> tr.fromTool
          pickedNew -> tr.toTool
          else -> null
        }
        val activeSlot = if (t < 0.34f) tr.fromTool else tr.toTool
        val trayPulse = when {
          t in 0.22f..0.34f -> sin(((t - 0.22f) / 0.12f) * PI).toFloat().coerceIn(0f, 1f)
          t in 0.36f..0.50f -> sin(((t - 0.36f) / 0.14f) * PI).toFloat().coerceIn(0f, 1f)
          else -> 0f
        }
        val waterRip = if (tr.needsWaterRinse && t in 0.56f..0.82f) ((t - 0.56f) / 0.26f).coerceIn(0f, 1f) else 0f
        val palRip = if (t in 0.70f..0.94f) ((t - 0.70f) / 0.24f).coerceIn(0f, 1f) else 0f
        val cue = when {
          t in 0.24f..0.30f -> trayCueForTool(tr.fromTool)
          t in 0.38f..0.44f -> trayCueForTool(tr.toTool)
          tr.needsWaterRinse && t in 0.58f..0.65f -> DeskAudioCue.WATER_SWISH
          t in 0.71f..0.78f -> DeskAudioCue.PAINT_DIP
          else -> DeskAudioCue.NONE
        }
        val curMixed = if (dipped && !tr.mixedColorsBefore.contains(tr.toColorArgb)) {
          tr.mixedColorsBefore + tr.toColorArgb
        } else tr.mixedColorsBefore
        DeskPropFrameState(
          activeTransition = tr,
          transitionProgress = t,
          zoomOutFactor = zoomOut,
          penLiftFactor = lift,
          displayPenStyle = if (pickedNew) tr.toTool else tr.fromTool,
          emptyTrayTool = emptySlot,
          overridePenTip = tip,
          activeTrayTool = activeSlot,
          activeTrayPulse = trayPulse,
          activePaletteColorArgb = tr.toColorArgb,
          activePaletteRipple = palRip,
          mixSmearPulse = if (dipped) palRip else 0f,
          dipTintColorArgb = if (dipped) tr.toColorArgb else null,
          mixedColorsHistory = curMixed,
          waterTintColorArgb = if (rinsed) tr.waterTintAfterArgb else tr.waterTintBeforeArgb,
          waterMurkiness = if (rinsed) afterMurk else baseMurk,
          waterRipple = waterRip,
          audioCue = cue
        )
      }
    }
  }

  fun computeZoomWithProps(
    baseCamZoom: Float,
    zoomOutFactor: Float,
    zoomOutScale: Float = 0.60f
  ): Float {
    val f = zoomOutFactor.coerceIn(0f, 1f)
    if (f <= 0.001f) return baseCamZoom
    return baseCamZoom + (zoomOutScale - baseCamZoom) * f
  }

  fun resolvePenStyle(
    stroke: PencilStroke,
    defaultPenStyle: PenStyle,
    autoMatchBrushTool: Boolean
  ): PenStyle {
    if (!autoMatchBrushTool) return defaultPenStyle
    if (stroke.isEraser) return PenStyle.DIGITAL_STYLUS
    val grade = PencilPalette.getGrade(stroke.pencilGrade)
    return PenStyle.fromDrawingTool(grade.toolType)
  }

  fun colorDistance(a: Int, b: Int): Float {
    val dr = ((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)
    val dg = ((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)
    val db = (a and 0xFF) - (b and 0xFF)
    return sqrt((dr * dr + dg * dg + db * db).toFloat())
  }

  fun blendColorsArgb(base: Int, mix: Int, amount: Float): Int {
    val t = amount.coerceIn(0f, 1f)
    val r = (((base shr 16) and 0xFF) * (1f - t) + ((mix shr 16) and 0xFF) * t).toInt().coerceIn(0, 255)
    val g = (((base shr 8) and 0xFF) * (1f - t) + ((mix shr 8) and 0xFF) * t).toInt().coerceIn(0, 255)
    val b = ((base and 0xFF) * (1f - t) + (mix and 0xFF) * t).toInt().coerceIn(0, 255)
    return android.graphics.Color.rgb(r, g, b)
  }

  private fun arcLerp(a: Offset, b: Offset, uRaw: Float, arcLift: Float): Pair<Offset, Float> {
    val u = smoothStep(uRaw)
    val bell = sin(uRaw.coerceIn(0f, 1f) * PI).toFloat()
    val x = a.x + (b.x - a.x) * u
    val y = a.y + (b.y - a.y) * u - arcLift * bell
    return Offset(x, y) to bell
  }

  private fun smoothStep(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
  }
}
