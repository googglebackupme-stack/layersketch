package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Centralized "আঁকিবুঁকি" design system color tokens.
 * - Light surfaces: Home, Drawing canvas, and Light bottom sheets.
 * - Dark surfaces: Creator Studio ("ভিডিও") screen only.
 * - Red is reserved strictly for the record button and destructive actions.
 */
object AkibukiColors {
  // Brand & Semantic (Light)
  val LightBackground = Color(0xFFFAF6EF)
  val LightSurface = Color(0xFFFFFFFF)
  val LightSurfaceSoft = Color(0xFFF3EEE3)
  val LightBorder = Color(0xFFE5DDD0)
  val LightInk = Color(0xFF17352B)
  val LightSecondary = Color(0xFF6B7A72)
  val LightPrimary = Color(0xFF0E6B4F)
  val LightPrimaryDark = Color(0xFF0A523C)
  val LightPrimaryContainer = Color(0xFFE1F2EC)
  val LightAmber = Color(0xFFD97706)
  val LightAmberContainer = Color(0xFFFEF3E2)

  // Brand & Semantic (Dark — Creator Studio only)
  val DarkBackground = Color(0xFF101410)
  val DarkSurface = Color(0xFF1B211C)
  val DarkSurfaceElevated = Color(0xFF232B24)
  val DarkBorder = Color(0xFF2D362E)
  val DarkText = Color(0xFFF3EFE6)
  val DarkSecondary = Color(0xFFA8B3A6)
  val DarkPrimary = Color(0xFF2FA37C)
  val DarkPrimaryContainer = Color(0xFF18362B)
  val DarkAmber = Color(0xFFF59E0B)
  val DarkAmberContainer = Color(0xFF332612)

  // Strictly reserved for Record button and destructive actions
  val RecordRed = Color(0xFFDC2626)
  val RecordRedContainer = Color(0xFFFEE2E2)
  val RecordRedDarkContainer = Color(0xFF3B1515)
}

object AkibukiRadii {
  val Card = RoundedCornerShape(20.dp)
  val Button = RoundedCornerShape(16.dp)
  val Dock = RoundedCornerShape(24.dp)
  val SheetTop = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
  val Chip = RoundedCornerShape(12.dp)
}

// Legacy aliases mapped cleanly into the new palette so untouched code compiles seamlessly.
val StudioDark = AkibukiColors.DarkBackground
val StudioSecondary = AkibukiColors.DarkSurface
val StudioTertiary = AkibukiColors.DarkSurfaceElevated
val StudioAccentCyan = AkibukiColors.DarkPrimary
val StudioAccentBlue = AkibukiColors.LightPrimary
val StudioRecRed = AkibukiColors.RecordRed
val StudioTextPrimary = AkibukiColors.DarkText
val StudioTextSecondary = AkibukiColors.DarkSecondary
