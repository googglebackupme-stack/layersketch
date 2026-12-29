package com.example.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.data.StudioPreferences
import com.example.model.ActiveCanvasTool
import com.example.model.CustomBrushPreset
import com.example.model.GradientFillConfig
import com.example.model.PaperTextureType
import com.example.model.PencilGrade
import com.example.model.PencilPalette
import java.util.UUID

/**
 * Callback bundle so BrushLibraryDialog, CustomBrushEditorDialog, and ColorWheelDialog
 * live in their own compiled class without bloating SketchbookAppScreen past the 64KB JVM limit.
 */
interface BrushColorModalsCallbacks {
  fun onToggleFavorite(code: String)
  fun onSelectFillTool(tool: ActiveCanvasTool)
  fun onCreateCustomBrush()
  fun onEditCustomBrush(preset: CustomBrushPreset)
  fun onDuplicateCustomBrush(preset: CustomBrushPreset)
  fun onDeleteCustomBrush(preset: CustomBrushPreset)
  fun onExportCustomBrushes()
  fun onImportCustomBrushes()
  fun onSelectPencil(pencil: PencilGrade)
  fun onUpdateSize(size: Float)
  fun onUpdateOpacity(opacity: Float)
  fun onUpdatePencilPhysics(tuned: PencilGrade)
  fun onOpenColorWheelFromBrushLibrary()
  fun onDismissBrushLibrary()
  fun onSaveCustomBrush(saved: CustomBrushPreset)
  fun onDuplicateFromEditor(dup: CustomBrushPreset)
  fun onDeleteFromEditor(doomed: CustomBrushPreset)
  fun onDismissCustomBrushEditor()
  fun onSelectWheelColor(color: Color, stopSlot: Int?)
  fun onDismissColorWheel()
}

@Composable
fun MainBrushColorModalsHost(
  isBrushLibraryOpen: Boolean,
  isCustomBrushEditorOpen: Boolean,
  editingCustomBrush: CustomBrushPreset?,
  editingCustomBrushExists: Boolean,
  isColorWheelOpen: Boolean,
  gradientStopColorPickerSlot: Int?,
  gradientFillConfig: GradientFillConfig,
  activePencil: PencilGrade,
  brushSize: Float,
  brushOpacity: Float,
  brushColor: Color,
  isEraser: Boolean,
  paperTexture: PaperTextureType,
  favoriteBrushCodes: List<String>,
  recentBrushCodes: List<String>,
  customBrushes: List<CustomBrushPreset>,
  activeCanvasTool: ActiveCanvasTool,
  recentColors: List<Color>,
  callbacks: BrushColorModalsCallbacks
) {
  if (isBrushLibraryOpen) {
    BrushLibraryDialog(
      activePencil = activePencil,
      brushSize = brushSize,
      brushOpacity = brushOpacity * activePencil.baseOpacity,
      brushColor = brushColor,
      isEraser = isEraser,
      paperTexture = paperTexture,
      favoriteCodes = favoriteBrushCodes,
      recentCodes = recentBrushCodes,
      customBrushes = customBrushes,
      activeCanvasTool = activeCanvasTool,
      onToggleFavorite = callbacks::onToggleFavorite,
      onSelectFillTool = callbacks::onSelectFillTool,
      onCreateCustomBrush = callbacks::onCreateCustomBrush,
      onEditCustomBrush = callbacks::onEditCustomBrush,
      onDuplicateCustomBrush = callbacks::onDuplicateCustomBrush,
      onDeleteCustomBrush = callbacks::onDeleteCustomBrush,
      onExportCustomBrushes = callbacks::onExportCustomBrushes,
      onImportCustomBrushes = callbacks::onImportCustomBrushes,
      onSelectPencil = callbacks::onSelectPencil,
      onUpdateSize = callbacks::onUpdateSize,
      onUpdateOpacity = callbacks::onUpdateOpacity,
      onUpdatePencilPhysics = callbacks::onUpdatePencilPhysics,
      onColorWheelClick = callbacks::onOpenColorWheelFromBrushLibrary,
      onDismiss = callbacks::onDismissBrushLibrary
    )
  }

  if (isCustomBrushEditorOpen && editingCustomBrush != null) {
    CustomBrushEditorDialog(
      initialPreset = editingCustomBrush,
      isExistingPreset = editingCustomBrushExists,
      previewColor = brushColor,
      paperTexture = paperTexture,
      onSave = callbacks::onSaveCustomBrush,
      onDuplicate = callbacks::onDuplicateFromEditor,
      onDelete = callbacks::onDeleteFromEditor,
      onDismiss = callbacks::onDismissCustomBrushEditor
    )
  }

  if (isColorWheelOpen) {
    val stopSlot = gradientStopColorPickerSlot
    val initialPickerColor = when (stopSlot) {
      0 -> Color(gradientFillConfig.startColorArgb)
      1 -> Color(gradientFillConfig.middleColorArgb)
      2 -> Color(gradientFillConfig.endColorArgb)
      else -> brushColor
    }
    ColorWheelDialog(
      initialColor = initialPickerColor,
      recentColors = recentColors,
      onColorSelected = { selected -> callbacks.onSelectWheelColor(selected, stopSlot) },
      onDismiss = callbacks::onDismissColorWheel
    )
  }
}

/**
 * Callback bundle keeping MoreToolsBottomSheet bytecode outside SketchbookAppScreen.
 */
interface MoreToolsCallbacks {
  fun onSelectBlend()
  fun onAddShape()
  fun onAddTracingText()
  fun onToggleSelection()
  fun onOpenPaperTexture()
  fun onOpenGrid()
  fun onOpenSymmetry()
  fun onOpenCanvasSetup()
  fun onTogglePanMode()
  fun onFitCanvas()
  fun onToggleFlip()
  fun onAddPhoto()
  fun onTransformPhoto()
  fun onSaveDraftNow()
  fun onSavePng()
  fun onOpenDraftGallery()
  fun onOpenUndoHistory()
  fun onOpenCreatorStudio()
  fun onResetCanvas()
  fun onClearLayer()
  fun onDismiss()
  fun onSelectFillTool(tool: ActiveCanvasTool)
  fun onOpenFloodFillSettings()
  fun onOpenGradientSettings()
  fun onSelectGuideType(guideType: com.example.model.GuideType)
  fun onTogglePredictiveStroke(enabled: Boolean)
  fun onOpenCanvasCrop()
  fun onOpenCanvasResize()
  fun onOpenSketchScanner()
  fun onOpenExportMenu()
  fun onTogglePinTool(toolId: String)
  fun onOpenTakes() {}
}

@Composable
fun MainMoreToolsSheetHost(
  isOpen: Boolean,
  isPanMode: Boolean,
  isCanvasFlipped: Boolean,
  isSelectionActive: Boolean,
  isGridActive: Boolean,
  symmetryMode: com.example.model.SymmetryMode,
  isTracingTextActive: Boolean,
  hasActiveImageLayer: Boolean,
  activeCanvasTool: ActiveCanvasTool,
  activeGuideType: com.example.model.GuideType,
  predictiveStrokeEnabled: Boolean,
  pinnedToolIds: List<String>,
  callbacks: MoreToolsCallbacks
) {
  if (!isOpen) return
  MoreToolsBottomSheet(
    isPanMode = isPanMode,
    isCanvasFlipped = isCanvasFlipped,
    isSelectionActive = isSelectionActive,
    isGridActive = isGridActive,
    symmetryMode = symmetryMode,
    isTracingTextActive = isTracingTextActive,
    hasActiveImageLayer = hasActiveImageLayer,
    onSelectBlend = callbacks::onSelectBlend,
    onAddShape = callbacks::onAddShape,
    onAddTracingText = callbacks::onAddTracingText,
    onToggleSelection = callbacks::onToggleSelection,
    onOpenPaperTexture = callbacks::onOpenPaperTexture,
    onOpenGrid = callbacks::onOpenGrid,
    onOpenSymmetry = callbacks::onOpenSymmetry,
    onOpenCanvasSetup = callbacks::onOpenCanvasSetup,
    onTogglePanMode = callbacks::onTogglePanMode,
    onFitCanvas = callbacks::onFitCanvas,
    onToggleFlip = callbacks::onToggleFlip,
    onAddPhoto = callbacks::onAddPhoto,
    onTransformPhoto = callbacks::onTransformPhoto,
    onSaveDraftNow = callbacks::onSaveDraftNow,
    onSavePng = callbacks::onSavePng,
    onOpenDraftGallery = callbacks::onOpenDraftGallery,
    onOpenUndoHistory = callbacks::onOpenUndoHistory,
    onOpenCreatorStudio = callbacks::onOpenCreatorStudio,
    onResetCanvas = callbacks::onResetCanvas,
    onClearLayer = callbacks::onClearLayer,
    onDismiss = callbacks::onDismiss,
    activeCanvasTool = activeCanvasTool,
    activeGuideType = activeGuideType,
    predictiveStrokeEnabled = predictiveStrokeEnabled,
    onSelectFillTool = callbacks::onSelectFillTool,
    onOpenFloodFillSettings = callbacks::onOpenFloodFillSettings,
    onOpenGradientSettings = callbacks::onOpenGradientSettings,
    onSelectGuideType = callbacks::onSelectGuideType,
    onTogglePredictiveStroke = callbacks::onTogglePredictiveStroke,
    onOpenCanvasCrop = callbacks::onOpenCanvasCrop,
    onOpenCanvasResize = callbacks::onOpenCanvasResize,
    onOpenSketchScanner = callbacks::onOpenSketchScanner,
    onOpenExportMenu = callbacks::onOpenExportMenu,
    pinnedToolIds = pinnedToolIds,
    onTogglePinTool = callbacks::onTogglePinTool,
    onOpenTakes = callbacks::onOpenTakes
  )
}
