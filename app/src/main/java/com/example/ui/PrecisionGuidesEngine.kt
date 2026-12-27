package com.example.ui

import androidx.compose.ui.geometry.Offset
import com.example.model.GuideType
import com.example.model.PrecisionGuideState
import com.example.model.StrokePoint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class GuideHandle {
  NONE,
  RULER_CENTER,
  RULER_ROTATE,
  CIRCLE_CENTER,
  CIRCLE_RADIUS,
  ELLIPSE_CENTER,
  ELLIPSE_RX,
  ELLIPSE_RY,
  ELLIPSE_ROTATE,
  BEZIER_P0,
  BEZIER_P1,
  BEZIER_P2,
  BEZIER_P3,
  VP1,
  VP2,
  VP3,
  VP_TOP,
  FREE_SYM_CENTER,
  FREE_SYM_ROTATE
}

/**
 * Pure mathematical engine for Precision Guides & Free Symmetry.
 * Zero rendering side effects and never exported to PNG or MP4.
 */
object PrecisionGuidesEngine {

  private const val RULER_HANDLE_OFFSET = 210f
  private const val SYM_HANDLE_OFFSET = 210f

  fun rulerRotateHandlePos(state: PrecisionGuideState): Offset {
    val rad = Math.toRadians(state.rulerAngleDeg.toDouble())
    return Offset(
      state.rulerCenter.x + cos(rad).toFloat() * RULER_HANDLE_OFFSET,
      state.rulerCenter.y + sin(rad).toFloat() * RULER_HANDLE_OFFSET
    )
  }

  fun freeSymRotateHandlePos(state: PrecisionGuideState): Offset {
    val rad = Math.toRadians(state.freeSymAngleDeg.toDouble())
    return Offset(
      state.freeSymCenter.x + cos(rad).toFloat() * SYM_HANDLE_OFFSET,
      state.freeSymCenter.y + sin(rad).toFloat() * SYM_HANDLE_OFFSET
    )
  }

  fun circleRadiusHandlePos(state: PrecisionGuideState): Offset =
    Offset(state.circleCenter.x + state.circleRadius, state.circleCenter.y)

  fun ellipseRxHandlePos(state: PrecisionGuideState): Offset {
    val rad = Math.toRadians(state.ellipseAngleDeg.toDouble())
    return Offset(
      state.ellipseCenter.x + cos(rad).toFloat() * state.ellipseRx,
      state.ellipseCenter.y + sin(rad).toFloat() * state.ellipseRx
    )
  }

  fun ellipseRyHandlePos(state: PrecisionGuideState): Offset {
    val rad = Math.toRadians(state.ellipseAngleDeg.toDouble())
    return Offset(
      state.ellipseCenter.x - sin(rad).toFloat() * state.ellipseRy,
      state.ellipseCenter.y + cos(rad).toFloat() * state.ellipseRy
    )
  }

  fun ellipseRotateHandlePos(state: PrecisionGuideState): Offset {
    val rad = Math.toRadians(state.ellipseAngleDeg.toDouble())
    val d = state.ellipseRy + 68f
    return Offset(
      state.ellipseCenter.x + sin(rad).toFloat() * d,
      state.ellipseCenter.y - cos(rad).toFloat() * d
    )
  }

  /**
   * Returns the closest draggable handle within hitRadius (computed from 48dp in screen space).
   */
  fun hitTestHandle(canvasPos: Offset, state: PrecisionGuideState, zoomScale: Float): GuideHandle {
    if (state.activeType == GuideType.NONE || !state.isVisible) return GuideHandle.NONE
    val hitR = (42f / zoomScale.coerceAtLeast(0.15f)).coerceAtLeast(36f)
    fun near(p: Offset) = hypot(canvasPos.x - p.x, canvasPos.y - p.y) <= hitR

    return when (state.activeType) {
      GuideType.NONE -> GuideHandle.NONE
      GuideType.STRAIGHT_RULER -> when {
        near(rulerRotateHandlePos(state)) -> GuideHandle.RULER_ROTATE
        near(state.rulerCenter) -> GuideHandle.RULER_CENTER
        else -> GuideHandle.NONE
      }
      GuideType.CIRCLE -> when {
        near(circleRadiusHandlePos(state)) -> GuideHandle.CIRCLE_RADIUS
        near(state.circleCenter) -> GuideHandle.CIRCLE_CENTER
        else -> GuideHandle.NONE
      }
      GuideType.ELLIPSE -> when {
        near(ellipseRotateHandlePos(state)) -> GuideHandle.ELLIPSE_ROTATE
        near(ellipseRxHandlePos(state)) -> GuideHandle.ELLIPSE_RX
        near(ellipseRyHandlePos(state)) -> GuideHandle.ELLIPSE_RY
        near(state.ellipseCenter) -> GuideHandle.ELLIPSE_CENTER
        else -> GuideHandle.NONE
      }
      GuideType.CURVE_BEZIER -> when {
        near(state.bezierP0) -> GuideHandle.BEZIER_P0
        near(state.bezierP1) -> GuideHandle.BEZIER_P1
        near(state.bezierP2) -> GuideHandle.BEZIER_P2
        near(state.bezierP3) -> GuideHandle.BEZIER_P3
        else -> GuideHandle.NONE
      }
      GuideType.PERSPECTIVE_1PT -> if (near(state.vp1)) GuideHandle.VP1 else GuideHandle.NONE
      GuideType.PERSPECTIVE_2PT -> when {
        near(state.vp2) -> GuideHandle.VP2
        near(state.vp3) -> GuideHandle.VP3
        else -> GuideHandle.NONE
      }
      GuideType.PERSPECTIVE_3PT -> when {
        near(state.vp2) -> GuideHandle.VP2
        near(state.vp3) -> GuideHandle.VP3
        near(state.vpTop) -> GuideHandle.VP_TOP
        else -> GuideHandle.NONE
      }
      GuideType.FREE_SYMMETRY -> when {
        near(freeSymRotateHandlePos(state)) -> GuideHandle.FREE_SYM_ROTATE
        near(state.freeSymCenter) -> GuideHandle.FREE_SYM_CENTER
        else -> GuideHandle.NONE
      }
    }
  }

  fun applyHandleDrag(
    state: PrecisionGuideState,
    handle: GuideHandle,
    canvasPos: Offset
  ): PrecisionGuideState = when (handle) {
    GuideHandle.NONE -> state
    GuideHandle.RULER_CENTER -> state.copy(rulerCenter = canvasPos)
    GuideHandle.RULER_ROTATE -> {
      val deg = (atan2(canvasPos.y - state.rulerCenter.y, canvasPos.x - state.rulerCenter.x) * 180.0 / PI).toFloat()
      state.copy(rulerAngleDeg = normalizeDeg(deg))
    }
    GuideHandle.CIRCLE_CENTER -> state.copy(circleCenter = canvasPos)
    GuideHandle.CIRCLE_RADIUS -> {
      val r = hypot(canvasPos.x - state.circleCenter.x, canvasPos.y - state.circleCenter.y).coerceIn(28f, 1800f)
      state.copy(circleRadius = r)
    }
    GuideHandle.ELLIPSE_CENTER -> state.copy(ellipseCenter = canvasPos)
    GuideHandle.ELLIPSE_RX -> {
      val rx = hypot(canvasPos.x - state.ellipseCenter.x, canvasPos.y - state.ellipseCenter.y).coerceIn(28f, 1800f)
      state.copy(ellipseRx = rx)
    }
    GuideHandle.ELLIPSE_RY -> {
      val ry = hypot(canvasPos.x - state.ellipseCenter.x, canvasPos.y - state.ellipseCenter.y).coerceIn(28f, 1800f)
      state.copy(ellipseRy = ry)
    }
    GuideHandle.ELLIPSE_ROTATE -> {
      val deg = (atan2(canvasPos.y - state.ellipseCenter.y, canvasPos.x - state.ellipseCenter.x) * 180.0 / PI).toFloat() + 90f
      state.copy(ellipseAngleDeg = normalizeDeg(deg))
    }
    GuideHandle.BEZIER_P0 -> state.copy(bezierP0 = canvasPos)
    GuideHandle.BEZIER_P1 -> state.copy(bezierP1 = canvasPos)
    GuideHandle.BEZIER_P2 -> state.copy(bezierP2 = canvasPos)
    GuideHandle.BEZIER_P3 -> state.copy(bezierP3 = canvasPos)
    GuideHandle.VP1 -> state.copy(vp1 = canvasPos)
    GuideHandle.VP2 -> state.copy(vp2 = canvasPos)
    GuideHandle.VP3 -> state.copy(vp3 = canvasPos)
    GuideHandle.VP_TOP -> state.copy(vpTop = canvasPos)
    GuideHandle.FREE_SYM_CENTER -> state.copy(freeSymCenter = canvasPos)
    GuideHandle.FREE_SYM_ROTATE -> {
      val deg = (atan2(canvasPos.y - state.freeSymCenter.y, canvasPos.x - state.freeSymCenter.x) * 180.0 / PI).toFloat()
      state.copy(freeSymAngleDeg = normalizeDeg(deg))
    }
  }

  /**
   * Computes a snapped canvas coordinate along the active precision guide.
   * For perspective guides, locks onto either vertical/horizontal axis or the ray toward
   * the chosen vanishing point (locked once per stroke for rock-solid straight architectural lines).
   */
  fun snapPoint(
    point: Offset,
    state: PrecisionGuideState,
    strokeStart: Offset,
    lockedPerspectiveRayDir: Offset?
  ): Pair<Offset, Offset?> {
    if (state.activeType == GuideType.NONE || !state.snapEnabled) {
      return point to null
    }

    return when (state.activeType) {
      GuideType.NONE, GuideType.FREE_SYMMETRY -> point to null

      GuideType.STRAIGHT_RULER -> {
        val rad = Math.toRadians(state.rulerAngleDeg.toDouble())
        val ux = cos(rad).toFloat()
        val uy = sin(rad).toFloat()
        val dx = point.x - state.rulerCenter.x
        val dy = point.y - state.rulerCenter.y
        val proj = dx * ux + dy * uy
        Offset(state.rulerCenter.x + ux * proj, state.rulerCenter.y + uy * proj) to null
      }

      GuideType.CIRCLE -> {
        val dx = point.x - state.circleCenter.x
        val dy = point.y - state.circleCenter.y
        val len = hypot(dx, dy)
        if (len < 1f) {
          Offset(state.circleCenter.x + state.circleRadius, state.circleCenter.y) to null
        } else {
          Offset(
            state.circleCenter.x + (dx / len) * state.circleRadius,
            state.circleCenter.y + (dy / len) * state.circleRadius
          ) to null
        }
      }

      GuideType.ELLIPSE -> {
        val rad = Math.toRadians(-state.ellipseAngleDeg.toDouble())
        val c = cos(rad).toFloat()
        val s = sin(rad).toFloat()
        val dx = point.x - state.ellipseCenter.x
        val dy = point.y - state.ellipseCenter.y
        val lx = dx * c - dy * s
        val ly = dx * s + dy * c
        val ang = atan2(ly / state.ellipseRy.coerceAtLeast(1f), lx / state.ellipseRx.coerceAtLeast(1f))
        val ex = cos(ang) * state.ellipseRx
        val ey = sin(ang) * state.ellipseRy
        // Rotate back
        Offset(
          state.ellipseCenter.x + ex * c + ey * s,
          state.ellipseCenter.y - ex * s + ey * c
        ) to null
      }

      GuideType.CURVE_BEZIER -> {
        var best = state.bezierP0
        var bestDistSq = Float.MAX_VALUE
        val samples = 64
        for (i in 0..samples) {
          val t = i.toFloat() / samples.toFloat()
          val p = evalCubicBezier(state.bezierP0, state.bezierP1, state.bezierP2, state.bezierP3, t)
          val d2 = (point.x - p.x) * (point.x - p.x) + (point.y - p.y) * (point.y - p.y)
          if (d2 < bestDistSq) {
            bestDistSq = d2
            best = p
          }
        }
        best to null
      }

      GuideType.PERSPECTIVE_1PT, GuideType.PERSPECTIVE_2PT, GuideType.PERSPECTIVE_3PT -> {
        val dir = lockedPerspectiveRayDir ?: run {
          val moveDx = point.x - strokeStart.x
          val moveDy = point.y - strokeStart.y
          val moveLen = hypot(moveDx, moveDy)
          if (moveLen < 10f) return point to null
          val mx = moveDx / moveLen
          val my = moveDy / moveLen

          val candidates = mutableListOf<Offset>()
          when (state.activeType) {
            GuideType.PERSPECTIVE_1PT -> {
              candidates.add(normalize(state.vp1 - strokeStart))
              candidates.add(Offset(1f, 0f)) // horizon/horizontal
              candidates.add(Offset(0f, 1f)) // vertical
            }
            GuideType.PERSPECTIVE_2PT -> {
              candidates.add(normalize(state.vp2 - strokeStart))
              candidates.add(normalize(state.vp3 - strokeStart))
              candidates.add(Offset(0f, 1f)) // vertical
            }
            GuideType.PERSPECTIVE_3PT -> {
              candidates.add(normalize(state.vp2 - strokeStart))
              candidates.add(normalize(state.vp3 - strokeStart))
              candidates.add(normalize(state.vpTop - strokeStart))
            }
            else -> {}
          }
          candidates.maxByOrNull { abs(it.x * mx + it.y * my) } ?: Offset(1f, 0f)
        }
        val dx = point.x - strokeStart.x
        val dy = point.y - strokeStart.y
        val proj = dx * dir.x + dy * dir.y
        Offset(strokeStart.x + dir.x * proj, strokeStart.y + dir.y * proj) to dir
      }
    }
  }

  /**
   * Reflects a list of StrokePoints across the arbitrary Free Symmetry axis.
   */
  fun reflectAcrossFreeAxis(
    points: List<StrokePoint>,
    axisCenter: Offset,
    axisAngleDeg: Float
  ): List<StrokePoint> {
    if (points.isEmpty()) return emptyList()
    val rad = Math.toRadians(axisAngleDeg.toDouble())
    val ux = cos(rad).toFloat()
    val uy = sin(rad).toFloat()
    return points.map { pt ->
      val dx = pt.offset.x - axisCenter.x
      val dy = pt.offset.y - axisCenter.y
      val dot = dx * ux + dy * uy
      val rx = 2f * dot * ux - dx
      val ry = 2f * dot * uy - dy
      pt.copy(offset = Offset(axisCenter.x + rx, axisCenter.y + ry))
    }
  }

  fun evalCubicBezier(p0: Offset, p1: Offset, p2: Offset, p3: Offset, t: Float): Offset {
    val mt = 1f - t
    val x = mt * mt * mt * p0.x + 3f * mt * mt * t * p1.x + 3f * mt * t * t * p2.x + t * t * t * p3.x
    val y = mt * mt * mt * p0.y + 3f * mt * mt * t * p1.y + 3f * mt * t * t * p2.y + t * t * t * p3.y
    return Offset(x, y)
  }

  private fun normalize(v: Offset): Offset {
    val l = hypot(v.x, v.y)
    return if (l < 0.001f) Offset(1f, 0f) else Offset(v.x / l, v.y / l)
  }

  private fun normalizeDeg(deg: Float): Float {
    var d = deg % 360f
    if (d > 180f) d -= 360f
    if (d <= -180f) d += 360f
    return d
  }
}
