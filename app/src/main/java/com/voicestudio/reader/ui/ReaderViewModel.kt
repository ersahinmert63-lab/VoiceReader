package com.voicestudio.reader.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.voicestudio.reader.audio.PlaybackServiceBridge
import com.voicestudio.reader.audio.UnifiedAudioController
import com.voicestudio.reader.data.BookRepository
import com.voicestudio.reader.data.GeminiTranslator
import com.voicestudio.reader.data.GeminiTtsClient
import com.voicestudio.reader.data.SettingsStore
import com.voicestudio.reader.model.AudioSource
import com.voicestudio.reader.model.Book
import com.voicestudio.reader.model.Bookmark
import com.voicestudio.reader.model.Chapter
import com.voicestudio.reader.model.ChapterDownloadProgress
import com.voicestudio.reader.model.DeviceTtsEngineInfo
import com.voicestudio.reader.model.DeviceTtsVoiceInfo
import com.voicestudio.reader.model.GeminiConnectionState
import com.voicestudio.reader.model.GeminiVoicePreset
import com.voicestudio.reader.model.LibraryBookSummary
import com.voicestudio.reader.model.ReaderFontFamily
import com.voicestudio.reader.model.ReaderSettings
import com.voicestudio.reader.model.ReaderThemeMode
import com.voicestudio.reader.model.ReadingStats
import com.voicestudio.reader.model.SearchResultItem
import com.voicestudio.reader.model.SleepTimerMode
import com.voicestudio.reader.model.TtsEngineMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReaderUiState(
    val book: Book? = null,
    val library: List<LibraryBookSummary> = emptyList(),
    val isImportingBook: Boolean = false,
    val chapterIndex: Int = 0,
    val activeParagraphIndex: Int = 0,
    val settings: ReaderSettings = ReaderSettings(),
    val isPlaying: Boolean = false,
    val isLoadingAudio: Boolean = false,
    val playbackProgress: Float = 0f,
    val playbackPositionMs: Int = 0,
    val playbackDurationMs: Int = 0,
    val activeSource: AudioSource = AudioSource.NONE,
    val activeMood: String = "Hazır",
    val activeBatchRange: Pair<Int, Int>? = null,
    val cachedIds: Set<String> = emptySet(),
    val prefetchingIds: Set<String> = emptySet(),
    val translations: Map<String, String> = emptyMap(),
    val chapterDownload: ChapterDownloadProgress? = null,
    val cacheSizeBytes: Long = 0L,
    val geminiConnection: GeminiConnectionState = GeminiConnectionState.Idle,
    val remoteGeminiVoices: List<GeminiVoicePreset> = emptyList(),
    val deviceTtsEngines: List<DeviceTtsEngineInfo> = emptyList(),
    val deviceTtsVoices: List<DeviceTtsVoiceInfo> = emptyList(),
    val statusBanner: String? = null,
    val errorBanner: String? = null,
    val ttsWordRange: Pair<Int, Int>? = null,
    val ttsSentenceIndex: Int = 0,
    val ttsSentenceRanges: List<Pair<Int, Int>> = emptyList(),
    val bookmarks: List<Bookmark> = emptyList(),
    val bookProgressMap: Map<String, Float> = emptyMap(),
    val sleepTimerMode: SleepTimerMode = SleepTimerMode.OFF,
    val sleepTimerRemainingSec: Int? = null,
    val readingStats: ReadingStats = ReadingStats(),
    val recapText: String? = null,
    val isLoadingRecap: Boolean = false,
    val recapError: String? = null,
    val focusReadingMode: Boolean = false
) {
    val activeChapter: Chapter?
        get() = book?.chapters?.getOrNull(chapterIndex)
}

class ReaderViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsStore = SettingsStore(application)
    private val bookRepository = BookRepository(application)
    private val geminiTtsClient = GeminiTtsClient()
    private val geminiTranslator = GeminiTranslator(application)

    private val audioController = UnifiedAudioController(
        context = application,
        geminiClient = geminiTtsClient,
        translator = geminiTranslator,
        onParagraphEnded = { advanceToNextParagraph(autoPlay = true) },
        onError = { msg -> showError(msg) },
        onFallbackTriggered = { msg -> showStatus(msg) }
    )

    private var sleepTimerJob: Job? = null
    private var listeningTickerJob: Job? = null

    private val _uiState = MutableStateFlow(ReaderUiState(settings = settingsStore.load()))
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    init {
        PlaybackServiceBridge.onTogglePlayPause = { togglePlayPause() }
        PlaybackServiceBridge.onPrevious = { skipParagraph(-1) }
        PlaybackServiceBridge.onNext = { skipParagraph(1) }

        observeAudioFlows()
        loadInitialData()
        refreshDeviceTts()
    }

    private fun observeAudioFlows() {
        viewModelScope.launch {
            audioController.isPlaying.collect { playing ->
                _uiState.update { it.copy(isPlaying = playing) }
                if (playing) startListeningTicker() else stopListeningTicker()
            }
        }
        viewModelScope.launch {
            audioController.isLoadingAudio.collect { v -> _uiState.update { it.copy(isLoadingAudio = v) } }
        }
        viewModelScope.launch {
            audioController.progress.collect { v -> _uiState.update { it.copy(playbackProgress = v) } }
        }
        viewModelScope.launch {
            audioController.positionMs.collect { v -> _uiState.update { it.copy(playbackPositionMs = v) } }
        }
        viewModelScope.launch {
            audioController.durationMs.collect { v -> _uiState.update { it.copy(playbackDurationMs = v) } }
        }
        viewModelScope.launch {
            audioController.activeSource.collect { v -> _uiState.update { it.copy(activeSource = v) } }
        }
        viewModelScope.launch {
            audioController.activeMood.collect { v -> _uiState.update { it.copy(activeMood = v) } }
        }
        viewModelScope.launch {
            audioController.activeBatchRange.collect { v -> _uiState.update { it.copy(activeBatchRange = v) } }
        }
        viewModelScope.launch {
            audioController.cachedIds.collect { v -> _uiState.update { it.copy(cachedIds = v) } }
        }
        viewModelScope.launch {
            audioController.prefetchingIds.collect { v -> _uiState.update { it.copy(prefetchingIds = v) } }
        }
        viewModelScope.launch {
            audioController.cacheSizeBytes.collect { v -> _uiState.update { it.copy(cacheSizeBytes = v) } }
        }
        viewModelScope.launch {
            audioController.downloadProgress.collect { v -> _uiState.update { it.copy(chapterDownload = v) } }
        }
        viewModelScope.launch {
            audioController.wordRange.collect { v -> _uiState.update { it.copy(ttsWordRange = v) } }
        }
        viewModelScope.launch {
            audioController.sentenceIndex.collect { v -> _uiState.update { it.copy(ttsSentenceIndex = v) } }
        }
        viewModelScope.launch {
            audioController.sentenceRanges.collect { v -> _uiState.update { it.copy(ttsSentenceRanges = v) } }
        }
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            val library = bookRepository.listLibrary()
            val bookmarks = settingsStore.loadBookmarks()
            val stats = settingsStore.loadReadingStats()
            val settings = _uiState.value.settings
            val book = bookRepository.loadBookById(settings.activeBookId)
                .getOrElse { bookRepository.loadBundledBook() }
            val (savedCh, savedP) = settingsStore.loadPosition(book.id)
            val safeCh = savedCh.coerceIn(0, (book.chapters.size - 1).coerceAtLeast(0))
            val chapter = book.chapters.getOrNull(safeCh)
            val safeP = savedP.coerceIn(0, ((chapter?.paragraphs?.size ?: 1) - 1).coerceAtLeast(0))
            val progressMap = computeBookProgressMap(library, book.id, safeCh)
            val cachedRecap = geminiTranslator.getCachedRecap(book.id, safeCh)

            _uiState.update {
                it.copy(
                    book = book,
                    library = library,
                    bookmarks = bookmarks,
                    readingStats = stats,
                    recapText = cachedRecap,
                    recapError = null,
                    bookProgressMap = progressMap,
                    chapterIndex = safeCh,
                    activeParagraphIndex = safeP
                )
            }
            if (chapter != null) {
                audioController.refreshCacheStats(chapter.paragraphs, settings)
                loadCachedTranslations(book.id, chapter)
            }
            if (settings.geminiApiKey.isNotBlank()) {
                testGeminiConnection(silent = true)
            }
        }
    }

    fun refreshDeviceTts(enginePackageOverride: String? = null) {
        viewModelScope.launch {
            val engines = audioController.getDeviceEngines()
            val pkg = enginePackageOverride ?: _uiState.value.settings.deviceTtsEnginePackage
            val voices = audioController.getDeviceVoices(pkg)
            _uiState.update {
                it.copy(
                    deviceTtsEngines = engines,
                    deviceTtsVoices = voices
                )
            }
        }
    }

    fun selectEngineMode(mode: TtsEngineMode) {
        val current = _uiState.value
        val wasPlaying = current.isPlaying
        audioController.stop()
        updateSettings { it.copy(ttsEngineMode = mode) }
        showStatus("${mode.labelTr} seçildi")
        if (wasPlaying) {
            playParagraph(current.activeParagraphIndex)
        }
    }

    fun toggleQuickEngine() {
        val next = if (_uiState.value.settings.ttsEngineMode == TtsEngineMode.DEVICE_TTS) {
            TtsEngineMode.GEMINI_TTS
        } else {
            TtsEngineMode.DEVICE_TTS
        }
        selectEngineMode(next)
    }

    fun updateSettings(transform: (ReaderSettings) -> ReaderSettings) {
        val updated = transform(_uiState.value.settings)
        settingsStore.save(updated)
        _uiState.update { it.copy(settings = updated) }
        audioController.updateSpeedAndPitch(updated.playbackSpeed, updated.deviceTtsPitch)
        _uiState.value.activeChapter?.let { ch ->
            audioController.refreshCacheStats(ch.paragraphs, updated)
        }
    }

    fun setThemeMode(mode: ReaderThemeMode) = updateSettings { it.copy(themeMode = mode) }

    fun setFontSize(sizeSp: Float) = updateSettings { it.copy(fontSizeSp = sizeSp.coerceIn(13f, 26f)) }

    fun setFontFamily(family: ReaderFontFamily) = updateSettings { it.copy(fontFamily = family) }

    fun setLineHeight(multiplier: Float) = updateSettings {
        it.copy(lineHeightMultiplier = multiplier.coerceIn(1.30f, 2.00f))
    }

    fun setAutoFallbackToDeviceTts(enabled: Boolean) = updateSettings {
        it.copy(autoFallbackToDeviceTts = enabled)
    }

    fun setAutoSwitchYerelSesLanguage(enabled: Boolean) = updateSettings {
        it.copy(autoSwitchYerelSesLanguage = enabled)
    }

    fun setSentenceFocusHighlight(enabled: Boolean) = updateSettings {
        it.copy(sentenceFocusHighlight = enabled)
    }

    fun toggleFocusReadingMode() {
        _uiState.update { it.copy(focusReadingMode = !it.focusReadingMode) }
    }

    fun setDailyGoalMinutes(minutes: Int) {
        val safe = minutes.coerceIn(5, 180)
        val updated = _uiState.value.readingStats.copy(dailyGoalMinutes = safe)
        settingsStore.saveReadingStats(updated)
        _uiState.update { it.copy(readingStats = updated) }
        showStatus("Günlük hedef: $safe dk")
    }

    fun updateBookmarkNote(bookmarkId: String, note: String) {
        val trimmed = note.trim()
        val updated = _uiState.value.bookmarks.map { bm ->
            if (bm.id == bookmarkId) bm.copy(note = trimmed) else bm
        }
        settingsStore.saveBookmarks(updated)
        _uiState.update { it.copy(bookmarks = updated) }
        showStatus(if (trimmed.isEmpty()) "Not temizlendi" else "Not kaydedildi")
    }

    fun buildBookmarksMarkdown(): String {
        val state = _uiState.value
        val activeBook = state.book
        val target = state.bookmarks
        if (target.isEmpty()) return ""
        val sb = StringBuilder()
        sb.appendLine("# VoiceReader Yer İmleri & Notlar")
        if (activeBook != null) {
            sb.appendLine()
            sb.appendLine("**Aktif Kitap:** ${activeBook.title} — ${activeBook.author}")
        }
        sb.appendLine()
        val grouped = target.groupBy { it.bookId }
        for ((bookId, list) in grouped) {
            val title = state.library.firstOrNull { it.id == bookId }?.title ?: bookId
            sb.appendLine("## $title")
            sb.appendLine()
            list.sortedWith(compareBy({ it.chapterIndex }, { it.paragraphIndex })).forEach { bm ->
                sb.appendLine("### Bölüm ${bm.chapterIndex + 1}: ${bm.chapterTitle} (P${bm.paragraphIndex + 1})")
                sb.appendLine("> ${bm.excerpt}")
                if (bm.note.isNotBlank()) {
                    sb.appendLine()
                    sb.appendLine("**Not:** ${bm.note}")
                }
                sb.appendLine()
            }
        }
        return sb.toString().trim()
    }

    fun exportBookmarksToUri(uri: Uri) {
        val md = buildBookmarksMarkdown()
        if (md.isBlank()) {
            showError("Dışa aktarılacak yer imi yok.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(md.toByteArray(Charsets.UTF_8))
                } ?: throw IllegalStateException("Dosya açılamadı.")
            }.onSuccess {
                withContext(Dispatchers.Main.immediate) {
                    showStatus("Notlar Markdown olarak kaydedildi")
                }
            }.onFailure { ex ->
                withContext(Dispatchers.Main.immediate) {
                    showError("Dışa aktarma hatası: ${ex.localizedMessage ?: "Bilinmiyor"}")
                }
            }
        }
    }

    fun requestRecap(forceRefresh: Boolean = false) {
        val state = _uiState.value
        val book = state.book ?: return
        val chapter = state.activeChapter ?: return
        val apiKey = state.settings.geminiApiKey.trim()
        if (apiKey.isEmpty()) {
            _uiState.update {
                it.copy(recapError = "Özet için Ayarlar'dan Gemini API anahtarı girin.")
            }
            return
        }

        val collected = StringBuilder()
        // Include up to active paragraph in current chapter, plus end of previous chapter if early
        val currentSlice = chapter.paragraphs
            .take((state.activeParagraphIndex + 1).coerceAtLeast(1))
            .filter { !it.isBreak && it.text.isNotBlank() }
            .joinToString("\n\n") { it.text }
        if (currentSlice.length < 1500 && state.chapterIndex > 0) {
            val prev = book.chapters.getOrNull(state.chapterIndex - 1)
            val prevTail = prev?.paragraphs
                ?.filter { !it.isBreak && it.text.isNotBlank() }
                ?.takeLast(12)
                ?.joinToString("\n\n") { it.text }
                .orEmpty()
            if (prevTail.isNotBlank()) {
                collected.append(prevTail).append("\n\n")
            }
        }
        collected.append(currentSlice)

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingRecap = true, recapError = null) }
            val res = geminiTranslator.summarizeRecap(
                apiKey = apiKey,
                bookId = book.id,
                bookTitle = book.title,
                chapterIndex = state.chapterIndex,
                chapterTitle = chapter.title,
                recentText = collected.toString(),
                forceRefresh = forceRefresh
            )
            res.onSuccess { text ->
                _uiState.update {
                    it.copy(isLoadingRecap = false, recapText = text, recapError = null)
                }
            }.onFailure { ex ->
                _uiState.update {
                    it.copy(
                        isLoadingRecap = false,
                        recapError = ex.localizedMessage ?: "Özet oluşturulamadı."
                    )
                }
            }
        }
    }

    private fun startListeningTicker() {
        if (listeningTickerJob?.isActive == true) return
        listeningTickerJob = viewModelScope.launch {
            var sinceSave = 0
            while (isActive) {
                delay(1000L)
                val today = LocalDate.now()
                val todayStr = today.toString()
                val yesterdayStr = today.minusDays(1).toString()
                _uiState.update { s ->
                    val st = s.readingStats
                    val isNewDay = st.lastActiveDate != todayStr
                    val newTodaySec = if (isNewDay) 1 else st.todayListeningSec + 1
                    val newStreak = when {
                        !isNewDay -> st.streakDays.coerceAtLeast(1)
                        st.lastActiveDate == yesterdayStr -> st.streakDays + 1
                        else -> 1
                    }
                    s.copy(
                        readingStats = st.copy(
                            todayListeningSec = newTodaySec,
                            totalListeningSec = st.totalListeningSec + 1,
                            streakDays = newStreak,
                            lastActiveDate = todayStr
                        )
                    )
                }
                sinceSave++
                if (sinceSave >= 15) {
                    sinceSave = 0
                    settingsStore.saveReadingStats(_uiState.value.readingStats)
                }
            }
        }
    }

    private fun stopListeningTicker() {
        val wasActive = listeningTickerJob?.isActive == true
        listeningTickerJob?.cancel()
        listeningTickerJob = null
        if (wasActive) {
            settingsStore.saveReadingStats(_uiState.value.readingStats)
        }
    }

    fun setSleepTimer(mode: SleepTimerMode) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        audioController.setPlaybackVolume(1.0f)

        val minutes = mode.minutes
        if (mode == SleepTimerMode.OFF) {
            _uiState.update { it.copy(sleepTimerMode = SleepTimerMode.OFF, sleepTimerRemainingSec = null) }
            showStatus("Uyku zamanlayıcısı kapatıldı")
            return
        }
        if (mode == SleepTimerMode.END_OF_CHAPTER) {
            _uiState.update { it.copy(sleepTimerMode = SleepTimerMode.END_OF_CHAPTER, sleepTimerRemainingSec = null) }
            showStatus("Bölüm sonunda okuma duracak")
            return
        }
        if (minutes != null) {
            val totalSec = minutes * 60
            _uiState.update { it.copy(sleepTimerMode = mode, sleepTimerRemainingSec = totalSec) }
            showStatus("Uyku zamanlayıcısı: ${mode.labelTr}")
            sleepTimerJob = viewModelScope.launch {
                var remaining = totalSec
                while (remaining > 0) {
                    delay(1000L)
                    remaining--
                    _uiState.update { it.copy(sleepTimerRemainingSec = remaining) }
                    if (remaining in 1..10) {
                        val fade = 0.1f + 0.9f * (remaining.toFloat() / 10f)
                        audioController.setPlaybackVolume(fade)
                    }
                }
                audioController.stop()
                audioController.setPlaybackVolume(1.0f)
                _uiState.update { it.copy(sleepTimerMode = SleepTimerMode.OFF, sleepTimerRemainingSec = null) }
                showStatus("Uyku zamanlayıcısı sona erdi")
            }
        }
    }

    fun toggleBookmark(paragraphIndex: Int) {
        val state = _uiState.value
        val book = state.book ?: return
        val chapter = state.activeChapter ?: return
        val paragraph = chapter.paragraphs.getOrNull(paragraphIndex) ?: return
        if (paragraph.isBreak || paragraph.text.isBlank()) return

        val existing = state.bookmarks.firstOrNull {
            it.bookId == book.id && it.chapterIndex == state.chapterIndex && it.paragraphIndex == paragraphIndex
        }
        val updated = if (existing != null) {
            showStatus("Yer imi kaldırıldı")
            state.bookmarks.filterNot { it.id == existing.id }
        } else {
            val clean = paragraph.text.trim().replace(Regex("\\s+"), " ")
            val excerpt = if (clean.length > 110) clean.take(110).trimEnd() + "…" else clean
            showStatus("Yer imi eklendi")
            listOf(
                Bookmark(
                    id = UUID.randomUUID().toString(),
                    bookId = book.id,
                    chapterIndex = state.chapterIndex,
                    chapterTitle = chapter.title,
                    paragraphIndex = paragraphIndex,
                    excerpt = excerpt,
                    createdAtMs = System.currentTimeMillis()
                )
            ) + state.bookmarks
        }
        settingsStore.saveBookmarks(updated)
        _uiState.update { it.copy(bookmarks = updated) }
    }

    fun deleteBookmark(bookmarkId: String) {
        val updated = _uiState.value.bookmarks.filterNot { it.id == bookmarkId }
        settingsStore.saveBookmarks(updated)
        _uiState.update { it.copy(bookmarks = updated) }
        showStatus("Yer imi silindi")
    }

    fun jumpToBookmark(bookmark: Bookmark) {
        val currentBookId = _uiState.value.book?.id
        if (bookmark.bookId == currentBookId) {
            jumpToPosition(bookmark.chapterIndex, bookmark.paragraphIndex)
        } else {
            viewModelScope.launch {
                audioController.stop()
                bookRepository.loadBookById(bookmark.bookId).onSuccess { book ->
                    val safeCh = bookmark.chapterIndex.coerceIn(0, (book.chapters.size - 1).coerceAtLeast(0))
                    val ch = book.chapters.getOrNull(safeCh)
                    val safeP = bookmark.paragraphIndex.coerceIn(0, ((ch?.paragraphs?.size ?: 1) - 1).coerceAtLeast(0))
                    val updatedSettings = _uiState.value.settings.copy(
                        activeBookId = book.id,
                        lastChapterIndex = safeCh,
                        lastParagraphIndex = safeP
                    )
                    settingsStore.save(updatedSettings)
                    settingsStore.savePosition(book.id, safeCh, safeP)
                    _uiState.update {
                        it.copy(
                            book = book,
                            settings = updatedSettings,
                            chapterIndex = safeCh,
                            activeParagraphIndex = safeP,
                            bookProgressMap = computeBookProgressMap(it.library, book.id, safeCh)
                        )
                    }
                    if (ch != null) {
                        audioController.refreshCacheStats(ch.paragraphs, updatedSettings)
                        loadCachedTranslations(book.id, ch)
                    }
                }
            }
        }
    }

    fun searchInBook(query: String): List<SearchResultItem> {
        val trLocale = Locale("tr", "TR")
        val q = query.trim().lowercase(trLocale)
        if (q.length < 2) return emptyList()
        val book = _uiState.value.book ?: return emptyList()
        val results = mutableListOf<SearchResultItem>()
        for (ch in book.chapters) {
            for ((pIdx, p) in ch.paragraphs.withIndex()) {
                if (p.isBreak || p.text.isBlank()) continue
                val lowered = p.text.lowercase(trLocale)
                val matchPos = lowered.indexOf(q)
                if (matchPos >= 0) {
                    val start = (matchPos - 36).coerceAtLeast(0)
                    val end = (matchPos + q.length + 54).coerceAtMost(p.text.length)
                    val prefix = if (start > 0) "…" else ""
                    val suffix = if (end < p.text.length) "…" else ""
                    val snippet = prefix + p.text.substring(start, end).replace(Regex("\\s+"), " ").trim() + suffix
                    results += SearchResultItem(
                        chapterIndex = ch.index,
                        chapterTitle = ch.title,
                        paragraphIndex = pIdx,
                        snippet = snippet
                    )
                    if (results.size >= 80) return results
                }
            }
        }
        return results
    }

    fun jumpToPosition(chapterIndex: Int, paragraphIndex: Int) {
        val state = _uiState.value
        val book = state.book ?: return
        val safeCh = chapterIndex.coerceIn(0, (book.chapters.size - 1).coerceAtLeast(0))
        val chapter = book.chapters.getOrNull(safeCh) ?: return
        val safeP = paragraphIndex.coerceIn(0, (chapter.paragraphs.size - 1).coerceAtLeast(0))
        val wasPlaying = state.isPlaying
        audioController.stop()
        _uiState.update {
            it.copy(
                chapterIndex = safeCh,
                activeParagraphIndex = safeP,
                playbackProgress = 0f,
                playbackPositionMs = 0,
                playbackDurationMs = 0,
                bookProgressMap = computeBookProgressMap(it.library, book.id, safeCh)
            )
        }
        settingsStore.savePosition(book.id, safeCh, safeP)
        audioController.refreshCacheStats(chapter.paragraphs, state.settings)
        loadCachedTranslations(book.id, chapter)
        if (wasPlaying) playParagraph(safeP)
    }

    private fun computeBookProgressMap(
        library: List<LibraryBookSummary>,
        activeBookId: String? = null,
        activeChapterIndex: Int? = null
    ): Map<String, Float> {
        val map = mutableMapOf<String, Float>()
        for (item in library) {
            val chIdx = if (item.id == activeBookId && activeChapterIndex != null) {
                activeChapterIndex
            } else {
                settingsStore.loadPosition(item.id).first
            }
            val total = item.chapterCount.coerceAtLeast(1)
            map[item.id] = ((chIdx + 1).toFloat() / total.toFloat()).coerceIn(0f, 1f)
        }
        return map
    }

    fun setPlaybackSpeed(speed: Float) = updateSettings {
        it.copy(playbackSpeed = speed.coerceIn(0.6f, 2.2f))
    }

    fun cyclePlaybackSpeed() {
        val speeds = listOf(0.8f, 1.0f, 1.2f, 1.4f, 1.6f, 1.8f, 2.0f)
        val cur = _uiState.value.settings.playbackSpeed
        val next = speeds.firstOrNull { it > cur + 0.05f } ?: speeds.first()
        setPlaybackSpeed(next)
    }

    fun toggleExpressiveMode() = updateSettings { it.copy(expressiveMode = !it.expressiveMode) }

    fun toggleLiveTranslate() {
        val next = !_uiState.value.settings.liveTranslateToTurkish
        updateSettings { it.copy(liveTranslateToTurkish = next) }
        if (next) {
            ensureTranslationForParagraph(_uiState.value.activeParagraphIndex)
        }
    }

    fun selectDeviceEngine(packageName: String) {
        updateSettings { it.copy(deviceTtsEnginePackage = packageName, deviceTtsVoiceName = "") }
        refreshDeviceTts(packageName)
    }

    fun selectDeviceVoice(voiceName: String) = updateSettings {
        it.copy(deviceTtsVoiceName = voiceName)
    }

    fun setGeminiApiKey(apiKey: String) {
        updateSettings { it.copy(geminiApiKey = apiKey.trim()) }
    }

    fun testGeminiConnection(silent: Boolean = false) {
        val key = _uiState.value.settings.geminiApiKey.trim()
        if (key.isEmpty()) {
            _uiState.update {
                it.copy(geminiConnection = GeminiConnectionState.Error("API anahtarı girilmedi."))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(geminiConnection = GeminiConnectionState.Checking) }
            val result = geminiTtsClient.verifyConnection(key)
            _uiState.update { it.copy(geminiConnection = result) }
            if (result is GeminiConnectionState.Connected) {
                if (!silent) showStatus("Gemini 3.8 bağlantısı başarılı")
                fetchRemoteGeminiVoices()
            } else if (result is GeminiConnectionState.Error && !silent) {
                showError(result.message)
            }
        }
    }

    fun fetchRemoteGeminiVoices() {
        val key = _uiState.value.settings.geminiApiKey.trim()
        if (key.isEmpty()) return
        viewModelScope.launch {
            geminiTtsClient.listRemoteVoices(key).onSuccess { voices ->
                _uiState.update { it.copy(remoteGeminiVoices = voices) }
            }
        }
    }

    fun previewCurrentDeviceVoice() = audioController.previewDeviceVoice(_uiState.value.settings)

    fun previewGeminiVoice(voiceId: String) =
        audioController.previewGeminiVoice(_uiState.value.settings, voiceId)

    fun togglePlayPause() {
        val state = _uiState.value
        if (state.isPlaying || state.isLoadingAudio) {
            audioController.stop()
        } else {
            playParagraph(state.activeParagraphIndex)
        }
    }

    fun playParagraph(index: Int) {
        val state = _uiState.value
        val book = state.book ?: return
        val chapter = state.activeChapter ?: return
        val safeIdx = index.coerceIn(0, (chapter.paragraphs.size - 1).coerceAtLeast(0))
        val paragraph = chapter.paragraphs.getOrNull(safeIdx) ?: return

        if (paragraph.isBreak || paragraph.text.isBlank()) {
            if (safeIdx + 1 < chapter.paragraphs.size) {
                playParagraph(safeIdx + 1)
            }
            return
        }

        _uiState.update { it.copy(activeParagraphIndex = safeIdx, errorBanner = null) }
        settingsStore.savePosition(book.id, state.chapterIndex, safeIdx)

        val settings = state.settings
        if (settings.liveTranslateToTurkish) {
            viewModelScope.launch {
                val trText = resolveOrFetchTranslation(book.id, chapter, safeIdx)
                val spoken = trText ?: paragraph.text
                audioController.playParagraph(book.title, chapter, safeIdx, spoken, settings, _uiState.value.translations)
            }
        } else {
            audioController.playParagraph(book.title, chapter, safeIdx, paragraph.text, settings, state.translations)
        }
    }

    fun selectParagraph(index: Int) {
        val state = _uiState.value
        val book = state.book ?: return
        val chapter = state.activeChapter ?: return
        val safeIdx = index.coerceIn(0, (chapter.paragraphs.size - 1).coerceAtLeast(0))
        _uiState.update { it.copy(activeParagraphIndex = safeIdx) }
        settingsStore.savePosition(book.id, state.chapterIndex, safeIdx)
        if (state.isPlaying || state.isLoadingAudio) {
            playParagraph(safeIdx)
        } else if (state.settings.liveTranslateToTurkish) {
            ensureTranslationForParagraph(safeIdx)
        }
    }

    fun skipParagraph(delta: Int) {
        val state = _uiState.value
        val chapter = state.activeChapter ?: return
        val batch = state.activeBatchRange
        var target = if (batch != null) {
            if (delta > 0) batch.second + 1 else batch.first - 1
        } else {
            state.activeParagraphIndex + delta
        }
        while (target in chapter.paragraphs.indices &&
            (chapter.paragraphs[target].isBreak || chapter.paragraphs[target].text.isBlank())
        ) {
            target += delta
        }
        if (target in chapter.paragraphs.indices) {
            if (state.isPlaying) {
                playParagraph(target)
            } else {
                selectParagraph(target)
            }
        } else if (delta > 0) {
            val nextCh = state.chapterIndex + 1
            if (nextCh < (state.book?.chapters?.size ?: 0)) {
                selectChapter(nextCh, autoPlay = state.isPlaying)
            } else {
                audioController.stop()
            }
        }
    }

    private fun advanceToNextParagraph(autoPlay: Boolean) {
        val state = _uiState.value
        val chapter = state.activeChapter ?: return
        val batch = state.activeBatchRange
        var next = if (batch != null) batch.second + 1 else state.activeParagraphIndex + 1
        while (next < chapter.paragraphs.size &&
            (chapter.paragraphs[next].isBreak || chapter.paragraphs[next].text.isBlank())
        ) {
            next++
        }
        if (next < chapter.paragraphs.size) {
            if (autoPlay) playParagraph(next) else selectParagraph(next)
        } else if (state.sleepTimerMode == SleepTimerMode.END_OF_CHAPTER) {
            audioController.stop()
            _uiState.update { it.copy(sleepTimerMode = SleepTimerMode.OFF, sleepTimerRemainingSec = null) }
            showStatus("Bölüm sonu: uyku zamanlayıcısı durdurdu")
        } else if (state.chapterIndex + 1 < (state.book?.chapters?.size ?: 0)) {
            selectChapter(state.chapterIndex + 1, autoPlay = autoPlay)
        } else {
            audioController.stop()
            showStatus("Kitabın sonuna ulaşıldı")
        }
    }

    fun selectChapter(index: Int, autoPlay: Boolean = false) {
        val state = _uiState.value
        val book = state.book ?: return
        val safeCh = index.coerceIn(0, (book.chapters.size - 1).coerceAtLeast(0))
        val chapter = book.chapters.getOrNull(safeCh) ?: return
        audioController.stop()
        _uiState.update {
            it.copy(
                chapterIndex = safeCh,
                activeParagraphIndex = 0,
                playbackProgress = 0f,
                playbackPositionMs = 0,
                playbackDurationMs = 0,
                recapText = geminiTranslator.getCachedRecap(book.id, safeCh),
                recapError = null,
                bookProgressMap = computeBookProgressMap(it.library, book.id, safeCh)
            )
        }
        settingsStore.savePosition(book.id, safeCh, 0)
        audioController.refreshCacheStats(chapter.paragraphs, state.settings)
        loadCachedTranslations(book.id, chapter)
        if (autoPlay) playParagraph(0)
    }

    fun seekTo(fraction: Float) = audioController.seekTo(fraction)

    fun toggleDownloadChapter() {
        val state = _uiState.value
        val chapter = state.activeChapter ?: return
        audioController.toggleDownloadChapter(chapter, state.settings, state.translations)
    }

    fun clearCache() {
        audioController.clearCache()
        showStatus("Ses önbelleği temizlendi")
    }

    fun openLibraryBook(bookId: String) {
        viewModelScope.launch {
            audioController.stop()
            bookRepository.loadBookById(bookId).onSuccess { book ->
                val (savedCh, savedP) = settingsStore.loadPosition(book.id)
                val safeCh = savedCh.coerceIn(0, (book.chapters.size - 1).coerceAtLeast(0))
                val chapter = book.chapters.getOrNull(safeCh)
                val safeP = savedP.coerceIn(0, ((chapter?.paragraphs?.size ?: 1) - 1).coerceAtLeast(0))
                val updatedSettings = _uiState.value.settings.copy(
                    activeBookId = book.id,
                    lastChapterIndex = safeCh,
                    lastParagraphIndex = safeP
                )
                settingsStore.save(updatedSettings)
                _uiState.update {
                    it.copy(
                        book = book,
                        settings = updatedSettings,
                        chapterIndex = safeCh,
                        activeParagraphIndex = safeP,
                        recapText = geminiTranslator.getCachedRecap(book.id, safeCh),
                        recapError = null,
                        bookProgressMap = computeBookProgressMap(it.library, book.id, safeCh)
                    )
                }
                if (chapter != null) {
                    audioController.refreshCacheStats(chapter.paragraphs, updatedSettings)
                    loadCachedTranslations(book.id, chapter)
                }
                showStatus("${book.title} açıldı")
            }.onFailure {
                showError("Kitap açılamadı: ${it.localizedMessage}")
            }
        }
    }

    fun importBookFile(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isImportingBook = true) }
            bookRepository.importBook(uri).onSuccess { book ->
                val library = bookRepository.listLibrary()
                _uiState.update { it.copy(library = library, isImportingBook = false) }
                openLibraryBook(book.id)
                showStatus("${book.title} kütüphaneye eklendi")
            }.onFailure { ex ->
                _uiState.update { it.copy(isImportingBook = false) }
                showError(ex.localizedMessage ?: "Kitap içe aktarılamadı.")
            }
        }
    }

    fun importPastedText(title: String, rawText: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isImportingBook = true) }
            bookRepository.importPastedText(title, rawText).onSuccess { book ->
                val library = bookRepository.listLibrary()
                _uiState.update { it.copy(library = library, isImportingBook = false) }
                openLibraryBook(book.id)
                showStatus("Metin okunmaya hazır")
            }.onFailure { ex ->
                _uiState.update { it.copy(isImportingBook = false) }
                showError(ex.localizedMessage ?: "Metin eklenemedi.")
            }
        }
    }

    fun deleteLibraryBook(bookId: String) {
        viewModelScope.launch {
            bookRepository.deleteImportedBook(bookId).onSuccess {
                val library = bookRepository.listLibrary()
                _uiState.update { it.copy(library = library) }
                if (_uiState.value.book?.id == bookId) {
                    openLibraryBook("dark-matter")
                }
                showStatus("Kitap silindi")
            }
        }
    }

    fun dismissError() = _uiState.update { it.copy(errorBanner = null) }

    fun dismissStatus() = _uiState.update { it.copy(statusBanner = null) }

    private fun showError(message: String) {
        _uiState.update { it.copy(errorBanner = message, statusBanner = null) }
    }

    private fun showStatus(message: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(statusBanner = message) }
            delay(2400)
            if (_uiState.value.statusBanner == message) {
                _uiState.update { it.copy(statusBanner = null) }
            }
        }
    }

    private fun loadCachedTranslations(bookId: String, chapter: Chapter) {
        val map = mutableMapOf<String, String>()
        for (p in chapter.paragraphs) {
            geminiTranslator.getCached(bookId, p.id)?.let { map[p.id] = it }
        }
        _uiState.update { it.copy(translations = map) }
    }

    private fun ensureTranslationForParagraph(paragraphIndex: Int) {
        val state = _uiState.value
        val book = state.book ?: return
        val chapter = state.activeChapter ?: return
        viewModelScope.launch {
            resolveOrFetchTranslation(book.id, chapter, paragraphIndex)
        }
    }

    private suspend fun resolveOrFetchTranslation(
        bookId: String,
        chapter: Chapter,
        paragraphIndex: Int
    ): String? {
        val p = chapter.paragraphs.getOrNull(paragraphIndex) ?: return null
        _uiState.value.translations[p.id]?.let { return it }
        val apiKey = _uiState.value.settings.geminiApiKey
        if (apiKey.isBlank()) return null

        val prev = chapter.paragraphs.getOrNull(paragraphIndex - 1)?.text
        val next = chapter.paragraphs.getOrNull(paragraphIndex + 1)?.text
        val res = geminiTranslator.translateParagraph(apiKey, bookId, p.id, p.text, prev, next)
        return res.getOrNull()?.also { tr ->
            _uiState.update { it.copy(translations = it.translations + (p.id to tr)) }
        }
    }

    override fun onCleared() {
        stopListeningTicker()
        sleepTimerJob?.cancel()
        audioController.release()
        super.onCleared()
    }
}

fun estimateRemainingMinutes(state: ReaderUiState): Pair<Int, Int> {
    val book = state.book ?: return 0 to 0
    val chapter = state.activeChapter ?: return 0 to 0
    val wpm = (150f * state.settings.playbackSpeed).coerceAtLeast(80f)
    val chRemainingWords = chapter.paragraphs
        .drop(state.activeParagraphIndex.coerceAtLeast(0))
        .sumOf { p ->
            if (p.isBreak || p.text.isBlank()) 0 else p.text.split(Regex("\\s+")).count { it.isNotBlank() }
        }
    val laterChaptersWords = book.chapters
        .drop((state.chapterIndex + 1).coerceAtLeast(0))
        .sumOf { it.wordCount.coerceAtLeast(0) }
    val chMin = kotlin.math.ceil(chRemainingWords / wpm).toInt().coerceAtLeast(if (chRemainingWords > 0) 1 else 0)
    val totalMin = kotlin.math.ceil((chRemainingWords + laterChaptersWords) / wpm).toInt()
        .coerceAtLeast(if (chRemainingWords + laterChaptersWords > 0) 1 else 0)
    return chMin to totalMin
}
