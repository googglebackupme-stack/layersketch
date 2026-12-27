package com.example.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.FavoriteGradientPreset
import com.example.model.FloodFillConfig
import com.example.model.GradientFillConfig
import com.example.model.GradientFillType
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri
import kotlin.math.roundToInt

/**
 * Compact Bangla bottom sheet for Flood Fill ("বালতি ভরাট") settings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FloodFillSettingsSheet(
  config: FloodFillConfig,
  onChange: (FloodFillConfig) -> Unit,
  onDismiss: () -> Unit
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = AkibukiColors.LightBackground,
    shape = AkibukiRadii.SheetTop
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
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
          text = "বালতি ভরাট সেটিংস",
          fontFamily = HindSiliguri,
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk
        )
        IconButton(onClick = onDismiss) {
          Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন", tint = AkibukiColors.LightInk)
        }
      }

      // Tolerance slider 0..100
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(AkibukiRadii.Card)
          .background(AkibukiColors.LightSurface)
          .border(1.dp, AkibukiColors.LightBorder, AkibukiRadii.Card)
          .padding(horizontal = 16.dp, vertical = 10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "সহনশীলতা",
            fontFamily = HindSiliguri,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = AkibukiColors.LightInk
          )
          Text(
            text = toBanglaDigits(config.tolerance),
            fontFamily = HindSiliguri,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightPrimary
          )
        }
        Slider(
          value = config.tolerance.toFloat(),
          onValueChange = { onChange(config.copy(tolerance = it.roundToInt().coerceIn(0, 100))) },
          valueRange = 0f..100f,
          colors = SliderDefaults.colors(
            thumbColor = AkibukiColors.LightPrimary,
            activeTrackColor = AkibukiColors.LightPrimary,
            inactiveTrackColor = AkibukiColors.LightSurfaceSoft
          ),
          modifier = Modifier.testTag("flood_tolerance_slider")
        )
      }

      // Contiguous toggle
      Surface(
        color = AkibukiColors.LightSurface,
        shape = AkibukiRadii.Card,
        border = BorderStroke(1.dp, AkibukiColors.LightBorder),
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "শুধু ছোঁয়া জায়গা",
              fontFamily = HindSiliguri,
              fontSize = 14.sp,
              fontWeight = FontWeight.SemiBold,
              color = AkibukiColors.LightInk
            )
            Text(
              text = "বন্ধ থাকলে একই রঙের সব আলাদা অংশ একসাথে ভরে যাবে",
              fontFamily = HindSiliguri,
              fontSize = 11.sp,
              color = AkibukiColors.LightSecondary
            )
          }
          Switch(
            checked = config.contiguous,
            onCheckedChange = { onChange(config.copy(contiguous = it)) },
            colors = SwitchDefaults.colors(
              checkedThumbColor = Color.White,
              checkedTrackColor = AkibukiColors.LightPrimary
            ),
            modifier = Modifier.testTag("flood_contiguous_switch")
          )
        }
      }

      // Gap closing 0..5 px
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(AkibukiRadii.Card)
          .background(AkibukiColors.LightSurface)
          .border(1.dp, AkibukiColors.LightBorder, AkibukiRadii.Card)
          .padding(horizontal = 16.dp, vertical = 10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "ফাঁক বন্ধ",
            fontFamily = HindSiliguri,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = AkibukiColors.LightInk
          )
          Text(
            text = "${toBanglaDigits(config.gapClosePx)} পিক্সেল",
            fontFamily = HindSiliguri,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightPrimary
          )
        }
        Slider(
          value = config.gapClosePx.toFloat(),
          onValueChange = { onChange(config.copy(gapClosePx = it.roundToInt().coerceIn(0, 5))) },
          valueRange = 0f..5f,
          steps = 4,
          colors = SliderDefaults.colors(
            thumbColor = AkibukiColors.LightPrimary,
            activeTrackColor = AkibukiColors.LightPrimary,
            inactiveTrackColor = AkibukiColors.LightSurfaceSoft
          ),
          modifier = Modifier.testTag("flood_gap_slider")
        )
      }

      Text(
        text = "টিপস: যেকোনো বন্ধ অংশে ট্যাপ করলেই বর্তমান রঙে মসৃণভাবে ভরে যাবে।",
        fontFamily = HindSiliguri,
        fontSize = 12.sp,
        color = AkibukiColors.LightSecondary
      )
    }
  }
}

/**
 * Bangla bottom sheet for Gradient Fill ("গ্রেডিয়েন্ট") settings, color stops, and 8 saved favorites.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GradientFillSettingsSheet(
  config: GradientFillConfig,
  currentBrushColor: Color,
  favorites: List<FavoriteGradientPreset>,
  onChange: (GradientFillConfig) -> Unit,
  onPickStopColor: (stopSlot: Int) -> Unit, // 0 = start, 1 = middle, 2 = end
  onSaveFavorite: () -> Unit,
  onApplyFavorite: (FavoriteGradientPreset) -> Unit,
  onDeleteFavorite: (FavoriteGradientPreset) -> Unit,
  onDismiss: () -> Unit
) {
  val previewBrush = if (config.type == GradientFillType.LINEAR) {
    Brush.linearGradient(config.toStops().map { it.position to Color(it.colorArgb) }.toTypedArray().let { arr ->
      arr.map { it.second }
    })
  } else {
    Brush.radialGradient(config.toStops().map { Color(it.colorArgb) })
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = AkibukiColors.LightBackground,
    shape = AkibukiRadii.SheetTop
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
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
          text = "গ্রেডিয়েন্ট সেটিংস",
          fontFamily = HindSiliguri,
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk
        )
        IconButton(onClick = onDismiss) {
          Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন", tint = AkibukiColors.LightInk)
        }
      }

      // Live gradient preview bar
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(52.dp)
          .clip(AkibukiRadii.Card)
          .background(Color.White)
          .background(previewBrush)
          .border(1.dp, AkibukiColors.LightBorder, AkibukiRadii.Card)
      )

      // Type chips: লিনিয়ার / রেডিয়াল
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        GradientFillType.values().forEach { type ->
          val selected = config.type == type
          Surface(
            onClick = { onChange(config.copy(type = type)) },
            shape = AkibukiRadii.Button,
            color = if (selected) AkibukiColors.LightPrimary else AkibukiColors.LightSurface,
            border = BorderStroke(1.dp, if (selected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder),
            modifier = Modifier.weight(1f).height(48.dp).testTag("grad_type_${type.name.lowercase()}")
          ) {
            Box(contentAlignment = Alignment.Center) {
              Text(
                text = type.labelBn,
                fontFamily = HindSiliguri,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else AkibukiColors.LightInk
              )
            }
          }
        }
      }

      // Color stops row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        StopColorButton(
          label = "শুরু",
          color = Color(config.startColorArgb),
          modifier = Modifier.weight(1f),
          onClick = { onPickStopColor(0) }
        )
        if (config.useMiddleStop) {
          StopColorButton(
            label = "মাঝে",
            color = Color(config.middleColorArgb),
            modifier = Modifier.weight(1f),
            onClick = { onPickStopColor(1) }
          )
        }
        StopColorButton(
          label = "শেষ",
          color = Color(config.endColorArgb),
          modifier = Modifier.weight(1f),
          onClick = { onPickStopColor(2) }
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedButton(
          onClick = {
            onChange(
              config.copy(
                startColorArgb = currentBrushColor.toArgb(),
                endColorArgb = currentBrushColor.copy(alpha = 0f).toArgb()
              )
            )
          },
          shape = AkibukiRadii.Button,
          border = BorderStroke(1.dp, AkibukiColors.LightBorder),
          modifier = Modifier.weight(1f).height(48.dp)
        ) {
          Text(
            text = "রঙ → স্বচ্ছ",
            fontFamily = HindSiliguri,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightInk
          )
        }

        OutlinedButton(
          onClick = { onChange(config.copy(useMiddleStop = !config.useMiddleStop)) },
          shape = AkibukiRadii.Button,
          border = BorderStroke(1.dp, if (config.useMiddleStop) AkibukiColors.LightPrimary else AkibukiColors.LightBorder),
          modifier = Modifier.weight(1f).height(48.dp)
        ) {
          Text(
            text = if (config.useMiddleStop) "৩য় রঙ সরান" else "+ ৩য় রঙ",
            fontFamily = HindSiliguri,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (config.useMiddleStop) AkibukiColors.LightPrimary else AkibukiColors.LightInk
          )
        }
      }

      // Save current gradient to favorites (max 8)
      Button(
        onClick = onSaveFavorite,
        shape = AkibukiRadii.Button,
        colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("grad_save_fav_btn")
      ) {
        Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(
          text = "প্রিয় গ্রেডিয়েন্টে সেভ করুন (${toBanglaDigits(favorites.size)}/৮)",
          fontFamily = HindSiliguri,
          fontSize = 13.sp,
          fontWeight = FontWeight.Bold
        )
      }

      if (favorites.isNotEmpty()) {
        Text(
          text = "প্রিয় গ্রেডিয়েন্ট",
          fontFamily = HindSiliguri,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightSecondary
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          items(favorites, key = { it.id }) { preset ->
            val brush = if (preset.config.type == GradientFillType.LINEAR) {
              Brush.linearGradient(preset.config.toStops().map { Color(it.colorArgb) })
            } else {
              Brush.radialGradient(preset.config.toStops().map { Color(it.colorArgb) })
            }
            Box(
              modifier = Modifier
                .width(64.dp)
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White)
                .background(brush)
                .border(1.5.dp, AkibukiColors.LightBorder, RoundedCornerShape(12.dp))
                .clickable { onApplyFavorite(preset) }
            ) {
              Box(
                modifier = Modifier
                  .align(Alignment.TopEnd)
                  .padding(2.dp)
                  .size(20.dp)
                  .clip(CircleShape)
                  .background(Color.Black.copy(alpha = 0.45f))
                  .clickable { onDeleteFavorite(preset) },
                contentAlignment = Alignment.Center
              ) {
                Icon(
                  Icons.Default.Close,
                  contentDescription = "মুছুন",
                  tint = Color.White,
                  modifier = Modifier.size(12.dp)
                )
              }
            }
          }
        }
      }

      Text(
        text = "টিপস: ক্যানভাসে আঙুল টেনে দিক ও দৈর্ঘ্য ঠিক করুন; সিলেকশন চালু থাকলে শুধু সিলেকশনের ভেতর ভরবে।",
        fontFamily = HindSiliguri,
        fontSize = 12.sp,
        color = AkibukiColors.LightSecondary
      )
    }
  }
}

@Composable
private fun StopColorButton(
  label: String,
  color: Color,
  modifier: Modifier = Modifier,
  onClick: () -> Unit
) {
  Surface(
    onClick = onClick,
    shape = AkibukiRadii.Button,
    color = AkibukiColors.LightSurface,
    border = BorderStroke(1.dp, AkibukiColors.LightBorder),
    modifier = modifier.height(48.dp)
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Box(
        modifier = Modifier
          .size(22.dp)
          .clip(CircleShape)
          .background(color)
          .border(1.dp, AkibukiColors.LightBorder, CircleShape)
      )
      Text(
        text = label,
        fontFamily = HindSiliguri,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = AkibukiColors.LightInk
      )
    }
  }
}
