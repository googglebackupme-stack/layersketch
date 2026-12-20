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
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.StabilizerStrength
import com.example.model.SymmetryMode

@Composable
fun SymmetryStabilizerDialog(
  currentSymmetry: SymmetryMode,
  currentStabilizer: StabilizerStrength,
  onSelectSymmetry: (SymmetryMode) -> Unit,
  onSelectStabilizer: (StabilizerStrength) -> Unit,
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
      verticalArrangement = Arrangement.spacedBy(14.dp)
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
            imageVector = Icons.Default.AutoAwesome,
            contentDescription = "Symmetry & Stabilizer",
            tint = Color(0xFF0284C7),
            modifier = Modifier.size(20.dp)
          )
          Text(
            text = "সিমেট্রি ও স্ট্রোক স্ট্যাবিলাইজার",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF0F172A)
          )
        }
        IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
          Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF64748B), modifier = Modifier.size(18.dp))
        }
      }

      // SECTION 1: SMART SYMMETRY MIRROR
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Text("🪞", fontSize = 14.sp)
          Text(
            text = "স্মার্ট সিমেট্রি মিরর টুল (Symmetry)",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF1E293B)
          )
        }
        Text(
          text = "পোর্ট্রেট বা মুখাবয়ব আঁকার সময় এক পাশে চোখ/নাক আঁকলে স্বয়ংক্রিয়ভাবে অপর পাশে সমান নিখুঁত স্ট্রোক পড়বে।",
          fontSize = 10.5.sp,
          color = Color(0xFF64748B),
          lineHeight = 14.sp
        )

        Spacer(modifier = Modifier.height(2.dp))

        // Symmetry Options Grid / List
        SymmetryMode.values().forEach { mode ->
          val isSelected = mode == currentSymmetry
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(8.dp))
              .background(if (isSelected) Color(0xFFE0F2FE) else Color(0xFFF8FAFC))
              .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) Color(0xFF0284C7) else Color(0xFFE2E8F0),
                shape = RoundedCornerShape(8.dp)
              )
              .clickable { onSelectSymmetry(mode) }
              .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Text(mode.icon, fontSize = 15.sp)
              Column {
                Text(
                  text = mode.displayName,
                  fontSize = 11.5.sp,
                  fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                  color = if (isSelected) Color(0xFF0369A1) else Color(0xFF334155)
                )
                Text(
                  text = mode.description,
                  fontSize = 9.sp,
                  color = if (isSelected) Color(0xFF0284C7) else Color(0xFF94A3B8)
                )
              }
            }

            Box(
              modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(if (isSelected) Color(0xFF0284C7) else Color.Transparent)
                .border(1.5.dp, if (isSelected) Color(0xFF0284C7) else Color(0xFFCBD5E1), CircleShape),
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

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(1.dp)
          .background(Color(0xFFE2E8F0))
      )

      // SECTION 2: SMOOTH STROKE STABILIZER / STREAMLINE
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Icon(Icons.Default.Gesture, contentDescription = null, tint = Color(0xFF16A34A), modifier = Modifier.size(16.dp))
          Text(
            text = "স্ট্রোক স্ট্যাবিলাইজার / লেজি-ব্রাশ (Streamline)",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF1E293B)
          )
        }
        Text(
          text = "আঙুল বা স্টাইলাসের কাঁপুনি দূর করে প্রো ডিজিটাল ড্রয়িং ট্যাবলেটের মতো মাখনের মতো মসৃণ কার্ভ তৈরি করে।",
          fontSize = 10.5.sp,
          color = Color(0xFF64748B),
          lineHeight = 14.sp
        )

        Spacer(modifier = Modifier.height(2.dp))

        // Stabilizer Levels
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          StabilizerStrength.values().forEach { stab ->
            val isSelected = stab == currentStabilizer
            Box(
              modifier = Modifier
                .weight(1f)
                .height(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (isSelected) Color(0xFFDCFCE7) else Color(0xFFF8FAFC))
                .border(
                  width = if (isSelected) 1.5.dp else 1.dp,
                  color = if (isSelected) Color(0xFF16A34A) else Color(0xFFE2E8F0),
                  shape = RoundedCornerShape(8.dp)
                )
                .clickable { onSelectStabilizer(stab) }
                .padding(horizontal = 4.dp, vertical = 4.dp),
              contentAlignment = Alignment.Center
            ) {
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                  text = when (stab) {
                    StabilizerStrength.OFF -> "অফ"
                    StabilizerStrength.LIGHT -> "হালকা"
                    StabilizerStrength.SMOOTH -> "মাখন"
                    StabilizerStrength.STREAMLINE -> "স্ট্রিমলাইন"
                  },
                  fontSize = 10.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (isSelected) Color(0xFF15803D) else Color(0xFF334155)
                )
                Text(
                  text = "${stab.levelPercent}%",
                  fontSize = 8.5.sp,
                  color = if (isSelected) Color(0xFF16A34A) else Color(0xFF94A3B8)
                )
              }
            }
          }
        }
      }
    }
  }
}
