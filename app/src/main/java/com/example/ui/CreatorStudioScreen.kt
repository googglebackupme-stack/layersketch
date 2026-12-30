package com.example.ui

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SavedStudioSettings
import com.example.data.StudioPreferences
import com.example.model.CanvasSize
import com.example.model.FinalHoldMotionStyle
import com.example.model.HookStyle
import com.example.model.Layer
import com.example.model.LayerType
import com.example.model.OverlayFontStyle
import com.example.model.PaperTextureType
import com.example.model.PenStyle
import com.example.model.PencilPalette
import com.example.model.PencilStroke
import com.example.model.PipCorner
import com.example.model.PostTextPackState
import com.example.model.ReelExportPackage
import com.example.model.ReelTimingCalculator
import com.example.model.ReelsExportPreset
import com.example.model.ReferencePipConfig
import com.example.model.StudioDeskStyle
import com.example.model.StudioExportEffects
import com.example.model.WatermarkPosition
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiCreatorTheme
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Parameters emitted when user taps "ভিডিও তৈরি করুন" in Creator Studio.
 */
data class CreatorExportRequest(
  val layerName: String,
  val strokes: List<PencilStroke>,
  val canvasSize: CanvasSize,
  val canvasColor: Color,
  val canvasBgImage: ImageBitmap?,
  val layers: List<Layer>,
  val includePenAnimation: Boolean,
  val penScale: Float,
  val penAngle: Float,
  val penStyle: PenStyle,
  val autoMatchBrushTool: Boolean,
  val speedMultiplier: Float,
  val includeAsmrAudio: Boolean,
  val watermarkConfig: com.example.model.WatermarkConfig,
  val cameraMode: com.example.model.ExportCameraMode,
  val studioEffects: StudioExportEffects,
  val reelConfig: ReelExportPackage,
  val durationLabel: String
)

/**
 * Concept B — Dark Creator Studio screen ("আঁকিবুঁকি • Creator Studio").
 * Reuses the exact 3-phase StudioSceneRenderer, ExportCameraEngine, ReelsOverlayRenderer,
 * PenStylusRenderer, and StudioDeskPropsRenderer so preview matches the exported MP4 frame-for-frame.
 */
@Composable
fun CreatorStudioScreen(
  draftId: String = "default",
  draftTitle: String,
  canvasSize: CanvasSize,
  layerName: String,
  recordedStrokes: List<PencilStroke>,
  canvasColor: Color,
  canvasBgImage: ImageBitmap?,
  layers: List<Layer>,
  isExporting: Boolean,
  exportProgress: Float,
  exportStatusText: String,
  lastExportedVideoUri: Uri?,
  onStartExport: (CreatorExportRequest) -> Unit,
  onCancelExport: () -> Unit,
  onShareClick: (Uri?) -> Unit,
  onSelectHome: () -> Unit,
  onSelectDraw: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenTakes: () -> Unit = {},
  takesCount: Int = 0,
  activeTakeLabel: String? = null,
  onClearActiveTake: () -> Unit = {},
  showBatteryOptCard: Boolean = false,
  onAllowBatteryOpt: () -> Unit = {},
  onDismissBatteryOpt: () -> Unit = {},
  boardConfig: com.example.model.BoardLessonConfig? = null,
  customHandConfig: com.example.model.CustomHandPhotoConfig? = null,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  // Use all strokes from recording if available, otherwise fall back to drawing layers so preview is meaningful
  val effectiveStrokes = remember(recordedStrokes, layers) {
    if (recordedStrokes.isNotEmpty()) recordedStrokes
    else layers.filter { it.type == LayerType.DRAWING && it.visible }.flatMap { it.strokes }
  }

  val isBoardMode = boardConfig != null && boardConfig.isActiveBoardClass
  val savedSettings = remember { StudioPreferences.loadStudioSettings(context) }
  var isPlaying by remember {
    mutableStateOf(
      effectiveStrokes.isNotEmpty() || (boardConfig?.pages?.any { it.strokes.isNotEmpty() } == true)
    )
  }
  var elapsedSeconds by remember { mutableFloatStateOf(0f) }
  var selectedTab by remember { mutableIntStateOf(0) } // 0 = হুক, 1 = পোস্টের লেখা, 2 = এক্সপোর্ট

  var durationPreset by remember { mutableStateOf(savedSettings.durationPreset) }
  var selectedSpeed by remember { mutableStateOf(savedSettings.selectedSpeed) }
  var selectedCameraMode by remember { mutableStateOf(savedSettings.selectedCameraMode) }
  var finalHoldMotion by remember { mutableStateOf(savedSettings.finalHoldMotion) }
  var enableSpeedRamp by remember { mutableStateOf(savedSettings.enableSpeedRamp) }
  var enableLightSweepReveal by remember { mutableStateOf(savedSettings.enableLightSweepReveal) }
  var saveCoverThumbnail by remember { mutableStateOf(savedSettings.saveCoverThumbnail) }
  var showSafeZoneGuide by remember { mutableStateOf(savedSettings.showSafeZoneGuide) }

  var hookConfig by remember { mutableStateOf(savedSettings.hookConfig) }
  var outroConfig by remember { mutableStateOf(savedSettings.outroConfig) }
  var pipConfig by remember { mutableStateOf(ReferencePipConfig()) }
  var pipPreviewBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
  var audioConfig by remember { mutableStateOf(savedSettings.audioConfig) }

  var isPenAnimationEnabled by remember { mutableStateOf(savedSettings.isPenAnimationEnabled) }
  var selectedPenStyle by remember { mutableStateOf(savedSettings.selectedPenStyle) }
  var autoMatchBrushTool by remember { mutableStateOf(savedSettings.autoMatchBrushTool) }
  var penScale by remember { mutableFloatStateOf(savedSettings.penScale) }
  var penAngle by remember { mutableFloatStateOf(savedSettings.penAngle) }
  var selectedDeskStyle by remember { mutableStateOf(savedSettings.selectedDeskStyle) }
  var isStudioLightingEnabled by remember { mutableStateOf(savedSettings.isStudioLightingEnabled) }
  var isWetInkSheenEnabled by remember { mutableStateOf(savedSettings.isWetInkSheenEnabled) }
  var enableDynamicHandShadow by remember { mutableStateOf(savedSettings.enableDynamicHandShadow) }
  var enablePaperParallax by remember { mutableStateOf(savedSettings.enablePaperParallax) }
  var enableAnimatedDeskProps by remember { mutableStateOf(savedSettings.enableAnimatedDeskProps) }
  var videoResolution by remember { mutableStateOf(savedSettings.videoResolution) }
  var videoColorGrade by remember { mutableStateOf(savedSettings.videoColorGrade) }
  var selectedReelsPreset by remember { mutableStateOf<ReelsExportPreset?>(null) }
  var watermarkConfig by remember { mutableStateOf(savedSettings.watermarkConfig) }
  var thumbnailTextConfig by remember { mutableStateOf(savedSettings.thumbnailTextConfig) }
  var isSavingCover by remember { mutableStateOf(false) }

  // Persisted offline post-text generator state per draft
  var postTextPack by remember(draftId) {
    mutableStateOf(
      PostTextPackState.fromJson(StudioPreferences.loadPostTextPackJson(context, draftId))
    )
  }
  LaunchedEffect(draftId, postTextPack) {
    StudioPreferences.savePostTextPackJson(context, draftId, postTextPack.toJson())
  }

  val resolvedPaperTexture = remember(layers) {
    layers.find { it.type == LayerType.BACKGROUND }?.paperTexture ?: PaperTextureType.COLD_PRESS
  }

  LaunchedEffect(Unit) {
    StudioSceneRenderer.ensureDeskAssetsLoaded(context)
    StudioDeskPropsRenderer.ensureAssetsLoaded(context)
  }

  // Persist Studio settings seamlessly (unchanged SharedPreferences keys + new defaults)
  LaunchedEffect(
    durationPreset, selectedSpeed, selectedCameraMode, finalHoldMotion,
    enableSpeedRamp, enableLightSweepReveal, saveCoverThumbnail, showSafeZoneGuide,
    hookConfig, outroConfig, audioConfig,
    isPenAnimationEnabled, selectedPenStyle, autoMatchBrushTool, penScale, penAngle,
    selectedDeskStyle, isStudioLightingEnabled, isWetInkSheenEnabled,
    enableDynamicHandShadow, enablePaperParallax, enableAnimatedDeskProps,
    videoResolution, videoColorGrade, watermarkConfig, thumbnailTextConfig
  ) {
    StudioPreferences.saveStudioSettings(
      context,
      SavedStudioSettings(
        durationPreset = durationPreset,
        selectedSpeed = selectedSpeed,
        selectedCameraMode = selectedCameraMode,
        finalHoldMotion = finalHoldMotion,
        enableSpeedRamp = enableSpeedRamp,
        enableLightSweepReveal = enableLightSweepReveal,
        saveCoverThumbnail = saveCoverThumbnail,
        showSafeZoneGuide = showSafeZoneGuide,
        hookConfig = hookConfig,
        outroConfig = outroConfig,
        audioConfig = audioConfig,
        isPenAnimationEnabled = isPenAnimationEnabled,
        selectedPenStyle = selectedPenStyle,
        autoMatchBrushTool = autoMatchBrushTool,
        penScale = penScale,
        penAngle = penAngle,
        selectedDeskStyle = selectedDeskStyle,
        isStudioLightingEnabled = isStudioLightingEnabled,
        isWetInkSheenEnabled = isWetInkSheenEnabled,
        enableDynamicHandShadow = enableDynamicHandShadow,
        enablePaperParallax = enablePaperParallax,
        enableAnimatedDeskProps = enableAnimatedDeskProps,
        videoResolution = videoResolution,
        videoColorGrade = videoColorGrade,
        watermarkConfig = watermarkConfig,
        thumbnailTextConfig = thumbnailTextConfig
      )
    )
  }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      val uriStr = uri.toString()
      pipConfig = pipConfig.copy(enabled = true, imageUriString = uriStr)
      coroutineScope.launch {
        val loaded = withContext(Dispatchers.IO) {
          ReelsOverlayRenderer.loadDownsampledBitmap(context, uriStr, maxDim = 320)?.asImageBitmap()
        }
        pipPreviewBitmap = loaded
      }
    }
  }

  val musicPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) {
      try {
        context.contentResolver.takePersistableUriPermission(
          uri,
          Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
      } catch (_: Exception) {}
      val displayName = ReelsOverlayRenderer.queryDisplayName(context, uri) ?: "কাস্টম মিউজিক"
      audioConfig = audioConfig.copy(
        customMusicUriString = uri.toString(),
        customMusicName = displayName
      )
      if (isPlaying) {
        AsmrSketchAudioGenerator.startCustomMusicPreview(context, uri.toString(), audioConfig.musicVolume)
      }
    }
  }

  val timeline = remember(
    effectiveStrokes, canvasSize.width, canvasSize.height,
    enableAnimatedDeskProps, selectedPenStyle, autoMatchBrushTool, durationPreset
  ) {
    ExportCameraEngine.prepareTimeline(
      rawStrokes = effectiveStrokes,
      paperWidth = canvasSize.width,
      paperHeight = canvasSize.height,
      enableDeskProps = enableAnimatedDeskProps,
      defaultPenStyle = selectedPenStyle,
      autoMatchBrushTool = autoMatchBrushTool,
      durationPreset = durationPreset
    )
  }
  val cameraTrack = remember(timeline, selectedCameraMode) {
    ExportCameraEngine.buildCameraTrack(timeline, selectedCameraMode)
  }
  val baseFrames = remember(timeline) { timeline.computeBaseFrameCount() }
  val timingBreakdown = remember(
    baseFrames, selectedSpeed, durationPreset,
    hookConfig.enableFinalFlashHook, hookConfig.hookStyle, hookConfig.enableLoopEnding,
    timeline.isEmpty
  ) {
    ReelTimingCalculator.compute(
      baseDrawFrames = baseFrames,
      manualSpeedMultiplier = selectedSpeed.multiplier,
      preset = durationPreset,
      enableFinalFlashHook = hookConfig.enableFinalFlashHook && !timeline.isEmpty,
      hookStyle = hookConfig.hookStyle,
      enableLoopEnding = hookConfig.enableLoopEnding
    )
  }
  val boardPlan = remember(isBoardMode, boardConfig, effectiveStrokes, selectedSpeed.multiplier) {
    if (isBoardMode && boardConfig != null) {
      BoardVideoFrameExporter.buildTimelinePlan(
        boardConfig = boardConfig,
        fallbackStrokes = effectiveStrokes,
        speedMultiplier = selectedSpeed.multiplier
      )
    } else null
  }
  val totalSec = if (isBoardMode && boardPlan != null) {
    boardPlan.totalDurationSec.coerceAtLeast(1f)
  } else {
    timingBreakdown.totalSec.coerceAtLeast(1f)
  }
  val hookSec = if (isBoardMode) 0f else timingBreakdown.hookSec
  val drawSec = if (isBoardMode) totalSec else timingBreakdown.drawSec
  val holdSec = timingBreakdown.holdSec
  val loopSec = timingBreakdown.loopSec
  val holdStartSec = hookSec + drawSec
  val loopStartSec = holdStartSec + holdSec

  LaunchedEffect(totalSec) {
    if (elapsedSeconds > totalSec) elapsedSeconds = totalSec
  }

  val inHookPhase = hookSec > 0f && elapsedSeconds < hookSec
  val inDrawPhase = elapsedSeconds >= hookSec && elapsedSeconds < holdStartSec
  val inHoldPhase = elapsedSeconds >= holdStartSec && elapsedSeconds < loopStartSec
  val inLoopPhase = loopSec > 0f && elapsedSeconds >= loopStartSec
  val hookFrac = if (hookSec > 0f) (elapsedSeconds / hookSec).coerceIn(0f, 1f) else 1f
  val drawElapsedSec = (elapsedSeconds - hookSec).coerceAtLeast(0f)
  val linearDrawProgress = if (drawSec > 0f) (drawElapsedSec / drawSec).coerceIn(0f, 1f) else 1f
  val drawProgress = ReelTimingCalculator.applySpeedRamp(linearDrawProgress, enableSpeedRamp)
  val holdElapsedSec = (elapsedSeconds - holdStartSec).coerceAtLeast(0f)
  val holdFrac = if (holdSec > 0f) (holdElapsedSec / holdSec).coerceIn(0f, 1f) else 1f
  val loopFrac = if (loopSec > 0f) ((elapsedSeconds - loopStartSec) / loopSec).coerceIn(0f, 1f) else 0f

  // Softly blurred artwork preview bitmap for QUESTION hook (matches MP4 blur identically)
  val blurredHookPreviewBitmap = remember(effectiveStrokes, canvasColor, resolvedPaperTexture, hookConfig.hookStyle) {
    if (hookConfig.hookStyle != HookStyle.QUESTION || effectiveStrokes.isEmpty()) null
    else {
      try {
        val pw = 240
        val ph = (240f * (canvasSize.height / canvasSize.width.coerceAtLeast(1f))).toInt().coerceIn(120, 480)
        val bmp = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        c.drawColor(canvasColor.toArgb())
        GalleryExporter.renderStrokesToCanvas(
          c, effectiveStrokes, pw / canvasSize.width.coerceAtLeast(1f),
          effectiveStrokes.size, 1.0f, resolvedPaperTexture, eraseAsClear = false,
          eraserColor = canvasColor.toArgb()
        )
        val blurred = ReelsOverlayRenderer.createSoftBlurredBitmap(bmp)
        if (blurred !== bmp) bmp.recycle()
        blurred.asImageBitmap()
      } catch (_: Exception) {
        null
      }
    }
  }

  LaunchedEffect(
    isPlaying, totalSec, enableSpeedRamp, resolvedPaperTexture,
    audioConfig.enableToolSpecificAsmr, audioConfig.asmrVolume,
    audioConfig.customMusicUriString, audioConfig.musicVolume
  ) {
    if (!isPlaying) {
      AsmrSketchAudioGenerator.pausePreviewSound()
      AsmrSketchAudioGenerator.pauseCustomMusicPreview()
      return@LaunchedEffect
    }
    if (elapsedSeconds >= totalSec - 0.05f) elapsedSeconds = 0f
    if (!audioConfig.customMusicUriString.isNullOrBlank()) {
      AsmrSketchAudioGenerator.startCustomMusicPreview(context, audioConfig.customMusicUriString, audioConfig.musicVolume)
    } else {
      AsmrSketchAudioGenerator.pauseCustomMusicPreview()
    }
    val tickMs = 33L
    var prevIdx = -2
    while (isPlaying && elapsedSeconds < totalSec) {
      val activeDraw = elapsedSeconds >= hookSec && elapsedSeconds < holdStartSec
      if (!isBoardMode && audioConfig.enableToolSpecificAsmr && activeDraw && !timeline.isEmpty && drawSec > 0f) {
        val lin = ((elapsedSeconds - hookSec) / drawSec).coerceIn(0f, 1f)
        val ramped = ReelTimingCalculator.applySpeedRamp(lin, enableSpeedRamp)
        val s = timeline.sampleAt(ramped)
        val isStart = s.isPenTouching && s.activeStrokeIndex != prevIdx
        prevIdx = if (s.isPenTouching) s.activeStrokeIndex else -1
        AsmrSketchAudioGenerator.updateLiveStrokeState(
          isTouching = s.isPenTouching,
          speedNorm = s.penSpeedNorm,
          pressure = s.penPressure,
          toolType = s.activeToolType,
          paperTexture = resolvedPaperTexture,
          isStrokeStart = isStart,
          volume = audioConfig.asmrVolume,
          holdMs = 120L
        )
      } else {
        prevIdx = -2
        AsmrSketchAudioGenerator.pausePreviewSound()
      }
      delay(tickMs)
      elapsedSeconds = (elapsedSeconds + tickMs / 1000f).coerceAtMost(totalSec)
    }
    if (elapsedSeconds >= totalSec) {
      isPlaying = false
      AsmrSketchAudioGenerator.pausePreviewSound()
      AsmrSketchAudioGenerator.pauseCustomMusicPreview()
    }
  }

  val boardVoicePlayer = remember { mutableStateOf<android.media.MediaPlayer?>(null) }
  LaunchedEffect(isBoardMode, boardConfig?.voiceAudioPath, boardConfig?.voiceVolume, isPlaying) {
    val voicePath = boardConfig?.voiceAudioPath
    if (!isBoardMode || !isPlaying || voicePath.isNullOrBlank()) {
      try { boardVoicePlayer.value?.pause() } catch (_: Exception) {}
      return@LaunchedEffect
    }
    try {
      val f = java.io.File(voicePath)
      if (!f.exists() || f.length() <= 44L) return@LaunchedEffect
      var mp = boardVoicePlayer.value
      if (mp == null) {
        mp = android.media.MediaPlayer().apply {
          setDataSource(f.absolutePath)
          prepare()
        }
        boardVoicePlayer.value = mp
      }
      val vol = (boardConfig.voiceVolume).coerceIn(0f, 1.5f).coerceAtMost(1f)
      mp.setVolume(vol, vol)
      val targetMs = (elapsedSeconds * 1000f).toInt().coerceIn(0, (mp.duration - 50).coerceAtLeast(0))
      if (kotlin.math.abs(mp.currentPosition - targetMs) > 350) {
        mp.seekTo(targetMs)
      }
      if (!mp.isPlaying) mp.start()
    } catch (_: Exception) {}
  }

  DisposableEffect(Unit) {
    onDispose {
      AsmrSketchAudioGenerator.pausePreviewSound()
      AsmrSketchAudioGenerator.releaseCustomMusicPreview()
      try {
        boardVoicePlayer.value?.stop()
      } catch (_: Exception) {}
      try {
        boardVoicePlayer.value?.release()
      } catch (_: Exception) {}
      boardVoicePlayer.value = null
    }
  }

  fun formatMmSs(sec: Float): String {
    val total = sec.roundToInt().coerceAtLeast(0)
    return toBanglaDigits(String.format(Locale.US, "%d:%02d", total / 60, total % 60))
  }

  val ratioLabel = when {
    canvasSize.width > canvasSize.height * 1.2f -> "16:9"
    canvasSize.height > canvasSize.width * 1.5f -> "9:16"
    else -> "4:5"
  }

  AkibukiCreatorTheme {
    Column(
      modifier = modifier
        .fillMaxSize()
        .background(AkibukiColors.DarkBackground)
    ) {
      LazyColumn(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        // 1. Header ("আঁকায় ফিরুন" + "আঁকিবুঁকি" + takes/format chips)
        item {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .widthIn(max = 600.dp)
              .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Surface(
              onClick = onSelectDraw,
              shape = RoundedCornerShape(24.dp),
              color = AkibukiColors.DarkSurfaceElevated,
              border = BorderStroke(1.dp, AkibukiColors.DarkBorder),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("creator_back_to_draw_btn")
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                  contentDescription = null,
                  tint = AkibukiColors.DarkText,
                  modifier = Modifier.size(18.dp)
                )
                Text(
                  text = "আঁকায় ফিরুন",
                  fontFamily = HindSiliguri,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.Bold,
                  color = AkibukiColors.DarkText,
                  maxLines = 1
                )
              }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
              Surface(
                onClick = onOpenTakes,
                shape = RoundedCornerShape(12.dp),
                color = AkibukiColors.DarkSurfaceElevated,
                border = BorderStroke(1.dp, AkibukiColors.DarkAmber.copy(alpha = 0.55f)),
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("creator_takes_btn")
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier.padding(horizontal = 12.dp)
                ) {
                  Text(
                    text = if (takesCount > 0) "রেকর্ডিং (${toBanglaDigits(takesCount)})" else "রেকর্ডিং",
                    fontFamily = HindSiliguri,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = AkibukiColors.DarkAmber
                  )
                }
              }
              val isWide = ratioLabel == "16:9"
              FormatStatusPill(label = "Reels", active = !isWide)
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Box(
              modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(AkibukiColors.DarkAmberContainer)
                .border(1.dp, AkibukiColors.DarkAmber.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = "আ",
                fontFamily = HindSiliguri,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = AkibukiColors.DarkAmber
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "আঁকিবুঁকি",
                fontFamily = HindSiliguri,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = AkibukiColors.DarkText,
                lineHeight = 23.sp
              )
              Text(
                text = "$draftTitle • ${toBanglaDigits(effectiveStrokes.size)} স্ট্রোক",
                fontFamily = HindSiliguri,
                fontSize = 11.sp,
                color = AkibukiColors.DarkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }
          if (!activeTakeLabel.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(AkibukiColors.DarkAmberContainer)
                .border(1.dp, AkibukiColors.DarkAmber.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                .padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Text(
                text = "টেক নির্বাচিত: $activeTakeLabel",
                fontFamily = HindSiliguri,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = AkibukiColors.DarkAmber,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
              )
              TextButton(onClick = onClearActiveTake) {
                Text("বাদ দিন", fontFamily = HindSiliguri, fontSize = 11.sp, color = AkibukiColors.DarkText)
              }
            }
          }
        }

        // 2. Rounded Live 3-Phase Video Preview Card (matches MP4 frame-for-frame)
        item {
          Surface(
            shape = AkibukiRadii.Card,
            color = AkibukiColors.DarkSurface,
            border = BorderStroke(1.dp, AkibukiColors.DarkBorder),
            modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              BoxWithConstraints(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(310.dp)
                  .clip(RoundedCornerShape(16.dp))
                  .background(AkibukiColors.DarkBackground)
                  .border(1.dp, AkibukiColors.DarkBorder, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
              ) {
                val aspect = (canvasSize.width / canvasSize.height).coerceIn(0.45f, 2.2f)
                val maxW = maxWidth
                val maxH = maxHeight
                val fitH = minOf(maxH, maxW / aspect)
                val fitW = fitH * aspect

                Box(
                  modifier = Modifier
                    .width(fitW)
                    .height(fitH)
                    .clip(RoundedCornerShape(10.dp))
                    .clipToBounds()
                ) {
                  Canvas(modifier = Modifier.fillMaxSize()) {
                    if (isBoardMode && boardPlan != null) {
                      drawIntoCanvas { drawCanvas ->
                        val nativeCanvas = drawCanvas.nativeCanvas
                        BoardVideoFrameExporter.renderBoardFrameToCanvas(
                          canvas = nativeCanvas,
                          context = context,
                          frameWidth = size.width,
                          frameHeight = size.height,
                          plan = boardPlan,
                          canvasSize = canvasSize,
                          elapsedMs = (elapsedSeconds * 1000f).toLong().coerceIn(0L, boardPlan.computedTotalMs),
                          customHandConfig = customHandConfig,
                          animSeed = (elapsedSeconds * 24f).toLong()
                        )
                        if (selectedTab == 1 && thumbnailTextConfig.enabled && thumbnailTextConfig.text.isNotBlank()) {
                          ReelsOverlayRenderer.drawThumbnailTextOverlayToCanvas(
                            context = context,
                            canvas = nativeCanvas,
                            frameW = size.width.toInt(),
                            frameH = size.height.toInt(),
                            config = thumbnailTextConfig
                          )
                        }
                      }
                      return@Canvas
                    }
                    val placement = StudioSceneRenderer.computePaperPlacement(
                      frameWidth = size.width,
                      frameHeight = size.height,
                      paperWidth = canvasSize.width,
                      paperHeight = canvasSize.height,
                      deskStyle = selectedDeskStyle
                    )
                    val paperScale = placement.paperToFrameScale
                    val gradePaint = StudioSceneRenderer.androidColorGradePaint(videoColorGrade)
                    drawIntoCanvas { drawCanvas ->
                      val nativeCanvas = drawCanvas.nativeCanvas
                      val saveCount = if (gradePaint != null) {
                        nativeCanvas.saveLayer(0f, 0f, size.width, size.height, gradePaint)
                      } else -1
                      try {
                        drawRect(
                          color = when (selectedDeskStyle) {
                            StudioDeskStyle.WARM_WOOD -> Color(0xFF4F3521)
                            StudioDeskStyle.DARK_STUDIO -> Color(0xFF141820)
                            StudioDeskStyle.NONE -> canvasColor
                          }
                        )
                        when {
                          inHookPhase -> {
                            when (hookConfig.hookStyle) {
                              HookStyle.FINAL_FLASH -> {
                                val (artAlpha, hookZoom, flashAlpha) = ReelsOverlayRenderer.hookFlashState(hookFrac)
                                translate(
                                  left = size.width / 2f * (1f - hookZoom),
                                  top = size.height / 2f * (1f - hookZoom)
                                ) {
                                  scale(hookZoom, pivot = Offset.Zero) {
                                    StudioSceneRenderer.drawDeskAndPaperShadowToDrawScope(this, size.width, size.height, placement, selectedDeskStyle)
                                    translate(left = placement.left, top = placement.top) {
                                      clipRect(0f, 0f, placement.width, placement.height) {
                                        scale(paperScale, pivot = Offset.Zero) {
                                          drawRect(color = canvasColor, size = Size(canvasSize.width, canvasSize.height))
                                          canvasBgImage?.let { bg ->
                                            drawImage(bg, dstOffset = IntOffset.Zero, dstSize = IntSize(canvasSize.width.toInt(), canvasSize.height.toInt()))
                                          }
                                          if (artAlpha > 0.02f) {
                                            for (ps in timeline.strokes) {
                                              val s = if (ps.stroke.isEraser) ps.stroke.copy(color = canvasColor) else ps.stroke.copy(opacity = ps.stroke.opacity * artAlpha)
                                              drawSharpPencilStroke(this, s, 1.0f)
                                            }
                                          }
                                        }
                                      }
                                    }
                                    StudioSceneRenderer.drawPaperBorderToDrawScope(this, placement, selectedDeskStyle)
                                  }
                                }
                                if (isStudioLightingEnabled) {
                                  StudioSceneRenderer.drawStudioLightingAndVignetteToDrawScope(this, size.width, size.height)
                                }
                                if (flashAlpha > 0.01f) {
                                  drawRect(color = Color(0xFFFFFCF5).copy(alpha = flashAlpha))
                                }
                              }
                              HookStyle.QUESTION -> {
                                val (dimAlpha, textAlpha, blankReveal) = ReelsOverlayRenderer.hookQuestionState(hookFrac)
                                StudioSceneRenderer.drawDeskAndPaperShadowToDrawScope(this, size.width, size.height, placement, selectedDeskStyle)
                                translate(left = placement.left, top = placement.top) {
                                  clipRect(0f, 0f, placement.width, placement.height) {
                                    scale(paperScale, pivot = Offset.Zero) {
                                      drawRect(color = canvasColor, size = Size(canvasSize.width, canvasSize.height))
                                      val artA = (1f - blankReveal).coerceIn(0f, 1f)
                                      if (artA > 0.02f) {
                                        if (blurredHookPreviewBitmap != null) {
                                          drawImage(
                                            blurredHookPreviewBitmap,
                                            dstOffset = IntOffset.Zero,
                                            dstSize = IntSize(canvasSize.width.toInt(), canvasSize.height.toInt()),
                                            alpha = artA
                                          )
                                        } else {
                                          for (ps in timeline.strokes) {
                                            val s = if (ps.stroke.isEraser) ps.stroke.copy(color = canvasColor) else ps.stroke.copy(opacity = ps.stroke.opacity * artA)
                                            drawSharpPencilStroke(this, s, 1.0f)
                                          }
                                        }
                                      }
                                    }
                                  }
                                }
                                StudioSceneRenderer.drawPaperBorderToDrawScope(this, placement, selectedDeskStyle)
                                if (isStudioLightingEnabled) {
                                  StudioSceneRenderer.drawStudioLightingAndVignetteToDrawScope(this, size.width, size.height)
                                }
                                if (dimAlpha > 0.01f) {
                                  drawRect(color = Color(0xFF0A0E0A).copy(alpha = dimAlpha))
                                }
                                ReelsOverlayRenderer.drawQuestionHookToCanvas(
                                  context = context,
                                  canvas = nativeCanvas,
                                  frameW = size.width.toInt(),
                                  frameH = size.height.toInt(),
                                  questionText = hookConfig.questionText,
                                  textAlpha = textAlpha,
                                  fontStyle = hookConfig.titleFont
                                )
                              }
                              HookStyle.BEFORE_AFTER -> {
                                val (splitFrac, labelAlpha, fadeToBlank) = ReelsOverlayRenderer.hookBeforeAfterState(hookFrac)
                                val dividerX = size.width * splitFrac
                                StudioSceneRenderer.drawDeskAndPaperShadowToDrawScope(this, size.width, size.height, placement, selectedDeskStyle)
                                translate(left = placement.left, top = placement.top) {
                                  clipRect(0f, 0f, placement.width, placement.height) {
                                    scale(paperScale, pivot = Offset.Zero) {
                                      drawRect(color = canvasColor, size = Size(canvasSize.width, canvasSize.height))
                                      canvasBgImage?.let { bg ->
                                        drawImage(bg, dstOffset = IntOffset.Zero, dstSize = IntSize(canvasSize.width.toInt(), canvasSize.height.toInt()))
                                      }
                                    }
                                    val rightClipLeft = (dividerX - placement.left).coerceIn(0f, placement.width)
                                    val artA = (1f - fadeToBlank).coerceIn(0f, 1f)
                                    if (rightClipLeft < placement.width && artA > 0.02f) {
                                      clipRect(rightClipLeft, 0f, placement.width, placement.height) {
                                        scale(paperScale, pivot = Offset.Zero) {
                                          for (ps in timeline.strokes) {
                                            val s = if (ps.stroke.isEraser) ps.stroke.copy(color = canvasColor) else ps.stroke.copy(opacity = ps.stroke.opacity * artA)
                                            drawSharpPencilStroke(this, s, 1.0f)
                                          }
                                        }
                                      }
                                    }
                                  }
                                }
                                StudioSceneRenderer.drawPaperBorderToDrawScope(this, placement, selectedDeskStyle)
                                if (isStudioLightingEnabled) {
                                  StudioSceneRenderer.drawStudioLightingAndVignetteToDrawScope(this, size.width, size.height)
                                }
                                ReelsOverlayRenderer.drawBeforeAfterDividerAndLabelsToCanvas(
                                  context = context,
                                  canvas = nativeCanvas,
                                  frameW = size.width.toInt(),
                                  frameH = size.height.toInt(),
                                  dividerX = dividerX,
                                  labelAlpha = labelAlpha
                                )
                              }
                            }
                          }
                          inDrawPhase -> {
                            val sample = timeline.sampleAt(drawProgress)
                            val cam = ExportCameraEngine.sampleCamera(cameraTrack, drawProgress, false, canvasSize.width, canvasSize.height)
                            val propState = sample.deskProp
                            val zoomOutF = if (enableAnimatedDeskProps) propState.zoomOutFactor else 0f
                            val effectiveZoom = DeskPropsEngine.computeZoomWithProps(cam.zoom, zoomOutF, zoomOutScale = 0.60f)
                            val (px, py) = StudioSceneRenderer.computePaperParallax(
                              camCenterX = cam.centerX,
                              camCenterY = cam.centerY,
                              paperW = canvasSize.width,
                              paperH = canvasSize.height,
                              enabled = enablePaperParallax && zoomOutF < 0.15f
                            )
                            val parPlacement = placement.copy(
                              left = placement.left + px * paperScale,
                              top = placement.top + py * paperScale
                            )
                            val targetPaperCx = cam.centerX + (canvasSize.width / 2f - cam.centerX) * zoomOutF
                            val targetPaperCy = cam.centerY + (canvasSize.height / 2f - cam.centerY) * zoomOutF
                            val camPivotX = parPlacement.left + targetPaperCx * paperScale
                            val camPivotY = parPlacement.top + targetPaperCy * paperScale
                            val useCamTransform = kotlin.math.abs(effectiveZoom - 1.0f) > 0.001f

                            if (zoomOutF > 0.01f) {
                              StudioSceneRenderer.drawFullBleedDeskSurfaceToDrawScope(this, size.width, size.height, selectedDeskStyle)
                            }
                            translate(
                              left = if (useCamTransform) (size.width / 2f - camPivotX * effectiveZoom) else 0f,
                              top = if (useCamTransform) (size.height / 2f - camPivotY * effectiveZoom) else 0f
                            ) {
                              scale(effectiveZoom, pivot = Offset.Zero) {
                                if (zoomOutF > 0.01f) {
                                  StudioSceneRenderer.drawPaperShadowOnlyToDrawScope(this, size.width, size.height, parPlacement, selectedDeskStyle)
                                } else {
                                  StudioSceneRenderer.drawDeskAndPaperShadowToDrawScope(this, size.width, size.height, parPlacement, selectedDeskStyle)
                                }
                                if (enableAnimatedDeskProps && zoomOutF > 0.02f) {
                                  timeline.deskPropInventory?.let { inv ->
                                    StudioDeskPropsRenderer.drawPropsToDrawScope(
                                      drawScope = this,
                                      inventory = inv,
                                      placement = parPlacement,
                                      deskStyle = selectedDeskStyle,
                                      propState = propState,
                                      alpha = (zoomOutF * 1.15f).coerceIn(0f, 1f),
                                      context = context
                                    )
                                  }
                                }
                                translate(left = parPlacement.left, top = parPlacement.top) {
                                  clipRect(0f, 0f, parPlacement.width, parPlacement.height) {
                                    scale(paperScale, pivot = Offset.Zero) {
                                      drawRect(color = canvasColor, size = Size(canvasSize.width, canvasSize.height))
                                      canvasBgImage?.let { bg ->
                                        drawImage(bg, dstOffset = IntOffset.Zero, dstSize = IntSize(canvasSize.width.toInt(), canvasSize.height.toInt()))
                                      }
                                      for (s in sample.completedStrokes) {
                                        drawSharpPencilStroke(this, if (s.isEraser) s.copy(color = canvasColor) else s, 1.0f)
                                      }
                                      sample.activePartialStroke?.let { partial ->
                                        drawSharpPencilStroke(
                                          this,
                                          if (partial.isEraser) partial.copy(color = canvasColor) else partial,
                                          1.0f,
                                          fillReveal = sample.activeStrokeReveal
                                        )
                                      }
                                      if (isWetInkSheenEnabled) {
                                        StudioSceneRenderer.drawWetInkSheenToDrawScope(this, sample.freshWetStrokes)
                                      }
                                    }
                                  }
                                }
                                StudioSceneRenderer.drawPaperBorderToDrawScope(this, parPlacement, selectedDeskStyle)
                                if (isPenAnimationEnabled && !timeline.isEmpty) {
                                  sample.penTip?.let { tip ->
                                    val adjustedPenScale = (paperScale * 1.4f * penScale) / effectiveZoom.coerceIn(0.85f, 1.35f)
                                    val liftScale = 1f + propState.penLiftFactor * 0.14f
                                    val tipX = parPlacement.left + tip.x * paperScale
                                    val tipY = parPlacement.top + tip.y * paperScale
                                    if (enableDynamicHandShadow) {
                                      StudioSceneRenderer.drawDynamicHandShadowToDrawScope(
                                        drawScope = this,
                                        tipX = tipX + propState.penLiftFactor * 12f * paperScale,
                                        tipY = tipY + propState.penLiftFactor * 16f * paperScale,
                                        scale = adjustedPenScale * liftScale,
                                        isTouching = sample.isPenTouching && !propState.isTransitioning,
                                        speedNorm = sample.penSpeedNorm
                                      )
                                    }
                                    propState.dipTintColorArgb?.let { dipArgb ->
                                      if (propState.isTransitioning) {
                                        StudioDeskPropsRenderer.drawDipTipTintToDrawScope(this, tipX, tipY, dipArgb, adjustedPenScale * 14f)
                                      }
                                    }
                                    val activeGradeCode = (sample.activePartialStroke ?: sample.completedStrokes.lastOrNull())?.pencilGrade
                                    val fallbackStyle = if (autoMatchBrushTool && activeGradeCode != null) {
                                      PenStyle.fromDrawingTool(PencilPalette.getGrade(activeGradeCode).toolType)
                                    } else selectedPenStyle
                                    val effectivePenStyle = propState.displayPenStyle ?: fallbackStyle
                                    PenStylusRenderer.drawPenToDrawScope(
                                      drawScope = this,
                                      tipX = tipX,
                                      tipY = tipY,
                                      scale = adjustedPenScale * liftScale,
                                      angleDegrees = penAngle,
                                      penStyle = effectivePenStyle,
                                      isTouching = sample.isPenTouching,
                                      speedNorm = sample.penSpeedNorm,
                                      tiltOffsetDeg = sample.penTiltDeltaDeg
                                    )
                                  }
                                }
                              }
                            }
                            StudioSceneRenderer.drawZoomOutDepthFocusToDrawScope(this, size.width, size.height, zoomOutF)
                            if (isStudioLightingEnabled) {
                              StudioSceneRenderer.drawStudioLightingAndVignetteToDrawScope(this, size.width, size.height)
                            }
                          }
                          inLoopPhase -> {
                            val (crossAlpha, loopZoom) = ReelsOverlayRenderer.loopTransitionState(loopFrac)
                            // Never black: base shows finished artwork crossfading smoothly into opening hook visual
                            StudioSceneRenderer.drawDeskAndPaperShadowToDrawScope(this, size.width, size.height, placement, selectedDeskStyle)
                            translate(left = placement.left, top = placement.top) {
                              clipRect(0f, 0f, placement.width, placement.height) {
                                scale(paperScale, pivot = Offset.Zero) {
                                  drawRect(color = canvasColor, size = Size(canvasSize.width, canvasSize.height))
                                  canvasBgImage?.let { bg ->
                                    drawImage(bg, dstOffset = IntOffset.Zero, dstSize = IntSize(canvasSize.width.toInt(), canvasSize.height.toInt()))
                                  }
                                  val finishAlpha = if (hookConfig.enableFinalFlashHook && hookConfig.hookStyle == HookStyle.BEFORE_AFTER) {
                                    (1f - crossAlpha * 0.5f).coerceIn(0f, 1f)
                                  } else 1f
                                  for (ps in timeline.strokes) {
                                    val s = if (ps.stroke.isEraser) ps.stroke.copy(color = canvasColor) else ps.stroke.copy(opacity = ps.stroke.opacity * finishAlpha)
                                    drawSharpPencilStroke(this, s, 1.0f)
                                  }
                                }
                              }
                            }
                            StudioSceneRenderer.drawPaperBorderToDrawScope(this, placement, selectedDeskStyle)
                            if (isStudioLightingEnabled) {
                              StudioSceneRenderer.drawStudioLightingAndVignetteToDrawScope(this, size.width, size.height)
                            }
                            if (hookConfig.enableFinalFlashHook && hookConfig.hookStyle == HookStyle.QUESTION) {
                              val (dimA, textA, _) = ReelsOverlayRenderer.hookQuestionState(0.25f)
                              drawRect(color = Color(0xFF0A0E0A).copy(alpha = dimA * crossAlpha))
                              ReelsOverlayRenderer.drawQuestionHookToCanvas(
                                context = context,
                                canvas = nativeCanvas,
                                frameW = size.width.toInt(),
                                frameH = size.height.toInt(),
                                questionText = hookConfig.questionText,
                                textAlpha = textA * crossAlpha,
                                fontStyle = hookConfig.titleFont
                              )
                            } else if (hookConfig.enableFinalFlashHook && hookConfig.hookStyle == HookStyle.BEFORE_AFTER) {
                              ReelsOverlayRenderer.drawBeforeAfterDividerAndLabelsToCanvas(
                                context = context,
                                canvas = nativeCanvas,
                                frameW = size.width.toInt(),
                                frameH = size.height.toInt(),
                                dividerX = size.width * 0.5f,
                                labelAlpha = crossAlpha
                              )
                            } else {
                              val zoomDelta = (loopZoom - 1f) * crossAlpha
                              if (zoomDelta > 0.005f) {
                                drawRect(color = Color(0xFFFFFCF5).copy(alpha = zoomDelta * 2.5f))
                              }
                            }
                          }
                          else -> {
                            val enableZoom = finalHoldMotion == FinalHoldMotionStyle.CINEMATIC_ZOOM_IN
                            val holdZoom = ReelsOverlayRenderer.finalHoldKenBurnsZoom(holdFrac, enableZoom)
                            val blend = ReelsOverlayRenderer.smoothStep(holdFrac)
                            val holdPivotX = placement.left + timeline.contentCenterX * paperScale
                            val holdPivotY = placement.top + timeline.contentCenterY * paperScale
                            val targetX = (size.width / 2f) * (1f - blend * 0.45f) + holdPivotX * (blend * 0.45f)
                            val targetY = (size.height / 2f) * (1f - blend * 0.45f) + holdPivotY * (blend * 0.45f)
                            translate(
                              left = size.width / 2f - targetX * holdZoom,
                              top = size.height / 2f - targetY * holdZoom
                            ) {
                              scale(holdZoom, pivot = Offset.Zero) {
                                StudioSceneRenderer.drawDeskAndPaperShadowToDrawScope(this, size.width, size.height, placement, selectedDeskStyle)
                                translate(left = placement.left, top = placement.top) {
                                  clipRect(0f, 0f, placement.width, placement.height) {
                                    scale(paperScale, pivot = Offset.Zero) {
                                      drawRect(color = canvasColor, size = Size(canvasSize.width, canvasSize.height))
                                      canvasBgImage?.let { bg ->
                                        drawImage(bg, dstOffset = IntOffset.Zero, dstSize = IntSize(canvasSize.width.toInt(), canvasSize.height.toInt()))
                                      }
                                      for (ps in timeline.strokes) {
                                        drawSharpPencilStroke(this, if (ps.stroke.isEraser) ps.stroke.copy(color = canvasColor) else ps.stroke, 1.0f)
                                      }
                                      val sweepProg = ReelsOverlayRenderer.lightSweepProgress(holdElapsedSec, enableLightSweepReveal)
                                      if (sweepProg >= 0f) {
                                        ReelsOverlayRenderer.drawLightSweepToDrawScope(this, canvasSize.width, canvasSize.height, sweepProg)
                                      }
                                    }
                                  }
                                }
                                StudioSceneRenderer.drawPaperBorderToDrawScope(this, placement, selectedDeskStyle)
                              }
                            }
                            if (isStudioLightingEnabled) {
                              StudioSceneRenderer.drawStudioLightingAndVignetteToDrawScope(this, size.width, size.height)
                            }
                          }
                        }

                        // Live cover thumbnail text overlay preview while editing "পোস্টের লেখা" tab
                        if (selectedTab == 1 && thumbnailTextConfig.enabled && thumbnailTextConfig.text.isNotBlank()) {
                          ReelsOverlayRenderer.drawThumbnailTextOverlayToCanvas(
                            context = context,
                            canvas = nativeCanvas,
                            frameW = size.width.toInt(),
                            frameH = size.height.toInt(),
                            config = thumbnailTextConfig
                          )
                        }
                      } finally {
                        if (saveCount != -1) nativeCanvas.restoreToCount(saveCount)
                      }
                    }
                  }

                  // Live Reference PiP preview
                  val pipAlpha = when {
                    inDrawPhase -> 1f
                    inHoldPhase -> (1f - ReelsOverlayRenderer.smoothStep((holdElapsedSec / 0.8f).coerceIn(0f, 1f)))
                    else -> 0f
                  }
                  if (!isBoardMode && pipConfig.enabled && pipPreviewBitmap != null && pipAlpha > 0.02f) {
                    val align = when (pipConfig.corner) {
                      PipCorner.TOP_LEFT -> Alignment.TopStart
                      PipCorner.TOP_RIGHT -> Alignment.TopEnd
                      PipCorner.BOTTOM_LEFT -> Alignment.BottomStart
                      PipCorner.BOTTOM_RIGHT -> Alignment.BottomEnd
                    }
                    Box(
                      modifier = Modifier
                        .align(align)
                        .padding(6.dp)
                        .alpha(pipAlpha)
                        .width(fitW * pipConfig.size.widthFraction)
                        .clip(RoundedCornerShape(8.dp))
                        .background(AkibukiColors.DarkSurface)
                        .border(1.dp, AkibukiColors.DarkAmber.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                        .padding(2.dp)
                    ) {
                      Image(
                        bitmap = pipPreviewBitmap!!,
                        contentDescription = "PiP রেফারেন্স",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                          .fillMaxWidth()
                          .height((fitW * pipConfig.size.widthFraction).coerceIn(34.dp, 68.dp))
                          .clip(RoundedCornerShape(6.dp))
                      )
                    }
                  }

                  // Hook title overlay preview
                  if (!isBoardMode && inDrawPhase && hookConfig.enableTitleOverlay && hookConfig.titleText.isNotBlank()) {
                    val (tAlpha, tSlide) = ReelsOverlayRenderer.titleHookState(drawElapsedSec)
                    if (tAlpha > 0.02f) {
                      Box(
                        modifier = Modifier
                          .align(Alignment.TopCenter)
                          .padding(top = fitH * 0.14f)
                          .offset(y = (tSlide * 14).dp)
                          .alpha(tAlpha)
                          .clip(RoundedCornerShape(12.dp))
                          .background(AkibukiColors.DarkBackground.copy(alpha = 0.82f))
                          .border(1.dp, AkibukiColors.DarkAmber.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                          .padding(horizontal = 10.dp, vertical = 4.dp)
                      ) {
                        Text(
                          text = hookConfig.titleText.trim(),
                          fontSize = 11.sp,
                          color = AkibukiColors.DarkText,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                          fontFamily = ReelsOverlayRenderer.getComposeFontFamily(hookConfig.titleFont),
                          textAlign = TextAlign.Center
                        )
                      }
                    }
                  }

                  // Watermark preview
                  if (!isBoardMode && watermarkConfig.enabled && watermarkConfig.text.isNotBlank()) {
                    val wmAlign = when (watermarkConfig.position) {
                      WatermarkPosition.BOTTOM_RIGHT -> Alignment.BottomEnd
                      WatermarkPosition.BOTTOM_LEFT -> Alignment.BottomStart
                      WatermarkPosition.TOP_RIGHT -> Alignment.TopEnd
                      WatermarkPosition.TOP_LEFT -> Alignment.TopStart
                    }
                    Box(
                      modifier = Modifier
                        .align(wmAlign)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = watermarkConfig.opacity * 0.55f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                      Text(
                        text = watermarkConfig.text.trim(),
                        fontFamily = HindSiliguri,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = watermarkConfig.opacity)
                      )
                    }
                  }

                  // Safe-zone overlay (preview only — excluded from MP4 export)
                  if (showSafeZoneGuide) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                      val rightZoneW = size.width * 0.16f
                      val bottomZoneH = size.height * 0.19f
                      val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                      drawRect(
                        color = AkibukiColors.RecordRed.copy(alpha = 0.16f),
                        topLeft = Offset(size.width - rightZoneW, size.height * 0.34f),
                        size = Size(rightZoneW, size.height * 0.47f)
                      )
                      drawRect(
                        color = AkibukiColors.RecordRed.copy(alpha = 0.16f),
                        topLeft = Offset(0f, size.height - bottomZoneH),
                        size = Size(size.width, bottomZoneH)
                      )
                      drawRect(
                        color = AkibukiColors.DarkAmber,
                        topLeft = Offset(2f, 2f),
                        size = Size(size.width - rightZoneW - 2f, size.height - bottomZoneH - 2f),
                        style = Stroke(width = 1.6f, pathEffect = dash)
                      )
                    }
                  }

                  // Top-left ratio + elapsed badge
                  Box(
                    modifier = Modifier
                      .align(Alignment.TopStart)
                      .padding(8.dp)
                      .clip(RoundedCornerShape(10.dp))
                      .background(Color.Black.copy(alpha = 0.65f))
                      .padding(horizontal = 8.dp, vertical = 3.dp)
                  ) {
                    Text(
                      text = "$ratioLabel • ${formatMmSs(elapsedSeconds)} / ${formatMmSs(totalSec)}",
                      fontFamily = HindSiliguri,
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Bold,
                      color = AkibukiColors.DarkText
                    )
                  }
                }
              }

              // Playback & Scrubber row
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                IconButton(
                  onClick = { isPlaying = !isPlaying },
                  modifier = Modifier.testTag("creator_play_pause_btn")
                ) {
                  Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "বিরতি" else "চালান",
                    tint = AkibukiColors.DarkAmber,
                    modifier = Modifier.size(26.dp)
                  )
                }
                Slider(
                  value = elapsedSeconds.coerceIn(0f, totalSec),
                  onValueChange = {
                    isPlaying = false
                    elapsedSeconds = it
                  },
                  valueRange = 0f..totalSec,
                  modifier = Modifier.weight(1f),
                  colors = SliderDefaults.colors(
                    thumbColor = AkibukiColors.DarkAmber,
                    activeTrackColor = AkibukiColors.DarkAmber,
                    inactiveTrackColor = AkibukiColors.DarkSurfaceElevated
                  )
                )
                IconButton(
                  onClick = { showSafeZoneGuide = !showSafeZoneGuide },
                  modifier = Modifier.testTag("creator_safe_zone_btn")
                ) {
                  Icon(
                    imageVector = if (showSafeZoneGuide) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                    contentDescription = "সেফ-জোন দেখুন",
                    tint = if (showSafeZoneGuide) AkibukiColors.DarkAmber else AkibukiColors.DarkSecondary,
                    modifier = Modifier.size(20.dp)
                  )
                }
              }
            }
          }
        }

        // 3. Internal 3-Tab Switcher ("হুক" / "পোস্টের লেখা" / "এক্সপোর্ট")
        item {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .widthIn(max = 600.dp)
              .clip(RoundedCornerShape(16.dp))
              .background(AkibukiColors.DarkSurface)
              .border(1.dp, AkibukiColors.DarkBorder, RoundedCornerShape(16.dp))
              .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            val tabLabels = listOf("হুক", "পোস্টের লেখা", "এক্সপোর্ট")
            tabLabels.forEachIndexed { idx, label ->
              val active = selectedTab == idx
              Surface(
                onClick = { selectedTab = idx },
                shape = RoundedCornerShape(12.dp),
                color = if (active) AkibukiColors.DarkAmberContainer else Color.Transparent,
                border = if (active) BorderStroke(1.dp, AkibukiColors.DarkAmber.copy(alpha = 0.6f)) else null,
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("creator_tab_$idx")
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(
                    text = label,
                    fontFamily = HindSiliguri,
                    fontSize = 13.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    color = if (active) AkibukiColors.DarkAmber else AkibukiColors.DarkSecondary,
                    maxLines = 1
                  )
                }
              }
            }
          }
        }

        // 4. Active Tab Content
        item {
          Box(modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)) {
            when (selectedTab) {
              0 -> CreatorHookTab(
                hookConfig = hookConfig,
                onHookChange = { hookConfig = it }
              )
              1 -> CreatorPostTextTab(
                hookConfig = hookConfig,
                onHookChange = { hookConfig = it },
                outroConfig = outroConfig,
                onOutroChange = { outroConfig = it },
                watermarkConfig = watermarkConfig,
                onWatermarkChange = { watermarkConfig = it },
                postTextPack = postTextPack,
                onPostTextPackChange = { postTextPack = it },
                thumbnailTextConfig = thumbnailTextConfig,
                onThumbnailTextConfigChange = { thumbnailTextConfig = it },
                isSavingCover = isSavingCover,
                onSaveCustomCover = {
                  if (!isSavingCover) {
                    isSavingCover = true
                    coroutineScope.launch {
                      val savedUri = GalleryExporter.saveCustomCoverThumbnailToGallery(
                        context = context,
                        strokes = effectiveStrokes,
                        paperWidth = canvasSize.width.toInt(),
                        paperHeight = canvasSize.height.toInt(),
                        canvasColor = canvasColor,
                        canvasBgImage = canvasBgImage,
                        paperTexture = resolvedPaperTexture,
                        studioEffects = StudioExportEffects(
                          deskStyle = selectedDeskStyle,
                          enableStudioLighting = isStudioLightingEnabled,
                          enableWetInkSheen = isWetInkSheenEnabled,
                          enableDynamicHandShadow = enableDynamicHandShadow,
                          enablePaperParallax = enablePaperParallax,
                          enableAnimatedDeskProps = enableAnimatedDeskProps,
                          colorGrade = videoColorGrade
                        ),
                        watermarkConfig = watermarkConfig,
                        thumbnailTextConfig = thumbnailTextConfig,
                        resolution = videoResolution,
                        boardConfig = boardConfig,
                        customHandConfig = customHandConfig
                      )
                      isSavingCover = false
                      Toast.makeText(
                        context,
                        if (savedUri != null) "কভার PNG গ্যালারিতে সেভ হয়েছে (mahfujdrawing)" else "কভার ছবি সেভ করতে সমস্যা হয়েছে",
                        Toast.LENGTH_SHORT
                      ).show()
                    }
                  }
                }
              )
              else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (showBatteryOptCard) {
                  BatteryOptimizationCard(
                    isDarkSurface = true,
                    onAllowClick = onAllowBatteryOpt,
                    onDismissLater = onDismissBatteryOpt
                  )
                }
                CreatorExportTab(
                  durationPreset = durationPreset,
                  onPresetChange = { durationPreset = it },
                selectedReelsPreset = selectedReelsPreset,
                onReelsPresetChange = { preset ->
                  selectedReelsPreset = preset
                  durationPreset = preset.durationPreset
                  selectedCameraMode = preset.cameraMode
                  videoColorGrade = preset.colorGrade
                  enableSpeedRamp = preset.enableSpeedRamp
                  enableLightSweepReveal = preset.enableLightSweep
                  hookConfig = hookConfig.copy(enableFinalFlashHook = preset.enableFlashHook)
                  audioConfig = audioConfig.copy(asmrVolume = preset.asmrVolume)
                },
                selectedSpeed = selectedSpeed,
                onSpeedChange = { selectedSpeed = it },
                selectedCameraMode = selectedCameraMode,
                onCameraModeChange = { selectedCameraMode = it },
                videoResolution = videoResolution,
                onVideoResolutionChange = { videoResolution = it },
                audioConfig = audioConfig,
                onAudioChange = { next ->
                  audioConfig = next
                  AsmrSketchAudioGenerator.setVolume(next.asmrVolume)
                  AsmrSketchAudioGenerator.setCustomMusicVolume(next.musicVolume)
                  if (!next.enableToolSpecificAsmr) AsmrSketchAudioGenerator.pausePreviewSound()
                },
                onPickMusic = { musicPickerLauncher.launch(arrayOf("audio/*")) },
                onClearMusic = {
                  AsmrSketchAudioGenerator.releaseCustomMusicPreview()
                  audioConfig = audioConfig.copy(customMusicUriString = null, customMusicName = null)
                },
                watermarkConfig = watermarkConfig,
                onWatermarkChange = { watermarkConfig = it },
                saveCoverThumbnail = saveCoverThumbnail,
                onSaveCoverChange = { saveCoverThumbnail = it },
                finalHoldMotion = finalHoldMotion,
                onFinalHoldMotionChange = { finalHoldMotion = it },
                enableSpeedRamp = enableSpeedRamp,
                onSpeedRampChange = { enableSpeedRamp = it },
                enableLightSweepReveal = enableLightSweepReveal,
                onLightSweepChange = { enableLightSweepReveal = it },
                selectedDeskStyle = selectedDeskStyle,
                onDeskStyleChange = { selectedDeskStyle = it },
                videoColorGrade = videoColorGrade,
                onVideoColorGradeChange = { videoColorGrade = it },
                isStudioLightingEnabled = isStudioLightingEnabled,
                onStudioLightingChange = { isStudioLightingEnabled = it },
                isWetInkSheenEnabled = isWetInkSheenEnabled,
                onWetInkSheenChange = { isWetInkSheenEnabled = it },
                enableDynamicHandShadow = enableDynamicHandShadow,
                onDynamicHandShadowChange = { enableDynamicHandShadow = it },
                enablePaperParallax = enablePaperParallax,
                onPaperParallaxChange = { enablePaperParallax = it },
                enableAnimatedDeskProps = enableAnimatedDeskProps,
                onAnimatedDeskPropsChange = { enableAnimatedDeskProps = it },
                isPenAnimationEnabled = isPenAnimationEnabled,
                onPenEnabledChange = { isPenAnimationEnabled = it },
                selectedPenStyle = selectedPenStyle,
                onPenStyleChange = { selectedPenStyle = it },
                autoMatchBrushTool = autoMatchBrushTool,
                onAutoMatchBrushToolChange = { autoMatchBrushTool = it },
                penScale = penScale,
                onPenScaleChange = { penScale = it },
                penAngle = penAngle,
                onPenAngleChange = { penAngle = it },
                pipConfig = pipConfig,
                pipPreviewBitmap = pipPreviewBitmap,
                onPipChange = { pipConfig = it },
                onPickReferencePhoto = {
                  photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onClearReferencePhoto = {
                  pipConfig = pipConfig.copy(enabled = false, imageUriString = null)
                  pipPreviewBitmap = null
                },
                isExporting = isExporting,
                exportProgress = exportProgress,
                isSavedSuccess = lastExportedVideoUri != null,
                hasExportedUri = lastExportedVideoUri != null,
                onStartExport = {
                  try {
                    isPlaying = false
                    try { AsmrSketchAudioGenerator.pausePreviewSound() } catch (_: Throwable) {}
                    try { AsmrSketchAudioGenerator.pauseCustomMusicPreview() } catch (_: Throwable) {}
                    onStartExport(
                      CreatorExportRequest(
                        layerName = layerName,
                        strokes = effectiveStrokes,
                        canvasSize = canvasSize,
                        canvasColor = canvasColor,
                        canvasBgImage = canvasBgImage,
                        layers = layers,
                        includePenAnimation = isPenAnimationEnabled,
                        penScale = penScale,
                        penAngle = penAngle,
                        penStyle = selectedPenStyle,
                        autoMatchBrushTool = autoMatchBrushTool,
                        speedMultiplier = selectedSpeed.multiplier,
                        includeAsmrAudio = audioConfig.enableToolSpecificAsmr,
                        watermarkConfig = watermarkConfig,
                        cameraMode = selectedCameraMode,
                        studioEffects = StudioExportEffects(
                          deskStyle = selectedDeskStyle,
                          enableStudioLighting = isStudioLightingEnabled,
                          enableWetInkSheen = isWetInkSheenEnabled,
                          enableDynamicHandShadow = enableDynamicHandShadow,
                          enablePaperParallax = enablePaperParallax,
                          enableAnimatedDeskProps = enableAnimatedDeskProps,
                          colorGrade = videoColorGrade
                        ),
                        reelConfig = ReelExportPackage(
                          durationPreset = durationPreset,
                          hookConfig = hookConfig,
                          outroConfig = outroConfig,
                          pipConfig = pipConfig,
                          audioConfig = audioConfig,
                          finalHoldMotion = finalHoldMotion,
                          enableSpeedRamp = enableSpeedRamp,
                          enableLightSweepReveal = enableLightSweepReveal,
                          saveCoverThumbnail = saveCoverThumbnail,
                          showSafeZoneGuide = showSafeZoneGuide,
                          resolution = videoResolution,
                          thumbnailTextConfig = thumbnailTextConfig
                        ),
                        durationLabel = formatMmSs(totalSec)
                      )
                    )
                  } catch (t: Throwable) {
                    android.util.Log.e("CreatorStudioScreen", "Export button click failed", t)
                    Toast.makeText(
                      context,
                      "ভিডিও এক্সপোর্ট শুরু করতে সমস্যা হয়েছে। আপনার আঁকা নিরাপদ আছে।",
                      Toast.LENGTH_LONG
                    ).show()
                  }
                },
                onShareClick = { onShareClick(lastExportedVideoUri) }
              )
              }
            }
          }
        }
      }

      // 5. Dark Bottom Navigation Bar
      AkibukiBottomNav(
        currentDestination = AppDestination.CREATOR,
        isDark = true,
        onSelectHome = onSelectHome,
        onSelectDraw = onSelectDraw,
        onSelectCreator = {},
        onOpenSettings = onOpenSettings
      )
    }
  }
}

@Composable
private fun FormatStatusPill(
  label: String,
  active: Boolean
) {
  Box(
    modifier = Modifier
      .clip(RoundedCornerShape(10.dp))
      .background(if (active) AkibukiColors.DarkSurfaceElevated else Color.Transparent)
      .border(
        width = 1.dp,
        color = if (active) AkibukiColors.DarkAmber.copy(alpha = 0.7f) else AkibukiColors.DarkBorder,
        shape = RoundedCornerShape(10.dp)
      )
      .padding(horizontal = 8.dp, vertical = 4.dp)
  ) {
    Text(
      text = label,
      fontFamily = HindSiliguri,
      fontSize = 11.sp,
      fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
      color = if (active) AkibukiColors.DarkAmber else AkibukiColors.DarkSecondary
    )
  }
}
