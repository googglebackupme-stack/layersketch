package com.example.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.CanvasSize
import com.example.model.ExportCameraMode
import com.example.model.ExportSpeed
import com.example.model.Layer
import com.example.model.PencilStroke
import com.example.model.PenStyle
import com.example.model.StudioDeskStyle
import com.example.model.StudioExportEffects
import com.example.model.WatermarkConfig
import com.example.model.WatermarkPosition
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
  onShareClick: () -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  var isPlaying by remember { mutableStateOf(true) }
  var playbackProgress by remember { mutableFloatStateOf(1.0f) }
  var isSavingToGallery by remember { mutableStateOf(false) }
  var isSavedSuccess by remember { mutableStateOf(false) }
  var showRestartConfirm by remember { mutableStateOf(false) }

  // 1. Pen & Hand Style, Scale & 360° Angle
  var isPenAnimationEnabled by remember { mutableStateOf(true) }
  var selectedPenStyle by remember { mutableStateOf(PenStyle.DIGITAL_STYLUS) }
  var penScale by remember { mutableFloatStateOf(1.0f) }
  var penAngle by remember { mutableFloatStateOf(318f) }

  // 2. Video Speed / Timelapse Control
  var selectedSpeed by remember { mutableStateOf(ExportSpeed.SPEED_1X) }

  // 2.5 Smart Camera Zoom / Beat-Based Auto-Zoom Mode
  var selectedCameraMode by remember { mutableStateOf(ExportCameraMode.CINEMATIC_SMART) }

  // 2.6 Studio Realism Visual Effects (Desk, Lighting/Vignette, Wet Ink Sheen)
  var selectedDeskStyle by remember { mutableStateOf(StudioDeskStyle.WARM_WOOD) }
  var isStudioLightingEnabled by remember { mutableStateOf(true) }
  var isWetInkSheenEnabled by remember { mutableStateOf(true) }

  // 3. ASMR Sketching Audio
  var isAsmrSoundEnabled by remember { mutableStateOf(true) }
  var asmrVolume by remember { mutableFloatStateOf(0.85f) }

  // 4. Video Watermark / Signature
  var isWatermarkEnabled by remember { mutableStateOf(false) }
  var watermarkText by remember { mutableStateOf("Art by Mahfuj") }
  var watermarkPosition by remember { mutableStateOf(WatermarkPosition.BOTTOM_RIGHT) }
  var watermarkOpacity by remember { mutableFloatStateOf(0.85f) }

  // Build idle-pause-free arc-length timeline and smooth bidirectional camera track
  val timeline = remember(recordedStrokes, canvasSize.width, canvasSize.height) {
    ExportCameraEngine.prepareTimeline(recordedStrokes, canvasSize.width, canvasSize.height)
  }
  val cameraTrack = remember(timeline, selectedCameraMode) {
    ExportCameraEngine.buildCameraTrack(timeline, selectedCameraMode)
  }

  val totalStrokes = timeline.strokes.size
  val visibleStrokeCount = (totalStrokes * playbackProgress).toInt().coerceIn(0, totalStrokes)

  // Calculate dynamic aspect-ratio aligned preview canvas dimensions
  val maxPreviewDim = 230.dp
  val aspect = canvasSize.width / canvasSize.height
  val previewWidth = if (aspect >= 1f) maxPreviewDim else maxPreviewDim * aspect
  val previewHeight = if (aspect >= 1f) maxPreviewDim / aspect else maxPreviewDim

  // Estimated video duration in seconds (drawing + 10s final canvas showcase hold)
  val baseFrames = timeline.computeBaseFrameCount()
  val estimatedDrawFrames = (baseFrames.toFloat() / selectedSpeed.multiplier).toInt().coerceIn(30, 2400)
  val estimatedDrawSec = (estimatedDrawFrames / GalleryExporter.VIDEO_FPS.toFloat()).coerceAtLeast(1.0f)
  val estimatedDurationSec = estimatedDrawSec + GalleryExporter.FINAL_HOLD_SECONDS

  // Manage Playback loop & synchronized ASMR sound
  LaunchedEffect(isPlaying, selectedSpeed, isAsmrSoundEnabled, asmrVolume) {
    if (isPlaying) {
      if (isAsmrSoundEnabled && playbackProgress < 1f) {
        AsmrSketchAudioGenerator.startPreviewSound(asmrVolume)
      } else {
        AsmrSketchAudioGenerator.pausePreviewSound()
      }
      if (playbackProgress >= 1f) playbackProgress = 0f
      while (isPlaying && playbackProgress < 1f) {
        delay(30L)
        val step = (0.012f * selectedSpeed.multiplier).coerceIn(0.001f, 0.15f)
        playbackProgress = (playbackProgress + step).coerceAtMost(1f)
      }
      if (playbackProgress >= 1f) {
        isPlaying = false
        AsmrSketchAudioGenerator.pausePreviewSound()
      }
    } else {
      AsmrSketchAudioGenerator.pausePreviewSound()
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      AsmrSketchAudioGenerator.pausePreviewSound()
    }
  }

  Dialog(onDismissRequest = {
    AsmrSketchAudioGenerator.pausePreviewSound()
    onDismiss()
  }) {
    Column(
      modifier = Modifier
        .width(360.dp)
        .clip(RoundedCornerShape(16.dp))
        .background(Color.White)
        .border(1.dp, Color(0xFFD1D5DB), RoundedCornerShape(16.dp))
        .padding(14.dp)
        .verticalScroll(rememberScrollState()),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column {
          Text(
            text = "🎬 ভাইরাল ভিডিও স্টুডিও (Reels & Shorts)",
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF1E293B)
          )
          Text(
            text = "ক্যানভাস: ${canvasSize.name} • ${totalStrokes} স্ট্রোক",
            fontSize = 11.sp,
            color = Color(0xFF64748B)
          )
        }
        Text(
          text = "✕",
          fontSize = 16.sp,
          color = Color(0xFF94A3B8),
          modifier = Modifier
            .clickable {
              AsmrSketchAudioGenerator.pausePreviewSound()
              onDismiss()
            }
            .padding(4.dp)
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Video Preview Canvas
      Box(
        modifier = Modifier
          .width(previewWidth)
          .height(previewHeight)
          .clip(RoundedCornerShape(8.dp))
          .background(Color(0xFFF8FAFC))
          .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
      ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(3.dp).clipToBounds()) {
          val placement = StudioSceneRenderer.computePaperPlacement(
            frameWidth = size.width,
            frameHeight = size.height,
            paperWidth = canvasSize.width,
            paperHeight = canvasSize.height,
            deskStyle = selectedDeskStyle
          )
          val paperScale = placement.paperToFrameScale
          val isFinalHold = playbackProgress >= 0.995f
          val sample = timeline.sampleAt(playbackProgress)
          val cam = ExportCameraEngine.sampleCamera(
            cameraTrack,
            playbackProgress,
            isFinalHold,
            canvasSize.width,
            canvasSize.height
          )

          drawRect(
            color = when (selectedDeskStyle) {
              StudioDeskStyle.WARM_WOOD -> Color(0xFF4F3521)
              StudioDeskStyle.DARK_STUDIO -> Color(0xFF141820)
              StudioDeskStyle.NONE -> canvasColor
            }
          )

          val camPivotX = placement.left + cam.centerX * paperScale
          val camPivotY = placement.top + cam.centerY * paperScale
          translate(
            left = if (cam.zoom > 1.001f) (size.width / 2f - camPivotX * cam.zoom) else 0f,
            top = if (cam.zoom > 1.001f) (size.height / 2f - camPivotY * cam.zoom) else 0f
          ) {
            scale(cam.zoom, pivot = Offset.Zero) {
              // 1. Overhead studio desk background & layered paper shadow
              StudioSceneRenderer.drawDeskAndPaperShadowToDrawScope(
                drawScope = this,
                frameW = size.width,
                frameH = size.height,
                placement = placement,
                deskStyle = selectedDeskStyle
              )

              // 2. Paper sheet, strokes & wet ink sheen clipped cleanly inside paper bounds
              translate(left = placement.left, top = placement.top) {
                clipRect(left = 0f, top = 0f, right = placement.width, bottom = placement.height) {
                  scale(paperScale, pivot = Offset.Zero) {
                    drawRect(color = canvasColor, size = Size(canvasSize.width, canvasSize.height))
                    canvasBgImage?.let { bgBmp ->
                      drawImage(
                        image = bgBmp,
                        dstOffset = IntOffset.Zero,
                        dstSize = IntSize(canvasSize.width.toInt(), canvasSize.height.toInt())
                      )
                    }

                    for (s in sample.completedStrokes) {
                      val strokeToRender = if (s.isEraser) s.copy(color = canvasColor) else s
                      drawSharpPencilStroke(this, strokeToRender, 1.0f)
                    }

                    sample.activePartialStroke?.let { partial ->
                      val strokeToRender = if (partial.isEraser) partial.copy(color = canvasColor) else partial
                      drawSharpPencilStroke(this, strokeToRender, 1.0f)
                    }

                    if (isWetInkSheenEnabled && !isFinalHold) {
                      StudioSceneRenderer.drawWetInkSheenToDrawScope(
                        drawScope = this,
                        freshStrokes = sample.freshWetStrokes
                      )
                    }
                  }
                }
              }

              StudioSceneRenderer.drawPaperBorderToDrawScope(this, placement, selectedDeskStyle)

              // 3. Dynamic artist pen / hand extending naturally over desk
              if (isPenAnimationEnabled && !timeline.isEmpty && !isFinalHold) {
                sample.penTip?.let { tip ->
                  val penTipX = placement.left + tip.x * paperScale
                  val penTipY = placement.top + tip.y * paperScale
                  val adjustedPenScale = (paperScale * 1.4f * penScale) / cam.zoom.coerceIn(1.0f, 1.35f)
                  PenStylusRenderer.drawPenToDrawScope(
                    drawScope = this,
                    tipX = penTipX,
                    tipY = penTipY,
                    scale = adjustedPenScale,
                    angleDegrees = penAngle,
                    penStyle = selectedPenStyle,
                    isTouching = sample.isPenTouching,
                    speedNorm = sample.penSpeedNorm,
                    tiltOffsetDeg = sample.penTiltDeltaDeg
                  )
                }
              }
            }
          }

          // 4. Studio overhead lamp glow & soft lens vignette (fixed to frame)
          if (isStudioLightingEnabled) {
            StudioSceneRenderer.drawStudioLightingAndVignetteToDrawScope(this, size.width, size.height)
          }
        }

        // Live Watermark Preview Badge overlay
        if (isWatermarkEnabled && watermarkText.isNotBlank()) {
          val watermarkAlignment = when (watermarkPosition) {
            WatermarkPosition.BOTTOM_RIGHT -> Alignment.BottomEnd
            WatermarkPosition.BOTTOM_LEFT -> Alignment.BottomStart
            WatermarkPosition.TOP_RIGHT -> Alignment.TopEnd
            WatermarkPosition.TOP_LEFT -> Alignment.TopStart
          }
          Box(
            modifier = Modifier
              .fillMaxSize()
              .padding(8.dp),
            contentAlignment = watermarkAlignment
          ) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = watermarkOpacity * 0.55f))
                .border(0.5.dp, Color.White.copy(alpha = watermarkOpacity * 0.35f), RoundedCornerShape(12.dp))
                .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
              Text(
                text = "✍️ ${watermarkText.trim()}",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = watermarkOpacity)
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // Playback Scrubber & Play/Pause
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Box(
          modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF007ACC))
            .clickable { isPlaying = !isPlaying },
          contentAlignment = Alignment.Center
        ) {
          Text(if (isPlaying) "⏸" else "▶", color = Color.White, fontSize = 12.sp)
        }

        Spacer(modifier = Modifier.width(6.dp))

        Slider(
          value = playbackProgress,
          onValueChange = {
            isPlaying = false
            playbackProgress = it
          },
          valueRange = 0f..1f,
          modifier = Modifier.weight(1f).height(24.dp),
          colors = SliderDefaults.colors(
            thumbColor = Color(0xFF007ACC),
            activeTrackColor = Color(0xFF007ACC)
          )
        )
      }

      Spacer(modifier = Modifier.height(8.dp))

      // ==========================================
      // SECTION 1: VIDEO SPEED & TIMELAPSE CONTROL (0.5x, 1x, 2x, 5x, 10x)
      // ==========================================
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(8.dp))
          .background(Color(0xFFF1F5F9))
          .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(8.dp))
          .padding(8.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text("⚡", fontSize = 13.sp)
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = "ভিডিও স্পিড ও টাইমল্যাপস:",
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              color = Color(0xFF1E293B)
            )
          }
          Text(
            text = "⏱ ~${String.format("%.1f", estimatedDurationSec)} সে. (+${GalleryExporter.FINAL_HOLD_SECONDS} সে. ফাইনাল)",
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF0284C7)
          )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          ExportSpeed.values().forEach { speed ->
            val isSelected = selectedSpeed == speed
            Box(
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(5.dp))
                .background(if (isSelected) Color(0xFF0284C7) else Color.White)
                .border(
                  1.dp,
                  if (isSelected) Color(0xFF0284C7) else Color(0xFFE2E8F0),
                  RoundedCornerShape(5.dp)
                )
                .clickable { selectedSpeed = speed }
                .padding(vertical = 4.dp),
              contentAlignment = Alignment.Center
            ) {
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                  text = speed.label,
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (isSelected) Color.White else Color(0xFF1E293B)
                )
                Text(
                  text = when (speed) {
                    ExportSpeed.SPEED_0_2X -> "০.২x স্লো"
                    ExportSpeed.SPEED_0_35X -> "টিউটোরিয়াল"
                    ExportSpeed.SPEED_0_5X -> "স্মুথ"
                    ExportSpeed.SPEED_0_75X -> "রিল্যাক্সড"
                    ExportSpeed.SPEED_1X -> "স্বাভাবিক"
                    ExportSpeed.SPEED_2X -> "দ্রুত"
                    ExportSpeed.SPEED_5X -> "ল্যাপস"
                    ExportSpeed.SPEED_10X -> "শর্টস"
                  },
                  fontSize = 7.5.sp,
                  color = if (isSelected) Color.White.copy(alpha = 0.9f) else Color(0xFF64748B)
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // ==========================================
      // SECTION 1.5: SMART CAMERA AUTO-ZOOM (PEN-FOLLOW)
      // ==========================================
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(8.dp))
          .background(Color(0xFFF5F3FF))
          .border(1.dp, Color(0xFFDDD6FE), RoundedCornerShape(8.dp))
          .padding(horizontal = 10.dp, vertical = 7.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "🎥 স্মার্ট ক্যামেরা জুম (কলম ফলো)",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF4C1D95)
          )
          Text(
            text = "বিরতিহীন ও স্মুথ",
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF7C3AED)
          )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
          ExportCameraMode.values().forEach { mode ->
            val isSelected = selectedCameraMode == mode
            Box(
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(6.dp))
                .background(if (isSelected) Color(0xFF7C3AED) else Color.White)
                .border(
                  1.dp,
                  if (isSelected) Color(0xFF7C3AED) else Color(0xFFDDD6FE),
                  RoundedCornerShape(6.dp)
                )
                .clickable { selectedCameraMode = mode }
                .padding(vertical = 6.dp),
              contentAlignment = Alignment.Center
            ) {
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                  text = mode.icon,
                  fontSize = 11.sp
                )
                Text(
                  text = mode.shortLabel,
                  fontSize = 8.5.sp,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  color = if (isSelected) Color.White else Color(0xFF334155)
                )
                Text(
                  text = if (mode == ExportCameraMode.FIXED) "১.০x" else "${mode.maxZoom}x",
                  fontSize = 7.sp,
                  color = if (isSelected) Color.White.copy(alpha = 0.9f) else Color(0xFF64748B)
                )
              }
            }
          }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = selectedCameraMode.description,
          fontSize = 8.5.sp,
          color = Color(0xFF5B21B6)
        )
      }

      Spacer(modifier = Modifier.height(8.dp))

      // ==========================================
      // SECTION 1.6: STUDIO DESK, LIGHTING & WET INK REALISM
      // ==========================================
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(8.dp))
          .background(Color(0xFFFFFBEB))
          .border(1.dp, Color(0xFFFDE68A), RoundedCornerShape(8.dp))
          .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "🪑 স্টুডিও ডেস্ক ও রিয়ালিস্টিক লুক",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF78350F)
          )
          Text(
            text = "ওভারহেড সিনেম্যাটিক",
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFB45309)
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
          StudioDeskStyle.values().forEach { style ->
            val isSelected = selectedDeskStyle == style
            Box(
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(6.dp))
                .background(if (isSelected) Color(0xFFB45309) else Color.White)
                .border(
                  1.dp,
                  if (isSelected) Color(0xFFB45309) else Color(0xFFFCD34D),
                  RoundedCornerShape(6.dp)
                )
                .clickable { selectedDeskStyle = style }
                .padding(vertical = 6.dp),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = "${style.icon} ${style.label}",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = if (isSelected) Color.White else Color(0xFF78350F)
              )
            }
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Row(
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(6.dp))
              .background(if (isStudioLightingEnabled) Color(0xFFFEF3C7) else Color.White)
              .border(
                1.dp,
                if (isStudioLightingEnabled) Color(0xFFD97706) else Color(0xFFE2E8F0),
                RoundedCornerShape(6.dp)
              )
              .clickable { isStudioLightingEnabled = !isStudioLightingEnabled }
              .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
          ) {
            Text(
              text = if (isStudioLightingEnabled) "💡 লাইটিং ও ভিনিয়েট ✓" else "💡 লাইটিং বন্ধ",
              fontSize = 8.5.sp,
              fontWeight = FontWeight.Bold,
              color = if (isStudioLightingEnabled) Color(0xFF92400E) else Color(0xFF64748B)
            )
          }
          Row(
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(6.dp))
              .background(if (isWetInkSheenEnabled) Color(0xFFFEF3C7) else Color.White)
              .border(
                1.dp,
                if (isWetInkSheenEnabled) Color(0xFFD97706) else Color(0xFFE2E8F0),
                RoundedCornerShape(6.dp)
              )
              .clickable { isWetInkSheenEnabled = !isWetInkSheenEnabled }
              .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
          ) {
            Text(
              text = if (isWetInkSheenEnabled) "💧 ভেজা কালি শিমার ✓" else "💧 শিমার বন্ধ",
              fontSize = 8.5.sp,
              fontWeight = FontWeight.Bold,
              color = if (isWetInkSheenEnabled) Color(0xFF92400E) else Color(0xFF64748B)
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // ==========================================
      // SECTION 2: ASMR PENCIL SKETCHING SOUND (PENCIL AUDIO)
      // ==========================================
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(8.dp))
          .background(Color(0xFFF8FAFC))
          .border(
            1.dp,
            if (isAsmrSoundEnabled) Color(0xFF86EFAC) else Color(0xFFE2E8F0),
            RoundedCornerShape(8.dp)
          )
          .padding(horizontal = 10.dp, vertical = 6.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("🎧", fontSize = 16.sp)
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text(
                text = "ASMR স্কেচিং সাউন্ড (Pencil Audio)",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1E293B)
              )
              Text(
                text = "ভিডিওতে কাগজের খাঁটি খসখস ASMR সাউন্ড যুক্ত হবে",
                fontSize = 9.sp,
                color = Color(0xFF64748B)
              )
            }
          }
          Switch(
            checked = isAsmrSoundEnabled,
            onCheckedChange = {
              isAsmrSoundEnabled = it
              if (!it) {
                AsmrSketchAudioGenerator.pausePreviewSound()
              } else if (isPlaying) {
                AsmrSketchAudioGenerator.startPreviewSound(asmrVolume)
              }
            },
            colors = SwitchDefaults.colors(
              checkedThumbColor = Color.White,
              checkedTrackColor = Color(0xFF16A34A)
            )
          )
        }

        if (isAsmrSoundEnabled) {
          Spacer(modifier = Modifier.height(4.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("🔈", fontSize = 11.sp)
            Slider(
              value = asmrVolume,
              onValueChange = {
                asmrVolume = it
                AsmrSketchAudioGenerator.setVolume(it)
              },
              valueRange = 0.1f..1.0f,
              modifier = Modifier.weight(1f).height(20.dp),
              colors = SliderDefaults.colors(
                thumbColor = Color(0xFF16A34A),
                activeTrackColor = Color(0xFF16A34A)
              )
            )
            Text("🔊 ${(asmrVolume * 100).toInt()}%", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFF16A34A))
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // ==========================================
      // SECTION 3: PEN & HAND STYLES, SIZE & 360° ROTATION
      // ==========================================
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(8.dp))
          .background(Color(0xFFF8FAFC))
          .border(
            1.dp,
            if (isPenAnimationEnabled) Color(0xFF93C5FD) else Color(0xFFE2E8F0),
            RoundedCornerShape(8.dp)
          )
          .padding(horizontal = 10.dp, vertical = 6.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("🎨", fontSize = 16.sp)
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text(
                text = "কলম ও হাতের স্টাইল (5 Styles)",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1E293B)
              )
              Text(
                text = "বাস্তব স্টাইলাস, পেনসিল, ফাউন্টেন পেন বা শিল্পীর হাত",
                fontSize = 9.sp,
                color = Color(0xFF64748B)
              )
            }
          }
          Switch(
            checked = isPenAnimationEnabled,
            onCheckedChange = { isPenAnimationEnabled = it },
            colors = SwitchDefaults.colors(
              checkedThumbColor = Color.White,
              checkedTrackColor = Color(0xFF0284C7)
            )
          )
        }

        if (isPenAnimationEnabled) {
          Spacer(modifier = Modifier.height(6.dp))
          Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFE2E8F0)))
          Spacer(modifier = Modifier.height(6.dp))

          // 5 Pen/Hand Style Selector Chips
          Text(
            text = "🖌️ ড্রয়িং স্টাইল নির্বাচন করুন:",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF334155)
          )
          Spacer(modifier = Modifier.height(4.dp))

          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // Row 1: 3 styles
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              listOf(
                PenStyle.DIGITAL_STYLUS,
                PenStyle.GRAPHITE_PENCIL,
                PenStyle.FOUNTAIN_PEN
              ).forEach { style ->
                val isSelected = selectedPenStyle == style
                Box(
                  modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (isSelected) Color(0xFF0284C7) else Color.White)
                    .border(1.dp, if (isSelected) Color(0xFF0284C7) else Color(0xFFE2E8F0), RoundedCornerShape(5.dp))
                    .clickable { selectedPenStyle = style }
                    .padding(vertical = 4.dp),
                  contentAlignment = Alignment.Center
                ) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(style.icon, fontSize = 11.sp)
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                      text = style.title,
                      fontSize = 8.5.sp,
                      fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                      color = if (isSelected) Color.White else Color(0xFF1E293B)
                    )
                  }
                }
              }
            }

            // Row 2: 2 styles (Marker & Artist Hand)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              listOf(
                PenStyle.ART_MARKER,
                PenStyle.ARTIST_HAND
              ).forEach { style ->
                val isSelected = selectedPenStyle == style
                Box(
                  modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (isSelected) Color(0xFF0284C7) else Color.White)
                    .border(1.dp, if (isSelected) Color(0xFF0284C7) else Color(0xFFE2E8F0), RoundedCornerShape(5.dp))
                    .clickable { selectedPenStyle = style }
                    .padding(vertical = 4.dp),
                  contentAlignment = Alignment.Center
                ) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(style.icon, fontSize = 11.sp)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                      text = style.title,
                      fontSize = 9.sp,
                      fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                      color = if (isSelected) Color.White else Color(0xFF1E293B)
                    )
                  }
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(8.dp))

          // Pen Size Slider & Presets
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("📏 সাইজ:", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF334155))
            Text("${(penScale * 100).toInt()}%", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0284C7))
          }
          Slider(
            value = penScale,
            onValueChange = { penScale = it },
            valueRange = 0.5f..2.2f,
            modifier = Modifier.fillMaxWidth().height(20.dp),
            colors = SliderDefaults.colors(thumbColor = Color(0xFF0284C7), activeTrackColor = Color(0xFF0284C7))
          )

          Spacer(modifier = Modifier.height(4.dp))

          // 360° Angle Slider & Presets
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("🔄 ৩৬০° কোণ:", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF334155))
            val angleDesc = when (penAngle.toInt()) {
              in 300..345 -> "ডানহাতি"
              in 205..245 -> "বামহাতি"
              in 255..285 -> "খাড়া নিচ"
              in 75..105 -> "খাড়া উপর"
              else -> "কাস্টম"
            }
            Text("${penAngle.toInt()}° • $angleDesc", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF7C3AED))
          }
          Slider(
            value = penAngle,
            onValueChange = { penAngle = it },
            valueRange = 0f..360f,
            modifier = Modifier.fillMaxWidth().height(20.dp),
            colors = SliderDefaults.colors(thumbColor = Color(0xFF7C3AED), activeTrackColor = Color(0xFF7C3AED))
          )

          // Quick Angle Presets
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            listOf(
              "✍️ ডান (৩১৮°)" to 318f,
              "✍️ বাম (২২২°)" to 222f,
              "📐 খাড়া (২৭০°)" to 270f,
              "➡️ সোজা (০°)" to 0f
            ).forEach { (label, value) ->
              val isSelected = kotlin.math.abs(penAngle - value) < 5f
              Box(
                modifier = Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(4.dp))
                  .background(if (isSelected) Color(0xFF7C3AED) else Color(0xFFEDF2F7))
                  .clickable { penAngle = value }
                  .padding(vertical = 2.5.dp),
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = label,
                  fontSize = 8.sp,
                  fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                  color = if (isSelected) Color.White else Color(0xFF475569)
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // ==========================================
      // SECTION 4: ARTIST WATERMARK & SIGNATURE STAMP
      // ==========================================
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(8.dp))
          .background(Color(0xFFF8FAFC))
          .border(
            1.dp,
            if (isWatermarkEnabled) Color(0xFFFBBF24) else Color(0xFFE2E8F0),
            RoundedCornerShape(8.dp)
          )
          .padding(horizontal = 10.dp, vertical = 6.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("✍️", fontSize = 16.sp)
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text(
                text = "ভিডিও ওয়াটারমার্ক ও সিগনেচার",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1E293B)
              )
              Text(
                text = "ভিডিওতে আপনার নাম বা সোশ্যাল মিডিয়া হ্যান্ডেল যুক্ত করুন",
                fontSize = 9.sp,
                color = Color(0xFF64748B)
              )
            }
          }
          Switch(
            checked = isWatermarkEnabled,
            onCheckedChange = { isWatermarkEnabled = it },
            colors = SwitchDefaults.colors(
              checkedThumbColor = Color.White,
              checkedTrackColor = Color(0xFFD97706)
            )
          )
        }

        if (isWatermarkEnabled) {
          Spacer(modifier = Modifier.height(6.dp))
          OutlinedTextField(
            value = watermarkText,
            onValueChange = { watermarkText = it },
            placeholder = { Text("যেমন: Art by Mahfuj বা @handle", fontSize = 10.5.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().height(44.dp),
            textStyle = TextStyle(fontSize = 11.sp),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = Color(0xFFD97706),
              unfocusedBorderColor = Color(0xFFCBD5E1)
            )
          )

          Spacer(modifier = Modifier.height(6.dp))

          // Watermark Position Corners
          Text(
            text = "📍 ওয়াটারমার্কের অবস্থান:",
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF334155)
          )
          Spacer(modifier = Modifier.height(3.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            listOf(
              WatermarkPosition.BOTTOM_RIGHT to "↘️ নিচে ডানে",
              WatermarkPosition.BOTTOM_LEFT to "↙️ নিচে বামে",
              WatermarkPosition.TOP_RIGHT to "↗️ উপরে ডানে",
              WatermarkPosition.TOP_LEFT to "↖️ উপরে বামে"
            ).forEach { (pos, label) ->
              val isSelected = watermarkPosition == pos
              Box(
                modifier = Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(4.dp))
                  .background(if (isSelected) Color(0xFFD97706) else Color.White)
                  .border(1.dp, if (isSelected) Color(0xFFD97706) else Color(0xFFCBD5E1), RoundedCornerShape(4.dp))
                  .clickable { watermarkPosition = pos }
                  .padding(vertical = 3.dp),
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = label,
                  fontSize = 7.5.sp,
                  fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                  color = if (isSelected) Color.White else Color(0xFF1E293B)
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // PRIMARY ACTION 1: RESUME DRAWING & RECORDING
      Button(
        onClick = {
          AsmrSketchAudioGenerator.pausePreviewSound()
          onResumeRecording()
        },
        modifier = Modifier.fillMaxWidth().height(38.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
        shape = RoundedCornerShape(8.dp)
      ) {
        Icon(Icons.Default.Edit, contentDescription = "Edit More", tint = Color.White, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("▶ আরও ড্রয়িং চালিয়ে যান (Resume)", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
      }

      Spacer(modifier = Modifier.height(6.dp))

      // PRIMARY ACTION 2: SAVE VIDEO TO GALLERY
      Button(
        onClick = {
          if (!isSavingToGallery) {
            isSavingToGallery = true
            coroutineScope.launch {
              GalleryExporter.saveLayerRecordingToGallery(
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
                speedMultiplier = selectedSpeed.multiplier,
                includeAsmrAudio = isAsmrSoundEnabled,
                watermarkConfig = WatermarkConfig(
                  enabled = isWatermarkEnabled,
                  text = watermarkText,
                  position = watermarkPosition,
                  opacity = watermarkOpacity
                ),
                cameraMode = selectedCameraMode,
                studioEffects = StudioExportEffects(
                  deskStyle = selectedDeskStyle,
                  enableStudioLighting = isStudioLightingEnabled,
                  enableWetInkSheen = isWetInkSheenEnabled
                )
              )
              isSavingToGallery = false
              isSavedSuccess = true
            }
          }
        },
        modifier = Modifier.fillMaxWidth().height(42.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = if (isSavedSuccess) Color(0xFF059669) else Color(0xFF007ACC)
        ),
        shape = RoundedCornerShape(8.dp)
      ) {
        if (isSavingToGallery) {
          CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
          Spacer(modifier = Modifier.width(6.dp))
          Text("ভিডিও ও ASMR সাউন্ড এক্সপোর্ট হচ্ছে...", fontSize = 11.5.sp, color = Color.White)
        } else {
          Icon(Icons.Default.Download, contentDescription = "Save to Gallery", tint = Color.White, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            if (isSavedSuccess) "ভিডিও ও অডিও গ্যালারিতে সেভ হয়েছে ✓" else "🎬 রিলস/শর্টস ভিডিও এক্সপোর্ট ও সেভ",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      // SECONDARY ACTIONS: Restart recording, Share, Finish
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        OutlinedButton(
          onClick = {
            if (recordedStrokes.isNotEmpty()) {
              showRestartConfirm = true
            } else {
              AsmrSketchAudioGenerator.pausePreviewSound()
              onRestartRecording()
            }
          },
          modifier = Modifier.weight(1f).height(34.dp),
          shape = RoundedCornerShape(6.dp)
        ) {
          Icon(Icons.Default.Refresh, contentDescription = "Restart", modifier = Modifier.size(12.dp))
          Spacer(modifier = Modifier.width(2.dp))
          Text("নতুন রেকর্ড", fontSize = 9.5.sp)
        }

        OutlinedButton(
          onClick = onShareClick,
          modifier = Modifier.weight(1f).height(34.dp),
          shape = RoundedCornerShape(6.dp)
        ) {
          Icon(Icons.Default.Share, contentDescription = "Share", modifier = Modifier.size(12.dp))
          Spacer(modifier = Modifier.width(2.dp))
          Text("শেয়ার", fontSize = 9.5.sp)
        }

        Button(
          onClick = {
            AsmrSketchAudioGenerator.pausePreviewSound()
            onFinishRecording()
          },
          modifier = Modifier.weight(1f).height(34.dp),
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
          shape = RoundedCornerShape(6.dp)
        ) {
          Icon(Icons.Default.Stop, contentDescription = "Finish", tint = Color.White, modifier = Modifier.size(12.dp))
          Spacer(modifier = Modifier.width(2.dp))
          Text("শেষ", fontSize = 9.5.sp, color = Color.White)
        }
      }
    }

    // Warning confirmation modal
    if (showRestartConfirm) {
      androidx.compose.material3.AlertDialog(
        onDismissRequest = { showRestartConfirm = false },
        title = {
          Text("⚠️ রেকর্ড রিসেট সতর্কবার্তা", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        },
        text = {
          Text("বর্তমান রেকর্ডিংয়ের ${recordedStrokes.size}টি স্ট্রোক মুছে নতুন রেকর্ড শুরু হবে। আপনি কি নিশ্চিত?", fontSize = 12.sp)
        },
        confirmButton = {
          Button(
            onClick = {
              showRestartConfirm = false
              AsmrSketchAudioGenerator.pausePreviewSound()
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
