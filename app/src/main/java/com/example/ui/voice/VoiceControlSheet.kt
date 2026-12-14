package com.example.ui.voice

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.ui.components.BengaliFormatters
import com.example.ui.components.TractorBrandLogoMark
import com.example.ui.theme.AgriGreen
import com.example.ui.theme.CashGreen
import com.example.ui.theme.DriverRedAccent
import com.example.ui.theme.DriverRedBright
import com.example.ui.theme.DriverRedDeep
import com.example.ui.theme.DriverRedLightSurface
import com.example.ui.theme.DriverRedPrimary
import com.example.ui.theme.DuePinkSurface
import com.example.ui.theme.DueRedText
import com.example.ui.theme.OwnerBorderLight
import com.example.ui.theme.TextPrimaryDark
import com.example.ui.theme.TextSecondaryDark
import com.example.utils.InvoicePdfGenerator
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun VoiceAssistantIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = DriverRedPrimary,
        shadowElevation = 4.dp,
        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.85f)),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .testTag("voice_assistant_icon_button")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Filled.Mic,
                contentDescription = "ভয়েস কন্ট্রোল",
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
fun TopEntryDownloadBanner(
    banner: TopEntryNotificationBanner?,
    onOpenInvoice: (CashMemoReport) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    AnimatedVisibility(
        visible = banner != null,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier
    ) {
        if (banner != null) {
            Surface(
                color = Color(0xFF132A1B),
                shape = RoundedCornerShape(16.dp),
                shadowElevation = 10.dp,
                border = BorderStroke(1.2.dp, AgriGreen.copy(alpha = 0.75f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .clickable { onOpenInvoice(banner.report) }
                    .testTag("top_entry_notification_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(AgriGreen, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = banner.title,
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = banner.subtitle,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = Color(0xFFD1FAE5)
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        onClick = {
                            val res = InvoicePdfGenerator.generateAndSave(context, banner.report)
                            res.onSuccess { pdf ->
                                Toast.makeText(
                                    context,
                                    "PDF ডাউনলোড হয়েছে: ${pdf.displayPath}",
                                    Toast.LENGTH_LONG
                                ).show()
                                InvoicePdfGenerator.openPdf(context, pdf.fileUri)
                            }.onFailure {
                                Toast.makeText(
                                    context,
                                    "PDF তৈরি করা যায়নি: ${it.localizedMessage}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        color = AgriGreen,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("banner_download_pdf_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = "PDF ডাউনলোড",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "PDF",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "বন্ধ করুন",
                            tint = Color.White.copy(alpha = 0.78f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun formatElapsedBengali(elapsedMs: Long): String {
    val totalSeconds = (elapsedMs / 1000L).coerceAtLeast(0L)
    val mins = totalSeconds / 60L
    val secs = totalSeconds % 60L
    val raw = "%02d:%02d".format(mins, secs)
    val bnDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
    return raw.map { ch ->
        if (ch in '0'..'9') bnDigits[ch - '0'] else ch
    }.joinToString("")
}

@Composable
fun VoiceControlPopupOverlay(
    visible: Boolean,
    messages: List<VoiceChatMessage>,
    isBusy: Boolean,
    isReturnVoiceEnabled: Boolean,
    isVoiceSpeaking: Boolean,
    ratePerBigha: Double,
    topBanner: TopEntryNotificationBanner?,
    onDismiss: () -> Unit,
    onToggleReturnVoice: () -> Unit,
    onSpeakMessage: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onSubmitTextCommand: (String) -> Unit,
    onSubmitAudioBytes: (ByteArray, String) -> Unit,
    onOpenInvoice: (CashMemoReport) -> Unit,
    onDismissBanner: () -> Unit
) {
    if (!visible) return

    BackHandler(onBack = onDismiss)

    val context = LocalContext.current
    var isHoldingVoice by remember { mutableStateOf(false) }
    var recordingStartMs by remember { mutableLongStateOf(0L) }
    var recordingElapsedMs by remember { mutableLongStateOf(0L) }
    var normalizedMicLevel by remember { mutableFloatStateOf(0.15f) }
    var voiceStatusHint by remember { mutableStateOf<String?>(null) }

    val latestSubmitAudio by rememberUpdatedState(onSubmitAudioBytes)
    val latestStopSpeaking by rememberUpdatedState(onStopSpeaking)

    var activeRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var activeAudioFile by remember { mutableStateOf<File?>(null) }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        voiceStatusHint = if (granted) {
            "মাইক্রোফোন প্রস্তুত! নিচের বাটন চেপে ধরে কথা বলুন, শেষ হলে ছেড়ে দিন।"
        } else {
            "ভয়েস ব্যবহারের জন্য মাইক্রোফোন অনুমতি দিন।"
        }
    }

    fun cleanupRecorderOnly() {
        val recorder = activeRecorder
        val file = activeAudioFile
        activeRecorder = null
        activeAudioFile = null
        if (recorder != null) {
            runCatching { recorder.stop() }
            runCatching { recorder.reset() }
            runCatching { recorder.release() }
        }
        if (file != null) {
            runCatching { file.delete() }
        }
    }

    fun startUnlimitedHoldRecording() {
        latestStopSpeaking()
        cleanupRecorderOnly()
        runCatching {
            val outFile = File(context.cacheDir, "tb_voice_${System.currentTimeMillis()}.m4a")
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setAudioChannels(1)
            recorder.setAudioSamplingRate(16000)
            recorder.setAudioEncodingBitRate(32000)
            // Unlimited duration & file size: never auto-cuts off after 10s, 30s, or 1m!
            recorder.setOutputFile(outFile.absolutePath)
            recorder.prepare()
            recorder.start()

            activeRecorder = recorder
            activeAudioFile = outFile
            recordingStartMs = System.currentTimeMillis()
            recordingElapsedMs = 0L
            normalizedMicLevel = 0.2f
            voiceStatusHint = null
            isHoldingVoice = true
        }.onFailure {
            cleanupRecorderOnly()
            isHoldingVoice = false
            voiceStatusHint = "মাইক্রোফোন চালু করা যায়নি। অনুগ্রহ করে আবার চেষ্টা করুন।"
        }
    }

    fun stopHoldRecordingAndSend() {
        val recorder = activeRecorder
        val file = activeAudioFile
        val heldMs = System.currentTimeMillis() - recordingStartMs
        activeRecorder = null
        activeAudioFile = null
        isHoldingVoice = false
        recordingElapsedMs = 0L
        normalizedMicLevel = 0.15f

        if (recorder == null || file == null) return

        runCatching {
            recorder.stop()
            recorder.reset()
            recorder.release()

            val bytes = if (file.exists()) file.readBytes() else ByteArray(0)
            file.delete()

            if (heldMs < 400L || bytes.size <= 400) {
                voiceStatusHint = "কথা বলার সময় বাটনটি চেপে ধরে রাখুন, বলা শেষ হলে ছাড়ুন।"
            } else {
                latestSubmitAudio(bytes, "audio/mp4")
            }
        }.onFailure {
            runCatching { recorder.reset() }
            runCatching { recorder.release() }
            runCatching { file.delete() }
            voiceStatusHint = if (heldMs < 450L) {
                "বাটনটি একটু সময় চেপে ধরে কথা বলুন, শেষ হলে ছেড়ে দিন।"
            } else {
                "ভয়েস রেকর্ড সংরক্ষণ করা যায়নি। আবার চেষ্টা করুন।"
            }
        }
    }

    // Live timer + real-time microphone amplitude meter while held (never auto-stops!)
    LaunchedEffect(isHoldingVoice) {
        while (isHoldingVoice) {
            recordingElapsedMs = (System.currentTimeMillis() - recordingStartMs).coerceAtLeast(0L)
            val amp = runCatching { activeRecorder?.maxAmplitude ?: 0 }.getOrDefault(0)
            normalizedMicLevel = (0.18f + (amp / 18000f)).coerceIn(0.18f, 1.0f)
            delay(80L)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            isHoldingVoice = false
            cleanupRecorderOnly()
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .testTag("voice_popup_backdrop")
    ) {
        val topSpaceHeight = maxHeight * 0.10f
        val sheetHeight = maxHeight * 0.90f

        // Top 10% dismissible scrim area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(topSpaceHeight)
                .align(Alignment.TopCenter)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )

        // 90% Height Popup Window anchored at bottom
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = Color(0xFFFBF9F9),
            shadowElevation = 18.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(sheetHeight)
                .align(Alignment.BottomCenter)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .testTag("voice_popup_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .navigationBarsPadding()
            ) {
                // Header Banner with Return Voice Option Toggle
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(DriverRedDeep, DriverRedPrimary, DriverRedAccent)
                            )
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            TractorBrandLogoMark(size = 36.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "ভয়েসের মাধ্যমে সবকিছু কন্ট্রোল করুন",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.5.sp
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("voice_popup_header_title")
                                )
                                Text(
                                    text = "১ বিঘা রেট: ${BengaliFormatters.formatTaka(ratePerBigha)} • চেপে ধরে বলুন, ছাড়লে যাবে",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = Color.White.copy(alpha = 0.88f)
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        // Return Voice Toggle Option Pill
                        Surface(
                            onClick = {
                                if (isReturnVoiceEnabled) onStopSpeaking()
                                onToggleReturnVoice()
                            },
                            color = if (isReturnVoiceEnabled) Color.White else Color.Black.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("voice_return_toggle_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isReturnVoiceEnabled) {
                                        Icons.AutoMirrored.Filled.VolumeUp
                                    } else {
                                        Icons.AutoMirrored.Filled.VolumeOff
                                    },
                                    contentDescription = if (isReturnVoiceEnabled) "রিটার্ন ভয়েস চালু" else "রিটার্ন ভয়েস বন্ধ",
                                    tint = if (isReturnVoiceEnabled) DriverRedPrimary else Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isReturnVoiceEnabled) "ভয়েস চালু" else "মিউট",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (isReturnVoiceEnabled) DriverRedPrimary else Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                onStopSpeaking()
                                onDismiss()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("voice_popup_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "বন্ধ করুন",
                                tint = Color.White
                            )
                        }
                    }
                }

                // Top Entry Confirmation & Download Notification Banner
                TopEntryDownloadBanner(
                    banner = topBanner,
                    onOpenInvoice = onOpenInvoice,
                    onDismiss = onDismissBanner
                )

                // Quick-Tap Command Chips
                val quickCommands = listOf(
                    "কার কার কত টাকা বাকি আছে?",
                    "আজকের রিপোর্ট বানায় দাও",
                    "ইনভয়েস দেখাও"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickCommands.forEach { cmd ->
                        AssistChip(
                            onClick = { if (!isBusy) onSubmitTextCommand(cmd) },
                            label = {
                                Text(
                                    text = cmd,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = Color.White,
                                labelColor = DriverRedPrimary
                            ),
                            border = BorderStroke(1.dp, DriverRedPrimary.copy(alpha = 0.25f))
                        )
                    }
                }

                HorizontalDivider(color = OwnerBorderLight)

                // Chat Message Stream (User on Right, Assistant on Left)
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        VoiceChatBubble(
                            message = msg,
                            onSpeakMessage = onSpeakMessage,
                            onOpenInvoice = onOpenInvoice
                        )
                    }

                    if (isBusy) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Start
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, OwnerBorderLight),
                                    modifier = Modifier.padding(end = 48.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(
                                            color = DriverRedPrimary,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "দ্রুত প্রসেস হচ্ছে...",
                                            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondaryDark)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Active Return Voice Playback Strip
                AnimatedVisibility(visible = isVoiceSpeaking && !isHoldingVoice) {
                    Surface(
                        color = Color(0xFFEAF7EE),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = null,
                                    tint = AgriGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "ভয়েসে উত্তর শোনানো হচ্ছে...",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = AgriGreen,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                            Surface(
                                onClick = onStopSpeaking,
                                color = AgriGreen.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.StopCircle,
                                        contentDescription = "থামান",
                                        tint = AgriGreen,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "থামান",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = AgriGreen,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                // Live Holding Status Strip (timer + waveform) or Hint Strip
                AnimatedVisibility(visible = isHoldingVoice || !voiceStatusHint.isNullOrBlank()) {
                    Surface(
                        color = DriverRedLightSurface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.GraphicEq,
                                    contentDescription = null,
                                    tint = DriverRedPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isHoldingVoice) {
                                        "শুনছি (${formatElapsedBengali(recordingElapsedMs)}) — ছাড়লেই সেন্ড হবে"
                                    } else {
                                        voiceStatusHint.orEmpty()
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = DriverRedPrimary,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isHoldingVoice) {
                                LiveVoiceAmplitudeBars(level = normalizedMicLevel)
                            }
                        }
                    }
                }

                // Bottom Unlimited Hold-to-Speak Voice Button Only
                Surface(
                    color = Color.White,
                    shadowElevation = 10.dp,
                    border = BorderStroke(1.dp, OwnerBorderLight),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        HoldToSpeakVoiceBar(
                            isHolding = isHoldingVoice,
                            isBusy = isBusy,
                            elapsedLabel = formatElapsedBengali(recordingElapsedMs),
                            onPressStart = {
                                if (!hasAudioPermission) {
                                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    return@HoldToSpeakVoiceBar
                                }
                                startUnlimitedHoldRecording()
                            },
                            onPressRelease = {
                                if (isHoldingVoice) {
                                    stopHoldRecordingAndSend()
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveVoiceAmplitudeBars(level: Float) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier.padding(start = 8.dp)
    ) {
        val multipliers = listOf(0.55f, 0.95f, 0.7f, 1.0f, 0.6f)
        multipliers.forEach { mult ->
            val h = (6.dp + 14.dp * (level * mult).coerceIn(0.1f, 1f))
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(h)
                    .clip(RoundedCornerShape(2.dp))
                    .background(DriverRedPrimary)
            )
        }
    }
}

@Composable
private fun HoldToSpeakVoiceBar(
    isHolding: Boolean,
    isBusy: Boolean,
    elapsedLabel: String,
    onPressStart: () -> Unit,
    onPressRelease: () -> Unit
) {
    val latestStart by rememberUpdatedState(onPressStart)
    val latestRelease by rememberUpdatedState(onPressRelease)
    val latestIsBusy by rememberUpdatedState(isBusy)

    val pulseTransition = rememberInfiniteTransition(label = "mic_hold_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isHolding) 1.03f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(520, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mic_scale"
    )

    Surface(
        shape = RoundedCornerShape(50.dp),
        color = when {
            isHolding -> DriverRedBright
            isBusy -> Color(0xFF9E9E9E)
            else -> DriverRedPrimary
        },
        shadowElevation = if (isHolding) 8.dp else 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .scale(pulseScale)
            .clip(RoundedCornerShape(50.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (latestIsBusy) return@awaitEachGesture
                    down.consume()
                    latestStart()
                    try {
                        waitForUpOrCancellation()
                    } finally {
                        latestRelease()
                    }
                }
            }
            .testTag("hold_to_speak_button")
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (isHolding) Icons.Filled.GraphicEq else Icons.Filled.Mic,
                contentDescription = "চেপে ধরে কথা বলুন",
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = when {
                    isHolding -> "শুনছি ($elapsedLabel)... শেষ হলে ছেড়ে দিন"
                    isBusy -> "প্রসেস হচ্ছে, একটু অপেক্ষা করুন..."
                    else -> "চেপে ধরে কথা বলুন (ছাড়লে সেন্ড হবে)"
                },
                style = MaterialTheme.typography.titleSmall.copy(
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun VoiceChatBubble(
    message: VoiceChatMessage,
    onSpeakMessage: (String) -> Unit,
    onOpenInvoice: (CashMemoReport) -> Unit
) {
    val context = LocalContext.current
    val isUser = message.sender == VoiceSender.USER

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = when {
                isUser -> DriverRedPrimary
                message.isError -> DuePinkSurface
                else -> Color.White
            },
            border = if (isUser) null else BorderStroke(
                1.dp,
                if (message.isError) DueRedText.copy(alpha = 0.35f) else OwnerBorderLight
            ),
            shadowElevation = if (isUser) 2.dp else 1.dp,
            modifier = Modifier
                .widthIn(max = 310.dp)
                .padding(
                    start = if (isUser) 42.dp else 0.dp,
                    end = if (isUser) 0.dp else 32.dp
                )
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = when {
                            isUser -> Color.White
                            message.isError -> DueRedText
                            else -> TextPrimaryDark
                        },
                        fontWeight = if (isUser) FontWeight.Medium else FontWeight.Normal,
                        lineHeight = 20.sp
                    )
                )

                val report = message.report
                if (report != null) {
                    Surface(
                        color = Color(0xFFFDF7F7),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, DriverRedPrimary.copy(alpha = 0.2f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "${report.title} (${report.invoiceNumber})",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = DriverRedPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "মোট এন্ট্রি: ${report.totalEntryCount}টি • ${BengaliFormatters.formatBighaKatha(report.totalKatha)}",
                                style = MaterialTheme.typography.bodySmall.copy(color = TextPrimaryDark)
                            )
                            Text(
                                text = "মোট ${BengaliFormatters.formatTaka(report.grandTotalAmount)} • নগদ ${BengaliFormatters.formatTaka(report.totalPaidAmount)} • বাকি ${BengaliFormatters.formatTaka(report.totalDueAmount)}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = if (report.totalDueAmount > 0.0) DueRedText else CashGreen,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onOpenInvoice(report) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = DriverRedPrimary,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 40.dp)
                                        .testTag("chat_open_invoice_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ReceiptLong,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("ক্যাশ মেমো", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }

                                Button(
                                    onClick = {
                                        InvoicePdfGenerator.generateAndSave(context, report)
                                            .onSuccess { pdf ->
                                                Toast.makeText(
                                                    context,
                                                    "PDF সেভ হয়েছে: ${pdf.displayPath}",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                                InvoicePdfGenerator.openPdf(context, pdf.fileUri)
                                            }
                                            .onFailure {
                                                Toast.makeText(
                                                    context,
                                                    "PDF তৈরি করা যায়নি",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AgriGreen,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 40.dp)
                                        .testTag("chat_download_pdf_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (!isUser) Arrangement.SpaceBetween else Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isUser) {
                        Surface(
                            onClick = { onSpeakMessage(message.text) },
                            color = DriverRedLightSurface,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "ভয়েসে শুনুন",
                                    tint = DriverRedPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "শুনুন",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = DriverRedPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                )
                            }
                        }
                    }
                    Text(
                        text = message.timestampLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (isUser) Color.White.copy(alpha = 0.72f) else TextSecondaryDark,
                            fontSize = 10.sp
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun CashMemoInvoiceDialog(
    report: CashMemoReport?,
    onDismiss: () -> Unit
) {
    if (report == null) return

    val context = LocalContext.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .widthIn(max = 560.dp)
                .testTag("cash_memo_invoice_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Cash Memo Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(DriverRedDeep, DriverRedPrimary)
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ট্রাক্টর বন্ধু — ক্যাশ মেমো / ইনভয়েস",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            )
                            Text(
                                text = "মেমো নং: ${report.invoiceNumber} • ${report.generatedAtLabel}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "বন্ধ করুন",
                                tint = Color.White
                            )
                        }
                    }
                }

                // Scrollable Memo Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = Color(0xFFFFF8F8),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, DriverRedPrimary.copy(alpha = 0.18f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = report.title,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = DriverRedPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "গ্রাহক: ${report.customerFilter ?: "সকল গ্রাহক"} • সময়কাল: ${report.dateRangeLabel}",
                                style = MaterialTheme.typography.bodySmall.copy(color = TextPrimaryDark)
                            )
                            Text(
                                text = "ড্রাইভার: ${report.driverName} (${report.driverCode}) • রেট: ${BengaliFormatters.formatTaka(report.ratePerBigha)}/বিঘা",
                                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondaryDark)
                            )
                        }
                    }

                    if (report.dayGroups.isEmpty() && report.fuelEntries.isEmpty()) {
                        Text(
                            text = "এই রিপোর্টে কোনো এন্ট্রি নেই।",
                            style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondaryDark),
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        report.dayGroups.forEach { group ->
                            Surface(
                                color = Color.White,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, OwnerBorderLight),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "তারিখ: ${group.date} (${group.entryCount}টি এন্ট্রি)",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                color = DriverRedPrimary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                        Text(
                                            text = BengaliFormatters.formatBighaKatha(group.totalKatha),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                color = AgriGreen,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }
                                    HorizontalDivider(color = OwnerBorderLight)
                                    group.entries.forEach { entry ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${entry.ownerName} • ${BengaliFormatters.formatBighaKatha(entry.kathaEquivalent)}",
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        color = TextPrimaryDark,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                )
                                                Text(
                                                    text = "নগদ: ${BengaliFormatters.formatTaka(entry.paidAmount)} | বাকি: ${BengaliFormatters.formatTaka(entry.dueAmount)}",
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        color = TextSecondaryDark
                                                    )
                                                )
                                            }
                                            Text(
                                                text = BengaliFormatters.formatTaka(entry.totalAmount),
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    color = TextPrimaryDark,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (report.fuelEntries.isNotEmpty()) {
                            Surface(
                                color = Color(0xFFFAFAFA),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, OwnerBorderLight),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "ট্রেড ও তেল এন্ট্রি (${report.fuelEntries.size}টি)",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            color = DriverRedPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    report.fuelEntries.take(10).forEach { fuel ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = buildString {
                                                    append(fuel.effectiveDate)
                                                    if (fuel.liters > 0.0) append(" • ${BengaliFormatters.formatDecimal(fuel.liters)} লি.")
                                                    if (!fuel.note.isNullOrBlank()) append(" • ${fuel.note}")
                                                },
                                                style = MaterialTheme.typography.bodySmall.copy(color = TextPrimaryDark),
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = BengaliFormatters.formatTaka(fuel.costAmount),
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Surface(
                        color = DuePinkSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, DriverRedPrimary.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("মোট এন্ট্রি ও জমি", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(
                                    "${report.totalEntryCount}টি • ${BengaliFormatters.formatBighaKatha(report.totalKatha)}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("সর্বমোট বিল", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(
                                    BengaliFormatters.formatTaka(report.grandTotalAmount),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    color = TextPrimaryDark
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("মোট নগদ জমা", color = CashGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(
                                    BengaliFormatters.formatTaka(report.totalPaidAmount),
                                    color = CashGreen,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("মোট বাকি", color = DueRedText, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                                Text(
                                    BengaliFormatters.formatTaka(report.totalDueAmount),
                                    color = DueRedText,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }
                }

                // Bottom Download + Share Buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            InvoicePdfGenerator.generateAndSave(context, report)
                                .onSuccess { pdf ->
                                    InvoicePdfGenerator.sharePdf(context, pdf.fileUri)
                                }
                                .onFailure {
                                    Toast.makeText(context, "শেয়ার করা যায়নি", Toast.LENGTH_SHORT).show()
                                }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("invoice_share_pdf_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("শেয়ার", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            InvoicePdfGenerator.generateAndSave(context, report)
                                .onSuccess { pdf ->
                                    Toast.makeText(
                                        context,
                                        "PDF ডাউনলোড হয়েছে: ${pdf.displayPath}",
                                        Toast.LENGTH_LONG
                                    ).show()
                                    InvoicePdfGenerator.openPdf(context, pdf.fileUri)
                                }
                                .onFailure {
                                    Toast.makeText(
                                        context,
                                        "PDF তৈরি করা যায়নি: ${it.localizedMessage}",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AgriGreen,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.4f)
                            .heightIn(min = 48.dp)
                            .testTag("invoice_download_pdf_button")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("PDF ডাউনলোড", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}
