package com.example

import androidx.compose.ui.geometry.Offset
import com.example.model.BrushParamSnapshot
import com.example.model.CustomBrushPreset
import com.example.model.DrawingToolType
import com.example.model.GuideType
import com.example.model.PrecisionGuideState
import com.example.model.PressureCurvePreset
import com.example.model.StrokePoint
import com.example.ui.BrushImportResult
import com.example.ui.CustomBrushManager
import com.example.ui.FillToolEngine
import com.example.ui.PrecisionGuidesEngine
import com.example.ui.PredictiveStrokeRecognizer
import com.example.ui.RecognizedShapeKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase1ToolsUnitTest {

  // =========================================================================
  // 1) Flood Fill Kernel Tests
  // =========================================================================

  @Test
  fun floodFill_staysInsideClosedBox_andFillsCenter() {
    val w = 40
    val h = 40
    val white = 0xFFFFFFFF.toInt()
    val black = 0xFF000000.toInt()
    val src = IntArray(w * h) { white }
    // Closed black box border at 10..29
    for (x in 10..29) {
      src[10 * w + x] = black
      src[29 * w + x] = black
    }
    for (y in 10..29) {
      src[y * w + 10] = black
      src[y * w + 29] = black
    }

    val out = FillToolEngine.computeFloodFillPixels(
      srcPixels = src,
      width = w,
      height = h,
      tapX = 20,
      tapY = 20,
      tolerance = 20,
      contiguous = true,
      gapClosePx = 0,
      fillRgb = 0x0E6B4F,
      fillAlpha = 255
    )

    assertNotNull(out)
    out!!
    // Inside box must be filled
    assertEquals(255, (out[20 * w + 20] ushr 24) and 0xFF)
    assertEquals(0x0E6B4F, out[20 * w + 20] and 0x00FFFFFF)
    // Far outside box must remain empty
    assertEquals(0, (out[2 * w + 2] ushr 24) and 0xFF)
  }

  @Test
  fun floodFill_gapClosePreventsLeakAcrossSmallOpening() {
    val w = 40
    val h = 40
    val white = 0xFFFFFFFF.toInt()
    val black = 0xFF000000.toInt()
    val src = IntArray(w * h) { white }
    for (x in 10..29) {
      src[10 * w + x] = black
      src[29 * w + x] = black
    }
    for (y in 10..29) {
      src[y * w + 10] = black
      src[y * w + 29] = black
    }
    // Leave a 2px gap in the top edge (x = 19, 20)
    src[10 * w + 19] = white
    src[10 * w + 20] = white

    val leaked = FillToolEngine.computeFloodFillPixels(
      srcPixels = src, width = w, height = h, tapX = 20, tapY = 20,
      tolerance = 15, contiguous = true, gapClosePx = 0, fillRgb = 0xD97706, fillAlpha = 255
    )
    assertNotNull(leaked)
    assertTrue("Without gap closing, fill leaks outside", ((leaked!![2 * w + 2] ushr 24) and 0xFF) > 0)

    val sealed = FillToolEngine.computeFloodFillPixels(
      srcPixels = src, width = w, height = h, tapX = 20, tapY = 20,
      tolerance = 15, contiguous = true, gapClosePx = 2, fillRgb = 0xD97706, fillAlpha = 255
    )
    assertNotNull(sealed)
    assertEquals("With gapClosePx=2, interior is filled", 255, (sealed!![20 * w + 20] ushr 24) and 0xFF)
    assertEquals("With gapClosePx=2, outside stays empty", 0, (sealed[2 * w + 2] ushr 24) and 0xFF)
  }

  @Test
  fun floodFill_nonContiguousFillsSeparatedRegions_andRespectsAlphaLock() {
    val w = 30
    val h = 10
    val white = 0xFFFFFFFF.toInt()
    val black = 0xFF000000.toInt()
    val src = IntArray(w * h) { white }
    // Vertical wall dividing left and right white halves
    for (y in 0 until h) src[y * w + 15] = black

    val both = FillToolEngine.computeFloodFillPixels(
      srcPixels = src, width = w, height = h, tapX = 3, tapY = 5,
      tolerance = 10, contiguous = false, gapClosePx = 0, fillRgb = 0x0E6B4F, fillAlpha = 255
    )
    assertNotNull(both)
    assertEquals(255, (both!![5 * w + 3] ushr 24) and 0xFF)
    assertEquals(255, (both[5 * w + 24] ushr 24) and 0xFF)

    // Alpha lock mask allows only x < 10
    val alphaMask = ByteArray(w * h) { idx -> if (idx % w < 10) 255.toByte() else 0 }
    val locked = FillToolEngine.computeFloodFillPixels(
      srcPixels = src, width = w, height = h, tapX = 3, tapY = 5,
      tolerance = 10, contiguous = false, gapClosePx = 0, fillRgb = 0x0E6B4F, fillAlpha = 255,
      activeLayerAlpha = alphaMask
    )
    assertNotNull(locked)
    assertEquals(255, (locked!![5 * w + 3] ushr 24) and 0xFF)
    assertEquals(0, (locked[5 * w + 24] ushr 24) and 0xFF)
  }

  // =========================================================================
  // 2) Predictive Stroke Recognizer Tests
  // =========================================================================

  @Test
  fun predictiveStroke_recognizesLineCircleEllipseTriangleRectangle_andIgnoresScribble() {
    // Line
    val linePts = List(20) { i ->
      StrokePoint(Offset(100f + i * 15f, 200f + sin(i * 0.4f) * 2f), 0.5f, i * 16L)
    }
    assertEquals(RecognizedShapeKind.LINE, PredictiveStrokeRecognizer.recognize(linePts)?.kind)

    // Circle
    val circlePts = List(40) { i ->
      val a = (i.toFloat() / 39f) * 2f * PI.toFloat()
      StrokePoint(Offset(300f + cos(a) * 100f, 300f + sin(a) * 100f), 0.5f, i * 16L)
    }
    assertEquals(RecognizedShapeKind.CIRCLE, PredictiveStrokeRecognizer.recognize(circlePts)?.kind)

    // Ellipse
    val ellipsePts = List(40) { i ->
      val a = (i.toFloat() / 39f) * 2f * PI.toFloat()
      StrokePoint(Offset(300f + cos(a) * 150f, 300f + sin(a) * 75f), 0.5f, i * 16L)
    }
    assertEquals(RecognizedShapeKind.ELLIPSE, PredictiveStrokeRecognizer.recognize(ellipsePts)?.kind)

    // Triangle
    val triCorners = listOf(Offset(200f, 100f), Offset(320f, 300f), Offset(80f, 300f))
    val triPts = samplePoly(triCorners)
    assertEquals(RecognizedShapeKind.TRIANGLE, PredictiveStrokeRecognizer.recognize(triPts)?.kind)

    // Rectangle
    val rectCorners = listOf(Offset(100f, 100f), Offset(320f, 100f), Offset(320f, 260f), Offset(100f, 260f))
    val rectPts = samplePoly(rectCorners)
    assertEquals(RecognizedShapeKind.RECTANGLE, PredictiveStrokeRecognizer.recognize(rectPts)?.kind)

    // Random zig-zag scribble should return null (leave freehand untouched!)
    val scribblePts = List(24) { i ->
      StrokePoint(Offset(100f + i * 12f, 200f + (if (i % 2 == 0) -60f else 60f)), 0.5f, i * 16L)
    }
    assertNull(PredictiveStrokeRecognizer.recognize(scribblePts))
  }

  private fun samplePoly(corners: List<Offset>): List<StrokePoint> {
    val pts = mutableListOf<StrokePoint>()
    var t = 0L
    for (i in corners.indices) {
      val a = corners[i]
      val b = corners[(i + 1) % corners.size]
      for (s in 0 until 8) {
        val f = s / 8f
        pts.add(StrokePoint(Offset(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f), 0.5f, t))
        t += 16L
      }
    }
    pts.add(StrokePoint(corners.first(), 0.5f, t))
    return pts
  }

  // =========================================================================
  // 3) Precision Guides & Free Symmetry Tests
  // =========================================================================

  @Test
  fun precisionGuides_snapStraightCirclePerspective_andReflectFreeAxis() {
    val state = PrecisionGuideState(
      activeType = GuideType.STRAIGHT_RULER,
      snapEnabled = true,
      rulerCenter = Offset(500f, 500f),
      rulerAngleDeg = 0f,
      circleCenter = Offset(500f, 500f),
      circleRadius = 200f,
      vp1 = Offset(500f, 100f),
      initializedForSize = true
    )

    // Straight horizontal ruler snaps Y to 500
    val (snappedLine, _) = PrecisionGuidesEngine.snapPoint(Offset(640f, 575f), state, Offset(500f, 500f), null)
    assertEquals(640f, snappedLine.x, 0.5f)
    assertEquals(500f, snappedLine.y, 0.5f)

    // Circle guide snaps point radius to exactly 200
    val circleState = state.copy(activeType = GuideType.CIRCLE)
    val (snappedCircle, _) = PrecisionGuidesEngine.snapPoint(Offset(620f, 620f), circleState, Offset(500f, 500f), null)
    assertEquals(200f, hypot(snappedCircle.x - 500f, snappedCircle.y - 500f), 0.8f)

    // Perspective 1pt locks ray direction toward VP1 when moving upward
    val perspState = state.copy(activeType = GuideType.PERSPECTIVE_1PT)
    val (_, rayDir) = PrecisionGuidesEngine.snapPoint(Offset(500f, 380f), perspState, Offset(500f, 500f), null)
    assertNotNull(rayDir)
    assertTrue("Expected ray pointing toward VP1 (negative Y)", abs(rayDir!!.y) > 0.9f)

    // Free symmetry vertical axis at x = 500 reflects (420, 300) -> (580, 300)
    val reflected = PrecisionGuidesEngine.reflectAcrossFreeAxis(
      points = listOf(StrokePoint(Offset(420f, 300f), 0.5f, 0L)),
      axisCenter = Offset(500f, 500f),
      axisAngleDeg = 90f
    )
    assertEquals(580f, reflected.first().offset.x, 0.5f)
    assertEquals(300f, reflected.first().offset.y, 0.5f)
  }

  // =========================================================================
  // 4) Custom Brush JSON Export/Import & Pressure Curve Tests
  // =========================================================================

  @Test
  fun customBrush_jsonRoundTrip_andValidationErrors() {
    val brush = CustomBrushPreset(
      id = "custom_qalam01",
      name = "আমার কলম",
      baseGradeCode = "DIP_PEN",
      params = BrushParamSnapshot(
        baseToolType = DrawingToolType.DIP_PEN,
        baseWidth = 12f,
        baseOpacity = 0.92f,
        flow = 0.85f,
        spacing = 0.14f,
        scatter = 0.05f,
        rotationDeg = 12f,
        nibAngleDeg = 42f,
        nibWidthRatio = 0.30f,
        pressurePreset = PressureCurvePreset.SOFT,
        pressureControlY = PressureCurvePreset.SOFT.controlY,
        pressureToSize = true,
        pressureToOpacity = true,
        isCustomBrush = true,
        customBrushName = "আমার কলম"
      )
    )

    val json = CustomBrushManager.exportBrushesToJson(listOf(brush))
    val ok = CustomBrushManager.importBrushesFromJson(json)
    assertTrue(ok is BrushImportResult.Success)
    val imported = (ok as BrushImportResult.Success).brushes
    assertEquals(1, imported.size)
    assertEquals("আমার কলম", imported[0].name)
    assertEquals(42f, imported[0].params.nibAngleDeg, 0.1f)
    assertEquals(0.30f, imported[0].params.nibWidthRatio, 0.01f)
    assertTrue(imported[0].params.usesCalligraphyNib)

    // Invalid files produce clear Bangla errors
    assertTrue(CustomBrushManager.importBrushesFromJson("") is BrushImportResult.Error)
    assertTrue(CustomBrushManager.importBrushesFromJson("not-json") is BrushImportResult.Error)
    assertTrue(CustomBrushManager.importBrushesFromJson("""{"schema":"other","brushes":[]}""") is BrushImportResult.Error)
    assertTrue(CustomBrushManager.importBrushesFromJson("""{"schema":"akibuki_custom_brushes","brushes":[]}""") is BrushImportResult.Error)
  }

  @Test
  fun pressureCurve_evaluatesSoftNormalHardAndOff() {
    val soft = BrushParamSnapshot(pressurePreset = PressureCurvePreset.SOFT, pressureControlY = PressureCurvePreset.SOFT.controlY)
    val hard = BrushParamSnapshot(pressurePreset = PressureCurvePreset.HARD, pressureControlY = PressureCurvePreset.HARD.controlY)
    val off = BrushParamSnapshot(pressurePreset = PressureCurvePreset.OFF, pressureControlY = PressureCurvePreset.OFF.controlY)

    assertTrue("SOFT curve should output higher value than HARD at 0.5", soft.evalPressure(0.5f) > hard.evalPressure(0.5f))
    assertEquals("OFF curve always returns 1.0", 1.0f, off.evalPressure(0.2f), 0.001f)
  }
}
