package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri

/**
 * Small, dismissible in-app card prompting the user once to exempt the app
 * from aggressive battery optimization so background video exports finish
 * even when the app is minimized, screen is off, or swiped away.
 */
@Composable
fun BatteryOptimizationCard(
  isDarkSurface: Boolean = false,
  onAllowClick: () -> Unit,
  onDismissLater: () -> Unit,
  modifier: Modifier = Modifier
) {
  val bg = if (isDarkSurface) AkibukiColors.DarkSurfaceElevated else AkibukiColors.LightAmberContainer
  val border = if (isDarkSurface) AkibukiColors.DarkAmber.copy(alpha = 0.45f) else AkibukiColors.LightAmber.copy(alpha = 0.35f)
  val titleColor = if (isDarkSurface) AkibukiColors.DarkText else AkibukiColors.LightInk
  val bodyColor = if (isDarkSurface) AkibukiColors.DarkSecondary else AkibukiColors.LightSecondary
  val accent = if (isDarkSurface) AkibukiColors.DarkAmber else AkibukiColors.LightAmber
  val primaryBtnBg = if (isDarkSurface) AkibukiColors.DarkAmber else AkibukiColors.LightPrimary
  val primaryBtnFg = if (isDarkSurface) AkibukiColors.DarkBackground else Color.White

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = bg,
    border = BorderStroke(1.dp, border),
    modifier = modifier
      .fillMaxWidth()
      .testTag("battery_opt_card")
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Box(
          modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = 0.16f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Default.BatterySaver,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp)
          )
        }
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
          Text(
            text = "ব্যাকগ্রাউন্ড এক্সপোর্ট চালু রাখুন",
            fontFamily = HindSiliguri,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = titleColor
          )
          Text(
            text = "অ্যাপ বন্ধ থাকলেও ভিডিও এক্সপোর্ট শেষ করতে ব্যাটারি অপটিমাইজেশন থেকে ছাড় দিন।",
            fontFamily = HindSiliguri,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
            color = bodyColor
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
      ) {
        TextButton(
          onClick = onDismissLater,
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("battery_opt_later_btn")
        ) {
          Text(
            text = "পরে",
            fontFamily = HindSiliguri,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = bodyColor
          )
        }
        Button(
          onClick = onAllowClick,
          colors = ButtonDefaults.buttonColors(containerColor = primaryBtnBg),
          shape = AkibukiRadii.Button,
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("battery_opt_allow_btn")
        ) {
          Text(
            text = "অনুমতি দিন",
            fontFamily = HindSiliguri,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = primaryBtnFg
          )
        }
      }
    }
  }
}
