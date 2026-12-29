package com.example.ui

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.export.ExportUiState
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri
import kotlin.math.roundToInt

/**
 * Slim, non-blocking top bar pinned above Home, Draw, and Creator screens.
 * Driven directly by VideoExportService's StateFlow via ExportJobManager.
 */
@Composable
fun GlobalExportProgressBar(
  state: ExportUiState,
  isDarkSurface: Boolean,
  onOpenCreator: () -> Unit,
  onCancel: () -> Unit,
  onShare: (Uri, String) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier
) {
  val bgColor = if (isDarkSurface) AkibukiColors.DarkSurface else AkibukiColors.LightSurface
  val borderColor = if (isDarkSurface) AkibukiColors.DarkBorder else AkibukiColors.LightBorder
  val textPrimary = if (isDarkSurface) AkibukiColors.DarkText else AkibukiColors.LightInk
  val textSecondary = if (isDarkSurface) AkibukiColors.DarkSecondary else AkibukiColors.LightSecondary
  val accentColor = if (isDarkSurface) AkibukiColors.DarkAmber else AkibukiColors.LightAmber
  val primaryGreen = if (isDarkSurface) AkibukiColors.DarkPrimary else AkibukiColors.LightPrimary
  val trackColor = if (isDarkSurface) AkibukiColors.DarkSurfaceElevated else AkibukiColors.LightSurfaceSoft

  AnimatedVisibility(
    visible = state !is ExportUiState.Idle,
    enter = expandVertically() + fadeIn(),
    exit = shrinkVertically() + fadeOut(),
    modifier = modifier
  ) {
    Surface(
      color = bgColor,
      border = BorderStroke(1.dp, borderColor),
      shape = RoundedCornerShape(14.dp),
      shadowElevation = 2.dp,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 6.dp)
        .testTag("global_export_progress_bar")
    ) {
      when (state) {
        is ExportUiState.Running -> {
          val pct = (state.progress * 100f).roundToInt().coerceIn(0, 100)
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable(onClick = onOpenCreator)
              .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Text(
                text = "ভিডিও তৈরি হচ্ছে ${toBanglaDigits(pct)}%",
                fontFamily = HindSiliguri,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              val subtitleText = state.fallbackNotice
                ?: if (state.isAutoRecovered) "আগের এক্সপোর্ট আবার শুরু হয়েছে" else null
              if (!subtitleText.isNullOrBlank()) {
                Text(
                  text = subtitleText,
                  fontFamily = HindSiliguri,
                  fontSize = 11.sp,
                  color = accentColor,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis
                )
              }
              LinearProgressIndicator(
                progress = { state.progress.coerceIn(0f, 1f) },
                color = accentColor,
                trackColor = trackColor,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(4.dp)
                  .clip(RoundedCornerShape(2.dp))
              )
            }
            TextButton(
              onClick = onCancel,
              modifier = Modifier.heightIn(min = 48.dp).testTag("global_export_cancel_btn")
            ) {
              Text(
                text = "বাতিল",
                fontFamily = HindSiliguri,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = AkibukiColors.RecordRed
              )
            }
          }
        }

        is ExportUiState.Success -> {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(start = 12.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Icon(
              imageVector = Icons.Default.CheckCircle,
              contentDescription = null,
              tint = primaryGreen,
              modifier = Modifier.size(18.dp)
            )
            Text(
              text = "ভিডিও তৈরি হয়ে গেছে",
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              color = textPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f)
            )
            TextButton(
              onClick = { onShare(state.videoUri, state.draftTitle) },
              modifier = Modifier.heightIn(min = 48.dp).testTag("global_export_share_btn")
            ) {
              Icon(
                imageVector = Icons.Default.Share,
                contentDescription = null,
                tint = primaryGreen,
                modifier = Modifier.size(16.dp)
              )
              Text(
                text = " শেয়ার",
                fontFamily = HindSiliguri,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = primaryGreen
              )
            }
            IconButton(
              onClick = onDismiss,
              modifier = Modifier.testTag("global_export_dismiss_btn")
            ) {
              Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "বন্ধ করুন",
                tint = textSecondary,
                modifier = Modifier.size(18.dp)
              )
            }
          }
        }

        is ExportUiState.Cancelled -> {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(start = 12.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              imageVector = Icons.Default.ErrorOutline,
              contentDescription = null,
              tint = accentColor,
              modifier = Modifier.size(18.dp)
            )
            Text(
              text = state.message,
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              color = textPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f)
            )
            IconButton(
              onClick = onDismiss,
              modifier = Modifier.testTag("global_export_dismiss_btn")
            ) {
              Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "বন্ধ করুন",
                tint = textSecondary,
                modifier = Modifier.size(18.dp)
              )
            }
          }
        }

        is ExportUiState.Failed -> {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(start = 12.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              imageVector = Icons.Default.ErrorOutline,
              contentDescription = null,
              tint = AkibukiColors.RecordRed,
              modifier = Modifier.size(18.dp)
            )
            Text(
              text = state.message,
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              color = textPrimary,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f)
            )
            IconButton(
              onClick = onDismiss,
              modifier = Modifier.testTag("global_export_dismiss_btn")
            ) {
              Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "বন্ধ করুন",
                tint = textSecondary,
                modifier = Modifier.size(18.dp)
              )
            }
          }
        }

        ExportUiState.Idle -> {}
      }
    }
  }
}

/**
 * Shown honestly on next app launch if the previous export was interrupted by process death.
 */
@Composable
fun InterruptedExportRecoveryDialog(
  draftTitle: String,
  canRestart: Boolean,
  onRestart: () -> Unit,
  onDismiss: () -> Unit
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = AkibukiColors.LightSurface,
    title = {
      Text(
        text = "আগের ভিডিওটি তৈরি শেষ হয়নি",
        fontFamily = HindSiliguri,
        fontSize = 17.sp,
        fontWeight = FontWeight.Bold,
        color = AkibukiColors.LightInk
      )
    },
    text = {
      Text(
        text = if (canRestart) {
          "\"$draftTitle\" ভিডিওটি তৈরি হওয়ার সময় অ্যাপ বন্ধ হয়ে গিয়েছিল। সেভ করা কপি থেকে কি আবার শুরু করবেন?"
        } else {
          "\"$draftTitle\" ভিডিওটি তৈরি হওয়ার সময় অ্যাপ বন্ধ হয়ে গিয়েছিল এবং সংরক্ষিত কপিটি পড়া যায়নি। অনুগ্রহ করে ক্রিয়েটর স্ক্রিন থেকে আবার এক্সপোর্ট করুন।"
        },
        fontFamily = HindSiliguri,
        fontSize = 14.sp,
        color = AkibukiColors.LightSecondary
      )
    },
    confirmButton = {
      if (canRestart) {
        Button(
          onClick = onRestart,
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
          shape = AkibukiRadii.Button,
          modifier = Modifier.testTag("recovery_restart_btn")
        ) {
          Text(
            text = "আবার শুরু করুন",
            fontFamily = HindSiliguri,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightSurface
          )
        }
      } else {
        Button(
          onClick = onDismiss,
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
          shape = AkibukiRadii.Button
        ) {
          Text(
            text = "ঠিক আছে",
            fontFamily = HindSiliguri,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightSurface
          )
        }
      }
    },
    dismissButton = {
      if (canRestart) {
        TextButton(
          onClick = onDismiss,
          modifier = Modifier.testTag("recovery_dismiss_btn")
        ) {
          Text(
            text = "বাদ দিন",
            fontFamily = HindSiliguri,
            fontSize = 13.sp,
            color = AkibukiColors.LightInk
          )
        }
      }
    }
  )
}
