package com.example.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.PostCategory
import com.example.model.PostTextField
import com.example.model.PostTextGenerator
import com.example.model.PostTextPackState
import com.example.model.ThumbnailPosition
import com.example.model.ThumbnailStyle
import com.example.model.ThumbnailTextConfig
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri

/**
 * Offline Bangla post-text pack generator placed inside the existing "পোস্টের লেখা" tab.
 * Includes manual-edit overwrite confirmation, per-field copy, copy-all, and variation cycling.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PostTextGeneratorCard(
  state: PostTextPackState,
  onStateChange: (PostTextPackState) -> Unit,
  onApplyThumbnailText: (String) -> Unit
) {
  val context = LocalContext.current
  @Suppress("DEPRECATION")
  val clipboard = LocalClipboardManager.current
  var showOverwriteConfirm by remember { mutableStateOf(false) }

  val runGenerate: (Int) -> Unit = { nextIdx ->
    val generated = PostTextGenerator.generate(
      topicInput = state.topic,
      category = state.category,
      variationIndex = nextIdx
    )
    onStateChange(generated)
  }

  val requestGenerate: () -> Unit = {
    val nextIdx = if (state.hasGeneratedContent) {
      (state.variationIndex + 1) % PostTextGenerator.VARIATIONS_PER_CATEGORY
    } else {
      state.variationIndex
    }
    if (state.hasManualEdits) {
      showOverwriteConfirm = true
    } else {
      runGenerate(nextIdx)
    }
  }

  val copyText: (String, String) -> Unit = { label, text ->
    if (text.isNotBlank()) {
      clipboard.setText(AnnotatedString(text))
      Toast.makeText(context, "$label কপি হয়েছে", Toast.LENGTH_SHORT).show()
    }
  }

  DarkCard {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Icon(
          imageVector = Icons.Default.AutoAwesome,
          contentDescription = null,
          tint = AkibukiColors.DarkAmber,
          modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "পোস্টের লেখা জেনারেটর",
            fontFamily = HindSiliguri,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.DarkText
          )
          Text(
            text = "অফলাইনে ফেসবুক ও ইউটিউবের লেখা তৈরি করুন",
            fontFamily = HindSiliguri,
            fontSize = 11.sp,
            color = AkibukiColors.DarkSecondary
          )
        }
      }

      // Required Input 1: Topic
      Text(
        text = "বিষয়",
        fontFamily = HindSiliguri,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = AkibukiColors.DarkSecondary
      )
      OutlinedTextField(
        value = state.topic,
        onValueChange = { onStateChange(state.copy(topic = it)) },
        singleLine = true,
        placeholder = {
          Text(
            text = "যেমন: আরবি ক্যালিগ্রাফিতে বিসমিল্লাহ",
            fontFamily = HindSiliguri,
            fontSize = 13.sp,
            color = AkibukiColors.DarkSecondary
          )
        },
        colors = postFieldColors(),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("post_gen_topic_input")
      )

      // Required Input 2: Category Chips
      Text(
        text = "ধরন",
        fontFamily = HindSiliguri,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = AkibukiColors.DarkSecondary
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        PostCategory.values().forEach { cat ->
          val selected = state.category == cat
          Surface(
            onClick = { onStateChange(state.copy(category = cat)) },
            shape = RoundedCornerShape(12.dp),
            color = if (selected) AkibukiColors.DarkAmberContainer else AkibukiColors.DarkSurfaceElevated,
            border = BorderStroke(1.dp, if (selected) AkibukiColors.DarkAmber else AkibukiColors.DarkBorder),
            modifier = Modifier.heightIn(min = 48.dp).testTag("post_gen_cat_${cat.id}")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              if (selected) {
                Icon(
                  imageVector = Icons.Default.Check,
                  contentDescription = null,
                  tint = AkibukiColors.DarkAmber,
                  modifier = Modifier.size(14.dp)
                )
              }
              Text(
                text = cat.label,
                fontFamily = HindSiliguri,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) AkibukiColors.DarkAmber else AkibukiColors.DarkText
              )
            }
          }
        }
      }

      // Generate / Regenerate Button
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Button(
          onClick = requestGenerate,
          shape = AkibukiRadii.Button,
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.DarkPrimary),
          modifier = Modifier.weight(1f).height(48.dp).testTag("post_gen_create_btn")
        ) {
          Icon(
            imageVector = Icons.Default.Refresh,
            contentDescription = null,
            tint = AkibukiColors.DarkBackground,
            modifier = Modifier.size(18.dp)
          )
          Spacer(Modifier.width(6.dp))
          Text(
            text = if (state.hasGeneratedContent) "আরেকটা বানান" else "লেখা বানান",
            fontFamily = HindSiliguri,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.DarkBackground
          )
        }

        if (state.hasGeneratedContent) {
          OutlinedButton(
            onClick = { copyText("সব লেখা", state.toCombinedCopyText()) },
            shape = AkibukiRadii.Button,
            border = BorderStroke(1.dp, AkibukiColors.DarkAmber),
            modifier = Modifier.height(48.dp).testTag("post_gen_copy_all_btn")
          ) {
            Icon(
              imageVector = Icons.Default.ContentCopy,
              contentDescription = null,
              tint = AkibukiColors.DarkAmber,
              modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
              text = "সব কপি করুন",
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.DarkAmber
            )
          }
        }
      }

      if (state.hasGeneratedContent) {
        HorizontalDivider(color = AkibukiColors.DarkBorder)

        GeneratedOutputBox(
          label = "ফেসবুক ক্যাপশন",
          value = state.facebookCaption,
          minLines = 3,
          testTag = "post_out_fb_caption",
          onValueChange = {
            onStateChange(
              state.copy(
                facebookCaption = it,
                dirtyFields = state.dirtyFields + PostTextField.FACEBOOK_CAPTION
              )
            )
          },
          onCopy = { copyText("ফেসবুক ক্যাপশন", state.facebookCaption) }
        )

        GeneratedOutputBox(
          label = "ইউটিউব টাইটেল (${toBanglaDigits(state.youtubeTitle.length)}/১০০)",
          value = state.youtubeTitle,
          minLines = 1,
          testTag = "post_out_yt_title",
          onValueChange = {
            onStateChange(
              state.copy(
                youtubeTitle = it.take(100),
                dirtyFields = state.dirtyFields + PostTextField.YOUTUBE_TITLE
              )
            )
          },
          onCopy = { copyText("ইউটিউব টাইটেল", state.youtubeTitle) }
        )

        GeneratedOutputBox(
          label = "ইউটিউব বিবরণ",
          value = state.youtubeDescription,
          minLines = 3,
          testTag = "post_out_yt_desc",
          onValueChange = {
            onStateChange(
              state.copy(
                youtubeDescription = it,
                dirtyFields = state.dirtyFields + PostTextField.YOUTUBE_DESCRIPTION
              )
            )
          },
          onCopy = { copyText("ইউটিউব বিবরণ", state.youtubeDescription) }
        )

        GeneratedOutputBox(
          label = "ইউটিউব ট্যাগ",
          value = state.youtubeTags,
          minLines = 2,
          testTag = "post_out_yt_tags",
          onValueChange = {
            onStateChange(
              state.copy(
                youtubeTags = it,
                dirtyFields = state.dirtyFields + PostTextField.YOUTUBE_TAGS
              )
            )
          },
          onCopy = { copyText("ইউটিউব ট্যাগ", state.youtubeTags) }
        )

        GeneratedOutputBox(
          label = "পিন করা কমেন্ট",
          value = state.pinnedComment,
          minLines = 1,
          testTag = "post_out_pinned_comment",
          onValueChange = {
            onStateChange(
              state.copy(
                pinnedComment = it,
                dirtyFields = state.dirtyFields + PostTextField.PINNED_COMMENT
              )
            )
          },
          onCopy = { copyText("পিন করা কমেন্ট", state.pinnedComment) }
        )

        GeneratedOutputBox(
          label = "থাম্বনেইলের লেখা (৩–৫ শব্দ)",
          value = state.thumbnailText,
          minLines = 1,
          testTag = "post_out_thumb_text",
          onValueChange = {
            onStateChange(
              state.copy(
                thumbnailText = it,
                dirtyFields = state.dirtyFields + PostTextField.THUMBNAIL_TEXT
              )
            )
          },
          onCopy = { copyText("থাম্বনেইলের লেখা", state.thumbnailText) }
        )

        TextButton(
          onClick = { onApplyThumbnailText(state.thumbnailText.trim()) },
          modifier = Modifier.heightIn(min = 48.dp).testTag("post_apply_thumb_text_btn")
        ) {
          Icon(
            imageVector = Icons.Default.Image,
            contentDescription = null,
            tint = AkibukiColors.DarkPrimary,
            modifier = Modifier.size(16.dp)
          )
          Spacer(Modifier.width(6.dp))
          Text(
            text = "এই লেখা থাম্বনেইল কভারে বসান",
            fontFamily = HindSiliguri,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.DarkPrimary
          )
        }
      }
    }
  }

  if (showOverwriteConfirm) {
    AlertDialog(
      onDismissRequest = { showOverwriteConfirm = false },
      containerColor = AkibukiColors.DarkSurface,
      title = {
        Text(
          text = "আপনি নিজে লেখা বদলেছেন",
          fontFamily = HindSiliguri,
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.DarkText
        )
      },
      text = {
        Text(
          text = "নতুন লেখা বানালে আপনার নিজের সম্পাদনা করা অংশগুলো বদলে যাবে। তবুও কি নতুন করে বানাবেন?",
          fontFamily = HindSiliguri,
          fontSize = 14.sp,
          color = AkibukiColors.DarkSecondary
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showOverwriteConfirm = false
            val nextIdx = (state.variationIndex + 1) % PostTextGenerator.VARIATIONS_PER_CATEGORY
            runGenerate(nextIdx)
          },
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.DarkAmber),
          shape = AkibukiRadii.Button
        ) {
          Text(
            text = "হ্যাঁ, বদলে দিন",
            fontFamily = HindSiliguri,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.DarkBackground
          )
        }
      },
      dismissButton = {
        TextButton(onClick = { showOverwriteConfirm = false }) {
          Text(
            text = "থাকুক",
            fontFamily = HindSiliguri,
            fontSize = 13.sp,
            color = AkibukiColors.DarkText
          )
        }
      }
    )
  }
}

@Composable
private fun GeneratedOutputBox(
  label: String,
  value: String,
  minLines: Int,
  testTag: String,
  onValueChange: (String) -> Unit,
  onCopy: () -> Unit
) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Text(
        text = label,
        fontFamily = HindSiliguri,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = AkibukiColors.DarkText
      )
      TextButton(
        onClick = onCopy,
        modifier = Modifier.heightIn(min = 48.dp).testTag("${testTag}_copy_btn")
      ) {
        Icon(
          imageVector = Icons.Default.ContentCopy,
          contentDescription = "কপি",
          tint = AkibukiColors.DarkAmber,
          modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
          text = "কপি",
          fontFamily = HindSiliguri,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.DarkAmber
        )
      }
    }
    OutlinedTextField(
      value = value,
      onValueChange = onValueChange,
      minLines = minLines,
      maxLines = if (minLines == 1) 2 else 6,
      colors = postFieldColors(),
      shape = RoundedCornerShape(12.dp),
      modifier = Modifier.fillMaxWidth().testTag(testTag)
    )
  }
}

/**
 * Thumbnail cover text overlay controls extending the existing cover-thumbnail export.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThumbnailOverlayCard(
  config: ThumbnailTextConfig,
  onConfigChange: (ThumbnailTextConfig) -> Unit,
  isSavingCover: Boolean,
  onSaveCoverClick: () -> Unit
) {
  DarkCard {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "থাম্বনেইল কভারের লেখা",
            fontFamily = HindSiliguri,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.DarkText
          )
          Text(
            text = "শেষ ছবির ওপর বড় বাংলা লেখা বসাবে",
            fontFamily = HindSiliguri,
            fontSize = 11.sp,
            color = AkibukiColors.DarkSecondary
          )
        }
        Switch(
          checked = config.enabled,
          onCheckedChange = { onConfigChange(config.copy(enabled = it)) },
          colors = SwitchDefaults.colors(
            checkedThumbColor = AkibukiColors.DarkBackground,
            checkedTrackColor = AkibukiColors.DarkAmber,
            uncheckedThumbColor = AkibukiColors.DarkSecondary,
            uncheckedTrackColor = AkibukiColors.DarkSurfaceElevated
          ),
          modifier = Modifier.testTag("thumb_text_enable_switch")
        )
      }

      if (config.enabled) {
        OutlinedTextField(
          value = config.text,
          onValueChange = { onConfigChange(config.copy(text = it)) },
          singleLine = true,
          placeholder = {
            Text(
              text = "৩–৫ বড় শব্দ লিখুন",
              fontFamily = HindSiliguri,
              fontSize = 13.sp,
              color = AkibukiColors.DarkSecondary
            )
          },
          colors = postFieldColors(),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("thumb_text_input")
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = "অবস্থান",
              fontFamily = HindSiliguri,
              fontSize = 11.sp,
              color = AkibukiColors.DarkSecondary
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              ThumbnailPosition.values().forEach { pos ->
                val selected = config.position == pos
                Surface(
                  onClick = { onConfigChange(config.copy(position = pos)) },
                  shape = RoundedCornerShape(10.dp),
                  color = if (selected) AkibukiColors.DarkPrimaryContainer else AkibukiColors.DarkSurfaceElevated,
                  border = BorderStroke(1.dp, if (selected) AkibukiColors.DarkPrimary else AkibukiColors.DarkBorder),
                  modifier = Modifier.heightIn(min = 48.dp).testTag("thumb_pos_${pos.name.lowercase()}")
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Text(
                      text = pos.label,
                      fontFamily = HindSiliguri,
                      fontSize = 12.sp,
                      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                      color = if (selected) AkibukiColors.DarkPrimary else AkibukiColors.DarkText
                    )
                  }
                }
              }
            }
          }

          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = "রঙের ধরন",
              fontFamily = HindSiliguri,
              fontSize = 11.sp,
              color = AkibukiColors.DarkSecondary
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              ThumbnailStyle.values().forEach { st ->
                val selected = config.style == st
                Surface(
                  onClick = { onConfigChange(config.copy(style = st)) },
                  shape = RoundedCornerShape(10.dp),
                  color = if (selected) AkibukiColors.DarkAmberContainer else AkibukiColors.DarkSurfaceElevated,
                  border = BorderStroke(1.dp, if (selected) AkibukiColors.DarkAmber else AkibukiColors.DarkBorder),
                  modifier = Modifier.heightIn(min = 48.dp).testTag("thumb_style_${st.name.lowercase()}")
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Text(
                      text = st.label,
                      fontFamily = HindSiliguri,
                      fontSize = 12.sp,
                      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                      color = if (selected) AkibukiColors.DarkAmber else AkibukiColors.DarkText
                    )
                  }
                }
              }
            }
          }
        }

        Button(
          onClick = onSaveCoverClick,
          enabled = !isSavingCover,
          shape = AkibukiRadii.Button,
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.DarkAmber),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("thumb_save_png_btn")
        ) {
          if (isSavingCover) {
            CircularProgressIndicator(
              color = AkibukiColors.DarkBackground,
              strokeWidth = 2.dp,
              modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text = "সেভ হচ্ছে...",
              fontFamily = HindSiliguri,
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.DarkBackground
            )
          } else {
            Icon(
              imageVector = Icons.Default.Image,
              contentDescription = null,
              tint = AkibukiColors.DarkBackground,
              modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text = "কভার PNG সেভ করুন",
              fontFamily = HindSiliguri,
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.DarkBackground
            )
          }
        }
      }
    }
  }
}

@Composable
private fun postFieldColors() = OutlinedTextFieldDefaults.colors(
  focusedTextColor = AkibukiColors.DarkText,
  unfocusedTextColor = AkibukiColors.DarkText,
  focusedBorderColor = AkibukiColors.DarkAmber,
  unfocusedBorderColor = AkibukiColors.DarkBorder,
  focusedContainerColor = AkibukiColors.DarkSurfaceElevated,
  unfocusedContainerColor = AkibukiColors.DarkSurfaceElevated,
  cursorColor = AkibukiColors.DarkAmber
)
