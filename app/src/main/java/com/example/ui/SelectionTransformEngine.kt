package com.example.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.model.PencilStroke
import com.example.model.StrokePoint
import java.util.UUID
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class SelectionMode {
  OFF,
  LASSO,
  RECTANGLE
}

enum class SelectionDragHandle {
  NONE,
  MOVE,
  SCALE_TL,
  SCALE_TR,
  SCALE_BL,
  SCALE_BR,
  ROTATE
}

data class SelectionSessionState(
  val pathPoints: List<Offset> = emptyList(),
  val isDrawingSelection: Boolean = false,
  val selectedStrokeIds: Set<String> = emptySet(),
  val baseBounds: Rect? = null,
  val tx: Float = 0f,
  val ty: Float = 0f,
  val scaleX: Float = 1f,
  val scaleY: Float = 1f,
  val rotationDeg: Float = 0f,
  val isFlippedH: Boolean = false,
  val isFlippedV: Boolean = false
) {
  val hasSelection: Boolean get() = selectedStrokeIds.isNotEmpty() && baseBounds != null
  val hasTransformDelta: Boolean
    get() = abs(tx) > 0.5f || abs(ty) > 0.5f ||
      abs(scaleX - 1f) > 0.01f || abs(scaleY - 1f) > 0.01f ||
      abs(rotationDeg) > 0.3f || isFlippedH || isFlippedV
}

object SelectionTransformEngine {

  fun isPointInPolygon(pt: Offset, polygon: List<Offset>): Boolean {
    if (polygon.size < 3) return false
    var inside = false
    var j = polygon.lastIndex
    for (i in polygon.indices) {
      val pi = polygon[i]
      val pj = polygon[j]
      val intersects = ((pi.y > pt.y) != (pj.y > pt.y)) &&
        (pt.x < (pj.x - pi.x) * (pt.y - pi.y) / ((pj.y - pi.y).takeIf { abs(it) > 1e-5f } ?: 1e-5f) + pi.x)
      if (intersects) inside = !inside
      j = i
    }
    return inside
  }

  fun rectFromDrag(start: Offset, end: Offset): Rect {
    return Rect(
      left = min(start.x, end.x),
      top = min(start.y, end.y),
      right = max(start.x, end.x),
      bottom = max(start.y, end.y)
    )
  }

  fun findStrokesInLasso(strokes: List<PencilStroke>, polygon: List<Offset>): Set<String> {
    if (polygon.size < 3) return emptySet()
    val result = LinkedHashSet<String>()
    for (stroke in strokes) {
      if (stroke.isEraser || stroke.points.isEmpty()) continue
      var insideCount = 0
      var sumX = 0f
      var sumY = 0f
      for (sp in stroke.points) {
        sumX += sp.offset.x
        sumY += sp.offset.y
        if (isPointInPolygon(sp.offset, polygon)) insideCount++
      }
      val centroid = Offset(sumX / stroke.points.size, sumY / stroke.points.size)
      if (isPointInPolygon(centroid, polygon) || insideCount * 4 >= stroke.points.size) {
        result.add(stroke.id)
      }
    }
    return result
  }

  fun findStrokesInRect(strokes: List<PencilStroke>, rect: Rect): Set<String> {
    if (rect.width < 6f || rect.height < 6f) return emptySet()
    val result = LinkedHashSet<String>()
    for (stroke in strokes) {
      if (stroke.isEraser || stroke.points.isEmpty()) continue
      var insideCount = 0
      var sumX = 0f
      var sumY = 0f
      for (sp in stroke.points) {
        sumX += sp.offset.x
        sumY += sp.offset.y
        if (rect.contains(sp.offset)) insideCount++
      }
      val centroid = Offset(sumX / stroke.points.size, sumY / stroke.points.size)
      if (rect.contains(centroid) || insideCount * 4 >= stroke.points.size) {
        result.add(stroke.id)
      }
    }
    return result
  }

  fun computeBounds(strokes: List<PencilStroke>, selectedIds: Set<String>): Rect? {
    var minX = Float.POSITIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    var found = false
    for (s in strokes) {
      if (s.id !in selectedIds) continue
      val pad = (s.width * 0.6f).coerceAtLeast(8f)
      for (sp in s.points) {
        found = true
        if (sp.offset.x - pad < minX) minX = sp.offset.x - pad
        if (sp.offset.y - pad < minY) minY = sp.offset.y - pad
        if (sp.offset.x + pad > maxX) maxX = sp.offset.x + pad
        if (sp.offset.y + pad > maxY) maxY = sp.offset.y + pad
      }
    }
    if (!found) return null
    return Rect(minX, minY, max(maxX, minX + 24f), max(maxY, minY + 24f))
  }

  fun transformPoint(
    pt: Offset,
    center: Offset,
    session: SelectionSessionState
  ): Offset {
    var dx = pt.x - center.x
    var dy = pt.y - center.y
    if (session.isFlippedH) dx = -dx
    if (session.isFlippedV) dy = -dy
    dx *= session.scaleX
    dy *= session.scaleY
    val rad = Math.toRadians(session.rotationDeg.toDouble())
    val rx = (dx * cos(rad) - dy * sin(rad)).toFloat()
    val ry = (dx * sin(rad) + dy * cos(rad)).toFloat()
    return Offset(center.x + session.tx + rx, center.y + session.ty + ry)
  }

  fun transformStroke(
    stroke: PencilStroke,
    session: SelectionSessionState,
    newId: String = stroke.id
  ): PencilStroke {
    val bounds = session.baseBounds ?: return stroke
    val center = bounds.center
    val avgScale = ((abs(session.scaleX) + abs(session.scaleY)) * 0.5f).coerceIn(0.15f, 6.0f)
    val transformedPts = stroke.points.map { sp ->
      StrokePoint(
        offset = transformPoint(sp.offset, center, session),
        pressure = sp.pressure,
        timestampMs = sp.timestampMs
      )
    }
    return stroke.copy(
      id = newId,
      points = transformedPts,
      width = (stroke.width * avgScale).coerceIn(1.0f, 180f)
    )
  }

  fun duplicateSelectedStrokes(
    strokes: List<PencilStroke>,
    session: SelectionSessionState,
    offsetPx: Float = 28f
  ): Pair<List<PencilStroke>, SelectionSessionState> {
    val newIds = LinkedHashSet<String>()
    val result = ArrayList<PencilStroke>(strokes.size + session.selectedStrokeIds.size)
    result.addAll(strokes)
    for (s in strokes) {
      if (s.id in session.selectedStrokeIds) {
        val dupId = UUID.randomUUID().toString()
        val committed = transformStroke(s, session, newId = dupId)
        val shifted = committed.copy(
          points = committed.points.map { it.copy(offset = it.offset + Offset(offsetPx, offsetPx)) }
        )
        result.add(shifted)
        newIds.add(dupId)
      }
    }
    val newBounds = computeBounds(result, newIds)
    val newSession = SelectionSessionState(
      selectedStrokeIds = newIds,
      baseBounds = newBounds
    )
    return result to newSession
  }

  fun hitTestHandle(
    touchCanvasPos: Offset,
    session: SelectionSessionState,
    zoomScale: Float
  ): SelectionDragHandle {
    val bounds = session.baseBounds ?: return SelectionDragHandle.NONE
    val center = bounds.center
    val cx = center.x + session.tx
    val cy = center.y + session.ty
    val dx = touchCanvasPos.x - cx
    val dy = touchCanvasPos.y - cy
    val rad = -Math.toRadians(session.rotationDeg.toDouble())
    val unrotX = (dx * cos(rad) - dy * sin(rad)).toFloat()
    val unrotY = (dx * sin(rad) + dy * cos(rad)).toFloat()

    val halfW = (bounds.width * abs(session.scaleX)) / 2f
    val halfH = (bounds.height * abs(session.scaleY)) / 2f
    val tol = (42f / zoomScale.coerceAtLeast(0.25f)).coerceAtLeast(26f)
    val rotStem = (52f / zoomScale.coerceAtLeast(0.25f)).coerceAtLeast(32f)

    if (hypot(unrotX, unrotY - (-halfH - rotStem)) <= tol) {
      return SelectionDragHandle.ROTATE
    }
    if (hypot(unrotX - (-halfW), unrotY - (-halfH)) <= tol) return SelectionDragHandle.SCALE_TL
    if (hypot(unrotX - halfW, unrotY - (-halfH)) <= tol) return SelectionDragHandle.SCALE_TR
    if (hypot(unrotX - (-halfW), unrotY - halfH) <= tol) return SelectionDragHandle.SCALE_BL
    if (hypot(unrotX - halfW, unrotY - halfH) <= tol) return SelectionDragHandle.SCALE_BR

    if (abs(unrotX) <= halfW + tol * 0.5f && abs(unrotY) <= halfH + tol * 0.5f) {
      return SelectionDragHandle.MOVE
    }
    return SelectionDragHandle.NONE
  }

  fun angleDegFromCenter(pos: Offset, center: Offset): Float {
    return (atan2((pos.y - center.y).toDouble(), (pos.x - center.x).toDouble()) * 180.0 / Math.PI).toFloat() + 90f
  }

  fun drawSelectionOverlay(
    ds: DrawScope,
    mode: SelectionMode,
    session: SelectionSessionState,
    zoomScale: Float
  ) {
    val invZ = 1f / zoomScale.coerceAtLeast(0.2f)
    val dash = PathEffect.dashPathEffect(floatArrayOf(12f * invZ, 8f * invZ))

    // 1. Active lasso / rectangle path while drawing selection
    if (session.isDrawingSelection && session.pathPoints.size >= 2) {
      if (mode == SelectionMode.RECTANGLE) {
        val r = rectFromDrag(session.pathPoints.first(), session.pathPoints.last())
        ds.drawRect(
          color = Color(0xFF0E6B4F).copy(alpha = 0.12f),
          topLeft = r.topLeft,
          size = r.size
        )
        ds.drawRect(
          color = Color(0xFF0E6B4F),
          topLeft = r.topLeft,
          size = r.size,
          style = Stroke(width = 2.2f * invZ, pathEffect = dash)
        )
      } else if (mode == SelectionMode.LASSO) {
        val path = Path().apply {
          moveTo(session.pathPoints.first().x, session.pathPoints.first().y)
          for (i in 1 until session.pathPoints.size) {
            lineTo(session.pathPoints[i].x, session.pathPoints[i].y)
          }
          close()
        }
        ds.drawPath(path, Color(0xFF0E6B4F).copy(alpha = 0.11f))
        ds.drawPath(path, Color(0xFF0E6B4F), style = Stroke(width = 2.2f * invZ, pathEffect = dash))
      }
      return
    }

    // 2. Interactive transform bounding box
    val bounds = session.baseBounds ?: return
    if (!session.hasSelection) return

    val cx = bounds.center.x + session.tx
    val cy = bounds.center.y + session.ty
    val halfW = (bounds.width * abs(session.scaleX)) / 2f
    val halfH = (bounds.height * abs(session.scaleY)) / 2f
    val rotStem = (52f / zoomScale.coerceAtLeast(0.25f)).coerceAtLeast(32f)
    val handleR = 11f * invZ

    ds.rotate(degrees = session.rotationDeg, pivot = Offset(cx, cy)) {
      val topLeft = Offset(cx - halfW, cy - halfH)
      val boxSize = Size(halfW * 2f, halfH * 2f)

      // Outer white halo for contrast over dark strokes
      drawRect(
        color = Color.White.copy(alpha = 0.85f),
        topLeft = topLeft,
        size = boxSize,
        style = Stroke(width = 4.0f * invZ)
      )
      drawRect(
        color = Color(0xFF0E6B4F),
        topLeft = topLeft,
        size = boxSize,
        style = Stroke(width = 2.2f * invZ, pathEffect = dash)
      )

      // Rotation stem + knob
      val topCenter = Offset(cx, cy - halfH)
      val rotCenter = Offset(cx, cy - halfH - rotStem)
      drawLine(Color(0xFFD97706), topCenter, rotCenter, strokeWidth = 2.2f * invZ)
      drawCircle(Color.White, radius = handleR * 1.15f, center = rotCenter)
      drawCircle(Color(0xFFD97706), radius = handleR * 0.9f, center = rotCenter)

      // 4 Corner scale handles
      val corners = listOf(
        Offset(cx - halfW, cy - halfH),
        Offset(cx + halfW, cy - halfH),
        Offset(cx - halfW, cy + halfH),
        Offset(cx + halfW, cy + halfH)
      )
      for (corner in corners) {
        drawCircle(Color.White, radius = handleR * 1.1f, center = corner)
        drawCircle(Color(0xFF0E6B4F), radius = handleR * 0.8f, center = corner)
      }
    }
  }
}
