package com.example.ui

import androidx.compose.ui.geometry.Offset
import com.example.model.DrawingToolType
import com.example.model.ExportCameraMode
import com.example.model.PenStyle
import com.example.model.PencilPalette
import com.example.model.PencilStroke
import com.example.model.StrokePoint
import com.example.model.TargetDurationPreset
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Snapshot of the smooth virtual camera at a specific playback/export moment.
 * Coordinates are in source paper space (0..paperWidth, 0..paperHeight).
 */
data class CameraFrameState(
  val zoom: Float,
  val centerX: Float,
  val centerY: Float
)

/**
 * Result of sampling the idle-pause-free stroke timeline at progress [0f..1f].
 */
data class TimelineSample(
  val completedStrokes: List<PencilStroke>,
  val activePartialStroke: PencilStroke?,
  val penTip: Offset?,
  val isPenTouching: Boolean = true,
  val penSpeedNorm: Float = 0.0f,
  val penTiltDeltaDeg: Float = 0.0f,
  val freshWetStrokes: List<Pair<PencilStroke, Float>> = emptyList(),
  val penPressure: Float = 0.65f,
  val activeToolType: DrawingToolType = DrawingToolType.PENCIL,
  val activeStrokeIndex: Int = -1,
  val deskProp: DeskPropFrameState = DeskPropFrameState(),
  val activeStrokeReveal: Float = 1.0f
)

/**
 * Cleaned, distance-weighted stroke segment with zero real-world idle wait time.
 */
data class PreparedStroke(
  val stroke: PencilStroke,
  val cumulativeDistances: FloatArray,
  val totalLength: Float,
  val weight: Float,
  val startWeight: Float,
  val endWeight: Float
)

/**
 * Shared engine for both RecordingPlaybackDialog live preview and GalleryExporter MP4 encoding.
 *
 * Solves two major problems:
 * 1. Idle Pauses / Frozen Pen: Strips empty/duplicate stationary points and replaces raw
 *    stroke-count or wall-clock pacing with pure arc-length (drawn distance) weighting, so
 *    taking a 10-minute break while drawing creates ZERO dead pause in the exported video.
 * 2. Smooth Anti-Jitter Camera Zoom: Precomputes a bidirectional smoothed (zero-phase)
 *    camera path so pen-following gently anticipates strokes, never snaps harshly, never
 *    shows blank borders outside the paper, and pulls back smoothly to 1.0x at the end.
 */
object ExportCameraEngine {

  private const val MIN_POINT_SPACING_PX = 1.2f
  private const val DOT_WEIGHT = 22f
  private const val MAX_SINGLE_STROKE_WEIGHT = 900f
  private const val CAMERA_SAMPLES = 240

  class PreparedTimeline(
    val strokes: List<PreparedStroke>,
    val totalWeight: Float,
    val contentCenterX: Float,
    val contentCenterY: Float,
    val paperWidth: Float,
    val paperHeight: Float,
    val deskPropInventory: DeskPropInventory? = null,
    val transitions: List<DeskPropTransition> = emptyList()
  ) {
    val isEmpty: Boolean get() = strokes.isEmpty()

    /**
     * Smoothly samples completed strokes, the currently drawing partial stroke
     * (with sub-segment linear interpolation), and exact pen tip position.
     */
    fun sampleAt(drawProgress: Float): TimelineSample {
      if (strokes.isEmpty()) {
        return TimelineSample(emptyList(), null, null)
      }
      val t = drawProgress.coerceIn(0f, 1f)
      if (t >= 1f) {
        val lastPt = strokes.last().stroke.points.lastOrNull()?.offset
        return TimelineSample(strokes.map { it.stroke }, null, lastPt)
      }

      val targetW = t * totalWeight
      val wetWindowW = (totalWeight * 0.055f).coerceAtLeast(18f)
      val completed = ArrayList<PencilStroke>(strokes.size)
      val wetList = ArrayList<Pair<PencilStroke, Float>>(8)

      for ((sIdx, ps) in strokes.withIndex()) {
        if (targetW >= ps.endWeight) {
          completed.add(ps.stroke)
          val ageW = targetW - ps.endWeight
          if (ageW < wetWindowW) {
            val wetness = (1f - ageW / wetWindowW).coerceIn(0f, 1f)
            wetList.add(ps.stroke to wetness)
          }
          continue
        }
        val psTool = if (ps.stroke.isEraser) DrawingToolType.ERASER else PencilPalette.getGrade(ps.stroke.pencilGrade).toolType
        if (targetW <= ps.startWeight) {
          // Check if targetW falls inside an animated Brush Tray swap / Color Palette dip right before this stroke
          val inv = deskPropInventory
          if (inv != null && transitions.isNotEmpty()) {
            val activeTr = transitions.firstOrNull { targetW >= it.startWeight && targetW < it.endWeight }
            if (activeTr != null) {
              val trFrac = ((targetW - activeTr.startWeight) / activeTr.weight).coerceIn(0f, 1f)
              val propState = DeskPropsEngine.sampleTransition(activeTr, trFrac, inv)
              return TimelineSample(
                completedStrokes = completed,
                activePartialStroke = null,
                penTip = propState.overridePenTip ?: activeTr.fromPoint,
                isPenTouching = false,
                penSpeedNorm = 0.25f,
                penTiltDeltaDeg = -3.5f * propState.penLiftFactor,
                freshWetStrokes = wetList,
                penPressure = 0.0f,
                activeToolType = psTool,
                activeStrokeIndex = -1,
                deskProp = propState
              )
            }
          }
          // Very start of timeline or brief pen lift between strokes
          val tip = if (completed.isNotEmpty()) {
            ps.stroke.points.firstOrNull()?.offset ?: completed.last().points.lastOrNull()?.offset
          } else {
            ps.stroke.points.firstOrNull()?.offset
          }
          return TimelineSample(
            completedStrokes = completed,
            activePartialStroke = null,
            penTip = tip,
            isPenTouching = false,
            penSpeedNorm = 0.0f,
            penTiltDeltaDeg = -2.2f,
            freshWetStrokes = wetList,
            penPressure = 0.0f,
            activeToolType = psTool,
            activeStrokeIndex = -1
          )
        }

        // Inside this stroke: map local fraction [0..1]
        val localFrac = ((targetW - ps.startWeight) / ps.weight).coerceIn(0f, 1f)
        // Fill operations (flood / lasso / gradient) reveal smoothly from tap/axis instead of popping in
        if (ps.stroke.isFillOperation) {
          val fop = ps.stroke.fillOp!!
          val tip = if (fop.kind == com.example.model.FillOpKind.GRADIENT) {
            Offset(
              fop.gradStartX + (fop.gradEndX - fop.gradStartX) * localFrac,
              fop.gradStartY + (fop.gradEndY - fop.gradStartY) * localFrac
            )
          } else {
            Offset(fop.tapX, fop.tapY)
          }
          return TimelineSample(
            completedStrokes = completed,
            activePartialStroke = ps.stroke,
            penTip = tip,
            isPenTouching = false,
            penSpeedNorm = 0.2f,
            penTiltDeltaDeg = 0f,
            freshWetStrokes = wetList,
            penPressure = 0.5f,
            activeToolType = DrawingToolType.WATERCOLOR,
            activeStrokeIndex = sIdx,
            activeStrokeReveal = localFrac
          )
        }
        val pts = ps.stroke.points
        if (pts.size <= 1 || ps.totalLength <= 0.01f) {
          wetList.add(ps.stroke to 1.0f)
          return TimelineSample(
            completedStrokes = completed,
            activePartialStroke = ps.stroke,
            penTip = pts.firstOrNull()?.offset,
            isPenTouching = true,
            penSpeedNorm = 0.15f,
            penTiltDeltaDeg = 0f,
            freshWetStrokes = wetList,
            penPressure = pts.firstOrNull()?.pressure ?: 0.65f,
            activeToolType = psTool,
            activeStrokeIndex = sIdx
          )
        }

        val targetDist = localFrac * ps.totalLength
        val cum = ps.cumulativeDistances
        var segIdx = 0
        while (segIdx < cum.size - 2 && cum[segIdx + 1] < targetDist) {
          segIdx++
        }
        val d0 = cum[segIdx]
        val d1 = cum[segIdx + 1]
        val segLen = (d1 - d0).coerceAtLeast(0f)
        val segFrac = if (d1 > d0) ((targetDist - d0) / (d1 - d0)).coerceIn(0f, 1f) else 1f
        val p0 = pts[segIdx]
        val p1 = pts[segIdx + 1]
        val dx = p1.offset.x - p0.offset.x
        val dy = p1.offset.y - p0.offset.y
        val interpOffset = Offset(p0.offset.x + dx * segFrac, p0.offset.y + dy * segFrac)
        val interpPressure = p0.pressure + (p1.pressure - p0.pressure) * segFrac

        val speedNorm = (segLen / 28f).coerceIn(0f, 1f)
        val tiltDelta = ((dx / segLen.coerceAtLeast(1f)) * 4.5f).coerceIn(-4.8f, 4.8f)

        val partialPts = ArrayList<StrokePoint>(segIdx + 2)
        for (k in 0..segIdx) {
          partialPts.add(pts[k])
        }
        partialPts.add(StrokePoint(interpOffset, interpPressure, p0.timestampMs))
        val partialStroke = ps.stroke.copy(points = partialPts)
        wetList.add(partialStroke to 1.0f)

        return TimelineSample(
          completedStrokes = completed,
          activePartialStroke = partialStroke,
          penTip = interpOffset,
          isPenTouching = true,
          penSpeedNorm = speedNorm,
          penTiltDeltaDeg = tiltDelta,
          freshWetStrokes = wetList,
          penPressure = interpPressure.coerceIn(0.15f, 1.0f),
          activeToolType = psTool,
          activeStrokeIndex = sIdx
        )
      }

      val lastPt = strokes.last().stroke.points.lastOrNull()?.offset
      return TimelineSample(
        completedStrokes = completed,
        activePartialStroke = null,
        penTip = lastPt,
        isPenTouching = false,
        penSpeedNorm = 0f,
        penTiltDeltaDeg = 0f,
        freshWetStrokes = wetList
      )
    }

    /**
     * Estimates a natural baseline frame count at 1.0x speed (30fps) driven by actual
     * drawn strokes & arc length, completely immune to real-world idle pauses.
     */
    fun computeBaseFrameCount(): Int {
      if (strokes.isEmpty()) return 60
      // Combine stroke count and drawn distance so short writing stays crisp & long art breathes naturally
      val lengthBased = (totalWeight / 38f).toInt()
      val strokeBased = (strokes.size * 2.2f).toInt()
      return max(strokeBased, lengthBased).coerceIn(60, 900)
    }
  }

  /**
   * Sanitizes raw recorded strokes into an idle-pause-free, distance-weighted timeline.
   */
  fun prepareTimeline(
    rawStrokes: List<PencilStroke>,
    paperWidth: Float,
    paperHeight: Float,
    enableDeskProps: Boolean = false,
    defaultPenStyle: PenStyle = PenStyle.DIGITAL_STYLUS,
    autoMatchBrushTool: Boolean = true,
    durationPreset: TargetDurationPreset = TargetDurationPreset.REEL_30S
  ): PreparedTimeline {
    if (rawStrokes.isEmpty()) {
      return PreparedTimeline(emptyList(), 0f, paperWidth / 2f, paperHeight / 2f, paperWidth, paperHeight)
    }

    val prepared = ArrayList<PreparedStroke>(rawStrokes.size)
    var runningWeight = 0f
    var minX = Float.MAX_VALUE
    var maxX = -Float.MAX_VALUE
    var minY = Float.MAX_VALUE
    var maxY = -Float.MAX_VALUE
    var hasBounds = false

    for (raw in rawStrokes) {
      if (raw.isFillOperation) {
        val fop = raw.fillOp!!
        val fillWeight = 220f
        if (prepared.isNotEmpty() && raw.deliberatePauseBeforeMs > 0L) {
          val pauseW = computeDeliberatePauseWeight(raw.deliberatePauseBeforeMs, runningWeight)
          runningWeight += pauseW
        }
        if (fop.kind != com.example.model.FillOpKind.GRADIENT) {
          minX = min(minX, fop.tapX.coerceIn(0f, paperWidth))
          maxX = max(maxX, fop.tapX.coerceIn(0f, paperWidth))
          minY = min(minY, fop.tapY.coerceIn(0f, paperHeight))
          maxY = max(maxY, fop.tapY.coerceIn(0f, paperHeight))
          hasBounds = true
        }
        val cleanFill = raw.copy(startTimeMs = 0L)
        prepared.add(
          PreparedStroke(
            stroke = cleanFill,
            cumulativeDistances = FloatArray(cleanFill.points.size.coerceAtLeast(1)),
            totalLength = fillWeight,
            weight = fillWeight,
            startWeight = runningWeight,
            endWeight = runningWeight + fillWeight
          )
        )
        runningWeight += fillWeight
        continue
      }
      if (raw.points.isEmpty()) continue

      // Deduplicate consecutive stationary points so the pen never stalls in place
      val cleanedPts = ArrayList<StrokePoint>(raw.points.size)
      var prevOffset: Offset? = null
      for (i in raw.points.indices) {
        val pt = raw.points[i]
        val isLast = (i == raw.points.lastIndex)
        if (prevOffset == null || isLast || hypot(pt.offset.x - prevOffset.x, pt.offset.y - prevOffset.y) >= MIN_POINT_SPACING_PX) {
          // Zero out real-world timestamp gaps so idle breaks never exist in timeline
          cleanedPts.add(pt.copy(timestampMs = 0L))
          prevOffset = pt.offset

          val x = pt.offset.x
          val y = pt.offset.y
          if (!raw.isEraser && x.isFinite() && y.isFinite()) {
            minX = min(minX, x.coerceIn(0f, paperWidth))
            maxX = max(maxX, x.coerceIn(0f, paperWidth))
            minY = min(minY, y.coerceIn(0f, paperHeight))
            maxY = max(maxY, y.coerceIn(0f, paperHeight))
            hasBounds = true
          }
        }
      }

      if (cleanedPts.isEmpty()) continue

      // Compute cumulative arc length
      val cumDist = FloatArray(cleanedPts.size)
      cumDist[0] = 0f
      var len = 0f
      for (i in 1 until cleanedPts.size) {
        val p0 = cleanedPts[i - 1].offset
        val p1 = cleanedPts[i].offset
        val d = hypot(p1.x - p0.x, p1.y - p0.y)
        len += d
        cumDist[i] = len
      }

      // Skip zero-length duplicate eraser taps so they don't stall playback
      if (raw.isEraser && len < 2f && cleanedPts.size <= 1) continue

      val strokeWeight = if (len < 3f) {
        // Intentional dot: quick crisp tap weight so it never stalls the video
        DOT_WEIGHT
      } else {
        // Slightly sub-linear curve so tiny letters stay readable and huge sweeps don't drag
        val base = len.coerceIn(DOT_WEIGHT, MAX_SINGLE_STROKE_WEIGHT)
        if (raw.isEraser) base * 0.7f else base
      }

      if (prepared.isNotEmpty() && raw.deliberatePauseBeforeMs > 0L) {
        val pauseW = computeDeliberatePauseWeight(raw.deliberatePauseBeforeMs, runningWeight)
        runningWeight += pauseW
      }

      val cleanStroke = raw.copy(points = cleanedPts, startTimeMs = 0L)
      prepared.add(
        PreparedStroke(
          stroke = cleanStroke,
          cumulativeDistances = cumDist,
          totalLength = len,
          weight = strokeWeight,
          startWeight = runningWeight,
          endWeight = runningWeight + strokeWeight
        )
      )
      runningWeight += strokeWeight
    }

    val centerX = if (hasBounds) (minX + maxX) / 2f else paperWidth / 2f
    val centerY = if (hasBounds) (minY + maxY) / 2f else paperHeight / 2f

    if (!enableDeskProps || prepared.isEmpty()) {
      return PreparedTimeline(
        strokes = prepared,
        totalWeight = runningWeight.coerceAtLeast(1f),
        contentCenterX = centerX.coerceIn(0f, paperWidth),
        contentCenterY = centerY.coerceIn(0f, paperHeight),
        paperWidth = paperWidth,
        paperHeight = paperHeight
      )
    }

    val inventory = DeskPropsEngine.buildInventory(
      strokes = prepared.map { it.stroke },
      paperWidth = paperWidth,
      paperHeight = paperHeight,
      defaultPenStyle = defaultPenStyle,
      autoMatchBrushTool = autoMatchBrushTool
    )
    val plannedSwaps = DeskPropsEngine.planTransitions(
      preparedStrokes = prepared,
      inventory = inventory,
      drawWeightSum = runningWeight,
      defaultPenStyle = defaultPenStyle,
      autoMatchBrushTool = autoMatchBrushTool,
      durationPreset = durationPreset
    )
    if (plannedSwaps.isEmpty()) {
      return PreparedTimeline(
        strokes = prepared,
        totalWeight = runningWeight.coerceAtLeast(1f),
        contentCenterX = centerX.coerceIn(0f, paperWidth),
        contentCenterY = centerY.coerceIn(0f, paperHeight),
        paperWidth = paperWidth,
        paperHeight = paperHeight,
        deskPropInventory = inventory,
        transitions = emptyList()
      )
    }

    // Re-index stroke & transition weights interleaved strictly in drawing order
    val swapsByStroke = plannedSwaps.associateBy { it.afterStrokeIndex }
    val shiftedStrokes = ArrayList<PreparedStroke>(prepared.size)
    val shiftedTransitions = ArrayList<DeskPropTransition>(plannedSwaps.size)
    var cursorW = 0f
    for (i in prepared.indices) {
      val ps = prepared[i]
      val sStart = cursorW
      val sEnd = sStart + ps.weight
      shiftedStrokes.add(ps.copy(startWeight = sStart, endWeight = sEnd))
      cursorW = sEnd

      val swap = swapsByStroke[i]
      if (swap != null) {
        val tStart = cursorW
        val tEnd = tStart + swap.weight
        shiftedTransitions.add(swap.copy(startWeight = tStart, endWeight = tEnd))
        cursorW = tEnd
      }
    }

    return PreparedTimeline(
      strokes = shiftedStrokes,
      totalWeight = cursorW.coerceAtLeast(1f),
      contentCenterX = centerX.coerceIn(0f, paperWidth),
      contentCenterY = centerY.coerceIn(0f, paperHeight),
      paperWidth = paperWidth,
      paperHeight = paperHeight,
      deskPropInventory = inventory,
      transitions = shiftedTransitions
    )
  }

  /**
   * Maps an intentional beat duration (ms) to timeline arc-length weight so ~1000ms
   * reads as a crisp ~0.5–1.0s breath in both preview and exported MP4 without dominating short clips.
   */
  internal fun computeDeliberatePauseWeight(pauseMs: Long, accumulatedWeight: Float): Float {
    val clampedSec = (pauseMs / 1000f).coerceIn(0.3f, 2.0f)
    val base = (accumulatedWeight.coerceAtLeast(900f) * 0.085f) * clampedSec
    return base.coerceIn(180f, 900f)
  }

  /**
   * Precomputes a silky-smooth, zero-phase camera path matching [mode].
   * Always pulls back gracefully to 1.0x at the end so viewers see the finished work.
   */
  fun buildCameraTrack(
    timeline: PreparedTimeline,
    mode: ExportCameraMode
  ): List<CameraFrameState> {
    val w = timeline.paperWidth
    val h = timeline.paperHeight
    val cx0 = w / 2f
    val cy0 = h / 2f

    if (mode == ExportCameraMode.FIXED || timeline.isEmpty) {
      return List(CAMERA_SAMPLES) { CameraFrameState(1.0f, cx0, cy0) }
    }

    if (mode == ExportCameraMode.GENTLE_ZOOM) {
      val maxZ = mode.maxZoom
      val targetX = timeline.contentCenterX
      val targetY = timeline.contentCenterY
      return List(CAMERA_SAMPLES) { idx ->
        val u = idx.toFloat() / (CAMERA_SAMPLES - 1).toFloat()
        // Smooth ease-in during first 18%, hold subtle breathing zoom, smooth reveal last 18%
        val envelope = when {
          u < 0.18f -> smoothStep(u / 0.18f)
          u > 0.82f -> smoothStep((1f - u) / 0.18f)
          else -> 1.0f
        }
        val z = 1.0f + (maxZ - 1.0f) * envelope
        // Subtle gentle drift from upper-left/start toward content center
        val driftX = cx0 + (targetX - cx0) * envelope
        val driftY = cy0 + (targetY - cy0) * envelope
        clampCamera(z, driftX, driftY, w, h)
      }
    }

    // PEN_FOLLOW & CINEMATIC_SMART:
    // Sample raw pen targets + local detail intensity, then apply bidirectional Gaussian smoothing
    val rawX = FloatArray(CAMERA_SAMPLES)
    val rawY = FloatArray(CAMERA_SAMPLES)
    val rawZ = FloatArray(CAMERA_SAMPLES)
    val isSmartBeat = (mode == ExportCameraMode.CINEMATIC_SMART)

    var lastValidX = timeline.contentCenterX
    var lastValidY = timeline.contentCenterY

    for (idx in 0 until CAMERA_SAMPLES) {
      val u = idx.toFloat() / (CAMERA_SAMPLES - 1).toFloat()
      val sample = timeline.sampleAt(u)
      val tip = sample.penTip
      if (tip != null && tip.x.isFinite() && tip.y.isFinite()) {
        lastValidX = tip.x.coerceIn(0f, w)
        lastValidY = tip.y.coerceIn(0f, h)
      }

      // Compute desired zoom beat for CINEMATIC_SMART:
      // Short/fine detail strokes (eyes, Bangla যুক্তাক্ষর, কার-চিহ্ন) -> closer detail zoom
      // Long sweeping lines -> wider establishing view so viewer never gets lost
      val targetZoomBeat = if (isSmartBeat) {
        val activeLen = sample.activePartialStroke?.let { s ->
          var total = 0f
          for (i in 1 until s.points.size) {
            total += hypot(s.points[i].offset.x - s.points[i - 1].offset.x, s.points[i].offset.y - s.points[i - 1].offset.y)
          }
          total
        } ?: 60f
        // Map short strokes (<80px) toward maxZoom, long sweeps (>360px) toward 1.12x
        val detailFactor = (1f - ((activeLen - 60f) / 300f)).coerceIn(0f, 1f)
        // Subtle gentle breathing rhythm so even steady sections feel alive
        val breath = (0.04f * kotlin.math.sin(u * Math.PI * 3.0).toFloat()).coerceIn(-0.04f, 0.04f)
        (1.12f + (mode.maxZoom - 1.12f) * detailFactor + breath).coerceIn(1.06f, mode.maxZoom)
      } else {
        mode.maxZoom
      }

      // Pull camera slightly toward page center when zoomed out, tighter on pen when zoomed in
      val followWeight = if (isSmartBeat) (0.72f + (targetZoomBeat - 1f) * 0.22f).coerceIn(0.72f, 0.90f) else 0.86f
      rawX[idx] = lastValidX * followWeight + cx0 * (1f - followWeight)
      rawY[idx] = lastValidY * followWeight + cy0 * (1f - followWeight)

      // Smooth zoom-in over first 10%, slow dolly-out reveal over final 16%
      val envelope = when {
        u < 0.10f -> smoothStep(u / 0.10f)
        u > 0.84f -> smoothStep((1f - u) / 0.16f)
        else -> 1.0f
      }
      rawZ[idx] = 1.0f + (targetZoomBeat - 1.0f) * envelope
    }

    // Bidirectional zero-phase smoothing removes all harsh jumps and anticipates stroke turns
    val smoothX = smoothBidirectional(rawX, alpha = if (isSmartBeat) 0.12f else 0.14f, passes = 3)
    val smoothY = smoothBidirectional(rawY, alpha = if (isSmartBeat) 0.12f else 0.14f, passes = 3)
    val smoothZ = smoothBidirectional(rawZ, alpha = if (isSmartBeat) 0.10f else 0.18f, passes = 3)

    return List(CAMERA_SAMPLES) { idx ->
      val u = idx.toFloat() / (CAMERA_SAMPLES - 1).toFloat()
      // Force exact 1.0x framing at the very end for a seamless handoff to the 10-second final hold
      val z = if (u > 0.96f) 1.0f else smoothZ[idx].coerceIn(1.0f, mode.maxZoom)
      clampCamera(z, smoothX[idx], smoothY[idx], w, h)
    }
  }

  /**
   * Evaluates the precomputed camera track at normalized draw progress [0f..1f].
   * When [isFinalHold] is true (after drawing completes), returns smooth pull-back to 1.0x.
   */
  fun sampleCamera(
    track: List<CameraFrameState>,
    drawProgress: Float,
    isFinalHold: Boolean,
    paperWidth: Float,
    paperHeight: Float
  ): CameraFrameState {
    if (track.isEmpty() || isFinalHold) {
      return CameraFrameState(1.0f, paperWidth / 2f, paperHeight / 2f)
    }
    val fIdx = drawProgress.coerceIn(0f, 1f) * (track.size - 1)
    val i0 = fIdx.toInt().coerceIn(0, track.size - 1)
    val i1 = (i0 + 1).coerceIn(0, track.size - 1)
    val frac = fIdx - i0
    val a = track[i0]
    val b = track[i1]
    return clampCamera(
      zoom = a.zoom + (b.zoom - a.zoom) * frac,
      centerX = a.centerX + (b.centerX - a.centerX) * frac,
      centerY = a.centerY + (b.centerY - a.centerY) * frac,
      paperWidth = paperWidth,
      paperHeight = paperHeight
    )
  }

  private fun smoothBidirectional(input: FloatArray, alpha: Float, passes: Int): FloatArray {
    var current = input.copyOf()
    val n = current.size
    if (n <= 1) return current

    repeat(passes) {
      val forward = FloatArray(n)
      forward[0] = current[0]
      for (i in 1 until n) {
        forward[i] = forward[i - 1] + alpha * (current[i] - forward[i - 1])
      }
      val backward = FloatArray(n)
      backward[n - 1] = forward[n - 1]
      for (i in n - 2 downTo 0) {
        backward[i] = backward[i + 1] + alpha * (forward[i] - backward[i + 1])
      }
      current = backward
    }
    return current
  }

  private fun clampCamera(
    zoom: Float,
    centerX: Float,
    centerY: Float,
    paperWidth: Float,
    paperHeight: Float
  ): CameraFrameState {
    val z = zoom.coerceAtLeast(1.0f)
    if (z <= 1.001f) {
      return CameraFrameState(1.0f, paperWidth / 2f, paperHeight / 2f)
    }
    val halfW = paperWidth / (2f * z)
    val halfH = paperHeight / (2f * z)
    val cx = centerX.coerceIn(halfW, paperWidth - halfW)
    val cy = centerY.coerceIn(halfH, paperHeight - halfH)
    return CameraFrameState(z, cx, cy)
  }

  private fun smoothStep(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
  }
}
