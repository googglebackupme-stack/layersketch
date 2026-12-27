package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

/**
 * Bundled Hind Siliguri font family for all Bangla UI text.
 * Type scale: screen title 24sp bold, section title 17sp bold, body 14sp, label 12sp, caption 11sp.
 * Nothing in the UI may be smaller than 11sp.
 */
val HindSiliguri = FontFamily(
  Font(R.font.hind_siliguri, FontWeight.Normal),
  Font(R.font.hind_siliguri, FontWeight.Medium),
  Font(R.font.hind_siliguri, FontWeight.SemiBold),
  Font(R.font.hind_siliguri, FontWeight.Bold)
)

object AkibukiType {
  val ScreenTitle = TextStyle(
    fontFamily = HindSiliguri,
    fontWeight = FontWeight.Bold,
    fontSize = 24.sp,
    lineHeight = 32.sp
  )
  val SectionTitle = TextStyle(
    fontFamily = HindSiliguri,
    fontWeight = FontWeight.Bold,
    fontSize = 17.sp,
    lineHeight = 24.sp
  )
  val Body = TextStyle(
    fontFamily = HindSiliguri,
    fontWeight = FontWeight.Normal,
    fontSize = 14.sp,
    lineHeight = 20.sp
  )
  val BodyMedium = TextStyle(
    fontFamily = HindSiliguri,
    fontWeight = FontWeight.Medium,
    fontSize = 14.sp,
    lineHeight = 20.sp
  )
  val Label = TextStyle(
    fontFamily = HindSiliguri,
    fontWeight = FontWeight.Medium,
    fontSize = 12.sp,
    lineHeight = 16.sp
  )
  val LabelBold = TextStyle(
    fontFamily = HindSiliguri,
    fontWeight = FontWeight.Bold,
    fontSize = 12.sp,
    lineHeight = 16.sp
  )
  val Caption = TextStyle(
    fontFamily = HindSiliguri,
    fontWeight = FontWeight.Normal,
    fontSize = 11.sp,
    lineHeight = 14.sp
  )
}

val Typography = Typography(
  headlineSmall = AkibukiType.ScreenTitle,
  titleLarge = AkibukiType.ScreenTitle,
  titleMedium = AkibukiType.SectionTitle,
  titleSmall = AkibukiType.BodyMedium,
  bodyLarge = AkibukiType.Body,
  bodyMedium = AkibukiType.Body,
  bodySmall = AkibukiType.Label,
  labelLarge = AkibukiType.BodyMedium,
  labelMedium = AkibukiType.Label,
  labelSmall = AkibukiType.Caption
)
