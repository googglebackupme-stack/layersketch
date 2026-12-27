package com.example.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.HindSiliguri
import java.util.Locale

@Composable
fun RecordingOverlay(
  layerName: String,
  recordedSeconds: Int,
  recordedStrokeCount: Int,
  onPausePreviewClick: () -> Unit
) {
  val transition = rememberInfiniteTransition(label = "recPulse")
  val alpha by transition.animateFloat(
    initialValue = 1f,
    targetValue = 0.25f,
    animationSpec = infiniteRepeatable(
      animation = tween(550),
      repeatMode = RepeatMode.Reverse
    ),
    label = "recDot"
  )

  val timeText = toBanglaDigits(
    String.format(Locale.US, "%02d:%02d", recordedSeconds / 60, recordedSeconds % 60)
  )

  Box(
    modifier = Modifier.padding(top = 8.dp),
    contentAlignment = Alignment.Center
  ) {
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = AkibukiColors.LightSurface,
      border = BorderStroke(1.dp, AkibukiColors.RecordRed.copy(alpha = 0.4f)),
      shadowElevation = 3.dp
    ) {
      Row(
        modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Box(
          modifier = Modifier
            .size(9.dp)
            .clip(CircleShape)
            .background(AkibukiColors.RecordRed.copy(alpha = alpha))
        )
        Text(
          text = "$timeText • ${toBanglaDigits(recordedStrokeCount)} স্ট্রোক",
          fontFamily = HindSiliguri,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk
        )
        Row(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .background(AkibukiColors.RecordRed)
            .clickable(onClick = onPausePreviewClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Icon(
            imageVector = Icons.Default.Stop,
            contentDescription = "থামান ও প্রিভিউ",
            tint = Color.White,
            modifier = Modifier.size(14.dp)
          )
          Text(
            text = "থামান",
            fontFamily = HindSiliguri,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
          )
        }
      }
    }
  }
}
