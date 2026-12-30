package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.DraftRepository
import com.example.data.DraftSnapshot
import com.example.data.StudioPreferences
import com.example.data.TakeRepository
import com.example.export.BatteryOptimizationHelper
import com.example.export.ExportJobManager
import com.example.export.ExportUiState
import com.example.export.ImmutableExportSnapshot
import com.example.model.ActiveExportTakeContext
import com.example.model.AppendSessionState
import com.example.model.RecordingTakeMeta
import com.example.model.RecordingTakePayload
import com.example.ui.AppendRecordingBanner
import com.example.ui.BatteryOptimizationCard
import com.example.ui.DraftGalleryDialog
import com.example.ui.GlobalExportProgressBar
import com.example.ui.TakesModalsHost
import kotlinx.coroutines.delay
import com.example.model.CanvasPresets
import com.example.model.CanvasSize
import com.example.model.CanvasStateSnapshot
import com.example.model.DockPosition
import com.example.model.GestureSettings
import com.example.model.Layer
import com.example.model.LayerAdjustmentParams
import com.example.model.LayerType
import com.example.model.PencilPalette
import com.example.model.PencilStroke
import com.example.model.ScanImportRole
import com.example.model.StrokePoint
import com.example.model.TimelineLayerEvent
import com.example.model.TimelineLayerEventType
import com.example.model.UiCustomizationSettings
import com.example.model.UndoActionItem
import com.example.ui.ColorPaletteManager
import com.example.ui.ExtractableImageSource
import com.example.ui.Phase3ModalsHost
import androidx.compose.ui.graphics.asAndroidBitmap
import com.example.ui.AddShapeDialog
import com.example.ui.CanvasCropDialog
import com.example.ui.CanvasCropResizeEngine
import com.example.ui.CanvasResizeSheet
import com.example.ui.LayerAdjustmentSheet
import com.example.ui.LayerGroupOps
import com.example.ui.SketchScanDialog
import com.example.ui.AddTextDialog
import com.example.ui.BrushLibraryDialog
import com.example.ui.CanvasSizeDialog
import com.example.ui.ColorWheelDialog
import com.example.ui.GalleryExporter
import com.example.ui.ImageTransformDialog
import com.example.ui.RecordingOverlay
import com.example.ui.SketchbookCanvas
import com.example.ui.SketchbookLayerPanel
import com.example.ui.SketchbookTopBar
import com.example.ui.StudioToolDock
import com.example.data.ExportedVideoItem
import com.example.ui.AkibukiBottomNav
import com.example.ui.AppDestination
import com.example.ui.HomeScreen
import com.example.ui.SettingsSheet
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.alpha
import com.example.model.ActiveCanvasTool
import com.example.model.BrushParamSnapshot
import com.example.model.CustomBrushPreset
import com.example.model.FavoriteGradientPreset
import com.example.model.FloodFillConfig
import com.example.model.GradientFillConfig
import com.example.model.GuideType
import com.example.model.PrecisionGuideState
import com.example.ui.BrushImportResult
import com.example.ui.ColorQuickSheet
import com.example.ui.CreatorExportRequest
import com.example.ui.CreatorStudioScreen
import com.example.ui.CustomBrushEditorDialog
import com.example.ui.CustomBrushManager
import com.example.ui.EraserQuickSheet
import com.example.ui.FillToolEngine
import com.example.ui.FloodFillSettingsSheet
import com.example.ui.GradientFillSettingsSheet
import com.example.ui.MoreToolsBottomSheet
import com.example.ui.SizeQuickSheet
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.launch
import java.util.UUID

class MainActivity : ComponentActivity() {

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    setContent {
      MyApplicationTheme {
        com.example.ui.AkibukiLaunchHost {
          SketchbookAppScreen()
        }
      }
    }
  }

  override fun onDestroy() {
    super.onDestroy()
    // Preserve temp/recovery files while background VideoExportService is running
    if (!ExportJobManager.isRunning) {
      try {
        cacheDir.listFiles()?.forEach { it.deleteRecursively() }
      } catch (e: Exception) {
        e.printStackTrace()
      }
    }
  }
}

@Composable
fun SketchbookAppScreen() {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  // Canvas Dimensions State (Default: Reels / Mobile 9:16 Full-Screen)
  var currentCanvasSize by remember { mutableStateOf(CanvasPresets.STORY_HD) }
  var canvasBackgroundColor by remember { mutableStateOf(Color.White) }
  var canvasBackgroundImage by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
  var isCanvasSizeDialogOpen by remember { mutableStateOf(false) }

  // Layers Stack
  val layers = remember { mutableStateListOf<Layer>() }
  var activeLayerId by remember { mutableStateOf("") }
  var recTargetLayerId by remember { mutableStateOf("") }
  val activeLayer = layers.find { it.id == activeLayerId }

  // Board Class (Classroom Teaching Mode) state
  var boardConfig by remember { mutableStateOf<com.example.model.BoardLessonConfig?>(null) }
  var showBoardTemplatePicker by remember { mutableStateOf(false) }
  var showBoardPageManager by remember { mutableStateOf(false) }
  var showBoardVoiceStudio by remember { mutableStateOf(false) }
  var showBoardTitleEditor by remember { mutableStateOf(false) }

  // Tool & Pencil State (15 Sharp Pencils: 4H to 9B, Inking Pen, Chisel Marker, Eraser)
  var activePencil by remember { mutableStateOf(PencilPalette.getGrade("2B")) }
  var brushColor by remember { mutableStateOf(Color(0xFF1B222C)) }
  val recentColors = remember {
    mutableStateListOf<Color>().apply {
      addAll(StudioPreferences.loadRecentColors(context).map { Color(it) })
    }
  }
  val recordRecentColor: (Color) -> Unit = { color ->
    val argb = color.toArgb()
    recentColors.removeAll { it.toArgb() == argb }
    recentColors.add(0, color)
    while (recentColors.size > 10) {
      recentColors.removeAt(recentColors.lastIndex)
    }
    StudioPreferences.saveRecentColors(context, recentColors.map { it.toArgb() })
  }
  var brushSize by remember { mutableFloatStateOf(4.0f) }
  var brushOpacity by remember { mutableFloatStateOf(1.0f) }
  var isEraser by remember { mutableStateOf(false) }

  // Phase 1 State: Fill tools, Precision Guides, Predictive Stroke, Favorites/Recent & Custom Brushes
  var activeCanvasTool by remember { mutableStateOf(ActiveCanvasTool.BRUSH) }
  var floodFillConfig by remember { mutableStateOf(FloodFillConfig()) }
  var gradientFillConfig by remember { mutableStateOf(GradientFillConfig()) }
  var favoriteGradients by remember { mutableStateOf(CustomBrushManager.loadFavoriteGradients(context)) }
  var isFloodFillSheetOpen by remember { mutableStateOf(false) }
  var isGradientSheetOpen by remember { mutableStateOf(false) }
  var gradientStopColorPickerSlot by remember { mutableStateOf<Int?>(null) }
  var isFillingProgress by remember { mutableStateOf(false) }

  var guideState by remember { mutableStateOf(PrecisionGuideState()) }
  var predictiveStrokeEnabled by remember { mutableStateOf(StudioPreferences.loadPredictiveStrokeEnabled(context)) }

  var favoriteBrushCodes by remember { mutableStateOf(CustomBrushManager.loadFavoriteCodes(context)) }
  var recentBrushCodes by remember { mutableStateOf(CustomBrushManager.loadRecentCodes(context)) }
  var customBrushes by remember { mutableStateOf(CustomBrushManager.loadCustomBrushes(context)) }
  var editingCustomBrush by remember { mutableStateOf<CustomBrushPreset?>(null) }
  var editingCustomBrushExists by remember { mutableStateOf(false) }
  var isCustomBrushEditorOpen by remember { mutableStateOf(false) }

  val activeBrushSnapshot = customBrushes.firstOrNull { it.id == activePencil.code }?.params
    ?: BrushParamSnapshot.fromGrade(activePencil)

  // System document pickers for validated Custom Brush JSON Export/Import (zero broad permissions)
  val exportBrushesLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/json")
  ) { uri ->
    if (uri != null) {
      try {
        val json = CustomBrushManager.exportBrushesToJson(customBrushes)
        context.contentResolver.openOutputStream(uri)?.use { out ->
          out.write(json.toByteArray(Charsets.UTF_8))
        }
        Toast.makeText(context, "ব্রাশ ব্যাকআপ JSON সেভ হয়েছে", Toast.LENGTH_SHORT).show()
      } catch (_: Exception) {
        Toast.makeText(context, "ফাইল সেভ করা যায়নি। আবার চেষ্টা করুন।", Toast.LENGTH_SHORT).show()
      }
    }
  }
  val importBrushesLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) {
      try {
        val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        when (val result = CustomBrushManager.importBrushesFromJson(raw)) {
          is BrushImportResult.Success -> {
            val merged = customBrushes + result.brushes
            customBrushes = merged
            CustomBrushManager.saveCustomBrushes(context, merged)
            Toast.makeText(
              context,
              "${com.example.ui.toBanglaDigits(result.brushes.size)}টি ব্রাশ সফলভাবে যোগ হয়েছে",
              Toast.LENGTH_SHORT
            ).show()
          }
          is BrushImportResult.Error -> {
            Toast.makeText(context, result.messageBn, Toast.LENGTH_LONG).show()
          }
        }
      } catch (_: Exception) {
        Toast.makeText(context, "ফাইলটি পড়া যায়নি। সঠিক JSON ব্রাশ ফাইল দিন।", Toast.LENGTH_LONG).show()
      }
    }
  }

  // Pan / Move Canvas Mode
  var isPanMode by remember { mutableStateOf(false) }

  // Hand Touch Image Resize/Move Mode
  var isImageEditMode by remember { mutableStateOf(false) }

  // Canvas Viewport State (Auto-fitted dynamically to available mobile screen)
  var viewportSize by remember { mutableStateOf(IntSize.Zero) }
  var hasAppliedInitialFit by remember { mutableStateOf(false) }
  var zoomScale by remember { mutableFloatStateOf(0.55f) }
  var panOffset by remember { mutableStateOf(Offset.Zero) }
  var canvasRotation by remember { mutableFloatStateOf(0f) }
  var isCanvasFlipped by remember { mutableStateOf(false) }
  var selectionMode by remember { mutableStateOf(com.example.ui.SelectionMode.OFF) }
  var soloMode by remember { mutableStateOf(false) }

  val fitCanvasToViewport: (CanvasSize) -> Unit = { targetCanvas ->
    if (viewportSize.width > 0 && viewportSize.height > 0) {
      val marginFactor = 0.96f
      val scaleX = (viewportSize.width * marginFactor) / targetCanvas.width
      val scaleY = (viewportSize.height * marginFactor) / targetCanvas.height
      val fitZoom = minOf(scaleX, scaleY).coerceIn(0.15f, 3.0f)
      val offsetX = (viewportSize.width - targetCanvas.width * fitZoom) / 2f
      val offsetY = (viewportSize.height - targetCanvas.height * fitZoom) / 2f
      zoomScale = fitZoom
      panOffset = Offset(offsetX, offsetY)
      canvasRotation = 0f
    }
  }

  // Modals & Panels State
  var isLayerPanelOpen by remember { mutableStateOf(false) }
  var isBrushLibraryOpen by remember { mutableStateOf(false) }
  var isColorWheelOpen by remember { mutableStateOf(false) }
  var isColorQuickSheetOpen by remember { mutableStateOf(false) }
  var isSizeQuickSheetOpen by remember { mutableStateOf(false) }
  var isEraserQuickSheetOpen by remember { mutableStateOf(false) }
  var isToolsMenuOpen by remember { mutableStateOf(false) }
  var isImageTransformDialogOpen by remember { mutableStateOf(false) }
  var isAddTextDialogOpen by remember { mutableStateOf(false) }
  var isAddShapeDialogOpen by remember { mutableStateOf(false) }
  var isActivelyDrawing by remember { mutableStateOf(false) }
  // Phase 3: Color palettes, gestures, UI customization & file export modals
  var colorPalettes by remember { mutableStateOf(ColorPaletteManager.loadPalettes(context)) }
  var gestureSettings by remember { mutableStateOf(StudioPreferences.loadGestureSettings(context)) }
  var uiCustomization by remember { mutableStateOf(StudioPreferences.loadUiCustomization(context)) }
  var isExportMenuOpen by remember { mutableStateOf(false) }
  var exportMenuDraftTarget by remember { mutableStateOf<com.example.data.DraftEntity?>(null) }
  var isAlbumPdfOpen by remember { mutableStateOf(false) }
  val chromeAlpha by animateFloatAsState(
    targetValue = when {
      uiCustomization.autoHideWhileDrawing && isActivelyDrawing -> 0f
      isActivelyDrawing -> 0.18f
      else -> 1f
    },
    animationSpec = tween(durationMillis = 160),
    label = "drawing_chrome_alpha"
  )

  // Smart Symmetry Mirror & Streamline Stroke Stabilizer State
  var symmetryMode by remember { mutableStateOf(com.example.model.SymmetryMode.OFF) }
  var stabilizerStrength by remember { mutableStateOf(com.example.model.StabilizerStrength.SMOOTH) }
  var isSymmetryStabilizerDialogOpen by remember { mutableStateOf(false) }

  // Artist Proportion Grid 3x3 / 4x4 & Guide Overlay State
  var artistGridConfig by remember { mutableStateOf(com.example.model.ArtistGridConfig()) }
  var isArtistGridDialogOpen by remember { mutableStateOf(false) }

  // Textured Canvas Paper State (Cold-press Watercolour, Toned, Deckle, Grid & Formats/Frames)
  var paperTexture by remember { mutableStateOf(com.example.model.PaperTextureType.COLD_PRESS) }
  var paperFormat by remember { mutableStateOf(com.example.model.PaperFormatPreset.REELS_9_16) }
  var paperFrameStyle by remember { mutableStateOf(com.example.model.PaperFrameStyle.NONE) }
  var isPaperTextureDialogOpen by remember { mutableStateOf(false) }

  // Live stroke-synced ASMR sound while drawing on the canvas (persisted across launches)
  var isLiveCanvasSoundEnabled by remember {
    mutableStateOf(StudioPreferences.loadLiveCanvasSoundEnabled(context))
  }

  // Eyedropper color sampling mode
  var isEyedropperMode by remember { mutableStateOf(false) }

  // Local offline Auto-Save & Draft Gallery (Room + file-backed JSON/thumbnails)
  val draftRepository = remember { DraftRepository(context) }
  val savedDrafts by draftRepository.allDrafts.collectAsStateWithLifecycle(initialValue = emptyList())
  var currentDraftId by remember {
    mutableStateOf(StudioPreferences.loadLastDraftId(context) ?: UUID.randomUUID().toString())
  }
  var currentDraftTitle by remember { mutableStateOf("Sketch Draft") }
  var isDraftGalleryOpen by remember { mutableStateOf(false) }
  var lastAutoSaveLabel by remember { mutableStateOf("") }
  var hasAutoSaved by remember { mutableStateOf(false) }
  var hasCheckedInitialDraft by remember { mutableStateOf(false) }

  // Live Layer Recording State (records ONLY the target layer while drawing)
  var isLiveRecording by remember { mutableStateOf(false) }
  var recordingElapsedSeconds by remember { mutableIntStateOf(0) }
  var lastDrawActivityMs by remember { mutableLongStateOf(0L) }
  val recordedStrokesForTarget = remember { mutableStateListOf<PencilStroke>() }
  // Phase 2: timestamped layer/group/adjustment/scan/paste events for faithful video replay & export
  val timelineEvents = remember { mutableStateListOf<TimelineLayerEvent>() }
  var adjustmentTargetLayerId by remember { mutableStateOf<String?>(null) }
  var showCanvasCropDialog by remember { mutableStateOf(false) }
  var showCanvasResizeSheet by remember { mutableStateOf(false) }
  var showSketchScanDialog by remember { mutableStateOf(false) }
  var isApplyingCanvasOp by remember { mutableStateOf(false) }

  // Safety & Warning Modals (to prevent accidental recording stop or canvas reset)
  var showRecordStopConfirmDialog by remember { mutableStateOf(false) }
  var showCanvasResetConfirmDialog by remember { mutableStateOf(false) }
  var showClearLayerConfirmDialog by remember { mutableStateOf(false) }
  var showUndoHistoryDialog by remember { mutableStateOf(false) }
  var savedContentFingerprint by remember { mutableIntStateOf(0) }
  var pendingLeaveReason by remember { mutableStateOf<com.example.ui.CanvasLeaveReason?>(null) }
  var pendingLeaveAction by remember { mutableStateOf<com.example.ui.PendingLeaveAction?>(null) }
  var creatorOpenedFromDraw by remember { mutableStateOf(false) }

  // Top-level navigation preserving ALL drawing, recording & creator state
  var currentDestination by remember { mutableStateOf(AppDestination.HOME) }
  var isSettingsSheetOpen by remember { mutableStateOf(false) }
  var isDraftRenameDialogOpen by remember { mutableStateOf(false) }
  var draftRenameInput by remember { mutableStateOf("") }
  val exportedVideos = remember {
    mutableStateListOf<ExportedVideoItem>().apply {
      addAll(StudioPreferences.loadExportedVideos(context))
    }
  }
  val refreshExportedVideos: () -> Unit = {
    exportedVideos.clear()
    exportedVideos.addAll(StudioPreferences.loadExportedVideos(context))
  }
  val shareVideoUri: (Uri?, String) -> Unit = { videoUri, label ->
    if (videoUri != null) {
      val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, videoUri)
        putExtra(Intent.EXTRA_SUBJECT, label)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      try {
        context.startActivity(Intent.createChooser(shareIntent, "ভিডিও শেয়ার করুন"))
      } catch (_: Exception) {
        Toast.makeText(context, "ভিডিও শেয়ার করার অ্যাপ পাওয়া যায়নি", Toast.LENGTH_SHORT).show()
      }
    } else {
      Toast.makeText(context, "শেয়ার করার আগে ভিডিও এক্সপোর্ট করুন", Toast.LENGTH_LONG).show()
    }
  }

  // Background Foreground-Service video export state shared across ALL screens
  val exportUiState by ExportJobManager.state.collectAsStateWithLifecycle()
  val exportedVideosVersion by ExportJobManager.exportedVideosVersion.collectAsStateWithLifecycle()
  val takesVersion by ExportJobManager.takesVersion.collectAsStateWithLifecycle()
  var lastExportedVideoUriFallback by remember { mutableStateOf<Uri?>(null) }

  // Battery-optimization exemption card state (shown once before/at first background export)
  var isBatteryExempt by remember {
    mutableStateOf(BatteryOptimizationHelper.isIgnoringBatteryOptimizations(context))
  }
  var isBatteryOptCardDismissed by remember {
    mutableStateOf(StudioPreferences.loadBatteryOptCardDismissed(context))
  }
  val showBatteryOptCard = !isBatteryExempt && !isBatteryOptCardDismissed
  val onAllowBatteryOpt: () -> Unit = {
    BatteryOptimizationHelper.openExemptionRequest(context)
  }
  val onDismissBatteryOpt: () -> Unit = {
    isBatteryOptCardDismissed = true
    StudioPreferences.saveBatteryOptCardDismissed(context, true)
  }

  // Recording history ("টেক" / Takes) state
  val takeRepository = remember { TakeRepository(context) }
  val draftTakes = remember { mutableStateListOf<RecordingTakeMeta>() }
  var isTakesSheetOpen by remember { mutableStateOf(false) }
  var appendSession by remember { mutableStateOf<AppendSessionState?>(null) }
  var pendingAppendSafetyTarget by remember { mutableStateOf<RecordingTakePayload?>(null) }
  var pendingAppendGapTarget by remember { mutableStateOf<RecordingTakePayload?>(null) }
  var activeExportTakeContext by remember { mutableStateOf<ActiveExportTakeContext?>(null) }

  val refreshDraftTakes: (Boolean) -> Unit = { allowLegacyFallback ->
    val targetDraftId = currentDraftId
    val fallbackSnap = if (allowLegacyFallback && recordedStrokesForTarget.isNotEmpty() && layers.isNotEmpty()) {
      DraftSnapshot(
        draftId = targetDraftId,
        title = currentDraftTitle,
        canvasSize = currentCanvasSize,
        canvasBackgroundColor = canvasBackgroundColor,
        paperTexture = paperTexture,
        layers = layers.toList(),
        activeLayerId = activeLayerId,
        recTargetLayerId = recTargetLayerId,
        recordedStrokes = recordedStrokesForTarget.toList(),
        timelineEvents = timelineEvents.toList()
      )
    } else null
    coroutineScope.launch {
      val list = takeRepository.listTakes(targetDraftId, fallbackSnap)
      if (targetDraftId == currentDraftId) {
        draftTakes.clear()
        draftTakes.addAll(list)
      }
    }
  }

  LaunchedEffect(exportedVideosVersion) {
    refreshExportedVideos()
  }

  LaunchedEffect(currentDraftId, takesVersion) {
    refreshDraftTakes(true)
  }

  LaunchedEffect(exportUiState) {
    val successState = exportUiState as? ExportUiState.Success
    if (successState != null) {
      lastExportedVideoUriFallback = successState.videoUri
    }
  }

  // Automatic honest recovery if a previous export was killed mid-flight (cancelled/completed never resurrect)
  LaunchedEffect(Unit) {
    try {
      val info = ExportJobManager.checkInterruptedExport(context)
      if (info != null) {
        val snap = info.snapshot
        if (snap != null) {
          val outcome = ExportJobManager.startExportWithOutcome(context, snap, isAutoRecovered = true)
          if (outcome == com.example.export.StartExportOutcome.STARTED_SERVICE) {
            Toast.makeText(context, "আগের এক্সপোর্ট আবার শুরু হয়েছে", Toast.LENGTH_SHORT).show()
          }
        } else {
          ExportJobManager.clearInterruptedMarker(context)
          Toast.makeText(context, "আগের অসম্পূর্ণ এক্সপোর্ট পুনরুদ্ধার করা যায়নি", Toast.LENGTH_SHORT).show()
        }
      }
    } catch (t: Throwable) {
      android.util.Log.e("MainActivity", "Interrupted export auto-recovery failed", t)
    }
  }

  val notificationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { _ ->
    // Export already proceeds gracefully whether notification permission is granted or denied
  }

  val isExportingVideo = exportUiState is ExportUiState.Running
  val exportVideoProgress = (exportUiState as? ExportUiState.Running)?.progress ?: 0f
  val exportVideoStatus = (exportUiState as? ExportUiState.Running)?.statusText ?: ""
  val lastExportedVideoUri = (exportUiState as? ExportUiState.Success)?.videoUri
    ?: lastExportedVideoUriFallback

  val startCreatorExport: (CreatorExportRequest) -> Unit = { req ->
    executeCreatorExport(
      context = context,
      req = req,
      boundTake = activeExportTakeContext,
      currentDraftId = currentDraftId,
      currentDraftTitle = currentDraftTitle,
      timelineEvents = timelineEvents,
      boardConfig = boardConfig,
      activeLayerStrokes = activeLayer?.strokes?.toList(),
      requestNotificationPermission = {
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    )
  }

  val cancelCreatorExport: () -> Unit = {
    ExportJobManager.cancelExport(context)
  }

  // Stroke Undo / Redo History & Invalidation Counter
  var canvasRevision by remember { mutableLongStateOf(0L) }
  val undoStack = remember { mutableStateListOf<UndoActionItem>() }
  val redoStack = remember { mutableStateListOf<UndoActionItem>() }

  // Wipe history on disposal/exit (keep cache intact while VideoExportService runs)
  DisposableEffect(Unit) {
    onDispose {
      undoStack.clear()
      redoStack.clear()
      recordedStrokesForTarget.clear()
      if (!ExportJobManager.isRunning) {
        try {
          context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        } catch (_: Exception) {}
      }
    }
  }

  val captureFullSnapshot: () -> CanvasStateSnapshot = {
    CanvasStateSnapshot(
      layers = LayerGroupOps.deepCopyLayers(layers.toList()),
      activeLayerId = activeLayerId,
      recordedStrokes = recordedStrokesForTarget.toList(),
      timelineEvents = timelineEvents.toList(),
      canvasSize = currentCanvasSize.copy(),
      guideState = guideState.copy()
    )
  }

  val restoreFullSnapshot: (CanvasStateSnapshot) -> Unit = { snap ->
    val sizeChanged = snap.canvasSize.width != currentCanvasSize.width || snap.canvasSize.height != currentCanvasSize.height
    layers.clear()
    layers.addAll(LayerGroupOps.deepCopyLayers(snap.layers))
    activeLayerId = snap.activeLayerId.takeIf { id -> layers.any { it.id == id } } ?: layers.firstOrNull()?.id.orEmpty()
    recordedStrokesForTarget.clear()
    recordedStrokesForTarget.addAll(snap.recordedStrokes)
    timelineEvents.clear()
    timelineEvents.addAll(snap.timelineEvents)
    currentCanvasSize = snap.canvasSize.copy()
    guideState = snap.guideState.copy()
    canvasBackgroundImage = layers.find { it.type == LayerType.BACKGROUND }?.backgroundImageBitmap
    canvasRevision++
    if (sizeChanged) {
      fitCanvasToViewport(currentCanvasSize)
    }
  }

  val pushFullSnapshotUndo: (CanvasStateSnapshot, CanvasStateSnapshot, String) -> Unit = { before, after, labelBn ->
    undoStack.add(
      UndoActionItem(
        layerId = activeLayerId,
        snapshotBefore = before,
        snapshotAfter = after,
        actionLabelBn = labelBn
      )
    )
    redoStack.clear()
  }

  // Append-mode timestamping & Take save helpers (strictly monotonic timestamps after take end)
  val stampStrokeForActiveRecording: (Layer, PencilStroke) -> PencilStroke = { targetL, rawStroke ->
    val session = appendSession
    val isVisEraser = activeCanvasTool == ActiveCanvasTool.VISIBLE_ERASER
    val baseStamped = if (isVisEraser && !rawStroke.isVisibleEraser) {
      rawStroke.copy(
        isEraser = true,
        isVisibleEraser = true,
        eraserStyle = boardConfig?.template?.name ?: "NONE"
      )
    } else {
      rawStroke
    }
    if (isLiveRecording && targetL.id == recTargetLayerId && session != null) {
      val nowWall = System.currentTimeMillis()
      val (pauseMs, consumedSession) = session.consumeInitialPauseMs()
      val startTs = consumedSession.nextTimestampMs(nowWall)
      val firstPtTs = baseStamped.points.firstOrNull()?.timestampMs ?: 0L
      val remappedPts = baseStamped.points.mapIndexed { idx, pt ->
        val rel = if (firstPtTs > 0L && pt.timestampMs >= firstPtTs) (pt.timestampMs - firstPtTs) else idx * 12L
        pt.copy(timestampMs = startTs + rel)
      }
      val endTs = maxOf(startTs, remappedPts.lastOrNull()?.timestampMs ?: startTs)
      appendSession = consumedSession.copy(
        lastTakeTimestampMs = endTs,
        sessionStartWallMs = nowWall,
        pendingGapMs = 0L
      )
      baseStamped.copy(
        startTimeMs = startTs,
        points = remappedPts,
        deliberatePauseBeforeMs = pauseMs
      )
    } else {
      baseStamped
    }
  }

  val nextTimelineEventTs: () -> Long = {
    val session = appendSession
    if (isLiveRecording && session != null) {
      val nowWall = System.currentTimeMillis()
      val ts = session.nextTimestampMs(nowWall)
      appendSession = session.copy(
        lastTakeTimestampMs = ts,
        sessionStartWallMs = nowWall,
        pendingGapMs = 0L
      )
      ts
    } else {
      System.currentTimeMillis()
    }
  }

  val saveNewTakeFromCurrentRecording: ((RecordingTakeMeta?) -> Unit) -> Unit = { onSaved ->
    val strokesSnap = recordedStrokesForTarget.toList()
    if (strokesSnap.isEmpty()) {
      onSaved(null)
    } else {
      val draftIdSnap = currentDraftId
      val sizeSnap = currentCanvasSize.copy()
      val bgColorSnap = canvasBackgroundColor
      val texSnap = paperTexture
      val layersSnap = LayerGroupOps.deepCopyLayers(layers.toList())
      val activeIdSnap = activeLayerId
      val recIdSnap = recTargetLayerId
      val eventsSnap = timelineEvents.toList()
      val durOverride = (recordingElapsedSeconds * 1000L).takeIf { it > 0L }
      coroutineScope.launch {
        val saved = takeRepository.createTakeFromRecording(
          draftId = draftIdSnap,
          canvasSize = sizeSnap,
          canvasBackgroundColor = bgColorSnap,
          paperTexture = texSnap,
          layers = layersSnap,
          activeLayerId = activeIdSnap,
          recTargetLayerId = recIdSnap,
          recordedStrokes = strokesSnap,
          timelineEvents = eventsSnap,
          durationMsOverride = durOverride,
          boardConfig = boardConfig?.let { bc ->
            val currentStrokes = layersSnap.find { it.id == activeIdSnap }?.strokes ?: emptyList()
            val ensured = bc.ensureAtLeastOnePage(currentStrokes)
            val pages = ensured.pages.toMutableList()
            pages[ensured.safeActivePageIndex] = pages[ensured.safeActivePageIndex].copy(strokes = currentStrokes.toList())
            ensured.copy(pages = pages)
          }
        )
        if (draftIdSnap == currentDraftId) {
          refreshDraftTakes(false)
        }
        onSaved(saved)
      }
    }
  }

  val startAppendSession: (RecordingTakePayload, Long) -> Unit = { payload, gapMs ->
    val copiedLayers = LayerGroupOps.deepCopyLayers(payload.layersSnapshot)
    currentCanvasSize = payload.canvasSize.copy()
    canvasBackgroundColor = payload.canvasBackgroundColor
    paperTexture = payload.paperTexture
    layers.clear()
    layers.addAll(copiedLayers)
    canvasBackgroundImage = layers.find { it.type == LayerType.BACKGROUND }?.backgroundImageBitmap
    val chosenRecId = payload.recTargetLayerId.takeIf { id ->
      layers.any { it.id == id && it.type == LayerType.DRAWING }
    } ?: layers.firstOrNull { it.type == LayerType.DRAWING }?.id ?: layers.firstOrNull()?.id.orEmpty()
    recTargetLayerId = chosenRecId
    layers.forEach { it.isRecTarget = (it.id == chosenRecId) }
    activeLayerId = payload.activeLayerId.takeIf { id ->
      layers.any { it.id == id && it.type == LayerType.DRAWING }
    } ?: chosenRecId
    recordedStrokesForTarget.clear()
    recordedStrokesForTarget.addAll(payload.recordedStrokes.map { it.copy(points = it.points.toList()) })
    timelineEvents.clear()
    timelineEvents.addAll(payload.timelineEvents)
    boardConfig = payload.boardConfig
    undoStack.clear()
    redoStack.clear()
    canvasRevision++
    fitCanvasToViewport(currentCanvasSize)
    val baseSnap = captureFullSnapshot()
    val lastTs = TakeRepository.computeLastTimestampMs(payload.recordedStrokes, payload.timelineEvents)
    appendSession = AppendSessionState(
      takeId = payload.meta.id,
      takeName = payload.meta.name,
      baseStrokeIds = payload.recordedStrokes.map { it.id }.toSet(),
      baseTimelineEventIds = payload.timelineEvents.map { it.id }.toSet(),
      baseUndoDepth = undoStack.size,
      lastTakeTimestampMs = lastTs,
      sessionStartWallMs = System.currentTimeMillis(),
      pendingGapMs = gapMs,
      hasAddedFirstStroke = false,
      baseCanvasSnapshot = baseSnap
    )
    isLiveRecording = true
    recordingElapsedSeconds = 0
    isTakesSheetOpen = false
    pendingAppendSafetyTarget = null
    pendingAppendGapTarget = null
    currentDestination = AppDestination.DRAW
    Toast.makeText(context, "${payload.meta.name}-এ নতুন আঁকা যোগ শুরু হয়েছে", Toast.LENGTH_SHORT).show()
  }

  val finishAppendSession: () -> Unit = {
    val session = appendSession
    if (session != null) {
      val draftIdSnap = currentDraftId
      val sizeSnap = currentCanvasSize.copy()
      val bgColorSnap = canvasBackgroundColor
      val texSnap = paperTexture
      val layersSnap = LayerGroupOps.deepCopyLayers(layers.toList())
      val activeIdSnap = activeLayerId
      val recIdSnap = recTargetLayerId
      val strokesSnap = recordedStrokesForTarget.toList()
      val eventsSnap = timelineEvents.toList()
      appendSession = null
      isLiveRecording = false
      recordingElapsedSeconds = 0
      coroutineScope.launch {
        takeRepository.updateTakeAfterAppend(
          draftId = draftIdSnap,
          takeId = session.takeId,
          canvasSize = sizeSnap,
          canvasBackgroundColor = bgColorSnap,
          paperTexture = texSnap,
          layers = layersSnap,
          activeLayerId = activeIdSnap,
          recTargetLayerId = recIdSnap,
          recordedStrokes = strokesSnap,
          timelineEvents = eventsSnap,
          boardConfig = boardConfig?.let { bc ->
            val currentStrokes = layersSnap.find { it.id == activeIdSnap }?.strokes ?: emptyList()
            val ensured = bc.ensureAtLeastOnePage(currentStrokes)
            val pages = ensured.pages.toMutableList()
            pages[ensured.safeActivePageIndex] = pages[ensured.safeActivePageIndex].copy(strokes = currentStrokes.toList())
            ensured.copy(pages = pages)
          }
        )
        refreshDraftTakes(false)
        Toast.makeText(context, "${session.takeName} আপডেট হয়েছে", Toast.LENGTH_SHORT).show()
      }
    }
  }

  val cancelAppendSession: () -> Unit = {
    val session = appendSession
    if (session != null) {
      restoreFullSnapshot(session.baseCanvasSnapshot)
      while (undoStack.size > session.baseUndoDepth) {
        undoStack.removeLast()
      }
      redoStack.clear()
      appendSession = null
      isLiveRecording = false
      recordingElapsedSeconds = 0
      Toast.makeText(context, "যোগ করা নতুন অংশ বাতিল হয়েছে", Toast.LENGTH_SHORT).show()
    }
  }

  // Common Undo Handler (আগের সমস্ত হিস্টোরি স্ট্রোক এক এক করে সম্পূর্ণ মুছে ফেলার নিখুঁত সিস্টেম)
  val performUndo: () -> Unit = {
    executeUndo(
      context = context,
      activeAppend = appendSession,
      undoStack = undoStack,
      redoStack = redoStack,
      layers = layers,
      activeLayer = activeLayer,
      isLiveRecording = isLiveRecording,
      recTargetLayerId = recTargetLayerId,
      recordedStrokesForTarget = recordedStrokesForTarget,
      restoreFullSnapshot = restoreFullSnapshot,
      onCanvasChanged = { canvasRevision++ }
    )
  }

  // Multi-step Undo Handler (আগের একাধিক স্ট্রোক একসাথে মোছা)
  val performUndoMultiple: (Int) -> Unit = { count ->
    var executed = 0
    repeat(count) {
      val activeAppend = appendSession
      if (activeAppend != null && undoStack.size <= activeAppend.baseUndoDepth) return@repeat
      if (undoStack.isNotEmpty() || (activeAppend == null && layers.any { it.type == LayerType.DRAWING && it.strokes.isNotEmpty() })) {
        performUndo()
        executed++
      }
    }
    if (executed > 0) {
      Toast.makeText(context, "${executed}টি পূর্ববর্তী স্ট্রোক মুছে ফেলা হয়েছে", Toast.LENGTH_SHORT).show()
    }
  }

  // Clear all strokes on active layer and register in redo stack
  val performUndoAllOnActiveLayer: () -> Unit = {
    if (appendSession != null) {
      Toast.makeText(context, "টেক যোগ করার সময় পুরো লেয়ার মোছা যাবে না", Toast.LENGTH_SHORT).show()
    } else {
      activeLayer?.let { l ->
        val count = l.strokes.size
        if (count > 0) {
          val strokesToUndo = l.strokes.toList()
          l.strokes.clear()
          strokesToUndo.reversed().forEach { s ->
            redoStack.add(UndoActionItem(l.id, s, isErased = false))
          }
          undoStack.removeAll { it.layerId == l.id }
          if (isLiveRecording && l.id == recTargetLayerId) {
            recordedStrokesForTarget.clear()
          }
          canvasRevision++
          Toast.makeText(context, "${count}টি স্ট্রোক মুছে ফেলা হয়েছে", Toast.LENGTH_SHORT).show()
        }
      }
    }
  }

  // Common Redo Handler
  val performRedo: () -> Unit = {
    executeRedo(
      context = context,
      undoStack = undoStack,
      redoStack = redoStack,
      layers = layers,
      isLiveRecording = isLiveRecording,
      recTargetLayerId = recTargetLayerId,
      recordedStrokesForTarget = recordedStrokesForTarget,
      restoreFullSnapshot = restoreFullSnapshot,
      onCanvasChanged = { canvasRevision++ }
    )
  }

  val performRedoMultiple: (Int) -> Unit = { count ->
    repeat(count) {
      if (redoStack.isNotEmpty()) {
        performRedo()
      }
    }
  }

  // Photo Picker Launcher (Preserves original dimensions & aspect ratio)
  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri: Uri? ->
    if (uri != null) {
      try {
        context.contentResolver.openInputStream(uri)?.use { inputStream ->
          val bitmap = BitmapFactory.decodeStream(inputStream)
          if (bitmap != null) {
            val imageBitmap = bitmap.asImageBitmap()
            val origW = bitmap.width.toFloat()
            val origH = bitmap.height.toFloat()

            val newImageLayer = Layer(
              id = UUID.randomUUID().toString(),
              name = "Photo ${layers.size + 1}",
              type = LayerType.IMAGE,
              imageBitmap = imageBitmap,
              imageOriginalWidth = origW,
              imageOriginalHeight = origH,
              imageOffsetX = 0f,
              imageOffsetY = 0f,
              imageScale = 1.0f,
              imageRotation = 0f,
              width = currentCanvasSize.width,
              height = currentCanvasSize.height
            )
            val insertIndex = (layers.size - 1).coerceAtLeast(0)
            layers.add(insertIndex, newImageLayer)
            activeLayerId = newImageLayer.id
            isImageEditMode = true // Enable direct hand resizing/positioning on canvas!
            Toast.makeText(context, "ছবি যুক্ত হয়েছে! হাত দিয়ে ড্র্যাগ করে বসান ও পিঞ্চ করে রিসাইজ করুন", Toast.LENGTH_LONG).show()
          }
        }
      } catch (e: Exception) {
        Toast.makeText(context, "ছবি লোড করা সম্ভব হয়নি", Toast.LENGTH_SHORT).show()
      }
    }
  }

  // Background Photo Picker Launcher
  val bgPhotoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri: Uri? ->
    if (uri != null) {
      try {
        context.contentResolver.openInputStream(uri)?.use { inputStream ->
          val bitmap = BitmapFactory.decodeStream(inputStream)
          if (bitmap != null) {
            val bmp = bitmap.asImageBitmap()
            canvasBackgroundImage = bmp
            val bgLayer = layers.find { it.type == LayerType.BACKGROUND }
            bgLayer?.backgroundImageBitmap = bmp
            bgLayer?.backgroundImageUri = uri.toString()
            Toast.makeText(context, "ক্যানভাস ব্যাকগ্রাউন্ড ছবি সফলভাবে সেট হয়েছে!", Toast.LENGTH_SHORT).show()
          }
        }
      } catch (e: Exception) {
        Toast.makeText(context, "ব্যাকগ্রাউন্ড ছবি লোড করা সম্ভব হয়নি", Toast.LENGTH_SHORT).show()
      }
    }
  }

  // Timer for Live Recording — automatically pauses counting when user takes a break (>12s idle)
  LaunchedEffect(isLiveRecording) {
    if (isLiveRecording) {
      lastDrawActivityMs = System.currentTimeMillis()
      while (isLiveRecording) {
        delay(1000)
        val idleMs = System.currentTimeMillis() - lastDrawActivityMs
        if (idleMs <= 12_000L) {
          recordingElapsedSeconds++
        }
      }
    }
  }

  // Preload initial portrait sketch matching Autodesk Sketchbook showcase
  LaunchedEffect(Unit) {
    if (layers.isEmpty()) {
      val (lDetail, lCaricature, lPaper) = buildStarterSketchLayers(currentCanvasSize)
      layers.addAll(listOf(lDetail, lCaricature, lPaper))
      activeLayerId = lDetail.id
      recTargetLayerId = lDetail.id
      lCaricature.strokes.forEach { stroke ->
        undoStack.add(UndoActionItem(lCaricature.id, stroke, isErased = false))
      }
      savedContentFingerprint = com.example.ui.computeDraftContentFingerprint(
        currentDraftId, currentDraftTitle, canvasBackgroundColor.toArgb(), paperTexture.name,
        layers.toList(), recordedStrokesForTarget.toList(), timelineEvents.toList(), boardConfig
      )
    }
  }

  val currentContentFingerprint: () -> Int = {
    val activeStrokes = layers.find { it.id == activeLayerId }?.strokes?.toList() ?: emptyList()
    com.example.ui.computeDraftContentFingerprint(
      currentDraftId, currentDraftTitle, canvasBackgroundColor.toArgb(), paperTexture.name,
      layers.toList(), recordedStrokesForTarget.toList(), timelineEvents.toList(),
      com.example.ui.syncBoardWithStrokes(boardConfig, activeStrokes)
    )
  }

  val saveCurrentDraftWithCallback: (Boolean, () -> Unit) -> Unit = { showToast, onSaved ->
    if (layers.isEmpty()) {
      onSaved()
    } else {
      val activeStrokes = layers.find { it.id == activeLayerId }?.strokes?.toList() ?: emptyList()
      val syncedBoard = com.example.ui.syncBoardWithStrokes(boardConfig, activeStrokes)
      val fpAtSave = com.example.ui.computeDraftContentFingerprint(
        currentDraftId, currentDraftTitle, canvasBackgroundColor.toArgb(), paperTexture.name,
        layers.toList(), recordedStrokesForTarget.toList(), timelineEvents.toList(), syncedBoard
      )
      val snapshot = DraftSnapshot(
        draftId = currentDraftId,
        title = currentDraftTitle,
        canvasSize = currentCanvasSize,
        canvasBackgroundColor = canvasBackgroundColor,
        paperTexture = paperTexture,
        layers = layers.toList(),
        activeLayerId = activeLayerId,
        recTargetLayerId = recTargetLayerId,
        recordedStrokes = recordedStrokesForTarget.toList(),
        timelineEvents = timelineEvents.toList(),
        boardConfig = syncedBoard
      )
      coroutineScope.launch {
        try {
          draftRepository.saveDraft(snapshot)
          StudioPreferences.saveLastDraftId(context, currentDraftId)
          savedContentFingerprint = fpAtSave
          lastAutoSaveLabel = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
          hasAutoSaved = true
          if (showToast) Toast.makeText(context, "ড্রাফট সেভ হয়েছে / Draft saved", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {}
        onSaved()
      }
    }
  }

  val saveCurrentDraft: (Boolean) -> Unit = { showToast -> saveCurrentDraftWithCallback(showToast) {} }

  val performLeaveAction: (com.example.ui.PendingLeaveAction) -> Unit = { action ->
    when (action) {
      com.example.ui.PendingLeaveAction.GO_HOME -> currentDestination = AppDestination.HOME
      com.example.ui.PendingLeaveAction.OPEN_CREATOR -> {
        creatorOpenedFromDraw = (currentDestination == AppDestination.DRAW)
        currentDestination = AppDestination.CREATOR
      }
      com.example.ui.PendingLeaveAction.OPEN_SETTINGS -> isSettingsSheetOpen = true
    }
  }

  val requestLeaveFromCanvas: (com.example.ui.PendingLeaveAction) -> Unit = { action ->
    val dirty = com.example.ui.hasUnsavedCanvasWork(
      hasAutoSaved = hasAutoSaved,
      hasAnyStrokesOrBoard = layers.any { it.type == LayerType.DRAWING && it.strokes.isNotEmpty() } || boardConfig?.isActiveBoardClass == true,
      currentFingerprint = currentContentFingerprint(),
      savedFingerprint = savedContentFingerprint
    )
    val reason = com.example.ui.resolveCanvasLeaveReason(
      isLiveRecording, appendSession != null, dirty, boardConfig?.isActiveBoardClass == true
    )
    if (reason == null) performLeaveAction(action) else { pendingLeaveReason = reason; pendingLeaveAction = action }
  }

  val guardBottomNavSwitch: (com.example.ui.PendingLeaveAction) -> Unit = { action ->
    if (isLiveRecording || appendSession != null) {
      pendingLeaveReason = com.example.ui.CanvasLeaveReason.RECORDING
      pendingLeaveAction = action
    } else performLeaveAction(action)
  }

  val stopRecordingSaveTakeAndThen: ((Boolean) -> Unit) -> Unit = { onDone ->
    val hadStrokes = recordedStrokesForTarget.isNotEmpty()
    isLiveRecording = false
    val strokesSnap = recordedStrokesForTarget.toList()
    val layersSnap = LayerGroupOps.deepCopyLayers(layers.toList())
    val syncedBoard = com.example.ui.syncBoardWithStrokes(boardConfig, activeLayer?.strokes?.toList() ?: emptyList())
    val layerTitle = layers.find { it.id == recTargetLayerId }?.name ?: "লেয়ার"
    saveNewTakeFromCurrentRecording { savedMeta ->
      if (savedMeta != null) {
        activeExportTakeContext = ActiveExportTakeContext(
          currentDraftId, savedMeta.id, savedMeta.name, layerTitle,
          currentCanvasSize.copy(), canvasBackgroundColor, paperTexture,
          layersSnap, strokesSnap, timelineEvents.toList(), syncedBoard?.deepCopy()
        )
        Toast.makeText(context, "${savedMeta.name} সেভ হয়েছে", Toast.LENGTH_SHORT).show()
      } else if (hadStrokes) refreshDraftTakes(false)
      onDone(savedMeta != null)
    }
  }

  val handlePreviewVideoFromCanvas: () -> Unit = {
    val boundTake = activeExportTakeContext?.takeIf { it.draftId == currentDraftId }
    val syncedBoard = com.example.ui.syncBoardWithStrokes(boardConfig, activeLayer?.strokes?.toList() ?: emptyList())
    com.example.ui.dispatchCanvasPreviewTap(
      isLiveRecording = isLiveRecording,
      hasAppendSession = appendSession != null,
      liveRecordedStrokeCount = recordedStrokesForTarget.size,
      hasSavedTakeForDraft = draftTakes.isNotEmpty(),
      hasBoundTakeForDraft = boundTake != null,
      onNeedRecording = {
        Toast.makeText(context, com.example.ui.MSG_RECORD_FIRST_FOR_PREVIEW, Toast.LENGTH_SHORT).show()
      },
      onFinishAppend = {
        finishAppendSession()
        activeExportTakeContext = null
        if (syncedBoard != null) boardConfig = syncedBoard
        saveCurrentDraft(false)
        creatorOpenedFromDraw = true
        currentDestination = AppDestination.CREATOR
      },
      onStopAndSaveTake = {
        stopRecordingSaveTakeAndThen { saveCurrentDraft(false) }
        creatorOpenedFromDraw = true
        currentDestination = AppDestination.CREATOR
      },
      onOpenExisting = {
        if (boundTake != null) {
          activeExportTakeContext = boundTake.copy(boardConfig = syncedBoard?.deepCopy() ?: boundTake.boardConfig)
          creatorOpenedFromDraw = true; currentDestination = AppDestination.CREATOR
        } else if (recordedStrokesForTarget.isNotEmpty()) {
          creatorOpenedFromDraw = true; currentDestination = AppDestination.CREATOR
        } else {
          val newest = draftTakes.firstOrNull()
          if (newest != null) coroutineScope.launch {
            val payload = takeRepository.loadTake(currentDraftId, newest.id)
            if (payload != null) {
              activeExportTakeContext = ActiveExportTakeContext(
                currentDraftId, payload.meta.id, payload.meta.name,
                payload.layersSnapshot.find { it.id == payload.recTargetLayerId }?.name ?: payload.meta.name,
                payload.canvasSize, payload.canvasBackgroundColor, payload.paperTexture,
                payload.layersSnapshot, payload.recordedStrokes, payload.timelineEvents,
                syncedBoard?.deepCopy() ?: payload.boardConfig?.deepCopy()
              )
              creatorOpenedFromDraw = true; currentDestination = AppDestination.CREATOR
            } else Toast.makeText(context, com.example.ui.MSG_RECORD_FIRST_FOR_PREVIEW, Toast.LENGTH_SHORT).show()
          }
        }
      }
    )
  }

  val loadDraftIntoStudio: (String) -> Unit = { draftId ->
    coroutineScope.launch {
      val snap = draftRepository.loadDraft(draftId)
      if (snap != null) {
        currentDraftId = snap.draftId
        currentDraftTitle = snap.title
        currentCanvasSize = snap.canvasSize
        canvasBackgroundColor = snap.canvasBackgroundColor
        paperTexture = snap.paperTexture
        layers.clear()
        layers.addAll(snap.layers)
        val bg = layers.find { it.type == LayerType.BACKGROUND }
        canvasBackgroundImage = bg?.backgroundImageBitmap
        activeLayerId = snap.activeLayerId.takeIf { id -> layers.any { it.id == id } } ?: layers.firstOrNull()?.id.orEmpty()
        recTargetLayerId = snap.recTargetLayerId.takeIf { id -> layers.any { it.id == id } } ?: layers.firstOrNull()?.id.orEmpty()
        recordedStrokesForTarget.clear()
        recordedStrokesForTarget.addAll(snap.recordedStrokes)
        timelineEvents.clear()
        timelineEvents.addAll(snap.timelineEvents)
        boardConfig = snap.boardConfig
        activeExportTakeContext = null
        appendSession = null
        isLiveRecording = false
        undoStack.clear()
        redoStack.clear()
        canvasRevision++
        StudioPreferences.saveLastDraftId(context, currentDraftId)
        fitCanvasToViewport(currentCanvasSize)
        hasAutoSaved = true
        savedContentFingerprint = com.example.ui.computeDraftContentFingerprint(
          snap.draftId, snap.title, snap.canvasBackgroundColor.toArgb(), snap.paperTexture.name,
          snap.layers, snap.recordedStrokes, snap.timelineEvents, snap.boardConfig
        )
        Toast.makeText(context, "ড্রাফট খোলা হয়েছে: ${snap.title}", Toast.LENGTH_SHORT).show()
      }
    }
  }

  val startFreshCanvasWithSize: (CanvasSize?, String?) -> Unit = { targetSize, labelPrefix ->
    val chosenSize = targetSize ?: currentCanvasSize
    currentCanvasSize = chosenSize
    hasAppliedInitialFit = false
    currentDraftId = UUID.randomUUID().toString()
    val num = savedDrafts.size + 1
    currentDraftTitle = if (!labelPrefix.isNullOrBlank()) "$labelPrefix #$num" else "নতুন আঁকা #$num"
    canvasBackgroundColor = Color.White
    canvasBackgroundImage = null
    paperTexture = com.example.model.PaperTextureType.COLD_PRESS
    val bgLayer = Layer(
      id = UUID.randomUUID().toString(),
      name = "কাগজ (ব্যাকগ্রাউন্ড)",
      type = LayerType.BACKGROUND,
      backgroundColor = Color.White,
      paperTexture = paperTexture
    )
    val drawLayer = Layer(
      id = UUID.randomUUID().toString(),
      name = "লেয়ার ১",
      type = LayerType.DRAWING,
      isRecTarget = true
    )
    layers.clear()
    layers.addAll(listOf(drawLayer, bgLayer))
    activeLayerId = drawLayer.id
    recTargetLayerId = drawLayer.id
    recordedStrokesForTarget.clear()
    timelineEvents.clear()
    undoStack.clear()
    redoStack.clear()
    activeExportTakeContext = null
    appendSession = null
    boardConfig = null
    isLiveRecording = false
    recordingElapsedSeconds = 0
    canvasRevision++
    StudioPreferences.saveLastDraftId(context, currentDraftId)
    fitCanvasToViewport(chosenSize)
    saveCurrentDraft(false)
  }

  val startFreshCanvas: () -> Unit = {
    startFreshCanvasWithSize(null, null)
  }

  // Silently restore last auto-saved draft on app launch (if one exists)
  LaunchedEffect(Unit) {
    if (!hasCheckedInitialDraft) {
      hasCheckedInitialDraft = true
      val lastId = StudioPreferences.loadLastDraftId(context)
      if (!lastId.isNullOrBlank()) {
        val snap = draftRepository.loadDraft(lastId)
        if (snap != null && snap.layers.isNotEmpty()) {
          currentDraftId = snap.draftId
          currentDraftTitle = snap.title
          currentCanvasSize = snap.canvasSize
          canvasBackgroundColor = snap.canvasBackgroundColor
          paperTexture = snap.paperTexture
          layers.clear()
          layers.addAll(snap.layers)
          canvasBackgroundImage = layers.find { it.type == LayerType.BACKGROUND }?.backgroundImageBitmap
          activeLayerId = snap.activeLayerId.takeIf { id -> layers.any { it.id == id } } ?: layers.firstOrNull()?.id.orEmpty()
          recTargetLayerId = snap.recTargetLayerId.takeIf { id -> layers.any { it.id == id } } ?: layers.firstOrNull()?.id.orEmpty()
          recordedStrokesForTarget.clear()
          recordedStrokesForTarget.addAll(snap.recordedStrokes)
          timelineEvents.clear()
          timelineEvents.addAll(snap.timelineEvents)
          boardConfig = snap.boardConfig
          undoStack.clear()
          redoStack.clear()
          canvasRevision++
          hasAutoSaved = true
          savedContentFingerprint = com.example.ui.computeDraftContentFingerprint(
            snap.draftId, snap.title, snap.canvasBackgroundColor.toArgb(), snap.paperTexture.name,
            snap.layers, snap.recordedStrokes, snap.timelineEvents, snap.boardConfig
          )
          fitCanvasToViewport(currentCanvasSize)
        }
      }
    }
  }

  // Debounced auto-save after drawing/editing stops (zero lag while sketching)
  LaunchedEffect(canvasRevision) {
    if (canvasRevision > 0L && layers.isNotEmpty()) {
      delay(1800L)
      saveCurrentDraft(false)
    }
  }

  // Immediate safety auto-save when leaving app & live battery-exemption status refresh on resume
  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> {
          isBatteryExempt = BatteryOptimizationHelper.isIgnoringBatteryOptimizations(context)
        }
        Lifecycle.Event.ON_STOP -> {
          if (layers.any { it.strokes.isNotEmpty() || it.type == LayerType.IMAGE }) {
            saveCurrentDraft(false)
          }
        }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  val recTargetLayer = layers.find { it.id == recTargetLayerId } ?: layers.firstOrNull()

  // Handle back button: close open modals first, otherwise return to Home without losing work
  BackHandler(
    enabled = isTakesSheetOpen || pendingAppendSafetyTarget != null || pendingAppendGapTarget != null ||
      isSettingsSheetOpen || isDraftRenameDialogOpen || isLayerPanelOpen || isBrushLibraryOpen ||
      isColorWheelOpen || isColorQuickSheetOpen || isSizeQuickSheetOpen || isEraserQuickSheetOpen ||
      isToolsMenuOpen || isCanvasSizeDialogOpen ||
      isImageTransformDialogOpen || isAddTextDialogOpen || isAddShapeDialogOpen || isImageEditMode ||
      showUndoHistoryDialog || isSymmetryStabilizerDialogOpen || isArtistGridDialogOpen ||
      isPaperTextureDialogOpen || isDraftGalleryOpen || isEyedropperMode ||
      selectionMode != com.example.ui.SelectionMode.OFF || currentDestination != AppDestination.HOME
  ) {
    when {
      pendingAppendGapTarget != null -> pendingAppendGapTarget = null
      pendingAppendSafetyTarget != null -> pendingAppendSafetyTarget = null
      isTakesSheetOpen -> isTakesSheetOpen = false
      isSettingsSheetOpen -> isSettingsSheetOpen = false
      isDraftRenameDialogOpen -> isDraftRenameDialogOpen = false
      isColorQuickSheetOpen -> isColorQuickSheetOpen = false
      isSizeQuickSheetOpen -> isSizeQuickSheetOpen = false
      isEraserQuickSheetOpen -> isEraserQuickSheetOpen = false
      selectionMode != com.example.ui.SelectionMode.OFF -> selectionMode = com.example.ui.SelectionMode.OFF
      isEyedropperMode -> isEyedropperMode = false
      isDraftGalleryOpen -> isDraftGalleryOpen = false
      isPaperTextureDialogOpen -> isPaperTextureDialogOpen = false
      isArtistGridDialogOpen -> isArtistGridDialogOpen = false
      isSymmetryStabilizerDialogOpen -> isSymmetryStabilizerDialogOpen = false
      showUndoHistoryDialog -> showUndoHistoryDialog = false
      isImageEditMode -> isImageEditMode = false
      isLayerPanelOpen -> isLayerPanelOpen = false
      isCanvasSizeDialogOpen -> isCanvasSizeDialogOpen = false
      isImageTransformDialogOpen -> isImageTransformDialogOpen = false
      isAddTextDialogOpen -> isAddTextDialogOpen = false
      isAddShapeDialogOpen -> isAddShapeDialogOpen = false
      isBrushLibraryOpen -> isBrushLibraryOpen = false
      isColorWheelOpen -> isColorWheelOpen = false
      isToolsMenuOpen -> isToolsMenuOpen = false
      currentDestination == AppDestination.DRAW -> {
        requestLeaveFromCanvas(com.example.ui.PendingLeaveAction.GO_HOME)
      }
      currentDestination == AppDestination.CREATOR && creatorOpenedFromDraw -> {
        creatorOpenedFromDraw = false
        currentDestination = AppDestination.DRAW
      }
      currentDestination != AppDestination.HOME -> {
        saveCurrentDraft(false)
        currentDestination = AppDestination.HOME
      }
    }
  }

  val rootBgColor = when (currentDestination) {
    AppDestination.CREATOR -> AkibukiColors.DarkBackground
    else -> AkibukiColors.LightBackground
  }

  val showGlobalExportBar = exportUiState !is ExportUiState.Idle

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(rootBgColor)
      .testTag("sketchbook_studio_root")
  ) {
    if (showGlobalExportBar) {
      GlobalExportProgressBar(
        state = exportUiState,
        isDarkSurface = currentDestination == AppDestination.CREATOR,
        onOpenCreator = { currentDestination = AppDestination.CREATOR },
        onCancel = cancelCreatorExport,
        onShare = { uri, title -> shareVideoUri(uri, title) },
        onDismiss = { ExportJobManager.dismissBanner() },
        modifier = Modifier
          .fillMaxWidth()
          .windowInsetsPadding(WindowInsets.statusBars)
          .zIndex(50f)
      )
      if (exportUiState is ExportUiState.Running && showBatteryOptCard && currentDestination != AppDestination.CREATOR) {
        BatteryOptimizationCard(
          isDarkSurface = false,
          onAllowClick = onAllowBatteryOpt,
          onDismissLater = onDismissBatteryOpt,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
      }
    }

    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .then(
          if (showGlobalExportBar) {
            Modifier.consumeWindowInsets(WindowInsets.statusBars)
          } else {
            Modifier
          }
        )
    ) {
    if (currentDestination == AppDestination.HOME) {
      HomeDestinationHost(
        context = context,
        coroutineScope = coroutineScope,
        draftRepository = draftRepository,
        drafts = savedDrafts,
        exportedVideos = exportedVideos.toList(),
        currentDraftId = currentDraftId,
        currentCanvasSize = currentCanvasSize,
        onUpdateCurrentDraftTitle = { currentDraftTitle = it },
        onStartFormatCanvas = { size, prefix ->
          startFreshCanvasWithSize(size, prefix)
          currentDestination = AppDestination.DRAW
        },
        onOpenDraft = { draft ->
          loadDraftIntoStudio(draft.id)
          currentDestination = AppDestination.DRAW
        },
        onSaveDraftSilent = { saveCurrentDraft(false) },
        onStartFreshCanvas = { startFreshCanvas() },
        onOpenDraftGallery = { isDraftGalleryOpen = true },
        onShareExportedVideo = { video -> shareVideoUri(Uri.parse(video.uriString), video.title) },
        onGuardNav = guardBottomNavSwitch,
        onOpenDrawTab = { currentDestination = AppDestination.DRAW },
        onOpenScanSketch = { showSketchScanDialog = true },
        onOpenBoardClass = { showBoardTemplatePicker = true },
        onExportDraft = { draft ->
          exportMenuDraftTarget = draft
          isExportMenuOpen = true
        }
      )
    }

    if (currentDestination == AppDestination.DRAW) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .safeDrawingPadding()
      ) {
      // 1. Concept A Slim Top Bar (fades smoothly while drawing)
      SketchbookTopBar(
        modifier = Modifier.fillMaxWidth().zIndex(30f).alpha(chromeAlpha),
        draftTitle = currentDraftTitle,
        isAutoSaved = hasAutoSaved,
        canUndo = undoStack.isNotEmpty() || layers.any { it.type == LayerType.DRAWING && it.strokes.isNotEmpty() },
        canRedo = redoStack.isNotEmpty(),
        isRecording = isLiveRecording,
        recordingElapsedSeconds = recordingElapsedSeconds,
        hasRecordingToPreview = recordedStrokesForTarget.isNotEmpty() ||
          draftTakes.isNotEmpty() ||
          activeExportTakeContext?.draftId == currentDraftId,
        onBackClick = {
          requestLeaveFromCanvas(com.example.ui.PendingLeaveAction.GO_HOME)
        },
        onRenameClick = {
          draftRenameInput = currentDraftTitle
          isDraftRenameDialogOpen = true
        },
        onUndoClick = performUndo,
        onRedoClick = performRedo,
        onUndoLongClick = { showUndoHistoryDialog = true },
        onRedoLongClick = { performRedoMultiple(3) },
        onPreviewVideoClick = handlePreviewVideoFromCanvas,
        onRecordClick = {
          if (appendSession != null) {
            Toast.makeText(context, "টেক যোগ চলছে — শেষ করতে 'সম্পন্ন' ট্যাপ করুন", Toast.LENGTH_SHORT).show()
          } else if (isLiveRecording) {
            showRecordStopConfirmDialog = true
          } else {
            activeExportTakeContext = null
            recTargetLayerId = activeLayerId
            layers.forEach { it.isRecTarget = (it.id == activeLayerId) }
            recordedStrokesForTarget.clear()
            recordingElapsedSeconds = 0
            isLiveRecording = true
            Toast.makeText(
              context,
              "রেকর্ডিং শুরু: শুধুমাত্র '${activeLayer?.name}' রেকর্ড হচ্ছে",
              Toast.LENGTH_SHORT
            ).show()
          }
        }
      )

      appendSession?.let { activeAppend ->
        AppendRecordingBanner(
          takeName = activeAppend.takeName,
          onDone = finishAppendSession,
          onCancel = cancelAppendSession,
          modifier = Modifier.zIndex(29f)
        )
      }

      // 2. Main Studio Canvas with Right-Side Layer Panel (Strictly clipped so zoom never bleeds over topbar)
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .clipToBounds()
          .onSizeChanged { measured ->
            viewportSize = measured
            if (!hasAppliedInitialFit && measured.width > 0 && measured.height > 0) {
              hasAppliedInitialFit = true
              fitCanvasToViewport(currentCanvasSize)
            }
          }
      ) {
        SketchbookCanvas(
          modifier = Modifier.fillMaxSize().clipToBounds(),
          canvasSize = currentCanvasSize,
          layers = layers,
          activeLayer = activeLayer,
          activePencil = activePencil,
          brushColor = brushColor,
          brushSize = brushSize,
          onUpdateBrushSize = { brushSize = it },
          brushOpacity = brushOpacity,
          onUpdateBrushOpacity = { brushOpacity = it },
          isEraser = isEraser,
          canUndo = undoStack.isNotEmpty() || layers.any { it.type == LayerType.DRAWING && it.strokes.isNotEmpty() },
          canRedo = redoStack.isNotEmpty(),
          onUndoClick = performUndo,
          onRedoClick = performRedo,
          onUndoLongClick = { showUndoHistoryDialog = true },
          onRedoLongClick = { performRedoMultiple(3) },
          isPanMode = isPanMode,
          onTogglePanMode = { isPanMode = it },
          isImageEditMode = isImageEditMode,
          onExitImageEditMode = { isImageEditMode = false },
          onUpdateImageTransform = { x, y, s, r ->
            activeLayer?.let {
              it.imageOffsetX = x
              it.imageOffsetY = y
              it.imageScale = s
              it.imageRotation = r
            }
          },
          onOpenImageTransformDialog = { isImageTransformDialogOpen = true },
          soloMode = soloMode,
          currentTime = 0f,
          canvasRevision = canvasRevision,
          zoomScale = zoomScale,
          panOffset = panOffset,
          canvasRotation = canvasRotation,
          onTransformChange = { newZoom, newPan, newRot ->
            zoomScale = newZoom
            panOffset = newPan
            canvasRotation = newRot
          },
          onFitClick = {
            fitCanvasToViewport(currentCanvasSize)
          },
          symmetryMode = symmetryMode,
          stabilizerStrength = stabilizerStrength,
          artistGridConfig = artistGridConfig,
          paperTexture = paperTexture,
          paperFrameStyle = paperFrameStyle,
          isLiveCanvasSoundEnabled = isLiveCanvasSoundEnabled,
          onToggleLiveCanvasSound = { enabled ->
            isLiveCanvasSoundEnabled = enabled
            StudioPreferences.saveLiveCanvasSoundEnabled(context, enabled)
          },
          isEyedropperMode = isEyedropperMode,
          onColorPicked = { picked ->
            brushColor = picked
            recordRecentColor(picked)
            isEyedropperMode = false
            isEraser = false
            isPanMode = false
            val hex = String.format("#%06X", 0xFFFFFF and picked.toArgb())
            Toast.makeText(context, "রঙ নেওয়া হয়েছে: $hex", Toast.LENGTH_SHORT).show()
          },
          isCanvasFlipped = isCanvasFlipped,
          selectionMode = selectionMode,
          onSelectionModeChange = { selectionMode = it },
          onApplySelectionBatch = { layerId, beforeStrokes, afterStrokes ->
            val targetL = layers.find { it.id == layerId }
            if (targetL != null) {
              targetL.strokes.clear()
              targetL.strokes.addAll(afterStrokes)
              undoStack.add(
                UndoActionItem(
                  layerId = layerId,
                  batchLayerBefore = beforeStrokes,
                  batchLayerAfter = afterStrokes
                )
              )
              redoStack.clear()
              canvasRevision++
            }
          },
          onStrokeCompleted = { stroke ->
            if (activeLayer != null) {
              val stamped = stampStrokeForActiveRecording(activeLayer, stroke)
              activeLayer.strokes.add(stamped)
              undoStack.add(UndoActionItem(activeLayer.id, stamped, isErased = false))
              redoStack.clear()
              canvasRevision++

              if (isLiveRecording && activeLayer.id == recTargetLayerId) {
                lastDrawActivityMs = System.currentTimeMillis()
                recordedStrokesForTarget.add(stamped)
              }
            }
          },
          onStrokeErased = { erasedStroke ->
            if (activeLayer != null) {
              undoStack.add(UndoActionItem(activeLayer.id, erasedStroke, isErased = true))
              redoStack.clear()
              canvasRevision++
              val activeAppend = appendSession
              if (isLiveRecording && activeLayer.id == recTargetLayerId && (activeAppend == null || erasedStroke.id !in activeAppend.baseStrokeIds)) {
                recordedStrokesForTarget.removeAll { it.id == erasedStroke.id }
              }
            }
          },
          onDrawingActiveChange = { active ->
            isActivelyDrawing = active
          },
          activeCanvasTool = activeCanvasTool,
          activeBrushSnapshot = activeBrushSnapshot,
          gradientFillConfig = gradientFillConfig,
          onFloodFillTap = { tapPos ->
            val targetL = activeLayer ?: return@SketchbookCanvas
            if (targetL.type != LayerType.DRAWING) {
              Toast.makeText(context, "রঙ ভরাট করতে একটি ড্রয়িং লেয়ার নির্বাচন করুন", Toast.LENGTH_SHORT).show()
              return@SketchbookCanvas
            }
            if (targetL.locked) {
              Toast.makeText(context, "লেয়ারটি লক করা আছে—ভরাট করতে আনলক করুন", Toast.LENGTH_SHORT).show()
              return@SketchbookCanvas
            }
            val layersSnapshot = layers.toList()
            val configSnapshot = floodFillConfig
            val fillColor = brushColor
            val fillOpacity = brushOpacity
            val pw = currentCanvasSize.width
            val ph = currentCanvasSize.height
            val bgColor = canvasBackgroundColor
            val pTex = paperTexture
            coroutineScope.launch {
              val progressJob = launch {
                delay(150L)
                isFillingProgress = true
              }
              val fillStroke = FillToolEngine.computeFloodFillStroke(
                layers = layersSnapshot,
                activeLayer = targetL,
                paperWidth = pw,
                paperHeight = ph,
                canvasBackgroundColor = bgColor,
                paperTexture = pTex,
                tapCanvasPos = tapPos,
                fillColor = fillColor,
                opacity = fillOpacity,
                config = configSnapshot
              )
              progressJob.cancel()
              isFillingProgress = false
              if (fillStroke != null) {
                val stamped = stampStrokeForActiveRecording(targetL, fillStroke)
                targetL.strokes.add(stamped)
                undoStack.add(UndoActionItem(targetL.id, stamped, isErased = false))
                redoStack.clear()
                canvasRevision++
                if (isLiveRecording && targetL.id == recTargetLayerId) {
                  lastDrawActivityMs = System.currentTimeMillis()
                  recordedStrokesForTarget.add(stamped)
                }
              } else if (targetL.isAlphaLocked) {
                Toast.makeText(context, "আলফা লক চালু—আগে আঁকা অংশে ট্যাপ করুন", Toast.LENGTH_SHORT).show()
              }
            }
          },
          onLassoFillCompleted = { polygon ->
            val targetL = activeLayer ?: return@SketchbookCanvas
            if (targetL.type != LayerType.DRAWING) {
              Toast.makeText(context, "রঙ ভরাট করতে একটি ড্রয়িং লেয়ার নির্বাচন করুন", Toast.LENGTH_SHORT).show()
              return@SketchbookCanvas
            }
            if (targetL.locked) {
              Toast.makeText(context, "লেয়ারটি লক করা আছে—ভরাট করতে আনলক করুন", Toast.LENGTH_SHORT).show()
              return@SketchbookCanvas
            }
            val stroke = FillToolEngine.buildLassoFillStroke(
              polygonPoints = polygon,
              paperWidth = currentCanvasSize.width,
              paperHeight = currentCanvasSize.height,
              fillColor = brushColor,
              opacity = brushOpacity,
              respectAlphaLock = targetL.isAlphaLocked
            ) ?: return@SketchbookCanvas
            val stamped = stampStrokeForActiveRecording(targetL, stroke)
            targetL.strokes.add(stamped)
            undoStack.add(UndoActionItem(targetL.id, stamped, isErased = false))
            redoStack.clear()
            canvasRevision++
            if (isLiveRecording && targetL.id == recTargetLayerId) {
              lastDrawActivityMs = System.currentTimeMillis()
              recordedStrokesForTarget.add(stamped)
            }
          },
          onGradientFillCompleted = { start, end, clipPoly ->
            val targetL = activeLayer ?: return@SketchbookCanvas
            if (targetL.type != LayerType.DRAWING) {
              Toast.makeText(context, "রঙ ভরাট করতে একটি ড্রয়িং লেয়ার নির্বাচন করুন", Toast.LENGTH_SHORT).show()
              return@SketchbookCanvas
            }
            if (targetL.locked) {
              Toast.makeText(context, "লেয়ারটি লক করা আছে—ভরাট করতে আনলক করুন", Toast.LENGTH_SHORT).show()
              return@SketchbookCanvas
            }
            val stroke = FillToolEngine.buildGradientFillStroke(
              start = start,
              end = end,
              config = gradientFillConfig,
              paperWidth = currentCanvasSize.width,
              paperHeight = currentCanvasSize.height,
              opacity = brushOpacity,
              clipPolygon = clipPoly,
              respectAlphaLock = targetL.isAlphaLocked
            ) ?: return@SketchbookCanvas
            val stamped = stampStrokeForActiveRecording(targetL, stroke)
            targetL.strokes.add(stamped)
            undoStack.add(UndoActionItem(targetL.id, stamped, isErased = false))
            redoStack.clear()
            canvasRevision++
            if (isLiveRecording && targetL.id == recTargetLayerId) {
              lastDrawActivityMs = System.currentTimeMillis()
              recordedStrokesForTarget.add(stamped)
            }
          },
          onLockedLayerAttempt = {
            Toast.makeText(context, "লেয়ারটি লক করা আছে—ভরাট করতে আনলক করুন", Toast.LENGTH_SHORT).show()
          },
          guideState = guideState,
          onGuideStateChange = { guideState = it },
          predictiveStrokeEnabled = predictiveStrokeEnabled,
          onPredictiveStrokeCompleted = { rawOriginal, cleanShape ->
            if (activeLayer != null) {
              val stampedClean = stampStrokeForActiveRecording(activeLayer, cleanShape)
              activeLayer.strokes.add(stampedClean)
              undoStack.add(
                UndoActionItem(
                  layerId = activeLayer.id,
                  stroke = stampedClean,
                  isErased = false,
                  replacedOriginalStroke = rawOriginal
                )
              )
              redoStack.clear()
              canvasRevision++
              if (isLiveRecording && activeLayer.id == recTargetLayerId) {
                lastDrawActivityMs = System.currentTimeMillis()
                recordedStrokesForTarget.add(stampedClean)
              }
            }
          },
          onPredictiveShapeRecognized = { kind ->
            Toast.makeText(context, "নিখুঁত ${kind.labelBn} • আনডু করলে আগের দাগ ফিরবে", Toast.LENGTH_SHORT).show()
          },
          onPasteToNewLayer = { pastedStrokes ->
            val before = captureFullSnapshot()
            val newL = Layer(
              name = "পেস্ট লেয়ার ${com.example.ui.toBanglaDigits(layers.size + 1)}",
              type = LayerType.DRAWING,
              strokes = androidx.compose.runtime.mutableStateListOf<PencilStroke>().apply { addAll(pastedStrokes) }
            )
            layers.add(0, newL)
            activeLayerId = newL.id
            if (isLiveRecording) {
              timelineEvents.add(
                TimelineLayerEvent(
                  type = TimelineLayerEventType.PASTE_REVEAL,
                  layerId = newL.id,
                  timestampMs = nextTimelineEventTs(),
                  strokeIds = pastedStrokes.map { it.id }
                )
              )
            }
            pushFullSnapshotUndo(before, captureFullSnapshot(), "নতুন লেয়ারে বসানো")
            canvasRevision++
            Toast.makeText(context, "নতুন লেয়ারে ${com.example.ui.toBanglaDigits(pastedStrokes.size)}টি অংশ বসানো হয়েছে", Toast.LENGTH_SHORT).show()
          },
          onSelectionMessage = { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
          },
          onRecordPasteEvent = { layerId, strokeIds ->
            if (isLiveRecording) {
              timelineEvents.add(
                TimelineLayerEvent(
                  type = TimelineLayerEventType.PASTE_REVEAL,
                  layerId = layerId,
                  timestampMs = nextTimelineEventTs(),
                  strokeIds = strokeIds
                )
              )
            }
          },
          gestureSettings = gestureSettings,
          onEyedropperColorPicked = { picked ->
            brushColor = picked
            recordRecentColor(picked)
            isEraser = false
            isPanMode = false
            val hex = String.format("#%06X", 0xFFFFFF and picked.toArgb())
            Toast.makeText(context, "রঙ তোলা হয়েছে: $hex", Toast.LENGTH_SHORT).show()
          }
        )

        DrawScreenHudOverlays(
          activeCanvasTool = activeCanvasTool,
          chromeAlpha = chromeAlpha,
          isFillingProgress = isFillingProgress,
          isLiveRecording = isLiveRecording,
          recTargetLayerName = recTargetLayer?.name ?: "Layer",
          recordingElapsedSeconds = recordingElapsedSeconds,
          recordedStrokeCount = recordedStrokesForTarget.size,
          isLayerPanelOpen = isLayerPanelOpen,
          layersCount = layers.size,
          onOpenFloodFillSheet = { isFloodFillSheetOpen = true },
          onOpenGradientSheet = { isGradientSheetOpen = true },
          onBackToBrush = { activeCanvasTool = ActiveCanvasTool.BRUSH },
          onPausePreviewClick = { showRecordStopConfirmDialog = true },
          onOpenLayerPanel = { isLayerPanelOpen = true }
        )

        // 2. Right-Side Layer Drawer (extracted to StudioLayerDrawerHost)
        if (isLayerPanelOpen) {
          com.example.ui.StudioLayerDrawerHost(
            layers = layers,
            activeLayerId = activeLayerId,
            recTargetLayerId = recTargetLayerId,
            isLiveRecording = isLiveRecording,
            recordedStrokesForTarget = recordedStrokesForTarget,
            timelineEvents = timelineEvents,
            captureFullSnapshot = captureFullSnapshot,
            pushFullSnapshotUndo = pushFullSnapshotUndo,
            onSetActiveLayerId = { activeLayerId = it },
            onSetRecTargetLayerId = { recTargetLayerId = it },
            onStartRecording = {
              isLiveRecording = true
              recordingElapsedSeconds = 0
            },
            onSetCanvasBackgroundColor = { canvasBackgroundColor = it },
            onAddImageLayer = {
              photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            onTransformImageLayer = { isImageEditMode = true },
            onOpenColorWheel = { isColorWheelOpen = true },
            onOpenLayerAdjustment = { adjustmentTargetLayerId = it },
            onCanvasRevisionBump = { canvasRevision++ },
            onClose = { isLayerPanelOpen = false }
          )
        }
        val drawDockCallbacks = remember {
          object : DrawDockCallbacks {
            override fun onOpenTitleEditor() { showBoardTitleEditor = true }
            override fun onOpenPageManager() { showBoardPageManager = true }
            override fun onOpenVoiceSubtitles() { showBoardVoiceStudio = true }
            override fun onBoardUpdated(
              updated: com.example.model.BoardLessonConfig,
              newStrokes: List<PencilStroke>?,
              msg: String?
            ) {
              boardConfig = updated
              if (newStrokes != null) {
                layers.find { it.id == activeLayerId }?.let { l ->
                  l.strokes.clear()
                  l.strokes.addAll(newStrokes)
                }
                canvasRevision++
              }
              if (msg != null) Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
            override fun onBrushClick() {
              activeCanvasTool = ActiveCanvasTool.BRUSH
              if (isEraser) {
                isEraser = false
                brushSize = activePencil.baseWidth
              }
              isPanMode = false
              isBrushLibraryOpen = true
            }
            override fun onEraserClick() {
              activeCanvasTool = ActiveCanvasTool.ERASER
              if (isEraser) {
                isEraserQuickSheetOpen = true
              } else {
                isEraser = true
                isPanMode = false
                isImageEditMode = false
                brushSize = 18.0f
              }
            }
            override fun onEraserLongClick() {
              activeCanvasTool = ActiveCanvasTool.ERASER
              isEraser = true
              isEraserQuickSheetOpen = true
            }
            override fun onColorClick() { isColorQuickSheetOpen = true }
            override fun onSizeClick() { isSizeQuickSheetOpen = true }
            override fun onLayersClick() { isLayerPanelOpen = !isLayerPanelOpen }
            override fun onMoreClick() { isToolsMenuOpen = true }
            override fun onRestoreChrome() { isActivelyDrawing = false }
          }
        }
        DrawToolDockAndBoardHost(
          boardConfig = boardConfig,
          activeLayer = activeLayer,
          chromeAlpha = chromeAlpha,
          dockPosition = uiCustomization.dockPosition,
          activeCanvasTool = activeCanvasTool,
          activePencil = activePencil,
          brushColor = brushColor,
          brushSize = brushSize,
          isEraser = isEraser,
          isLayerPanelOpen = isLayerPanelOpen,
          layersCount = layers.size,
          isMoreOpen = isToolsMenuOpen,
          isColorOpen = isColorQuickSheetOpen,
          isSizeOpen = isSizeQuickSheetOpen,
          autoHideActive = uiCustomization.autoHideWhileDrawing && isActivelyDrawing,
          callbacks = drawDockCallbacks,
          onUndo = performUndo
        )
      }
      }
    }

    // Concept B — Dark Creator Studio screen ("ভিডিও")
    if (currentDestination == AppDestination.CREATOR) {
      CreatorDestinationHost(
        context = context,
        boundTake = activeExportTakeContext,
        currentDraftId = currentDraftId,
        currentDraftTitle = currentDraftTitle,
        currentCanvasSize = currentCanvasSize,
        fallbackLayerName = recTargetLayer?.name ?: "লেয়ার",
        recordedStrokes = recordedStrokesForTarget.toList(),
        canvasColor = canvasBackgroundColor,
        canvasBackgroundImage = canvasBackgroundImage,
        layers = layers.toList(),
        activeLayerStrokes = activeLayer?.strokes?.toList() ?: emptyList(),
        boardConfig = boardConfig,
        isExporting = isExportingVideo,
        exportProgress = exportVideoProgress,
        exportStatusText = exportVideoStatus,
        lastExportedVideoUri = lastExportedVideoUri,
        onStartExport = startCreatorExport,
        onCancelExport = cancelCreatorExport,
        onShareClick = { videoUri -> shareVideoUri(videoUri, currentDraftTitle) },
        onGuardNav = guardBottomNavSwitch,
        onSelectDraw = {
          creatorOpenedFromDraw = false
          currentDestination = AppDestination.DRAW
        },
        onOpenTakes = {
          refreshDraftTakes(true)
          isTakesSheetOpen = true
        },
        takesCount = draftTakes.size,
        onClearActiveTake = { activeExportTakeContext = null },
        showBatteryOptCard = showBatteryOptCard,
        onAllowBatteryOpt = onAllowBatteryOpt,
        onDismissBatteryOpt = onDismissBatteryOpt,
        settingsVersionKey = isSettingsSheetOpen
      )
    }

    // 4. Modals & Dialogs

    CanvasAndInsertDialogsHost(
      context = context,
      isCanvasSizeDialogOpen = isCanvasSizeDialogOpen,
      currentCanvasSize = currentCanvasSize,
      canvasBackgroundColor = canvasBackgroundColor,
      canvasBackgroundImage = canvasBackgroundImage,
      layers = layers,
      activeLayer = activeLayer,
      activeLayerId = activeLayerId,
      brushColor = brushColor,
      isImageTransformDialogOpen = isImageTransformDialogOpen,
      isAddTextDialogOpen = isAddTextDialogOpen,
      isAddShapeDialogOpen = isAddShapeDialogOpen,
      onApplyCanvasConfig = { newSize, newColor, clearBgImage ->
        currentCanvasSize = newSize
        canvasBackgroundColor = newColor
        fitCanvasToViewport(newSize)
        canvasRotation = 0f
        val bgLayer = layers.find { it.type == LayerType.BACKGROUND }
        bgLayer?.backgroundColor = newColor
        if (clearBgImage) {
          canvasBackgroundImage = null
          bgLayer?.backgroundImageBitmap = null
          bgLayer?.backgroundImageUri = null
        }
        Toast.makeText(context, "ক্যানভাস সেটআপ ও ব্যাকগ্রাউন্ড সম্পন্ন হয়েছে!", Toast.LENGTH_SHORT).show()
      },
      onRequestPickBackgroundImage = {
        bgPhotoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
      },
      onDismissCanvasSize = { isCanvasSizeDialogOpen = false },
      onDismissImageTransform = { isImageTransformDialogOpen = false },
      onSetActiveLayerId = { activeLayerId = it },
      onBumpCanvasRevision = { canvasRevision++ },
      onDismissAddText = { isAddTextDialogOpen = false },
      onDismissAddShape = { isAddShapeDialogOpen = false }
    )

    // Grouped "আরও" Tools Bottom Sheet (delegated to own class file to stay well under JVM 64KB limit)
    val moreToolsCallbacks = remember {
      object : com.example.ui.MoreToolsCallbacks {
        override fun onSelectBlend() {
          activePencil = PencilPalette.BLENDER
          isEraser = false
          isPanMode = false
          isImageEditMode = false
          brushSize = activePencil.baseWidth
          Toast.makeText(context, "ব্লেন্ডার চালু হয়েছে", Toast.LENGTH_SHORT).show()
        }
        override fun onAddShape() { isAddShapeDialogOpen = true }
        override fun onAddTracingText() { isAddTextDialogOpen = true }
        override fun onToggleSelection() {
          if (selectionMode == com.example.ui.SelectionMode.OFF) {
            val cur = layers.find { it.id == activeLayerId }
            if (cur?.type != LayerType.DRAWING || cur.locked) {
              Toast.makeText(context, "সিলেকশন করতে আনলক করা ড্রয়িং লেয়ার নির্বাচন করুন", Toast.LENGTH_SHORT).show()
            } else {
              selectionMode = com.example.ui.SelectionMode.LASSO
              isPanMode = false; isEraser = false; isEyedropperMode = false; isImageEditMode = false
            }
          } else {
            selectionMode = com.example.ui.SelectionMode.OFF
          }
        }
        override fun onOpenPaperTexture() { isPaperTextureDialogOpen = true }
        override fun onOpenGrid() { isArtistGridDialogOpen = true }
        override fun onOpenSymmetry() { isSymmetryStabilizerDialogOpen = true }
        override fun onOpenCanvasSetup() { isCanvasSizeDialogOpen = true }
        override fun onTogglePanMode() {
          isPanMode = !isPanMode
          if (isPanMode) { isEyedropperMode = false; isImageEditMode = false }
        }
        override fun onFitCanvas() { fitCanvasToViewport(currentCanvasSize) }
        override fun onToggleFlip() {
          isCanvasFlipped = !isCanvasFlipped
          Toast.makeText(
            context,
            if (isCanvasFlipped) "ক্যানভাস মিরর ফ্লিপ চালু" else "ক্যানভাস স্বাভাবিক ভিউতে ফিরেছে",
            Toast.LENGTH_SHORT
          ).show()
        }
        override fun onAddPhoto() {
          photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        override fun onTransformPhoto() {
          if (layers.find { it.id == activeLayerId }?.type == LayerType.IMAGE) {
            isImageEditMode = true
          } else {
            Toast.makeText(context, "প্রথমে একটি ছবি লেয়ার নির্বাচন করুন", Toast.LENGTH_SHORT).show()
          }
        }
        override fun onSaveDraftNow() { saveCurrentDraft(true) }
        override fun onSavePng() {
          coroutineScope.launch {
            GalleryExporter.saveCanvasAsPhoto(
              context = context,
              layers = layers,
              paperWidth = currentCanvasSize.width.toInt(),
              paperHeight = currentCanvasSize.height.toInt(),
              canvasColor = canvasBackgroundColor,
              canvasBgImage = canvasBackgroundImage
            )
          }
        }
        override fun onOpenDraftGallery() { saveCurrentDraft(false); isDraftGalleryOpen = true }
        override fun onOpenUndoHistory() { showUndoHistoryDialog = true }
        override fun onOpenCreatorStudio() { saveCurrentDraft(false); currentDestination = AppDestination.CREATOR }
        override fun onResetCanvas() { showCanvasResetConfirmDialog = true }
        override fun onClearLayer() { showClearLayerConfirmDialog = true }
        override fun onDismiss() { isToolsMenuOpen = false }
        override fun onSelectFillTool(tool: ActiveCanvasTool) {
          activeCanvasTool = tool
          isEraser = (tool == ActiveCanvasTool.ERASER || tool == ActiveCanvasTool.VISIBLE_ERASER)
          isPanMode = false; isImageEditMode = false; isEyedropperMode = false
          Toast.makeText(context, "${tool.labelBn} চালু হয়েছে", Toast.LENGTH_SHORT).show()
        }
        override fun onOpenFloodFillSettings() { isFloodFillSheetOpen = true }
        override fun onOpenGradientSettings() { isGradientSheetOpen = true }
        override fun onSelectGuideType(guideType: GuideType) {
          guideState = guideState.ensureInitialized(currentCanvasSize.width, currentCanvasSize.height).copy(
            activeType = guideType,
            isVisible = true
          )
          if (guideType != GuideType.NONE) {
            isPanMode = false; isImageEditMode = false
            Toast.makeText(context, "${guideType.labelBn} চালু হয়েছে", Toast.LENGTH_SHORT).show()
          }
        }
        override fun onTogglePredictiveStroke(enabled: Boolean) {
          predictiveStrokeEnabled = enabled
          StudioPreferences.savePredictiveStrokeEnabled(context, enabled)
        }
        override fun onOpenCanvasCrop() { showCanvasCropDialog = true }
        override fun onOpenCanvasResize() { showCanvasResizeSheet = true }
        override fun onOpenSketchScanner() { showSketchScanDialog = true }
        override fun onOpenExportMenu() { exportMenuDraftTarget = null; isExportMenuOpen = true }
        override fun onTogglePinTool(toolId: String) {
          val current = uiCustomization.pinnedMoreTools
          val next = if (toolId in current) {
            Toast.makeText(context, "প্রিয় টুল থেকে সরানো হয়েছে", Toast.LENGTH_SHORT).show()
            current - toolId
          } else if (current.size >= 6) {
            Toast.makeText(context, "সর্বোচ্চ ৬টি প্রিয় টুল পিন করা যায়", Toast.LENGTH_SHORT).show()
            current
          } else {
            Toast.makeText(context, "প্রিয় টুলে পিন হয়েছে", Toast.LENGTH_SHORT).show()
            current + toolId
          }
          if (next != current) {
            val updated = uiCustomization.copy(pinnedMoreTools = next)
            uiCustomization = updated
            StudioPreferences.saveUiCustomization(context, updated)
          }
        }
        override fun onOpenTakes() {
          if (appendSession == null) saveCurrentDraft(false)
          refreshDraftTakes(true)
          isTakesSheetOpen = true
        }
      }
    }
    com.example.ui.MainMoreToolsSheetHost(
      isOpen = isToolsMenuOpen,
      isPanMode = isPanMode,
      isCanvasFlipped = isCanvasFlipped,
      isSelectionActive = selectionMode != com.example.ui.SelectionMode.OFF,
      isGridActive = artistGridConfig.type != com.example.model.ProportionGridType.OFF,
      symmetryMode = symmetryMode,
      isTracingTextActive = layers.any { it.type == LayerType.TEXT && it.visible },
      hasActiveImageLayer = activeLayer?.type == LayerType.IMAGE,
      activeCanvasTool = activeCanvasTool,
      activeGuideType = guideState.activeType,
      predictiveStrokeEnabled = predictiveStrokeEnabled,
      pinnedToolIds = uiCustomization.pinnedMoreTools,
      callbacks = moreToolsCallbacks
    )

    // Flood Fill Settings Sheet ("বালতি ভরাট সেটিংস")
    if (isFloodFillSheetOpen) {
      FloodFillSettingsSheet(
        config = floodFillConfig,
        onChange = { floodFillConfig = it },
        onDismiss = { isFloodFillSheetOpen = false }
      )
    }

    // Gradient Fill Settings Sheet ("গ্রেডিয়েন্ট সেটিংস")
    if (isGradientSheetOpen) {
      GradientFillSettingsSheet(
        config = gradientFillConfig,
        currentBrushColor = brushColor,
        favorites = favoriteGradients,
        onChange = { gradientFillConfig = it },
        onPickStopColor = { slot ->
          gradientStopColorPickerSlot = slot
          isColorWheelOpen = true
        },
        onSaveFavorite = {
          if (favoriteGradients.size >= CustomBrushManager.MAX_FAVORITE_GRADIENTS) {
            Toast.makeText(context, "সর্বোচ্চ ৮টি প্রিয় গ্রেডিয়েন্ট রাখা যায়", Toast.LENGTH_SHORT).show()
          } else {
            val next = favoriteGradients + FavoriteGradientPreset(
              name = "গ্রেডিয়েন্ট ${com.example.ui.toBanglaDigits(favoriteGradients.size + 1)}",
              config = gradientFillConfig
            )
            favoriteGradients = next
            CustomBrushManager.saveFavoriteGradients(context, next)
            Toast.makeText(context, "প্রিয় গ্রেডিয়েন্টে সেভ হয়েছে", Toast.LENGTH_SHORT).show()
          }
        },
        onApplyFavorite = { preset ->
          gradientFillConfig = preset.config
          activeCanvasTool = ActiveCanvasTool.GRADIENT_FILL
          isEraser = false
          Toast.makeText(context, "গ্রেডিয়েন্ট নির্বাচন করা হয়েছে", Toast.LENGTH_SHORT).show()
        },
        onDeleteFavorite = { preset ->
          val next = favoriteGradients.filterNot { it.id == preset.id }
          favoriteGradients = next
          CustomBrushManager.saveFavoriteGradients(context, next)
        },
        onDismiss = { isGradientSheetOpen = false }
      )
    }

    // Phase 2 Modals Host (extracted to keep SketchbookAppScreen under JVM 64KB limit)
    com.example.ui.Phase2ModalsHost(
      layers = layers.toList(),
      canvasSize = currentCanvasSize,
      canvasBackgroundColor = canvasBackgroundColor,
      paperTexture = paperTexture,
      canvasRevision = canvasRevision,
      guideState = guideState,
      recordedStrokes = recordedStrokesForTarget.toList(),
      timelineEvents = timelineEvents.toList(),
      isLiveRecording = isLiveRecording,
      adjustmentTargetLayerId = adjustmentTargetLayerId,
      showCanvasCropDialog = showCanvasCropDialog,
      showCanvasResizeSheet = showCanvasResizeSheet,
      showSketchScanDialog = showSketchScanDialog,
      isApplyingCanvasOp = isApplyingCanvasOp,
      coroutineScope = coroutineScope,
      captureFullSnapshot = captureFullSnapshot,
      onApplyLayerAdjustment = { targetId, newParams, prevParams, before ->
        val idx = layers.indexOfFirst { it.id == targetId }
        if (idx >= 0) {
          layers[idx] = layers[idx].copy(adjustment = newParams)
          if (isLiveRecording) {
            timelineEvents.add(
              TimelineLayerEvent(
                type = TimelineLayerEventType.LAYER_ADJUSTMENT,
                layerId = targetId,
                timestampMs = nextTimelineEventTs(),
                durationMs = 400L,
                adjustment = newParams,
                previousAdjustment = prevParams
              )
            )
          }
          pushFullSnapshotUndo(before, captureFullSnapshot(), "লেয়ার সাজানো")
          canvasRevision++
        }
      },
      onDismissLayerAdjustment = { adjustmentTargetLayerId = null },
      onSetApplyingCanvasOp = { isApplyingCanvasOp = it },
      onApplyCanvasTransformResult = { result, before, labelBn, toastBn ->
        layers.clear()
        layers.addAll(result.layers)
        recordedStrokesForTarget.clear()
        recordedStrokesForTarget.addAll(result.recordedStrokes)
        timelineEvents.clear()
        timelineEvents.addAll(result.timelineEvents)
        currentCanvasSize = result.canvasSize
        guideState = result.guideState
        canvasBackgroundImage = layers.find { it.type == LayerType.BACKGROUND }?.backgroundImageBitmap
        pushFullSnapshotUndo(before, captureFullSnapshot(), labelBn)
        canvasRevision++
        fitCanvasToViewport(currentCanvasSize)
        Toast.makeText(context, toastBn, Toast.LENGTH_SHORT).show()
      },
      onDismissCanvasCrop = { showCanvasCropDialog = false },
      onDismissCanvasResize = { showCanvasResizeSheet = false },
      onImportScannedLayer = { scannedBmp, layerName, role, before ->
        val isRef = role == ScanImportRole.TRACING_REFERENCE
        if (currentDestination == AppDestination.HOME) {
          currentDestination = AppDestination.DRAW
        }
        val newLayer = Layer(
          name = layerName.trim().ifBlank { "স্ক্যান" },
          type = LayerType.IMAGE,
          opacity = if (isRef) 0.55f else 1.0f,
          imageBitmap = scannedBmp.asImageBitmap(),
          imageOriginalWidth = scannedBmp.width.toFloat(),
          imageOriginalHeight = scannedBmp.height.toFloat(),
          imageScale = 1.0f,
          isScannedLayer = true,
          isTracingReference = isRef,
          includeRefInExport = false,
          addedAtMs = System.currentTimeMillis()
        )
        layers.add(0, newLayer)
        activeLayerId = newLayer.id
        isImageEditMode = true
        isPanMode = false
        if (isLiveRecording) {
          timelineEvents.add(
            TimelineLayerEvent(
              type = TimelineLayerEventType.SCAN_REVEAL,
              layerId = newLayer.id,
              timestampMs = nextTimelineEventTs()
            )
          )
        }
        pushFullSnapshotUndo(before, captureFullSnapshot(), "স্ক্যান লেয়ার যোগ")
        canvasRevision++
        Toast.makeText(
          context,
          if (isRef) "ট্রেসিং রেফারেন্স হিসেবে '${newLayer.name}' যোগ হয়েছে" else "স্ক্যান করা '${newLayer.name}' লেয়ার যোগ হয়েছে",
          Toast.LENGTH_SHORT
        ).show()
      },
      onDismissSketchScanner = { showSketchScanDialog = false }
    )

    // Phase 3 Modals Host (Export Format Menu + Album PDF Builder)
    Phase3ModalsHost(
      context = context,
      draftRepository = draftRepository,
      allDrafts = savedDrafts,
      isExportMenuOpen = isExportMenuOpen,
      exportMenuDraftTarget = exportMenuDraftTarget,
      liveTitle = currentDraftTitle,
      liveLayers = layers.toList(),
      liveCanvasSize = currentCanvasSize,
      liveCanvasBgColor = canvasBackgroundColor,
      isAlbumPdfOpen = isAlbumPdfOpen,
      onDismissExportMenu = {
        isExportMenuOpen = false
      },
      onOpenAlbumPdfFromMenu = {
        isAlbumPdfOpen = true
      },
      onDismissAlbumPdf = {
        isAlbumPdfOpen = false
      },
      onToastMessage = { msg ->
        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
      }
    )

    // Color Quick Sheet ("রঙ" + Phase 3A palettes/extract/harmonies)
    if (isColorQuickSheetOpen) {
      com.example.ui.Phase3ColorQuickSheetHost(
        layers = layers.toList(),
        canvasRevision = canvasRevision,
        currentColor = brushColor,
        recentColors = recentColors.toList(),
        isEyedropperActive = isEyedropperMode,
        palettes = colorPalettes,
        onSelectColor = { c ->
          brushColor = c
          recordRecentColor(c)
          isEraser = false
          isPanMode = false
        },
        onToggleEyedropper = {
          isEyedropperMode = !isEyedropperMode
          if (isEyedropperMode) {
            isPanMode = false
            isEraser = false
            isImageEditMode = false
          }
        },
        onOpenFullColorWheel = { isColorWheelOpen = true },
        onUpdatePalettes = { updated ->
          colorPalettes = updated
          ColorPaletteManager.saveUserPalettes(context, updated)
        },
        onDismiss = { isColorQuickSheetOpen = false }
      )
    }

    // Quick sheets, Draft rename, Symmetry, Grid & Paper dialogs (extracted to reduce SketchbookAppScreen bytecode)
    PaperAndQuickControlsHost(
      context = context,
      isSizeQuickSheetOpen = isSizeQuickSheetOpen,
      brushSize = brushSize,
      brushOpacity = brushOpacity,
      stabilizerStrength = stabilizerStrength,
      onUpdateSize = { brushSize = it },
      onUpdateOpacity = { brushOpacity = it },
      onUpdateStabilizer = { stabilizerStrength = it },
      onDismissSizeQuickSheet = { isSizeQuickSheetOpen = false },
      isEraserQuickSheetOpen = isEraserQuickSheetOpen,
      onOpenClearLayerConfirm = { showClearLayerConfirmDialog = true },
      onDismissEraserQuickSheet = { isEraserQuickSheetOpen = false },
      isDraftRenameDialogOpen = isDraftRenameDialogOpen,
      draftRenameInput = draftRenameInput,
      onDraftRenameInputChange = { draftRenameInput = it },
      onConfirmDraftRename = { trimmed ->
        if (trimmed.isNotEmpty()) {
          currentDraftTitle = trimmed
          saveCurrentDraft(false)
        }
        isDraftRenameDialogOpen = false
      },
      onDismissDraftRename = { isDraftRenameDialogOpen = false },
      isSymmetryStabilizerDialogOpen = isSymmetryStabilizerDialogOpen,
      symmetryMode = symmetryMode,
      onSelectSymmetry = { symmetryMode = it },
      onDismissSymmetry = { isSymmetryStabilizerDialogOpen = false },
      isArtistGridDialogOpen = isArtistGridDialogOpen,
      artistGridConfig = artistGridConfig,
      onUpdateArtistGridConfig = {
        artistGridConfig = it
        canvasRevision++
      },
      onDismissArtistGrid = { isArtistGridDialogOpen = false },
      isPaperTextureDialogOpen = isPaperTextureDialogOpen,
      paperTexture = paperTexture,
      paperFormat = paperFormat,
      paperFrameStyle = paperFrameStyle,
      layers = layers,
      currentCanvasSize = currentCanvasSize,
      onSelectPaperTexture = { tex ->
        paperTexture = tex
        val bgLayer = layers.find { l -> l.type == LayerType.BACKGROUND }
        if (bgLayer != null) {
          bgLayer.paperTexture = tex
          tex.suggestedTintHex?.let { tintHex ->
            val tinted = Color(tintHex)
            canvasBackgroundColor = tinted
            bgLayer.backgroundColor = tinted
          }
        } else {
          tex.suggestedTintHex?.let { tintHex ->
            canvasBackgroundColor = Color(tintHex)
          }
        }
        canvasRevision++
      },
      onSelectPaperFormat = { preset, newSize ->
        paperFormat = preset
        currentCanvasSize = newSize
        fitCanvasToViewport(newSize)
        canvasRevision++
      },
      onSelectPaperFrame = { frame ->
        paperFrameStyle = frame
        com.example.ui.StudioSceneRenderer.activePaperFrameStyle = frame
        canvasRevision++
      },
      onDismissPaperTexture = { isPaperTextureDialogOpen = false }
    )

    com.example.ui.BoardClassModalsHost(
      draftId = currentDraftId,
      activeTakeId = appendSession?.takeId ?: activeExportTakeContext?.takeId,
      boardConfig = boardConfig,
      currentCanvasStrokes = activeLayer?.strokes?.toList() ?: emptyList(),
      showTemplatePicker = showBoardTemplatePicker,
      showPageManager = showBoardPageManager,
      showVoiceStudio = showBoardVoiceStudio,
      showTitleEditor = showBoardTitleEditor,
      onDismissTemplatePicker = { showBoardTemplatePicker = false },
      onStartBoardClass = { template, seriesTitle ->
        val boardSize = CanvasSize("বোর্ড ক্লাস (9:16)", 1080f, 1920f, "1080 × 1920 (9:16)")
        startFreshCanvasWithSize(boardSize, template.displayName)
        val bgCol = Color(template.boardSurfaceColorArgb)
        canvasBackgroundColor = bgCol
        layers.find { it.type == LayerType.BACKGROUND }?.backgroundColor = bgCol
        val defaultBrush = PencilPalette.getGrade(template.defaultBrushName)
        activePencil = defaultBrush
        brushColor = Color(template.defaultInkColorArgb)
        brushSize = if (template == com.example.model.BoardTemplateType.BLACKBOARD) 10f else 8f
        isEraser = false
        activeCanvasTool = ActiveCanvasTool.BRUSH
        boardConfig = com.example.model.BoardLessonConfig(
          template = template,
          seriesTitle = seriesTitle,
          showBookNameProp = false,
          showHand = StudioPreferences.loadBoardShowHand(context),
          showSubtitles = StudioPreferences.loadBoardShowSubtitles(context),
          subtitleSize = StudioPreferences.loadBoardSubtitleSize(context),
          highlightCurrentWord = StudioPreferences.loadBoardHighlightWord(context),
          pages = listOf(
            com.example.model.BoardPage(
              label = "পেজ ১",
              strokes = emptyList(),
              backgroundColorArgb = template.boardSurfaceColorArgb
            )
          ),
          activePageIndex = 0
        )
        currentDestination = AppDestination.DRAW
        saveCurrentDraft(false)
        Toast.makeText(context, "${template.displayName} প্রস্তুত — লেখা শুরু করুন", Toast.LENGTH_SHORT).show()
      },
      onDismissPageManager = { showBoardPageManager = false },
      onDismissVoiceStudio = { showBoardVoiceStudio = false },
      onDismissTitleEditor = { showBoardTitleEditor = false },
      onUpdateBoardConfig = { updated, syncStrokes ->
        boardConfig = updated
        if (syncStrokes != null) {
          activeLayer?.let { l ->
            l.strokes.clear()
            l.strokes.addAll(syncStrokes)
          }
          canvasRevision++
        }
        saveCurrentDraft(false)
      }
    )

    // Brush Library, Custom Brush Editor & Color Wheel modals (delegated to own class file)
    val brushColorCallbacks = remember {
      object : com.example.ui.BrushColorModalsCallbacks {
        override fun onToggleFavorite(code: String) {
          favoriteBrushCodes = CustomBrushManager.toggleFavorite(context, code)
        }
        override fun onSelectFillTool(tool: ActiveCanvasTool) {
          activeCanvasTool = tool; isEraser = false; isPanMode = false; isImageEditMode = false; isEyedropperMode = false
        }
        override fun onCreateCustomBrush() {
          val baseSnap = customBrushes.firstOrNull { it.id == activePencil.code }?.params
            ?: BrushParamSnapshot.fromGrade(activePencil)
          editingCustomBrush = CustomBrushPreset(
            name = "${activePencil.name.substringBefore(" (").take(18)} কাস্টম",
            baseGradeCode = activePencil.code,
            params = baseSnap.copy(isCustomBrush = true)
          )
          editingCustomBrushExists = false; isBrushLibraryOpen = false; isCustomBrushEditorOpen = true
        }
        override fun onEditCustomBrush(preset: CustomBrushPreset) {
          editingCustomBrush = preset; editingCustomBrushExists = true; isBrushLibraryOpen = false; isCustomBrushEditorOpen = true
        }
        override fun onDuplicateCustomBrush(preset: CustomBrushPreset) {
          val copy = preset.copy(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            name = "${preset.name} (কপি)",
            params = preset.params.copy(isCustomBrush = true, customBrushName = "${preset.name} (কপি)")
          )
          val next = customBrushes + copy
          customBrushes = next
          CustomBrushManager.saveCustomBrushes(context, next)
          Toast.makeText(context, "ব্রাশ কপি তৈরি হয়েছে", Toast.LENGTH_SHORT).show()
        }
        override fun onDeleteCustomBrush(preset: CustomBrushPreset) {
          val next = customBrushes.filterNot { it.id == preset.id }
          customBrushes = next
          CustomBrushManager.saveCustomBrushes(context, next)
          if (activePencil.code == preset.id) activePencil = PencilPalette.getGrade("2B")
          Toast.makeText(context, "কাস্টম ব্রাশ মুছে ফেলা হয়েছে", Toast.LENGTH_SHORT).show()
        }
        override fun onExportCustomBrushes() { exportBrushesLauncher.launch("akibuki_brushes.json") }
        override fun onImportCustomBrushes() { importBrushesLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
        override fun onSelectPencil(pencil: com.example.model.PencilGrade) {
          activeCanvasTool = if (pencil.isEraser) ActiveCanvasTool.ERASER else ActiveCanvasTool.BRUSH
          if (pencil.isEraser) {
            isEraser = true; brushSize = 18f
          } else {
            isEraser = false; activePencil = pencil; brushColor = pencil.graphiteColor; brushSize = pencil.baseWidth
            recentBrushCodes = CustomBrushManager.recordRecent(context, pencil.code)
          }
        }
        override fun onUpdateSize(size: Float) { brushSize = size }
        override fun onUpdateOpacity(opacity: Float) { brushOpacity = opacity }
        override fun onUpdatePencilPhysics(tuned: com.example.model.PencilGrade) { activePencil = tuned }
        override fun onOpenColorWheelFromBrushLibrary() { isBrushLibraryOpen = false; isColorWheelOpen = true }
        override fun onDismissBrushLibrary() { isBrushLibraryOpen = false }
        override fun onSaveCustomBrush(saved: CustomBrushPreset) {
          val next = if (editingCustomBrushExists) customBrushes.map { if (it.id == saved.id) saved else it } else customBrushes + saved
          customBrushes = next
          CustomBrushManager.saveCustomBrushes(context, next)
          activePencil = saved.toPencilGrade(); brushSize = saved.params.baseWidth
          activeCanvasTool = ActiveCanvasTool.BRUSH; isEraser = false
          recentBrushCodes = CustomBrushManager.recordRecent(context, saved.id)
          isCustomBrushEditorOpen = false
          Toast.makeText(context, "“${saved.name}” সংরক্ষিত হয়েছে", Toast.LENGTH_SHORT).show()
        }
        override fun onDuplicateFromEditor(dup: CustomBrushPreset) {
          val next = customBrushes + dup
          customBrushes = next
          CustomBrushManager.saveCustomBrushes(context, next)
          activePencil = dup.toPencilGrade()
          recentBrushCodes = CustomBrushManager.recordRecent(context, dup.id)
          isCustomBrushEditorOpen = false
          Toast.makeText(context, "কপি ব্রাশ সংরক্ষিত হয়েছে", Toast.LENGTH_SHORT).show()
        }
        override fun onDeleteFromEditor(doomed: CustomBrushPreset) {
          val next = customBrushes.filterNot { it.id == doomed.id }
          customBrushes = next
          CustomBrushManager.saveCustomBrushes(context, next)
          if (activePencil.code == doomed.id) activePencil = PencilPalette.getGrade("2B")
          isCustomBrushEditorOpen = false
          Toast.makeText(context, "“${doomed.name}” মুছে ফেলা হয়েছে", Toast.LENGTH_SHORT).show()
        }
        override fun onDismissCustomBrushEditor() { isCustomBrushEditorOpen = false }
        override fun onSelectWheelColor(color: Color, stopSlot: Int?) {
          when (stopSlot) {
            0 -> gradientFillConfig = gradientFillConfig.copy(startColorArgb = color.toArgb())
            1 -> gradientFillConfig = gradientFillConfig.copy(middleColorArgb = color.toArgb())
            2 -> gradientFillConfig = gradientFillConfig.copy(endColorArgb = color.toArgb())
            else -> { brushColor = color; recordRecentColor(color); isEraser = false }
          }
          gradientStopColorPickerSlot = null
        }
        override fun onDismissColorWheel() { gradientStopColorPickerSlot = null; isColorWheelOpen = false }
      }
    }
    com.example.ui.MainBrushColorModalsHost(
      isBrushLibraryOpen = isBrushLibraryOpen,
      isCustomBrushEditorOpen = isCustomBrushEditorOpen,
      editingCustomBrush = editingCustomBrush,
      editingCustomBrushExists = editingCustomBrushExists,
      isColorWheelOpen = isColorWheelOpen,
      gradientStopColorPickerSlot = gradientStopColorPickerSlot,
      gradientFillConfig = gradientFillConfig,
      activePencil = activePencil,
      brushSize = brushSize,
      brushOpacity = brushOpacity,
      brushColor = brushColor,
      isEraser = isEraser,
      paperTexture = paperTexture,
      favoriteBrushCodes = favoriteBrushCodes,
      recentBrushCodes = recentBrushCodes,
      customBrushes = customBrushes,
      activeCanvasTool = activeCanvasTool,
      recentColors = recentColors.toList(),
      callbacks = brushColorCallbacks
    )

    val takesCallbacks = remember {
      object : TakesSectionCallbacks {
        override fun onSetTakesSheetOpen(open: Boolean) { isTakesSheetOpen = open }
        override fun onSetAppendSafetyTarget(target: RecordingTakePayload?) { pendingAppendSafetyTarget = target }
        override fun onSetAppendGapTarget(target: RecordingTakePayload?) { pendingAppendGapTarget = target }
        override fun onSetActiveExportTakeContext(ctx: ActiveExportTakeContext?) { activeExportTakeContext = ctx }
        override fun onSetAppendSession(session: AppendSessionState?) { appendSession = session }
        override fun onOpenCreator() { currentDestination = AppDestination.CREATOR }
      }
    }
    TakesSectionHost(
      context = context,
      coroutineScope = coroutineScope,
      takeRepository = takeRepository,
      currentDraftId = currentDraftId,
      currentDraftTitle = currentDraftTitle,
      takes = draftTakes.toList(),
      isTakesSheetOpen = isTakesSheetOpen,
      appendSession = appendSession,
      activeExportTakeContext = activeExportTakeContext,
      pendingAppendSafetyTarget = pendingAppendSafetyTarget,
      pendingAppendGapTarget = pendingAppendGapTarget,
      refreshDraftTakes = refreshDraftTakes,
      startAppendSession = startAppendSession,
      callbacks = takesCallbacks
    )

    com.example.ui.CanvasBackWarningHost(
      pendingReason = pendingLeaveReason,
      pendingAction = pendingLeaveAction,
      recordedStrokesCount = recordedStrokesForTarget.size,
      recordingElapsedSeconds = recordingElapsedSeconds,
      onClearPending = {
        pendingLeaveReason = null
        pendingLeaveAction = null
      },
      onSaveAndExecute = { actionAfter ->
        when {
          appendSession != null -> {
            finishAppendSession()
            saveCurrentDraftWithCallback(false) { performLeaveAction(actionAfter) }
          }
          isLiveRecording -> stopRecordingSaveTakeAndThen {
            saveCurrentDraftWithCallback(false) { performLeaveAction(actionAfter) }
          }
          else -> saveCurrentDraftWithCallback(false) { performLeaveAction(actionAfter) }
        }
      },
      onDiscardAndExecute = { actionAfter ->
        if (appendSession != null) cancelAppendSession()
        else if (isLiveRecording) {
          isLiveRecording = false; recordedStrokesForTarget.clear(); recordingElapsedSeconds = 0
        }
        performLeaveAction(actionAfter)
      }
    )

    ConfirmAndHistoryDialogsHost(
      showRecordStopConfirmDialog = showRecordStopConfirmDialog,
      recTargetLayerName = recTargetLayer?.name ?: "লেয়ার",
      recordedStrokesCount = recordedStrokesForTarget.size,
      recordingElapsedSeconds = recordingElapsedSeconds,
      onDismissRecordStop = { showRecordStopConfirmDialog = false },
      onOpenCreatorFromRecordStop = {
        showRecordStopConfirmDialog = false
        stopRecordingSaveTakeAndThen { saveCurrentDraft(false) }
        currentDestination = AppDestination.CREATOR
      },
      onSaveAndStopRecording = {
        showRecordStopConfirmDialog = false
        isLiveRecording = false
        saveNewTakeFromCurrentRecording { savedMeta ->
          recordingElapsedSeconds = 0
          if (savedMeta != null) {
            recordedStrokesForTarget.clear()
            Toast.makeText(context, "${savedMeta.name} সেভ হয়েছে", Toast.LENGTH_SHORT).show()
          } else {
            Toast.makeText(context, "কোনো স্ট্রোক নেই—খালি টেক সেভ হয়নি", Toast.LENGTH_SHORT).show()
          }
        }
      },
      onDiscardRecording = {
        showRecordStopConfirmDialog = false
        isLiveRecording = false
        recordedStrokesForTarget.clear()
        recordingElapsedSeconds = 0
        Toast.makeText(context, "রেকর্ডিং বাতিল করা হয়েছে", Toast.LENGTH_SHORT).show()
      },
      showCanvasResetConfirmDialog = showCanvasResetConfirmDialog,
      onDismissCanvasReset = { showCanvasResetConfirmDialog = false },
      onConfirmCanvasReset = {
        showCanvasResetConfirmDialog = false
        if (appendSession != null) {
          Toast.makeText(context, "আগে উপরের ব্যানারে 'সম্পন্ন' বা 'বাতিল' ট্যাপ করুন", Toast.LENGTH_SHORT).show()
        } else {
          undoStack.clear()
          redoStack.clear()
          recordedStrokesForTarget.clear()
          recordingElapsedSeconds = 0
          isLiveRecording = false
          Toast.makeText(context, "ইতিহাস ও রেকর্ডিং রিসেট করা হয়েছে", Toast.LENGTH_SHORT).show()
        }
      },
      showClearLayerConfirmDialog = showClearLayerConfirmDialog,
      activeLayerName = activeLayer?.name ?: "লেয়ার",
      onDismissClearLayer = { showClearLayerConfirmDialog = false },
      onConfirmClearLayer = {
        showClearLayerConfirmDialog = false
        if (appendSession != null) {
          Toast.makeText(context, "টেক যোগ করার সময় লেয়ার পরিষ্কার করা যাবে না", Toast.LENGTH_SHORT).show()
        } else {
          activeLayer?.strokes?.clear()
          canvasRevision++
          Toast.makeText(context, "লেয়ার পরিষ্কার করা হয়েছে", Toast.LENGTH_SHORT).show()
        }
      },
      showUndoHistoryDialog = showUndoHistoryDialog,
      onDismissUndoHistory = { showUndoHistoryDialog = false },
      onUndoSingle = {
        performUndo()
        showUndoHistoryDialog = false
      },
      onUndoMultiple = { count ->
        performUndoMultiple(count)
        showUndoHistoryDialog = false
      },
      onUndoAllActiveLayer = {
        performUndoAllOnActiveLayer()
        showUndoHistoryDialog = false
      },
      isDraftGalleryOpen = isDraftGalleryOpen,
      savedDrafts = savedDrafts,
      currentDraftId = currentDraftId,
      lastAutoSaveLabel = lastAutoSaveLabel,
      onSaveDraftNow = { saveCurrentDraft(true) },
      onNewCanvas = { startFreshCanvas() },
      onOpenDraft = { draft -> loadDraftIntoStudio(draft.id) },
      onRenameDraft = { draft, newTitle ->
        coroutineScope.launch {
          draftRepository.renameDraft(draft.id, newTitle)
          if (draft.id == currentDraftId) currentDraftTitle = newTitle.trim().ifBlank { "Sketch Draft" }
        }
      },
      onDuplicateDraft = { draft ->
        coroutineScope.launch {
          saveCurrentDraft(false)
          draftRepository.duplicateDraft(draft.id)
          Toast.makeText(context, "ড্রাফট কপি হয়েছে / Duplicated", Toast.LENGTH_SHORT).show()
        }
      },
      onDeleteDraft = { draft ->
        coroutineScope.launch {
          draftRepository.deleteDraft(draft.id)
          if (draft.id == currentDraftId) {
            startFreshCanvas()
          }
        }
      },
      onDismissDraftGallery = { isDraftGalleryOpen = false },
      isSettingsSheetOpen = isSettingsSheetOpen,
      isLiveCanvasSoundEnabled = isLiveCanvasSoundEnabled,
      currentCanvasSummary = "${currentCanvasSize.name} • ${paperTexture.title}",
      exportedVideosCount = exportedVideos.size,
      onToggleLiveSound = { enabled ->
        isLiveCanvasSoundEnabled = enabled
        StudioPreferences.saveLiveCanvasSoundEnabled(context, enabled)
      },
      onOpenDraftsFromSettings = {
        saveCurrentDraft(false)
        isDraftGalleryOpen = true
      },
      onOpenPaperSettings = { isPaperTextureDialogOpen = true },
      onOpenCreatorFromSettings = { currentDestination = AppDestination.CREATOR },
      onDismissSettings = { isSettingsSheetOpen = false },
      onExportDraft = { draft ->
        exportMenuDraftTarget = draft
        isExportMenuOpen = true
      },
      gestureSettings = gestureSettings,
      onUpdateGestureSettings = { updated ->
        gestureSettings = updated
        StudioPreferences.saveGestureSettings(context, updated)
      },
      uiCustomization = uiCustomization,
      onUpdateUiCustomization = { updated ->
        uiCustomization = updated
        StudioPreferences.saveUiCustomization(context, updated)
      },
      onAfterSettingsRestored = {
        reloadRestoredSettings(
          context = context,
          onLiveSound = { isLiveCanvasSoundEnabled = it },
          onPredictive = { predictiveStrokeEnabled = it },
          onFavBrushes = { favoriteBrushCodes = it },
          onRecentBrushes = { recentBrushCodes = it },
          onCustomBrushes = { customBrushes = it },
          onFavGradients = { favoriteGradients = it },
          onPalettes = { colorPalettes = it },
          onGestures = { gestureSettings = it },
          onUiCustom = { uiCustomization = it },
          recentColors = recentColors
        )
      }
    )
  }
  }
}

@Composable
private fun ConfirmAndHistoryDialogsHost(
  showRecordStopConfirmDialog: Boolean,
  recTargetLayerName: String,
  recordedStrokesCount: Int,
  recordingElapsedSeconds: Int,
  onDismissRecordStop: () -> Unit,
  onOpenCreatorFromRecordStop: () -> Unit,
  onSaveAndStopRecording: (() -> Unit)? = null,
  onDiscardRecording: () -> Unit,
  showCanvasResetConfirmDialog: Boolean,
  onDismissCanvasReset: () -> Unit,
  onConfirmCanvasReset: () -> Unit,
  showClearLayerConfirmDialog: Boolean,
  activeLayerName: String,
  onDismissClearLayer: () -> Unit,
  onConfirmClearLayer: () -> Unit,
  showUndoHistoryDialog: Boolean,
  onDismissUndoHistory: () -> Unit,
  onUndoSingle: () -> Unit,
  onUndoMultiple: (Int) -> Unit,
  onUndoAllActiveLayer: () -> Unit,
  isDraftGalleryOpen: Boolean,
  savedDrafts: List<com.example.data.DraftEntity>,
  currentDraftId: String,
  lastAutoSaveLabel: String,
  onSaveDraftNow: () -> Unit,
  onNewCanvas: () -> Unit,
  onOpenDraft: (com.example.data.DraftEntity) -> Unit,
  onRenameDraft: (com.example.data.DraftEntity, String) -> Unit,
  onDuplicateDraft: (com.example.data.DraftEntity) -> Unit,
  onDeleteDraft: (com.example.data.DraftEntity) -> Unit,
  onDismissDraftGallery: () -> Unit,
  isSettingsSheetOpen: Boolean,
  isLiveCanvasSoundEnabled: Boolean,
  currentCanvasSummary: String,
  exportedVideosCount: Int,
  onToggleLiveSound: (Boolean) -> Unit,
  onOpenDraftsFromSettings: () -> Unit,
  onOpenPaperSettings: () -> Unit,
  onOpenCreatorFromSettings: () -> Unit,
  onDismissSettings: () -> Unit,
  onExportDraft: (com.example.data.DraftEntity) -> Unit = {},
  gestureSettings: GestureSettings = GestureSettings(),
  onUpdateGestureSettings: (GestureSettings) -> Unit = {},
  uiCustomization: UiCustomizationSettings = UiCustomizationSettings(),
  onUpdateUiCustomization: (UiCustomizationSettings) -> Unit = {},
  onAfterSettingsRestored: () -> Unit = {}
) {
  // 1. Safety Modal: Stop / Save Take / Discard Recording Warning
  if (showRecordStopConfirmDialog) {
    AlertDialog(
      onDismissRequest = onDismissRecordStop,
      containerColor = AkibukiColors.LightSurface,
      shape = AkibukiRadii.Card,
      title = {
        Text(
          text = "রেকর্ডিং নিয়ন্ত্রণ",
          fontFamily = HindSiliguri,
          fontWeight = FontWeight.Bold,
          fontSize = 17.sp,
          color = AkibukiColors.LightInk
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "“$recTargetLayerName” লেয়ারের ${com.example.ui.toBanglaDigits(recordedStrokesCount)}টি স্ট্রোক রেকর্ড করা হয়েছে (${com.example.ui.toBanglaDigits(recordingElapsedSeconds)} সেকেন্ড)।",
            fontFamily = HindSiliguri,
            fontSize = 14.sp,
            color = AkibukiColors.LightSecondary
          )
          Button(
            onClick = onOpenCreatorFromRecordStop,
            colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
            shape = AkibukiRadii.Button,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("record_stop_preview_btn")
          ) {
            Text("প্রিভিউ ও ভিডিও (টেক সেভ)", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.Bold)
          }
          if (onSaveAndStopRecording != null) {
            OutlinedButton(
              onClick = onSaveAndStopRecording,
              shape = AkibukiRadii.Button,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("record_stop_save_take_btn")
            ) {
              Text("সেভ করে থামুন", fontFamily = HindSiliguri, fontSize = 13.sp, color = AkibukiColors.LightPrimary, fontWeight = FontWeight.Bold)
            }
          }
          Button(
            onClick = onDismissRecordStop,
            colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightAmber),
            shape = AkibukiRadii.Button,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("record_stop_continue_btn")
          ) {
            Text("চালিয়ে যান", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.Bold)
          }
        }
      },
      confirmButton = {},
      dismissButton = {
        TextButton(
          onClick = onDiscardRecording,
          modifier = Modifier.testTag("record_stop_discard_btn")
        ) {
          Text("বাতিল (সেভ হবে না)", fontFamily = HindSiliguri, fontSize = 12.sp, color = AkibukiColors.RecordRed, fontWeight = FontWeight.Bold)
        }
      }
    )
  }

  // 2. Safety Modal: Canvas & History Reset Warning
  if (showCanvasResetConfirmDialog) {
    AlertDialog(
      onDismissRequest = onDismissCanvasReset,
      containerColor = AkibukiColors.LightSurface,
      shape = AkibukiRadii.Card,
      title = {
        Text(
          text = "ক্যানভাস ও ইতিহাস রিসেট",
          fontFamily = HindSiliguri,
          fontWeight = FontWeight.Bold,
          fontSize = 17.sp,
          color = AkibukiColors.LightInk
        )
      },
      text = {
        Text(
          text = "রিসেট করলে সমস্ত আনডু/রিডু ইতিহাস এবং রেকর্ড করা স্ট্রোক মুছে যাবে। আপনি কি নিশ্চিত?",
          fontFamily = HindSiliguri,
          fontSize = 14.sp,
          color = AkibukiColors.LightSecondary
        )
      },
      confirmButton = {
        Button(
          onClick = onConfirmCanvasReset,
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.RecordRed),
          shape = AkibukiRadii.Button
        ) {
          Text("হ্যাঁ, রিসেট করুন", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        OutlinedButton(onClick = onDismissCanvasReset, shape = AkibukiRadii.Button) {
          Text("বাতিল", fontFamily = HindSiliguri, fontSize = 13.sp, color = AkibukiColors.LightInk)
        }
      }
    )
  }

  // 3. Safety Modal: Clear Active Layer Warning
  if (showClearLayerConfirmDialog) {
    AlertDialog(
      onDismissRequest = onDismissClearLayer,
      containerColor = AkibukiColors.LightSurface,
      shape = AkibukiRadii.Card,
      title = {
        Text(
          text = "লেয়ার ড্রয়িং মুছুন",
          fontFamily = HindSiliguri,
          fontWeight = FontWeight.Bold,
          fontSize = 17.sp,
          color = AkibukiColors.LightInk
        )
      },
      text = {
        Text(
          text = "“$activeLayerName” লেয়ারের সব দাগ মুছে যাবে। আপনি কি মুছতে চান?",
          fontFamily = HindSiliguri,
          fontSize = 14.sp,
          color = AkibukiColors.LightSecondary
        )
      },
      confirmButton = {
        Button(
          onClick = onConfirmClearLayer,
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.RecordRed),
          shape = AkibukiRadii.Button
        ) {
          Text("হ্যাঁ, মুছুন", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        OutlinedButton(onClick = onDismissClearLayer, shape = AkibukiRadii.Button) {
          Text("বাতিল", fontFamily = HindSiliguri, fontSize = 13.sp, color = AkibukiColors.LightInk)
        }
      }
    )
  }

  // 4. Undo History Dialog: Multi-step Undo
  if (showUndoHistoryDialog) {
    AlertDialog(
      onDismissRequest = onDismissUndoHistory,
      containerColor = AkibukiColors.LightSurface,
      shape = AkibukiRadii.Card,
      title = {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Undo,
            contentDescription = "ইতিহাস আনডু",
            tint = AkibukiColors.LightPrimary
          )
          Text(
            text = "একাধিক ধাপ আনডু",
            fontFamily = HindSiliguri,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightInk
          )
        }
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "একসাথে কতটি আগের স্ট্রোক মুছতে চান বেছে নিন:",
            fontFamily = HindSiliguri,
            fontSize = 13.sp,
            color = AkibukiColors.LightSecondary
          )
          Button(
            onClick = onUndoSingle,
            modifier = Modifier.fillMaxWidth(),
            shape = AkibukiRadii.Button,
            colors = ButtonDefaults.buttonColors(
              containerColor = AkibukiColors.LightSurfaceSoft,
              contentColor = AkibukiColors.LightInk
            )
          ) {
            Text("আগের ১টি স্ট্রোক মুছুন", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
          }
          listOf(3, 5, 10).forEach { count ->
            Button(
              onClick = { onUndoMultiple(count) },
              modifier = Modifier.fillMaxWidth(),
              shape = AkibukiRadii.Button,
              colors = ButtonDefaults.buttonColors(
                containerColor = AkibukiColors.LightPrimaryContainer,
                contentColor = AkibukiColors.LightPrimary
              )
            ) {
              Text("আগের ${com.example.ui.toBanglaDigits(count)}টি স্ট্রোক মুছুন", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
          }
          OutlinedButton(
            onClick = onUndoAllActiveLayer,
            shape = AkibukiRadii.Button,
            modifier = Modifier.fillMaxWidth()
          ) {
            Text(
              text = "বর্তমান লেয়ারের সব মুছুন",
              fontFamily = HindSiliguri,
              color = AkibukiColors.RecordRed,
              fontWeight = FontWeight.Bold,
              fontSize = 13.sp
            )
          }
        }
      },
      confirmButton = {},
      dismissButton = {
        TextButton(onClick = onDismissUndoHistory) {
          Text("বাতিল", fontFamily = HindSiliguri, fontSize = 13.sp, color = AkibukiColors.LightSecondary)
        }
      }
    )
  }

  // Local Offline Draft Gallery Modal
  if (isDraftGalleryOpen) {
    DraftGalleryDialog(
      drafts = savedDrafts,
      currentDraftId = currentDraftId,
      lastAutoSaveLabel = lastAutoSaveLabel,
      onSaveNow = onSaveDraftNow,
      onNewCanvas = onNewCanvas,
      onOpenDraft = onOpenDraft,
      onRenameDraft = onRenameDraft,
      onDuplicateDraft = onDuplicateDraft,
      onDeleteDraft = onDeleteDraft,
      onDismiss = onDismissDraftGallery,
      onExportDraft = onExportDraft
    )
  }

  // Settings Bottom Sheet ("সেটিংস")
  if (isSettingsSheetOpen) {
    SettingsSheet(
      isLiveSoundEnabled = isLiveCanvasSoundEnabled,
      currentCanvasSummary = currentCanvasSummary,
      draftsCount = savedDrafts.size,
      exportedVideosCount = exportedVideosCount,
      onToggleLiveSound = onToggleLiveSound,
      onOpenDrafts = onOpenDraftsFromSettings,
      onOpenPaperSettings = onOpenPaperSettings,
      onOpenCreator = onOpenCreatorFromSettings,
      onDismiss = onDismissSettings,
      gestureSettings = gestureSettings,
      onUpdateGestureSettings = onUpdateGestureSettings,
      uiCustomization = uiCustomization,
      onUpdateUiCustomization = onUpdateUiCustomization,
      onAfterSettingsRestored = onAfterSettingsRestored
    )
  }
}

@Composable
private fun PaperAndQuickControlsHost(
  context: android.content.Context,
  isSizeQuickSheetOpen: Boolean,
  brushSize: Float,
  brushOpacity: Float,
  stabilizerStrength: com.example.model.StabilizerStrength,
  onUpdateSize: (Float) -> Unit,
  onUpdateOpacity: (Float) -> Unit,
  onUpdateStabilizer: (com.example.model.StabilizerStrength) -> Unit,
  onDismissSizeQuickSheet: () -> Unit,
  isEraserQuickSheetOpen: Boolean,
  onOpenClearLayerConfirm: () -> Unit,
  onDismissEraserQuickSheet: () -> Unit,
  isDraftRenameDialogOpen: Boolean,
  draftRenameInput: String,
  onDraftRenameInputChange: (String) -> Unit,
  onConfirmDraftRename: (String) -> Unit,
  onDismissDraftRename: () -> Unit,
  isSymmetryStabilizerDialogOpen: Boolean,
  symmetryMode: com.example.model.SymmetryMode,
  onSelectSymmetry: (com.example.model.SymmetryMode) -> Unit,
  onDismissSymmetry: () -> Unit,
  isArtistGridDialogOpen: Boolean,
  artistGridConfig: com.example.model.ArtistGridConfig,
  onUpdateArtistGridConfig: (com.example.model.ArtistGridConfig) -> Unit,
  onDismissArtistGrid: () -> Unit,
  isPaperTextureDialogOpen: Boolean,
  paperTexture: com.example.model.PaperTextureType,
  paperFormat: com.example.model.PaperFormatPreset,
  paperFrameStyle: com.example.model.PaperFrameStyle,
  layers: androidx.compose.runtime.snapshots.SnapshotStateList<Layer>,
  currentCanvasSize: CanvasSize,
  onSelectPaperTexture: (com.example.model.PaperTextureType) -> Unit,
  onSelectPaperFormat: (com.example.model.PaperFormatPreset, CanvasSize) -> Unit,
  onSelectPaperFrame: (com.example.model.PaperFrameStyle) -> Unit,
  onDismissPaperTexture: () -> Unit
) {
  if (isSizeQuickSheetOpen) {
    SizeQuickSheet(
      brushSize = brushSize,
      brushOpacity = brushOpacity,
      stabilizerStrength = stabilizerStrength,
      onUpdateSize = onUpdateSize,
      onUpdateOpacity = onUpdateOpacity,
      onUpdateStabilizer = onUpdateStabilizer,
      onDismiss = onDismissSizeQuickSheet
    )
  }

  if (isEraserQuickSheetOpen) {
    EraserQuickSheet(
      brushSize = brushSize,
      onUpdateSize = onUpdateSize,
      onOpenClearLayerConfirm = onOpenClearLayerConfirm,
      onDismiss = onDismissEraserQuickSheet
    )
  }

  if (isDraftRenameDialogOpen) {
    AlertDialog(
      onDismissRequest = onDismissDraftRename,
      containerColor = AkibukiColors.LightSurface,
      shape = AkibukiRadii.Card,
      title = {
        Text(
          text = "কাজের নাম বদলান",
          fontFamily = HindSiliguri,
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk
        )
      },
      text = {
        androidx.compose.material3.OutlinedTextField(
          value = draftRenameInput,
          onValueChange = onDraftRenameInputChange,
          singleLine = true,
          label = { Text("নতুন নাম", fontFamily = HindSiliguri, fontSize = 12.sp) },
          modifier = Modifier.fillMaxWidth().testTag("draw_rename_input")
        )
      },
      confirmButton = {
        Button(
          onClick = { onConfirmDraftRename(draftRenameInput.trim()) },
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
          shape = AkibukiRadii.Button
        ) {
          Text("সংরক্ষণ", fontFamily = HindSiliguri, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = onDismissDraftRename) {
          Text("বাতিল", fontFamily = HindSiliguri, fontSize = 14.sp, color = AkibukiColors.LightSecondary)
        }
      }
    )
  }

  if (isSymmetryStabilizerDialogOpen) {
    com.example.ui.SymmetryStabilizerDialog(
      currentSymmetry = symmetryMode,
      currentStabilizer = stabilizerStrength,
      onSelectSymmetry = onSelectSymmetry,
      onSelectStabilizer = onUpdateStabilizer,
      onDismiss = onDismissSymmetry
    )
  }

  if (isArtistGridDialogOpen) {
    com.example.ui.ArtistGridDialog(
      currentConfig = artistGridConfig,
      onUpdateConfig = onUpdateArtistGridConfig,
      onDismiss = onDismissArtistGrid
    )
  }

  if (isPaperTextureDialogOpen) {
    com.example.ui.PaperTextureDialog(
      currentTexture = paperTexture,
      onSelectTexture = {
        onSelectPaperTexture(it)
        Toast.makeText(context, "${it.title} পেপার টেক্সচার সক্রিয় হয়েছে", Toast.LENGTH_SHORT).show()
      },
      currentFormat = paperFormat,
      onSelectFormat = { preset ->
        val oldSize = currentCanvasSize
        val newW = 1080f
        val newH = (newW / preset.ratio).toInt().toFloat().coerceIn(720f, 2160f)
        val newSize = CanvasSize(
          name = "${preset.label} (${preset.subtitle})",
          width = newW,
          height = newH,
          description = "${newW.toInt()} × ${newH.toInt()} px"
        )
        val dx = (newSize.width - oldSize.width) / 2f
        val dy = (newSize.height - oldSize.height) / 2f
        if (dx != 0f || dy != 0f) {
          layers.forEach { layer ->
            if (layer.type == LayerType.DRAWING && layer.strokes.isNotEmpty()) {
              val shifted = layer.strokes.map { stroke ->
                stroke.copy(
                  points = stroke.points.map { pt ->
                    pt.copy(offset = Offset(pt.offset.x + dx, pt.offset.y + dy))
                  }
                )
              }
              layer.strokes.clear()
              layer.strokes.addAll(shifted)
            } else if (layer.type == LayerType.TEXT) {
              layer.textOffsetX += dx
              layer.textOffsetY += dy
            }
          }
        }
        onSelectPaperFormat(preset, newSize)
        Toast.makeText(context, "কাগজের সাইজ ${preset.label} (${preset.subtitle}) করা হয়েছে", Toast.LENGTH_SHORT).show()
      },
      currentFrame = paperFrameStyle,
      onSelectFrame = { frame ->
        onSelectPaperFrame(frame)
        Toast.makeText(context, "ফ্রেম স্টাইল: ${frame.title}", Toast.LENGTH_SHORT).show()
      },
      onDismiss = onDismissPaperTexture
    )
  }
}

@Composable
private fun CanvasAndInsertDialogsHost(
  context: android.content.Context,
  isCanvasSizeDialogOpen: Boolean,
  currentCanvasSize: CanvasSize,
  canvasBackgroundColor: Color,
  canvasBackgroundImage: androidx.compose.ui.graphics.ImageBitmap?,
  layers: androidx.compose.runtime.snapshots.SnapshotStateList<Layer>,
  activeLayer: Layer?,
  activeLayerId: String,
  brushColor: Color,
  isImageTransformDialogOpen: Boolean,
  isAddTextDialogOpen: Boolean,
  isAddShapeDialogOpen: Boolean,
  onApplyCanvasConfig: (CanvasSize, Color, Boolean) -> Unit,
  onRequestPickBackgroundImage: () -> Unit,
  onDismissCanvasSize: () -> Unit,
  onDismissImageTransform: () -> Unit,
  onSetActiveLayerId: (String) -> Unit,
  onBumpCanvasRevision: () -> Unit,
  onDismissAddText: () -> Unit,
  onDismissAddShape: () -> Unit
) {
  if (isCanvasSizeDialogOpen) {
    CanvasSizeDialog(
      currentCanvasSize = currentCanvasSize,
      currentCanvasColor = canvasBackgroundColor,
      currentBackgroundImage = canvasBackgroundImage,
      onApplyCanvasConfig = onApplyCanvasConfig,
      onRequestPickBackgroundImage = onRequestPickBackgroundImage,
      onDismiss = onDismissCanvasSize
    )
  }

  if (isImageTransformDialogOpen && activeLayer != null && activeLayer.type == LayerType.IMAGE) {
    ImageTransformDialog(
      layer = activeLayer,
      paperWidth = currentCanvasSize.width,
      paperHeight = currentCanvasSize.height,
      onUpdateTransform = { x, y, s, r ->
        activeLayer.imageOffsetX = x
        activeLayer.imageOffsetY = y
        activeLayer.imageScale = s
        activeLayer.imageRotation = r
      },
      onDismiss = onDismissImageTransform
    )
  }

  if (isAddTextDialogOpen) {
    val existingGuide = layers.find { it.type == LayerType.TEXT && it.isTracingGuide }
    AddTextDialog(
      initialText = existingGuide?.text ?: "",
      initialSize = existingGuide?.textSize ?: 108f,
      initialOpacity = existingGuide?.opacity ?: 0.48f,
      initialFontStyle = existingGuide?.textFontStyle ?: com.example.model.TracingFontStyle.HIND_SILIGURI,
      initialLineSpacing = existingGuide?.textLineSpacing ?: 1.42f,
      initialAlignCenter = existingGuide?.textAlignCenter ?: true,
      initialOffsetY = existingGuide?.textOffsetY ?: 0f,
      initialOutlineMode = existingGuide?.isOutlineMode ?: false,
      initialShowBaselineGuide = existingGuide?.showBaselineGuide ?: false,
      onAddText = { config ->
        if (existingGuide != null) {
          existingGuide.name = "গাইড: ${config.text.take(10)}"
          existingGuide.text = config.text
          existingGuide.textSize = config.size
          existingGuide.opacity = config.opacity
          existingGuide.textFontStyle = config.fontStyle
          existingGuide.textLineSpacing = config.lineSpacing
          existingGuide.textAlignCenter = config.alignCenter
          existingGuide.textOffsetY = config.offsetY
          existingGuide.isOutlineMode = config.isOutlineMode
          existingGuide.showBaselineGuide = config.showBaselineGuide
          existingGuide.visible = true
          existingGuide.locked = true
          existingGuide.isTracingGuide = true
        } else {
          val lText = Layer(
            name = "গাইড: ${config.text.take(10)}",
            type = LayerType.TEXT,
            text = config.text,
            textSize = config.size,
            opacity = config.opacity,
            textColor = Color(0xFF0F172A),
            textFontStyle = config.fontStyle,
            textLineSpacing = config.lineSpacing,
            textAlignCenter = config.alignCenter,
            textOffsetY = config.offsetY,
            isOutlineMode = config.isOutlineMode,
            showBaselineGuide = config.showBaselineGuide,
            isTracingGuide = true,
            locked = true,
            width = currentCanvasSize.width,
            height = currentCanvasSize.height
          )
          val bgIndex = layers.indexOfLast { it.type == LayerType.BACKGROUND }
          if (bgIndex >= 0) layers.add(bgIndex, lText) else layers.add(lText)
        }
        if (activeLayer?.type != LayerType.DRAWING) {
          layers.find { it.type == LayerType.DRAWING }?.let { onSetActiveLayerId(it.id) }
        }
        onBumpCanvasRevision()
        Toast.makeText(
          context,
          "ট্রেসিং গাইড প্রস্তুত! এখন এর ওপর হাত ঘোরান (এক্সপোর্টে আসবে না)",
          Toast.LENGTH_LONG
        ).show()
      },
      onDismiss = onDismissAddText
    )
  }

  if (isAddShapeDialogOpen) {
    AddShapeDialog(
      onSelectShape = { shapeType ->
        val lShape = Layer(
          name = "Shape: ${shapeType.name}",
          type = LayerType.SHAPE,
          shapeType = shapeType,
          shapeFill = brushColor.copy(alpha = 0.4f),
          shapeStroke = brushColor,
          width = currentCanvasSize.width * 0.6f,
          height = currentCanvasSize.height * 0.6f
        )
        layers.add(0, lShape)
        onSetActiveLayerId(lShape.id)
        Toast.makeText(context, "শেপ লেয়ার যোগ করা হয়েছে", Toast.LENGTH_SHORT).show()
      },
      onDismiss = onDismissAddShape
    )
  }
}

private fun buildStarterSketchLayers(canvasSize: CanvasSize): Triple<Layer, Layer, Layer> {
  val lPaper = Layer(
    id = UUID.randomUUID().toString(),
    name = "Layer 1: Paper (ব্যাকগ্রাউন্ড)",
    type = LayerType.BACKGROUND,
    backgroundColor = Color.White
  )
  val lCaricature = Layer(
    id = UUID.randomUUID().toString(),
    name = "Layer 2: Sketch Art",
    type = LayerType.DRAWING
  )
  fun makeStroke(points: List<Offset>, width: Float = 3.6f, opacity: Float = 0.85f): PencilStroke {
    return PencilStroke(
      points = points.map { StrokePoint(it, 0.75f) },
      color = Color(0xFF1B222C),
      width = width,
      opacity = opacity,
      pencilGrade = "2B"
    )
  }
  val yShift = (canvasSize.height - 1080f) / 2f
  lCaricature.strokes.add(
    makeStroke(listOf(
      Offset(360f, 260f + yShift), Offset(420f, 210f + yShift), Offset(540f, 200f + yShift),
      Offset(660f, 220f + yShift), Offset(740f, 310f + yShift), Offset(710f, 340f + yShift),
      Offset(480f, 330f + yShift), Offset(360f, 310f + yShift), Offset(360f, 260f + yShift)
    ), 4.2f)
  )
  lCaricature.strokes.add(
    makeStroke(listOf(
      Offset(340f, 400f + yShift), Offset(320f, 460f + yShift), Offset(340f, 520f + yShift),
      Offset(420f, 580f + yShift), Offset(520f, 600f + yShift), Offset(630f, 570f + yShift),
      Offset(720f, 490f + yShift), Offset(740f, 410f + yShift)
    ), 4.2f)
  )
  lCaricature.strokes.add(
    makeStroke(listOf(
      Offset(390f, 400f + yShift), Offset(430f, 385f + yShift), Offset(480f, 400f + yShift),
      Offset(460f, 420f + yShift), Offset(410f, 420f + yShift), Offset(390f, 400f + yShift)
    ), 3.2f)
  )
  lCaricature.strokes.add(
    makeStroke(listOf(
      Offset(580f, 400f + yShift), Offset(630f, 385f + yShift), Offset(680f, 405f + yShift),
      Offset(660f, 425f + yShift), Offset(610f, 425f + yShift), Offset(580f, 400f + yShift)
    ), 3.2f)
  )
  lCaricature.strokes.add(
    makeStroke(listOf(
      Offset(440f, 480f + yShift), Offset(490f, 520f + yShift), Offset(540f, 525f + yShift),
      Offset(620f, 515f + yShift), Offset(660f, 475f + yShift)
    ), 4.0f)
  )
  lCaricature.strokes.add(
    makeStroke(listOf(
      Offset(320f, 520f + yShift), Offset(340f, 590f + yShift), Offset(420f, 640f + yShift),
      Offset(540f, 660f + yShift), Offset(640f, 630f + yShift), Offset(720f, 560f + yShift), Offset(740f, 500f + yShift)
    ), 3.8f)
  )
  lCaricature.strokes.add(
    makeStroke(listOf(
      Offset(280f, 750f + yShift), Offset(360f, 650f + yShift), Offset(450f, 620f + yShift),
      Offset(540f, 630f + yShift), Offset(650f, 650f + yShift), Offset(750f, 750f + yShift)
    ), 4.2f)
  )
  val lDetail = Layer(
    id = UUID.randomUUID().toString(),
    name = "Layer 3: Live Drawing (রেকর্ড টার্গেট)",
    type = LayerType.DRAWING,
    isRecTarget = true
  )
  return Triple(lDetail, lCaricature, lPaper)
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.DrawScreenHudOverlays(
  activeCanvasTool: ActiveCanvasTool,
  chromeAlpha: Float,
  isFillingProgress: Boolean,
  isLiveRecording: Boolean,
  recTargetLayerName: String,
  recordingElapsedSeconds: Int,
  recordedStrokeCount: Int,
  isLayerPanelOpen: Boolean,
  layersCount: Int,
  onOpenFloodFillSheet: () -> Unit,
  onOpenGradientSheet: () -> Unit,
  onBackToBrush: () -> Unit,
  onPausePreviewClick: () -> Unit,
  onOpenLayerPanel: () -> Unit
) {
  if (activeCanvasTool == ActiveCanvasTool.FLOOD_FILL ||
    activeCanvasTool == ActiveCanvasTool.LASSO_FILL ||
    activeCanvasTool == ActiveCanvasTool.GRADIENT_FILL
  ) {
    androidx.compose.material3.Surface(
      color = AkibukiColors.LightSurface.copy(alpha = 0.96f),
      shape = RoundedCornerShape(24.dp),
      shadowElevation = 4.dp,
      border = androidx.compose.foundation.BorderStroke(1.dp, AkibukiColors.LightPrimary.copy(alpha = 0.35f)),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(bottom = 12.dp)
        .zIndex(28f)
        .alpha(chromeAlpha)
        .testTag("active_fill_pill")
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
      ) {
        Text(
          text = activeCanvasTool.labelBn,
          fontFamily = HindSiliguri,
          fontSize = 13.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightPrimary
        )
        if (activeCanvasTool == ActiveCanvasTool.FLOOD_FILL || activeCanvasTool == ActiveCanvasTool.GRADIENT_FILL) {
          TextButton(
            onClick = {
              if (activeCanvasTool == ActiveCanvasTool.FLOOD_FILL) onOpenFloodFillSheet()
              else onOpenGradientSheet()
            }
          ) {
            Text("সেটিংস", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightAmber)
          }
        }
        TextButton(onClick = onBackToBrush) {
          Text("ব্রাশে ফিরুন", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightInk)
        }
      }
    }
  }

  if (isFillingProgress) {
    androidx.compose.material3.Surface(
      color = AkibukiColors.LightInk.copy(alpha = 0.90f),
      shape = RoundedCornerShape(18.dp),
      modifier = Modifier.align(Alignment.Center).zIndex(40f)
    ) {
      Text(
        text = "রঙ ভরাট হচ্ছে…",
        fontFamily = HindSiliguri,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = Color.White,
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
      )
    }
  }

  if (isLiveRecording) {
    Box(modifier = Modifier.align(Alignment.TopCenter)) {
      RecordingOverlay(
        layerName = recTargetLayerName,
        recordedSeconds = recordingElapsedSeconds,
        recordedStrokeCount = recordedStrokeCount,
        onPausePreviewClick = onPausePreviewClick
      )
    }
  }

  if (!isLayerPanelOpen) {
    Box(
      modifier = Modifier
        .align(Alignment.CenterEnd)
        .zIndex(25f)
        .alpha(chromeAlpha)
        .clip(RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp))
        .shadow(elevation = 4.dp, shape = RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp))
        .background(AkibukiColors.LightSurface)
        .border(
          width = 1.dp,
          color = AkibukiColors.LightBorder,
          shape = RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp)
        )
        .clickable(onClick = onOpenLayerPanel)
        .padding(horizontal = 8.dp, vertical = 12.dp)
        .testTag("layer_pull_tab"),
      contentAlignment = Alignment.Center
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        Icon(
          imageVector = Icons.Default.Layers,
          contentDescription = "লেয়ার প্যানেল খুলুন",
          tint = AkibukiColors.LightPrimary,
          modifier = Modifier.size(20.dp)
        )
        Text(
          text = "লেয়ার",
          fontFamily = HindSiliguri,
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk
        )
        Box(
          modifier = Modifier
            .clip(CircleShape)
            .background(AkibukiColors.LightPrimaryContainer)
            .padding(horizontal = 6.dp, vertical = 1.dp)
        ) {
          Text(
            text = com.example.ui.toBanglaDigits(layersCount),
            fontFamily = HindSiliguri,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightPrimary
          )
        }
      }
    }
  }
}

@Composable
private fun HomeDestinationHost(
  context: android.content.Context,
  coroutineScope: kotlinx.coroutines.CoroutineScope,
  draftRepository: DraftRepository,
  drafts: List<com.example.data.DraftEntity>,
  exportedVideos: List<ExportedVideoItem>,
  currentDraftId: String,
  currentCanvasSize: CanvasSize,
  onUpdateCurrentDraftTitle: (String) -> Unit,
  onStartFormatCanvas: (CanvasSize, String) -> Unit,
  onOpenDraft: (com.example.data.DraftEntity) -> Unit,
  onSaveDraftSilent: () -> Unit,
  onStartFreshCanvas: () -> Unit,
  onOpenDraftGallery: () -> Unit,
  onShareExportedVideo: (ExportedVideoItem) -> Unit,
  onGuardNav: (com.example.ui.PendingLeaveAction) -> Unit,
  onOpenDrawTab: () -> Unit,
  onOpenScanSketch: () -> Unit,
  onOpenBoardClass: () -> Unit,
  onExportDraft: (com.example.data.DraftEntity) -> Unit
) {
  HomeScreen(
    drafts = drafts,
    exportedVideos = exportedVideos,
    onStartNewCanvas = { onStartFormatCanvas(currentCanvasSize, "নতুন আঁকা") },
    onStartFormatCanvas = onStartFormatCanvas,
    onOpenDraft = onOpenDraft,
    onRenameDraft = { draft, newTitle ->
      coroutineScope.launch {
        draftRepository.renameDraft(draft.id, newTitle)
        if (draft.id == currentDraftId) onUpdateCurrentDraftTitle(newTitle.trim().ifBlank { "নতুন আঁকা" })
      }
    },
    onDuplicateDraft = { draft ->
      coroutineScope.launch {
        onSaveDraftSilent()
        draftRepository.duplicateDraft(draft.id)
        Toast.makeText(context, "ড্রাফট কপি হয়েছে", Toast.LENGTH_SHORT).show()
      }
    },
    onDeleteDraft = { draft ->
      coroutineScope.launch {
        draftRepository.deleteDraft(draft.id)
        if (draft.id == currentDraftId) onStartFreshCanvas()
      }
    },
    onSeeAllDrafts = {
      onSaveDraftSilent()
      onOpenDraftGallery()
    },
    onShareExportedVideo = onShareExportedVideo,
    onOpenCreatorTab = { onGuardNav(com.example.ui.PendingLeaveAction.OPEN_CREATOR) },
    onOpenDrawTab = onOpenDrawTab,
    onOpenSettings = { onGuardNav(com.example.ui.PendingLeaveAction.OPEN_SETTINGS) },
    onScanSketch = onOpenScanSketch,
    onOpenBoardClass = onOpenBoardClass,
    onExportDraft = onExportDraft
  )
}

@Composable
private fun CreatorDestinationHost(
  context: android.content.Context,
  boundTake: ActiveExportTakeContext?,
  currentDraftId: String,
  currentDraftTitle: String,
  currentCanvasSize: CanvasSize,
  fallbackLayerName: String,
  recordedStrokes: List<PencilStroke>,
  canvasColor: Color,
  canvasBackgroundImage: androidx.compose.ui.graphics.ImageBitmap?,
  layers: List<Layer>,
  activeLayerStrokes: List<PencilStroke>,
  boardConfig: com.example.model.BoardLessonConfig?,
  isExporting: Boolean,
  exportProgress: Float,
  exportStatusText: String,
  lastExportedVideoUri: Uri?,
  onStartExport: (CreatorExportRequest) -> Unit,
  onCancelExport: () -> Unit,
  onShareClick: (Uri?) -> Unit,
  onGuardNav: (com.example.ui.PendingLeaveAction) -> Unit,
  onSelectDraw: () -> Unit,
  onOpenTakes: () -> Unit,
  takesCount: Int,
  onClearActiveTake: () -> Unit,
  showBatteryOptCard: Boolean,
  onAllowBatteryOpt: () -> Unit,
  onDismissBatteryOpt: () -> Unit,
  settingsVersionKey: Boolean
) {
  LaunchedEffect(Unit) {
    com.example.ui.AsmrSketchAudioGenerator.pausePreviewSound()
  }
  val boundBgImg = boundTake?.layers?.find { it.type == LayerType.BACKGROUND }?.backgroundImageBitmap
    ?: canvasBackgroundImage
  CreatorStudioScreen(
    draftId = boundTake?.draftId ?: currentDraftId,
    draftTitle = currentDraftTitle,
    canvasSize = boundTake?.canvasSize ?: currentCanvasSize,
    layerName = boundTake?.layerName ?: fallbackLayerName,
    recordedStrokes = boundTake?.strokes ?: recordedStrokes,
    canvasColor = boundTake?.canvasColor ?: canvasColor,
    canvasBgImage = boundBgImg,
    layers = boundTake?.layers ?: layers,
    isExporting = isExporting,
    exportProgress = exportProgress,
    exportStatusText = exportStatusText,
    lastExportedVideoUri = lastExportedVideoUri,
    onStartExport = onStartExport,
    onCancelExport = onCancelExport,
    onShareClick = onShareClick,
    onSelectHome = { onGuardNav(com.example.ui.PendingLeaveAction.GO_HOME) },
    onSelectDraw = onSelectDraw,
    onOpenSettings = { onGuardNav(com.example.ui.PendingLeaveAction.OPEN_SETTINGS) },
    onOpenTakes = onOpenTakes,
    takesCount = takesCount,
    activeTakeLabel = boundTake?.takeName,
    onClearActiveTake = onClearActiveTake,
    showBatteryOptCard = showBatteryOptCard,
    onAllowBatteryOpt = onAllowBatteryOpt,
    onDismissBatteryOpt = onDismissBatteryOpt,
    boardConfig = boundTake?.boardConfig ?: boardConfig?.syncActivePageStrokes(activeLayerStrokes),
    customHandConfig = remember(context, settingsVersionKey) { StudioPreferences.loadCustomHandPhotoConfig(context) }
  )
}

private fun executeCreatorExport(
  context: android.content.Context,
  req: CreatorExportRequest,
  boundTake: ActiveExportTakeContext?,
  currentDraftId: String,
  currentDraftTitle: String,
  timelineEvents: List<TimelineLayerEvent>,
  boardConfig: com.example.model.BoardLessonConfig?,
  activeLayerStrokes: List<PencilStroke>?,
  requestNotificationPermission: () -> Unit
) {
  try {
    if (ExportJobManager.isRunning) {
      Toast.makeText(
        context,
        "আগে থেকে একটি ভিডিও তৈরি হচ্ছে, শেষ হলে আবার চেষ্টা করুন",
        Toast.LENGTH_SHORT
      ).show()
    } else {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        try {
          val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
          ) == PackageManager.PERMISSION_GRANTED
          if (!granted) requestNotificationPermission()
        } catch (pt: Throwable) {
          android.util.Log.e("MainActivity", "Notification permission check/request failed", pt)
        }
      }
      val resolvedDraftId = boundTake?.draftId ?: currentDraftId
      val resolvedTakeId = boundTake?.takeId
      val resolvedEvents = try {
        boundTake?.timelineEvents?.toList() ?: timelineEvents.toList()
      } catch (et: Throwable) {
        android.util.Log.e("MainActivity", "Failed to copy timeline events for export", et)
        emptyList()
      }
      val resolvedTitle = boundTake?.takeName?.let { "$currentDraftTitle • $it" } ?: currentDraftTitle
      val snapshot = ImmutableExportSnapshot.from(
        draftTitle = resolvedTitle,
        layerName = req.layerName,
        strokes = req.strokes,
        canvasSize = req.canvasSize,
        canvasColor = req.canvasColor,
        canvasBgImage = req.canvasBgImage,
        layers = req.layers,
        includePenAnimation = req.includePenAnimation,
        penScale = req.penScale,
        penAngle = req.penAngle,
        penStyle = req.penStyle,
        autoMatchBrushTool = req.autoMatchBrushTool,
        speedMultiplier = req.speedMultiplier,
        includeAsmrAudio = req.includeAsmrAudio,
        watermarkConfig = req.watermarkConfig,
        cameraMode = req.cameraMode,
        studioEffects = req.studioEffects,
        reelConfig = req.reelConfig,
        durationLabel = req.durationLabel,
        timelineEvents = resolvedEvents,
        draftId = resolvedDraftId,
        takeId = resolvedTakeId,
        boardConfig = (boundTake?.boardConfig?.deepCopy()
          ?: boardConfig?.syncActivePageStrokes(activeLayerStrokes ?: req.strokes)),
        customHandConfig = StudioPreferences.loadCustomHandPhotoConfig(context)
      )
      when (ExportJobManager.startExportWithOutcome(context, snapshot)) {
        com.example.export.StartExportOutcome.ALREADY_RUNNING -> {
          Toast.makeText(
            context,
            "আগে থেকে একটি ভিডিও তৈরি হচ্ছে, শেষ হলে আবার চেষ্টা করুন",
            Toast.LENGTH_SHORT
          ).show()
        }
        com.example.export.StartExportOutcome.FAILED -> {
          Toast.makeText(
            context,
            "ভিডিও এক্সপোর্ট শুরু করতে সমস্যা হয়েছে। আপনার আঁকা নিরাপদ আছে।",
            Toast.LENGTH_LONG
          ).show()
        }
        com.example.export.StartExportOutcome.STARTED_SERVICE,
        com.example.export.StartExportOutcome.STARTED_IN_PROCESS -> Unit
      }
    }
  } catch (t: Throwable) {
    android.util.Log.e("MainActivity", "startCreatorExport failed unexpectedly", t)
    Toast.makeText(
      context,
      "ভিডিও এক্সপোর্ট শুরু করতে সমস্যা হয়েছে। আপনার আঁকা নিরাপদ আছে।",
      Toast.LENGTH_LONG
    ).show()
  }
}

private fun executeUndo(
  context: android.content.Context,
  activeAppend: AppendSessionState?,
  undoStack: MutableList<UndoActionItem>,
  redoStack: MutableList<UndoActionItem>,
  layers: List<Layer>,
  activeLayer: Layer?,
  isLiveRecording: Boolean,
  recTargetLayerId: String,
  recordedStrokesForTarget: MutableList<PencilStroke>,
  restoreFullSnapshot: (CanvasStateSnapshot) -> Unit,
  onCanvasChanged: () -> Unit
) {
  if (activeAppend != null && undoStack.size <= activeAppend.baseUndoDepth) {
    Toast.makeText(context, "মূল টেকের স্ট্রোক আনডু করা যাবে না", Toast.LENGTH_SHORT).show()
    return
  }
  var undone = false
  if (undoStack.isNotEmpty()) {
    val item = undoStack.removeLast()
    if (item.isFullSnapshot && item.snapshotBefore != null && item.snapshotAfter != null) {
      restoreFullSnapshot(item.snapshotBefore)
      redoStack.add(item)
      item.actionLabelBn?.let { Toast.makeText(context, "আনডু: $it", Toast.LENGTH_SHORT).show() }
      undone = true
    } else {
      val targetL = layers.find { it.id == item.layerId }
      if (targetL != null) {
        if (item.isBatch && item.batchLayerBefore != null && item.batchLayerAfter != null) {
          targetL.strokes.clear()
          targetL.strokes.addAll(item.batchLayerBefore)
          redoStack.add(
            UndoActionItem(
              layerId = item.layerId,
              batchLayerBefore = item.batchLayerBefore,
              batchLayerAfter = item.batchLayerAfter
            )
          )
          undone = true
        } else if (item.stroke != null) {
          if (!item.isErased && item.replacedOriginalStroke != null) {
            val idx = targetL.strokes.indexOfFirst { it.id == item.stroke.id }
            if (idx >= 0) targetL.strokes[idx] = item.replacedOriginalStroke else targetL.strokes.add(item.replacedOriginalStroke)
            if (isLiveRecording && item.layerId == recTargetLayerId) {
              val recIdx = recordedStrokesForTarget.indexOfFirst { it.id == item.stroke.id }
              if (recIdx >= 0) recordedStrokesForTarget[recIdx] = item.replacedOriginalStroke
            }
            redoStack.add(
              UndoActionItem(
                layerId = item.layerId,
                stroke = item.stroke,
                isErased = false,
                replacedOriginalStroke = item.replacedOriginalStroke
              )
            )
            undoStack.add(UndoActionItem(item.layerId, item.replacedOriginalStroke, isErased = false))
            undone = true
          } else if (!item.isErased) {
            val removed = targetL.strokes.removeAll { it.id == item.stroke.id }
            if (!removed && targetL.strokes.isNotEmpty() && activeAppend == null) targetL.strokes.removeLast()
            redoStack.add(UndoActionItem(item.layerId, item.stroke, isErased = false))
            if (isLiveRecording && item.layerId == recTargetLayerId && (activeAppend == null || item.stroke.id !in activeAppend.baseStrokeIds)) {
              recordedStrokesForTarget.removeAll { it.id == item.stroke.id }
            }
            undone = true
          } else {
            targetL.strokes.add(item.stroke)
            redoStack.add(UndoActionItem(item.layerId, item.stroke, isErased = true))
            if (isLiveRecording && item.layerId == recTargetLayerId) recordedStrokesForTarget.add(item.stroke)
            undone = true
          }
        }
      }
    }
  }
  if (!undone && activeAppend == null) {
    val targetL = activeLayer?.takeIf { it.strokes.isNotEmpty() }
      ?: layers.firstOrNull { it.type == LayerType.DRAWING && it.strokes.isNotEmpty() }
    if (targetL != null && targetL.strokes.isNotEmpty()) {
      val stroke = targetL.strokes.removeLast()
      redoStack.add(UndoActionItem(targetL.id, stroke, isErased = false))
      if (isLiveRecording && targetL.id == recTargetLayerId) recordedStrokesForTarget.removeAll { it.id == stroke.id }
      undone = true
    }
  }
  if (undone) onCanvasChanged()
}

private fun executeRedo(
  context: android.content.Context,
  undoStack: MutableList<UndoActionItem>,
  redoStack: MutableList<UndoActionItem>,
  layers: List<Layer>,
  isLiveRecording: Boolean,
  recTargetLayerId: String,
  recordedStrokesForTarget: MutableList<PencilStroke>,
  restoreFullSnapshot: (CanvasStateSnapshot) -> Unit,
  onCanvasChanged: () -> Unit
) {
  if (redoStack.isEmpty()) return
  val item = redoStack.removeLast()
  if (item.isFullSnapshot && item.snapshotBefore != null && item.snapshotAfter != null) {
    restoreFullSnapshot(item.snapshotAfter)
    undoStack.add(item)
    item.actionLabelBn?.let { Toast.makeText(context, "রিডু: $it", Toast.LENGTH_SHORT).show() }
    return
  }
  val targetL = layers.find { it.id == item.layerId } ?: return
  if (item.isBatch && item.batchLayerBefore != null && item.batchLayerAfter != null) {
    targetL.strokes.clear()
    targetL.strokes.addAll(item.batchLayerAfter)
    undoStack.add(
      UndoActionItem(
        layerId = item.layerId,
        batchLayerBefore = item.batchLayerBefore,
        batchLayerAfter = item.batchLayerAfter
      )
    )
  } else if (item.stroke != null) {
    if (!item.isErased && item.replacedOriginalStroke != null) {
      val idx = targetL.strokes.indexOfFirst { it.id == item.replacedOriginalStroke.id }
      if (idx >= 0) targetL.strokes[idx] = item.stroke else targetL.strokes.add(item.stroke)
      if (isLiveRecording && item.layerId == recTargetLayerId) {
        val recIdx = recordedStrokesForTarget.indexOfFirst { it.id == item.replacedOriginalStroke.id }
        if (recIdx >= 0) recordedStrokesForTarget[recIdx] = item.stroke else recordedStrokesForTarget.add(item.stroke)
      }
      if (undoStack.isNotEmpty() && undoStack.last().stroke?.id == item.replacedOriginalStroke.id && undoStack.last().replacedOriginalStroke == null) {
        undoStack.removeLast()
      }
      undoStack.add(
        UndoActionItem(
          layerId = item.layerId,
          stroke = item.stroke,
          isErased = false,
          replacedOriginalStroke = item.replacedOriginalStroke
        )
      )
    } else if (!item.isErased) {
      targetL.strokes.add(item.stroke)
      undoStack.add(UndoActionItem(item.layerId, item.stroke, isErased = false))
      if (isLiveRecording && item.layerId == recTargetLayerId) recordedStrokesForTarget.add(item.stroke)
    } else {
      targetL.strokes.removeAll { it.id == item.stroke.id }
      undoStack.add(UndoActionItem(item.layerId, item.stroke, isErased = true))
      if (isLiveRecording && item.layerId == recTargetLayerId) recordedStrokesForTarget.removeAll { it.id == item.stroke.id }
    }
  }
  onCanvasChanged()
}

private interface DrawDockCallbacks {
  fun onOpenTitleEditor()
  fun onOpenPageManager()
  fun onOpenVoiceSubtitles()
  fun onBoardUpdated(updated: com.example.model.BoardLessonConfig, newStrokes: List<PencilStroke>?, msg: String?)
  fun onBrushClick()
  fun onEraserClick()
  fun onEraserLongClick()
  fun onColorClick()
  fun onSizeClick()
  fun onLayersClick()
  fun onMoreClick()
  fun onRestoreChrome()
}

private interface TakesSectionCallbacks {
  fun onSetTakesSheetOpen(open: Boolean)
  fun onSetAppendSafetyTarget(target: RecordingTakePayload?)
  fun onSetAppendGapTarget(target: RecordingTakePayload?)
  fun onSetActiveExportTakeContext(ctx: ActiveExportTakeContext?)
  fun onSetAppendSession(session: AppendSessionState?)
  fun onOpenCreator()
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.DrawToolDockAndBoardHost(
  boardConfig: com.example.model.BoardLessonConfig?,
  activeLayer: Layer?,
  chromeAlpha: Float,
  dockPosition: DockPosition,
  activeCanvasTool: ActiveCanvasTool,
  activePencil: com.example.model.PencilGrade,
  brushColor: Color,
  brushSize: Float,
  isEraser: Boolean,
  isLayerPanelOpen: Boolean,
  layersCount: Int,
  isMoreOpen: Boolean,
  isColorOpen: Boolean,
  isSizeOpen: Boolean,
  autoHideActive: Boolean,
  callbacks: DrawDockCallbacks,
  onUndo: () -> Unit
) {
  val dockAlignment = when (dockPosition) {
    DockPosition.BOTTOM -> Alignment.BottomCenter
    DockPosition.LEFT -> Alignment.CenterStart
    DockPosition.RIGHT -> Alignment.CenterEnd
  }
  com.example.ui.BoardClassDrawOverlay(
    boardConfig = boardConfig,
    currentCanvasStrokes = activeLayer?.strokes?.toList() ?: emptyList(),
    chromeAlpha = chromeAlpha,
    topModifier = Modifier
      .align(Alignment.TopCenter)
      .padding(top = 8.dp)
      .zIndex(28f)
      .alpha(chromeAlpha),
    bottomModifier = Modifier
      .align(Alignment.BottomCenter)
      .padding(bottom = 86.dp)
      .zIndex(28f)
      .alpha(chromeAlpha),
    onOpenTitleEditor = callbacks::onOpenTitleEditor,
    onOpenPageManager = callbacks::onOpenPageManager,
    onOpenVoiceSubtitles = callbacks::onOpenVoiceSubtitles,
    onBoardUpdated = callbacks::onBoardUpdated,
    showTopTitleChip = true
  )
  StudioToolDock(
    modifier = Modifier
      .align(dockAlignment)
      .zIndex(30f)
      .alpha(chromeAlpha),
    dockPosition = dockPosition,
    activeToolLabel = when (activeCanvasTool) {
      ActiveCanvasTool.VISIBLE_ERASER -> "ডাস্টার"
      ActiveCanvasTool.FLOOD_FILL -> "বালতি"
      ActiveCanvasTool.LASSO_FILL -> "ল্যাসো"
      ActiveCanvasTool.GRADIENT_FILL -> "গ্রেড"
      else -> if (activePencil.code.startsWith("custom_")) activePencil.name.take(6) else activePencil.code
    },
    brushColor = brushColor,
    brushSize = brushSize,
    isEraser = isEraser,
    isLayerPanelOpen = isLayerPanelOpen,
    layersCount = layersCount,
    isMoreOpen = isMoreOpen,
    isColorOpen = isColorOpen,
    isSizeOpen = isSizeOpen,
    onBrushClick = callbacks::onBrushClick,
    onEraserClick = callbacks::onEraserClick,
    onEraserLongClick = callbacks::onEraserLongClick,
    onColorClick = callbacks::onColorClick,
    onSizeClick = callbacks::onSizeClick,
    onLayersClick = callbacks::onLayersClick,
    onMoreClick = callbacks::onMoreClick
  )
  if (autoHideActive) {
    com.example.ui.AutoHideFloatingPill(
      isEraser = isEraser,
      brushColor = brushColor,
      brushSize = brushSize,
      onRestoreChrome = callbacks::onRestoreChrome,
      onUndo = onUndo,
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(bottom = 14.dp)
        .zIndex(32f)
    )
  }
}

@Composable
private fun TakesSectionHost(
  context: android.content.Context,
  coroutineScope: kotlinx.coroutines.CoroutineScope,
  takeRepository: TakeRepository,
  currentDraftId: String,
  currentDraftTitle: String,
  takes: List<RecordingTakeMeta>,
  isTakesSheetOpen: Boolean,
  appendSession: AppendSessionState?,
  activeExportTakeContext: ActiveExportTakeContext?,
  pendingAppendSafetyTarget: RecordingTakePayload?,
  pendingAppendGapTarget: RecordingTakePayload?,
  refreshDraftTakes: (Boolean) -> Unit,
  startAppendSession: (RecordingTakePayload, Long) -> Unit,
  callbacks: TakesSectionCallbacks
) {
  TakesModalsHost(
    isTakesSheetOpen = isTakesSheetOpen,
    draftTitle = currentDraftTitle,
    takes = takes,
    activeAppendTakeId = appendSession?.takeId,
    pendingAppendSafetyTarget = pendingAppendSafetyTarget,
    pendingAppendGapTarget = pendingAppendGapTarget,
    onContinueTake = { takeMeta, isNewest ->
      coroutineScope.launch {
        val payload = takeRepository.loadTake(currentDraftId, takeMeta.id)
        if (payload == null) {
          refreshDraftTakes(false)
          Toast.makeText(context, "এই টেকের ডেটা পড়া যায়নি", Toast.LENGTH_SHORT).show()
        } else {
          callbacks.onSetTakesSheetOpen(false)
          if (takeMeta.hasBeenExported || !isNewest) callbacks.onSetAppendSafetyTarget(payload) else callbacks.onSetAppendGapTarget(payload)
        }
      }
    },
    onDuplicateTake = { takeMeta ->
      coroutineScope.launch {
        val copy = takeRepository.duplicateTake(currentDraftId, takeMeta.id)
        refreshDraftTakes(false)
        Toast.makeText(context, if (copy != null) "কপি হয়েছে: ${copy.name}" else "টেক কপি করা যায়নি", Toast.LENGTH_SHORT).show()
      }
    },
    onExportTake = { takeMeta ->
      coroutineScope.launch {
        val payload = takeRepository.loadTake(currentDraftId, takeMeta.id)
        if (payload == null) {
          refreshDraftTakes(false)
          Toast.makeText(context, "এই টেকের ডেটা পড়া যায়নি", Toast.LENGTH_SHORT).show()
        } else {
          val recName = payload.layersSnapshot.find { it.id == payload.recTargetLayerId }?.name ?: payload.meta.name
          callbacks.onSetActiveExportTakeContext(
            ActiveExportTakeContext(
              draftId = currentDraftId,
              takeId = payload.meta.id,
              takeName = payload.meta.name,
              layerName = recName,
              canvasSize = payload.canvasSize,
              canvasColor = payload.canvasBackgroundColor,
              paperTexture = payload.paperTexture,
              layers = payload.layersSnapshot,
              strokes = payload.recordedStrokes,
              timelineEvents = payload.timelineEvents,
              boardConfig = payload.boardConfig?.deepCopy()
            )
          )
          callbacks.onSetTakesSheetOpen(false)
          callbacks.onOpenCreator()
        }
      }
    },
    onRenameTake = { takeMeta, newName ->
      coroutineScope.launch {
        if (takeRepository.renameTake(currentDraftId, takeMeta.id, newName)) {
          refreshDraftTakes(false)
          if (activeExportTakeContext?.takeId == takeMeta.id) {
            callbacks.onSetActiveExportTakeContext(activeExportTakeContext.copy(takeName = newName.trim()))
          }
          if (appendSession?.takeId == takeMeta.id) {
            callbacks.onSetAppendSession(appendSession.copy(takeName = newName.trim()))
          }
        }
      }
    },
    onDeleteTake = { takeMeta ->
      if (appendSession?.takeId == takeMeta.id) {
        Toast.makeText(context, "এই টেকে এখন আঁকা হচ্ছে—আগে 'সম্পন্ন' বা 'বাতিল' করুন", Toast.LENGTH_SHORT).show()
      } else {
        coroutineScope.launch {
          takeRepository.deleteTake(currentDraftId, takeMeta.id)
          if (activeExportTakeContext?.takeId == takeMeta.id) callbacks.onSetActiveExportTakeContext(null)
          refreshDraftTakes(false)
          Toast.makeText(context, "টেক মুছে ফেলা হয়েছে", Toast.LENGTH_SHORT).show()
        }
      }
    },
    onDismissTakesSheet = { callbacks.onSetTakesSheetOpen(false) },
    onDuplicateAndAppend = { target ->
      callbacks.onSetAppendSafetyTarget(null)
      coroutineScope.launch {
        val dupMeta = takeRepository.duplicateTake(currentDraftId, target.meta.id)
        val dupPayload = dupMeta?.let { takeRepository.loadTake(currentDraftId, it.id) }
        refreshDraftTakes(false)
        if (dupPayload != null) callbacks.onSetAppendGapTarget(dupPayload) else Toast.makeText(context, "কপি তৈরি করা যায়নি", Toast.LENGTH_SHORT).show()
      }
    },
    onAppendDirectly = { target ->
      callbacks.onSetAppendSafetyTarget(null)
      callbacks.onSetAppendGapTarget(target)
    },
    onDismissAppendSafety = { callbacks.onSetAppendSafetyTarget(null) },
    onSelectAppendGap = { target, gapMs -> startAppendSession(target, gapMs) },
    onDismissAppendGap = { callbacks.onSetAppendGapTarget(null) }
  )
}

private fun reloadRestoredSettings(
  context: android.content.Context,
  onLiveSound: (Boolean) -> Unit,
  onPredictive: (Boolean) -> Unit,
  onFavBrushes: (List<String>) -> Unit,
  onRecentBrushes: (List<String>) -> Unit,
  onCustomBrushes: (List<com.example.model.CustomBrushPreset>) -> Unit,
  onFavGradients: (List<com.example.model.FavoriteGradientPreset>) -> Unit,
  onPalettes: (List<com.example.model.ColorPalette>) -> Unit,
  onGestures: (GestureSettings) -> Unit,
  onUiCustom: (UiCustomizationSettings) -> Unit,
  recentColors: MutableList<Color>
) {
  onLiveSound(StudioPreferences.loadLiveCanvasSoundEnabled(context))
  onPredictive(StudioPreferences.loadPredictiveStrokeEnabled(context))
  onFavBrushes(CustomBrushManager.loadFavoriteCodes(context))
  onRecentBrushes(CustomBrushManager.loadRecentCodes(context))
  onCustomBrushes(CustomBrushManager.loadCustomBrushes(context))
  onFavGradients(CustomBrushManager.loadFavoriteGradients(context))
  onPalettes(ColorPaletteManager.loadPalettes(context))
  onGestures(StudioPreferences.loadGestureSettings(context))
  onUiCustom(StudioPreferences.loadUiCustomization(context))
  recentColors.clear()
  recentColors.addAll(StudioPreferences.loadRecentColors(context).map { Color(it) })
  Toast.makeText(context, "সেটিংস সফলভাবে রিস্টোর হয়েছে", Toast.LENGTH_SHORT).show()
}

