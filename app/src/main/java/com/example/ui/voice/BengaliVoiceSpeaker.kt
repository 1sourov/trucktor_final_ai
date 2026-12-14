package com.example.ui.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID

private const val TAG = "BengaliVoiceSpeaker"

object BengaliSpeechTextFormatter {
    private val commaInsideNumberRegex = Regex("(?<=[0-9০-৯]),(?=[0-9০-৯])")
    private val takaPrefixRegex = Regex("৳\\s*([0-9০-৯]+(?:\\.[0-9০-৯]+)?)")

    fun formatForSpeech(raw: String): String {
        if (raw.isBlank()) return ""
        var text = raw.trim()
        text = text.replace(commaInsideNumberRegex, "")
        text = text.replace(takaPrefixRegex, "$1 টাকা")
        text = text.replace("৳", " টাকা ")
        text = text.replace("•", ", ")
        text = text.replace("|", ", ")
        text = text.replace("—", ", ")
        text = text.replace(Regex("\\n+"), "। ")
        text = text.replace(Regex("\\s+"), " ").trim()
        // Keep spoken reply focused and natural
        return if (text.length > 520) text.take(520) else text
    }
}

class BengaliVoiceSpeaker(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private var tts: TextToSpeech? = null
    private var isTtsInitialized = false
    private var isBengaliLocalTtsReady = false
    private var pendingLocalSpeech: String? = null

    private var activeCloudTtsJob: Job? = null
    private var activeAudioTrack: AudioTrack? = null
    private var activeMediaPlayer: MediaPlayer? = null

    @OptIn(PublicPreviewAPI::class)
    private val cloudTtsModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.1-flash-tts-preview",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(voice = Voice("Kore"))
            }
        )
    }

    init {
        try {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    isTtsInitialized = true
                    val engine = tts
                    if (engine != null) {
                        val locales = listOf(
                            Locale.forLanguageTag("bn-BD"),
                            Locale.forLanguageTag("bn-IN"),
                            Locale.forLanguageTag("bn")
                        )
                        var supported = false
                        for (loc in locales) {
                            val res = engine.setLanguage(loc)
                            if (res != TextToSpeech.LANG_MISSING_DATA &&
                                res != TextToSpeech.LANG_NOT_SUPPORTED
                            ) {
                                supported = true
                                break
                            }
                        }
                        isBengaliLocalTtsReady = supported
                        engine.setSpeechRate(1.02f)
                        engine.setPitch(1.0f)
                        engine.setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_ASSISTANT)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build()
                        )
                        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {
                                _isSpeaking.value = true
                            }

                            override fun onDone(utteranceId: String?) {
                                _isSpeaking.value = false
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                _isSpeaking.value = false
                            }

                            override fun onError(utteranceId: String?, errorCode: Int) {
                                _isSpeaking.value = false
                            }
                        })
                    }
                    val queued = pendingLocalSpeech
                    pendingLocalSpeech = null
                    if (!queued.isNullOrBlank()) {
                        speak(queued)
                    }
                } else {
                    isTtsInitialized = true
                    isBengaliLocalTtsReady = false
                    val queued = pendingLocalSpeech
                    pendingLocalSpeech = null
                    if (!queued.isNullOrBlank()) {
                        speakWithGeminiTts(queued)
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "TextToSpeech init failed; will use Gemini TTS fallback", e)
            isTtsInitialized = true
            isBengaliLocalTtsReady = false
        }
    }

    fun speak(rawText: String) {
        val spokenText = BengaliSpeechTextFormatter.formatForSpeech(rawText)
        if (spokenText.isBlank()) return

        stop()

        if (!isTtsInitialized) {
            pendingLocalSpeech = spokenText
            return
        }

        val engine = tts
        if (engine != null && isBengaliLocalTtsReady) {
            val utteranceId = "tb_${UUID.randomUUID()}"
            _isSpeaking.value = true
            val code = engine.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            if (code == TextToSpeech.ERROR) {
                _isSpeaking.value = false
                speakWithGeminiTts(spokenText)
            }
        } else {
            speakWithGeminiTts(spokenText)
        }
    }

    private fun speakWithGeminiTts(spokenText: String) {
        activeCloudTtsJob?.cancel()
        activeCloudTtsJob = scope.launch {
            _isSpeaking.value = true
            try {
                val part = withContext(Dispatchers.IO) {
                    val response = cloudTtsModel.generateContent(
                        "নিচের বাংলা বার্তাটি স্পষ্ট, স্বাভাবিক ও বন্ধুত্বপূর্ণ কণ্ঠে পড়ুন:\n$spokenText"
                    )
                    response.candidates
                        .firstOrNull()
                        ?.content
                        ?.parts
                        ?.filterIsInstance<InlineDataPart>()
                        ?.firstOrNull { it.inlineData.isNotEmpty() }
                }

                if (part != null) {
                    playAudioPart(part.inlineData, part.mimeType)
                } else {
                    _isSpeaking.value = false
                }
            } catch (e: CancellationException) {
                _isSpeaking.value = false
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gemini TTS fallback failed", e)
                _isSpeaking.value = false
            }
        }
    }

    private suspend fun playAudioPart(bytes: ByteArray, mimeType: String) {
        val lowerMime = mimeType.lowercase()
        if (lowerMime.contains("l16") || lowerMime.contains("pcm")) {
            val sampleRate = Regex("rate=(\\d+)")
                .find(lowerMime)
                ?.groupValues
                ?.getOrNull(1)
                ?.toIntOrNull()
                ?: 24_000
            withContext(Dispatchers.IO) {
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(4096)
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(sampleRate)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                activeAudioTrack = track
                try {
                    track.play()
                    var offset = 0
                    while (offset < bytes.size) {
                        val count = minOf(4096, bytes.size - offset)
                        val written = track.write(bytes, offset, count)
                        if (written <= 0) break
                        offset += written
                    }
                    // Wait roughly for buffer drain
                    val durationMs = ((bytes.size / 2.0) / sampleRate * 1000.0).toLong().coerceAtMost(20_000L)
                    kotlinx.coroutines.delay(durationMs.coerceAtMost(400L))
                } finally {
                    runCatching { track.stop() }
                    runCatching { track.release() }
                    if (activeAudioTrack === track) activeAudioTrack = null
                }
            }
            _isSpeaking.value = false
        } else {
            val ext = when {
                lowerMime.contains("mp3") || lowerMime.contains("mpeg") -> "mp3"
                lowerMime.contains("ogg") -> "ogg"
                lowerMime.contains("mp4") || lowerMime.contains("aac") -> "m4a"
                else -> "wav"
            }
            val file = withContext(Dispatchers.IO) {
                File(appContext.cacheDir, "tts_reply_${System.currentTimeMillis()}.$ext").apply {
                    writeBytes(bytes)
                }
            }
            val player = MediaPlayer()
            activeMediaPlayer = player
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            player.setDataSource(file.absolutePath)
            player.setOnCompletionListener {
                _isSpeaking.value = false
                runCatching { it.release() }
                runCatching { file.delete() }
                if (activeMediaPlayer === it) activeMediaPlayer = null
            }
            player.setOnErrorListener { mp, _, _ ->
                _isSpeaking.value = false
                runCatching { mp.release() }
                runCatching { file.delete() }
                if (activeMediaPlayer === mp) activeMediaPlayer = null
                true
            }
            player.prepare()
            player.start()
        }
    }

    fun stop() {
        pendingLocalSpeech = null
        activeCloudTtsJob?.cancel()
        activeCloudTtsJob = null
        runCatching { tts?.stop() }
        runCatching {
            activeAudioTrack?.stop()
            activeAudioTrack?.release()
        }
        activeAudioTrack = null
        runCatching {
            activeMediaPlayer?.stop()
            activeMediaPlayer?.release()
        }
        activeMediaPlayer = null
        _isSpeaking.value = false
    }

    fun release() {
        stop()
        runCatching { tts?.shutdown() }
        tts = null
        scope.cancel()
    }
}
