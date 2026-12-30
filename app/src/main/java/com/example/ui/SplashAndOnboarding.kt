package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppDatabase
import com.example.data.StudioPreferences
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Wraps the main app screen with a lightweight warm-cream splash overlay and a
 * one-time 3-step Bangla onboarding shown only to brand-new users (0 saved drafts).
 */
@Composable
fun AkibukiLaunchHost(
  content: @Composable () -> Unit
) {
  val context = LocalContext.current
  var showSplash by rememberSaveable { mutableStateOf(true) }
  var showOnboarding by rememberSaveable { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    if (!showSplash) return@LaunchedEffect
    val shouldOnboard = withContext(Dispatchers.IO) {
      try {
        if (StudioPreferences.hasCompletedOnboarding(context)) {
          false
        } else {
          val existingDrafts = AppDatabase.getInstance(context)
            .draftDao()
            .observeAllDrafts()
            .first()
          if (existingDrafts.isNotEmpty()) {
            // Existing user upgrading: never interrupt them with onboarding.
            StudioPreferences.setOnboardingCompleted(context, true)
            false
          } else {
            true
          }
        }
      } catch (_: Exception) {
        false
      }
    }
    delay(820L)
    showOnboarding = shouldOnboard
    showSplash = false
  }

  Box(modifier = Modifier.fillMaxSize()) {
    content()

    AnimatedVisibility(
      visible = showOnboarding && !showSplash,
      enter = fadeIn(animationSpec = tween(260)),
      exit = fadeOut(animationSpec = tween(240))
    ) {
      AkibukiOnboardingScreen(
        onFinish = {
          StudioPreferences.setOnboardingCompleted(context, true)
          showOnboarding = false
        }
      )
    }

    AnimatedVisibility(
      visible = showSplash,
      enter = fadeIn(animationSpec = tween(0)),
      exit = fadeOut(animationSpec = tween(300))
    ) {
      AkibukiSplashOverlay()
    }
  }
}

@Composable
private fun AkibukiSplashOverlay() {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(AkibukiColors.LightBackground)
      .testTag("akibuki_splash_screen"),
    contentAlignment = Alignment.Center
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.padding(horizontal = 32.dp)
    ) {
      Image(
        painter = painterResource(id = R.drawable.logo_akibuki_green),
        contentDescription = stringResource(id = R.string.app_name),
        contentScale = ContentScale.Fit,
        modifier = Modifier
          .fillMaxWidth(0.62f)
          .widthIn(max = 240.dp)
      )
      Text(
        text = "আঁকা, বোর্ড ক্লাস ও ভিডিও",
        fontFamily = HindSiliguri,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        color = AkibukiColors.LightSecondary,
        textAlign = TextAlign.Center
      )
    }
  }
}

private data class OnboardingSlide(
  val stepLabel: String,
  val title: String,
  val subtitle: String,
  val icon: ImageVector,
  val iconTint: Color,
  val badgeBg: Color
)

@Composable
private fun AkibukiOnboardingScreen(
  onFinish: () -> Unit
) {
  val slides = remember {
    listOf(
      OnboardingSlide(
        stepLabel = "১ / ৩",
        title = "আঁকুন ও রেকর্ড করুন",
        subtitle = "পছন্দের ব্রাশ ও লেয়ার নিয়ে আঁকুন — প্রতিটি স্ট্রোক স্বয়ংক্রিয়ভাবে রেকর্ড থাকবে।",
        icon = Icons.Default.Brush,
        iconTint = AkibukiColors.LightPrimary,
        badgeBg = AkibukiColors.LightPrimaryContainer
      ),
      OnboardingSlide(
        stepLabel = "২ / ৩",
        title = "বোর্ড ক্লাসে হাতে লিখে নিজের গলায় শেখান",
        subtitle = "চকবোর্ড বা সাদাবোর্ডে পেজ করে লিখুন, নিজের কণ্ঠ ও সাবটাইটেল যুক্ত করুন।",
        icon = Icons.Default.School,
        iconTint = AkibukiColors.LightAmber,
        badgeBg = AkibukiColors.LightAmberContainer
      ),
      OnboardingSlide(
        stepLabel = "৩ / ৩",
        title = "ভিডিও এক্সপোর্ট করে পোস্ট করুন",
        subtitle = "হুক, লুপ ও পোস্টের লেখা সাজিয়ে সহজেই MP4 ভিডিও তৈরি করে শেয়ার করুন।",
        icon = Icons.Default.MovieCreation,
        iconTint = AkibukiColors.LightPrimary,
        badgeBg = AkibukiColors.LightPrimaryContainer
      )
    )
  }

  val pagerState = rememberPagerState(pageCount = { slides.size })
  val scope = rememberCoroutineScope()
  val isLastPage = pagerState.currentPage == slides.lastIndex

  // Allow hardware back to return to previous slide or dismiss onboarding cleanly
  BackHandler {
    if (pagerState.currentPage > 0) {
      scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
    } else {
      onFinish()
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(AkibukiColors.LightBackground)
      .statusBarsPadding()
      .navigationBarsPadding()
      .padding(horizontal = 20.dp, vertical = 14.dp)
      .testTag("akibuki_onboarding_screen"),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    // Top bar: brand logo + skip button
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 520.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Image(
        painter = painterResource(id = R.drawable.logo_akibuki_green),
        contentDescription = stringResource(id = R.string.app_name),
        contentScale = ContentScale.Fit,
        modifier = Modifier.height(34.dp)
      )
      TextButton(
        onClick = onFinish,
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("onboarding_skip_btn")
      ) {
        Text(
          text = "এড়িয়ে যান",
          fontFamily = HindSiliguri,
          fontSize = 14.sp,
          fontWeight = FontWeight.SemiBold,
          color = AkibukiColors.LightSecondary
        )
      }
    }

    Spacer(modifier = Modifier.weight(1f))

    // 3-step pager
    HorizontalPager(
      state = pagerState,
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 520.dp)
    ) { page ->
      val slide = slides[page]
      Surface(
        shape = AkibukiRadii.Card,
        color = AkibukiColors.LightSurface,
        border = BorderStroke(1.dp, AkibukiColors.LightBorder),
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 4.dp)
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 34.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(10.dp))
              .background(AkibukiColors.LightSurfaceSoft)
              .padding(horizontal = 12.dp, vertical = 4.dp)
          ) {
            Text(
              text = slide.stepLabel,
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightSecondary
            )
          }
          Box(
            modifier = Modifier
              .size(88.dp)
              .clip(CircleShape)
              .background(slide.badgeBg),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = slide.icon,
              contentDescription = null,
              tint = slide.iconTint,
              modifier = Modifier.size(42.dp)
            )
          }
          Text(
            text = slide.title,
            fontFamily = HindSiliguri,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightInk,
            textAlign = TextAlign.Center,
            lineHeight = 29.sp
          )
          Text(
            text = slide.subtitle,
            fontFamily = HindSiliguri,
            fontSize = 14.sp,
            color = AkibukiColors.LightSecondary,
            textAlign = TextAlign.Center,
            lineHeight = 22.sp
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(24.dp))

    // Dot indicators
    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      repeat(slides.size) { index ->
        val selected = pagerState.currentPage == index
        Box(
          modifier = Modifier
            .height(8.dp)
            .width(if (selected) 26.dp else 8.dp)
            .clip(CircleShape)
            .background(if (selected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder)
        )
      }
    }

    Spacer(modifier = Modifier.weight(1f))

    // Primary button ("পরবর্তী" / "শুরু করুন")
    Button(
      onClick = {
        if (isLastPage) {
          onFinish()
        } else {
          scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
        }
      },
      shape = AkibukiRadii.Button,
      colors = ButtonDefaults.buttonColors(
        containerColor = AkibukiColors.LightPrimary,
        contentColor = Color.White
      ),
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 520.dp)
        .heightIn(min = 54.dp)
        .testTag(if (isLastPage) "onboarding_start_btn" else "onboarding_next_btn")
    ) {
      Text(
        text = if (isLastPage) "শুরু করুন" else "পরবর্তী",
        fontFamily = HindSiliguri,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold
      )
      if (!isLastPage) {
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowForward,
          contentDescription = null,
          modifier = Modifier.size(18.dp)
        )
      }
    }

    Spacer(modifier = Modifier.height(8.dp))
  }
}
