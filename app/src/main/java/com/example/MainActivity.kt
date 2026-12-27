package com.example

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.safeDrawingPadding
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.DraftRepository
import com.example.data.DraftSnapshot
import com.example.data.StudioPreferences
import com.example.ui.DraftGalleryDialog
import kotlinx.coroutines.delay
import com.example.model.CanvasPresets
import com.example.model.CanvasSize
import com.example.model.Layer
import com.example.model.LayerType
import com.example.model.PencilPalette
import com.example.model.PencilStroke
import com.example.model.StrokePoint
import com.example.model.UndoActionItem
import com.example.ui.AddShapeDialog
import com.example.ui.AddTextDialog
import com.example.ui.BrushLibraryDialog
import com.example.ui.CanvasSizeDialog
import com.example.ui.ColorWheelDialog
import com.example.ui.GalleryExporter
import com.example.ui.ImageTransformDialog
import com.example.ui.RecordingOverlay
import com.example.ui.RecordingPlaybackDialog
import com.example.ui.SketchbookCanvas
import com.example.ui.SketchbookLayerPanel
import com.example.ui.SketchbookTopBar
import com.example.ui.StudioToolDock
import com.example.ui.ToolsMenuDialog
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

class MainActivity : ComponentActivity() {

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    setContent {
      MyApplicationTheme {
        SketchbookAppScreen()
      }
    }
  }

  override fun onDestroy() {
    super.onDestroy()
    // Wipe history & temp cache completely when exiting app
    try {
      cacheDir.listFiles()?.forEach { it.deleteRecursively() }
    } catch (e: Exception) {
      e.printStackTrace()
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
  var isToolsMenuOpen by remember { mutableStateOf(false) }
  var isPlaybackDialogOpen by remember { mutableStateOf(false) }
  var isImageTransformDialogOpen by remember { mutableStateOf(false) }
  var isAddTextDialogOpen by remember { mutableStateOf(false) }
  var isAddShapeDialogOpen by remember { mutableStateOf(false) }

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

  // Safety & Warning Modals (to prevent accidental recording stop or canvas reset)
  var showRecordStopConfirmDialog by remember { mutableStateOf(false) }
  var showCanvasResetConfirmDialog by remember { mutableStateOf(false) }
  var showClearLayerConfirmDialog by remember { mutableStateOf(false) }
  var showUndoHistoryDialog by remember { mutableStateOf(false) }

  // Stroke Undo / Redo History & Invalidation Counter
  var canvasRevision by remember { mutableLongStateOf(0L) }
  val undoStack = remember { mutableStateListOf<UndoActionItem>() }
  val redoStack = remember { mutableStateListOf<UndoActionItem>() }

  // Wipe history on disposal/exit
  DisposableEffect(Unit) {
    onDispose {
      undoStack.clear()
      redoStack.clear()
      recordedStrokesForTarget.clear()
      try {
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
      } catch (e: Exception) {}
    }
  }

  // Common Undo Handler (আগের সমস্ত হিস্টোরি স্ট্রোক এক এক করে সম্পূর্ণ মুছে ফেলার নিখুঁত সিস্টেম)
  val performUndo: () -> Unit = {
    var undone = false
    if (undoStack.isNotEmpty()) {
      val item = undoStack.removeLast()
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
          if (!item.isErased) {
            // ড্রয়িং স্ট্রোক মুছে ফেলা (Undo Draw)
            val removed = targetL.strokes.removeAll { it.id == item.stroke.id }
            if (!removed && targetL.strokes.isNotEmpty()) {
              targetL.strokes.removeLast()
            }
            redoStack.add(UndoActionItem(item.layerId, item.stroke, isErased = false))
            if (isLiveRecording && item.layerId == recTargetLayerId) {
              recordedStrokesForTarget.removeAll { it.id == item.stroke.id }
            }
            undone = true
          } else {
            // ইরেজ করা স্ট্রোক পুনরায় ফিরিয়ে আনা (Undo Erase)
            targetL.strokes.add(item.stroke)
            redoStack.add(UndoActionItem(item.layerId, item.stroke, isErased = true))
            if (isLiveRecording && item.layerId == recTargetLayerId) {
              recordedStrokesForTarget.add(item.stroke)
            }
            undone = true
          }
        }
      }
    }

    if (!undone) {
      // Fallback: undoStack শেষ হয়ে গেলেও একটিভ লেয়ার বা পূর্বের ড্রয়িং লেয়ার থেকে আগের স্ট্রোক মুছুন
      val targetL = activeLayer?.takeIf { it.strokes.isNotEmpty() }
        ?: layers.firstOrNull { it.type == LayerType.DRAWING && it.strokes.isNotEmpty() }
      if (targetL != null && targetL.strokes.isNotEmpty()) {
        val stroke = targetL.strokes.removeLast()
        redoStack.add(UndoActionItem(targetL.id, stroke, isErased = false))
        if (isLiveRecording && targetL.id == recTargetLayerId) {
          recordedStrokesForTarget.removeAll { it.id == stroke.id }
        }
        undone = true
      }
    }

    if (undone) {
      canvasRevision++
    }
  }

  // Multi-step Undo Handler (আগের একাধিক স্ট্রোক একসাথে মোছা)
  val performUndoMultiple: (Int) -> Unit = { count ->
    var executed = 0
    repeat(count) {
      if (undoStack.isNotEmpty() || layers.any { it.type == LayerType.DRAWING && it.strokes.isNotEmpty() }) {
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

  // Common Redo Handler
  val performRedo: () -> Unit = {
    if (redoStack.isNotEmpty()) {
      val item = redoStack.removeLast()
      val targetL = layers.find { it.id == item.layerId }
      if (targetL != null) {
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
          if (!item.isErased) {
            targetL.strokes.add(item.stroke)
            undoStack.add(UndoActionItem(item.layerId, item.stroke, isErased = false))
            if (isLiveRecording && item.layerId == recTargetLayerId) {
              recordedStrokesForTarget.add(item.stroke)
            }
          } else {
            targetL.strokes.removeAll { it.id == item.stroke.id }
            undoStack.add(UndoActionItem(item.layerId, item.stroke, isErased = true))
            if (isLiveRecording && item.layerId == recTargetLayerId) {
              recordedStrokesForTarget.removeAll { it.id == item.stroke.id }
            }
          }
        }
        canvasRevision++
      }
    }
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

      // Vertically center the starter sketch on the 1080x1920 Reels canvas
      val yShift = (currentCanvasSize.height - 1080f) / 2f

      // Cap outline
      lCaricature.strokes.add(
        makeStroke(listOf(
          Offset(360f, 260f + yShift), Offset(420f, 210f + yShift), Offset(540f, 200f + yShift),
          Offset(660f, 220f + yShift), Offset(740f, 310f + yShift), Offset(710f, 340f + yShift),
          Offset(480f, 330f + yShift), Offset(360f, 310f + yShift), Offset(360f, 260f + yShift)
        ), 4.2f)
      )

      // Face contour
      lCaricature.strokes.add(
        makeStroke(listOf(
          Offset(340f, 400f + yShift), Offset(320f, 460f + yShift), Offset(340f, 520f + yShift),
          Offset(420f, 580f + yShift), Offset(520f, 600f + yShift), Offset(630f, 570f + yShift),
          Offset(720f, 490f + yShift), Offset(740f, 410f + yShift)
        ), 4.2f)
      )

      // Eyes & Eyebrows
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

      // Smile & Beard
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

      // Shirt & Shoulders
      lCaricature.strokes.add(
        makeStroke(listOf(
          Offset(280f, 750f + yShift), Offset(360f, 650f + yShift), Offset(450f, 620f + yShift),
          Offset(540f, 630f + yShift), Offset(650f, 650f + yShift), Offset(750f, 750f + yShift)
        ), 4.2f)
      )

      // Layer 3: Detail & Live Recording Target
      val lDetail = Layer(
        id = UUID.randomUUID().toString(),
        name = "Layer 3: Live Drawing (রেকর্ড টার্গেট)",
        type = LayerType.DRAWING,
        isRecTarget = true
      )

      layers.addAll(listOf(lDetail, lCaricature, lPaper))
      activeLayerId = lDetail.id
      recTargetLayerId = lDetail.id

      // Register initial caricature sketch strokes into undo history so they can also be undone!
      lCaricature.strokes.forEach { stroke ->
        undoStack.add(UndoActionItem(lCaricature.id, stroke, isErased = false))
      }
    }
  }

  val saveCurrentDraft: (Boolean) -> Unit = { showToast ->
    if (layers.isNotEmpty()) {
      val snapshot = DraftSnapshot(
        draftId = currentDraftId,
        title = currentDraftTitle,
        canvasSize = currentCanvasSize,
        canvasBackgroundColor = canvasBackgroundColor,
        paperTexture = paperTexture,
        layers = layers.toList(),
        activeLayerId = activeLayerId,
        recTargetLayerId = recTargetLayerId,
        recordedStrokes = recordedStrokesForTarget.toList()
      )
      coroutineScope.launch {
        try {
          draftRepository.saveDraft(snapshot)
          StudioPreferences.saveLastDraftId(context, currentDraftId)
          val timeStr = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
          lastAutoSaveLabel = timeStr
          hasAutoSaved = true
          if (showToast) {
            Toast.makeText(context, "ড্রাফট সেভ হয়েছে / Draft saved", Toast.LENGTH_SHORT).show()
          }
        } catch (_: Exception) {}
      }
    }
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
        undoStack.clear()
        redoStack.clear()
        canvasRevision++
        StudioPreferences.saveLastDraftId(context, currentDraftId)
        fitCanvasToViewport(currentCanvasSize)
        hasAutoSaved = true
        Toast.makeText(context, "ড্রাফট খোলা হয়েছে: ${snap.title}", Toast.LENGTH_SHORT).show()
      }
    }
  }

  val startFreshCanvas: () -> Unit = {
    currentDraftId = UUID.randomUUID().toString()
    val num = savedDrafts.size + 1
    currentDraftTitle = "Sketch #$num"
    canvasBackgroundColor = Color.White
    canvasBackgroundImage = null
    paperTexture = com.example.model.PaperTextureType.COLD_PRESS
    val bgLayer = Layer(
      id = UUID.randomUUID().toString(),
      name = "Background Paper (কাগজ)",
      type = LayerType.BACKGROUND,
      backgroundColor = Color.White,
      paperTexture = paperTexture
    )
    val drawLayer = Layer(
      id = UUID.randomUUID().toString(),
      name = "Layer 1: Drawing",
      type = LayerType.DRAWING,
      isRecTarget = true
    )
    layers.clear()
    layers.addAll(listOf(drawLayer, bgLayer))
    activeLayerId = drawLayer.id
    recTargetLayerId = drawLayer.id
    recordedStrokesForTarget.clear()
    undoStack.clear()
    redoStack.clear()
    isLiveRecording = false
    recordingElapsedSeconds = 0
    canvasRevision++
    StudioPreferences.saveLastDraftId(context, currentDraftId)
    fitCanvasToViewport(currentCanvasSize)
    saveCurrentDraft(false)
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
          undoStack.clear()
          redoStack.clear()
          canvasRevision++
          hasAutoSaved = true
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

  // Immediate safety auto-save when the user leaves the app
  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_STOP && layers.any { it.strokes.isNotEmpty() || it.type == LayerType.IMAGE }) {
        saveCurrentDraft(false)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  val recTargetLayer = layers.find { it.id == recTargetLayerId } ?: layers.firstOrNull()

  // Handle back button to dismiss panels
  BackHandler(
    enabled = isLayerPanelOpen || isBrushLibraryOpen || isColorWheelOpen || isToolsMenuOpen ||
      isPlaybackDialogOpen || isCanvasSizeDialogOpen || isImageTransformDialogOpen ||
      isAddTextDialogOpen || isAddShapeDialogOpen || isImageEditMode || showUndoHistoryDialog ||
      isSymmetryStabilizerDialogOpen || isDraftGalleryOpen || isEyedropperMode ||
      selectionMode != com.example.ui.SelectionMode.OFF
  ) {
    if (selectionMode != com.example.ui.SelectionMode.OFF) selectionMode = com.example.ui.SelectionMode.OFF
    else if (isEyedropperMode) isEyedropperMode = false
    else if (isDraftGalleryOpen) isDraftGalleryOpen = false
    else if (isSymmetryStabilizerDialogOpen) isSymmetryStabilizerDialogOpen = false
    else if (showUndoHistoryDialog) showUndoHistoryDialog = false
    else if (isImageEditMode) isImageEditMode = false
    else if (isLayerPanelOpen) isLayerPanelOpen = false
    else if (isCanvasSizeDialogOpen) isCanvasSizeDialogOpen = false
    else if (isImageTransformDialogOpen) isImageTransformDialogOpen = false
    else if (isAddTextDialogOpen) isAddTextDialogOpen = false
    else if (isAddShapeDialogOpen) isAddShapeDialogOpen = false
    else if (isBrushLibraryOpen) isBrushLibraryOpen = false
    else if (isColorWheelOpen) isColorWheelOpen = false
    else if (isToolsMenuOpen) isToolsMenuOpen = false
    else if (isPlaybackDialogOpen) isPlaybackDialogOpen = false
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(0xFFE8EDF2)) // Light Modern studio stone desk
      .safeDrawingPadding()
      .testTag("sketchbook_studio_root")
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      // 1. Sketchbook Top Toolbar (Fixed at top with high zIndex so zoom never covers it!)
      SketchbookTopBar(
        modifier = Modifier.fillMaxWidth().zIndex(30f),
        canUndo = undoStack.isNotEmpty() || layers.any { it.type == LayerType.DRAWING && it.strokes.isNotEmpty() },
        canRedo = redoStack.isNotEmpty(),
        currentColor = brushColor,
        isLayerPanelOpen = isLayerPanelOpen,
        layersCount = layers.size,
        onMenuClick = {
          showCanvasResetConfirmDialog = true
        },
        onUndoClick = performUndo,
        onRedoClick = performRedo,
        onUndoLongClick = { showUndoHistoryDialog = true },
        onRedoLongClick = { performRedoMultiple(3) },
        onSavePhotoClick = {
          // SAVE FULL ARTWORK AS PHOTO TO GALLERY (ফটোগ্রাফ সেভ - ক্যানভাস কালার ও ব্যাকগ্রাউন্ড সহ)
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
        },
        onToolsClick = { isToolsMenuOpen = true },
        onBrushLibraryClick = { isBrushLibraryOpen = true },
        onColorWheelClick = { isColorWheelOpen = true },
        onLayersClick = { isLayerPanelOpen = !isLayerPanelOpen },
        onFitClick = {
          fitCanvasToViewport(currentCanvasSize)
        },
        onDraftsClick = {
          saveCurrentDraft(false)
          isDraftGalleryOpen = true
        },
        isAutoSaved = hasAutoSaved,
        isCanvasFlipped = isCanvasFlipped,
        onToggleFlipCanvas = {
          isCanvasFlipped = !isCanvasFlipped
          Toast.makeText(
            context,
            if (isCanvasFlipped) "ক্যানভাস মিরর ফ্লিপ চালু" else "ক্যানভাস স্বাভাবিক ভিউতে ফিরেছে",
            Toast.LENGTH_SHORT
          ).show()
        },
        isSelectionActive = selectionMode != com.example.ui.SelectionMode.OFF,
        onSelectClick = {
          if (selectionMode == com.example.ui.SelectionMode.OFF) {
            if (activeLayer?.type != LayerType.DRAWING || activeLayer.locked) {
              Toast.makeText(context, "সিলেকশন করতে আনলক করা ড্রয়িং লেয়ার নির্বাচন করুন", Toast.LENGTH_SHORT).show()
            } else {
              selectionMode = com.example.ui.SelectionMode.LASSO
              isPanMode = false
              isEraser = false
              isEyedropperMode = false
              isImageEditMode = false
            }
          } else {
            selectionMode = com.example.ui.SelectionMode.OFF
          }
        }
      )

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
              activeLayer.strokes.add(stroke)
              undoStack.add(UndoActionItem(activeLayer.id, stroke, isErased = false))
              redoStack.clear()
              canvasRevision++

              if (isLiveRecording && activeLayer.id == recTargetLayerId) {
                lastDrawActivityMs = System.currentTimeMillis()
                recordedStrokesForTarget.add(stroke)
              }
            }
          },
          onStrokeErased = { erasedStroke ->
            if (activeLayer != null) {
              undoStack.add(UndoActionItem(activeLayer.id, erasedStroke, isErased = true))
              redoStack.clear()
              canvasRevision++
              if (isLiveRecording && activeLayer.id == recTargetLayerId) {
                recordedStrokesForTarget.removeAll { it.id == erasedStroke.id }
              }
            }
          }
        )

        // Ultra-Compact Live Recording Active Banner
        if (isLiveRecording) {
          Box(modifier = Modifier.align(Alignment.TopCenter)) {
            RecordingOverlay(
              layerName = recTargetLayer?.name ?: "Layer",
              recordedSeconds = recordingElapsedSeconds,
              recordedStrokeCount = recordedStrokesForTarget.size,
              onPausePreviewClick = {
                showRecordStopConfirmDialog = true
              }
            )
          }
        }

        // 1. Right-Edge Floating Layer Pull-Tab (মোবাইলে সবসময় ডান প্রান্তে সহজে লেয়ার বের করার জন্য হ্যান্ডেল)
        if (!isLayerPanelOpen) {
          Box(
            modifier = Modifier
              .align(Alignment.CenterEnd)
              .zIndex(25f)
              .clip(RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp))
              .shadow(elevation = 8.dp)
              .background(Color(0xFF0F172A))
              .border(
                width = 1.5.dp,
                color = Color(0xFF38BDF8),
                shape = RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp)
              )
              .clickable { isLayerPanelOpen = true }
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
                contentDescription = "Open Layers",
                tint = Color(0xFF38BDF8),
                modifier = Modifier.size(20.dp)
              )
              Text(
                text = "লেয়ার",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
              )
              Box(
                modifier = Modifier
                  .clip(CircleShape)
                  .background(Color(0xFF007ACC))
                  .padding(horizontal = 5.dp, vertical = 1.dp)
              ) {
                Text(
                  text = "${layers.size}",
                  fontSize = 10.sp,
                  fontWeight = FontWeight.ExtraBold,
                  color = Color.White
                )
              }
              Text(
                text = "◀",
                fontSize = 12.sp,
                color = Color(0xFF38BDF8),
                fontWeight = FontWeight.Bold
              )
            }
          }
        }

        // 2. Right-Side Layer Drawer with Backdrop Scrim and Collapse Handle
        if (isLayerPanelOpen) {
          Box(modifier = Modifier.fillMaxSize().zIndex(35f)) {
            // Touch-outside Scrim to close layers
            Box(
              modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.25f))
                .clickable { isLayerPanelOpen = false }
            )

            // Panel with attached collapse handle aligned to CenterEnd
            Row(
              modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight(),
              verticalAlignment = Alignment.CenterVertically
            ) {
              // Attached Collapse Tab on the left edge of panel (ট্যাপ করলেই সহজে ভেতরে ঢুকে যাবে)
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(topStart = 14.dp, bottomStart = 14.dp))
                  .shadow(elevation = 6.dp)
                  .background(Color(0xFF0F172A))
                  .border(
                    width = 1.5.dp,
                    color = Color(0xFF38BDF8),
                    shape = RoundedCornerShape(topStart = 14.dp, bottomStart = 14.dp)
                  )
                  .clickable { isLayerPanelOpen = false }
                  .padding(horizontal = 6.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
              ) {
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  Text("▶", fontSize = 14.sp, color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold)
                  Text("বন্ধ", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold)
                }
              }

              // The Layer Panel
              SketchbookLayerPanel(
                layers = layers,
                activeLayerId = activeLayerId,
                recTargetLayerId = recTargetLayerId,
                onSelectLayer = { activeLayerId = it },
                onSetRecTarget = { targetId ->
                  recTargetLayerId = targetId
                  layers.forEach { it.isRecTarget = (it.id == targetId) }
                  recordedStrokesForTarget.clear()
                  isLiveRecording = true
                  recordingElapsedSeconds = 0
                  Toast.makeText(
                    context,
                    "রেকর্ডিং শুরু: শুধুমাত্র '${layers.find { it.id == targetId }?.name}' রেকর্ড হবে!",
                    Toast.LENGTH_SHORT
                  ).show()
                },
                onToggleVisibility = { id ->
                  val idx = layers.indexOfFirst { it.id == id }
                  if (idx >= 0) {
                    layers[idx] = layers[idx].copy(visible = !layers[idx].visible)
                    canvasRevision++
                  }
                },
                onUpdateOpacity = { id, newOpacity ->
                  val idx = layers.indexOfFirst { it.id == id }
                  if (idx >= 0) {
                    layers[idx] = layers[idx].copy(opacity = newOpacity)
                    canvasRevision++
                  }
                },
                onSelectBackgroundColor = { color ->
                  val idx = layers.indexOfFirst { it.type == LayerType.BACKGROUND }
                  if (idx >= 0) {
                    layers[idx] = layers[idx].copy(backgroundColor = color)
                    canvasBackgroundColor = color
                    canvasRevision++
                  }
                },
                onAddLayer = {
                  val newL = Layer(name = "Layer ${layers.size + 1}", type = LayerType.DRAWING)
                  layers.add(0, newL)
                  activeLayerId = newL.id
                  canvasRevision++
                },
                onAddImageLayer = {
                  photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                  )
                },
                onTransformImageLayer = {
                  isImageEditMode = true
                },
                onDeleteLayer = { id ->
                  if (layers.size > 1) {
                    layers.removeAll { it.id == id }
                    if (activeLayerId == id) activeLayerId = layers.first().id
                    if (recTargetLayerId == id) recTargetLayerId = layers.first().id
                    canvasRevision++
                  }
                },
                onColorWheelClick = { isColorWheelOpen = true },
                onToggleAlphaLock = { id ->
                  val idx = layers.indexOfFirst { it.id == id }
                  if (idx >= 0) {
                    val updated = layers[idx].copy(isAlphaLocked = !layers[idx].isAlphaLocked)
                    layers[idx] = updated
                    canvasRevision++
                    Toast.makeText(context, if (updated.isAlphaLocked) "🔒 আলফা লক চালু: শুধুমাত্র আঁকা রেখার ভেতরে রঙ থাকবে" else "🔓 আলফা লক বন্ধ", Toast.LENGTH_SHORT).show()
                  }
                },
                onToggleClippingMask = { id ->
                  val idx = layers.indexOfFirst { it.id == id }
                  if (idx >= 0) {
                    val updated = layers[idx].copy(isClippingMask = !layers[idx].isClippingMask)
                    layers[idx] = updated
                    canvasRevision++
                    Toast.makeText(context, if (updated.isClippingMask) "✂️ ক্লিপিং মাস্ক চালু" else "✂️ ক্লিপিং মাস্ক বন্ধ", Toast.LENGTH_SHORT).show()
                  }
                },
                onMoveLayerUp = { id ->
                  val idx = layers.indexOfFirst { it.id == id }
                  if (idx > 0 && layers[idx].type != LayerType.BACKGROUND) {
                    val item = layers.removeAt(idx)
                    layers.add(idx - 1, item)
                    canvasRevision++
                  }
                },
                onMoveLayerDown = { id ->
                  val idx = layers.indexOfFirst { it.id == id }
                  if (idx >= 0 && idx + 1 < layers.size &&
                    layers[idx].type != LayerType.BACKGROUND &&
                    layers[idx + 1].type != LayerType.BACKGROUND
                  ) {
                    val item = layers.removeAt(idx)
                    layers.add(idx + 1, item)
                    canvasRevision++
                  }
                },
                onRenameLayer = { id, newName ->
                  val idx = layers.indexOfFirst { it.id == id }
                  val trimmed = newName.trim()
                  if (idx >= 0 && trimmed.isNotEmpty()) {
                    layers[idx] = layers[idx].copy(name = trimmed)
                    canvasRevision++
                    Toast.makeText(context, "নাম পরিবর্তন: '$trimmed'", Toast.LENGTH_SHORT).show()
                  }
                },
                onDuplicateLayer = { id ->
                  val idx = layers.indexOfFirst { it.id == id }
                  if (idx >= 0) {
                    val src = layers[idx]
                    val copiedStrokes = mutableStateListOf<PencilStroke>().apply {
                      addAll(src.strokes.map { it.copy(id = UUID.randomUUID().toString()) })
                    }
                    val dup = src.copy(
                      id = UUID.randomUUID().toString(),
                      name = "${src.name} Copy",
                      isRecTarget = false,
                      strokes = copiedStrokes
                    )
                    layers.add(idx, dup)
                    activeLayerId = dup.id
                    canvasRevision++
                    Toast.makeText(context, "ডুপ্লিকেট তৈরি: '${dup.name}'", Toast.LENGTH_SHORT).show()
                  }
                },
                onToggleLayerLock = { id ->
                  val idx = layers.indexOfFirst { it.id == id }
                  if (idx >= 0) {
                    val updated = layers[idx].copy(locked = !layers[idx].locked)
                    layers[idx] = updated
                    canvasRevision++
                    Toast.makeText(
                      context,
                      if (updated.locked) "🔒 '${updated.name}' লক করা হয়েছে" else "🔓 '${updated.name}' আনলক হয়েছে",
                      Toast.LENGTH_SHORT
                    ).show()
                  }
                },
                onMergeLayerDown = { id ->
                  val idx = layers.indexOfFirst { it.id == id }
                  if (idx >= 0 && idx + 1 < layers.size) {
                    val upper = layers[idx]
                    val lower = layers[idx + 1]
                    if (upper.type == LayerType.DRAWING && lower.type == LayerType.DRAWING && !lower.locked) {
                      lower.strokes.addAll(upper.strokes)
                      layers.removeAt(idx)
                      activeLayerId = lower.id
                      if (recTargetLayerId == id) recTargetLayerId = lower.id
                      canvasRevision++
                      Toast.makeText(
                        context,
                        "'${upper.name}' নিচের '${lower.name}' লেয়ারে মার্জ হয়েছে",
                        Toast.LENGTH_SHORT
                      ).show()
                    } else if (lower.locked) {
                      Toast.makeText(context, "নিচের লেয়ারটি লক করা আছে!", Toast.LENGTH_SHORT).show()
                    }
                  }
                },
                onUpdateBlendMode = { id, newMode ->
                  val idx = layers.indexOfFirst { it.id == id }
                  if (idx >= 0) {
                    layers[idx] = layers[idx].copy(blendMode = newMode)
                    canvasRevision++
                    Toast.makeText(context, "ব্লেন্ড মোড: ${newMode.label}", Toast.LENGTH_SHORT).show()
                  }
                },
                onClose = { isLayerPanelOpen = false }
              )
            }
          }
        }
      }

      // 3. Dedicated Bottom Studio Tool Dock (Pencil, Eraser, Move/Pan, Pen, Marker, Hand Color, Record)
      StudioToolDock(
        modifier = Modifier.fillMaxWidth().zIndex(30f),
        activePencil = activePencil,
        onSelectPencil = { p ->
          activePencil = p
          isEraser = false
          isPanMode = false
          isImageEditMode = false
          brushColor = p.graphiteColor
          brushSize = p.baseWidth
        },
        brushColor = brushColor,
        onSelectColor = { c ->
          brushColor = c
          recordRecentColor(c)
          isEraser = false
          isPanMode = false
        },
        brushSize = brushSize,
        onUpdateSize = { brushSize = it },
        brushOpacity = brushOpacity,
        onUpdateOpacity = { brushOpacity = it },
        isEraser = isEraser,
        onToggleEraser = { eraserOn ->
          isEraser = eraserOn
          isPanMode = false
          isImageEditMode = false
          if (eraserOn) {
            brushSize = 18.0f
          } else {
            brushSize = activePencil.baseWidth
          }
        },
        isPanMode = isPanMode,
        onTogglePanMode = { isPanMode = it },
        onOpenColorWheel = { isColorWheelOpen = true },
        isRecording = isLiveRecording,
        targetLayerName = recTargetLayer?.name ?: "Layer",
        onToggleRecord = {
          if (isLiveRecording) {
            showRecordStopConfirmDialog = true
          } else {
            recTargetLayerId = activeLayerId
            layers.forEach { it.isRecTarget = (it.id == activeLayerId) }
            recordedStrokesForTarget.clear()
            recordingElapsedSeconds = 0
            isLiveRecording = true
            Toast.makeText(
              context,
              "রেকর্ড শুরু: শুধুমাত্র '${activeLayer?.name}' রেকর্ড হচ্ছে। এখন এর উপর ড্র করুন!",
              Toast.LENGTH_LONG
            ).show()
          }
        },
        isLayerPanelOpen = isLayerPanelOpen,
        layersCount = layers.size,
        onToggleLayers = { isLayerPanelOpen = !isLayerPanelOpen },
        onUndo = performUndo,
        onUndoLongClick = { showUndoHistoryDialog = true },
        symmetryMode = symmetryMode,
        onOpenSymmetry = { isSymmetryStabilizerDialogOpen = true },
        stabilizerStrength = stabilizerStrength,
        onOpenStabilizer = { isSymmetryStabilizerDialogOpen = true },
        isGridActive = artistGridConfig.type != com.example.model.ProportionGridType.OFF,
        onOpenGrid = { isArtistGridDialogOpen = true },
        paperTexture = paperTexture,
        onOpenPaperTexture = { isPaperTextureDialogOpen = true },
        isTracingTextActive = layers.any { it.type == LayerType.TEXT && it.visible },
        onOpenTracingText = { isAddTextDialogOpen = true },
        isEyedropperMode = isEyedropperMode,
        onToggleEyedropper = { enabled ->
          isEyedropperMode = enabled
          if (enabled) {
            isPanMode = false
            isEraser = false
            isImageEditMode = false
          }
        },
        recentColors = recentColors.toList()
      )
    }

    // 4. Modals & Dialogs

    // Canvas Size & Background Dialog (A4, A5, Square, Custom, Color, Image)
    if (isCanvasSizeDialogOpen) {
      CanvasSizeDialog(
        currentCanvasSize = currentCanvasSize,
        currentCanvasColor = canvasBackgroundColor,
        currentBackgroundImage = canvasBackgroundImage,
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
          bgPhotoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
          )
        },
        onDismiss = { isCanvasSizeDialogOpen = false }
      )
    }

    // Image Transform Dialog (Numeric Pos X, Pos Y, Scale, Rotation, Fit)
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
        onDismiss = { isImageTransformDialogOpen = false }
      )
    }

    // Tracing Text Guide Dialog (Bangla & English Calligraphy Fonts — excluded from export)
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
            // Place tracing text guide right ABOVE the background layer so user traces directly on top
            val bgIndex = layers.indexOfLast { it.type == LayerType.BACKGROUND }
            if (bgIndex >= 0) {
              layers.add(bgIndex, lText)
            } else {
              layers.add(lText)
            }
          }
          // Ensure active layer stays a DRAWING layer so user can trace immediately!
          if (activeLayer?.type != LayerType.DRAWING) {
            val drawLayer = layers.find { it.type == LayerType.DRAWING }
            if (drawLayer != null) {
              activeLayerId = drawLayer.id
            }
          }
          canvasRevision++
          Toast.makeText(
            context,
            "ট্রেসিং গাইড প্রস্তুত! এখন এর ওপর হাত ঘোরান (এক্সপোর্টে আসবে না)",
            Toast.LENGTH_LONG
          ).show()
        },
        onDismiss = { isAddTextDialogOpen = false }
      )
    }

    // Add Shape Dialog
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
          activeLayerId = lShape.id
          Toast.makeText(context, "শেপ লেয়ার যোগ করা হয়েছে", Toast.LENGTH_SHORT).show()
        },
        onDismiss = { isAddShapeDialogOpen = false }
      )
    }

    // Tools Menu (3x3 grid)
    if (isToolsMenuOpen) {
      ToolsMenuDialog(
        onDismiss = { isToolsMenuOpen = false },
        onRecordClick = {
          if (isLiveRecording) {
            showRecordStopConfirmDialog = true
          } else {
            recTargetLayerId = activeLayerId
            layers.forEach { it.isRecTarget = (it.id == activeLayerId) }
            recordedStrokesForTarget.clear()
            recordingElapsedSeconds = 0
            isLiveRecording = true
            Toast.makeText(
              context,
              "নির্দিষ্ট লেয়ার রেকর্ড শুরু হয়েছে: '${activeLayer?.name}'. এখন এর ওপর ড্র করুন!",
              Toast.LENGTH_LONG
            ).show()
          }
        },
        onClearClick = {
          showUndoHistoryDialog = true
        },
        onAddTextClick = { isAddTextDialogOpen = true },
        onAddShapeClick = { isAddShapeDialogOpen = true },
        onAddPhotoClick = {
          photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
          )
        },
        onTransformPhotoClick = {
          if (activeLayer?.type == LayerType.IMAGE) {
            isImageEditMode = true
          } else {
            Toast.makeText(context, "প্রথমে একটি ছবি লেয়ার নির্বাচন করুন", Toast.LENGTH_SHORT).show()
          }
        },
        onOpenCanvasSetup = { isCanvasSizeDialogOpen = true },
        onOpenLayers = { isLayerPanelOpen = true },
        onSymmetryClick = { isSymmetryStabilizerDialogOpen = true },
        onStabilizerClick = { isSymmetryStabilizerDialogOpen = true },
        onGridClick = { isArtistGridDialogOpen = true },
        onPaperTextureClick = { isPaperTextureDialogOpen = true },
        onDraftsClick = {
          saveCurrentDraft(false)
          isDraftGalleryOpen = true
        },
        onEyedropperClick = {
          isEyedropperMode = true
          isPanMode = false
          isEraser = false
          isImageEditMode = false
        },
        isCanvasFlipped = isCanvasFlipped,
        onToggleFlipCanvas = {
          isCanvasFlipped = !isCanvasFlipped
          Toast.makeText(
            context,
            if (isCanvasFlipped) "ক্যানভাস মিরর ফ্লিপ চালু" else "ক্যানভাস স্বাভাবিক ভিউতে ফিরেছে",
            Toast.LENGTH_SHORT
          ).show()
        },
        onSelectTransformClick = {
          if (activeLayer?.type != LayerType.DRAWING || activeLayer.locked) {
            Toast.makeText(context, "সিলেকশন করতে আনলক করা ড্রয়িং লেয়ার নির্বাচন করুন", Toast.LENGTH_SHORT).show()
          } else {
            selectionMode = com.example.ui.SelectionMode.LASSO
            isPanMode = false
            isEraser = false
            isEyedropperMode = false
            isImageEditMode = false
          }
        }
      )
    }

    // Brush Library Modal
    if (isBrushLibraryOpen) {
      BrushLibraryDialog(
        activePencil = activePencil,
        brushSize = brushSize,
        brushOpacity = brushOpacity * activePencil.baseOpacity,
        brushColor = brushColor,
        isEraser = isEraser,
        paperTexture = paperTexture,
        onSelectPencil = { p ->
          if (p.isEraser) {
            isEraser = true
            brushSize = 18f
          } else {
            isEraser = false
            activePencil = p
            brushColor = p.graphiteColor
            brushSize = p.baseWidth
          }
        },
        onUpdateSize = { brushSize = it },
        onUpdateOpacity = { brushOpacity = it },
        onUpdatePencilPhysics = { tuned -> activePencil = tuned },
        onColorWheelClick = {
          isBrushLibraryOpen = false
          isColorWheelOpen = true
        },
        onDismiss = { isBrushLibraryOpen = false }
      )
    }

    // Hand/Touch Interactive Color Wheel
    if (isColorWheelOpen) {
      ColorWheelDialog(
        initialColor = brushColor,
        recentColors = recentColors.toList(),
        onColorSelected = {
          brushColor = it
          recordRecentColor(it)
          isEraser = false
        },
        onDismiss = { isColorWheelOpen = false }
      )
    }

    // Smart Symmetry Mirror & Streamline Stroke Stabilizer Dialog
    if (isSymmetryStabilizerDialogOpen) {
      com.example.ui.SymmetryStabilizerDialog(
        currentSymmetry = symmetryMode,
        currentStabilizer = stabilizerStrength,
        onSelectSymmetry = { symmetryMode = it },
        onSelectStabilizer = { stabilizerStrength = it },
        onDismiss = { isSymmetryStabilizerDialogOpen = false }
      )
    }

    // Artist Proportion Grid Dialog (৩x৩ / ৪x৪ / ৮x৮ ও ডায়াগনাল অনুপাত গাইড)
    if (isArtistGridDialogOpen) {
      com.example.ui.ArtistGridDialog(
        currentConfig = artistGridConfig,
        onUpdateConfig = {
          artistGridConfig = it
          canvasRevision++
        },
        onDismiss = { isArtistGridDialogOpen = false }
      )
    }

    // Textured Canvas Paper Dialog (Textures, Ratios 9:16/4:5/1:1/A4 & Ring-Bound/Washi Tape Frames)
    if (isPaperTextureDialogOpen) {
      com.example.ui.PaperTextureDialog(
        currentTexture = paperTexture,
        onSelectTexture = {
          paperTexture = it
          val bgLayer = layers.find { l -> l.type == LayerType.BACKGROUND }
          if (bgLayer != null) {
            bgLayer.paperTexture = it
            it.suggestedTintHex?.let { tintHex ->
              val tinted = Color(tintHex)
              canvasBackgroundColor = tinted
              bgLayer.backgroundColor = tinted
            }
          } else {
            it.suggestedTintHex?.let { tintHex ->
              canvasBackgroundColor = Color(tintHex)
            }
          }
          canvasRevision++
          Toast.makeText(context, "${it.title} পেপার টেক্সচার সক্রিয় হয়েছে", Toast.LENGTH_SHORT).show()
        },
        currentFormat = paperFormat,
        onSelectFormat = { preset ->
          val oldSize = currentCanvasSize
          val newW = 1080f
          val newH = (newW / preset.ratio).toInt().toFloat().coerceIn(720f, 2160f)
          val newSize = com.example.model.CanvasSize(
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
          paperFormat = preset
          currentCanvasSize = newSize
          fitCanvasToViewport(newSize)
          canvasRevision++
          Toast.makeText(context, "কাগজের সাইজ ${preset.label} (${preset.subtitle}) করা হয়েছে", Toast.LENGTH_SHORT).show()
        },
        currentFrame = paperFrameStyle,
        onSelectFrame = { frame ->
          paperFrameStyle = frame
          com.example.ui.StudioSceneRenderer.activePaperFrameStyle = frame
          canvasRevision++
          Toast.makeText(context, "ফ্রেম স্টাইল: ${frame.title}", Toast.LENGTH_SHORT).show()
        },
        onDismiss = { isPaperTextureDialogOpen = false }
      )
    }

    // Isolated Layer Recording Playback / Pause & Preview / Save to Gallery Dialog
    if (isPlaybackDialogOpen) {
      LaunchedEffect(Unit) {
        com.example.ui.AsmrSketchAudioGenerator.pausePreviewSound()
      }
      RecordingPlaybackDialog(
        canvasSize = currentCanvasSize,
        layerName = recTargetLayer?.name ?: "Target Layer",
        recordedStrokes = recordedStrokesForTarget.toList(),
        canvasColor = canvasBackgroundColor,
        canvasBgImage = canvasBackgroundImage,
        layers = layers.toList(),
        onResumeRecording = {
          isPlaybackDialogOpen = false
          isLiveRecording = true
          Toast.makeText(context, "রেকর্ডিং চালু রয়েছে: ড্র করতে থাকুন!", Toast.LENGTH_SHORT).show()
        },
        onRestartRecording = {
          recordedStrokesForTarget.clear()
          recordingElapsedSeconds = 0
          isPlaybackDialogOpen = false
          isLiveRecording = true
          Toast.makeText(context, "নতুন রেকর্ডিং শুরু হয়েছে!", Toast.LENGTH_SHORT).show()
        },
        onFinishRecording = {
          isLiveRecording = false
          isPlaybackDialogOpen = false
          Toast.makeText(context, "রেকর্ডিং সম্পূর্ণ হয়েছে", Toast.LENGTH_SHORT).show()
        },
        onShareClick = { videoUri ->
          if (videoUri != null) {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
              type = "video/mp4"
              putExtra(Intent.EXTRA_STREAM, videoUri)
              putExtra(Intent.EXTRA_SUBJECT, "Reels Video: ${recTargetLayer?.name ?: "Artwork"}")
              addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try {
              context.startActivity(Intent.createChooser(shareIntent, "Share Reels MP4"))
            } catch (_: Exception) {
              Toast.makeText(context, "ভিডিও শেয়ার করার অ্যাপ পাওয়া যায়নি", Toast.LENGTH_SHORT).show()
            }
          } else {
            Toast.makeText(context, "শেয়ার করার আগে রিলস ভিডিও এক্সপোর্ট ও সেভ করুন", Toast.LENGTH_LONG).show()
          }
        },
        onDismiss = {
          isPlaybackDialogOpen = false
        }
      )
    }

    // 1. Safety Modal: Stop / Discard Recording Warning
    if (showRecordStopConfirmDialog) {
      AlertDialog(
        onDismissRequest = { showRecordStopConfirmDialog = false },
        title = {
          Text("🎬 রেকর্ডিং নিয়ন্ত্রণ ও সতর্কতা", fontWeight = FontWeight.Bold, fontSize = 15.sp)
        },
        text = {
          Text(
            "আপনার '${recTargetLayer?.name}' লেয়ারের ${recordedStrokesForTarget.size}টি স্ট্রোক রেকর্ড করা হয়েছে (${recordingElapsedSeconds} সেকেন্ড)।\n\nআপনি কি রেকর্ডিং সেভ করে প্রিভিউ দেখতে চান, ড্র চালিয়ে যেতে চান, নাকি বাতিল করে রিসেট করতে চান?",
            fontSize = 13.sp
          )
        },
        confirmButton = {
          Button(
            onClick = {
              showRecordStopConfirmDialog = false
              isPlaybackDialogOpen = true
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF007ACC))
          ) {
            Text("💾 সেভ ও প্রিভিউ দেখুন", fontSize = 12.sp)
          }
        },
        dismissButton = {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
              onClick = {
                showRecordStopConfirmDialog = false
                isLiveRecording = false
                recordedStrokesForTarget.clear()
                recordingElapsedSeconds = 0
                Toast.makeText(context, "রেকর্ডিং বাতিল ও রিসেট করা হয়েছে", Toast.LENGTH_SHORT).show()
              }
            ) {
              Text("⚠️ বাতিল ও রিসেট", fontSize = 11.sp, color = Color(0xFFDC2626))
            }
            Button(
              onClick = { showRecordStopConfirmDialog = false },
              colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A))
            ) {
              Text("▶ ড্র চালিয়ে যান", fontSize = 11.sp)
            }
          }
        }
      )
    }

    // 2. Safety Modal: Canvas & History Reset Warning
    if (showCanvasResetConfirmDialog) {
      AlertDialog(
        onDismissRequest = { showCanvasResetConfirmDialog = false },
        title = {
          Text("⚠️ ক্যানভাস ও হিস্ট্রি রিসেট", fontWeight = FontWeight.Bold, fontSize = 15.sp)
        },
        text = {
          Text(
            "সতর্কতা: ক্যানভাস রিসেট করলে সমস্ত আনডু/রিডু হিস্ট্রি এবং রেকর্ড করা স্ট্রোকগুলো স্থায়ীভাবে মুছে যাবে। আপনি কি নিশ্চিত?",
            fontSize = 13.sp
          )
        },
        confirmButton = {
          Button(
            onClick = {
              showCanvasResetConfirmDialog = false
              undoStack.clear()
              redoStack.clear()
              recordedStrokesForTarget.clear()
              recordingElapsedSeconds = 0
              isLiveRecording = false
              Toast.makeText(context, "ক্যানভাস হিস্ট্রি ও রেকর্ডিং রিসেট করা হয়েছে", Toast.LENGTH_SHORT).show()
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
          ) {
            Text("হ্যাঁ, রিসেট করুন", fontSize = 12.sp)
          }
        },
        dismissButton = {
          OutlinedButton(onClick = { showCanvasResetConfirmDialog = false }) {
            Text("বাতিল", fontSize = 12.sp)
          }
        }
      )
    }

    // 3. Safety Modal: Clear Active Layer Warning
    if (showClearLayerConfirmDialog) {
      AlertDialog(
        onDismissRequest = { showClearLayerConfirmDialog = false },
        title = {
          Text("⚠️ লেয়ার ড্রয়িং মুছুন", fontWeight = FontWeight.Bold, fontSize = 15.sp)
        },
        text = {
          Text(
            "সতর্কতা: '${activeLayer?.name}' লেয়ারের সমস্ত অঙ্কিত দাগ মুছে যাবে! আপনি কি মুছে ফেলতে চান?",
            fontSize = 13.sp
          )
        },
        confirmButton = {
          Button(
            onClick = {
              showClearLayerConfirmDialog = false
              activeLayer?.strokes?.clear()
              Toast.makeText(context, "লেয়ার ক্লিয়ার করা হয়েছে", Toast.LENGTH_SHORT).show()
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
          ) {
            Text("হ্যাঁ, মুছুন", fontSize = 12.sp)
          }
        },
        dismissButton = {
          OutlinedButton(onClick = { showClearLayerConfirmDialog = false }) {
            Text("বাতিল", fontSize = 12.sp)
          }
        }
      )
    }

    // 4. Undo History Dialog: Multi-step & Continuous Undo (আগের একাধিক স্ট্রোক একসাথে মোছার অপশন)
    if (showUndoHistoryDialog) {
      AlertDialog(
        onDismissRequest = { showUndoHistoryDialog = false },
        title = {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Undo,
              contentDescription = "Undo History",
              tint = Color(0xFF007ACC)
            )
            Text(
              text = "হিস্টোরি আনডু (একাধিক স্ট্রোক মুছুন)",
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold,
              color = Color(0xFF0F172A)
            )
          }
        },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "আপনি একসাথে পূর্ববর্তী কতটি ড্রয়িং স্ট্রোক মুছতে চান? নিচের অপশনগুলো থেকে বেছে নিন:",
              fontSize = 12.5.sp,
              color = Color(0xFF475569)
            )

            Button(
              onClick = {
                performUndo()
                showUndoHistoryDialog = false
              },
              modifier = Modifier.fillMaxWidth(),
              colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5F9), contentColor = Color(0xFF1E293B))
            ) {
              Text("↩️ ১টি আগের স্ট্রোক মুছুন (Undo 1)")
            }

            Button(
              onClick = {
                performUndoMultiple(3)
                showUndoHistoryDialog = false
              },
              modifier = Modifier.fillMaxWidth(),
              colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEFF6FF), contentColor = Color(0xFF007ACC))
            ) {
              Text("⏪ আগের ৩টি স্ট্রোক মুছুন (Undo 3)")
            }

            Button(
              onClick = {
                performUndoMultiple(5)
                showUndoHistoryDialog = false
              },
              modifier = Modifier.fillMaxWidth(),
              colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEFF6FF), contentColor = Color(0xFF007ACC))
            ) {
              Text("⏪ আগের ৫টি স্ট্রোক মুছুন (Undo 5)")
            }

            Button(
              onClick = {
                performUndoMultiple(10)
                showUndoHistoryDialog = false
              },
              modifier = Modifier.fillMaxWidth(),
              colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEFF6FF), contentColor = Color(0xFF007ACC))
            ) {
              Text("⏮️ আগের ১০টি স্ট্রোক মুছুন (Undo 10)")
            }

            OutlinedButton(
              onClick = {
                performUndoAllOnActiveLayer()
                showUndoHistoryDialog = false
              },
              modifier = Modifier.fillMaxWidth()
            ) {
              Text(
                text = "🗑️ বর্তমান লেয়ারের সব ড্রয়িং মুছুন (Clear Layer)",
                color = Color(0xFFDC2626),
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
              )
            }
          }
        },
        confirmButton = {},
        dismissButton = {
          TextButton(onClick = { showUndoHistoryDialog = false }) {
            Text("বাতিল", color = Color(0xFF64748B))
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
        onSaveNow = { saveCurrentDraft(true) },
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
        onDismiss = { isDraftGalleryOpen = false }
      )
    }
  }
}
