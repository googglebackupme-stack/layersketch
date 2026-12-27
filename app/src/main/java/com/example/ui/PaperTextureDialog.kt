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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.model.PaperFormatPreset
import com.example.model.PaperFrameStyle
import com.example.model.PaperTextureType
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri

@OptIn(ExperimentalMaterial3Api::class)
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
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    shape = AkibukiRadii.SheetTop,
    containerColor = AkibukiColors.LightBackground,
    contentColor = AkibukiColors.LightInk
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 16.dp)
        .padding(bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f)
        ) {
          Box(
            modifier = Modifier
              .size(44.dp)
              .clip(AkibukiRadii.Chip)
              .background(AkibukiColors.LightAmberContainer),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Default.Palette,
              contentDescription = "কাগজের ধরন",
              tint = AkibukiColors.LightAmber,
              modifier = Modifier.size(22.dp)
            )
          }
          Column {
            Text(
              text = "কাগজের ধরন, সাইজ ও ফ্রেম",
              fontFamily = HindSiliguri,
              fontSize = 17.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightInk
            )
            Text(
              text = "আর্ট পেপার টেক্সচার, অনুপাত ও স্কেচবুক বর্ডার",
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              color = AkibukiColors.LightSecondary
            )
          }
        }
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.testTag("paper_dialog_close_button")
        ) {
          Icon(
            Icons.Default.Close,
            contentDescription = "বন্ধ করুন",
            tint = AkibukiColors.LightSecondary
          )
        }
      }

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 520.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
      ) {
        // 1. Paper Format / Ratio Selector (9:16 | 4:5 | 1:1 | A4)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "কাগজের সাইজ ও অনুপাত",
            fontFamily = HindSiliguri,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightInk
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            PaperFormatPreset.values().forEach { preset ->
              val isSelected = currentFormat == preset
              Column(
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .heightIn(min = 56.dp)
                  .clip(AkibukiRadii.Chip)
                  .background(if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightSurface)
                  .border(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder,
                    shape = AkibukiRadii.Chip
                  )
                  .clickable { onSelectFormat(preset) }
                  .testTag("paper_format_${preset.id}")
                  .padding(vertical = 8.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
              ) {
                Text(
                  text = preset.label,
                  fontFamily = HindSiliguri,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (isSelected) Color.White else AkibukiColors.LightInk,
                  textAlign = TextAlign.Center
                )
                Text(
                  text = preset.subtitle,
                  fontFamily = HindSiliguri,
                  fontSize = 11.sp,
                  color = if (isSelected) Color.White.copy(alpha = 0.85f) else AkibukiColors.LightSecondary,
                  maxLines = 1,
                  textAlign = TextAlign.Center
                )
              }
            }
          }
        }

        // 2. Paper Frame Selector (সাধারণ | রিং-বাউন্ড | ওয়াশি টেপ)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "স্কেচবুক ফ্রেম ও বর্ডার",
            fontFamily = HindSiliguri,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightInk
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            PaperFrameStyle.values().forEach { frame ->
              val isSelected = currentFrame == frame
              Row(
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .heightIn(min = 48.dp)
                  .clip(AkibukiRadii.Chip)
                  .background(if (isSelected) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightSurface)
                  .border(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder,
                    shape = AkibukiRadii.Chip
                  )
                  .clickable { onSelectFrame(frame) }
                  .testTag("paper_frame_${frame.id}")
                  .padding(vertical = 8.dp, horizontal = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(frame.icon, fontSize = 14.sp)
                Text(
                  text = " ${frame.title}",
                  fontFamily = HindSiliguri,
                  fontSize = 11.sp,
                  fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                  color = if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightInk,
                  maxLines = 1
                )
              }
            }
          }
        }

        // 3. Paper Texture Options
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "আর্ট পেপারের টেক্সচার নির্বাচন করুন",
            fontFamily = HindSiliguri,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightInk
          )

          PaperTextureType.values().forEach { textureType ->
            val isSelected = currentTexture == textureType
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .heightIn(min = 52.dp)
                .clip(AkibukiRadii.Chip)
                .background(if (isSelected) AkibukiColors.LightAmberContainer else AkibukiColors.LightSurface)
                .border(
                  width = if (isSelected) 2.dp else 1.dp,
                  color = if (isSelected) AkibukiColors.LightAmber else AkibukiColors.LightBorder,
                  shape = AkibukiRadii.Chip
                )
                .clickable { onSelectTexture(textureType) }
                .testTag("paper_texture_${textureType.id}")
                .padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
              ) {
                Text(textureType.icon, fontSize = 18.sp)
                Column(modifier = Modifier.weight(1f)) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                  ) {
                    Text(
                      text = textureType.title,
                      fontFamily = HindSiliguri,
                      fontSize = 13.sp,
                      fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                      color = AkibukiColors.LightInk,
                      maxLines = 1
                    )
                    textureType.suggestedTintHex?.let { tintHex ->
                      Box(
                        modifier = Modifier
                          .size(12.dp)
                          .clip(CircleShape)
                          .background(Color(tintHex))
                          .border(1.dp, AkibukiColors.LightBorder, CircleShape)
                      )
                    }
                  }
                  Text(
                    text = textureType.subtitle,
                    fontFamily = HindSiliguri,
                    fontSize = 11.sp,
                    color = AkibukiColors.LightSecondary,
                    maxLines = 1
                  )
                }
              }

              Box(
                modifier = Modifier
                  .padding(start = 8.dp)
                  .size(22.dp)
                  .clip(CircleShape)
                  .background(if (isSelected) AkibukiColors.LightAmber else Color.Transparent)
                  .border(
                    1.5.dp,
                    if (isSelected) AkibukiColors.LightAmber else AkibukiColors.LightBorder,
                    CircleShape
                  ),
                contentAlignment = Alignment.Center
              ) {
                if (isSelected) {
                  Icon(
                    Icons.Default.Check,
                    contentDescription = "নির্বাচিত",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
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
            .clip(AkibukiRadii.Chip)
            .background(AkibukiColors.LightAmberContainer)
            .border(1.dp, AkibukiColors.LightAmber.copy(alpha = 0.35f), AkibukiRadii.Chip)
            .padding(12.dp)
        ) {
          Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              Icons.Default.AutoAwesome,
              contentDescription = null,
              tint = AkibukiColors.LightAmber,
              modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
            )
            Text(
              text = "টোন্ড ট্যান বা মিড-গ্রে কাগজ বেছে নিলে সাদা জেল পেন, সফট চক ও গোল্ড ইঙ্ক দারুণ ফুটে ওঠে। রেশিও বদলালে আপনার আঁকা মাঝখানে অক্ষত থাকবে।",
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              color = AkibukiColors.LightInk,
              lineHeight = 17.sp
            )
          }
        }
        Spacer(modifier = Modifier.height(4.dp))
      }
    }
  }
}
