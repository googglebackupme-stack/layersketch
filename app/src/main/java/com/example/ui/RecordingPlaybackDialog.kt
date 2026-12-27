package com.example.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.CanvasSize
import com.example.model.ExportCameraMode
import com.example.model.ExportSpeed
import com.example.model.FinalHoldMotionStyle
import com.example.model.Layer
import com.example.model.LayerType
import com.example.model.OutroCardConfig
import com.example.model.OverlayFontStyle
import com.example.model.PaperTextureType
import com.example.model.PencilStroke
import com.example.model.PenStyle
import com.example.model.PipCorner
import com.example.model.ReelExportPackage
import com.example.model.ReelHookConfig
import com.example.model.ReelTimingCalculator
import com.example.model.ReelsExportPreset
import com.example.model.ReferencePipConfig
import com.example.model.StudioAudioConfig
import com.example.model.StudioDeskStyle
import com.example.model.StudioExportEffects
import com.example.model.TargetDurationPreset
import com.example.model.VideoColorGrade
import com.example.model.VideoResolution
import com.example.model.WatermarkConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun RecordingPlaybackDialog(
  canvasSize: CanvasSize,
  layerName: String,
  recordedStrokes: List<PencilStroke>,
  canvasColor: Color = Color.White,
  canvasBgImage: ImageBitmap? = null,
  layers: List<Layer> = emptyList(),
  onResumeRecording: () -> Unit,
  onRestartRecording: () -> Unit,
  onFinishRecording: () -> Unit,
  onShareClick: (android.net.Uri?) -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  // Playback timeline state (total elapsed seconds across Hook -> Drawing -> 10s Hold)
  var isPlaying by remember { mutableStateOf(true) }
  var elapsedSeconds by remember { mutableFloatStateOf(0f) }
  var isSavingToGallery by remember { mutableStateOf(false) }
  var exportStatusText by remember { mutableStateOf("") }
  var exportProgress by remember { mutableFloatStateOf(0f) }
  var isSavedSuccess by remember { mutableStateOf(false) }
  var lastExportedVideoUri by remember { mutableStateOf<android.net.Uri?>(null) }
  var showRestartConfirm by remember { mutableStateOf(false) }
  var selectedTab by remember { mutableIntStateOf(0) }

  val savedSettings = remember { com.example.data.StudioPreferences.loadStudioSettings(context) }

  // 1. Duration Preset, Speed, Camera & Final Hold Motion (remembered across sessions)
  var durationPreset by remember { mutableStateOf(savedSettings.durationPreset) }
  var selectedSpeed by remember { mutableStateOf(savedSettings.selectedSpeed) }
  var selectedCameraMode by remember { mutableStateOf(savedSettings.selectedCameraMode) }
  var finalHoldMotion by remember { mutableStateOf(savedSettings.finalHoldMotion) }
  var enableSpeedRamp by remember { mutableStateOf(savedSettings.enableSpeedRamp) }
  var enableLightSweepReveal by remember { mutableStateOf(savedSettings.enableLightSweepReveal) }
  var saveCoverThumbnail by remember { mutableStateOf(savedSettings.saveCoverThumbnail) }
  var showSafeZoneGuide by remember { mutableStateOf(savedSettings.showSafeZoneGuide) }

  val resolvedPaperTexture = remember(layers) {
    layers.find { it.type == LayerType.BACKGROUND }?.paperTexture ?: PaperTextureType.COLD_PRESS
  }

  // 2. Opening Hooks, Outro Card & Reference Photo PiP
  var hookConfig by remember { mutableStateOf(savedSettings.hookConfig) }
  var outroConfig by remember { mutableStateOf(savedSettings.outroConfig) }
  var pipConfig by remember { mutableStateOf(ReferencePipConfig()) }
  var pipPreviewBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

  // 3. Tool-specific ASMR & Custom Music Mixer
  var audioConfig by remember { mutableStateOf(savedSettings.audioConfig) }

  // 4. Pen/Hand, Desk Realism & Watermark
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

  // Warm-cache photorealistic studio desk, brush rack, porcelain palette & water pot photos once
  LaunchedEffect(Unit) {
    StudioSceneRenderer.ensureDeskAssetsLoaded(context)
    StudioDeskPropsRenderer.ensureAssetsLoaded(context)
  }

  // Automatically save Reels Studio preferences whenever changed
  LaunchedEffect(
    durationPreset, selectedSpeed, selectedCameraMode, finalHoldMotion,
    enableSpeedRamp, enableLightSweepReveal, saveCoverThumbnail, showSafeZoneGuide,
    hookConfig, outroConfig, audioConfig,
    isPenAnimationEnabled, selectedPenStyle, autoMatchBrushTool, penScale, penAngle,
    selectedDeskStyle, isStudioLightingEnabled, isWetInkSheenEnabled,
    enableDynamicHandShadow, enablePaperParallax, enableAnimatedDeskProps, videoResolution, videoColorGrade,
    watermarkConfig
  ) {
    com.example.data.StudioPreferences.saveStudioSettings(
      context,
      com.example.data.SavedStudioSettings(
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
        watermarkConfig = watermarkConfig
      )
    )
  }

  // Zero-permission Photo Picker for Reference Photo PiP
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

  // Zero-permission SAF OpenDocument for Custom Background Music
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

  // Idle-pause-free timeline & smooth bidirectional camera track
  val timeline = remember(
    recordedStrokes, canvasSize.width, canvasSize.height,
    enableAnimatedDeskProps, selectedPenStyle, autoMatchBrushTool, durationPreset
  ) {
    ExportCameraEngine.prepareTimeline(
      rawStrokes = recordedStrokes,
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
  val timingBreakdown = remember(baseFrames, selectedSpeed, durationPreset, hookConfig.enableFinalFlashHook, timeline.isEmpty) {
    ReelTimingCalculator.compute(
      baseDrawFrames = baseFrames,
      manualSpeedMultiplier = selectedSpeed.multiplier,
      preset = durationPreset,
      enableFinalFlashHook = hookConfig.enableFinalFlashHook && !timeline.isEmpty
    )
  }
  val totalSec = timingBreakdown.totalSec.coerceAtLeast(1f)
  val hookSec = timingBreakdown.hookSec
  val drawSec = timingBreakdown.drawSec
  val holdStartSec = hookSec + drawSec

  // Clamp elapsed seconds when preset changes
  LaunchedEffect(totalSec) {
    if (elapsedSeconds > totalSec) elapsedSeconds = totalSec
  }

  // Phase flags derived from current elapsedSeconds
  val inHookPhase = hookSec > 0f && elapsedSeconds < hookSec
  val inDrawPhase = elapsedSeconds >= hookSec && elapsedSeconds < holdStartSec
  val inHoldPhase = elapsedSeconds >= holdStartSec
  val hookFrac = if (hookSec > 0f) (elapsedSeconds / hookSec).coerceIn(0f, 1f) else 1f
  val drawElapsedSec = (elapsedSeconds - hookSec).coerceAtLeast(0f)
  val linearDrawProgress = if (drawSec > 0f) (drawElapsedSec / drawSec).coerceIn(0f, 1f) else 1f
  val drawProgress = ReelTimingCalculator.applySpeedRamp(linearDrawProgress, enableSpeedRamp)
  val holdElapsedSec = (elapsedSeconds - holdStartSec).coerceAtLeast(0f)
  val holdFrac = (holdElapsedSec / ReelTimingCalculator.FINAL_HOLD_SECONDS.toFloat()).coerceIn(0f, 1f)

  // Synchronized preview playback loop & stroke-synced dual audio (ASMR during drawing + Music throughout)
  LaunchedEffect(
    isPlaying,
    totalSec,
    enableSpeedRamp,
    resolvedPaperTexture,
    audioConfig.enableToolSpecificAsmr,
    audioConfig.asmrVolume,
    audioConfig.customMusicUriString,
    audioConfig.musicVolume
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
    var prevPreviewStrokeIdx = -2
    while (isPlaying && elapsedSeconds < totalSec) {
      val activeDraw = elapsedSeconds >= hookSec && elapsedSeconds < holdStartSec
      if (audioConfig.enableToolSpecificAsmr && activeDraw && !timeline.isEmpty && drawSec > 0f) {
        val lin = ((elapsedSeconds - hookSec) / drawSec).coerceIn(0f, 1f)
        val ramped = ReelTimingCalculator.applySpeedRamp(lin, enableSpeedRamp)
        val audioSample = timeline.sampleAt(ramped)
        val isStrokeStart = audioSample.isPenTouching && audioSample.activeStrokeIndex != prevPreviewStrokeIdx
        prevPreviewStrokeIdx = if (audioSample.isPenTouching) audioSample.activeStrokeIndex else -1
        AsmrSketchAudioGenerator.updateLiveStrokeState(
          isTouching = audioSample.isPenTouching,
          speedNorm = audioSample.penSpeedNorm,
          pressure = audioSample.penPressure,
          toolType = audioSample.activeToolType,
          paperTexture = resolvedPaperTexture,
          isStrokeStart = isStrokeStart,
          volume = audioConfig.asmrVolume,
          holdMs = 120L
        )
      } else {
        prevPreviewStrokeIdx = -2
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

  DisposableEffect(Unit) {
    onDispose {
      AsmrSketchAudioGenerator.pausePreviewSound()
      AsmrSketchAudioGenerator.releaseCustomMusicPreview()
    }
  }

  fun stopAllPreviewAudio() {
    AsmrSketchAudioGenerator.pausePreviewSound()
    AsmrSketchAudioGenerator.pauseCustomMusicPreview()
  }

  val maxPreviewDim = 235.dp
  val aspect = canvasSize.width / canvasSize.height
  val previewWidth = if (aspect >= 1f) maxPreviewDim else maxPreviewDim * aspect
  val previewHeight = if (aspect >= 1f) maxPreviewDim / aspect else maxPreviewDim

  val phaseBadge = when {
    inHookPhase -> "⚡ ফাইনাল ঝলক (১s)"
    inDrawPhase -> "✍️ ড্রয়িং"
    else -> "✨ ফাইনাল রিভিল (১০s)"
  }

  Dialog(
    onDismissRequest = {
      stopAllPreviewAudio()
      onDismiss()
    },
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth(0.95f)
        .clip(RoundedCornerShape(18.dp))
        .background(Color.White)
        .border(1.dp, Color(0xFFD1D5DB), RoundedCornerShape(18.dp))
        .padding(12.dp)
        .verticalScroll(rememberScrollState()),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "🎬 রিলস ভিডিও স্টুডিও",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF0F172A)
          )
          Text(
            text = "${canvasSize.name} • ${timeline.strokes.size} স্ট্রোক",
            fontSize = 10.5.sp,
            color = Color(0xFF64748B)
          )
        }
        IconButton(onClick = {
          stopAllPreviewAudio()
          onDismiss()
        }) {
          Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন", tint = Color(0xFF64748B))
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      // 3-Phase Live Preview Viewport
      Box(
        modifier = Modifier
          .width(previewWidth)
          .height(previewHeight)
          .clip(RoundedCornerShape(10.dp))
          .background(Color(0xFF141820))
          .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
      ) {
        Canvas(modifier = Modifier.fillMaxSize().clipToBounds()) {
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

              // Full-bleed seamless desk surface BEFORE camera transform so zoom-out has zero seams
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
                          drawSharpPencilStroke(this, if (partial.isEraser) partial.copy(color = canvasColor) else partial, 1.0f)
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
                        PenStyle.fromDrawingTool(com.example.model.PencilPalette.getGrade(activeGradeCode).toolType)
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

            else -> {
              // Phase 3: 10-second final hold with smooth Ken Burns zoom-in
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
            } finally {
              if (saveCount != -1) nativeCanvas.restoreToCount(saveCount)
            }
          }
        }

        // Phase pill badge (top-center subtle preview hint)
        Box(
          modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(top = 5.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black.copy(alpha = 0.55f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
          Text(phaseBadge, fontSize = 7.5.sp, color = Color.White, fontWeight = FontWeight.Bold)
        }

        // Reference Photo PiP Live Preview
        val pipAlpha = when {
          inDrawPhase -> 1f
          inHoldPhase -> (1f - ReelsOverlayRenderer.smoothStep((holdElapsedSec / 0.8f).coerceIn(0f, 1f)))
          else -> 0f
        }
        if (pipConfig.enabled && pipPreviewBitmap != null && pipAlpha > 0.02f) {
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
              .width(previewWidth * pipConfig.size.widthFraction)
              .clip(RoundedCornerShape(6.dp))
              .background(Color.White)
              .padding(2.dp)
          ) {
            Image(
              bitmap = pipPreviewBitmap!!,
              contentDescription = "PiP প্রিভিউ",
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .fillMaxWidth()
                .height((previewWidth * pipConfig.size.widthFraction).coerceIn(28.dp, 54.dp))
                .clip(RoundedCornerShape(4.dp))
            )
          }
        }

        // First 2 seconds Animated Hook Title Live Preview
        if (inDrawPhase && hookConfig.enableTitleOverlay && hookConfig.titleText.isNotBlank()) {
          val (tAlpha, tSlide) = ReelsOverlayRenderer.titleHookState(drawElapsedSec)
          if (tAlpha > 0.02f) {
            Box(
              modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = previewHeight * 0.16f)
                .offset(y = (tSlide * 16).dp)
                .alpha(tAlpha)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF0F172A).copy(alpha = 0.78f))
                .border(0.8.dp, Color(0xFFFBBF24).copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
              Text(
                text = hookConfig.titleText.trim(),
                fontSize = 9.sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontFamily = ReelsOverlayRenderer.getComposeFontFamily(hookConfig.titleFont),
                textAlign = TextAlign.Center
              )
            }
          }
        }

        // Outro Artist Signature & Follow CTA Card Live Preview
        if (inHoldPhase && outroConfig.enabled && (outroConfig.artistName.isNotBlank() || outroConfig.socialHandle.isNotBlank())) {
          val (cAlpha, cSlide) = ReelsOverlayRenderer.outroCardState(holdElapsedSec)
          if (cAlpha > 0.02f) {
            Row(
              modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(0.88f)
                .padding(bottom = 8.dp)
                .offset(y = (cSlide * 14).dp)
                .alpha(cAlpha)
                .clip(RoundedCornerShape(10.dp))
                .background(
                  Brush.linearGradient(
                    listOf(Color(0xE60F172A), Color(0xDC1E293B))
                  )
                )
                .border(0.6.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                .padding(horizontal = 7.dp, vertical = 5.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Column(modifier = Modifier.weight(1f)) {
                if (outroConfig.artistName.isNotBlank()) {
                  Text(
                    text = outroConfig.artistName.trim(),
                    fontSize = 9.sp,
                    color = Color.White,
                    fontFamily = ReelsOverlayRenderer.getComposeFontFamily(outroConfig.signatureFont),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
                if (outroConfig.socialHandle.isNotBlank()) {
                  Text(
                    text = outroConfig.socialHandle.trim(),
                    fontSize = 7.sp,
                    color = Color(0xFFCBD5E1),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }
              if (outroConfig.ctaText.isNotBlank()) {
                Box(
                  modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFFEA580C), Color(0xFFD97706))))
                    .padding(horizontal = 6.dp, vertical = 2.5.dp)
                ) {
                  Text(
                    text = outroConfig.ctaText.trim(),
                    fontSize = 7.sp,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontFamily = ReelsOverlayRenderer.getComposeFontFamily(OverlayFontStyle.HIND_SILIGURI)
                  )
                }
              }
            }
          }
        }

        // Pinned Watermark Badge Live Preview
        if (watermarkConfig.enabled && watermarkConfig.text.isNotBlank()) {
          val wmAlign = when (watermarkConfig.position) {
            com.example.model.WatermarkPosition.BOTTOM_RIGHT -> Alignment.BottomEnd
            com.example.model.WatermarkPosition.BOTTOM_LEFT -> Alignment.BottomStart
            com.example.model.WatermarkPosition.TOP_RIGHT -> Alignment.TopEnd
            com.example.model.WatermarkPosition.TOP_LEFT -> Alignment.TopStart
          }
          Box(
            modifier = Modifier
              .align(wmAlign)
              .padding(6.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(Color.Black.copy(alpha = watermarkConfig.opacity * 0.55f))
              .border(0.5.dp, Color.White.copy(alpha = watermarkConfig.opacity * 0.35f), RoundedCornerShape(10.dp))
              .padding(horizontal = 6.dp, vertical = 2.dp)
          ) {
            Text(
              text = "✍️ ${watermarkConfig.text.trim()}",
              fontSize = 8.sp,
              fontWeight = FontWeight.Bold,
              color = Color.White.copy(alpha = watermarkConfig.opacity)
            )
          }
        }

        // Preview-only Reels Safe-Zone Guide Overlay (strictly excluded from MP4 export)
        if (showSafeZoneGuide) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val rightZoneW = size.width * 0.16f
            val bottomZoneH = size.height * 0.19f
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)

            // Right-side Reels Like/Comment/Share/Audio action rail danger zone
            drawRect(
              color = Color(0xFFEF4444).copy(alpha = 0.14f),
              topLeft = Offset(size.width - rightZoneW, size.height * 0.34f),
              size = Size(rightZoneW, size.height * 0.47f)
            )
            // Bottom caption & handle danger zone
            drawRect(
              color = Color(0xFFEF4444).copy(alpha = 0.14f),
              topLeft = Offset(0f, size.height - bottomZoneH),
              size = Size(size.width, bottomZoneH)
            )
            // Safe content boundary box
            drawRect(
              color = Color(0xFFFDE047).copy(alpha = 0.85f),
              topLeft = Offset(2f, 2f),
              size = Size(size.width - rightZoneW - 2f, size.height - bottomZoneH - 2f),
              style = Stroke(width = 1.6f, pathEffect = dashEffect)
            )
          }
          Box(
            modifier = Modifier
              .align(Alignment.BottomStart)
              .padding(start = 6.dp, bottom = 5.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(Color(0xCC7F1D1D))
              .padding(horizontal = 5.dp, vertical = 2.dp)
          ) {
            Text(
              text = "সেফ-জোন (এক্সপোর্টে আসবে না)",
              fontSize = 6.5.sp,
              fontWeight = FontWeight.Bold,
              color = Color.White
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      // Exact Timeline Breakdown Pill
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(10.dp))
          .background(Color(0xFFF1F5F9))
          .padding(horizontal = 10.dp, vertical = 4.dp)
      ) {
        val summary = buildString {
          if (hookSec > 0f) append("১s ঝলক • ")
          append("${String.format("%.1f", drawSec)}s আর্ট • ১০s ফাইনাল = ${String.format("%.1f", totalSec)}s")
        }
        Text(summary, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
      }

      Spacer(modifier = Modifier.height(4.dp))

      // Scrubber Row (Play/Pause >= 48dp touch target)
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
      ) {
        IconButton(
          onClick = { isPlaying = !isPlaying }
        ) {
          Icon(
            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = if (isPlaying) "পজ করুন" else "চালান",
            tint = Color(0xFF0284C7),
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
            thumbColor = Color(0xFF0284C7),
            activeTrackColor = Color(0xFF0284C7)
          )
        )
        Text(
          text = "${String.format("%.0f", elapsedSeconds)}/${String.format("%.0f", totalSec)}s",
          fontSize = 9.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = Color(0xFF475569)
        )
      }

      // Quick Chapter Jump Pills (Hook / Draw / Reveal)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
      ) {
        val jumpItems = buildList {
          if (hookSec > 0f) add(Triple("হুক", 0f, inHookPhase))
          add(Triple("ড্রয়িং", hookSec, inDrawPhase))
          add(Triple("রিভিল", holdStartSec, !inHookPhase && !inDrawPhase))
        }
        jumpItems.forEach { (label, targetSec, active) ->
          Box(
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(10.dp))
              .background(if (active) Color(0xFF0284C7) else Color(0xFFF1F5F9))
              .border(
                width = 1.dp,
                color = if (active) Color(0xFF0284C7) else Color(0xFFE2E8F0),
                shape = RoundedCornerShape(10.dp)
              )
              .clickable {
                isPlaying = false
                elapsedSeconds = targetSec.coerceIn(0f, totalSec)
              }
              .padding(horizontal = 12.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = label,
              fontSize = 9.5.sp,
              fontWeight = FontWeight.Bold,
              color = if (active) Color.White else Color(0xFF334155)
            )
          }
        }
      }

      // One-Tap Reels Production Presets
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
      ) {
        ReelsExportPreset.values().forEach { preset ->
          val active = selectedReelsPreset == preset
          Box(
            modifier = Modifier
              .weight(1f)
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(10.dp))
              .background(if (active) Color(0xFF7C3AED) else Color(0xFFF8FAFC))
              .border(
                width = 1.dp,
                color = if (active) Color(0xFF7C3AED) else Color(0xFFCBD5E1),
                shape = RoundedCornerShape(10.dp)
              )
              .clickable {
                selectedReelsPreset = preset
                durationPreset = preset.durationPreset
                selectedCameraMode = preset.cameraMode
                videoColorGrade = preset.colorGrade
                enableSpeedRamp = preset.enableSpeedRamp
                enableLightSweepReveal = preset.enableLightSweep
                hookConfig = hookConfig.copy(enableFinalFlashHook = preset.enableFlashHook)
                audioConfig = audioConfig.copy(asmrVolume = preset.asmrVolume)
                AsmrSketchAudioGenerator.setVolume(preset.asmrVolume)
              }
              .padding(horizontal = 4.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = "${preset.icon} ${preset.label}",
              fontSize = 8.5.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              color = if (active) Color.White else Color(0xFF1E293B)
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      // 4 Compact Studio Tabs
      val tabs = listOf("সময় ও জুম", "হুক ও কার্ড", "অডিও", "কলম ও লুক")
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(10.dp))
          .background(Color(0xFFF1F5F9))
          .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
      ) {
        tabs.forEachIndexed { idx, label ->
          val active = selectedTab == idx
          Box(
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(if (active) Color(0xFF0F172A) else Color.Transparent)
              .clickable { selectedTab = idx }
              .padding(horizontal = 2.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = label,
              fontSize = 9.sp,
              fontWeight = FontWeight.Bold,
              color = if (active) Color.White else Color(0xFF475569),
              maxLines = 1,
              textAlign = TextAlign.Center
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // Active Tab Panel
      when (selectedTab) {
        0 -> TimingAndCameraTab(
          durationPreset = durationPreset,
          onPresetChange = { durationPreset = it },
          selectedSpeed = selectedSpeed,
          onSpeedChange = { selectedSpeed = it },
          selectedCameraMode = selectedCameraMode,
          onCameraModeChange = { selectedCameraMode = it },
          finalHoldMotion = finalHoldMotion,
          onFinalHoldMotionChange = { finalHoldMotion = it },
          enableSpeedRamp = enableSpeedRamp,
          onSpeedRampChange = { enableSpeedRamp = it },
          enableLightSweepReveal = enableLightSweepReveal,
          onLightSweepChange = { enableLightSweepReveal = it },
          saveCoverThumbnail = saveCoverThumbnail,
          onSaveCoverChange = { saveCoverThumbnail = it },
          showSafeZoneGuide = showSafeZoneGuide,
          onSafeZoneGuideChange = { showSafeZoneGuide = it }
        )
        1 -> HooksAndCardsTab(
          hookConfig = hookConfig,
          onHookChange = { hookConfig = it },
          outroConfig = outroConfig,
          onOutroChange = { outroConfig = it },
          pipConfig = pipConfig,
          pipPreviewBitmap = pipPreviewBitmap,
          onPipChange = { pipConfig = it },
          onPickReferencePhoto = {
            photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
          },
          onClearReferencePhoto = {
            pipConfig = pipConfig.copy(enabled = false, imageUriString = null)
            pipPreviewBitmap = null
          }
        )
        2 -> AudioMixTab(
          audioConfig = audioConfig,
          onAudioChange = { next ->
            audioConfig = next
            AsmrSketchAudioGenerator.setVolume(next.asmrVolume)
            AsmrSketchAudioGenerator.setCustomMusicVolume(next.musicVolume)
            if (!next.enableToolSpecificAsmr) AsmrSketchAudioGenerator.pausePreviewSound()
          },
          onPickMusic = {
            musicPickerLauncher.launch(arrayOf("audio/*"))
          },
          onClearMusic = {
            AsmrSketchAudioGenerator.releaseCustomMusicPreview()
            audioConfig = audioConfig.copy(customMusicUriString = null, customMusicName = null)
          }
        )
        else -> PenAndLookTab(
          selectedDeskStyle = selectedDeskStyle,
          onDeskStyleChange = { selectedDeskStyle = it },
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
          videoResolution = videoResolution,
          onVideoResolutionChange = { videoResolution = it },
          videoColorGrade = videoColorGrade,
          onVideoColorGradeChange = { videoColorGrade = it },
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
          watermarkConfig = watermarkConfig,
          onWatermarkChange = { watermarkConfig = it }
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Export Progress Indicator
      if (isSavingToGallery) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
          Text(
            text = exportStatusText.ifBlank { "ভিডিও এক্সপোর্ট হচ্ছে..." },
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF0284C7)
          )
          Spacer(modifier = Modifier.height(4.dp))
          LinearProgressIndicator(
            progress = { exportProgress.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
            color = Color(0xFF0284C7),
            trackColor = Color(0xFFE0F2FE)
          )
        }
      }

      // PRIMARY ACTION: EXPORT & SAVE REELS VIDEO
      Button(
        onClick = {
          if (!isSavingToGallery) {
            stopAllPreviewAudio()
            isPlaying = false
            isSavingToGallery = true
            isSavedSuccess = false
            exportProgress = 0.02f
            exportStatusText = "শুরু হচ্ছে..."
            coroutineScope.launch {
              val uri = GalleryExporter.saveLayerRecordingToGallery(
                context = context,
                layerName = layerName,
                strokes = recordedStrokes,
                paperWidth = canvasSize.width.toInt(),
                paperHeight = canvasSize.height.toInt(),
                layers = layers,
                canvasColor = canvasColor,
                canvasBgImage = canvasBgImage,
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
                  resolution = videoResolution
                ),
                onProgress = { status, frac ->
                  exportStatusText = status
                  exportProgress = frac
                }
              )
              isSavingToGallery = false
              lastExportedVideoUri = uri
              isSavedSuccess = uri != null
            }
          }
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = if (isSavedSuccess) Color(0xFF059669) else Color(0xFF0284C7)
        ),
        shape = RoundedCornerShape(10.dp)
      ) {
        if (isSavingToGallery) {
          CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
          Spacer(modifier = Modifier.width(8.dp))
          Text("এক্সপোর্ট হচ্ছে... ${(exportProgress * 100).toInt()}%", fontSize = 12.sp, color = Color.White)
        } else {
          Icon(Icons.Default.Download, contentDescription = "গ্যালারিতে সেভ", tint = Color.White, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = if (isSavedSuccess) "রিলস গ্যালারিতে সেভ হয়েছে ✓" else "🎬 রিলস ভিডিও এক্সপোর্ট ও সেভ",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      // Resume Drawing Button
      Button(
        onClick = {
          stopAllPreviewAudio()
          onResumeRecording()
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
        shape = RoundedCornerShape(10.dp)
      ) {
        Icon(Icons.Default.Edit, contentDescription = "আরও আঁকুন", tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("▶ আরও ড্রয়িং চালিয়ে যান", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
      }

      Spacer(modifier = Modifier.height(6.dp))

      // Secondary Actions Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        OutlinedButton(
          onClick = {
            if (recordedStrokes.isNotEmpty()) {
              showRestartConfirm = true
            } else {
              stopAllPreviewAudio()
              onRestartRecording()
            }
          },
          modifier = Modifier.weight(1f).heightIn(min = 48.dp),
          shape = RoundedCornerShape(8.dp)
        ) {
          Icon(Icons.Default.Refresh, contentDescription = "নতুন রেকর্ড", modifier = Modifier.size(14.dp))
          Spacer(modifier = Modifier.width(3.dp))
          Text("নতুন", fontSize = 10.sp)
        }
        OutlinedButton(
          onClick = {
            stopAllPreviewAudio()
            onShareClick(lastExportedVideoUri)
          },
          modifier = Modifier.weight(1f).heightIn(min = 48.dp),
          shape = RoundedCornerShape(8.dp),
          border = if (isSavedSuccess && lastExportedVideoUri != null) {
            androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFF059669))
          } else {
            androidx.compose.material3.ButtonDefaults.outlinedButtonBorder
          }
        ) {
          Icon(
            Icons.Default.Share,
            contentDescription = "শেয়ার MP4",
            tint = if (isSavedSuccess && lastExportedVideoUri != null) Color(0xFF059669) else Color(0xFF0F172A),
            modifier = Modifier.size(14.dp)
          )
          Spacer(modifier = Modifier.width(3.dp))
          Text(
            if (isSavedSuccess && lastExportedVideoUri != null) "শেয়ার MP4" else "শেয়ার",
            fontSize = 10.sp,
            color = if (isSavedSuccess && lastExportedVideoUri != null) Color(0xFF059669) else Color(0xFF0F172A),
            fontWeight = if (isSavedSuccess && lastExportedVideoUri != null) FontWeight.Bold else FontWeight.Normal
          )
        }
        Button(
          onClick = {
            stopAllPreviewAudio()
            onFinishRecording()
          },
          modifier = Modifier.weight(1f).heightIn(min = 48.dp),
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
          shape = RoundedCornerShape(8.dp)
        ) {
          Icon(Icons.Default.Stop, contentDescription = "শেষ", tint = Color.White, modifier = Modifier.size(14.dp))
          Spacer(modifier = Modifier.width(3.dp))
          Text("শেষ", fontSize = 10.sp, color = Color.White)
        }
      }
    }

    if (showRestartConfirm) {
      AlertDialog(
        onDismissRequest = { showRestartConfirm = false },
        title = { Text("⚠️ রেকর্ড রিসেট সতর্কবার্তা", fontWeight = FontWeight.Bold, fontSize = 14.sp) },
        text = { Text("বর্তমান রেকর্ডিংয়ের ${recordedStrokes.size}টি স্ট্রোক মুছে নতুন রেকর্ড শুরু হবে। আপনি কি নিশ্চিত?", fontSize = 12.sp) },
        confirmButton = {
          Button(
            onClick = {
              showRestartConfirm = false
              stopAllPreviewAudio()
              onRestartRecording()
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
          ) {
            Text("হ্যাঁ, রিসেট করুন", fontSize = 11.sp)
          }
        },
        dismissButton = {
          OutlinedButton(onClick = { showRestartConfirm = false }) {
            Text("বাতিল", fontSize = 11.sp)
          }
        }
      )
    }
  }
}
