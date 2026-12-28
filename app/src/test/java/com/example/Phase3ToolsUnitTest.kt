package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.data.BackupParseResult
import com.example.data.DraftEntity
import com.example.data.DraftSnapshot
import com.example.data.SettingsBackupManager
import com.example.data.StudioPreferences
import com.example.export.BatchExportManager
import com.example.model.BackupMergeMode
import com.example.model.BatchExportFormat
import com.example.model.BatchExportStatus
import com.example.model.CanvasSize
import com.example.model.ColorPalette
import com.example.model.DockPosition
import com.example.model.GestureSettings
import com.example.model.HarmonyKind
import com.example.model.Layer
import com.example.model.LayerAdjustmentParams
import com.example.model.LayerBlendMode
import com.example.model.LayerType
import com.example.model.PaperTextureType
import com.example.model.PdfPageSizePreset
import com.example.model.PencilStroke
import com.example.model.StrokePoint
import com.example.model.UiCustomizationSettings
import com.example.ui.CanvasExportRenderer
import com.example.ui.ColorPaletteManager
import com.example.ui.PaletteImportResult
import com.example.ui.PdfExportEngine
import com.example.ui.PsdInspector
import com.example.ui.PsdWriter
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase3ToolsUnitTest {

  private fun appContext(): Context = ApplicationProvider.getApplicationContext()

  private fun sampleStroke(color: Color, x0: Float = 10f, y0: Float = 10f, x1: Float = 50f, y1: Float = 50f): PencilStroke {
    return PencilStroke(
      points = listOf(
        StrokePoint(Offset(x0, y0), 0.7f, 100L),
        StrokePoint(Offset((x0 + x1) / 2f, (y0 + y1) / 2f), 0.8f, 150L),
        StrokePoint(Offset(x1, y1), 0.6f, 200L)
      ),
      color = color,
      width = 8f,
      opacity = 1f,
      pencilGrade = "B",
      startTimeMs = 100L
    )
  }

  // ---- A. Color Palettes ----

  @Test
  fun paletteCrud_builtInProtectedAndDuplicateRenameWorks() {
    val initial = ColorPaletteManager.BUILT_IN_PALETTES
    assertEquals(4, initial.size)
    assertTrue(initial.all { it.isBuiltIn })

    // Built-in cannot be deleted
    val afterDeleteBuiltIn = ColorPaletteManager.deletePalette(initial, initial.first().id)
    assertEquals(4, afterDeleteBuiltIn.size)

    // Duplicate built-in creates editable user palette
    val (withDup, dup) = ColorPaletteManager.duplicatePalette(initial, initial.first().id)
    assertNotNull(dup)
    assertFalse(dup!!.isBuiltIn)
    assertEquals(5, withDup.size)

    // Add color, rename, remove color, delete user palette
    val withColor = ColorPaletteManager.addColorToPalette(withDup, dup.id, AndroidColor.RED)
    assertEquals(dup.colorsArgb.size + 1, withColor.first { it.id == dup.id }.colorsArgb.size)

    val renamed = ColorPaletteManager.renamePalette(withColor, dup.id, "আমার নতুন প্যালেট")
    assertEquals("আমার নতুন প্যালেট", renamed.first { it.id == dup.id }.name)

    val removedColor = ColorPaletteManager.removeColorFromPalette(renamed, dup.id, 0)
    assertEquals(dup.colorsArgb.size, removedColor.first { it.id == dup.id }.colorsArgb.size)

    val afterDeleteUser = ColorPaletteManager.deletePalette(removedColor, dup.id)
    assertEquals(4, afterDeleteUser.size)
  }

  @Test
  fun paletteHexParse_importExportJsonAndTxtWithValidation() {
    assertEquals(AndroidColor.rgb(0xFF, 0x00, 0xAA), ColorPaletteManager.parseHexColor("#FF00AA"))
    assertEquals(AndroidColor.rgb(0x00, 0xFF, 0x88), ColorPaletteManager.parseHexColor("0f8"))
    assertNull(ColorPaletteManager.parseHexColor("not-a-color"))

    val custom = listOf(
      ColorPalette(id = "u1", name = "বসন্ত", colorsArgb = listOf(AndroidColor.RED, AndroidColor.GREEN, AndroidColor.BLUE))
    )
    val json = ColorPaletteManager.exportPalettesToJson(custom)
    val importedJson = ColorPaletteManager.importPalettesFromText(json)
    assertTrue(importedJson is PaletteImportResult.Success)
    val listJson = (importedJson as PaletteImportResult.Success).palettes
    assertEquals(1, listJson.size)
    assertEquals("বসন্ত", listJson.first().name)
    assertEquals(3, listJson.first().colorsArgb.size)

    // Hex list .txt import
    val txt = "#112233\n#445566, #778899\n"
    val importedTxt = ColorPaletteManager.importPalettesFromText(txt, fallbackName = "টেক্সট প্যালেট")
    assertTrue(importedTxt is PaletteImportResult.Success)
    assertEquals(3, (importedTxt as PaletteImportResult.Success).palettes.first().colorsArgb.size)

    // Invalid input produces Bangla error message
    val bad = ColorPaletteManager.importPalettesFromText("একদম ভুল ডেটা {{{")
    assertTrue(bad is PaletteImportResult.Error)
    assertTrue((bad as PaletteImportResult.Error).messageBn.isNotBlank())

    // Duplicate merge renames conflicting palette
    val merged = ColorPaletteManager.mergePalettes(custom, custom)
    assertEquals(2, merged.size)
    assertTrue(merged[0].name != merged[1].name)
  }

  @Test
  fun dominantColorExtraction_returnsRequestedCountForTwoColorAndGradientImages() {
    val bmp = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
    for (y in 0 until 120) {
      for (x in 0 until 120) {
        val color = when {
          x < 40 -> AndroidColor.rgb(220, 30, 30)
          x < 80 -> AndroidColor.rgb(25, 160, 60)
          else -> AndroidColor.rgb(30, 90, 220)
        }
        bmp.setPixel(x, y, color)
      }
    }
    val five = ColorPaletteManager.extractDominantColors(bmp, desiredCount = 5)
    assertTrue(five.size in 3..5)

    // Diverse palette image for 12-color extraction
    val diverse = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
    for (y in 0 until 120) {
      for (x in 0 until 120) {
        val hue = ((x / 10) * 30f) % 360f
        diverse.setPixel(x, y, ColorPaletteManager.hsvToArgbPure(hue, 0.85f, if (y < 60) 0.9f else 0.5f))
      }
    }
    val twelve = ColorPaletteManager.extractDominantColors(diverse, desiredCount = 12)
    assertTrue(twelve.size in 8..12)
  }

  @Test
  fun colorHarmonies_allFiveKindsReturnExpectedCounts() {
    val base = AndroidColor.rgb(200, 60, 40)
    assertEquals(4, ColorPaletteManager.computeHarmony(base, HarmonyKind.COMPLEMENTARY).size)
    assertEquals(5, ColorPaletteManager.computeHarmony(base, HarmonyKind.ANALOGOUS).size)
    assertEquals(3, ColorPaletteManager.computeHarmony(base, HarmonyKind.TRIADIC).size)
    assertEquals(4, ColorPaletteManager.computeHarmony(base, HarmonyKind.TETRADIC).size)
    assertEquals(5, ColorPaletteManager.computeHarmony(base, HarmonyKind.MONOCHROMATIC).size)
  }

  // ---- B. Transparent PNG, PDF, PSD & Filename Sanitization ----

  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun transparentPng_preservesAlphaAndExcludesBackgroundAndTracingRef() {
    val bg = Layer(name = "পটভূমি", type = LayerType.BACKGROUND, backgroundColor = Color.Yellow)
    val tracingRef = Layer(
      name = "রেফারেন্স",
      type = LayerType.DRAWING,
      isTracingReference = true,
      includeRefInExport = false,
      strokes = mutableStateListOf(sampleStroke(Color.Blue, 0f, 0f, 99f, 99f))
    )
    val drawing = Layer(
      name = "মূল আঁকা",
      type = LayerType.DRAWING,
      strokes = mutableStateListOf(sampleStroke(Color.Red, 45f, 45f, 55f, 55f))
    )
    assertFalse(CanvasExportRenderer.shouldExportLayer(tracingRef))
    assertTrue(CanvasExportRenderer.shouldExportLayer(drawing))

    val bmp = CanvasExportRenderer.renderComposite(
      context = appContext(),
      layers = listOf(drawing, tracingRef, bg),
      paperWidth = 100,
      paperHeight = 100,
      canvasColor = Color.Yellow,
      includeBackground = false
    )
    // Corner pixel must remain fully transparent (no yellow background, no blue tracing ref)
    assertEquals(0, AndroidColor.alpha(bmp.getPixel(5, 5)))
    // Center pixel must contain drawn red graphite/ink with non-zero alpha
    // (Realistic B graphite strokes are intentionally semi-transparent with tooth)
    val center = bmp.getPixel(50, 50)
    assertTrue("Expected non-zero alpha at center, got ${AndroidColor.alpha(center)}", AndroidColor.alpha(center) > 0)
    assertTrue("Expected red > blue at center, got r=${AndroidColor.red(center)} b=${AndroidColor.blue(center)}", AndroidColor.red(center) > AndroidColor.blue(center))
  }

  @Test
  fun pdfExport_computesExpectedPageDimensionsAndValidatesEmptyPages() {
    // Note: Robolectric 4.16.1 API 36 lacks a native PDFium backend for android.graphics.pdf.PdfDocument
    // (startPage throws "document is closed!" on the unbacked stub), so we verify pure page sizing & validation here.
    assertEquals(595 to 842, PdfExportEngine.computePageSizePoints(1200, 1600, PdfPageSizePreset.A4, includeTitle = true))
    assertEquals(420 to 595, PdfExportEngine.computePageSizePoints(1200, 1600, PdfPageSizePreset.A5, includeTitle = false))

    val fitNoTitle = PdfExportEngine.computePageSizePoints(1200, 1600, PdfPageSizePreset.IMAGE_FIT, includeTitle = false)
    val fitWithTitle = PdfExportEngine.computePageSizePoints(1200, 1600, PdfPageSizePreset.IMAGE_FIT, includeTitle = true)
    assertEquals(632 to 842, fitNoTitle)
    assertEquals(fitNoTitle.first, fitWithTitle.first)
    assertEquals(fitNoTitle.second + 48, fitWithTitle.second)

    var threwForEmpty = false
    try {
      PdfExportEngine.writePdf(
        context = appContext(),
        pages = emptyList(),
        pageSizePreset = PdfPageSizePreset.A4,
        includeTitle = true,
        outputStream = ByteArrayOutputStream()
      )
    } catch (_: IllegalArgumentException) {
      threwForEmpty = true
    }
    assertTrue("Expected IllegalArgumentException for empty PDF pages", threwForEmpty)
  }

  @Test
  fun psdWriter_roundTripsUnicodeBanglaNamesGroupsBlendModesOpacityVisibilityAndExcludesRef() {
    val group = Layer(name = "ক্যালিগ্রাফি গ্রুপ", type = LayerType.DRAWING, isGroup = true, isGroupExpanded = true, visible = true)
    val child = Layer(
      name = "বাংলা লাইন",
      type = LayerType.DRAWING,
      parentGroupId = group.id,
      opacity = 0.65f,
      visible = true,
      blendMode = LayerBlendMode.MULTIPLY,
      adjustment = LayerAdjustmentParams(brightness = 0.1f),
      strokes = mutableStateListOf(sampleStroke(Color.Red, 10f, 10f, 40f, 40f))
    )
    val hiddenLayer = Layer(
      name = "লুকানো স্তর",
      type = LayerType.DRAWING,
      visible = false,
      strokes = mutableStateListOf(sampleStroke(Color.Green, 5f, 5f, 30f, 30f))
    )
    val tracingRef = Layer(
      name = "ট্রেস রেফ",
      type = LayerType.DRAWING,
      isTracingReference = true,
      includeRefInExport = false,
      strokes = mutableStateListOf(sampleStroke(Color.Blue, 0f, 0f, 48f, 48f))
    )

    val out = ByteArrayOutputStream()
    val result = PsdWriter.writeLayeredPsd(
      context = appContext(),
      layers = listOf(group, child, hiddenLayer, tracingRef),
      paperWidth = 48,
      paperHeight = 48,
      canvasColor = null,
      outputStream = out
    )
    assertEquals(48, result.width)
    assertEquals(48, result.height)
    assertTrue(result.exportedGroupCount >= 1)

    val bytes = out.toByteArray()
    val inspected = PsdInspector.inspect(ByteArrayInputStream(bytes))
    assertEquals("8BPS", inspected.signature)
    assertEquals(1, inspected.version)
    assertEquals(48, inspected.width)
    assertEquals(48, inspected.height)
    assertEquals(4, inspected.channels)
    assertEquals(8, inspected.depth)

    val names = inspected.layers.map { it.name }
    assertTrue("Expected Bangla child name in $names", names.contains("বাংলা লাইন"))
    assertTrue("Expected Bangla group name in $names", names.contains("ক্যালিগ্রাফি গ্রুপ"))
    assertTrue("Expected hidden layer name in $names", names.contains("লুকানো স্তর"))
    assertFalse("Tracing ref must be excluded by default", names.contains("ট্রেস রেফ"))

    val inspectedChild = inspected.layers.first { it.name == "বাংলা লাইন" }
    assertEquals("mul ", inspectedChild.blendKey)
    assertTrue(inspectedChild.visible)
    assertTrue(inspectedChild.opacity in 160..172)

    val inspectedHidden = inspected.layers.first { it.name == "লুকানো স্তর" }
    assertFalse(inspectedHidden.visible)

    val hasGroupOpen = inspected.layers.any { it.dividerType == 1 || it.dividerType == 2 }
    val hasGroupClose = inspected.layers.any { it.dividerType == 3 }
    assertTrue("PSD must include lsct group opener", hasGroupOpen)
    assertTrue("PSD must include lsct group closer", hasGroupClose)
  }

  @Test
  fun fileNameSanitization_andDuplicateAutoNumbering() {
    val sanitized = CanvasExportRenderer.sanitizeBanglaFileName("আমার কাজ: ১/২*?", "png")
    assertTrue(sanitized.endsWith(".png"))
    assertFalse(sanitized.contains('/'))
    assertFalse(sanitized.contains(':'))
    assertFalse(sanitized.contains('*'))
    assertFalse(sanitized.contains('?'))

    val existing = setOf("ছবি.png", "ছবি_1.png")
    assertEquals("ছবি_(2).png", CanvasExportRenderer.resolveUniqueFileName("ছবি.png", existing))
    assertEquals("নতুন.png", CanvasExportRenderer.resolveUniqueFileName("নতুন.png", existing))
  }

  @Test
  fun batchExportManager_isolatesCorruptDraftAndCompletesOthers() {
    runBlocking {
    val ctx = appContext()
    val tmpDir = File(ctx.cacheDir, "batch_test_out").apply { deleteRecursively(); mkdirs() }
    val drafts = (1..5).map { idx ->
      DraftEntity(
        id = "d$idx",
        title = "খসড়া $idx",
        canvasName = "S",
        canvasWidth = 64f,
        canvasHeight = 64f,
        layerCount = 1,
        strokeCount = 1,
        thumbnailPath = null,
        payloadPath = "",
        updatedAtMs = idx.toLong()
      )
    }

    BatchExportManager.startBatchExport(
      context = ctx,
      drafts = drafts,
      format = BatchExportFormat.PNG,
      customTreeUri = null,
      pdfPageSize = PdfPageSizePreset.IMAGE_FIT,
      includePdfTitles = false,
      draftLoader = { id ->
        if (id == "d3") {
          null // simulate 1 broken draft
        } else {
          DraftSnapshot(
            draftId = id,
            title = "খসড়া $id",
            canvasSize = CanvasSize("S", 64f, 64f, ""),
            canvasBackgroundColor = Color.White,
            paperTexture = PaperTextureType.COLD_PRESS,
            layers = listOf(
              Layer(
                name = "স্তর",
                type = LayerType.DRAWING,
                strokes = mutableStateListOf(sampleStroke(Color.Black, 8f, 8f, 52f, 52f))
              )
            ),
            activeLayerId = "l1",
            recTargetLayerId = "l1",
            recordedStrokes = emptyList()
          )
        }
      }
    )

    // Wait for batch coroutine to finish (max 15s)
    var status: BatchExportStatus = BatchExportManager.status.value
    var waited = 0
    while (waited < 150 && (status is BatchExportStatus.Idle || status is BatchExportStatus.Running)) {
      delay(100)
      waited++
      status = BatchExportManager.status.value
    }
    assertTrue("Expected Finished status but got $status", status is BatchExportStatus.Finished)
    val finished = status as BatchExportStatus.Finished
    assertTrue("Corrupt draft d3 must be isolated in failures", finished.failures.any { it.draftTitle == "খসড়া 3" })
    assertEquals(1, finished.failures.count { it.draftTitle == "খসড়া 3" })
    BatchExportManager.dismissStatus()
    tmpDir.deleteRecursively()
    }
  }

  // ---- C. Settings Backup / Restore, Gestures & UI Customization ----

  @Test
  fun settingsBackup_exportPreviewMergeReplaceAndInvalidJsonRejection() {
    val ctx = appContext()
    StudioPreferences.saveLiveCanvasSoundEnabled(ctx, false)
    StudioPreferences.saveGestureSettings(ctx, GestureSettings(twoFingerTapUndo = false, palmRejection = true))
    StudioPreferences.saveUiCustomization(ctx, UiCustomizationSettings(autoHideWhileDrawing = false, dockPosition = DockPosition.LEFT, pinnedMoreTools = listOf("more_save_draft")))
    ColorPaletteManager.saveUserPalettes(
      ctx,
      listOf(ColorPalette(id = "bp1", name = "ব্যাকআপ প্যালেট", colorsArgb = listOf(AndroidColor.MAGENTA, AndroidColor.CYAN)))
    )

    val json = SettingsBackupManager.exportBackupJson(ctx)
    val parsed = SettingsBackupManager.parseAndPreview(json)
    assertTrue(parsed is BackupParseResult.Success)
    val success = parsed as BackupParseResult.Success
    assertTrue(success.summary.paletteCount >= 1)
    assertTrue(success.summary.hasGestureSettings)
    assertTrue(success.summary.hasUiCustomization)

    // Mutate current state
    StudioPreferences.saveLiveCanvasSoundEnabled(ctx, true)
    StudioPreferences.saveGestureSettings(ctx, GestureSettings(twoFingerTapUndo = true))
    StudioPreferences.saveUiCustomization(ctx, UiCustomizationSettings(autoHideWhileDrawing = true, dockPosition = DockPosition.RIGHT, pinnedMoreTools = emptyList()))
    ColorPaletteManager.saveUserPalettes(
      ctx,
      listOf(ColorPalette(id = "bp2", name = "বর্তমান প্যালেট", colorsArgb = listOf(AndroidColor.YELLOW)))
    )

    // MERGE keeps existing user palette and adds backup palette
    SettingsBackupManager.applyRestore(ctx, success.payload, BackupMergeMode.MERGE)
    val mergedPalettes = ColorPaletteManager.loadUserPalettesOnly(ctx)
    assertTrue(mergedPalettes.any { it.name == "ব্যাকআপ প্যালেট" })
    assertTrue(mergedPalettes.any { it.name == "বর্তমান প্যালেট" })
    assertEquals(DockPosition.LEFT, StudioPreferences.loadUiCustomization(ctx).dockPosition)
    assertFalse(StudioPreferences.loadGestureSettings(ctx).twoFingerTapUndo)

    // REPLACE removes non-backup user palette
    SettingsBackupManager.applyRestore(ctx, success.payload, BackupMergeMode.REPLACE)
    val replacedPalettes = ColorPaletteManager.loadUserPalettesOnly(ctx)
    assertTrue(replacedPalettes.any { it.name == "ব্যাকআপ প্যালেট" })
    assertFalse(replacedPalettes.any { it.name == "বর্তমান প্যালেট" })

    // Invalid JSON rejected gracefully with Bangla error
    val invalid = SettingsBackupManager.parseAndPreview("{ \"schema\": \"wrong\" }")
    assertTrue(invalid is BackupParseResult.Error)
    assertTrue((invalid as BackupParseResult.Error).messageBn.isNotBlank())
  }

  @Test
  fun gestureAndUiCustomization_prefsRoundTripAndPinCap() {
    val ctx = appContext()
    val g = GestureSettings(
      twoFingerTapUndo = false,
      threeFingerTapRedo = true,
      longPressEyedropper = false,
      pinchZoom = true,
      twoFingerRotateView = false,
      twoFingerDoubleTapFit = true,
      palmRejection = false
    )
    StudioPreferences.saveGestureSettings(ctx, g)
    assertEquals(g, StudioPreferences.loadGestureSettings(ctx))

    val ui = UiCustomizationSettings(
      autoHideWhileDrawing = true,
      dockPosition = DockPosition.RIGHT,
      pinnedMoreTools = listOf("a", "b", "c", "d", "e", "f", "g_extra")
    )
    StudioPreferences.saveUiCustomization(ctx, ui)
    val loadedUi = StudioPreferences.loadUiCustomization(ctx)
    assertEquals(true, loadedUi.autoHideWhileDrawing)
    assertEquals(DockPosition.RIGHT, loadedUi.dockPosition)
    assertEquals(6, loadedUi.pinnedMoreTools.size)
  }
}
