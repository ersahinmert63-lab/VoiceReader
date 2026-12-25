package com.voicestudio.reader.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.voicestudio.reader.model.DeviceTtsEngineInfo
import com.voicestudio.reader.model.DeviceTtsVoiceInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

class DeviceTtsPlayer(
    private val context: Context,
    private val onParagraphComplete: () -> Unit,
    private val onBecomingNoisy: () -> Unit,
    private val onError: (String) -> Unit
) {
    data class Sentence(
        val text: String,
        val startOffset: Int,
        val endOffset: Int
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var tts: TextToSpeech? = null
    private var activeEnginePackage: String? = null
    private var engineReady = false
    private var receiverRegistered = false

    private var sentences: List<Sentence> = emptyList()
    private var currentParagraphText: String = ""
    private var currentSentenceIndex: Int = 0
    private var currentSessionId: Long = 0L
    private var currentSpeed: Float = 1.0f
    private var currentPitch: Float = 1.0f
    private var currentVolume: Float = 1.0f
    private var currentExpressive: Boolean = true
    private var currentIsHeading: Boolean = false
    private var previewOnly: Boolean = false

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _progress = MutableStateFlow(0f)
    val progress: StateFlow<Float> = _progress.asStateFlow()

    private val _wordRange = MutableStateFlow<Pair<Int, Int>?>(null)
    val wordRange: StateFlow<Pair<Int, Int>?> = _wordRange.asStateFlow()

    private val _sentenceIndex = MutableStateFlow(0)
    val sentenceIndex: StateFlow<Int> = _sentenceIndex.asStateFlow()

    private val _sentenceRanges = MutableStateFlow<List<Pair<Int, Int>>>(emptyList())
    val sentenceRanges: StateFlow<List<Pair<Int, Int>>> = _sentenceRanges.asStateFlow()

    private val _positionMs = MutableStateFlow(0)
    val positionMs: StateFlow<Int> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0)
    val durationMs: StateFlow<Int> = _durationMs.asStateFlow()

    private val focusRequest: AudioFocusRequest = AudioFocusRequest.Builder(
        AudioManager.AUDIOFOCUS_GAIN
    ).setAudioAttributes(
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
    ).setOnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            scope.launch {
                stop()
                onBecomingNoisy()
            }
        }
    }.build()

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                scope.launch {
                    stop()
                    onBecomingNoisy()
                }
            }
        }
    }

    private val utteranceListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {
            if (!matchesSession(utteranceId)) return
            scope.launch {
                _isPlaying.value = true
                if (!previewOnly) {
                    val idx = parseSentenceIndex(utteranceId) ?: return@launch
                    currentSentenceIndex = idx
                    _sentenceIndex.value = idx
                    updateProgressForSentence(idx, 0f)
                }
            }
        }

        override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
            if (!matchesSession(utteranceId) || previewOnly) return
            val sIdx = parseSentenceIndex(utteranceId) ?: return
            val sentence = sentences.getOrNull(sIdx) ?: return
            val absStart = (sentence.startOffset + start).coerceIn(0, currentParagraphText.length)
            val absEnd = (sentence.startOffset + end).coerceIn(absStart, currentParagraphText.length)
            scope.launch {
                _wordRange.value = absStart to absEnd
                val localFrac = if (sentence.text.isNotEmpty()) {
                    end.toFloat() / sentence.text.length.toFloat()
                } else 0f
                updateProgressForSentence(sIdx, localFrac.coerceIn(0f, 1f))
            }
        }

        override fun onDone(utteranceId: String?) {
            if (!matchesSession(utteranceId)) return
            scope.launch {
                if (previewOnly) {
                    previewOnly = false
                    _isPlaying.value = false
                    return@launch
                }
                val idx = parseSentenceIndex(utteranceId) ?: return@launch
                if (idx + 1 < sentences.size) {
                    currentSentenceIndex = idx + 1
                    _sentenceIndex.value = currentSentenceIndex
                    speakSentence(currentSentenceIndex)
                } else {
                    _progress.value = 1f
                    _positionMs.value = _durationMs.value
                    _wordRange.value = null
                    _isPlaying.value = false
                    abandonAudioFocus()
                    onParagraphComplete()
                }
            }
        }

        @Deprecated("Deprecated in API 21")
        override fun onError(utteranceId: String?) {
            if (!matchesSession(utteranceId)) return
            scope.launch {
                _isPlaying.value = false
                abandonAudioFocus()
                onError("Telefon TTS seslendirme hatası oluştu.")
            }
        }

        override fun onError(utteranceId: String?, errorCode: Int) {
            if (!matchesSession(utteranceId)) return
            scope.launch {
                _isPlaying.value = false
                abandonAudioFocus()
                onError("Telefon TTS hatası (kod: $errorCode).")
            }
        }
    }

    suspend fun getInstalledEngines(): List<DeviceTtsEngineInfo> = withContext(Dispatchers.IO) {
        val temp = ensureEngineReady(activeEnginePackage.orEmpty())
        val list = runCatching {
            temp?.engines?.map {
                DeviceTtsEngineInfo(
                    packageName = it.name,
                    label = it.label?.toString()?.takeIf { l -> l.isNotBlank() } ?: it.name
                )
            }.orEmpty()
        }.getOrDefault(emptyList())
        list
    }

    suspend fun getAvailableVoices(enginePackage: String): List<DeviceTtsVoiceInfo> =
        withContext(Dispatchers.IO) {
            val engine = ensureEngineReady(enginePackage) ?: return@withContext emptyList()
            val voices: Set<Voice> = runCatching { engine.voices.orEmpty() }.getOrDefault(emptySet())
            voices
                .sortedWith(
                    compareBy<Voice>(
                        { voicePriority(it.locale) },
                        { it.locale.displayLanguage },
                        { it.isNetworkConnectionRequired },
                        { it.name }
                    )
                )
                .map { v ->
                    val localeTag = v.locale.toLanguageTag()
                    val langName = v.locale.getDisplayName(Locale("tr", "TR"))
                        .replaceFirstChar { it.uppercase(Locale("tr", "TR")) }
                    val cleanName = v.name
                        .substringAfterLast('-')
                        .replace('_', ' ')
                        .take(20)
                    val networkBadge = if (v.isNetworkConnectionRequired) " · Ağ" else " · Çevrimdışı"
                    DeviceTtsVoiceInfo(
                        name = v.name,
                        displayLabel = "$langName ($cleanName)$networkBadge",
                        localeTag = localeTag,
                        isNetwork = v.isNetworkConnectionRequired
                    )
                }
        }

    suspend fun play(
        text: String,
        isHeading: Boolean,
        enginePackage: String,
        voiceName: String,
        speed: Float,
        pitch: Float,
        expressiveMode: Boolean,
        startFromFraction: Float = 0f
    ) {
        stop()
        previewOnly = false
        val engine = ensureEngineReady(enginePackage)
        if (engine == null) {
            onError("Telefon TTS motoru başlatılamadı.")
            return
        }

        if (voiceName.isNotBlank()) {
            applyVoice(engine, voiceName)
        }

        currentParagraphText = text
        currentIsHeading = isHeading
        currentSpeed = speed.coerceIn(0.6f, 2.2f)
        currentPitch = pitch.coerceIn(0.6f, 1.5f)
        currentVolume = 1.0f
        currentExpressive = expressiveMode

        sentences = splitIntoSentences(text)
        _sentenceRanges.value = sentences.map { it.startOffset to it.endOffset }
        val wordCount = text.split(Regex("\\s+")).count { it.isNotBlank() }.coerceAtLeast(1)
        val estimatedMs = ((wordCount / 2.5f) * 1000f / currentSpeed).toInt().coerceAtLeast(1000)
        _durationMs.value = estimatedMs

        val startIdx = if (sentences.isEmpty()) 0 else {
            (startFromFraction.coerceIn(0f, 0.99f) * sentences.size).toInt()
                .coerceIn(0, sentences.lastIndex)
        }
        currentSentenceIndex = startIdx
        _sentenceIndex.value = startIdx
        _wordRange.value = null
        updateProgressForSentence(startIdx, 0f)

        currentSessionId++
        requestAudioFocus()
        registerNoisyReceiver()
        _isPlaying.value = true

        speakSentence(startIdx)
    }

    suspend fun speakSample(
        sampleText: String,
        enginePackage: String,
        voiceName: String,
        speed: Float,
        pitch: Float
    ) {
        stop()
        previewOnly = true
        val engine = ensureEngineReady(enginePackage)
        if (engine == null) {
            onError("Telefon TTS motoru başlatılamadı.")
            return
        }
        if (voiceName.isNotBlank()) applyVoice(engine, voiceName)
        engine.setSpeechRate(speed.coerceIn(0.6f, 2.2f))
        engine.setPitch(pitch.coerceIn(0.6f, 1.5f))
        currentSessionId++
        requestAudioFocus()
        _isPlaying.value = true
        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "s${currentSessionId}_preview")
        }
        engine.speak(sampleText, TextToSpeech.QUEUE_FLUSH, params, "s${currentSessionId}_preview")
    }

    fun seekTo(fraction: Float) {
        if (sentences.isEmpty() || previewOnly) return
        val clamped = fraction.coerceIn(0f, 0.99f)
        val targetIdx = (clamped * sentences.size).toInt().coerceIn(0, sentences.lastIndex)
        currentSentenceIndex = targetIdx
        _sentenceIndex.value = targetIdx
        _wordRange.value = null
        updateProgressForSentence(targetIdx, 0f)
        if (_isPlaying.value) {
            currentSessionId++
            speakSentence(targetIdx)
        }
    }

    fun setVolume(volume: Float) {
        currentVolume = volume.coerceIn(0f, 1f)
    }

    fun updateSpeedAndPitch(speed: Float, pitch: Float) {
        currentSpeed = speed.coerceIn(0.6f, 2.2f)
        currentPitch = pitch.coerceIn(0.6f, 1.5f)
        tts?.let {
            it.setSpeechRate(currentSpeed)
            it.setPitch(currentPitch)
        }
    }

    fun stop() {
        currentSessionId++
        previewOnly = false
        runCatching { tts?.stop() }
        _isPlaying.value = false
        _wordRange.value = null
        abandonAudioFocus()
        unregisterNoisyReceiver()
    }

    fun release() {
        stop()
        runCatching { tts?.shutdown() }
        tts = null
        activeEnginePackage = null
        engineReady = false
    }

    private fun speakSentence(index: Int) {
        val engine = tts ?: return
        val sentence = sentences.getOrNull(index) ?: run {
            _isPlaying.value = false
            onParagraphComplete()
            return
        }

        val plan = if (currentExpressive) {
            ExpressiveNarrator.analyze(sentence.text, isHeading = currentIsHeading && index == 0)
        } else null

        val rate = (currentSpeed * (plan?.deviceRateMultiplier ?: 1f)).coerceIn(0.55f, 2.5f)
        val pitch = (currentPitch * (plan?.devicePitchMultiplier ?: 1f)).coerceIn(0.6f, 1.6f)
        engine.setSpeechRate(rate)
        engine.setPitch(pitch)

        val uttId = "s${currentSessionId}_i$index"
        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, uttId)
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, currentVolume)
        }
        engine.speak(sentence.text, TextToSpeech.QUEUE_FLUSH, params, uttId)
    }

    private suspend fun ensureEngineReady(requestedPackage: String): TextToSpeech? {
        val target = requestedPackage.trim()
        val current = tts
        if (current != null && engineReady && (target.isEmpty() || target == activeEnginePackage)) {
            return current
        }

        return withContext(Dispatchers.Main.immediate) {
            runCatching { tts?.shutdown() }
            tts = null
            engineReady = false

            val initPkg = target.ifEmpty { null }
            val result = suspendCancellableCoroutine<TextToSpeech?> { cont ->
                var created: TextToSpeech? = null
                val listener = TextToSpeech.OnInitListener { status ->
                    if (status == TextToSpeech.SUCCESS) {
                        created?.setOnUtteranceProgressListener(utteranceListener)
                        engineReady = true
                        activeEnginePackage = initPkg ?: created?.defaultEngine
                        if (cont.isActive) cont.resume(created)
                    } else {
                        runCatching { created?.shutdown() }
                        if (cont.isActive) cont.resume(null)
                    }
                }
                created = if (initPkg != null) {
                    TextToSpeech(context.applicationContext, listener, initPkg)
                } else {
                    TextToSpeech(context.applicationContext, listener)
                }
                cont.invokeOnCancellation {
                    runCatching { created.shutdown() }
                }
            }
            tts = result
            result
        }
    }

    private fun applyVoice(engine: TextToSpeech, voiceName: String) {
        val matched = runCatching {
            engine.voices?.firstOrNull { it.name == voiceName }
        }.getOrNull()
        if (matched != null) {
            runCatching { engine.voice = matched }
        }
    }

    private fun splitIntoSentences(text: String): List<Sentence> {
        val result = mutableListOf<Sentence>()
        val regex = Regex("[^.?!…\\n]+[.?!…\"”’]*")
        regex.findAll(text).forEach { m ->
            val raw = m.value
            val trimmed = raw.trim()
            if (trimmed.isNotEmpty()) {
                val leadTrim = raw.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
                val start = m.range.first + leadTrim
                val end = start + trimmed.length
                result += Sentence(trimmed, start, end)
            }
        }
        if (result.isEmpty() && text.isNotBlank()) {
            result += Sentence(text.trim(), 0, text.length)
        }
        return result
    }

    private fun updateProgressForSentence(idx: Int, localFraction: Float) {
        val total = sentences.size.coerceAtLeast(1).toFloat()
        val frac = ((idx.toFloat() + localFraction.coerceIn(0f, 1f)) / total).coerceIn(0f, 1f)
        _progress.value = frac
        _positionMs.value = (frac * _durationMs.value).toInt()
    }

    private fun matchesSession(utteranceId: String?): Boolean {
        if (utteranceId == null) return false
        return utteranceId.startsWith("s${currentSessionId}_")
    }

    private fun parseSentenceIndex(utteranceId: String?): Int? {
        if (utteranceId == null) return null
        return utteranceId.substringAfter("_i", "").toIntOrNull()
    }

    private fun voicePriority(locale: Locale): Int = when (locale.language) {
        "tr" -> 0
        "en" -> 1
        else -> 2
    }

    private fun requestAudioFocus() {
        runCatching { audioManager.requestAudioFocus(focusRequest) }
    }

    private fun abandonAudioFocus() {
        runCatching { audioManager.abandonAudioFocusRequest(focusRequest) }
    }

    private fun registerNoisyReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(noisyReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            context.registerReceiver(noisyReceiver, filter)
        }
        receiverRegistered = true
    }

    private fun unregisterNoisyReceiver() {
        if (!receiverRegistered) return
        runCatching { context.unregisterReceiver(noisyReceiver) }
        receiverRegistered = false
    }
}
