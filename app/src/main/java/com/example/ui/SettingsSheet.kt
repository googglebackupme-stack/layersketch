package com.example.ui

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Texture
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri

/**
 * Light cream Settings modal bottom sheet for the "সেটিংস" destination.
 * Exposes real existing preferences without any placeholder/unimplemented controls.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
  isLiveSoundEnabled: Boolean,
  currentCanvasSummary: String,
  draftsCount: Int,
  exportedVideosCount: Int,
  onToggleLiveSound: (Boolean) -> Unit,
  onOpenDrafts: () -> Unit,
  onOpenPaperSettings: () -> Unit,
  onOpenCreator: () -> Unit,
  onDismiss: () -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = AkibukiColors.LightBackground,
    shape = AkibukiRadii.SheetTop,
    dragHandle = {
      Box(
        modifier = Modifier
          .padding(top = 12.dp, bottom = 4.dp)
          .width(40.dp)
          .height(4.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(AkibukiColors.LightBorder)
      )
    }
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp)
        .padding(bottom = 24.dp)
        .navigationBarsPadding(),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(
          text = "সেটিংস",
          fontFamily = HindSiliguri,
          fontSize = 24.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk
        )
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.testTag("settings_close_btn")
        ) {
          Icon(
            imageVector = Icons.Default.Close,
            contentDescription = "সেটিংস বন্ধ করুন",
            tint = AkibukiColors.LightInk
          )
        }
      }

      // Audio Preference Card
      SettingsCard {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          SettingsIconBadge(
            icon = Icons.Default.GraphicEq,
            bg = AkibukiColors.LightPrimaryContainer,
            tint = AkibukiColors.LightPrimary
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "আঁকার লাইভ ASMR শব্দ",
              fontFamily = HindSiliguri,
              fontSize = 14.sp,
              fontWeight = FontWeight.SemiBold,
              color = AkibukiColors.LightInk
            )
            Text(
              text = "কাগজে কলম ও ব্রাশ চলার বাস্তব শব্দ",
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              color = AkibukiColors.LightSecondary
            )
          }
          Switch(
            checked = isLiveSoundEnabled,
            onCheckedChange = onToggleLiveSound,
            colors = SwitchDefaults.colors(
              checkedThumbColor = Color.White,
              checkedTrackColor = AkibukiColors.LightPrimary,
              uncheckedThumbColor = AkibukiColors.LightSecondary,
              uncheckedTrackColor = AkibukiColors.LightSurfaceSoft
            ),
            modifier = Modifier.testTag("settings_asmr_switch")
          )
        }
      }

      // Quick Library & Studio Actions
      SettingsCard {
        SettingsRowItem(
          icon = Icons.Default.Texture,
          iconBg = AkibukiColors.LightAmberContainer,
          iconTint = AkibukiColors.LightAmber,
          title = "কাগজ ও ক্যানভাস ফরম্যাট",
          subtitle = currentCanvasSummary,
          onClick = {
            onDismiss()
            onOpenPaperSettings()
          },
          tag = "settings_paper_btn"
        )
        HorizontalDivider(
          color = AkibukiColors.LightBorder,
          modifier = Modifier.padding(horizontal = 16.dp)
        )
        SettingsRowItem(
          icon = Icons.Default.FolderOpen,
          iconBg = AkibukiColors.LightPrimaryContainer,
          iconTint = AkibukiColors.LightPrimary,
          title = "সংরক্ষিত ড্রাফট গ্যালারি",
          subtitle = "${toBanglaDigits(draftsCount)}টি কাজ সংরক্ষিত আছে",
          onClick = {
            onDismiss()
            onOpenDrafts()
          },
          tag = "settings_drafts_btn"
        )
        HorizontalDivider(
          color = AkibukiColors.LightBorder,
          modifier = Modifier.padding(horizontal = 16.dp)
        )
        SettingsRowItem(
          icon = Icons.Default.VideoLibrary,
          iconBg = AkibukiColors.LightAmberContainer,
          iconTint = AkibukiColors.LightAmber,
          title = "ভিডিও স্টুডিও",
          subtitle = "${toBanglaDigits(exportedVideosCount)}টি এক্সপোর্ট করা MP4 ভিডিও",
          onClick = {
            onDismiss()
            onOpenCreator()
          },
          tag = "settings_creator_btn"
        )
      }

      // Storage Info & Brand Card
      SettingsCard {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalAlignment = Alignment.Top,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          SettingsIconBadge(
            icon = Icons.Default.Info,
            bg = AkibukiColors.LightSurfaceSoft,
            tint = AkibukiColors.LightInk
          )
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = "আঁকিবুঁকি — আঁকা ও ক্যালিগ্রাফি ভিডিও",
              fontFamily = HindSiliguri,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightInk
            )
            Text(
              text = "আপনার সব ড্রাফট এই ডিভাইসেই নিরাপদে সংরক্ষিত থাকে। এক্সপোর্ট করা MP4 ভিডিও গ্যালারির mahfujdrawing ফোল্ডারে জমা হয়।",
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              lineHeight = 18.sp,
              color = AkibukiColors.LightSecondary
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(AkibukiRadii.Card)
      .background(AkibukiColors.LightSurface)
      .border(1.dp, AkibukiColors.LightBorder, AkibukiRadii.Card)
  ) {
    content()
  }
}

@Composable
private fun SettingsIconBadge(
  icon: ImageVector,
  bg: Color,
  tint: Color
) {
  Box(
    modifier = Modifier
      .size(40.dp)
      .clip(RoundedCornerShape(12.dp))
      .background(bg),
    contentAlignment = Alignment.Center
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = tint,
      modifier = Modifier.size(22.dp)
    )
  }
}

@Composable
private fun SettingsRowItem(
  icon: ImageVector,
  iconBg: Color,
  iconTint: Color,
  title: String,
  subtitle: String,
  onClick: () -> Unit,
  tag: String
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 14.dp)
      .testTag(tag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    SettingsIconBadge(icon = icon, bg = iconBg, tint = iconTint)
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        fontFamily = HindSiliguri,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = AkibukiColors.LightInk
      )
      Text(
        text = subtitle,
        fontFamily = HindSiliguri,
        fontSize = 12.sp,
        color = AkibukiColors.LightSecondary
      )
    }
    Icon(
      imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
      contentDescription = null,
      tint = AkibukiColors.LightSecondary
    )
  }
}

/**
 * Helper to format ASCII digits into Bangla numerals cleanly across the redesigned UI.
 */
fun toBanglaDigits(value: Int): String = toBanglaDigits(value.toString())

fun toBanglaDigits(raw: String): String {
  val map = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
  val sb = StringBuilder(raw.length)
  for (c in raw) {
    if (c in '0'..'9') sb.append(map[c - '0']) else sb.append(c)
  }
  return sb.toString()
}
