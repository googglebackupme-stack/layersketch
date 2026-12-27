package com.example.ui

import androidx.compose.ui.geometry.Offset
import com.example.model.StrokePoint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

enum class RecognizedShapeKind(val labelBn: String) {
  LINE("সোজা রেখা"),
  CIRCLE("বৃত্ত"),
  ELLIPSE("উপবৃত্ত"),
  TRIANGLE("ত্রিভুজ"),
  RECTANGLE("আয়তক্ষেত্র"),
  POLYGON("বহুভুজ")
}

data class RecognizedShapeResult(
  val kind: RecognizedShapeKind,
  val points: List<StrokePoint>
)

/**
 * Pure Kotlin deterministic predictive shape recognizer.
 * Converts rough straight lines, circles, ellipses, triangles, rectangles, and 5–6 sided
 * polygons into crisp evenly-spaced StrokePoint sequences (so video replays them progressively!).
 * Returns null whenever uncertain so freehand drawing is never destroyed.
 */
object PredictiveStrokeRecognizer {

  fun recognize(rawPoints: List<StrokePoint>): RecognizedShapeResult? {
    if (rawPoints.size < 6) return null

    val start = rawPoints.first().offset
    val end = rawPoints.last().offset
    val totalLen = computePathLength(rawPoints)
    if (totalLen < 42f) return null

    val avgPressure = rawPoints.map { it.pressure }.average().toFloat().coerceIn(0.25f, 0.90f)
    val baseTime = rawPoints.first().timestampMs
    val totalDur = (rawPoints.last().timestampMs - baseTime).coerceAtLeast(180L)

    // 1. Check Straight Line first (high chord/length ratio and tight perpendicular deviation)
    val chordLen = hypot(end.x - start.x, end.y - start.y)
    if (chordLen >= 36f && chordLen / totalLen >= 0.935f) {
      val maxDev = maxPerpendicularDeviation(rawPoints, start, end)
      if (maxDev <= max(10f, chordLen * 0.048f)) {
        val pts = resampleSegment(start, end, 24, avgPressure, baseTime, totalDur)
        return RecognizedShapeResult(RecognizedShapeKind.LINE, pts)
      }
    }

    // Bounding box
    var minX = Float.MAX_VALUE
    var maxX = -Float.MAX_VALUE
    var minY = Float.MAX_VALUE
    var maxY = -Float.MAX_VALUE
    for (p in rawPoints) {
      minX = min(minX, p.offset.x)
      maxX = max(maxX, p.offset.x)
      minY = min(minY, p.offset.y)
      maxY = max(maxY, p.offset.y)
    }
    val boxW = maxX - minX
    val boxH = maxY - minY
    val boxDiag = hypot(boxW, boxH)
    if (boxDiag < 48f) return null

    // Remaining shapes MUST be clearly closed
    val closureDist = hypot(end.x - start.x, end.y - start.y)
    if (closureDist > max(boxDiag * 0.24f, 44f)) return null

    // 2. Check Circle / Ellipse via radial residual test around centroid
    val cx = (minX + maxX) / 2f
    val cy = (minY + maxY) / 2f
    val rx = (boxW / 2f).coerceAtLeast(12f)
    val ry = (boxH / 2f).coerceAtLeast(12f)
    val aspect = min(rx, ry) / max(rx, ry)

    var errSum = 0.0
    var maxNormErr = 0f
    for (pt in rawPoints) {
      val nx = (pt.offset.x - cx) / rx
      val ny = (pt.offset.y - cy) / ry
      val r = sqrt(nx * nx + ny * ny)
      val e = abs(r - 1f)
      errSum += e
      if (e > maxNormErr) maxNormErr = e
    }
    val avgNormErr = (errSum / rawPoints.size).toFloat()

    // 3. Simplify closed polyline for polygon / triangle / rectangle check
    val closedOffsets = rawPoints.map { it.offset } + start
    val epsilon = (boxDiag * 0.068f).coerceAtLeast(14f)
    val simplified = douglasPeucker(closedOffsets, epsilon).dropLast(1)
    val corners = mergeCloseCorners(simplified, boxDiag * 0.11f)

    // Prioritize sharp corners if triangle / crisp rectangle is strongly evident
    if (corners.size == 3 && isConvexEnough(corners)) {
      val polyErr = avgDistanceToPolygon(rawPoints, corners)
      if (polyErr <= boxDiag * 0.048f) {
        return RecognizedShapeResult(
          RecognizedShapeKind.TRIANGLE,
          resamplePolygon(corners, avgPressure, baseTime, totalDur)
        )
      }
    }

    if (corners.size == 4 && isConvexEnough(corners)) {
      val polyErr = avgDistanceToPolygon(rawPoints, corners)
      val rightAngleOk = corners.indices.all { i ->
        val a = corners[(i + 3) % 4]
        val b = corners[i]
        val c = corners[(i + 1) % 4]
        val ang = cornerAngleDeg(a, b, c)
        ang in 68f..112f
      }
      if (rightAngleOk && polyErr <= boxDiag * 0.048f) {
        // Snap cleanly to axis-aligned rectangle if edges are nearly horizontal/vertical
        val rectCorners = snapToAxisRectIfClose(corners, minX, minY, maxX, maxY)
        return RecognizedShapeResult(
          RecognizedShapeKind.RECTANGLE,
          resamplePolygon(rectCorners, avgPressure, baseTime, totalDur)
        )
      }
    }

    // Circle vs Ellipse
    if (avgNormErr <= 0.11f && maxNormErr <= 0.27f) {
      if (aspect >= 0.80f) {
        val avgR = (rx + ry) / 2f
        val pts = resampleEllipse(cx, cy, avgR, avgR, 56, avgPressure, baseTime, totalDur)
        return RecognizedShapeResult(RecognizedShapeKind.CIRCLE, pts)
      } else {
        val pts = resampleEllipse(cx, cy, rx, ry, 56, avgPressure, baseTime, totalDur)
        return RecognizedShapeResult(RecognizedShapeKind.ELLIPSE, pts)
      }
    }

    // 5 or 6 sided polygon
    if (corners.size in 5..6 && isConvexEnough(corners)) {
      val polyErr = avgDistanceToPolygon(rawPoints, corners)
      if (polyErr <= boxDiag * 0.042f) {
        return RecognizedShapeResult(
          RecognizedShapeKind.POLYGON,
          resamplePolygon(corners, avgPressure, baseTime, totalDur)
        )
      }
    }

    return null // Uncertain — preserve user's original freehand stroke!
  }

  private fun computePathLength(pts: List<StrokePoint>): Float {
    var sum = 0f
    for (i in 1 until pts.size) {
      sum += hypot(pts[i].offset.x - pts[i - 1].offset.x, pts[i].offset.y - pts[i - 1].offset.y)
    }
    return sum
  }

  private fun maxPerpendicularDeviation(pts: List<StrokePoint>, a: Offset, b: Offset): Float {
    val dx = b.x - a.x
    val dy = b.y - a.y
    val len = hypot(dx, dy).coerceAtLeast(1f)
    var maxD = 0f
    for (p in pts) {
      val d = abs(dy * p.offset.x - dx * p.offset.y + b.x * a.y - b.y * a.x) / len
      if (d > maxD) maxD = d
    }
    return maxD
  }

  private fun resampleSegment(
    a: Offset,
    b: Offset,
    steps: Int,
    pressure: Float,
    baseTime: Long,
    durMs: Long
  ): List<StrokePoint> = List(steps + 1) { i ->
    val t = i.toFloat() / steps.toFloat()
    StrokePoint(
      offset = Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t),
      pressure = pressure,
      timestampMs = baseTime + (durMs * t).toLong()
    )
  }

  private fun resampleEllipse(
    cx: Float,
    cy: Float,
    rx: Float,
    ry: Float,
    steps: Int,
    pressure: Float,
    baseTime: Long,
    durMs: Long
  ): List<StrokePoint> = List(steps + 1) { i ->
    val t = i.toFloat() / steps.toFloat()
    val ang = t * 2.0 * PI
    StrokePoint(
      offset = Offset(cx + cos(ang).toFloat() * rx, cy + sin(ang).toFloat() * ry),
      pressure = pressure,
      timestampMs = baseTime + (durMs * t).toLong()
    )
  }

  private fun resamplePolygon(
    corners: List<Offset>,
    pressure: Float,
    baseTime: Long,
    durMs: Long
  ): List<StrokePoint> {
    val out = mutableListOf<StrokePoint>()
    val perEdge = 10
    val totalSteps = corners.size * perEdge
    var stepIdx = 0
    for (i in corners.indices) {
      val a = corners[i]
      val b = corners[(i + 1) % corners.size]
      for (s in 0 until perEdge) {
        val f = s.toFloat() / perEdge.toFloat()
        val t = stepIdx.toFloat() / totalSteps.toFloat()
        out.add(
          StrokePoint(
            offset = Offset(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f),
            pressure = pressure,
            timestampMs = baseTime + (durMs * t).toLong()
          )
        )
        stepIdx++
      }
    }
    // Close cleanly back at first corner
    out.add(StrokePoint(corners.first(), pressure, baseTime + durMs))
    return out
  }

  private fun douglasPeucker(pts: List<Offset>, eps: Float): List<Offset> {
    if (pts.size <= 2) return pts
    val start = pts.first()
    val end = pts.last()
    val dx = end.x - start.x
    val dy = end.y - start.y
    val len = hypot(dx, dy).coerceAtLeast(1e-4f)

    var maxDist = -1f
    var splitIdx = 0
    for (i in 1 until pts.lastIndex) {
      val p = pts[i]
      val d = if (len < 1f) hypot(p.x - start.x, p.y - start.y)
      else abs(dy * p.x - dx * p.y + end.x * start.y - end.y * start.x) / len
      if (d > maxDist) {
        maxDist = d
        splitIdx = i
      }
    }
    return if (maxDist > eps) {
      val left = douglasPeucker(pts.subList(0, splitIdx + 1), eps)
      val right = douglasPeucker(pts.subList(splitIdx, pts.size), eps)
      left.dropLast(1) + right
    } else {
      listOf(start, end)
    }
  }

  private fun mergeCloseCorners(corners: List<Offset>, minDist: Float): List<Offset> {
    if (corners.size <= 2) return corners
    val out = mutableListOf<Offset>()
    for (c in corners) {
      if (out.isEmpty() || hypot(c.x - out.last().x, c.y - out.last().y) >= minDist) {
        out.add(c)
      }
    }
    if (out.size > 2 && hypot(out.first().x - out.last().x, out.first().y - out.last().y) < minDist) {
      out.removeAt(out.lastIndex)
    }
    return out
  }

  private fun isConvexEnough(corners: List<Offset>): Boolean {
    if (corners.size < 3) return false
    var pos = 0
    var neg = 0
    for (i in corners.indices) {
      val a = corners[i]
      val b = corners[(i + 1) % corners.size]
      val c = corners[(i + 2) % corners.size]
      val cross = (b.x - a.x) * (c.y - b.y) - (b.y - a.y) * (c.x - b.x)
      if (cross > 10f) pos++ else if (cross < -10f) neg++
    }
    return pos == 0 || neg == 0
  }

  private fun cornerAngleDeg(a: Offset, b: Offset, c: Offset): Float {
    val v1x = a.x - b.x
    val v1y = a.y - b.y
    val v2x = c.x - b.x
    val v2y = c.y - b.y
    val dot = v1x * v2x + v1y * v2y
    val mag = (hypot(v1x, v1y) * hypot(v2x, v2y)).coerceAtLeast(1f)
    val ang = kotlin.math.acos((dot / mag).coerceIn(-1f, 1f))
    return (ang * 180.0 / PI).toFloat()
  }

  private fun avgDistanceToPolygon(pts: List<StrokePoint>, corners: List<Offset>): Float {
    var sum = 0f
    for (p in pts) {
      var best = Float.MAX_VALUE
      for (i in corners.indices) {
        val d = distToSegment(p.offset, corners[i], corners[(i + 1) % corners.size])
        if (d < best) best = d
      }
      sum += best
    }
    return sum / pts.size.coerceAtLeast(1)
  }

  private fun distToSegment(p: Offset, a: Offset, b: Offset): Float {
    val dx = b.x - a.x
    val dy = b.y - a.y
    val lenSq = dx * dx + dy * dy
    if (lenSq < 1e-4f) return hypot(p.x - a.x, p.y - a.y)
    val t = (((p.x - a.x) * dx + (p.y - a.y) * dy) / lenSq).coerceIn(0f, 1f)
    return hypot(p.x - (a.x + t * dx), p.y - (a.y + t * dy))
  }

  private fun snapToAxisRectIfClose(
    corners: List<Offset>,
    minX: Float,
    minY: Float,
    maxX: Float,
    maxY: Float
  ): List<Offset> {
    val d = corners[1] - corners[0]
    val ang = abs((atan2(d.y, d.x) * 180.0 / PI).toFloat())
    val isAxis = ang < 14f || abs(ang - 90f) < 14f || abs(ang - 180f) < 14f
    return if (isAxis) {
      listOf(Offset(minX, minY), Offset(maxX, minY), Offset(maxX, maxY), Offset(minX, maxY))
    } else corners
  }
}
