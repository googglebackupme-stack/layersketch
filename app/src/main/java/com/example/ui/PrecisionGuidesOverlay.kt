package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GuideType
import com.example.model.PrecisionGuideState
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.HindSiliguri
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Draws calm, thin brand-green guide overlays directly in canvas space.
 * NEVER invoked by GalleryExporter or PNG save — drawing aid only!
 */
fun DrawScope.drawPrecisionGuideOverlay(
  state: PrecisionGuideState,
  paperWidth: Float,
  paperHeight: Float,
  zoomScale: Float
) {
  if (state.activeType == GuideType.NONE || !state.isVisible) return

  val brandGreen = AkibukiColors.LightPrimary
  val strokeW = (2.0f / zoomScale.coerceAtLeast(0.15f)).coerceIn(1.2f, 6f)
  val faintStrokeW = (1.1f / zoomScale.coerceAtLeast(0.15f)).coerceIn(0.7f, 3f)
  val handleR = (13f / zoomScale.coerceAtLeast(0.15f)).coerceIn(8f, 36f)
  val dashed = PathEffect.dashPathEffect(floatArrayOf(12f / zoomScale.coerceAtLeast(0.2f), 8f / zoomScale.coerceAtLeast(0.2f)))
  val diag = hypot(paperWidth, paperHeight) * 1.4f

  fun drawHandle(pos: Offset, filled: Boolean = false) {
    drawCircle(
      color = Color.White,
      radius = handleR,
      center = pos
    )
    drawCircle(
      color = if (filled) brandGreen else AkibukiColors.LightAmber,
      radius = handleR,
      center = pos,
      style = Stroke(width = strokeW * 1.3f)
    )
    drawCircle(
      color = if (filled) brandGreen else AkibukiColors.LightAmber,
      radius = handleR * 0.36f,
      center = pos
    )
  }

  when (state.activeType) {
    GuideType.NONE -> {}

    GuideType.STRAIGHT_RULER -> {
      val rad = Math.toRadians(state.rulerAngleDeg.toDouble())
      val ux = cos(rad).toFloat()
      val uy = sin(rad).toFloat()
      val nx = -uy
      val ny = ux
      val p1 = Offset(state.rulerCenter.x - ux * diag, state.rulerCenter.y - uy * diag)
      val p2 = Offset(state.rulerCenter.x + ux * diag, state.rulerCenter.y + uy * diag)
      // Calm translucent ruler body edge
      val offset = 42f / zoomScale.coerceAtLeast(0.2f)
      drawLine(brandGreen.copy(alpha = 0.16f), p1 + Offset(nx * offset * 0.5f, ny * offset * 0.5f), p2 + Offset(nx * offset * 0.5f, ny * offset * 0.5f), strokeWidth = offset)
      drawLine(brandGreen.copy(alpha = 0.85f), p1, p2, strokeWidth = strokeW)
      drawLine(brandGreen.copy(alpha = 0.45f), p1 + Offset(nx * offset, ny * offset), p2 + Offset(nx * offset, ny * offset), strokeWidth = faintStrokeW, pathEffect = dashed)
      drawHandle(state.rulerCenter, filled = true)
      drawHandle(PrecisionGuidesEngine.rulerRotateHandlePos(state), filled = false)
    }

    GuideType.CIRCLE -> {
      drawCircle(
        color = brandGreen.copy(alpha = 0.82f),
        radius = state.circleRadius,
        center = state.circleCenter,
        style = Stroke(width = strokeW)
      )
      drawLine(
        color = brandGreen.copy(alpha = 0.45f),
        start = state.circleCenter,
        end = PrecisionGuidesEngine.circleRadiusHandlePos(state),
        strokeWidth = faintStrokeW,
        pathEffect = dashed
      )
      drawHandle(state.circleCenter, filled = true)
      drawHandle(PrecisionGuidesEngine.circleRadiusHandlePos(state), filled = false)
    }

    GuideType.ELLIPSE -> {
      rotate(degrees = state.ellipseAngleDeg, pivot = state.ellipseCenter) {
        drawOval(
          color = brandGreen.copy(alpha = 0.82f),
          topLeft = Offset(state.ellipseCenter.x - state.ellipseRx, state.ellipseCenter.y - state.ellipseRy),
          size = Size(state.ellipseRx * 2f, state.ellipseRy * 2f),
          style = Stroke(width = strokeW)
        )
      }
      drawHandle(state.ellipseCenter, filled = true)
      drawHandle(PrecisionGuidesEngine.ellipseRxHandlePos(state), filled = false)
      drawHandle(PrecisionGuidesEngine.ellipseRyHandlePos(state), filled = false)
      drawHandle(PrecisionGuidesEngine.ellipseRotateHandlePos(state), filled = false)
    }

    GuideType.CURVE_BEZIER -> {
      // Faint tangent guide lines
      drawLine(brandGreen.copy(alpha = 0.35f), state.bezierP0, state.bezierP1, strokeWidth = faintStrokeW, pathEffect = dashed)
      drawLine(brandGreen.copy(alpha = 0.35f), state.bezierP3, state.bezierP2, strokeWidth = faintStrokeW, pathEffect = dashed)
      val path = Path().apply {
        moveTo(state.bezierP0.x, state.bezierP0.y)
        cubicTo(
          state.bezierP1.x, state.bezierP1.y,
          state.bezierP2.x, state.bezierP2.y,
          state.bezierP3.x, state.bezierP3.y
        )
      }
      drawPath(path, color = brandGreen.copy(alpha = 0.88f), style = Stroke(width = strokeW))
      drawHandle(state.bezierP0, filled = true)
      drawHandle(state.bezierP1, filled = false)
      drawHandle(state.bezierP2, filled = false)
      drawHandle(state.bezierP3, filled = true)
    }

    GuideType.PERSPECTIVE_1PT -> {
      if (state.showPerspectiveGrid) {
        drawPerspectiveRays(state.vp1, paperWidth, paperHeight, 16, brandGreen.copy(alpha = 0.24f), faintStrokeW)
      }
      drawLine(brandGreen.copy(alpha = 0.45f), Offset(-diag, state.vp1.y), Offset(diag, state.vp1.y), strokeWidth = faintStrokeW, pathEffect = dashed)
      drawHandle(state.vp1, filled = true)
    }

    GuideType.PERSPECTIVE_2PT -> {
      if (state.showPerspectiveGrid) {
        drawPerspectiveRays(state.vp2, paperWidth, paperHeight, 12, brandGreen.copy(alpha = 0.22f), faintStrokeW)
        drawPerspectiveRays(state.vp3, paperWidth, paperHeight, 12, AkibukiColors.LightAmber.copy(alpha = 0.22f), faintStrokeW)
      }
      drawLine(brandGreen.copy(alpha = 0.45f), Offset(-diag, state.vp2.y), Offset(diag, state.vp3.y), strokeWidth = faintStrokeW, pathEffect = dashed)
      drawHandle(state.vp2, filled = true)
      drawHandle(state.vp3, filled = false)
    }

    GuideType.PERSPECTIVE_3PT -> {
      if (state.showPerspectiveGrid) {
        drawPerspectiveRays(state.vp2, paperWidth, paperHeight, 10, brandGreen.copy(alpha = 0.20f), faintStrokeW)
        drawPerspectiveRays(state.vp3, paperWidth, paperHeight, 10, AkibukiColors.LightAmber.copy(alpha = 0.20f), faintStrokeW)
        drawPerspectiveRays(state.vpTop, paperWidth, paperHeight, 10, brandGreen.copy(alpha = 0.16f), faintStrokeW)
      }
      drawLine(brandGreen.copy(alpha = 0.45f), state.vp2, state.vp3, strokeWidth = faintStrokeW, pathEffect = dashed)
      drawHandle(state.vp2, filled = true)
      drawHandle(state.vp3, filled = false)
      drawHandle(state.vpTop, filled = true)
    }

    GuideType.FREE_SYMMETRY -> {
      val rad = Math.toRadians(state.freeSymAngleDeg.toDouble())
      val ux = cos(rad).toFloat()
      val uy = sin(rad).toFloat()
      val p1 = Offset(state.freeSymCenter.x - ux * diag, state.freeSymCenter.y - uy * diag)
      val p2 = Offset(state.freeSymCenter.x + ux * diag, state.freeSymCenter.y + uy * diag)
      drawLine(brandGreen.copy(alpha = 0.85f), p1, p2, strokeWidth = strokeW, pathEffect = dashed)
      drawHandle(state.freeSymCenter, filled = true)
      drawHandle(PrecisionGuidesEngine.freeSymRotateHandlePos(state), filled = false)
    }
  }
}

private fun DrawScope.drawPerspectiveRays(
  vp: Offset,
  paperWidth: Float,
  paperHeight: Float,
  rayCount: Int,
  color: Color,
  strokeW: Float
) {
  val diag = hypot(paperWidth, paperHeight) * 1.6f
  for (i in 0 until rayCount) {
    val ang = (i.toFloat() / rayCount.toFloat()) * (Math.PI * 2.0)
    val ex = vp.x + cos(ang).toFloat() * diag
    val ey = vp.y + sin(ang).toFloat() * diag
    drawLine(color = color, start = vp, end = Offset(ex, ey), strokeWidth = strokeW)
  }
}

/**
 * Compact calm floating control bar displayed when any precision guide is active.
 * Keeps all touch targets >= 48.dp and shows live angle badge while rotating.
 */
@Composable
fun ActiveGuideFloatingPill(
  state: PrecisionGuideState,
  isRotating: Boolean,
  onToggleVisible: () -> Unit,
  onToggleSnap: () -> Unit,
  onTogglePerspectiveGrid: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier
) {
  if (state.activeType == GuideType.NONE) return
  val isPerspective = state.activeType == GuideType.PERSPECTIVE_1PT ||
    state.activeType == GuideType.PERSPECTIVE_2PT ||
    state.activeType == GuideType.PERSPECTIVE_3PT

  val angleText = when (state.activeType) {
    GuideType.STRAIGHT_RULER -> "${toBanglaDigits(state.rulerAngleDeg.roundToInt())}°"
    GuideType.FREE_SYMMETRY -> "${toBanglaDigits(state.freeSymAngleDeg.roundToInt())}°"
    GuideType.ELLIPSE -> "${toBanglaDigits(state.ellipseAngleDeg.roundToInt())}°"
    else -> null
  }

  Surface(
    color = AkibukiColors.LightSurface.copy(alpha = 0.96f),
    shape = RoundedCornerShape(24.dp),
    shadowElevation = 4.dp,
    border = BorderStroke(1.dp, AkibukiColors.LightPrimary.copy(alpha = 0.35f)),
    modifier = modifier.testTag("active_guide_pill")
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(2.dp),
      modifier = Modifier.padding(start = 12.dp, end = 2.dp)
    ) {
      Text(
        text = if (isRotating && angleText != null) angleText else state.activeType.labelBn,
        fontFamily = HindSiliguri,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = if (isRotating) AkibukiColors.LightAmber else AkibukiColors.LightPrimary
      )

      if (angleText != null && !isRotating) {
        Box(
          modifier = Modifier
            .padding(start = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(AkibukiColors.LightPrimaryContainer)
            .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
          Text(
            text = angleText,
            fontFamily = HindSiliguri,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightPrimary
          )
        }
      }

      // Show/Hide without losing position
      IconButton(onClick = onToggleVisible, modifier = Modifier.testTag("guide_toggle_visibility")) {
        Icon(
          imageVector = if (state.isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
          contentDescription = "গাইড দেখান/লুকান",
          tint = if (state.isVisible) AkibukiColors.LightPrimary else AkibukiColors.LightSecondary,
          modifier = Modifier.size(18.dp)
        )
      }

      // Snap toggle (hidden for free symmetry since it mirrors)
      if (state.activeType != GuideType.FREE_SYMMETRY) {
        IconButton(onClick = onToggleSnap, modifier = Modifier.testTag("guide_toggle_snap")) {
          Icon(
            imageVector = if (state.snapEnabled) Icons.Default.Lock else Icons.Default.LockOpen,
            contentDescription = "গাইডে আটকাবে",
            tint = if (state.snapEnabled) AkibukiColors.LightAmber else AkibukiColors.LightSecondary,
            modifier = Modifier.size(18.dp)
          )
        }
      }

      // Perspective faint grid toggle
      if (isPerspective) {
        IconButton(onClick = onTogglePerspectiveGrid, modifier = Modifier.testTag("guide_toggle_persp_grid")) {
          Icon(
            imageVector = Icons.Default.GridOn,
            contentDescription = "পারস্পেক্টিভ গ্রিড",
            tint = if (state.showPerspectiveGrid) AkibukiColors.LightPrimary else AkibukiColors.LightSecondary,
            modifier = Modifier.size(18.dp)
          )
        }
      }

      IconButton(onClick = onClose, modifier = Modifier.testTag("guide_close_btn")) {
        Icon(
          imageVector = Icons.Default.Close,
          contentDescription = "গাইড বন্ধ করুন",
          tint = AkibukiColors.LightInk,
          modifier = Modifier.size(18.dp)
        )
      }
    }
  }
}
