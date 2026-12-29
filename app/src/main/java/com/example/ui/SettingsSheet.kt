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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Texture
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri

/**
 * Light cream Settings modal bottom sheet for the "সেটিংস" destination.
 * Exposes real existing preferences without any placeholder/unimplemented controls.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
  isLiveSoundEnabled: Boolean,
  currentCanvasSummary: String,
  draftsCount: Int,
  exportedVideosCount: Int,
  onToggleLiveSound: (Boolean) -> Unit,
  onOpenDrafts: () -> Unit,
  onOpenPaperSettings: () -> Unit,
  onOpenCreator: () -> Unit,
  onDismiss: () -> Unit,
  // Phase 3C: Gestures, UI customization & settings backup/restore
  gestureSettings: com.example.model.GestureSettings = com.example.model.GestureSettings(),
  onUpdateGestureSettings: (com.example.model.GestureSettings) -> Unit = {},
  uiCustomization: com.example.model.UiCustomizationSettings = com.example.model.UiCustomizationSettings(),
  onUpdateUiCustomization: (com.example.model.UiCustomizationSettings) -> Unit = {},
  onAfterSettingsRestored: () -> Unit = {}
) {
  val context = androidx.compose.ui.platform.LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var backupPreview by androidx.compose.runtime.remember {
    androidx.compose.runtime.mutableStateOf<Pair<com.example.data.SettingsBackupPayload, com.example.model.BackupPreviewSummary>?>(null)
  }
  var backupMergeMode by androidx.compose.runtime.remember {
    androidx.compose.runtime.mutableStateOf(com.example.model.BackupMergeMode.MERGE)
  }
  var backupError by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }

  val exportBackupLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
    contract = androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")
  ) { uri ->
    if (uri != null) {
      try {
        val json = com.example.data.SettingsBackupManager.exportBackupJson(context)
        context.contentResolver.openOutputStream(uri)?.use { out ->
          out.write(json.toByteArray(Charsets.UTF_8))
        }
        android.widget.Toast.makeText(context, "সেটিংস ব্যাকআপ সংরক্ষিত হয়েছে", android.widget.Toast.LENGTH_SHORT).show()
      } catch (_: Exception) {
        backupError = "ব্যাকআপ ফাইলটি সংরক্ষণ করা যায়নি।"
      }
    }
  }

  val importBackupLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
    contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) {
      try {
        val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        if (raw.isNullOrBlank()) {
          backupError = "ব্যাকআপ ফাইলটি খালি বা পড়া যায়নি।"
        } else {
          when (val parsed = com.example.data.SettingsBackupManager.parseAndPreview(raw)) {
            is com.example.data.BackupParseResult.Success -> {
              backupMergeMode = com.example.model.BackupMergeMode.MERGE
              backupPreview = parsed.payload to parsed.summary
            }
            is com.example.data.BackupParseResult.Error -> {
              backupError = parsed.messageBn
            }
          }
        }
      } catch (_: Exception) {
        backupError = "ফাইলটি পড়তে সমস্যা হয়েছে।"
      }
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = AkibukiColors.LightBackground,
    shape = AkibukiRadii.SheetTop,
    dragHandle = {
      Box(
        modifier = Modifier
          .padding(top = 12.dp, bottom = 4.dp)
          .width(40.dp)
          .height(4.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(AkibukiColors.LightBorder)
      )
    }
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp)
        .padding(bottom = 24.dp)
        .navigationBarsPadding(),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(
          text = "সেটিংস",
          fontFamily = HindSiliguri,
          fontSize = 24.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk
        )
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.testTag("settings_close_btn")
        ) {
          Icon(
            imageVector = Icons.Default.Close,
            contentDescription = "সেটিংস বন্ধ করুন",
            tint = AkibukiColors.LightInk
          )
        }
      }

      // Background Export Battery Exemption ("ব্যাকগ্রাউন্ড এক্সপোর্ট")
      val settingsContext = androidx.compose.ui.platform.LocalContext.current
      val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
      val isBatteryExemptState = androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(
          com.example.export.BatteryOptimizationHelper.isIgnoringBatteryOptimizations(settingsContext)
        )
      }
      androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, event ->
          if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
            isBatteryExemptState.value =
              com.example.export.BatteryOptimizationHelper.isIgnoringBatteryOptimizations(settingsContext)
          }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
      }
      val isBatteryExempt = isBatteryExemptState.value
      SettingsCard {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable {
              com.example.export.BatteryOptimizationHelper.openExemptionRequest(settingsContext)
            }
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("settings_battery_opt_row"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          SettingsIconBadge(
            icon = androidx.compose.material.icons.Icons.Default.VideoLibrary,
            bg = if (isBatteryExempt) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightAmberContainer,
            tint = if (isBatteryExempt) AkibukiColors.LightPrimary else AkibukiColors.LightAmber
          )
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
          ) {
            Text(
              text = "ব্যাকগ্রাউন্ড এক্সপোর্ট",
              fontFamily = HindSiliguri,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightInk
            )
            Text(
              text = if (isBatteryExempt) {
                "ব্যাটারি ছাড় দেওয়া আছে — অ্যাপ বন্ধ থাকলেও এক্সপোর্ট চলবে"
              } else {
                "ট্যাপ করে ব্যাটারি অপটিমাইজেশন থেকে ছাড় দিন"
              },
              fontFamily = HindSiliguri,
              fontSize = 11.sp,
              color = AkibukiColors.LightSecondary
            )
          }
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(
                if (isBatteryExempt) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightAmberContainer
              )
              .padding(horizontal = 10.dp, vertical = 5.dp)
          ) {
            Text(
              text = if (isBatteryExempt) "চালু" else "বন্ধ",
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              color = if (isBatteryExempt) AkibukiColors.LightPrimary else AkibukiColors.LightAmber
            )
          }
        }
      }

      // Custom Hand Photo ("আমার হাতের ছবি") for Board Class teaching mode
      var showCustomHandDialog by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(false)
      }
      SettingsCard {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable { showCustomHandDialog = true }
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("settings_custom_hand_row"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          SettingsIconBadge(
            icon = Icons.Rounded.PanTool,
            bg = AkibukiColors.LightPrimaryContainer,
            tint = AkibukiColors.LightPrimary
          )
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
          ) {
            Text(
              text = "আমার হাতের ছবি",
              fontFamily = HindSiliguri,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightInk
            )
            Text(
              text = "বোর্ড ক্লাসের জন্য চক ও মার্কারের আলাদা হাতের ছবি বাছুন",
              fontFamily = HindSiliguri,
              fontSize = 11.sp,
              color = AkibukiColors.LightSecondary
            )
          }
          Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = AkibukiColors.LightSecondary
          )
        }
      }
      if (showCustomHandDialog) {
        CustomHandPhotoDialog(onDismiss = { showCustomHandDialog = false })
      }

      // Audio Preference Card
      SettingsCard {
        SettingsToggleRow(
          title = "আঁকার লাইভ ASMR শব্দ",
          subtitle = "কাগজে কলম ও ব্রাশ চলার বাস্তব শব্দ",
          checked = isLiveSoundEnabled,
          onCheckedChange = onToggleLiveSound,
          tag = "settings_asmr_switch"
        )
      }

      // Phase 3C: Gestures ("ইশারা")
      SettingsCard {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text("ইশারা", fontFamily = HindSiliguri, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightInk)
          Text("ইচ্ছেমতো চালু বা বন্ধ করুন", fontFamily = HindSiliguri, fontSize = 11.sp, color = AkibukiColors.LightSecondary)
        }
        HorizontalDivider(color = AkibukiColors.LightBorder, modifier = Modifier.padding(horizontal = 16.dp))
        SettingsToggleRow("দুই আঙুল ট্যাপ = আনডু", "দ্রুত শেষ কাজ ফিরিয়ে নিন", gestureSettings.twoFingerTapUndo, { onUpdateGestureSettings(gestureSettings.copy(twoFingerTapUndo = it)) }, "gesture_2f_undo")
        HorizontalDivider(color = AkibukiColors.LightBorder, modifier = Modifier.padding(horizontal = 16.dp))
        SettingsToggleRow("তিন আঙুল ট্যাপ = রিডু", "ফিরিয়ে নেওয়া কাজ আবার আনুন", gestureSettings.threeFingerTapRedo, { onUpdateGestureSettings(gestureSettings.copy(threeFingerTapRedo = it)) }, "gesture_3f_redo")
        HorizontalDivider(color = AkibukiColors.LightBorder, modifier = Modifier.padding(horizontal = 16.dp))
        SettingsToggleRow("দীর্ঘ চাপে রঙ পিকার", "ম্যাগনিফায়ারসহ ক্যানভাস থেকে রঙ নিন", gestureSettings.longPressEyedropper, { onUpdateGestureSettings(gestureSettings.copy(longPressEyedropper = it)) }, "gesture_lp_eyedropper")
        HorizontalDivider(color = AkibukiColors.LightBorder, modifier = Modifier.padding(horizontal = 16.dp))
        SettingsToggleRow("পিঞ্চ করে জুম", "দুই আঙুলে বড়-ছোট করুন", gestureSettings.pinchZoom, { onUpdateGestureSettings(gestureSettings.copy(pinchZoom = it)) }, "gesture_pinch_zoom")
        HorizontalDivider(color = AkibukiColors.LightBorder, modifier = Modifier.padding(horizontal = 16.dp))
        SettingsToggleRow("দুই আঙুলে ভিউ ঘোরানো", "আসল ছবি ঘোরে না, “সোজা করুন” বাটন আসবে", gestureSettings.twoFingerRotateView, { onUpdateGestureSettings(gestureSettings.copy(twoFingerRotateView = it)) }, "gesture_2f_rotate")
        HorizontalDivider(color = AkibukiColors.LightBorder, modifier = Modifier.padding(horizontal = 16.dp))
        SettingsToggleRow("দুই আঙুলে ডাবল ট্যাপ = ফিট", "ক্যানভাস পুরো স্ক্রিনে আনুন", gestureSettings.twoFingerDoubleTapFit, { onUpdateGestureSettings(gestureSettings.copy(twoFingerDoubleTapFit = it)) }, "gesture_2f_double_fit")
        HorizontalDivider(color = AkibukiColors.LightBorder, modifier = Modifier.padding(horizontal = 16.dp))
        SettingsToggleRow("পাম রিজেকশন", "হাতের তালুর স্পর্শে অযাচিত দাগ বন্ধ রাখবে", gestureSettings.palmRejection, { onUpdateGestureSettings(gestureSettings.copy(palmRejection = it)) }, "gesture_palm_rejection")
      }

      // Phase 3C: UI Customization ("ইন্টারফেস")
      SettingsCard {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text("ইন্টারফেস", fontFamily = HindSiliguri, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightInk)
          Text("ডক অবস্থান ও অটো-হাইড কাস্টমাইজ করুন", fontFamily = HindSiliguri, fontSize = 11.sp, color = AkibukiColors.LightSecondary)
        }
        HorizontalDivider(color = AkibukiColors.LightBorder, modifier = Modifier.padding(horizontal = 16.dp))
        SettingsToggleRow("আঁকার সময় বার লুকানো", "স্ট্রোক শেষ হলেই বার ফিরে আসবে", uiCustomization.autoHideWhileDrawing, { onUpdateUiCustomization(uiCustomization.copy(autoHideWhileDrawing = it)) }, "ui_auto_hide_switch")
        HorizontalDivider(color = AkibukiColors.LightBorder, modifier = Modifier.padding(horizontal = 16.dp))
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("টুল ডকের অবস্থান", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AkibukiColors.LightInk)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            com.example.model.DockPosition.values().forEach { pos ->
              val sel = pos == uiCustomization.dockPosition
              androidx.compose.material3.Surface(
                onClick = { onUpdateUiCustomization(uiCustomization.copy(dockPosition = pos)) },
                shape = RoundedCornerShape(12.dp),
                color = if (sel) AkibukiColors.LightPrimary else AkibukiColors.LightSurfaceSoft,
                modifier = Modifier.weight(1f).height(48.dp).testTag("dock_pos_${pos.name}")
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(pos.labelBn, fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (sel) Color.White else AkibukiColors.LightInk)
                }
              }
            }
          }
          if (uiCustomization.pinnedMoreTools.isNotEmpty()) {
            androidx.compose.material3.TextButton(
              onClick = { onUpdateUiCustomization(uiCustomization.copy(pinnedMoreTools = emptyList())) },
              modifier = Modifier.align(Alignment.End)
            ) {
              Text(
                "পিন করা টুল সাফ করুন (${toBanglaDigits(uiCustomization.pinnedMoreTools.size)})",
                fontFamily = HindSiliguri,
                fontSize = 12.sp,
                color = AkibukiColors.RecordRed
              )
            }
          }
        }
      }

      // Phase 3C: Settings Backup / Restore ("সেটিংস ব্যাকআপ")
      SettingsCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("সেটিংস ব্যাকআপ ও রিস্টোর", fontFamily = HindSiliguri, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightInk)
          Text(
            "ব্রাশ, প্যালেট, গ্রেডিয়েন্ট, ইশারা ও ইন্টারফেস সেটিংস একটি JSON ফাইলে সংরক্ষণ করুন। লক্ষ্য করুন: এতে কোনো ড্রাফট বা আঁকা ছবি থাকে না।",
            fontFamily = HindSiliguri,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = AkibukiColors.LightSecondary
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            androidx.compose.material3.Button(
              onClick = { exportBackupLauncher.launch("akibuki_settings_backup.json") },
              colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
              shape = AkibukiRadii.Button,
              modifier = Modifier.weight(1f).height(48.dp).testTag("settings_backup_export_btn")
            ) {
              Text("ব্যাকআপ নিন", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            androidx.compose.material3.OutlinedButton(
              onClick = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
              shape = AkibukiRadii.Button,
              border = androidx.compose.foundation.BorderStroke(1.dp, AkibukiColors.LightPrimary),
              modifier = Modifier.weight(1f).height(48.dp).testTag("settings_backup_restore_btn")
            ) {
              Text("রিস্টোর করুন", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightPrimary)
            }
          }
        }
      }

      // Quick Library & Studio Actions
      SettingsCard {
        SettingsRowItem(
          icon = Icons.Default.Texture,
          iconBg = AkibukiColors.LightAmberContainer,
          iconTint = AkibukiColors.LightAmber,
          title = "কাগজ ও ক্যানভাস ফরম্যাট",
          subtitle = currentCanvasSummary,
          onClick = {
            onDismiss()
            onOpenPaperSettings()
          },
          tag = "settings_paper_btn"
        )
        HorizontalDivider(
          color = AkibukiColors.LightBorder,
          modifier = Modifier.padding(horizontal = 16.dp)
        )
        SettingsRowItem(
          icon = Icons.Default.FolderOpen,
          iconBg = AkibukiColors.LightPrimaryContainer,
          iconTint = AkibukiColors.LightPrimary,
          title = "সংরক্ষিত ড্রাফট গ্যালারি",
          subtitle = "${toBanglaDigits(draftsCount)}টি কাজ সংরক্ষিত আছে",
          onClick = {
            onDismiss()
            onOpenDrafts()
          },
          tag = "settings_drafts_btn"
        )
        HorizontalDivider(
          color = AkibukiColors.LightBorder,
          modifier = Modifier.padding(horizontal = 16.dp)
        )
        SettingsRowItem(
          icon = Icons.Default.VideoLibrary,
          iconBg = AkibukiColors.LightAmberContainer,
          iconTint = AkibukiColors.LightAmber,
          title = "ভিডিও স্টুডিও",
          subtitle = "${toBanglaDigits(exportedVideosCount)}টি এক্সপোর্ট করা MP4 ভিডিও",
          onClick = {
            onDismiss()
            onOpenCreator()
          },
          tag = "settings_creator_btn"
        )
      }

      // Storage Info & Brand Card
      SettingsCard {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalAlignment = Alignment.Top,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          SettingsIconBadge(
            icon = Icons.Default.Info,
            bg = AkibukiColors.LightSurfaceSoft,
            tint = AkibukiColors.LightInk
          )
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = "আঁকিবুঁকি — আঁকা ও ক্যালিগ্রাফি ভিডিও",
              fontFamily = HindSiliguri,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightInk
            )
            Text(
              text = "আপনার সব ড্রাফট এই ডিভাইসেই নিরাপদে সংরক্ষিত থাকে। এক্সপোর্ট করা MP4 ও ছবি গ্যালারির mahfujdrawing ফোল্ডারে জমা হয়।",
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              lineHeight = 18.sp,
              color = AkibukiColors.LightSecondary
            )
          }
        }
      }
    }
  }

  backupPreview?.let { (payload, summary) ->
    androidx.compose.material3.AlertDialog(
      onDismissRequest = { backupPreview = null },
      containerColor = AkibukiColors.LightSurface,
      title = { Text("ব্যাকআপ রিস্টোর প্রিভিউ", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold, fontSize = 17.sp) },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text(
            "ভার্সন ${summary.appVersion} • তারিখ: ${summary.backupDateLabel}",
            fontFamily = HindSiliguri,
            fontSize = 12.sp,
            color = AkibukiColors.LightSecondary
          )
          Text(
            "যা ফিরবে:\n• কাস্টম ব্রাশ: ${toBanglaDigits(summary.customBrushCount)}টি\n• রঙের প্যালেট: ${toBanglaDigits(summary.paletteCount)}টি\n• সাম্প্রতিক রঙ: ${toBanglaDigits(summary.recentColorCount)}টি\n• ইশারা ও ইন্টারফেস সেটিংস: ${if (summary.hasGestureSettings || summary.hasUiCustomization) "হ্যাঁ" else "না"}",
            fontFamily = HindSiliguri,
            fontSize = 13.sp,
            lineHeight = 20.sp,
            color = AkibukiColors.LightInk
          )
          Text(
            "আপনার কোনো ড্রাফট বা ভিডিও রেকর্ডিং মুছবে না।",
            fontFamily = HindSiliguri,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = AkibukiColors.LightPrimary
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            com.example.model.BackupMergeMode.values().forEach { mode ->
              val sel = mode == backupMergeMode
              androidx.compose.material3.Surface(
                onClick = { backupMergeMode = mode },
                shape = RoundedCornerShape(10.dp),
                color = if (sel) AkibukiColors.LightPrimary else AkibukiColors.LightSurfaceSoft,
                modifier = Modifier.weight(1f).height(48.dp)
              ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                  Text(
                    text = if (mode == com.example.model.BackupMergeMode.MERGE) "একত্র করুন" else "প্রতিস্থাপন",
                    fontFamily = HindSiliguri,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (sel) Color.White else AkibukiColors.LightInk
                  )
                }
              }
            }
          }
        }
      },
      confirmButton = {
        androidx.compose.material3.Button(
          onClick = {
            com.example.data.SettingsBackupManager.applyRestore(context, payload, backupMergeMode)
            onAfterSettingsRestored()
            backupPreview = null
            android.widget.Toast.makeText(context, "সেটিংস সফলভাবে রিস্টোর হয়েছে", android.widget.Toast.LENGTH_SHORT).show()
          },
          colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
          shape = AkibukiRadii.Button
        ) {
          Text("প্রয়োগ করুন", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        androidx.compose.material3.TextButton(onClick = { backupPreview = null }) {
          Text("বাতিল", fontFamily = HindSiliguri, color = AkibukiColors.LightSecondary)
        }
      }
    )
  }

  backupError?.let { err ->
    androidx.compose.material3.AlertDialog(
      onDismissRequest = { backupError = null },
      containerColor = AkibukiColors.LightSurface,
      title = { Text("ব্যাকআপ ত্রুটি", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold, color = AkibukiColors.RecordRed) },
      text = { Text(err, fontFamily = HindSiliguri, fontSize = 14.sp, color = AkibukiColors.LightInk) },
      confirmButton = {
        androidx.compose.material3.Button(
          onClick = { backupError = null },
          colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
          shape = AkibukiRadii.Button
        ) {
          Text("ঠিক আছে", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold)
        }
      }
    )
  }
}

@Composable
private fun SettingsToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  tag: String
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        fontFamily = HindSiliguri,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = AkibukiColors.LightInk
      )
      Text(
        text = subtitle,
        fontFamily = HindSiliguri,
        fontSize = 12.sp,
        color = AkibukiColors.LightSecondary
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors = SwitchDefaults.colors(
        checkedThumbColor = Color.White,
        checkedTrackColor = AkibukiColors.LightPrimary,
        uncheckedThumbColor = AkibukiColors.LightSecondary,
        uncheckedTrackColor = AkibukiColors.LightSurfaceSoft
      ),
      modifier = Modifier.testTag(tag)
    )
  }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(AkibukiRadii.Card)
      .background(AkibukiColors.LightSurface)
      .border(1.dp, AkibukiColors.LightBorder, AkibukiRadii.Card)
  ) {
    content()
  }
}

@Composable
private fun SettingsIconBadge(
  icon: ImageVector,
  bg: Color,
  tint: Color
) {
  Box(
    modifier = Modifier
      .size(40.dp)
      .clip(RoundedCornerShape(12.dp))
      .background(bg),
    contentAlignment = Alignment.Center
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = tint,
      modifier = Modifier.size(22.dp)
    )
  }
}

@Composable
private fun SettingsRowItem(
  icon: ImageVector,
  iconBg: Color,
  iconTint: Color,
  title: String,
  subtitle: String,
  onClick: () -> Unit,
  tag: String
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 14.dp)
      .testTag(tag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    SettingsIconBadge(icon = icon, bg = iconBg, tint = iconTint)
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        fontFamily = HindSiliguri,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = AkibukiColors.LightInk
      )
      Text(
        text = subtitle,
        fontFamily = HindSiliguri,
        fontSize = 12.sp,
        color = AkibukiColors.LightSecondary
      )
    }
    Icon(
      imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
      contentDescription = null,
      tint = AkibukiColors.LightSecondary
    )
  }
}

/**
 * Helper to format ASCII digits into Bangla numerals cleanly across the redesigned UI.
 */
fun toBanglaDigits(value: Int): String = toBanglaDigits(value.toString())

fun toBanglaDigits(raw: String): String {
  val map = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
  val sb = StringBuilder(raw.length)
  for (c in raw) {
    if (c in '0'..'9') sb.append(map[c - '0']) else sb.append(c)
  }
  return sb.toString()
}
