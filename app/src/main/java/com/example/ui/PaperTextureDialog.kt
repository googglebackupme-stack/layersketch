package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.PaperFormatPreset
import com.example.model.PaperFrameStyle
import com.example.model.PaperTextureType

@Composable
fun PaperTextureDialog(
  currentTexture: PaperTextureType,
  onSelectTexture: (PaperTextureType) -> Unit,
  currentFormat: PaperFormatPreset = PaperFormatPreset.REELS_9_16,
  onSelectFormat: (PaperFormatPreset) -> Unit = {},
  currentFrame: PaperFrameStyle = PaperFrameStyle.NONE,
  onSelectFrame: (PaperFrameStyle) -> Unit = {},
  onDismiss: () -> Unit
) {
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Column(
      modifier = Modifier
        .width(348.dp)
        .heightIn(max = 600.dp)
        .clip(RoundedCornerShape(16.dp))
        .background(Color.White)
        .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(16.dp))
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f)
        ) {
          Icon(
            imageVector = Icons.Default.Palette,
            contentDescription = "Textured Canvas Paper",
            tint = Color(0xFFD97706),
            modifier = Modifier.size(22.dp)
          )
          Column {
            Text(
              text = "কাগজের ধরন, সাইজ ও ফ্রেম",
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = Color(0xFF0F172A)
            )
            Text(
              text = "আর্ট পেপার টেক্সচার, অনুপাত ও স্কেচবুক বর্ডার",
              fontSize = 9.5.sp,
              color = Color(0xFF64748B)
            )
          }
        }
        IconButton(
          onClick = onDismiss,
          modifier = Modifier
            .size(48.dp)
            .testTag("paper_dialog_close_button")
        ) {
          Icon(
            Icons.Default.Close,
            contentDescription = "Close",
            tint = Color(0xFF64748B),
            modifier = Modifier.size(20.dp)
          )
        }
      }

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f, fill = false)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        // 1. Paper Format / Ratio Selector (9:16 | 4:5 | 1:1 | A4)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "কাগজের সাইজ ও অনুপাত:",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF334155)
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            PaperFormatPreset.values().forEach { preset ->
              val isSelected = currentFormat == preset
              Column(
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(10.dp))
                  .background(if (isSelected) Color(0xFF0F172A) else Color(0xFFF8FAFC))
                  .border(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) Color(0xFF0F172A) else Color(0xFFE2E8F0),
                    shape = RoundedCornerShape(10.dp)
                  )
                  .clickable { onSelectFormat(preset) }
                  .testTag("paper_format_${preset.id}")
                  .padding(vertical = 8.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
              ) {
                Text(
                  text = preset.label,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.ExtraBold,
                  color = if (isSelected) Color.White else Color(0xFF0F172A),
                  textAlign = TextAlign.Center
                )
                Text(
                  text = preset.subtitle,
                  fontSize = 8.sp,
                  color = if (isSelected) Color(0xFFCBD5E1) else Color(0xFF64748B),
                  maxLines = 1,
                  textAlign = TextAlign.Center
                )
              }
            }
          }
        }

        // 2. Paper Frame Selector (সাধারণ | রিং-বাউন্ড | ওয়াশি টেপ)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "স্কেচবুক ফ্রেম ও বর্ডার:",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF334155)
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            PaperFrameStyle.values().forEach { frame ->
              val isSelected = currentFrame == frame
              Row(
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(10.dp))
                  .background(if (isSelected) Color(0xFFEFF6FF) else Color(0xFFF8FAFC))
                  .border(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) Color(0xFF2563EB) else Color(0xFFE2E8F0),
                    shape = RoundedCornerShape(10.dp)
                  )
                  .clickable { onSelectFrame(frame) }
                  .testTag("paper_frame_${frame.id}")
                  .padding(vertical = 10.dp, horizontal = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(frame.icon, fontSize = 13.sp)
                Text(
                  text = " ${frame.title}",
                  fontSize = 10.5.sp,
                  fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                  color = if (isSelected) Color(0xFF1D4ED8) else Color(0xFF334155),
                  maxLines = 1
                )
              }
            }
          }
        }

        // 3. Paper Texture Options (all 10 textures)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "আর্ট পেপারের টেক্সচার নির্বাচন করুন:",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF334155)
          )

          PaperTextureType.values().forEach { textureType ->
            val isSelected = currentTexture == textureType
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(9.dp))
                .background(if (isSelected) Color(0xFFFFFBEB) else Color(0xFFF8FAFC))
                .border(
                  width = if (isSelected) 1.5.dp else 1.dp,
                  color = if (isSelected) Color(0xFFD97706) else Color(0xFFE2E8F0),
                  shape = RoundedCornerShape(9.dp)
                )
                .clickable { onSelectTexture(textureType) }
                .testTag("paper_texture_${textureType.id}")
                .padding(horizontal = 10.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
              ) {
                Text(textureType.icon, fontSize = 16.sp)
                Column(modifier = Modifier.weight(1f)) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                  ) {
                    Text(
                      text = textureType.title,
                      fontSize = 11.5.sp,
                      fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                      color = if (isSelected) Color(0xFFB45309) else Color(0xFF1E293B),
                      maxLines = 1
                    )
                    textureType.suggestedTintHex?.let { tintHex ->
                      Box(
                        modifier = Modifier
                          .size(11.dp)
                          .clip(CircleShape)
                          .background(Color(tintHex))
                          .border(0.8.dp, Color(0xFF94A3B8), CircleShape)
                      )
                    }
                  }
                  Text(
                    text = textureType.subtitle,
                    fontSize = 9.sp,
                    color = if (isSelected) Color(0xFF92400E) else Color(0xFF64748B),
                    maxLines = 1
                  )
                }
              }

              Box(
                modifier = Modifier
                  .padding(start = 6.dp)
                  .size(16.dp)
                  .clip(CircleShape)
                  .background(if (isSelected) Color(0xFFD97706) else Color.Transparent)
                  .border(1.5.dp, if (isSelected) Color(0xFFD97706) else Color(0xFFCBD5E1), CircleShape),
                contentAlignment = Alignment.Center
              ) {
                if (isSelected) {
                  Box(
                    modifier = Modifier
                      .size(6.dp)
                      .clip(CircleShape)
                      .background(Color.White)
                  )
                }
              }
            }
          }
        }

        // Info note
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFFFEF3C7).copy(alpha = 0.6f))
            .border(1.dp, Color(0xFFFDE68A), RoundedCornerShape(8.dp))
            .padding(8.dp)
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Icon(
              Icons.Default.AutoAwesome,
              contentDescription = null,
              tint = Color(0xFFD97706),
              modifier = Modifier.size(14.dp)
            )
            Text(
              text = "টোন্ড ট্যান বা মিড-গ্রে কাগজ বেছে নিলে সাদা জেল পেন, সফট চক ও গোল্ড ইঙ্ক দারুণ ফুটে ওঠে। রেশিও বদলালে আপনার আঁকা মাঝখানে অক্ষত থাকবে।",
              fontSize = 9.5.sp,
              color = Color(0xFF78350F),
              lineHeight = 12.5.sp
            )
          }
        }
      }
    }
  }
}
