package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ExportCameraMode
import com.example.model.ExportSpeed
import com.example.model.FinalHoldMotionStyle
import com.example.model.OutroCardConfig
import com.example.model.OverlayFontStyle
import com.example.model.PenStyle
import com.example.model.PipCorner
import com.example.model.PipSize
import com.example.model.ReelHookConfig
import com.example.model.ReferencePipConfig
import com.example.model.StudioAudioConfig
import com.example.model.StudioDeskStyle
import com.example.model.TargetDurationPreset
import com.example.model.VideoColorGrade
import com.example.model.VideoResolution
import com.example.model.WatermarkConfig
import com.example.model.WatermarkPosition
import kotlin.math.abs

@Composable
internal fun TimingAndCameraTab(
  durationPreset: TargetDurationPreset,
  onPresetChange: (TargetDurationPreset) -> Unit,
  selectedSpeed: ExportSpeed,
  onSpeedChange: (ExportSpeed) -> Unit,
  selectedCameraMode: ExportCameraMode,
  onCameraModeChange: (ExportCameraMode) -> Unit,
  finalHoldMotion: FinalHoldMotionStyle,
  onFinalHoldMotionChange: (FinalHoldMotionStyle) -> Unit,
  enableSpeedRamp: Boolean,
  onSpeedRampChange: (Boolean) -> Unit,
  enableLightSweepReveal: Boolean,
  onLightSweepChange: (Boolean) -> Unit,
  saveCoverThumbnail: Boolean,
  onSaveCoverChange: (Boolean) -> Unit,
  showSafeZoneGuide: Boolean,
  onSafeZoneGuideChange: (Boolean) -> Unit
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    // 1. One-tap Reels Duration Presets
    StudioSectionCard(
      bgColor = Color(0xFFF0F9FF),
      borderColor = Color(0xFFBAE6FD),
      title = "⏱ রিলস সময় প্রিসেট (অটো-স্পিড)",
      badge = if (durationPreset.targetTotalSeconds != null) "স্বয়ংক্রিয় গতি" else "কাস্টম গতি",
      titleColor = Color(0xFF0C4A6E),
      badgeColor = Color(0xFF0284C7)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
      ) {
        TargetDurationPreset.values().forEach { preset ->
          val active = durationPreset == preset
          StudioChip(
            modifier = Modifier.weight(1f),
            selected = active,
            activeColor = Color(0xFF0284C7),
            borderColor = Color(0xFFBAE6FD),
            onClick = { onPresetChange(preset) }
          ) {
            Text(
              text = preset.shortLabel,
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              color = if (active) Color.White else Color(0xFF0F172A)
            )
          }
        }
      }

      if (durationPreset == TargetDurationPreset.AUTO_CUSTOM) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "ড্রয়িং স্পিড:",
          fontSize = 10.sp,
          fontWeight = FontWeight.SemiBold,
          color = Color(0xFF334155)
        )
        Spacer(modifier = Modifier.height(4.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          items(ExportSpeed.values().toList()) { speed ->
            val active = selectedSpeed == speed
            StudioChip(
              selected = active,
              activeColor = Color(0xFF0284C7),
              borderColor = Color(0xFFCBD5E1),
              horizontalPad = 10,
              onClick = { onSpeedChange(speed) }
            ) {
              Text(
                text = speed.label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (active) Color.White else Color(0xFF1E293B)
              )
            }
          }
        }
      }
    }

    // 2. Smart Camera Auto-Zoom
    StudioSectionCard(
      bgColor = Color(0xFFF5F3FF),
      borderColor = Color(0xFFDDD6FE),
      title = "🎥 স্মার্ট ক্যামেরা জুম",
      badge = "বিরতিহীন ও স্মুথ",
      titleColor = Color(0xFF4C1D95),
      badgeColor = Color(0xFF7C3AED)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        ExportCameraMode.values().forEach { mode ->
          val active = selectedCameraMode == mode
          StudioChip(
            modifier = Modifier.weight(1f),
            selected = active,
            activeColor = Color(0xFF7C3AED),
            borderColor = Color(0xFFDDD6FE),
            onClick = { onCameraModeChange(mode) }
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(mode.icon, fontSize = 11.sp)
              Text(
                text = mode.shortLabel,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                color = if (active) Color.White else Color(0xFF334155)
              )
            }
          }
        }
      }
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = selectedCameraMode.description,
        fontSize = 9.sp,
        color = Color(0xFF5B21B6)
      )
    }

    // 3. Final 10-Second Hold Motion Style
    StudioSectionCard(
      bgColor = Color(0xFFFFFBEB),
      borderColor = Color(0xFFFDE68A),
      title = "🎬 শেষের ১০ সেকেন্ড মোশন",
      badge = "ফাইনাল রিভিল",
      titleColor = Color(0xFF78350F),
      badgeColor = Color(0xFFD97706)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        FinalHoldMotionStyle.values().forEach { style ->
          val active = finalHoldMotion == style
          StudioChip(
            modifier = Modifier.weight(1f),
            selected = active,
            activeColor = Color(0xFFD97706),
            borderColor = Color(0xFFFCD34D),
            onClick = { onFinalHoldMotionChange(style) }
          ) {
            Text(
              text = if (style == FinalHoldMotionStyle.CINEMATIC_ZOOM_IN) "🔍 ${style.label}" else "🖼️ ${style.label}",
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              color = if (active) Color.White else Color(0xFF78350F)
            )
          }
        }
      }
    }

    // 4. Smart Reels Polish (Speed Ramp, Light-Sweep, Cover Photo, Safe-Zone)
    StudioSectionCard(
      bgColor = Color(0xFFECFDF5),
      borderColor = Color(0xFFA7F3D0),
      title = "✨ রিলস স্মার্ট পলিশ",
      badge = "প্রো ইফেক্টস",
      titleColor = Color(0xFF064E3B),
      badgeColor = Color(0xFF059669)
    ) {
      SwitchRow(
        label = "স্পিড র‍্যাম্প (শুরু ও শেষে ধীর, মাঝে দ্রুত)",
        checked = enableSpeedRamp,
        trackColor = Color(0xFF059669),
        onCheckedChange = onSpeedRampChange
      )
      SwitchRow(
        label = "ফাইনাল লাইট-সুইপ রিভিল (আলোর ঝিলিক)",
        checked = enableLightSweepReveal,
        trackColor = Color(0xFF059669),
        onCheckedChange = onLightSweepChange
      )
      SwitchRow(
        label = "রিলস কভার ফটো অটো-সেভ (PNG)",
        checked = saveCoverThumbnail,
        trackColor = Color(0xFF059669),
        onCheckedChange = onSaveCoverChange
      )
      SwitchRow(
        label = "সেফ-জোন গাইড (শুধু প্রিভিউতে)",
        checked = showSafeZoneGuide,
        trackColor = Color(0xFF059669),
        onCheckedChange = onSafeZoneGuideChange
      )
    }
  }
}

@Composable
internal fun HooksAndCardsTab(
  hookConfig: ReelHookConfig,
  onHookChange: (ReelHookConfig) -> Unit,
  outroConfig: OutroCardConfig,
  onOutroChange: (OutroCardConfig) -> Unit,
  pipConfig: ReferencePipConfig,
  pipPreviewBitmap: ImageBitmap?,
  onPipChange: (ReferencePipConfig) -> Unit,
  onPickReferencePhoto: () -> Unit,
  onClearReferencePhoto: () -> Unit
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    // 1. Opening 1s Flash Hook & 2s Animated Title
    StudioSectionCard(
      bgColor = Color(0xFFFEF2F2),
      borderColor = Color(0xFFFECACA),
      title = "⚡ ওপেনিং হুক (প্রথম ১–২ সেকেন্ড)",
      badge = "রিটেনশন বুস্ট",
      titleColor = Color(0xFF7F1D1D),
      badgeColor = Color(0xFFDC2626)
    ) {
      SwitchRow(
        label = "শুরুতে ফাইনাল আর্টের ১ সে. ঝলক",
        checked = hookConfig.enableFinalFlashHook,
        trackColor = Color(0xFFDC2626),
        onCheckedChange = { onHookChange(hookConfig.copy(enableFinalFlashHook = it)) }
      )
      SwitchRow(
        label = "প্রথম ২ সেকেন্ডে টাইটেল/হুক লেখা",
        checked = hookConfig.enableTitleOverlay,
        trackColor = Color(0xFFDC2626),
        onCheckedChange = { onHookChange(hookConfig.copy(enableTitleOverlay = it)) }
      )
      if (hookConfig.enableTitleOverlay) {
        OutlinedTextField(
          value = hookConfig.titleText,
          onValueChange = { onHookChange(hookConfig.copy(titleText = it)) },
          placeholder = { Text("যেমন: দেখুন কীভাবে লিখলাম...", fontSize = 10.5.sp) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
          textStyle = TextStyle(fontSize = 11.5.sp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color(0xFFDC2626),
            unfocusedBorderColor = Color(0xFFFCA5A5)
          )
        )
        Spacer(modifier = Modifier.height(4.dp))
        FontChipRow(
          selected = hookConfig.titleFont,
          activeColor = Color(0xFFDC2626),
          onSelect = { onHookChange(hookConfig.copy(titleFont = it)) }
        )
      }
    }

    // 2. Reference Photo Picture-in-Picture
    StudioSectionCard(
      bgColor = Color(0xFFF0FDF4),
      borderColor = Color(0xFFBBF7D0),
      title = "🖼️ রেফারেন্স ছবির প্রিভিউ (PiP)",
      badge = if (pipConfig.enabled && pipPreviewBitmap != null) "সক্রিয়" else "ঐচ্ছিক",
      titleColor = Color(0xFF14532D),
      badgeColor = Color(0xFF16A34A)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        if (pipPreviewBitmap != null) {
          Image(
            bitmap = pipPreviewBitmap,
            contentDescription = "রেফারেন্স ছবি প্রিভিউ",
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .size(46.dp)
              .clip(RoundedCornerShape(6.dp))
              .border(1.dp, Color(0xFF86EFAC), RoundedCornerShape(6.dp))
          )
        }
        OutlinedButton(
          onClick = onPickReferencePhoto,
          modifier = Modifier.weight(1f).heightIn(min = 48.dp),
          shape = RoundedCornerShape(8.dp)
        ) {
          Icon(
            Icons.Default.AddPhotoAlternate,
            contentDescription = "রেফারেন্স ছবি বাছাই",
            modifier = Modifier.size(16.dp),
            tint = Color(0xFF15803D)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = if (pipPreviewBitmap != null) "ছবি বদলান" else "রেফারেন্স ছবি নিন",
            fontSize = 10.5.sp,
            color = Color(0xFF15803D)
          )
        }
        if (pipPreviewBitmap != null) {
          IconButton(onClick = onClearReferencePhoto) {
            Icon(Icons.Default.Close, contentDescription = "রেফারেন্স ছবি সরান", tint = Color(0xFFDC2626), modifier = Modifier.size(20.dp))
          }
        }
      }
      if (pipPreviewBitmap != null) {
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          PipCorner.values().forEach { corner ->
            val active = pipConfig.corner == corner
            StudioChip(
              modifier = Modifier.weight(1f),
              selected = active,
              activeColor = Color(0xFF16A34A),
              borderColor = Color(0xFFBBF7D0),
              onClick = { onPipChange(pipConfig.copy(corner = corner, enabled = true)) }
            ) {
              Text(
                text = corner.label,
                fontSize = 7.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                color = if (active) Color.White else Color(0xFF166534)
              )
            }
          }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          PipSize.values().forEach { sz ->
            val active = pipConfig.size == sz
            StudioChip(
              modifier = Modifier.weight(1f),
              selected = active,
              activeColor = Color(0xFF15803D),
              borderColor = Color(0xFFBBF7D0),
              onClick = { onPipChange(pipConfig.copy(size = sz, enabled = true)) }
            ) {
              Text(
                text = "আকার: ${sz.label}",
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (active) Color.White else Color(0xFF166534)
              )
            }
          }
        }
      }
    }

    // 3. Outro Signature & Follow Card
    StudioSectionCard(
      bgColor = Color(0xFFF8FAFC),
      borderColor = Color(0xFFCBD5E1),
      title = "✨ শেষে সিগনেচার ও ফলো কার্ড",
      badge = "১০ সে. হোল্ডে",
      titleColor = Color(0xFF0F172A),
      badgeColor = Color(0xFFEA580C)
    ) {
      SwitchRow(
        label = "ফলো করার আউটরো কার্ড দেখান",
        checked = outroConfig.enabled,
        trackColor = Color(0xFFEA580C),
        onCheckedChange = { onOutroChange(outroConfig.copy(enabled = it)) }
      )
      if (outroConfig.enabled) {
        OutlinedTextField(
          value = outroConfig.artistName,
          onValueChange = { onOutroChange(outroConfig.copy(artistName = it)) },
          label = { Text("আর্টিস্ট নাম / সিগনেচার", fontSize = 10.sp) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
          textStyle = TextStyle(fontSize = 11.5.sp)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          OutlinedTextField(
            value = outroConfig.socialHandle,
            onValueChange = { onOutroChange(outroConfig.copy(socialHandle = it)) },
            label = { Text("@handle", fontSize = 10.sp) },
            singleLine = true,
            modifier = Modifier.weight(1f),
            textStyle = TextStyle(fontSize = 11.sp)
          )
          OutlinedTextField(
            value = outroConfig.ctaText,
            onValueChange = { onOutroChange(outroConfig.copy(ctaText = it)) },
            label = { Text("বাটন লেখা", fontSize = 10.sp) },
            singleLine = true,
            modifier = Modifier.weight(0.9f),
            textStyle = TextStyle(fontSize = 11.sp)
          )
        }
        Spacer(modifier = Modifier.height(6.dp))
        FontChipRow(
          selected = outroConfig.signatureFont,
          activeColor = Color(0xFFEA580C),
          onSelect = { onOutroChange(outroConfig.copy(signatureFont = it)) }
        )
      }
    }
  }
}

@Composable
internal fun AudioMixTab(
  audioConfig: StudioAudioConfig,
  onAudioChange: (StudioAudioConfig) -> Unit,
  onPickMusic: () -> Unit,
  onClearMusic: () -> Unit
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    // 1. Tool-specific Smart ASMR
    StudioSectionCard(
      bgColor = Color(0xFFF0FDF4),
      borderColor = if (audioConfig.enableToolSpecificAsmr) Color(0xFF86EFAC) else Color(0xFFE2E8F0),
      title = "🎧 কলমভেদে স্মার্ট ASMR",
      badge = "অটো-সাউন্ড",
      titleColor = Color(0xFF14532D),
      badgeColor = Color(0xFF16A34A)
    ) {
      SwitchRow(
        label = "পেন্সিল, চারকোল ও কলম অনুযায়ী আলাদা শব্দ",
        checked = audioConfig.enableToolSpecificAsmr,
        trackColor = Color(0xFF16A34A),
        onCheckedChange = { onAudioChange(audioConfig.copy(enableToolSpecificAsmr = it)) }
      )
      if (audioConfig.enableToolSpecificAsmr) {
        Text(
          text = "ASMR ভলিউম: ${(audioConfig.asmrVolume * 100).toInt()}%",
          fontSize = 10.sp,
          fontWeight = FontWeight.Bold,
          color = Color(0xFF15803D)
        )
        Slider(
          value = audioConfig.asmrVolume,
          onValueChange = { onAudioChange(audioConfig.copy(asmrVolume = it)) },
          valueRange = 0.05f..1.0f,
          colors = SliderDefaults.colors(
            thumbColor = Color(0xFF16A34A),
            activeTrackColor = Color(0xFF16A34A)
          )
        )
        Text(
          text = "ঝলক ও শেষের ১০ সেকেন্ডে ASMR নরমভাবে বন্ধ থাকবে।",
          fontSize = 8.5.sp,
          color = Color(0xFF475569)
        )
      }
    }

    // 2. Custom Background Music Track & Mixer
    StudioSectionCard(
      bgColor = Color(0xFFEEF2FF),
      borderColor = if (!audioConfig.customMusicUriString.isNullOrBlank()) Color(0xFFA5B4FC) else Color(0xFFE2E8F0),
      title = "🎵 ব্যাকগ্রাউন্ড মিউজিক মিক্স",
      badge = if (!audioConfig.customMusicUriString.isNullOrBlank()) "যুক্ত" else "ঐচ্ছিক",
      titleColor = Color(0xFF312E81),
      badgeColor = Color(0xFF4F46E5)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        OutlinedButton(
          onClick = onPickMusic,
          modifier = Modifier.weight(1f).heightIn(min = 48.dp),
          shape = RoundedCornerShape(8.dp),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF4338CA))
        ) {
          Icon(
            Icons.Default.MusicNote,
            contentDescription = "মিউজিক বাছাই",
            modifier = Modifier.size(16.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = audioConfig.customMusicName?.takeIf { it.isNotBlank() } ?: "ফোন থেকে মিউজিক নিন",
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        if (!audioConfig.customMusicUriString.isNullOrBlank()) {
          IconButton(onClick = onClearMusic) {
            Icon(Icons.Default.Close, contentDescription = "মিউজিক সরান", tint = Color(0xFFDC2626), modifier = Modifier.size(20.dp))
          }
        }
      }

      if (!audioConfig.customMusicUriString.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "মিউজিক ভলিউম: ${(audioConfig.musicVolume * 100).toInt()}%",
          fontSize = 10.sp,
          fontWeight = FontWeight.Bold,
          color = Color(0xFF4338CA)
        )
        Slider(
          value = audioConfig.musicVolume,
          onValueChange = { onAudioChange(audioConfig.copy(musicVolume = it)) },
          valueRange = 0.05f..1.0f,
          colors = SliderDefaults.colors(
            thumbColor = Color(0xFF4F46E5),
            activeTrackColor = Color(0xFF4F46E5)
          )
        )
        SwitchRow(
          label = "শেষে ১.৫ সেকেন্ডে সফট ফেড-আউট",
          checked = audioConfig.enableMusicFadeOut,
          trackColor = Color(0xFF4F46E5),
          onCheckedChange = { onAudioChange(audioConfig.copy(enableMusicFadeOut = it)) }
        )
      }
    }
  }
}

@Composable
internal fun PenAndLookTab(
  selectedDeskStyle: StudioDeskStyle,
  onDeskStyleChange: (StudioDeskStyle) -> Unit,
  isStudioLightingEnabled: Boolean,
  onStudioLightingChange: (Boolean) -> Unit,
  isWetInkSheenEnabled: Boolean,
  onWetInkSheenChange: (Boolean) -> Unit,
  enableDynamicHandShadow: Boolean,
  onDynamicHandShadowChange: (Boolean) -> Unit,
  enablePaperParallax: Boolean,
  onPaperParallaxChange: (Boolean) -> Unit,
  enableAnimatedDeskProps: Boolean,
  onAnimatedDeskPropsChange: (Boolean) -> Unit,
  videoResolution: VideoResolution,
  onVideoResolutionChange: (VideoResolution) -> Unit,
  videoColorGrade: VideoColorGrade,
  onVideoColorGradeChange: (VideoColorGrade) -> Unit,
  isPenAnimationEnabled: Boolean,
  onPenEnabledChange: (Boolean) -> Unit,
  selectedPenStyle: PenStyle,
  onPenStyleChange: (PenStyle) -> Unit,
  autoMatchBrushTool: Boolean,
  onAutoMatchBrushToolChange: (Boolean) -> Unit,
  penScale: Float,
  onPenScaleChange: (Float) -> Unit,
  penAngle: Float,
  onPenAngleChange: (Float) -> Unit,
  watermarkConfig: WatermarkConfig,
  onWatermarkChange: (WatermarkConfig) -> Unit
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    // 0. Video Resolution & Color Grading Filter
    StudioSectionCard(
      bgColor = Color(0xFFF0F9FF),
      borderColor = Color(0xFFBAE6FD),
      title = "🎬 এক্সপোর্ট কোয়ালিটি ও কালার গ্রেডিং",
      badge = videoResolution.shortLabel,
      titleColor = Color(0xFF0C4A6E),
      badgeColor = Color(0xFF0284C7)
    ) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        VideoResolution.values().forEach { res ->
          val active = videoResolution == res
          StudioChip(
            modifier = Modifier.weight(1f),
            selected = active,
            activeColor = Color(0xFF0284C7),
            borderColor = Color(0xFF7DD3FC),
            onClick = { onVideoResolutionChange(res) }
          ) {
            Text(
              text = res.label,
              fontSize = 9.5.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              color = if (active) Color.White else Color(0xFF0C4A6E)
            )
          }
        }
      }
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = "কালার ফিল্টার (প্রিভিউ ও MP4 একই)",
        fontSize = 9.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color(0xFF334155)
      )
      LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        items(VideoColorGrade.values().toList()) { grade ->
          val active = videoColorGrade == grade
          StudioChip(
            selected = active,
            activeColor = Color(0xFF7C3AED),
            borderColor = Color(0xFFCBD5E1),
            horizontalPad = 10,
            onClick = { onVideoColorGradeChange(grade) }
          ) {
            Text(
              text = "${grade.icon} ${grade.label}",
              fontSize = 9.sp,
              fontWeight = FontWeight.Bold,
              color = if (active) Color.White else Color(0xFF1E293B)
            )
          }
        }
      }
    }

    // 1. Studio Desk & Lighting
    StudioSectionCard(
      bgColor = Color(0xFFFFFBEB),
      borderColor = Color(0xFFFDE68A),
      title = "🪑 স্টুডিও ডেস্ক ও রিয়ালিস্টিক লুক",
      badge = "ওভারহেড",
      titleColor = Color(0xFF78350F),
      badgeColor = Color(0xFFB45309)
    ) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        StudioDeskStyle.values().forEach { style ->
          val active = selectedDeskStyle == style
          StudioChip(
            modifier = Modifier.weight(1f),
            selected = active,
            activeColor = Color(0xFFB45309),
            borderColor = Color(0xFFFCD34D),
            onClick = { onDeskStyleChange(style) }
          ) {
            Text(
              text = "${style.icon} ${style.label}",
              fontSize = 8.5.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              color = if (active) Color.White else Color(0xFF78350F)
            )
          }
        }
      }
      Spacer(modifier = Modifier.height(6.dp))
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        StudioChip(
          modifier = Modifier.weight(1f),
          selected = isStudioLightingEnabled,
          activeColor = Color(0xFFD97706),
          borderColor = Color(0xFFE2E8F0),
          onClick = { onStudioLightingChange(!isStudioLightingEnabled) }
        ) {
          Text(
            text = if (isStudioLightingEnabled) "💡 লাইটিং চালু" else "💡 লাইটিং বন্ধ",
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = if (isStudioLightingEnabled) Color.White else Color(0xFF475569)
          )
        }
        StudioChip(
          modifier = Modifier.weight(1f),
          selected = isWetInkSheenEnabled,
          activeColor = Color(0xFFD97706),
          borderColor = Color(0xFFE2E8F0),
          onClick = { onWetInkSheenChange(!isWetInkSheenEnabled) }
        ) {
          Text(
            text = if (isWetInkSheenEnabled) "💧 কালি শিমার চালু" else "💧 শিমার বন্ধ",
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = if (isWetInkSheenEnabled) Color.White else Color(0xFF475569)
          )
        }
      }
      Spacer(modifier = Modifier.height(4.dp))
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        StudioChip(
          modifier = Modifier.weight(1f),
          selected = enableDynamicHandShadow,
          activeColor = Color(0xFF7C3AED),
          borderColor = Color(0xFFE2E8F0),
          onClick = { onDynamicHandShadowChange(!enableDynamicHandShadow) }
        ) {
          Text(
            text = if (enableDynamicHandShadow) "🌑 হাতের ছায়া চালু" else "🌑 ছায়া বন্ধ",
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = if (enableDynamicHandShadow) Color.White else Color(0xFF475569)
          )
        }
        StudioChip(
          modifier = Modifier.weight(1f),
          selected = enablePaperParallax,
          activeColor = Color(0xFF0284C7),
          borderColor = Color(0xFFE2E8F0),
          onClick = { onPaperParallaxChange(!enablePaperParallax) }
        ) {
          Text(
            text = if (enablePaperParallax) "📄 প্যারালাক্স চালু" else "📄 প্যারালাক্স বন্ধ",
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = if (enablePaperParallax) Color.White else Color(0xFF475569)
          )
        }
      }
      Spacer(modifier = Modifier.height(4.dp))
      SwitchRow(
        label = "🎨 বদলের সময় ব্রাশ ট্রে ও কালার প্যালেট (অটো-জুম)",
        checked = enableAnimatedDeskProps,
        trackColor = Color(0xFF0284C7),
        onCheckedChange = onAnimatedDeskPropsChange
      )
    }

    // 2. Pen / Hand Style
    StudioSectionCard(
      bgColor = Color(0xFFF8FAFC),
      borderColor = if (isPenAnimationEnabled) Color(0xFF93C5FD) else Color(0xFFE2E8F0),
      title = "🎨 কলম ও হাতের স্টাইল",
      badge = "১২ স্টাইল",
      titleColor = Color(0xFF1E293B),
      badgeColor = Color(0xFF0284C7)
    ) {
      SwitchRow(
        label = "অ্যানিমেটেড কলম/হাত দেখান",
        checked = isPenAnimationEnabled,
        trackColor = Color(0xFF0284C7),
        onCheckedChange = onPenEnabledChange
      )
      if (isPenAnimationEnabled) {
        SwitchRow(
          label = "অটো-ম্যাচ (স্ট্রোকের ব্রাশ অনুযায়ী পরিবর্তন)",
          checked = autoMatchBrushTool,
          trackColor = Color(0xFF7C3AED),
          onCheckedChange = onAutoMatchBrushToolChange
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          items(PenStyle.values().toList()) { style ->
            val active = selectedPenStyle == style
            StudioChip(
              selected = active,
              activeColor = Color(0xFF0284C7),
              borderColor = Color(0xFFCBD5E1),
              horizontalPad = 10,
              onClick = { onPenStyleChange(style) }
            ) {
              Text(
                text = "${style.icon} ${style.title}",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = if (active) Color.White else Color(0xFF1E293B)
              )
            }
          }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text("সাইজ: ${(penScale * 100).toInt()}%", fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF334155))
        Slider(
          value = penScale,
          onValueChange = onPenScaleChange,
          valueRange = 0.5f..2.2f,
          colors = SliderDefaults.colors(thumbColor = Color(0xFF0284C7), activeTrackColor = Color(0xFF0284C7))
        )
        Text("কোণ: ${penAngle.toInt()}°", fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF334155))
        Slider(
          value = penAngle,
          onValueChange = onPenAngleChange,
          valueRange = 0f..360f,
          colors = SliderDefaults.colors(thumbColor = Color(0xFF7C3AED), activeTrackColor = Color(0xFF7C3AED))
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          listOf("ডান ৩১৮°" to 318f, "বাম ২২২°" to 222f, "খাড়া ২৭০°" to 270f).forEach { (label, valDeg) ->
            val active = abs(penAngle - valDeg) < 6f
            StudioChip(
              modifier = Modifier.weight(1f),
              selected = active,
              activeColor = Color(0xFF7C3AED),
              borderColor = Color(0xFFE2E8F0),
              onClick = { onPenAngleChange(valDeg) }
            ) {
              Text(label, fontSize = 8.5.sp, color = if (active) Color.White else Color(0xFF334155))
            }
          }
        }
      }
    }

    // 3. Pinned Watermark Stamp
    StudioSectionCard(
      bgColor = Color(0xFFF8FAFC),
      borderColor = if (watermarkConfig.enabled) Color(0xFFFBBF24) else Color(0xFFE2E8F0),
      title = "✍️ কর্নার ওয়াটারমার্ক স্ট্যাম্প",
      badge = "পুরো ভিডিওতে",
      titleColor = Color(0xFF1E293B),
      badgeColor = Color(0xFFD97706)
    ) {
      SwitchRow(
        label = "ওয়াটারমার্ক ব্যাজ চালু রাখুন",
        checked = watermarkConfig.enabled,
        trackColor = Color(0xFFD97706),
        onCheckedChange = { onWatermarkChange(watermarkConfig.copy(enabled = it)) }
      )
      if (watermarkConfig.enabled) {
        OutlinedTextField(
          value = watermarkConfig.text,
          onValueChange = { onWatermarkChange(watermarkConfig.copy(text = it)) },
          placeholder = { Text("Art by Mahfuj", fontSize = 10.5.sp) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
          textStyle = TextStyle(fontSize = 11.sp)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          listOf(
            WatermarkPosition.BOTTOM_RIGHT to "নিচে ডানে",
            WatermarkPosition.BOTTOM_LEFT to "নিচে বামে",
            WatermarkPosition.TOP_RIGHT to "উপরে ডানে",
            WatermarkPosition.TOP_LEFT to "উপরে বামে"
          ).forEach { (pos, label) ->
            val active = watermarkConfig.position == pos
            StudioChip(
              modifier = Modifier.weight(1f),
              selected = active,
              activeColor = Color(0xFFD97706),
              borderColor = Color(0xFFCBD5E1),
              onClick = { onWatermarkChange(watermarkConfig.copy(position = pos)) }
            ) {
              Text(label, fontSize = 7.5.sp, maxLines = 1, color = if (active) Color.White else Color(0xFF1E293B))
            }
          }
        }
      }
    }
  }
}

@Composable
private fun StudioSectionCard(
  bgColor: Color,
  borderColor: Color,
  title: String,
  badge: String,
  titleColor: Color,
  badgeColor: Color,
  content: @Composable () -> Unit
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .background(bgColor)
      .border(1.dp, borderColor, RoundedCornerShape(10.dp))
      .padding(horizontal = 10.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(title, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = titleColor)
      Text(badge, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = badgeColor)
    }
    content()
  }
}

@Composable
private fun StudioChip(
  selected: Boolean,
  activeColor: Color,
  borderColor: Color,
  modifier: Modifier = Modifier,
  horizontalPad: Int = 4,
  onClick: () -> Unit,
  content: @Composable () -> Unit
) {
  Box(
    modifier = modifier
      .heightIn(min = 48.dp)
      .clip(RoundedCornerShape(8.dp))
      .background(if (selected) activeColor else Color.White)
      .border(1.dp, if (selected) activeColor else borderColor, RoundedCornerShape(8.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = horizontalPad.dp, vertical = 6.dp),
    contentAlignment = Alignment.Center
  ) {
    content()
  }
}

@Composable
private fun SwitchRow(
  label: String,
  checked: Boolean,
  trackColor: Color,
  onCheckedChange: (Boolean) -> Unit
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Text(label, fontSize = 10.sp, color = Color(0xFF1E293B), modifier = Modifier.weight(1f))
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors = SwitchDefaults.colors(
        checkedThumbColor = Color.White,
        checkedTrackColor = trackColor
      )
    )
  }
}

@Composable
private fun FontChipRow(
  selected: OverlayFontStyle,
  activeColor: Color,
  onSelect: (OverlayFontStyle) -> Unit
) {
  LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    items(OverlayFontStyle.values().toList()) { fontStyle ->
      val active = selected == fontStyle
      StudioChip(
        selected = active,
        activeColor = activeColor,
        borderColor = Color(0xFFCBD5E1),
        horizontalPad = 10,
        onClick = { onSelect(fontStyle) }
      ) {
        Text(
          text = fontStyle.label,
          fontSize = 10.sp,
          fontFamily = ReelsOverlayRenderer.getComposeFontFamily(fontStyle),
          color = if (active) Color.White else Color(0xFF1E293B)
        )
      }
    }
  }
}
