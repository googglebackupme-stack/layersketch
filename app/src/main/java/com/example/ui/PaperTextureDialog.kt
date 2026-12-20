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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.PaperTextureType

@Composable
fun PaperTextureDialog(
  currentTexture: PaperTextureType,
  onSelectTexture: (PaperTextureType) -> Unit,
  onDismiss: () -> Unit
) {
  Dialog(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier
        .width(340.dp)
        .clip(RoundedCornerShape(16.dp))
        .background(Color.White)
        .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(16.dp))
        .padding(16.dp),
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
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Icon(
            imageVector = Icons.Default.Palette,
            contentDescription = "Textured Canvas Paper",
            tint = Color(0xFFD97706),
            modifier = Modifier.size(20.dp)
          )
          Column {
            Text(
              text = "টেক্সচার্ড ক্যানভাস পেপার",
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = Color(0xFF0F172A)
            )
            Text(
              text = "রাফ ওয়াটারকালার পেপারের বুনট ও খসখসে আর্ট শিট",
              fontSize = 9.5.sp,
              color = Color(0xFF64748B)
            )
          }
        }
        IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
          Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF64748B), modifier = Modifier.size(18.dp))
        }
      }

      // Paper Texture Options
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
              .clip(RoundedCornerShape(8.dp))
              .background(if (isSelected) Color(0xFFFFFBEB) else Color(0xFFF8FAFC))
              .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) Color(0xFFD97706) else Color(0xFFE2E8F0),
                shape = RoundedCornerShape(8.dp)
              )
              .clickable { onSelectTexture(textureType) }
              .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Text(textureType.icon, fontSize = 16.sp)
              Column {
                Text(
                  text = textureType.title,
                  fontSize = 11.5.sp,
                  fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                  color = if (isSelected) Color(0xFFB45309) else Color(0xFF1E293B)
                )
                Text(
                  text = textureType.subtitle,
                  fontSize = 9.sp,
                  color = if (isSelected) Color(0xFF92400E) else Color(0xFF94A3B8)
                )
              }
            }

            Box(
              modifier = Modifier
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

      // Texture Highlight Info Box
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
          Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(14.dp))
          Text(
            text = "কোল্ড-প্রেস ও খসখসে চারকোল শিট ড্রয়িংয়ে বাস্তব পেনসিল গ্রাফাইট ও চারকোলের দাঁত তৈরি করে নিখুঁত প্রাণবন্ত অনুভূতি দেয়।",
            fontSize = 9.5.sp,
            color = Color(0xFF78350F),
            lineHeight = 12.sp
          )
        }
      }
    }
  }
}
