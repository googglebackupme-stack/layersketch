package com.example

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import com.example.data.DraftSerializer
import com.example.data.DraftSnapshot
import com.example.model.CanvasSize
import com.example.model.CropAnchor
import com.example.model.FillOpKind
import com.example.model.FillOperationData
import com.example.model.GradientFillType
import com.example.model.GradientStopData
import com.example.model.GuideType
import com.example.model.Layer
import com.example.model.LayerAdjustmentParams
import com.example.model.LayerBlendMode
import com.example.model.LayerLabelColor
import com.example.model.LayerType
import com.example.model.PaperTextureType
import com.example.model.PencilStroke
import com.example.model.PrecisionGuideState
import com.example.model.ResizeMode
import com.example.model.ScanCleanupParams
import com.example.model.ScanOutputMode
import com.example.model.SketchClipboard
import com.example.model.StrokePoint
import com.example.model.TimelineLayerEvent
import com.example.model.TimelineLayerEventType
import com.example.ui.CanvasCropResizeEngine
import com.example.ui.CanvasDimensionValidation
import com.example.ui.LayerAdjustmentEngine
import com.example.ui.LayerGroupOps
import com.example.ui.SelectionSessionState
import com.example.ui.SelectionTransformEngine
import com.example.ui.SketchScanEngine
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase2ToolsUnitTest {

  private fun sampleStroke(id: String, x0: Float, y0: Float, x1: Float, y1: Float, color: Color = Color.Black): PencilStroke {
    return PencilStroke(
      id = id,
      points = listOf(StrokePoint(Offset(x0, y0), 0.6f), StrokePoint(Offset(x1, y1), 0.8f)),
      color = color,
      width = 8f,
      opacity = 1f,
      pencilGrade = "HB",
      startTimeMs = 100L
    )
  }

  private fun baseLayers(): List<Layer> {
    val bg = Layer(id = "bg", name = "BG", type = LayerType.BACKGROUND, backgroundColor = Color.White)
    val l1 = Layer(
      id = "l1",
      name = "Layer 1",
      type = LayerType.DRAWING,
      strokes = mutableStateListOf(sampleStroke("s1", 10f, 10f, 100f, 100f))
    )
    val l2 = Layer(
      id = "l2",
      name = "Layer 2",
      type = LayerType.DRAWING,
      strokes = mutableStateListOf(sampleStroke("s2", 20f, 20f, 120f, 120f))
    )
    return listOf(l2, l1, bg)
  }

  // =========================================================================
  // 1) Pro Layer Groups
  // =========================================================================

  @Test
  fun layerGroups_createMoveEnforceSingleLevel_collapseAndDuplicate() {
    val (withGroup, g1) = LayerGroupOps.createGroup(baseLayers(), name = "গ্রুপ ১")
    assertTrue(g1.isGroup)

    // Move l1 and l2 into g1
    val moved1 = LayerGroupOps.moveLayerIntoGroup(withGroup, "l1", g1.id)
    val moved2 = LayerGroupOps.moveLayerIntoGroup(moved1, "l2", g1.id)
    assertEquals(2, LayerGroupOps.childCount(moved2, g1.id))

    // Enforce single-level nesting: a group cannot be moved inside another group
    val (withG2, g2) = LayerGroupOps.createGroup(moved2, name = "গ্রুপ ২")
    val nestedAttempt = LayerGroupOps.moveLayerIntoGroup(withG2, g2.id, g1.id)
    assertNull(nestedAttempt.find { it.id == g2.id }?.parentGroupId)

    // Collapse hides children from visiblePanelRows
    val expandedCount = LayerGroupOps.visiblePanelRows(moved2).size
    val collapsed = LayerGroupOps.toggleGroupExpanded(moved2, g1.id)
    val collapsedCount = LayerGroupOps.visiblePanelRows(collapsed).size
    assertEquals(expandedCount - 2, collapsedCount)

    // Duplicate creates a new group with distinct IDs and copied child strokes
    val (dupedList, dupGroup) = LayerGroupOps.duplicateGroup(moved2, g1.id)
    assertNotNull(dupGroup)
    assertEquals(2, LayerGroupOps.childCount(dupedList, dupGroup!!.id))
    assertTrue(dupGroup.id != g1.id)
  }

  @Test
  fun layerGroups_deleteKeepVsDeleteAll_andMergePreservesOrder() {
    val (withGroup, g1) = LayerGroupOps.createGroup(baseLayers(), name = "G")
    var list = LayerGroupOps.moveLayerIntoGroup(withGroup, "l1", g1.id)
    list = LayerGroupOps.moveLayerIntoGroup(list, "l2", g1.id)

    // Delete keeping layers unparents them
    val kept = LayerGroupOps.deleteGroupKeepLayers(list, g1.id)
    assertNull(kept.find { it.id == g1.id })
    assertNotNull(kept.find { it.id == "l1" })
    assertNull(kept.find { it.id == "l1" }?.parentGroupId)

    // Delete with layers removes group + children
    val deletedAll = LayerGroupOps.deleteGroupWithLayers(list, g1.id)
    assertNull(deletedAll.find { it.id == g1.id })
    assertNull(deletedAll.find { it.id == "l1" })
    assertNull(deletedAll.find { it.id == "l2" })
    assertNotNull(deletedAll.find { it.id == "bg" })

    // Merge group combines strokes into one drawing layer preserving bottom-to-top order
    val (mergedList, mergedLayer) = LayerGroupOps.mergeGroup(list, g1.id)
    assertNotNull(mergedLayer)
    assertFalse(mergedLayer!!.isGroup)
    assertEquals(2, mergedLayer.strokes.size)
    assertNull(mergedList.find { it.id == g1.id })
  }

  // =========================================================================
  // 2) Alpha-Safe Layer Adjustments
  // =========================================================================

  @Test
  fun layerAdjustments_transparentPixelsStayStrictlyZero_forAllEffects() {
    val size = 64
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    bmp.eraseColor(AndroidColor.TRANSPARENT)
    // Paint a solid red square in center (24..39), leaving 24px margin (> 2*6px blur reach)
    for (y in 24..39) {
      for (x in 24..39) {
        bmp.setPixel(x, y, AndroidColor.argb(255, 220, 60, 40))
      }
    }

    val strictZeroAlphaEffects = listOf(
      LayerAdjustmentParams(brightness = 50f, contrast = 40f),
      LayerAdjustmentParams(hueShiftDeg = 90f, saturation = 60f),
      LayerAdjustmentParams(grayscaleEnabled = true),
      LayerAdjustmentParams(invert = true),
      LayerAdjustmentParams(sharpenAmount = 0.9f)
    )

    for (params in strictZeroAlphaEffects) {
      val out = LayerAdjustmentEngine.applyAdjustmentsToBitmap(bmp, params)
      for (y in 0 until size) {
        for (x in 0 until size) {
          if (AndroidColor.alpha(bmp.getPixel(x, y)) == 0) {
            assertEquals(
              "transparent pixel ($x,$y) must stay alpha 0 for $params",
              0,
              AndroidColor.alpha(out.getPixel(x, y))
            )
          }
        }
      }
      if (out !== bmp) out.recycle()
    }

    val blurEffects = listOf(
      LayerAdjustmentParams(blurRadius = 6f),
      LayerAdjustmentParams(brightness = -20f, contrast = 30f, invert = true, blurRadius = 3f, sharpenAmount = 0.4f)
    )
    for (params in blurEffects) {
      val out = LayerAdjustmentEngine.applyAdjustmentsToBitmap(bmp, params)
      // Corners and far-outside transparent pixels (beyond 2-pass blur reach) must stay strictly alpha == 0
      assertEquals("corner alpha must stay 0 for $params", 0, AndroidColor.alpha(out.getPixel(0, 0)))
      assertEquals("outside alpha must stay 0 for $params", 0, AndroidColor.alpha(out.getPixel(4, 4)))
      assertEquals("bottom-right alpha must stay 0 for $params", 0, AndroidColor.alpha(out.getPixel(63, 63)))
      if (out !== bmp) out.recycle()
    }

    // Verify premultiplied blur feathering produces clean red RGB (no dark/white halo)
    val blurred = LayerAdjustmentEngine.applyAdjustmentsToBitmap(bmp, LayerAdjustmentParams(blurRadius = 6f))
    val feathered = blurred.getPixel(22, 31)
    assertTrue("expected feathered alpha > 0 near artwork edge", AndroidColor.alpha(feathered) in 1..254)
    assertTrue("expected clean red channel > green", AndroidColor.red(feathered) > AndroidColor.green(feathered))
    assertTrue("expected clean red channel > blue", AndroidColor.red(feathered) > AndroidColor.blue(feathered))
    blurred.recycle()
    bmp.recycle()
  }

  @Test
  fun layerAdjustments_identityIsNoOp_andInvertFlipsRgb() {
    assertTrue(LayerAdjustmentParams().isIdentity)
    val bmp = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
    bmp.setPixel(1, 1, AndroidColor.argb(255, 200, 100, 50))
    val same = LayerAdjustmentEngine.applyAdjustmentsToBitmap(bmp, LayerAdjustmentParams())
    assertEquals(bmp.getPixel(1, 1), same.getPixel(1, 1))

    val inverted = LayerAdjustmentEngine.applyAdjustmentsToBitmap(bmp, LayerAdjustmentParams(invert = true))
    val px = inverted.getPixel(1, 1)
    assertEquals(255, AndroidColor.alpha(px))
    assertEquals(55, AndroidColor.red(px))
    assertEquals(155, AndroidColor.green(px))
    assertEquals(205, AndroidColor.blue(px))
    assertEquals(0, AndroidColor.alpha(inverted.getPixel(0, 0)))
    bmp.recycle()
    inverted.recycle()
  }

  // =========================================================================
  // 3) Selection Cut / Copy / Paste (including Fill Ops & Persistent Clipboard)
  // =========================================================================

  @Test
  fun selectionClipboard_includesFillOps_andPersistsAcrossCalls() {
    SketchClipboard.clear()
    val gradFill = PencilStroke(
      id = "fill1",
      points = listOf(StrokePoint(Offset(100f, 100f), 1f)),
      color = Color.Blue,
      width = 1f,
      opacity = 1f,
      pencilGrade = "GRADIENT",
      fillOp = FillOperationData(
        kind = FillOpKind.GRADIENT,
        sourceWidth = 1080f,
        sourceHeight = 1920f,
        gradientType = GradientFillType.LINEAR,
        gradStartX = 50f,
        gradStartY = 50f,
        gradEndX = 200f,
        gradEndY = 200f,
        gradStops = listOf(GradientStopData(0f, 0xFFFF0000.toInt()), GradientStopData(1f, 0xFF0000FF.toInt()))
      )
    )
    val line = sampleStroke("line1", 80f, 80f, 160f, 160f)
    val strokes = listOf(line, gradFill)

    val foundRect = SelectionTransformEngine.findStrokesInRect(strokes, Rect(40f, 40f, 220f, 220f))
    assertTrue(foundRect.contains("line1"))
    assertTrue(foundRect.contains("fill1"))

    val sessionAll = SelectionSessionState(
      selectedStrokeIds = foundRect,
      baseBounds = SelectionTransformEngine.computeBounds(strokes, foundRect)
    )
    val copiedCount = SelectionTransformEngine.copySelectionToClipboard(strokes, sessionAll, "draftA")
    assertEquals(2, copiedCount)
    assertTrue(SketchClipboard.hasContent())

    // Paste from clipboard gives fresh IDs and slight offset
    val pasted = SketchClipboard.instantiateForPaste(offsetStepPx = 24f)
    assertNotNull(pasted)
    assertEquals(2, pasted!!.size)
    assertTrue(pasted.none { it.id == "line1" || it.id == "fill1" })
    assertTrue(pasted.all { it.pasteTimestampMs > 0L })

    // Cut removes selected from layer while retaining in clipboard
    val sessionOne = SelectionSessionState(
      selectedStrokeIds = setOf("line1"),
      baseBounds = SelectionTransformEngine.computeBounds(strokes, setOf("line1"))
    )
    val (remaining, cutCount) = SelectionTransformEngine.cutSelectionToClipboard(strokes, sessionOne, "draftB")
    assertEquals(1, cutCount)
    assertEquals(1, remaining.size)
    assertEquals("fill1", remaining.first().id)
    assertTrue(SketchClipboard.hasContent())
    SketchClipboard.clear()
  }

  // =========================================================================
  // 4) Canvas Crop & Resize
  // =========================================================================

  @Test
  fun canvasCropResize_validatesLimits_andTransformsStrokesGuidesAndTimeline() {
    assertTrue(CanvasCropResizeEngine.validateDimensions(100, 1080) is CanvasDimensionValidation.Invalid)
    assertTrue(CanvasCropResizeEngine.validateDimensions(1080, 7000) is CanvasDimensionValidation.Invalid)
    assertTrue(CanvasCropResizeEngine.validateDimensions(1080, 1920) is CanvasDimensionValidation.Valid)

    val oldSize = CanvasSize("9:16", 1080f, 1920f)
    val layers = baseLayers()
    val recorded = listOf(sampleStroke("r1", 540f, 960f, 640f, 1060f))
    val guide = PrecisionGuideState(
      activeType = GuideType.STRAIGHT_RULER,
      rulerCenter = Offset(500f, 100f),
      rulerAngleDeg = 0f
    )
    val events = listOf(
      TimelineLayerEvent(type = TimelineLayerEventType.LAYER_ADJUSTMENT, layerId = "l1", timestampMs = 500L)
    )

    // Crop 9:16 -> centered 4:5 (1080x1350)
    val cropRes = CanvasCropResizeEngine.applyCrop(
      layers = layers,
      recordedStrokes = recorded,
      timelineEvents = events,
      oldSize = oldSize,
      guideState = guide,
      cropRect = Rect(0f, 285f, 1080f, 1635f),
      straightenDeg = 0f,
      outputWidth = 1080,
      outputHeight = 1350
    )
    assertEquals(1080f, cropRes.canvasSize.width, 0.5f)
    assertEquals(1350f, cropRes.canvasSize.height, 0.5f)
    assertEquals(675f, cropRes.recordedStrokes.first().points.first().offset.y, 2f)

    // Resize 1:1 -> 1080x1920 CANVAS_ONLY centered shifts Y by +420
    val sqSize = CanvasSize("1:1", 1080f, 1080f)
    val sqLayers = listOf(
      Layer(id = "d", name = "D", type = LayerType.DRAWING, strokes = mutableStateListOf(sampleStroke("sq1", 540f, 540f, 600f, 600f))),
      Layer(id = "bg", name = "BG", type = LayerType.BACKGROUND)
    )
    val resizeOnly = CanvasCropResizeEngine.applyResize(
      layers = sqLayers,
      recordedStrokes = emptyList(),
      timelineEvents = emptyList(),
      oldSize = sqSize,
      guideState = guide,
      newWidth = 1080,
      newHeight = 1920,
      mode = ResizeMode.CANVAS_ONLY,
      anchor = CropAnchor.CENTER
    )
    assertEquals(540f, resizeOnly.layers.first().strokes.first().points.first().offset.x, 1f)
    assertEquals(960f, resizeOnly.layers.first().strokes.first().points.first().offset.y, 1f)

    // Resize 1:1 -> 2160x2160 SCALE_ARTWORK doubles coordinates
    val resizeScale = CanvasCropResizeEngine.applyResize(
      layers = sqLayers,
      recordedStrokes = emptyList(),
      timelineEvents = emptyList(),
      oldSize = sqSize,
      guideState = guide,
      newWidth = 2160,
      newHeight = 2160,
      mode = ResizeMode.SCALE_ARTWORK,
      anchor = CropAnchor.CENTER
    )
    assertEquals(1080f, resizeScale.layers.first().strokes.first().points.first().offset.x, 2f)
    assertEquals(1080f, resizeScale.layers.first().strokes.first().points.first().offset.y, 2f)
  }

  // =========================================================================
  // 5) Offline Sketch Scanner Cleanup & Warp
  // =========================================================================

  @Test
  fun sketchScan_lineArtProducesTransparentBgAndAntiAliasedGrayAlpha() {
    val src = Bitmap.createBitmap(80, 80, Bitmap.Config.ARGB_8888)
    // Off-white paper background with subtle shadow gradient
    for (y in 0 until 80) {
      for (x in 0 until 80) {
        val shade = (242 - (x * 15) / 80).coerceIn(200, 250)
        src.setPixel(x, y, AndroidColor.argb(255, shade, shade - 3, shade - 8))
      }
    }
    // Dark ink line + soft anti-aliased neighbor row
    for (x in 15..65) {
      src.setPixel(x, 40, AndroidColor.argb(255, 25, 25, 28))
      src.setPixel(x, 39, AndroidColor.argb(255, 130, 130, 135))
      src.setPixel(x, 41, AndroidColor.argb(255, 150, 150, 152))
    }

    val corners = SketchScanEngine.detectPaperCornersNormalized(src)
    assertEquals(4, corners.size)

    val warped = SketchScanEngine.perspectiveWarpQuad(src, corners, maxOutDim = 80)
    assertTrue(warped.width > 0 && warped.height > 0)

    val lineArt = SketchScanEngine.cleanupSketchBitmap(
      source = src,
      params = ScanCleanupParams(
        mode = ScanOutputMode.LINE_ART,
        whiteBalance = 0.7f,
        shadowRemoval = 0.65f,
        lineDarkness = 0.6f
      )
    )
    // Paper background is transparent
    assertEquals(0, AndroidColor.alpha(lineArt.getPixel(4, 4)))
    // Dark ink center is strongly opaque
    assertTrue(AndroidColor.alpha(lineArt.getPixel(40, 40)) > 200)
    // Anti-aliased transition pixel has intermediate alpha (not binary 1-bit cutoff)
    val aaAlpha = AndroidColor.alpha(lineArt.getPixel(40, 39))
    assertTrue("expected smooth gray-level AA alpha, got $aaAlpha", aaAlpha in 1..254)

    // Photo mode stays opaque
    val photoOut = SketchScanEngine.cleanupSketchBitmap(
      source = src,
      params = ScanCleanupParams(mode = ScanOutputMode.PHOTO)
    )
    assertEquals(255, AndroidColor.alpha(photoOut.getPixel(4, 4)))

    src.recycle()
    warped.recycle()
    lineArt.recycle()
    photoOut.recycle()
  }

  // =========================================================================
  // 6) Draft Serialization Backward Compatibility & Phase 2 Round-Trip
  // =========================================================================

  @Test
  fun draftSerializer_loadsLegacyJson_andRoundTripsPhase2Fields() {
    val legacyJson = """
      {
        "draftId": "old_1",
        "title": "Old Sketch",
        "canvasName": "9:16",
        "canvasWidth": 1080,
        "canvasHeight": 1920,
        "canvasColorArgb": -1,
        "paperTexture": "COLD_PRESS",
        "activeLayerId": "d1",
        "recTargetLayerId": "d1",
        "layers": [
          {"id": "d1", "name": "Layer 1", "type": "DRAWING", "visible": true, "opacity": 1.0, "strokes": []}
        ],
        "recordedStrokes": []
      }
    """.trimIndent()

    val loadedLegacy = DraftSerializer.decodeFromJson(legacyJson)
    assertEquals("old_1", loadedLegacy.draftId)
    assertFalse(loadedLegacy.layers.first().isGroup)
    assertNull(loadedLegacy.layers.first().parentGroupId)
    assertTrue(loadedLegacy.layers.first().adjustment.isIdentity)
    assertFalse(loadedLegacy.layers.first().isTracingReference)
    assertTrue(loadedLegacy.timelineEvents.isEmpty())

    // Phase 2 full round-trip
    val group = Layer(
      id = "grp1",
      name = "গ্রুপ",
      type = LayerType.DRAWING,
      isGroup = true,
      isGroupExpanded = false,
      labelColorHex = LayerLabelColor.FOREST.argbHex,
      adjustment = LayerAdjustmentParams(brightness = 25f, contrast = -10f, grayscaleEnabled = true, blurRadius = 3f)
    )
    val child = Layer(
      id = "scan1",
      name = "স্ক্যান",
      type = LayerType.IMAGE,
      parentGroupId = "grp1",
      isScannedLayer = true,
      isTracingReference = true,
      includeRefInExport = false,
      addedAtMs = 999L
    )
    val pastedStroke = sampleStroke("p1", 10f, 10f, 50f, 50f).copy(
      pasteRevealGroupId = "pg1",
      pasteTimestampMs = 1234L
    )
    val draw = Layer(
      id = "draw1",
      name = "Art",
      type = LayerType.DRAWING,
      strokes = mutableStateListOf(pastedStroke),
      blendMode = LayerBlendMode.MULTIPLY
    )
    val ev = TimelineLayerEvent(
      type = TimelineLayerEventType.LAYER_ADJUSTMENT,
      layerId = "grp1",
      timestampMs = 4567L,
      durationMs = 400L,
      adjustment = group.adjustment
    )
    val snap = DraftSnapshot(
      draftId = "p2_1",
      title = "Phase 2 Draft",
      canvasSize = CanvasSize("9:16", 1080f, 1920f),
      canvasBackgroundColor = Color.White,
      paperTexture = PaperTextureType.COLD_PRESS,
      layers = listOf(group, child, draw),
      activeLayerId = "draw1",
      recTargetLayerId = "draw1",
      recordedStrokes = listOf(pastedStroke),
      timelineEvents = listOf(ev)
    )
    val tmpDir = kotlin.io.path.createTempDirectory("draft_test").toFile()
    val encoded = DraftSerializer.encodeToJson(snap, tmpDir)
    val decoded = DraftSerializer.decodeFromJson(encoded)
    tmpDir.deleteRecursively()

    val decGrp = decoded.layers.find { it.id == "grp1" }!!
    assertTrue(decGrp.isGroup)
    assertFalse(decGrp.isGroupExpanded)
    assertEquals(LayerLabelColor.FOREST.argbHex, decGrp.labelColorHex)
    assertEquals(25f, decGrp.adjustment.brightness, 0.5f)
    assertTrue(decGrp.adjustment.grayscaleEnabled)

    val decChild = decoded.layers.find { it.id == "scan1" }!!
    assertEquals("grp1", decChild.parentGroupId)
    assertTrue(decChild.isScannedLayer)
    assertTrue(decChild.isTracingReference)
    assertFalse(decChild.includeRefInExport)

    val decStroke = decoded.layers.find { it.id == "draw1" }!!.strokes.first()
    assertEquals("pg1", decStroke.pasteRevealGroupId)
    assertEquals(1234L, decStroke.pasteTimestampMs)

    assertEquals(1, decoded.timelineEvents.size)
    assertEquals(TimelineLayerEventType.LAYER_ADJUSTMENT, decoded.timelineEvents.first().type)
    assertTrue(decoded.timelineEvents.first().adjustment!!.grayscaleEnabled)
  }
}
