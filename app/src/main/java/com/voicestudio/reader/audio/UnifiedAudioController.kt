package com.voicestudio.reader.audio

import android.content.Context
import com.voicestudio.reader.data.GeminiTranslator
import com.voicestudio.reader.data.GeminiTtsClient
import com.voicestudio.reader.model.AudioSource
import com.voicestudio.reader.model.Chapter
import com.voicestudio.reader.model.ChapterDownloadProgress
import com.voicestudio.reader.model.DeviceTtsEngineInfo
import com.voicestudio.reader.model.DeviceTtsVoiceInfo
import com.voicestudio.reader.model.Paragraph
import com.voicestudio.reader.model.ReaderSettings
import com.voicestudio.reader.model.TtsEngineMode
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
import java.security.MessageDigest

class UnifiedAudioController(
    private val context: Context,
    val geminiClient: GeminiTtsClient,
    val translator: GeminiTranslator,
    private val onParagraphEnded: () -> Unit,
    private val onError: (String) -> Unit,
    private val onFallbackTriggered: (String) -> Unit = {}
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioCacheDir = File(context.filesDir, "audio_cache").apply { mkdirs() }

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isLoadingAudio = MutableStateFlow(false)
    val isLoadingAudio: StateFlow<Boolean> = _isLoadingAudio.asStateFlow()

    private val _progress = MutableStateFlow(0f)
    val progress: StateFlow<Float> = _progress.asStateFlow()

    private val _positionMs = MutableStateFlow(0)
    val positionMs: StateFlow<Int> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0)
    val durationMs: StateFlow<Int> = _durationMs.asStateFlow()

    private val _activeSource = MutableStateFlow(AudioSource.NONE)
    val activeSource: StateFlow<AudioSource> = _activeSource.asStateFlow()

    private val _activeMood = MutableStateFlow("Hazır")
    val activeMood: StateFlow<String> = _activeMood.asStateFlow()

    private val _wordRange = MutableStateFlow<Pair<Int, Int>?>(null)
    val wordRange: StateFlow<Pair<Int, Int>?> = _wordRange.asStateFlow()

    private val _sentenceIndex = MutableStateFlow(0)
    val sentenceIndex: StateFlow<Int> = _sentenceIndex.asStateFlow()

    private val _sentenceRanges = MutableStateFlow<List<Pair<Int, Int>>>(emptyList())
    val sentenceRanges: StateFlow<List<Pair<Int, Int>>> = _sentenceRanges.asStateFlow()

    private val _cachedIds = MutableStateFlow<Set<String>>(emptySet())
    val cachedIds: StateFlow<Set<String>> = _cachedIds.asStateFlow()

    private val _prefetchingIds = MutableStateFlow<Set<String>>(emptySet())
    val prefetchingIds: StateFlow<Set<String>> = _prefetchingIds.asStateFlow()

    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    private val _downloadProgress = MutableStateFlow<ChapterDownloadProgress?>(null)
    val downloadProgress: StateFlow<ChapterDownloadProgress?> = _downloadProgress.asStateFlow()

    private val _activeBatchRange = MutableStateFlow<Pair<Int, Int>?>(null)
    val activeBatchRange: StateFlow<Pair<Int, Int>?> = _activeBatchRange.asStateFlow()

    private var playJob: Job? = null
    private var prefetchJob: Job? = null
    private var downloadJob: Job? = null

    private var activeEngineMode: TtsEngineMode = TtsEngineMode.DEVICE_TTS
    private var lastPlaybackRequest: PlaybackRequest? = null
    private var fallbackAttemptedForCurrent = false
    private var currentVolume: Float = 1.0f

    private val devicePlayer = DeviceTtsPlayer(
        context = context,
        onParagraphComplete = {
            if (activeEngineMode == TtsEngineMode.DEVICE_TTS) onParagraphEnded()
        },
        onBecomingNoisy = { _isPlaying.value = false },
        onError = { msg ->
            _isLoadingAudio.value = false
            _isPlaying.value = false
            onError(msg)
        }
    )

    private val geminiPlayer = GeminiAudioPlayer(
        context = context,
        client = geminiClient,
        onPlaybackComplete = {
            if (activeEngineMode == TtsEngineMode.GEMINI_TTS) onParagraphEnded()
        },
        onBecomingNoisy = { _isPlaying.value = false },
        onError = { msg ->
            _isLoadingAudio.value = false
            _isPlaying.value = false
            if (!tryAutoFallbackToDevice(msg)) {
                onError(msg)
            }
        }
    )

    init {
        scope.launch {
            devicePlayer.isPlaying.collect { playing ->
                if (activeEngineMode == TtsEngineMode.DEVICE_TTS) _isPlaying.value = playing
            }
        }
        scope.launch {
            devicePlayer.progress.collect { p ->
                if (activeEngineMode == TtsEngineMode.DEVICE_TTS) _progress.value = p
            }
        }
        scope.launch {
            devicePlayer.positionMs.collect { pos ->
                if (activeEngineMode == TtsEngineMode.DEVICE_TTS) _positionMs.value = pos
            }
        }
        scope.launch {
            devicePlayer.durationMs.collect { dur ->
                if (activeEngineMode == TtsEngineMode.DEVICE_TTS) _durationMs.value = dur
            }
        }
        scope.launch {
            devicePlayer.wordRange.collect { wr ->
                if (activeEngineMode == TtsEngineMode.DEVICE_TTS) _wordRange.value = wr
            }
        }
        scope.launch {
            devicePlayer.sentenceIndex.collect { si ->
                if (activeEngineMode == TtsEngineMode.DEVICE_TTS) _sentenceIndex.value = si
            }
        }
        scope.launch {
            devicePlayer.sentenceRanges.collect { sr ->
                if (activeEngineMode == TtsEngineMode.DEVICE_TTS) _sentenceRanges.value = sr
            }
        }
        scope.launch {
            geminiPlayer.isPlaying.collect { playing ->
                if (activeEngineMode == TtsEngineMode.GEMINI_TTS) _isPlaying.value = playing
            }
        }
        scope.launch {
            geminiPlayer.progress.collect { p ->
                if (activeEngineMode == TtsEngineMode.GEMINI_TTS) _progress.value = p
            }
        }
        scope.launch {
            geminiPlayer.positionMs.collect { pos ->
                if (activeEngineMode == TtsEngineMode.GEMINI_TTS) _positionMs.value = pos
            }
        }
        scope.launch {
            geminiPlayer.durationMs.collect { dur ->
                if (activeEngineMode == TtsEngineMode.GEMINI_TTS) _durationMs.value = dur
            }
        }
        refreshCacheStats()
    }

    suspend fun getDeviceEngines(): List<DeviceTtsEngineInfo> = devicePlayer.getInstalledEngines()

    suspend fun getDeviceVoices(enginePackage: String): List<DeviceTtsVoiceInfo> =
        devicePlayer.getAvailableVoices(enginePackage)

    fun playParagraph(
        bookTitle: String,
        chapter: Chapter,
        paragraphIndex: Int,
        spokenText: String,
        settings: ReaderSettings,
        translations: Map<String, String> = emptyMap()
    ) {
        stopPlaybackOnly()
        val paragraph = chapter.paragraphs.getOrNull(paragraphIndex) ?: return
        activeEngineMode = settings.ttsEngineMode
        lastPlaybackRequest = PlaybackRequest(
            bookTitle = bookTitle,
            chapter = chapter,
            paragraphIndex = paragraphIndex,
            spokenText = spokenText,
            settings = settings
        )
        fallbackAttemptedForCurrent = false
        setPlaybackVolume(1.0f)

        _wordRange.value = null
        _sentenceRanges.value = emptyList()

        when (settings.ttsEngineMode) {
            TtsEngineMode.DEVICE_TTS -> {
                _activeBatchRange.value = null
                val plan = ExpressiveNarrator.analyze(spokenText, isHeading = paragraph.isHeading)
                _activeMood.value = if (settings.expressiveMode) plan.moodTr else "Düz Anlatım"
                PlaybackServiceBridge.update(
                    PlaybackNotificationState(
                        title = bookTitle,
                        subtitle = "${chapter.title} · P${paragraphIndex + 1}",
                        engineBadge = settings.ttsEngineMode.shortLabelTr,
                        isPlaying = true
                    )
                )
                PlaybackServiceBridge.onStop = { stop() }
                PlaybackForegroundService.start(context)

                _activeSource.value = AudioSource.DEVICE_TTS
                _isLoadingAudio.value = false
                playJob = scope.launch {
                    val effectiveEngine = settings.deviceTtsEnginePackage
                    val voiceName = if (
                        effectiveEngine == YERELSES_PACKAGE && settings.autoSwitchYerelSesLanguage
                    ) {
                        detectYerelSesVoice(spokenText, settings.liveTranslateToTurkish)
                    } else {
                        settings.deviceTtsVoiceName
                    }
                    devicePlayer.play(
                        text = spokenText,
                        isHeading = paragraph.isHeading,
                        enginePackage = effectiveEngine,
                        voiceName = voiceName,
                        speed = settings.playbackSpeed,
                        pitch = settings.deviceTtsPitch,
                        expressiveMode = settings.expressiveMode
                    )
                }
            }

            TtsEngineMode.GEMINI_TTS -> {
                if (settings.geminiApiKey.isBlank()) {
                    _activeBatchRange.value = null
                    _isLoadingAudio.value = false
                    _isPlaying.value = false
                    _activeSource.value = AudioSource.NONE
                    if (!tryAutoFallbackToDevice("API anahtarı eksik")) {
                        onError("Gemini 3.8 TTS için lütfen Ayarlar'dan API anahtarınızı girin.")
                    }
                    return
                }

                val (batchStart, batchEnd, effectiveText, cacheId) = if (settings.geminiBatchMode) {
                    val (s, e, combined) = buildGeminiBatch(
                        chapter = chapter,
                        startIndex = paragraphIndex,
                        translations = translations,
                        liveTranslate = settings.liveTranslateToTurkish
                    )
                    val id = if (e > s) "batch_${chapter.id}_${s}_${e}" else paragraph.id
                    _activeBatchRange.value = s to e
                    BatchSelection(s, e, combined, id)
                } else {
                    _activeBatchRange.value = null
                    BatchSelection(paragraphIndex, paragraphIndex, spokenText, paragraph.id)
                }

                val plan = ExpressiveNarrator.analyze(effectiveText, isHeading = paragraph.isHeading)
                _activeMood.value = if (settings.expressiveMode) plan.moodTr else "Düz Anlatım"

                val rangeLabel = if (batchEnd > batchStart) {
                    "P${batchStart + 1}–${batchEnd + 1}"
                } else {
                    "P${batchStart + 1}"
                }
                PlaybackServiceBridge.update(
                    PlaybackNotificationState(
                        title = bookTitle,
                        subtitle = "${chapter.title} · $rangeLabel",
                        engineBadge = settings.ttsEngineMode.shortLabelTr,
                        isPlaying = true
                    )
                )
                PlaybackServiceBridge.onStop = { stop() }
                PlaybackForegroundService.start(context)

                val stylePrompt = composeGeminiStyle(settings, plan)
                val cacheFile = cacheFileFor(cacheId, effectiveText, settings, stylePrompt)
                val nextPrefetchIdx = batchEnd + 1

                if (cacheFile.exists() && cacheFile.length() > 100) {
                    _activeSource.value = AudioSource.GEMINI_CACHED
                    _isLoadingAudio.value = false
                    geminiPlayer.playWavFile(cacheFile, settings.playbackSpeed)
                    launchPrefetch(chapter, nextPrefetchIdx, settings, translations)
                } else if (settings.geminiStreaming) {
                    _activeSource.value = AudioSource.GEMINI_STREAM
                    _isLoadingAudio.value = true
                    geminiPlayer.streamAndPlay(
                        apiKey = settings.geminiApiKey,
                        modelId = settings.geminiModelId,
                        text = effectiveText,
                        voiceId = settings.effectiveGeminiVoiceId,
                        stylePrompt = stylePrompt,
                        speed = settings.playbackSpeed,
                        cacheFile = cacheFile,
                        onFirstAudioChunk = {
                            _isLoadingAudio.value = false
                        }
                    )
                    launchPrefetch(chapter, nextPrefetchIdx, settings, translations)
                } else {
                    _activeSource.value = AudioSource.GEMINI_CACHED
                    _isLoadingAudio.value = true
                    playJob = scope.launch {
                        val res = geminiClient.synthesizeUnaryToWav(
                            apiKey = settings.geminiApiKey,
                            modelId = settings.geminiModelId,
                            text = effectiveText,
                            voiceId = settings.effectiveGeminiVoiceId,
                            stylePrompt = stylePrompt,
                            outputFile = cacheFile
                        )
                        _isLoadingAudio.value = false
                        res.onSuccess { file ->
                            val newCached = (batchStart..batchEnd).mapNotNull {
                                chapter.paragraphs.getOrNull(it)?.id
                            }
                            _cachedIds.value = _cachedIds.value + newCached
                            refreshCacheStats()
                            geminiPlayer.playWavFile(file, settings.playbackSpeed)
                            launchPrefetch(chapter, nextPrefetchIdx, settings, translations)
                        }.onFailure { ex ->
                            _isPlaying.value = false
                            val msg = ex.localizedMessage ?: "Gemini 3.8 ses üretimi başarısız."
                            if (!tryAutoFallbackToDevice(msg)) {
                                onError(msg)
                            }
                        }
                    }
                }
            }
        }
    }

    fun previewDeviceVoice(settings: ReaderSettings) {
        stopPlaybackOnly()
        activeEngineMode = TtsEngineMode.DEVICE_TTS
        scope.launch {
            devicePlayer.speakSample(
                sampleText = "Merhaba! Bu, telefonunuzun sistem ses motoru denemesidir.",
                enginePackage = settings.deviceTtsEnginePackage,
                voiceName = settings.deviceTtsVoiceName,
                speed = settings.playbackSpeed,
                pitch = settings.deviceTtsPitch
            )
        }
    }

    fun previewGeminiVoice(settings: ReaderSettings, voiceId: String) {
        if (settings.geminiApiKey.isBlank()) {
            onError("Önizleme için önce Gemini API anahtarını girin.")
            return
        }
        stopPlaybackOnly()
        activeEngineMode = TtsEngineMode.GEMINI_TTS
        _isLoadingAudio.value = true
        val sampleText = "Merhaba! Ben $voiceId. Gemini üç nokta sekiz ses motoru ile kitap okumaya hazırım."
        val style = settings.geminiStylePrompt.ifBlank { "warm, natural Turkish audiobook narrator" }
        geminiPlayer.streamAndPlay(
            apiKey = settings.geminiApiKey,
            modelId = settings.geminiModelId,
            text = sampleText,
            voiceId = voiceId,
            stylePrompt = style,
            speed = settings.playbackSpeed,
            cacheFile = null,
            isPreview = true,
            onFirstAudioChunk = { _isLoadingAudio.value = false }
        )
    }

    fun seekTo(fraction: Float) {
        when (activeEngineMode) {
            TtsEngineMode.DEVICE_TTS -> devicePlayer.seekTo(fraction)
            TtsEngineMode.GEMINI_TTS -> geminiPlayer.seekTo(fraction)
        }
    }

    fun updateSpeedAndPitch(speed: Float, pitch: Float) {
        devicePlayer.updateSpeedAndPitch(speed, pitch)
        geminiPlayer.updateSpeed(speed)
    }

    fun setPlaybackVolume(volume: Float) {
        currentVolume = volume.coerceIn(0f, 1f)
        devicePlayer.setVolume(currentVolume)
        geminiPlayer.setVolume(currentVolume)
    }

    private fun tryAutoFallbackToDevice(reason: String): Boolean {
        val req = lastPlaybackRequest ?: return false
        if (!req.settings.autoFallbackToDeviceTts) return false
        if (fallbackAttemptedForCurrent) return false
        val paragraph = req.chapter.paragraphs.getOrNull(req.paragraphIndex) ?: return false

        fallbackAttemptedForCurrent = true
        scope.launch {
            val installed = getDeviceEngines()
            val yerelInstalled = installed.any { it.packageName == YERELSES_PACKAGE }
            val fallbackPackage = when {
                yerelInstalled -> YERELSES_PACKAGE
                req.settings.deviceTtsEnginePackage.isNotBlank() -> req.settings.deviceTtsEnginePackage
                else -> installed.firstOrNull()?.packageName.orEmpty()
            }
            val fallbackLabel = if (fallbackPackage == YERELSES_PACKAGE) "YerelSes TTS" else "Telefon TTS"
            val shortReason = when {
                reason.contains("429") || reason.contains("kota", ignoreCase = true) -> "Kota doldu"
                reason.contains("API anahtarı", ignoreCase = true) -> "API anahtarı eksik"
                else -> "Gemini hatası"
            }

            stopPlaybackOnly()
            activeEngineMode = TtsEngineMode.DEVICE_TTS
            _activeBatchRange.value = null
            _activeSource.value = AudioSource.DEVICE_TTS
            val plan = ExpressiveNarrator.analyze(req.spokenText, isHeading = paragraph.isHeading)
            _activeMood.value = if (req.settings.expressiveMode) plan.moodTr else "Yedek Anlatım"
            PlaybackServiceBridge.update(
                PlaybackNotificationState(
                    title = req.bookTitle,
                    subtitle = "${req.chapter.title} · P${req.paragraphIndex + 1}",
                    engineBadge = fallbackLabel,
                    isPlaying = true
                )
            )
            PlaybackServiceBridge.onStop = { stop() }
            PlaybackForegroundService.start(context)

            onFallbackTriggered("$shortReason → $fallbackLabel ile devam ediliyor")
            val fallbackVoiceName = when {
                fallbackPackage == YERELSES_PACKAGE && req.settings.autoSwitchYerelSesLanguage ->
                    detectYerelSesVoice(req.spokenText, req.settings.liveTranslateToTurkish)
                fallbackPackage == req.settings.deviceTtsEnginePackage ->
                    req.settings.deviceTtsVoiceName
                else -> ""
            }
            devicePlayer.setVolume(currentVolume)
            devicePlayer.play(
                text = req.spokenText,
                isHeading = paragraph.isHeading,
                enginePackage = fallbackPackage,
                voiceName = fallbackVoiceName,
                speed = req.settings.playbackSpeed,
                pitch = req.settings.deviceTtsPitch,
                expressiveMode = req.settings.expressiveMode
            )
        }
        return true
    }

    fun stop() {
        stopPlaybackOnly()
        _activeBatchRange.value = null
        _activeSource.value = AudioSource.NONE
        _activeMood.value = "Hazır"
        PlaybackForegroundService.stop(context)
    }

    private fun stopPlaybackOnly() {
        playJob?.cancel()
        playJob = null
        _isLoadingAudio.value = false
        devicePlayer.stop()
        geminiPlayer.stop()
        _isPlaying.value = false
        _wordRange.value = null
    }

    fun toggleDownloadChapter(
        chapter: Chapter,
        settings: ReaderSettings,
        translations: Map<String, String> = emptyMap()
    ) {
        if (downloadJob?.isActive == true) {
            downloadJob?.cancel()
            downloadJob = null
            _downloadProgress.value = null
            return
        }
        if (settings.ttsEngineMode != TtsEngineMode.GEMINI_TTS || settings.geminiApiKey.isBlank()) {
            onError("Bölüm indirme için Gemini 3.8 TTS ve API anahtarı gereklidir.")
            return
        }

        val items = mutableListOf<BatchSelection>()
        if (settings.geminiBatchMode) {
            var cursor = 0
            while (cursor < chapter.paragraphs.size) {
                while (cursor < chapter.paragraphs.size &&
                    (chapter.paragraphs[cursor].isBreak || chapter.paragraphs[cursor].text.isBlank())
                ) {
                    cursor++
                }
                if (cursor >= chapter.paragraphs.size) break
                val (s, e, combined) = buildGeminiBatch(
                    chapter = chapter,
                    startIndex = cursor,
                    translations = translations,
                    liveTranslate = settings.liveTranslateToTurkish
                )
                if (combined.isNotBlank()) {
                    val id = if (e > s) "batch_${chapter.id}_${s}_${e}" else chapter.paragraphs[s].id
                    items += BatchSelection(s, e, combined, id)
                }
                cursor = (e + 1).coerceAtLeast(cursor + 1)
            }
        } else {
            chapter.paragraphs.forEachIndexed { idx, p ->
                if (!p.isBreak && p.text.isNotBlank()) {
                    val text = if (settings.liveTranslateToTurkish) translations[p.id] ?: p.text else p.text
                    items += BatchSelection(idx, idx, text, p.id)
                }
            }
        }
        if (items.isEmpty()) return

        downloadJob = scope.launch(Dispatchers.IO) {
            var done = 0
            for (batch in items) {
                val plan = ExpressiveNarrator.analyze(batch.text, isHeading = false)
                val style = composeGeminiStyle(settings, plan)
                val file = cacheFileFor(batch.cacheId, batch.text, settings, style)
                if (!file.exists() || file.length() < 100) {
                    _downloadProgress.value = ChapterDownloadProgress(
                        chapterId = chapter.id,
                        completed = done,
                        total = items.size,
                        isRunning = true
                    )
                    geminiClient.synthesizeUnaryToWav(
                        apiKey = settings.geminiApiKey,
                        modelId = settings.geminiModelId,
                        text = batch.text,
                        voiceId = settings.effectiveGeminiVoiceId,
                        stylePrompt = style,
                        outputFile = file
                    ).onSuccess {
                        val ids = (batch.startIndex..batch.endIndex).mapNotNull {
                            chapter.paragraphs.getOrNull(it)?.id
                        }
                        _cachedIds.value = _cachedIds.value + ids
                    }
                } else {
                    val ids = (batch.startIndex..batch.endIndex).mapNotNull {
                        chapter.paragraphs.getOrNull(it)?.id
                    }
                    _cachedIds.value = _cachedIds.value + ids
                }
                done++
                _downloadProgress.value = ChapterDownloadProgress(
                    chapterId = chapter.id,
                    completed = done,
                    total = items.size,
                    isRunning = done < items.size
                )
            }
            refreshCacheStats()
            _downloadProgress.value = null
        }
    }

    fun clearCache() {
        scope.launch(Dispatchers.IO) {
            audioCacheDir.listFiles()?.forEach { it.delete() }
            _cachedIds.value = emptySet()
            _cacheSizeBytes.value = 0L
        }
    }

    fun refreshCacheStats(paragraphs: List<Paragraph> = emptyList(), settings: ReaderSettings? = null) {
        scope.launch(Dispatchers.IO) {
            val files = audioCacheDir.listFiles().orEmpty()
            val bytes = files.sumOf { it.length() }
            _cacheSizeBytes.value = bytes
            if (paragraphs.isNotEmpty() && settings != null) {
                val ids = mutableSetOf<String>()
                for (p in paragraphs) {
                    val plan = ExpressiveNarrator.analyze(p.text, isHeading = p.isHeading)
                    val style = composeGeminiStyle(settings, plan)
                    val file = cacheFileFor(p.id, p.text, settings, style)
                    if (file.exists() && file.length() > 100) ids += p.id
                }
                _cachedIds.value = ids
            }
        }
    }

    private fun launchPrefetch(
        chapter: Chapter,
        startIndex: Int,
        settings: ReaderSettings,
        translations: Map<String, String> = emptyMap()
    ) {
        if (settings.ttsEngineMode != TtsEngineMode.GEMINI_TTS) return
        if (settings.prefetchCount <= 0 || settings.geminiApiKey.isBlank()) return
        prefetchJob?.cancel()
        prefetchJob = scope.launch(Dispatchers.IO) {
            var cursor = startIndex
            repeat(settings.prefetchCount) {
                while (cursor < chapter.paragraphs.size &&
                    (chapter.paragraphs[cursor].isBreak || chapter.paragraphs[cursor].text.isBlank())
                ) {
                    cursor++
                }
                if (cursor >= chapter.paragraphs.size) return@launch

                val selection = if (settings.geminiBatchMode) {
                    val (s, e, combined) = buildGeminiBatch(
                        chapter = chapter,
                        startIndex = cursor,
                        translations = translations,
                        liveTranslate = settings.liveTranslateToTurkish
                    )
                    val id = if (e > s) "batch_${chapter.id}_${s}_${e}" else chapter.paragraphs[s].id
                    BatchSelection(s, e, combined, id)
                } else {
                    val p = chapter.paragraphs[cursor]
                    val t = if (settings.liveTranslateToTurkish) translations[p.id] ?: p.text else p.text
                    BatchSelection(cursor, cursor, t, p.id)
                }

                val plan = ExpressiveNarrator.analyze(selection.text, isHeading = false)
                val style = composeGeminiStyle(settings, plan)
                val file = cacheFileFor(selection.cacheId, selection.text, settings, style)
                val rangeIds = (selection.startIndex..selection.endIndex).mapNotNull {
                    chapter.paragraphs.getOrNull(it)?.id
                }
                if (file.exists() && file.length() > 100) {
                    _cachedIds.value = _cachedIds.value + rangeIds
                } else {
                    _prefetchingIds.value = _prefetchingIds.value + rangeIds
                    geminiClient.synthesizeUnaryToWav(
                        apiKey = settings.geminiApiKey,
                        modelId = settings.geminiModelId,
                        text = selection.text,
                        voiceId = settings.effectiveGeminiVoiceId,
                        stylePrompt = style,
                        outputFile = file
                    ).onSuccess {
                        _cachedIds.value = _cachedIds.value + rangeIds
                        refreshCacheStats()
                    }
                    _prefetchingIds.value = _prefetchingIds.value - rangeIds.toSet()
                }
                cursor = (selection.endIndex + 1).coerceAtLeast(cursor + 1)
            }
        }
    }

    private fun buildGeminiBatch(
        chapter: Chapter,
        startIndex: Int,
        translations: Map<String, String>,
        liveTranslate: Boolean
    ): Triple<Int, Int, String> {
        val sb = StringBuilder()
        var lastIncluded = startIndex
        var count = 0
        var i = startIndex
        while (i < chapter.paragraphs.size && count < MAX_BATCH_PARAGRAPHS) {
            val p = chapter.paragraphs[i]
            if (p.isBreak || p.text.isBlank()) {
                i++
                continue
            }
            val text = if (liveTranslate) translations[p.id] ?: p.text else p.text
            val extraLen = if (sb.isEmpty()) text.length else text.length + 2
            if (count > 0 && sb.length + extraLen > MAX_BATCH_CHARS) break
            if (sb.isNotEmpty()) sb.append("\n\n")
            sb.append(text.trim())
            lastIncluded = i
            count++
            i++
        }
        return Triple(startIndex, lastIncluded, sb.toString())
    }

    private data class BatchSelection(
        val startIndex: Int,
        val endIndex: Int,
        val text: String,
        val cacheId: String
    )

    private data class PlaybackRequest(
        val bookTitle: String,
        val chapter: Chapter,
        val paragraphIndex: Int,
        val spokenText: String,
        val settings: ReaderSettings
    )

    private fun detectYerelSesVoice(text: String, liveTranslateToTurkish: Boolean): String {
        if (liveTranslateToTurkish) return YERELSES_TR_VOICE
        if (text.any { it in TURKISH_SPECIAL_CHARS }) return YERELSES_TR_VOICE
        val words = text.lowercase().split(Regex("[^a-zçğıöşü]+"))
        var trHits = 0
        for (w in words) {
            if (w in TURKISH_COMMON_WORDS) {
                trHits++
                if (trHits >= 2) return YERELSES_TR_VOICE
            }
        }
        return YERELSES_EN_VOICE
    }

    companion object {
        const val MAX_BATCH_CHARS = 3_200
        const val MAX_BATCH_PARAGRAPHS = 15
        const val YERELSES_PACKAGE = "com.antigravity.yerelses"
        private const val YERELSES_TR_VOICE = "yerelses-tr-m1"
        private const val YERELSES_EN_VOICE = "yerelses-en-f1"
        private val TURKISH_SPECIAL_CHARS = setOf('ç', 'ğ', 'ı', 'ö', 'ş', 'ü', 'Ç', 'Ğ', 'İ', 'Ö', 'Ş', 'Ü')
        private val TURKISH_COMMON_WORDS = setOf("ve", "bir", "bu", "için", "ile", "ama", "olan", "olarak", "değil")
    }

    private fun composeGeminiStyle(settings: ReaderSettings, plan: ExpressivePlan): String {
        val base = settings.geminiStylePrompt.trim()
        return if (settings.expressiveMode) {
            if (base.isEmpty()) plan.geminiStyleHint else "$base, ${plan.geminiStyleHint}"
        } else {
            base
        }
    }

    private fun cacheFileFor(
        paragraphId: String,
        text: String,
        settings: ReaderSettings,
        stylePrompt: String
    ): File {
        val key = "${settings.geminiModelId}|${settings.effectiveGeminiVoiceId}|$stylePrompt|$text"
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
        val hex = digest.take(8).joinToString("") { "%02x".format(it) }
        val safeId = paragraphId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return File(audioCacheDir, "${safeId}_$hex.wav")
    }

    fun release() {
        stop()
        prefetchJob?.cancel()
        downloadJob?.cancel()
        devicePlayer.release()
        geminiPlayer.release()
        scope.cancel()
    }
}
