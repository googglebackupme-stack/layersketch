package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ExportCameraMode
import com.example.model.ExportSpeed
import com.example.model.FinalHoldMotionStyle
import com.example.model.HookStyle
import com.example.model.OutroCardConfig
import com.example.model.OverlayFontStyle
import com.example.model.PenStyle
import com.example.model.PipCorner
import com.example.model.PipSize
import com.example.model.PostTextPackState
import com.example.model.ReelHookConfig
import com.example.model.ReelsExportPreset
import com.example.model.ReferencePipConfig
import com.example.model.ThumbnailTextConfig
import com.example.model.StudioAudioConfig
import com.example.model.StudioDeskStyle
import com.example.model.TargetDurationPreset
import com.example.model.VideoColorGrade
import com.example.model.VideoResolution
import com.example.model.WatermarkConfig
import com.example.model.WatermarkPosition
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri
import kotlin.math.roundToInt

/**
 * Tab 1 — "হুক" (Concept B dark styling)
 * Wires real existing hook toggles ("শেষ ছবির ঝলক", "প্রশ্ন"/title overlay)
 * and honestly marks unimplemented modes ("আগে-পরে", "লুপ এন্ডিং") as "শীঘ্রই আসছে".
 */
@Composable
fun CreatorHookTab(
  hookConfig: ReelHookConfig,
  onHookChange: (ReelHookConfig) -> Unit
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Box(
          modifier = Modifier
            .width(3.dp)
            .height(18.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(AkibukiColors.DarkAmber)
        )
        Text(
          text = "হুক নির্বাচন করুন",
          fontFamily = HindSiliguri,
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.DarkText
        )
      }
      Text(
        text = "দর্শক ধরে রাখুন",
        fontFamily = HindSiliguri,
        fontSize = 12.sp,
        color = AkibukiColors.DarkAmber
      )
    }

    // 3 Hook Cards Row ("শেষ ছবির ঝলক" / "প্রশ্ন" / "আগে-পরে") — all 3 fully enabled
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      HookOptionCard(
        icon = Icons.Default.Visibility,
        title = "শেষ ছবির\nঝলক",
        subtitle = "শুরুতে চমক দেখান",
        isSelected = hookConfig.enableFinalFlashHook && hookConfig.hookStyle == HookStyle.FINAL_FLASH,
        isEnabled = true,
        badgeText = null,
        onClick = {
          val togglingOff = hookConfig.enableFinalFlashHook && hookConfig.hookStyle == HookStyle.FINAL_FLASH
          onHookChange(
            hookConfig.copy(
              enableFinalFlashHook = !togglingOff,
              hookStyle = HookStyle.FINAL_FLASH
            )
          )
        },
        modifier = Modifier.weight(1f).testTag("creator_hook_flash")
      )
      HookOptionCard(
        icon = Icons.Default.HelpOutline,
        title = "প্রশ্ন",
        subtitle = "দর্শককে ভাবান",
        isSelected = hookConfig.enableFinalFlashHook && hookConfig.hookStyle == HookStyle.QUESTION,
        isEnabled = true,
        badgeText = null,
        onClick = {
          val togglingOff = hookConfig.enableFinalFlashHook && hookConfig.hookStyle == HookStyle.QUESTION
          onHookChange(
            hookConfig.copy(
              enableFinalFlashHook = !togglingOff,
              hookStyle = HookStyle.QUESTION
            )
          )
        },
        modifier = Modifier.weight(1f).testTag("creator_hook_question")
      )
      HookOptionCard(
        icon = Icons.Default.Compare,
        title = "আগে-পরে",
        subtitle = "পার্থক্য দেখান",
        isSelected = hookConfig.enableFinalFlashHook && hookConfig.hookStyle == HookStyle.BEFORE_AFTER,
        isEnabled = true,
        badgeText = null,
        onClick = {
          val togglingOff = hookConfig.enableFinalFlashHook && hookConfig.hookStyle == HookStyle.BEFORE_AFTER
          onHookChange(
            hookConfig.copy(
              enableFinalFlashHook = !togglingOff,
              hookStyle = HookStyle.BEFORE_AFTER
            )
          )
        },
        modifier = Modifier.weight(1f).testTag("creator_hook_before_after")
      )
    }

    // Editable Bangla Question text when QUESTION hook is active
    AnimatedVisibility(visible = hookConfig.enableFinalFlashHook && hookConfig.hookStyle == HookStyle.QUESTION) {
      DarkCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "হুকের প্রশ্ন লিখুন",
            fontFamily = HindSiliguri,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = AkibukiColors.DarkText
          )
          DarkTextField(
            value = hookConfig.questionText,
            onValueChange = { onHookChange(hookConfig.copy(questionText = it)) },
            placeholder = "যেমন: শেষে কী হবে, দেখুন!"
          )
        }
      }
    }

    // Seamless Loop Ending toggle (enabled for real)
    DarkCard {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(AkibukiColors.DarkAmberContainer),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Default.Loop,
            contentDescription = null,
            tint = AkibukiColors.DarkAmber,
            modifier = Modifier.size(22.dp)
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "লুপ এন্ডিং",
            fontFamily = HindSiliguri,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.DarkText
          )
          Text(
            text = "শেষ ফ্রেম আবার শুরুতে মিলবে",
            fontFamily = HindSiliguri,
            fontSize = 12.sp,
            color = AkibukiColors.DarkSecondary
          )
        }
        Switch(
          checked = hookConfig.enableLoopEnding,
          onCheckedChange = { onHookChange(hookConfig.copy(enableLoopEnding = it)) },
          colors = SwitchDefaults.colors(
            checkedThumbColor = AkibukiColors.DarkBackground,
            checkedTrackColor = AkibukiColors.DarkAmber,
            uncheckedThumbColor = AkibukiColors.DarkSecondary,
            uncheckedTrackColor = AkibukiColors.DarkSurfaceElevated
          ),
          modifier = Modifier.testTag("creator_loop_ending_switch")
        )
      }
    }
  }
}

@Composable
private fun HookOptionCard(
  icon: ImageVector,
  title: String,
  subtitle: String,
  isSelected: Boolean,
  isEnabled: Boolean,
  badgeText: String?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val bg = when {
    isSelected -> AkibukiColors.DarkAmberContainer
    else -> AkibukiColors.DarkSurface
  }
  val borderColor = when {
    isSelected -> AkibukiColors.DarkAmber
    else -> AkibukiColors.DarkBorder
  }
  val tint = when {
    !isEnabled -> AkibukiColors.DarkSecondary.copy(alpha = 0.65f)
    isSelected -> AkibukiColors.DarkAmber
    else -> AkibukiColors.DarkText
  }

  Surface(
    onClick = onClick,
    enabled = isEnabled,
    shape = AkibukiRadii.Card,
    color = bg,
    border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
    modifier = modifier
  ) {
    Box(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
      if (isSelected) {
        Box(
          modifier = Modifier
            .align(Alignment.TopEnd)
            .size(20.dp)
            .clip(CircleShape)
            .background(AkibukiColors.DarkAmber),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Default.Check,
            contentDescription = "নির্বাচিত",
            tint = AkibukiColors.DarkBackground,
            modifier = Modifier.size(13.dp)
          )
        }
      }
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = tint,
          modifier = Modifier.size(26.dp)
        )
        Text(
          text = title,
          fontFamily = HindSiliguri,
          fontSize = 13.sp,
          fontWeight = FontWeight.Bold,
          color = if (isEnabled) AkibukiColors.DarkText else AkibukiColors.DarkSecondary,
          textAlign = TextAlign.Center,
          lineHeight = 16.sp
        )
        Text(
          text = subtitle,
          fontFamily = HindSiliguri,
          fontSize = 11.sp,
          color = AkibukiColors.DarkSecondary,
          textAlign = TextAlign.Center,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )
        if (badgeText != null) {
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(AkibukiColors.DarkSurfaceElevated)
              .padding(horizontal = 6.dp, vertical = 2.dp)
          ) {
            Text(
              text = badgeText,
              fontFamily = HindSiliguri,
              fontSize = 11.sp,
              color = AkibukiColors.DarkAmber,
              maxLines = 1
            )
          }
        }
      }
    }
  }
}

/**
 * Tab 2 — "পোস্টের লেখা" (honestly groups existing title overlay, outro card & watermark fields)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreatorPostTextTab(
  hookConfig: ReelHookConfig,
  onHookChange: (ReelHookConfig) -> Unit,
  outroConfig: OutroCardConfig,
  onOutroChange: (OutroCardConfig) -> Unit,
  watermarkConfig: WatermarkConfig,
  onWatermarkChange: (WatermarkConfig) -> Unit,
  postTextPack: PostTextPackState,
  onPostTextPackChange: (PostTextPackState) -> Unit,
  thumbnailTextConfig: ThumbnailTextConfig,
  onThumbnailTextConfigChange: (ThumbnailTextConfig) -> Unit,
  isSavingCover: Boolean,
  onSaveCustomCover: () -> Unit
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    // 1. Opening Title / Hook Text Card
    DarkCard {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        DarkSwitchRow(
          title = "ভিডিওর শুরুর লেখা",
          subtitle = "প্রথম ২ সেকেন্ডে পর্দায় ভাসবে",
          checked = hookConfig.enableTitleOverlay,
          onCheckedChange = { onHookChange(hookConfig.copy(enableTitleOverlay = it)) }
        )
        DarkTextField(
          value = hookConfig.titleText,
          onValueChange = { onHookChange(hookConfig.copy(titleText = it)) },
          placeholder = "শিরোনাম বা প্রশ্ন লিখুন"
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          OverlayFontStyle.values().forEach { font ->
            DarkChoiceChip(
              label = font.label,
              selected = hookConfig.titleFont == font,
              onClick = { onHookChange(hookConfig.copy(titleFont = font)) }
            )
          }
        }
      }
    }

    // 2. Outro Card (Artist Name / Handle / CTA)
    DarkCard {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        DarkSwitchRow(
          title = "শেষের শিল্পী কার্ড",
          subtitle = "ভিডিওর শেষে আপনার নাম ও ফলো আহ্বান",
          checked = outroConfig.enabled,
          onCheckedChange = { onOutroChange(outroConfig.copy(enabled = it)) }
        )
        DarkTextField(
          value = outroConfig.artistName,
          onValueChange = { onOutroChange(outroConfig.copy(artistName = it)) },
          placeholder = "শিল্পীর নাম"
        )
        DarkTextField(
          value = outroConfig.socialHandle,
          onValueChange = { onOutroChange(outroConfig.copy(socialHandle = it)) },
          placeholder = "@ইউজারনেম"
        )
        DarkTextField(
          value = outroConfig.ctaText,
          onValueChange = { onOutroChange(outroConfig.copy(ctaText = it)) },
          placeholder = "যেমন: ফলো করুন"
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          OverlayFontStyle.values().forEach { font ->
            DarkChoiceChip(
              label = font.label,
              selected = outroConfig.signatureFont == font,
              onClick = { onOutroChange(outroConfig.copy(signatureFont = font)) }
            )
          }
        }
      }
    }

    // 3. Watermark Text & Corner
    DarkCard {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        DarkSwitchRow(
          title = "ওয়াটারমার্ক লেখা",
          subtitle = "পুরো ভিডিওতে আপনার চিহ্ন থাকবে",
          checked = watermarkConfig.enabled,
          onCheckedChange = { onWatermarkChange(watermarkConfig.copy(enabled = it)) }
        )
        DarkTextField(
          value = watermarkConfig.text,
          onValueChange = { onWatermarkChange(watermarkConfig.copy(text = it)) },
          placeholder = "আপনার নাম বা পেজের নাম"
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          WatermarkPosition.values().forEach { pos ->
            DarkChoiceChip(
              label = when (pos) {
                WatermarkPosition.TOP_LEFT -> "উপরে বামে"
                WatermarkPosition.TOP_RIGHT -> "উপরে ডানে"
                WatermarkPosition.BOTTOM_LEFT -> "নিচে বামে"
                WatermarkPosition.BOTTOM_RIGHT -> "নিচে ডানে"
              },
              selected = watermarkConfig.position == pos,
              onClick = { onWatermarkChange(watermarkConfig.copy(position = pos)) }
            )
          }
        }
      }
    }

    // 4. Offline Post-Text Pack Generator (Update 2)
    PostTextGeneratorCard(
      state = postTextPack,
      onStateChange = onPostTextPackChange,
      onApplyThumbnailText = { text ->
        if (text.isNotBlank()) {
          onThumbnailTextConfigChange(
            thumbnailTextConfig.copy(enabled = true, text = text)
          )
        }
      }
    )

    // 5. Cover Thumbnail Text Overlay Card (Update 2)
    ThumbnailOverlayCard(
      config = thumbnailTextConfig,
      onConfigChange = onThumbnailTextConfigChange,
      isSavingCover = isSavingCover,
      onSaveCoverClick = onSaveCustomCover
    )
  }
}

/**
 * Tab 3 — "এক্সপোর্ট" (Primary controls visible, advanced studio settings tucked in collapsed accordion)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreatorExportTab(
  durationPreset: TargetDurationPreset,
  onPresetChange: (TargetDurationPreset) -> Unit,
  selectedReelsPreset: ReelsExportPreset?,
  onReelsPresetChange: (ReelsExportPreset) -> Unit,
  selectedSpeed: ExportSpeed,
  onSpeedChange: (ExportSpeed) -> Unit,
  selectedCameraMode: ExportCameraMode,
  onCameraModeChange: (ExportCameraMode) -> Unit,
  videoResolution: VideoResolution,
  onVideoResolutionChange: (VideoResolution) -> Unit,
  audioConfig: StudioAudioConfig,
  onAudioChange: (StudioAudioConfig) -> Unit,
  onPickMusic: () -> Unit,
  onClearMusic: () -> Unit,
  watermarkConfig: WatermarkConfig,
  onWatermarkChange: (WatermarkConfig) -> Unit,
  saveCoverThumbnail: Boolean,
  onSaveCoverChange: (Boolean) -> Unit,
  // Advanced Accordion Options
  finalHoldMotion: FinalHoldMotionStyle,
  onFinalHoldMotionChange: (FinalHoldMotionStyle) -> Unit,
  enableSpeedRamp: Boolean,
  onSpeedRampChange: (Boolean) -> Unit,
  enableLightSweepReveal: Boolean,
  onLightSweepChange: (Boolean) -> Unit,
  selectedDeskStyle: StudioDeskStyle,
  onDeskStyleChange: (StudioDeskStyle) -> Unit,
  videoColorGrade: VideoColorGrade,
  onVideoColorGradeChange: (VideoColorGrade) -> Unit,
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
  pipConfig: ReferencePipConfig,
  pipPreviewBitmap: ImageBitmap?,
  onPipChange: (ReferencePipConfig) -> Unit,
  onPickReferencePhoto: () -> Unit,
  onClearReferencePhoto: () -> Unit,
  // Export state
  isExporting: Boolean,
  exportProgress: Float,
  isSavedSuccess: Boolean,
  hasExportedUri: Boolean,
  onStartExport: () -> Unit,
  onShareClick: () -> Unit
) {
  var showAdvanced by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    // 1. Duration & Quick Presets
    DarkCard {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "ভিডিওর দৈর্ঘ্য",
          fontFamily = HindSiliguri,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.DarkText
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          TargetDurationPreset.values().forEach { preset ->
            DarkChoiceChip(
              label = preset.shortLabel,
              selected = durationPreset == preset,
              onClick = { onPresetChange(preset) }
            )
          }
        }
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          ReelsExportPreset.values().forEach { rp ->
            DarkChoiceChip(
              label = rp.label,
              selected = selectedReelsPreset == rp,
              onClick = { onReelsPresetChange(rp) },
              useAmber = true
            )
          }
        }
      }
    }

    // 2. Speed, Camera & Resolution
    DarkCard {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "গতি ও রেজোলিউশন",
          fontFamily = HindSiliguri,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.DarkText
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          ExportSpeed.values().forEach { spd ->
            DarkChoiceChip(
              label = spd.label,
              selected = selectedSpeed == spd,
              onClick = { onSpeedChange(spd) }
            )
          }
        }
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          VideoResolution.values().forEach { res ->
            DarkChoiceChip(
              label = res.label,
              selected = videoResolution == res,
              onClick = { onVideoResolutionChange(res) }
            )
          }
        }
        Text(
          text = "ক্যামেরা মোড",
          fontFamily = HindSiliguri,
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
          color = AkibukiColors.DarkSecondary
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          ExportCameraMode.values().forEach { mode ->
            DarkChoiceChip(
              label = mode.title,
              selected = selectedCameraMode == mode,
              onClick = { onCameraModeChange(mode) }
            )
          }
        }
      }
    }

    // 3. ASMR & Music Audio Card
    DarkCard {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        DarkSwitchRow(
          title = "ASMR শব্দ",
          subtitle = "কাগজে কলম ও ব্রাশ চলার শব্দ",
          checked = audioConfig.enableToolSpecificAsmr,
          onCheckedChange = { onAudioChange(audioConfig.copy(enableToolSpecificAsmr = it)) }
        )
        if (audioConfig.enableToolSpecificAsmr) {
          DarkSliderRow(
            label = "ASMR ভলিউম",
            value = audioConfig.asmrVolume,
            range = 0f..1f,
            valueText = "${toBanglaDigits((audioConfig.asmrVolume * 100).roundToInt())}%",
            onValueChange = { onAudioChange(audioConfig.copy(asmrVolume = it)) }
          )
        }
        HorizontalDivider(color = AkibukiColors.DarkBorder)
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Default.MusicNote,
            contentDescription = null,
            tint = AkibukiColors.DarkAmber,
            modifier = Modifier.size(20.dp)
          )
          Text(
            text = audioConfig.customMusicName ?: "কোনো গান যোগ করা হয়নি",
            fontFamily = HindSiliguri,
            fontSize = 12.sp,
            color = AkibukiColors.DarkText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
          )
          if (audioConfig.customMusicUriString != null) {
            IconButton(onClick = onClearMusic) {
              Icon(Icons.Default.Close, contentDescription = "গান মুছুন", tint = AkibukiColors.RecordRed)
            }
          }
          OutlinedButton(
            onClick = onPickMusic,
            shape = AkibukiRadii.Button,
            border = BorderStroke(1.dp, AkibukiColors.DarkPrimary)
          ) {
            Text(
              text = "গান বেছে নিন",
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.DarkPrimary
            )
          }
        }
        if (audioConfig.customMusicUriString != null) {
          DarkSliderRow(
            label = "গানের ভলিউম",
            value = audioConfig.musicVolume,
            range = 0f..1f,
            valueText = "${toBanglaDigits((audioConfig.musicVolume * 100).roundToInt())}%",
            onValueChange = { onAudioChange(audioConfig.copy(musicVolume = it)) }
          )
        }
      }
    }

    // 4. Watermark + Cover Thumbnail quick toggles
    DarkCard {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DarkSwitchRow(
          title = "ওয়াটারমার্ক দেখান",
          subtitle = "ভিডিওর কোণায় আপনার চিহ্ন",
          checked = watermarkConfig.enabled,
          onCheckedChange = { onWatermarkChange(watermarkConfig.copy(enabled = it)) }
        )
        HorizontalDivider(color = AkibukiColors.DarkBorder)
        DarkSwitchRow(
          title = "কভার ছবি সংরক্ষণ",
          subtitle = "ভিডিওর সাথে একটি থাম্বনেইল ছবিও জমা হবে",
          checked = saveCoverThumbnail,
          onCheckedChange = onSaveCoverChange
        )
      }
    }

    // 5. Collapsed "আরও সেটিংস" Accordion
    DarkCard {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable { showAdvanced = !showAdvanced }
            .padding(vertical = 4.dp)
            .testTag("creator_advanced_toggle"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text(
            text = "আরও সেটিংস",
            fontFamily = HindSiliguri,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.DarkText
          )
          Icon(
            imageVector = if (showAdvanced) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = if (showAdvanced) "লুকান" else "দেখান",
            tint = AkibukiColors.DarkAmber
          )
        }

        AnimatedVisibility(visible = showAdvanced) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            HorizontalDivider(color = AkibukiColors.DarkBorder)
            // Desk style
            Text("ডেস্ক স্টাইল", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.DarkSecondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              StudioDeskStyle.values().forEach { style ->
                DarkChoiceChip(
                  label = style.label,
                  selected = selectedDeskStyle == style,
                  onClick = { onDeskStyleChange(style) }
                )
              }
            }

            // Color Grade
            Text("রঙের আবহ", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.DarkSecondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              VideoColorGrade.values().forEach { grade ->
                DarkChoiceChip(
                  label = grade.label,
                  selected = videoColorGrade == grade,
                  onClick = { onVideoColorGradeChange(grade) }
                )
              }
            }

            // Final hold motion
            Text("শেষ দৃশ্যের নড়াচড়া", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.DarkSecondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              FinalHoldMotionStyle.values().forEach { motion ->
                DarkChoiceChip(
                  label = motion.label,
                  selected = finalHoldMotion == motion,
                  onClick = { onFinalHoldMotionChange(motion) }
                )
              }
            }

            // Realism Toggles
            DarkSwitchRow("স্পিড র‍্যাম্প", "মাঝে দ্রুত ও শুরু-শেষে ধীর গতি", enableSpeedRamp, onSpeedRampChange)
            DarkSwitchRow("আলোর ঝলক", "শেষের ছবিতে নরম আলোর রেখা", enableLightSweepReveal, onLightSweepChange)
            DarkSwitchRow("স্টুডিও আলো", "ডেস্ক ও কাগজে উষ্ণ আলো-ছায়া", isStudioLightingEnabled, onStudioLightingChange)
            DarkSwitchRow("ভেজা কালির চকচকানি", "নতুন টানে আলোর প্রতিফলন", isWetInkSheenEnabled, onWetInkSheenChange)
            DarkSwitchRow("হাতের গতিশীল ছায়া", "কলমের সাথে নড়া ছায়া", enableDynamicHandShadow, onDynamicHandShadowChange)
            DarkSwitchRow("কাগজের প্যারালাক্স", "ক্যামেরার সাথে গভীরতা", enablePaperParallax, onPaperParallaxChange)
            DarkSwitchRow("ডেস্কের সরঞ্জাম", "রঙের প্যালেট ও পানির পাত্র", enableAnimatedDeskProps, onAnimatedDeskPropsChange)

            // Pen / Stylus Settings
            HorizontalDivider(color = AkibukiColors.DarkBorder)
            DarkSwitchRow("কলম অ্যানিমেশন", "ভিডিওতে কলম/ব্রাশ আঁকতে দেখা যাবে", isPenAnimationEnabled, onPenEnabledChange)
            if (isPenAnimationEnabled) {
              DarkSwitchRow("ব্রাশ অনুযায়ী স্বয়ংক্রিয় কলম", "আঁকার সরঞ্জামের সাথে মিল রাখুন", autoMatchBrushTool, onAutoMatchBrushToolChange)
              FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PenStyle.values().forEach { pen ->
                  DarkChoiceChip(
                    label = pen.title,
                    selected = selectedPenStyle == pen,
                    onClick = { onPenStyleChange(pen) }
                  )
                }
              }
              DarkSliderRow("কলমের আকার", penScale, 0.6f..1.6f, "${toBanglaDigits((penScale * 100).roundToInt())}%", onPenScaleChange)
              DarkSliderRow("কলমের কোণ", penAngle, 260f..360f, "${toBanglaDigits(penAngle.roundToInt())}°", onPenAngleChange)
            }

            // Reference Photo PiP
            HorizontalDivider(color = AkibukiColors.DarkBorder)
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              if (pipPreviewBitmap != null) {
                Image(
                  bitmap = pipPreviewBitmap,
                  contentDescription = "PiP ছবি",
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp))
                )
              }
              Column(modifier = Modifier.weight(1f)) {
                Text("রেফারেন্স ছবি (PiP)", fontFamily = HindSiliguri, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = AkibukiColors.DarkText)
                Text("পাশে মূল ছবি দেখান", fontFamily = HindSiliguri, fontSize = 11.sp, color = AkibukiColors.DarkSecondary)
              }
              if (pipConfig.imageUriString != null) {
                IconButton(onClick = onClearReferencePhoto) {
                  Icon(Icons.Default.Close, contentDescription = "ছবি মুছুন", tint = AkibukiColors.RecordRed)
                }
              }
              OutlinedButton(
                onClick = onPickReferencePhoto,
                shape = AkibukiRadii.Button,
                border = BorderStroke(1.dp, AkibukiColors.DarkAmber)
              ) {
                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = AkibukiColors.DarkAmber, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("ছবি", fontFamily = HindSiliguri, fontSize = 12.sp, color = AkibukiColors.DarkAmber)
              }
            }
            if (pipConfig.enabled && pipConfig.imageUriString != null) {
              FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PipCorner.values().forEach { corner ->
                  DarkChoiceChip(
                    label = when (corner) {
                      PipCorner.TOP_LEFT -> "উপরে বামে"
                      PipCorner.TOP_RIGHT -> "উপরে ডানে"
                      PipCorner.BOTTOM_LEFT -> "নিচে বামে"
                      PipCorner.BOTTOM_RIGHT -> "নিচে ডানে"
                    },
                    selected = pipConfig.corner == corner,
                    onClick = { onPipChange(pipConfig.copy(corner = corner)) }
                  )
                }
              }
              FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PipSize.values().forEach { sz ->
                  DarkChoiceChip(
                    label = sz.label,
                    selected = pipConfig.size == sz,
                    onClick = { onPipChange(pipConfig.copy(size = sz)) }
                  )
                }
              }
            }
          }
        }
      }
    }

    // 6. Primary Export Button ("ভিডিও তৈরি করুন")
    Button(
      onClick = onStartExport,
      enabled = !isExporting,
      shape = AkibukiRadii.Button,
      colors = ButtonDefaults.buttonColors(
        containerColor = AkibukiColors.DarkPrimary,
        disabledContainerColor = AkibukiColors.DarkPrimaryContainer
      ),
      modifier = Modifier
        .fillMaxWidth()
        .height(54.dp)
        .testTag("creator_export_btn")
    ) {
      if (isExporting) {
        CircularProgressIndicator(
          color = AkibukiColors.DarkAmber,
          strokeWidth = 2.dp,
          modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
          text = "ভিডিও তৈরি হচ্ছে ${toBanglaDigits((exportProgress * 100).roundToInt())}%",
          fontFamily = HindSiliguri,
          fontSize = 15.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.DarkText
        )
      } else {
        Icon(
          imageVector = Icons.Default.Download,
          contentDescription = null,
          tint = AkibukiColors.DarkBackground,
          modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text = if (isSavedSuccess) "আবার MP4 তৈরি করুন" else "ভিডিও তৈরি করুন",
          fontFamily = HindSiliguri,
          fontSize = 16.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.DarkBackground
        )
      }
    }

    if (hasExportedUri) {
      OutlinedButton(
        onClick = onShareClick,
        shape = AkibukiRadii.Button,
        border = BorderStroke(1.dp, AkibukiColors.DarkAmber),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("creator_share_btn")
      ) {
        Icon(Icons.Default.Share, contentDescription = null, tint = AkibukiColors.DarkAmber, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
          text = "তৈরি MP4 শেয়ার করুন",
          fontFamily = HindSiliguri,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.DarkAmber
        )
      }
    }
  }
}

@Composable
internal fun DarkCard(content: @Composable () -> Unit) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(AkibukiRadii.Card)
      .background(AkibukiColors.DarkSurface)
      .border(1.dp, AkibukiColors.DarkBorder, AkibukiRadii.Card)
      .padding(14.dp)
  ) {
    content()
  }
}

@Composable
private fun DarkSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        fontFamily = HindSiliguri,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = AkibukiColors.DarkText
      )
      Text(
        text = subtitle,
        fontFamily = HindSiliguri,
        fontSize = 11.sp,
        color = AkibukiColors.DarkSecondary
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors = SwitchDefaults.colors(
        checkedThumbColor = AkibukiColors.DarkBackground,
        checkedTrackColor = AkibukiColors.DarkAmber,
        uncheckedThumbColor = AkibukiColors.DarkSecondary,
        uncheckedTrackColor = AkibukiColors.DarkSurfaceElevated
      )
    )
  }
}

@Composable
private fun DarkSliderRow(
  label: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  valueText: String,
  onValueChange: (Float) -> Unit
) {
  Column {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Text(label, fontFamily = HindSiliguri, fontSize = 12.sp, color = AkibukiColors.DarkSecondary)
      Text(valueText, fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.DarkAmber)
    }
    Slider(
      value = value.coerceIn(range.start, range.endInclusive),
      onValueChange = onValueChange,
      valueRange = range,
      colors = SliderDefaults.colors(
        thumbColor = AkibukiColors.DarkAmber,
        activeTrackColor = AkibukiColors.DarkAmber,
        inactiveTrackColor = AkibukiColors.DarkSurfaceElevated
      )
    )
  }
}

@Composable
private fun DarkChoiceChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  useAmber: Boolean = false
) {
  val activeBg = if (useAmber) AkibukiColors.DarkAmberContainer else AkibukiColors.DarkPrimaryContainer
  val activeFg = if (useAmber) AkibukiColors.DarkAmber else AkibukiColors.DarkPrimary
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(12.dp),
    color = if (selected) activeBg else AkibukiColors.DarkSurfaceElevated,
    border = BorderStroke(1.dp, if (selected) activeFg else AkibukiColors.DarkBorder)
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      if (selected) {
        Icon(Icons.Default.Check, contentDescription = null, tint = activeFg, modifier = Modifier.size(14.dp))
      }
      Text(
        text = label,
        fontFamily = HindSiliguri,
        fontSize = 12.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = if (selected) activeFg else AkibukiColors.DarkText,
        maxLines = 1
      )
    }
  }
}

@Composable
private fun DarkTextField(
  value: String,
  onValueChange: (String) -> Unit,
  placeholder: String
) {
  OutlinedTextField(
    value = value,
    onValueChange = onValueChange,
    singleLine = true,
    placeholder = {
      Text(placeholder, fontFamily = HindSiliguri, fontSize = 13.sp, color = AkibukiColors.DarkSecondary)
    },
    colors = OutlinedTextFieldDefaults.colors(
      focusedTextColor = AkibukiColors.DarkText,
      unfocusedTextColor = AkibukiColors.DarkText,
      focusedBorderColor = AkibukiColors.DarkAmber,
      unfocusedBorderColor = AkibukiColors.DarkBorder,
      focusedContainerColor = AkibukiColors.DarkSurfaceElevated,
      unfocusedContainerColor = AkibukiColors.DarkSurfaceElevated,
      cursorColor = AkibukiColors.DarkAmber
    ),
    shape = RoundedCornerShape(12.dp),
    modifier = Modifier.fillMaxWidth()
  )
}
