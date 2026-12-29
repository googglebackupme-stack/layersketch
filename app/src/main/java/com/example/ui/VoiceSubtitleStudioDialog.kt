package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.audio.VoiceRecorderEngine
import com.example.data.StudioPreferences
import com.example.model.BoardLayoutMetrics
import com.example.model.BoardLessonConfig
import com.example.model.BoardSubtitleSize
import com.example.model.SubtitleLine
import com.example.model.toBanglaBoardDigits
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.HindSiliguri
import kotlinx.coroutines.delay
import java.io.File

/**
 * Full offline "গলা যোগ করুন" (Own Voice + Subtitles) studio dialog:
 * - Type/edit/add/delete Bangla, Arabic, or English subtitle lines (one per row).
 * - Requests RECORD_AUDIO ONLY when tapping Record for the first time, with a clear Bangla explanation.
 * - Live board preview with dedicated bottom subtitle band while recording.
 * - Big "পরের লাইন" stamp button stamps each line's startMs during playback/recording.
 * - Tap any line during playback/recording to re-time it.
 * - Re-record voice without losing typed subtitle text OR existing line timings.
 * - Subtitle on/off, S/M/L size, word highlight toggle, and voice volume slider.
 */
@Composable
fun VoiceSubtitleStudioDialog(
    draftId: String,
    takeId: String?,
    initialConfig: BoardLessonConfig,
    estimatedBoardDurationMs: Long,
    onDismiss: () -> Unit,
    onSave: (BoardLessonConfig) -> Unit
) {
    val context = LocalContext.current
    val recorder = remember { VoiceRecorderEngine() }

    var workingConfig by remember { mutableStateOf(initialConfig) }
    var newLineText by remember { mutableStateOf("") }
    var isRecording by remember { mutableStateOf(false) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var activeCueIdx by remember { mutableStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showPermissionRationale by remember { mutableStateOf(false) }
    var pendingRecordAfterGrant by remember { mutableStateOf(false) }
    var liveAmp by remember { mutableStateOf(0f) }

    val totalDurationMs = remember(workingConfig.voiceDurationMs, estimatedBoardDurationMs) {
        maxOf(estimatedBoardDurationMs, workingConfig.voiceDurationMs, 6000L)
    }

    fun beginVoiceCapture() {
        errorMessage = null
        val targetFile = VoiceRecorderEngine.buildVoiceAudioFile(context, draftId, takeId)
        val ok = recorder.startRecording(targetFile) { msg ->
            errorMessage = msg
        }
        if (ok) {
            isRecording = true
            elapsedMs = 0L
            // Preserve existing timings when re-recording; only reset cursor index to 0
            activeCueIdx = 0
        }
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && pendingRecordAfterGrant) {
            pendingRecordAfterGrant = false
            beginVoiceCapture()
        } else {
            pendingRecordAfterGrant = false
            errorMessage = "মাইক্রোফোন অনুমতি না দিলেও সাবটাইটেল ও ভিডিও তৈরি সম্পূর্ণ চালু থাকবে।"
        }
    }

    fun requestOrStartRecording() {
        if (isRecording) {
            val result = recorder.stopRecording()
            isRecording = false
            if (result != null) {
                val (file, durMs) = result
                workingConfig = workingConfig.copy(
                    voiceAudioPath = file.absolutePath,
                    voiceDurationMs = durMs
                )
            }
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            beginVoiceCapture()
        } else {
            showPermissionRationale = true
        }
    }

    LaunchedEffect(isRecording) {
        while (isRecording) {
            elapsedMs = recorder.getElapsedMs()
            liveAmp = recorder.getLatestAmplitude()
            delay(50L)
        }
        liveAmp = 0f
    }

    DisposableEffect(Unit) {
        onDispose {
            if (recorder.isActive()) {
                recorder.stopRecording()
            }
        }
    }

    Dialog(
        onDismissRequest = {
            if (isRecording) recorder.stopRecording()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = AkibukiColors.LightBackground,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 18.dp)
                .heightIn(max = 780.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = AkibukiColors.LightPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "গলা যোগ করুন ও সাবটাইটেল",
                            fontFamily = HindSiliguri,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = AkibukiColors.LightInk
                        )
                        Text(
                            text = "নিজের কণ্ঠ ও হাতে লেখা সাবটাইটেল — ১০০% অফলাইন",
                            fontFamily = HindSiliguri,
                            fontSize = 11.sp,
                            color = AkibukiColors.LightSecondary
                        )
                    }
                    IconButton(
                        onClick = {
                            if (isRecording) recorder.stopRecording()
                            onDismiss()
                        },
                        modifier = Modifier.testTag("voice_dialog_close_btn")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "বন্ধ করুন", tint = AkibukiColors.LightSecondary)
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Compact live preview with bottom subtitle band
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(workingConfig.template.boardSurfaceColorArgb))
                        .drawBehind {
                            drawIntoCanvas { c ->
                                val m = BoardLayoutMetrics.compute(size.width, size.height, workingConfig.template)
                                if (workingConfig.isActiveBoardClass) {
                                    BoardSceneRenderer.drawSceneBackground(
                                        canvas = c.nativeCanvas,
                                        context = context,
                                        metrics = m,
                                        config = workingConfig,
                                        drawBadgesAndTitle = true
                                    )
                                }
                                SubtitleOverlayRenderer.drawSubtitleBand(
                                    canvas = c.nativeCanvas,
                                    context = context,
                                    subtitleBandRect = m.subtitleBandRect,
                                    subtitles = workingConfig.subtitles,
                                    elapsedMs = elapsedMs,
                                    totalDurationMs = totalDurationMs,
                                    showSubtitles = workingConfig.showSubtitles,
                                    subtitleSize = workingConfig.subtitleSize,
                                    highlightCurrentWord = workingConfig.highlightCurrentWord
                                )
                            }
                        }
                ) {
                    if (isRecording) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xCCDC2626),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                        ) {
                            Text(
                                text = "● রেকর্ড ${formatMsBangla(elapsedMs)}",
                                fontFamily = HindSiliguri,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    } else if (!workingConfig.voiceAudioPath.isNullOrBlank() && File(workingConfig.voiceAudioPath!!).exists()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = AkibukiColors.LightPrimary.copy(alpha = 0.9f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                        ) {
                            Text(
                                text = "ভয়েস সংরক্ষিত (${formatMsBangla(workingConfig.voiceDurationMs)})",
                                fontFamily = HindSiliguri,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                errorMessage?.let { msg ->
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = msg,
                        fontFamily = HindSiliguri,
                        fontSize = 12.sp,
                        color = Color(0xFFB45309)
                    )
                }

                Spacer(Modifier.height(10.dp))

                // Record + big "পরের লাইন" stamp button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { requestOrStartRecording() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isRecording) Color(0xFFDC2626) else AkibukiColors.LightPrimary,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("voice_record_toggle_btn")
                    ) {
                        Icon(
                            imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = when {
                                isRecording -> "থামান"
                                !workingConfig.voiceAudioPath.isNullOrBlank() -> "আবার রেকর্ড"
                                else -> "ভয়েস রেকর্ড"
                            },
                            fontFamily = HindSiliguri,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }

                    Button(
                        onClick = {
                            if (workingConfig.subtitles.isNotEmpty()) {
                                val targetIdx = activeCueIdx.coerceIn(0, workingConfig.subtitles.lastIndex)
                                val updated = workingConfig.subtitles.toMutableList()
                                updated[targetIdx] = updated[targetIdx].copy(startMs = elapsedMs)
                                // Also set endMs of previous line cleanly if earlier
                                if (targetIdx > 0 && updated[targetIdx - 1].startMs < elapsedMs) {
                                    updated[targetIdx - 1] = updated[targetIdx - 1].copy(endMs = elapsedMs)
                                }
                                workingConfig = workingConfig.copy(subtitles = updated)
                                activeCueIdx = (targetIdx + 1).coerceAtMost(updated.lastIndex)
                            }
                        },
                        enabled = workingConfig.subtitles.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFB45309),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.1f)
                            .height(52.dp)
                            .testTag("voice_next_line_btn")
                    ) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "পরের লাইন",
                            fontFamily = HindSiliguri,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }

                // Live mic energy bar
                if (isRecording) {
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(AkibukiColors.LightSurfaceSoft)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(liveAmp.coerceIn(0.03f, 1f))
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(AkibukiColors.LightPrimary)
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Subtitle input row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newLineText,
                        onValueChange = { newLineText = it },
                        placeholder = {
                            Text(
                                text = "বাংলা / আরবি / ইংরেজি লাইন লিখুন",
                                fontFamily = HindSiliguri,
                                fontSize = 13.sp
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AkibukiColors.LightPrimary,
                            unfocusedBorderColor = AkibukiColors.LightBorder
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("subtitle_new_line_input")
                    )
                    Surface(
                        onClick = {
                            val trimmed = newLineText.trim()
                            if (trimmed.isNotEmpty()) {
                                val nextStart = if (workingConfig.subtitles.isEmpty()) 0L
                                else workingConfig.subtitles.last().startMs + 2500L
                                workingConfig = workingConfig.copy(
                                    subtitles = workingConfig.subtitles + SubtitleLine(
                                        text = trimmed,
                                        startMs = nextStart
                                    )
                                )
                                newLineText = ""
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = AkibukiColors.LightPrimary,
                        modifier = Modifier
                            .size(50.dp)
                            .testTag("subtitle_add_line_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Add, contentDescription = "লাইন যোগ করুন", tint = Color.White)
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Subtitle rows list (tap during playback/recording to re-time!)
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 200.dp)
                ) {
                    itemsIndexed(workingConfig.subtitles, key = { _, line -> line.id }) { idx, line ->
                        val isNextTarget = idx == activeCueIdx
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isNextTarget) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightSurface,
                            border = BorderStroke(
                                1.dp,
                                if (isNextTarget) AkibukiColors.LightPrimary else AkibukiColors.LightBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    // Re-time line immediately on tap during recording or mark next target
                                    if (isRecording) {
                                        val updated = workingConfig.subtitles.toMutableList()
                                        updated[idx] = updated[idx].copy(startMs = elapsedMs)
                                        workingConfig = workingConfig.copy(subtitles = updated)
                                    }
                                    activeCueIdx = idx
                                }
                                .testTag("subtitle_row_$idx")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(AkibukiColors.LightSurfaceSoft)
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = formatMsBangla(line.startMs),
                                        fontFamily = HindSiliguri,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = AkibukiColors.LightPrimary
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                OutlinedTextField(
                                    value = line.text,
                                    onValueChange = { edited ->
                                        val updated = workingConfig.subtitles.toMutableList()
                                        updated[idx] = updated[idx].copy(text = edited)
                                        workingConfig = workingConfig.copy(subtitles = updated)
                                    },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = AkibukiColors.LightPrimary,
                                        unfocusedBorderColor = Color.Transparent
                                    )
                                )
                                IconButton(
                                    onClick = {
                                        val updated = workingConfig.subtitles.toMutableList()
                                        updated.removeAt(idx)
                                        workingConfig = workingConfig.copy(subtitles = updated)
                                        activeCueIdx = activeCueIdx.coerceIn(0, (updated.size - 1).coerceAtLeast(0))
                                    },
                                    modifier = Modifier.testTag("subtitle_delete_$idx")
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "লাইন মুছুন",
                                        tint = Color(0xFFDC2626)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Subtitle toggles + S / M / L chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "সাবটাইটেল",
                            fontFamily = HindSiliguri,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AkibukiColors.LightInk
                        )
                        Spacer(Modifier.width(6.dp))
                        Switch(
                            checked = workingConfig.showSubtitles,
                            onCheckedChange = {
                                workingConfig = workingConfig.copy(showSubtitles = it)
                                StudioPreferences.saveBoardShowSubtitles(context, it)
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = AkibukiColors.LightPrimary),
                            modifier = Modifier.testTag("subtitle_enabled_switch")
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        BoardSubtitleSize.entries.forEach { sz ->
                            val selected = workingConfig.subtitleSize == sz
                            Surface(
                                onClick = {
                                    workingConfig = workingConfig.copy(subtitleSize = sz)
                                    StudioPreferences.saveBoardSubtitleSize(context, sz)
                                },
                                shape = CircleShape,
                                color = if (selected) AkibukiColors.LightPrimary else AkibukiColors.LightSurfaceSoft,
                                border = BorderStroke(1.dp, if (selected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("subtitle_size_${sz.name.lowercase()}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = sz.shortLabel,
                                        fontFamily = HindSiliguri,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = if (selected) Color.White else AkibukiColors.LightInk
                                    )
                                }
                            }
                        }
                    }
                }

                // Word highlight toggle + voice volume slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "চলমান শব্দ হাইলাইট",
                        fontFamily = HindSiliguri,
                        fontSize = 12.sp,
                        color = AkibukiColors.LightInk
                    )
                    Switch(
                        checked = workingConfig.highlightCurrentWord,
                        onCheckedChange = {
                            workingConfig = workingConfig.copy(highlightCurrentWord = it)
                            StudioPreferences.saveBoardHighlightWord(context, it)
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = AkibukiColors.LightPrimary),
                        modifier = Modifier.testTag("subtitle_highlight_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "গলার ভলিউম ${toBanglaBoardDigits((workingConfig.voiceVolume * 100).toInt())}%",
                        fontFamily = HindSiliguri,
                        fontSize = 11.sp,
                        color = AkibukiColors.LightSecondary,
                        modifier = Modifier.width(110.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Slider(
                        value = workingConfig.voiceVolume,
                        onValueChange = { workingConfig = workingConfig.copy(voiceVolume = it) },
                        valueRange = 0f..1.4f,
                        colors = SliderDefaults.colors(
                            thumbColor = AkibukiColors.LightPrimary,
                            activeTrackColor = AkibukiColors.LightPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(6.dp))

                Button(
                    onClick = {
                        if (isRecording) {
                            val stopped = recorder.stopRecording()
                            isRecording = false
                            if (stopped != null) {
                                workingConfig = workingConfig.copy(
                                    voiceAudioPath = stopped.first.absolutePath,
                                    voiceDurationMs = stopped.second
                                )
                            }
                        }
                        onSave(workingConfig)
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AkibukiColors.LightPrimary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("voice_studio_save_btn")
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "সংরক্ষণ করুন",
                        fontFamily = HindSiliguri,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }

    if (showPermissionRationale) {
        AlertDialog(
            onDismissRequest = { showPermissionRationale = false },
            title = {
                Text(
                    text = "মাইক্রোফোন অনুমতি প্রয়োজন",
                    fontFamily = HindSiliguri,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "বোর্ড ক্লাসে আপনার নিজের কণ্ঠ অফলাইনে রেকর্ড করে ভিডিওর সাথে যুক্ত করতে মাইক্রোফোন ব্যবহার করা হবে। কোনো অডিও ইন্টারনেটে পাঠানো হয় না। অনুমতি না দিলেও সাবটাইটেল ও ভিডিও তৈরি চলবে।",
                    fontFamily = HindSiliguri,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPermissionRationale = false
                        pendingRecordAfterGrant = true
                        audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    modifier = Modifier.testTag("mic_permission_allow_btn")
                ) {
                    Text("অনুমতি দিন", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionRationale = false }) {
                    Text("এখন নয়", fontFamily = HindSiliguri)
                }
            }
        )
    }
}

private fun formatMsBangla(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L).toInt()
    val m = totalSec / 60
    val s = totalSec % 60
    return "${toBanglaBoardDigits(m)}:${if (s < 10) "০" else ""}${toBanglaBoardDigits(s)}"
}
