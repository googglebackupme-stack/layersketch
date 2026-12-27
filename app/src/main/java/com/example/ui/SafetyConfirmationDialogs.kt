package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri

@Composable
fun RecordSafetyModal(
  targetLayerName: String,
  recordedSeconds: Int,
  strokeCount: Int,
  onSaveToGallery: () -> Unit,
  onPreviewPlayback: () -> Unit,
  onKeepRecording: () -> Unit,
  onDiscardAndReset: () -> Unit,
  onDismiss: () -> Unit
) {
  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = AkibukiRadii.Card,
      color = AkibukiColors.LightSurface,
      border = BorderStroke(1.dp, AkibukiColors.LightBorder),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Box(
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(AkibukiColors.RecordRedContainer),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            Icons.Default.WarningAmber,
            contentDescription = "সতর্কতা",
            tint = AkibukiColors.RecordRed,
            modifier = Modifier.size(26.dp)
          )
        }

        Text(
          text = "রেকর্ডিং সংরক্ষণ সতর্কতা",
          fontFamily = HindSiliguri,
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk,
          textAlign = TextAlign.Center
        )

        Text(
          text = "“$targetLayerName” লেয়ারে ${toBanglaDigits(recordedSeconds)} সেকেন্ড ও ${toBanglaDigits(strokeCount)}টি স্ট্রোক রেকর্ড হয়েছে।",
          fontFamily = HindSiliguri,
          fontSize = 13.sp,
          color = AkibukiColors.LightSecondary,
          textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(2.dp))

        Button(
          onClick = onSaveToGallery,
          modifier = Modifier.fillMaxWidth().height(48.dp),
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
          shape = AkibukiRadii.Button
        ) {
          Icon(Icons.Default.SaveAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("গ্যালারিতে সেভ করুন", fontFamily = HindSiliguri, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
          onClick = onPreviewPlayback,
          modifier = Modifier.fillMaxWidth().height(48.dp),
          border = BorderStroke(1.dp, AkibukiColors.LightPrimary),
          shape = AkibukiRadii.Button
        ) {
          Icon(Icons.Default.PlayArrow, contentDescription = null, tint = AkibukiColors.LightPrimary, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("প্রিভিউ দেখুন", fontFamily = HindSiliguri, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = AkibukiColors.LightPrimary)
        }

        OutlinedButton(
          onClick = onKeepRecording,
          modifier = Modifier.fillMaxWidth().height(48.dp),
          shape = AkibukiRadii.Button
        ) {
          Icon(Icons.Default.FiberManualRecord, contentDescription = null, tint = AkibukiColors.RecordRed, modifier = Modifier.size(12.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("রেকর্ডিং চালিয়ে যান", fontFamily = HindSiliguri, fontSize = 13.sp, color = AkibukiColors.LightInk)
        }

        Text(
          text = "বাতিল ও রিসেট করুন",
          fontFamily = HindSiliguri,
          fontSize = 12.sp,
          color = AkibukiColors.RecordRed,
          fontWeight = FontWeight.Bold,
          modifier = Modifier
            .clickable(onClick = onDiscardAndReset)
            .padding(vertical = 8.dp, horizontal = 12.dp)
        )
      }
    }
  }
}

@Composable
fun MenuResetConfirmDialog(
  onSaveFirst: () -> Unit,
  onConfirmReset: () -> Unit,
  onDismiss: () -> Unit
) {
  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = AkibukiRadii.Card,
      color = AkibukiColors.LightSurface,
      border = BorderStroke(1.dp, AkibukiColors.LightBorder),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Box(
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(AkibukiColors.LightAmberContainer),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            Icons.Default.Refresh,
            contentDescription = "রিসেট সতর্কতা",
            tint = AkibukiColors.LightAmber,
            modifier = Modifier.size(24.dp)
          )
        }

        Text(
          text = "ক্যানভাস রিসেট সতর্কতা",
          fontFamily = HindSiliguri,
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk
        )

        Text(
          text = "বর্তমান কাজ সেভ করা না থাকলে মুছে যেতে পারে। আগে সেভ করতে চান?",
          fontFamily = HindSiliguri,
          fontSize = 13.sp,
          color = AkibukiColors.LightSecondary,
          textAlign = TextAlign.Center
        )

        Button(
          onClick = onSaveFirst,
          modifier = Modifier.fillMaxWidth().height(48.dp),
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
          shape = AkibukiRadii.Button
        ) {
          Icon(Icons.Default.SaveAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("আগে সেভ করুন", fontFamily = HindSiliguri, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier.weight(1f).height(48.dp),
            shape = AkibukiRadii.Button
          ) {
            Text("বাতিল", fontFamily = HindSiliguri, fontSize = 13.sp, color = AkibukiColors.LightSecondary)
          }

          Button(
            onClick = onConfirmReset,
            modifier = Modifier.weight(1.2f).height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.RecordRed),
            shape = AkibukiRadii.Button
          ) {
            Text("রিসেট করুন", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}
