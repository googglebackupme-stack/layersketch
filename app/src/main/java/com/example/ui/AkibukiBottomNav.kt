package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.HindSiliguri

enum class AppDestination {
  HOME,
  DRAW,
  CREATOR
}

private data class NavItemSpec(
  val id: String,
  val label: String,
  val description: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val isSelected: Boolean,
  val onClick: () -> Unit
)

/**
 * Shared 4-item bottom navigation bar used on Home (light) and Creator (dark).
 * Maintains >= 48dp touch targets, Bangla content descriptions, and color + pill/bold selected states.
 */
@Composable
fun AkibukiBottomNav(
  currentDestination: AppDestination,
  isDark: Boolean,
  onSelectHome: () -> Unit,
  onSelectDraw: () -> Unit,
  onSelectCreator: () -> Unit,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier
) {
  val bgColor = if (isDark) AkibukiColors.DarkSurface else AkibukiColors.LightSurface
  val dividerColor = if (isDark) AkibukiColors.DarkBorder else AkibukiColors.LightBorder
  val activePill = if (isDark) AkibukiColors.DarkAmberContainer else AkibukiColors.LightPrimaryContainer
  val activeTint = if (isDark) AkibukiColors.DarkAmber else AkibukiColors.LightPrimary
  val inactiveTint = if (isDark) AkibukiColors.DarkSecondary else AkibukiColors.LightSecondary

  val items = listOf(
    NavItemSpec(
      id = "nav_home",
      label = "হোম",
      description = "হোম পর্দায় যান",
      selectedIcon = Icons.Filled.Home,
      unselectedIcon = Icons.Outlined.Home,
      isSelected = currentDestination == AppDestination.HOME,
      onClick = onSelectHome
    ),
    NavItemSpec(
      id = "nav_draw",
      label = "আঁকা",
      description = "আঁকার ক্যানভাসে যান",
      selectedIcon = Icons.Filled.Brush,
      unselectedIcon = Icons.Outlined.Brush,
      isSelected = currentDestination == AppDestination.DRAW,
      onClick = onSelectDraw
    ),
    NavItemSpec(
      id = "nav_creator",
      label = "ভিডিও",
      description = "ভিডিও তৈরি পর্দায় যান",
      selectedIcon = Icons.Filled.PlayCircle,
      unselectedIcon = Icons.Outlined.PlayCircle,
      isSelected = currentDestination == AppDestination.CREATOR,
      onClick = onSelectCreator
    ),
    NavItemSpec(
      id = "nav_settings",
      label = "সেটিংস",
      description = "সেটিংস খুলুন",
      selectedIcon = Icons.Filled.Settings,
      unselectedIcon = Icons.Outlined.Settings,
      isSelected = false,
      onClick = onOpenSettings
    )
  )

  Surface(
    modifier = modifier.fillMaxWidth(),
    color = bgColor,
    shadowElevation = if (isDark) 0.dp else 4.dp
  ) {
    Column(modifier = Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars)) {
      HorizontalDivider(thickness = 1.dp, color = dividerColor)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
      ) {
        items.forEach { item ->
          Column(
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(16.dp))
              .clickable(
                role = Role.Tab,
                onClick = item.onClick
              )
              .padding(vertical = 4.dp)
              .testTag(item.id),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
          ) {
            Box(
              modifier = Modifier
                .width(56.dp)
                .height(32.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (item.isSelected) activePill else Color.Transparent),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = if (item.isSelected) item.selectedIcon else item.unselectedIcon,
                contentDescription = item.description,
                tint = if (item.isSelected) activeTint else inactiveTint,
                modifier = Modifier.size(22.dp)
              )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = item.label,
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              fontWeight = if (item.isSelected) FontWeight.Bold else FontWeight.Medium,
              color = if (item.isSelected) activeTint else inactiveTint,
              maxLines = 1
            )
            if (item.isSelected && isDark) {
              Spacer(modifier = Modifier.height(2.dp))
              Box(
                modifier = Modifier
                  .width(16.dp)
                  .height(3.dp)
                  .clip(RoundedCornerShape(2.dp))
                  .background(activeTint)
              )
            }
          }
        }
      }
    }
  }
}
