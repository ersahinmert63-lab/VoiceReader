package com.voicestudio.reader.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voicestudio.reader.model.Paragraph
import com.voicestudio.reader.model.ReaderFontFamily
import com.voicestudio.reader.model.SleepTimerMode
import com.voicestudio.reader.model.TtsEngineMode
import java.util.Locale
import com.voicestudio.reader.ui.ReaderUiState
import com.voicestudio.reader.ui.ReaderViewModel
import com.voicestudio.reader.ui.components.AudioDock
import com.voicestudio.reader.ui.components.MidnightAmbientGlow
import com.voicestudio.reader.ui.components.ReaderMotion
import com.voicestudio.reader.ui.components.ReadingProgressRail
import com.voicestudio.reader.ui.components.VoiceReaderEasing
import com.voicestudio.reader.ui.components.pressBounce
import com.voicestudio.reader.ui.estimateRemainingMinutes
import com.voicestudio.reader.ui.theme.LocalReaderPalette

private enum class ActiveSheet { NONE, LIBRARY, CHAPTERS, SEARCH_BOOKMARKS, SETTINGS }

private val BookmarkGold = Color(0xFFF5B73B)

@Composable
fun ReaderScreen(
    state: ReaderUiState,
    viewModel: ReaderViewModel,
    onPickBookFile: () -> Unit,
    onExportNotesMarkdown: () -> Unit = {},
    onShareNotesMarkdown: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalReaderPalette.current
    val settings = state.settings
    val configuration = LocalConfiguration.current
    val isFoldableExpanded = configuration.screenWidthDp >= 600

    var activeSheet by rememberSaveable { mutableStateOf(ActiveSheet.NONE) }
    val listState = rememberLazyListState()

    val isGemini = settings.ttsEngineMode == TtsEngineMode.GEMINI_TTS
    val engineAccent by animateColorAsState(
        targetValue = if (isGemini) palette.accentSecondary else palette.accent,
        animationSpec = tween(280, easing = VoiceReaderEasing),
        label = "screenAccent"
    )

    val voiceLabel = remember(settings, state.deviceTtsVoices) {
        if (isGemini) {
            val custom = settings.geminiCustomVoiceId.trim()
            if (custom.isNotEmpty()) custom.take(14) else settings.geminiVoiceId
        } else {
            val found = state.deviceTtsVoices.firstOrNull { it.name == settings.deviceTtsVoiceName }
            found?.localeTag?.uppercase() ?: "Varsayılan"
        }
    }

    val bookmarkedParagraphs = remember(state.bookmarks, state.book?.id, state.chapterIndex) {
        val bid = state.book?.id ?: return@remember emptySet<Int>()
        state.bookmarks
            .filter { it.bookId == bid && it.chapterIndex == state.chapterIndex }
            .map { it.paragraphIndex }
            .toSet()
    }

    val sleepTimerBadge = remember(state.sleepTimerMode, state.sleepTimerRemainingSec) {
        when {
            state.sleepTimerMode == SleepTimerMode.END_OF_CHAPTER -> "🌙 Bölüm"
            state.sleepTimerRemainingSec != null -> {
                val sec = state.sleepTimerRemainingSec
                String.format(Locale.US, "🌙 %d:%02d", sec / 60, sec % 60)
            }
            else -> null
        }
    }

    LaunchedEffect(state.chapterIndex, state.activeParagraphIndex, settings.autoScroll) {
        if (settings.autoScroll && state.activeChapter != null) {
            val target = state.activeParagraphIndex.coerceAtLeast(0)
            runCatching { listState.animateScrollToItem(target) }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        // Slowly drifting ambient aura in Night mode (drawBehind, zero recomposition)
        MidnightAmbientGlow(isGeminiActive = isGemini)

        // Adaptive layout: side chapters pane on unfolded Oppo Find N5 inner screen
        Row(modifier = Modifier.fillMaxSize()) {
            if (isFoldableExpanded && !state.focusReadingMode && state.book != null && state.book.chapters.size > 1) {
                Surface(
                    color = palette.surfaceGlass,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier
                        .width(230.dp)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = state.book.title,
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Bölümler",
                            color = palette.textMuted,
                            fontSize = 11.sp
                        )
                        Spacer(Modifier.height(10.dp))
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(bottom = 16.dp)
                        ) {
                            itemsIndexed(
                                items = state.book.chapters,
                                key = { _, ch -> ch.id },
                                contentType = { _, _ -> "side_ch" }
                            ) { idx, ch ->
                                val active = idx == state.chapterIndex
                                val iSource = remember { MutableInteractionSource() }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .pressBounce(iSource, 0.96f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (active) engineAccent.copy(alpha = 0.16f) else Color.Transparent)
                                        .clickable(iSource, null) { viewModel.selectChapter(idx) }
                                        .padding(horizontal = 10.dp, vertical = 9.dp)
                                ) {
                                    Text(
                                        text = "${idx + 1}. ${ch.title}",
                                        color = if (active) engineAccent else palette.textSecondary,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Main Reading Area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.TopCenter
            ) {
                AnimatedContent(
                    targetState = state.activeChapter,
                    transitionSpec = { ReaderMotion.chapterContentTransform() },
                    label = "chapterSwitch"
                ) { chapter ->
                    if (chapter == null) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Kitap yükleniyor…",
                                color = palette.textSecondary,
                                fontSize = 15.sp
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxHeight()
                                .widthIn(max = 680.dp)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = if (state.focusReadingMode) 48.dp else 112.dp,
                                bottom = if (state.focusReadingMode) 96.dp else 186.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(
                                items = chapter.paragraphs,
                                key = { _, p -> p.id },
                                contentType = { _, p -> if (p.isBreak) "break" else if (p.isHeading) "heading" else "para" }
                            ) { idx, paragraph ->
                                ParagraphItem(
                                    paragraph = paragraph,
                                    isActive = idx == state.activeParagraphIndex,
                                    isInActiveBatch = state.activeBatchRange?.let { idx in it.first..it.second } == true,
                                    isPlaying = state.isPlaying,
                                    isCached = paragraph.id in state.cachedIds,
                                    isBookmarked = idx in bookmarkedParagraphs,
                                    fontSizeSp = settings.fontSizeSp,
                                    fontFamily = settings.fontFamily,
                                    lineHeightMultiplier = settings.lineHeightMultiplier,
                                    accent = engineAccent,
                                    wordRange = if (idx == state.activeParagraphIndex) state.ttsWordRange else null,
                                    sentenceRanges = if (idx == state.activeParagraphIndex) state.ttsSentenceRanges else emptyList(),
                                    sentenceIndex = if (idx == state.activeParagraphIndex) state.ttsSentenceIndex else -1,
                                    sentenceFocusHighlight = settings.sentenceFocusHighlight,
                                    focusReadingMode = state.focusReadingMode,
                                    translation = state.translations[paragraph.id],
                                    showBilingual = settings.showBilingualText,
                                    onClick = { viewModel.selectParagraph(idx) },
                                    onLongClick = { viewModel.toggleBookmark(idx) }
                                )
                            }
                        }
                    }
                }

                // Soft top/bottom edge fade scrims so scrolled text melts smoothly under glass bars
                Spacer(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(112.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    palette.background.copy(alpha = 0.96f),
                                    palette.background.copy(alpha = 0.72f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Spacer(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(178.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    palette.background.copy(alpha = 0.78f),
                                    palette.background.copy(alpha = 0.98f)
                                )
                            )
                        )
                )

                // Floating Top Glass Bar (hidden in Focus Mode)
                androidx.compose.animation.AnimatedVisibility(
                    visible = !state.focusReadingMode,
                    enter = fadeIn(tween(220)),
                    exit = fadeOut(tween(180)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .widthIn(max = 720.dp)
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    TopGlassBar(
                        bookTitle = state.book?.title ?: "VoiceReader",
                        chapterTitle = state.activeChapter?.title ?: "Hazır",
                        chapterProgress = (state.activeParagraphIndex + 1).toFloat() /
                            (state.activeChapter?.paragraphs?.size ?: 1).coerceAtLeast(1).toFloat(),
                        engineMode = settings.ttsEngineMode,
                        engineAccent = engineAccent,
                        showChaptersButton = !isFoldableExpanded,
                        onOpenLibrary = { activeSheet = ActiveSheet.LIBRARY },
                        onOpenChapters = { activeSheet = ActiveSheet.CHAPTERS },
                        onOpenSearchBookmarks = { activeSheet = ActiveSheet.SEARCH_BOOKMARKS },
                        onToggleEngine = { viewModel.toggleQuickEngine() },
                        onOpenSettings = { activeSheet = ActiveSheet.SETTINGS }
                    )
                }

                // Transient Status / Error Banner
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .widthIn(max = 600.dp)
                        .statusBarsPadding()
                        .padding(top = 72.dp, start = 16.dp, end = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AnimatedVisibility(
                        visible = state.errorBanner != null,
                        enter = ReaderMotion.bannerEnter(),
                        exit = ReaderMotion.bannerExit()
                    ) {
                        state.errorBanner?.let { msg ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = palette.elevated,
                                border = BorderStroke(1.dp, palette.danger.copy(alpha = 0.6f)),
                                shadowElevation = 10.dp
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                ) {
                                    Text(
                                        text = msg,
                                        color = palette.danger,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Kapat",
                                        tint = palette.textMuted,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable { viewModel.dismissError() }
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = state.errorBanner == null && state.statusBanner != null,
                        enter = ReaderMotion.bannerEnter(),
                        exit = ReaderMotion.bannerExit()
                    ) {
                        state.statusBanner?.let { msg ->
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = palette.elevated,
                                border = BorderStroke(1.dp, engineAccent.copy(alpha = 0.55f)),
                                shadowElevation = 8.dp
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = engineAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = msg,
                                        color = palette.textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Floating Audio Dock (hidden in Focus Mode)
                androidx.compose.animation.AnimatedVisibility(
                    visible = !state.focusReadingMode,
                    enter = fadeIn(tween(220)),
                    exit = fadeOut(tween(180)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .widthIn(max = 700.dp)
                        .navigationBarsPadding()
                ) {
                    AudioDock(
                        engineMode = settings.ttsEngineMode,
                        voiceLabel = voiceLabel,
                        moodLabel = state.activeMood,
                        paragraphIndex = state.activeParagraphIndex,
                        paragraphCount = (state.activeChapter?.paragraphs?.size ?: 1).coerceAtLeast(1),
                        activeBatchRange = state.activeBatchRange,
                        isPlaying = state.isPlaying,
                        isLoadingAudio = state.isLoadingAudio,
                        expressiveMode = settings.expressiveMode,
                        liveTranslateEnabled = settings.liveTranslateToTurkish,
                        playbackSpeed = settings.playbackSpeed,
                        sleepTimerBadge = sleepTimerBadge,
                        progress = state.playbackProgress,
                        positionMs = state.playbackPositionMs,
                        durationMs = state.playbackDurationMs,
                        onPlayPause = { viewModel.togglePlayPause() },
                        onPrevParagraph = { viewModel.skipParagraph(-1) },
                        onNextParagraph = { viewModel.skipParagraph(1) },
                        onSeek = { viewModel.seekTo(it) },
                        onCycleSpeed = { viewModel.cyclePlaybackSpeed() },
                        onToggleExpressive = { viewModel.toggleExpressiveMode() },
                        onToggleTranslate = { viewModel.toggleLiveTranslate() },
                        onOpenTtsSettings = { activeSheet = ActiveSheet.SETTINGS }
                    )
                }

                // Exit Focus Mode compact pill
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.focusReadingMode,
                    enter = fadeIn(tween(200)),
                    exit = fadeOut(tween(160)),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(16.dp)
                ) {
                    val exitI = remember { MutableInteractionSource() }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .pressBounce(exitI, 0.90f)
                            .clip(RoundedCornerShape(99.dp))
                            .background(palette.surfaceGlass)
                            .border(1.dp, engineAccent.copy(alpha = 0.6f), RoundedCornerShape(99.dp))
                            .clickable(exitI, null) { viewModel.toggleFocusReadingMode() }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Rounded.FullscreenExit, contentDescription = null, tint = engineAccent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Odak Modundan Çık", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Scrim & Animated Sheets
        AnimatedVisibility(
            visible = activeSheet != ActiveSheet.NONE,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(180))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.52f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { activeSheet = ActiveSheet.NONE }
            )
        }

        AnimatedVisibility(
            visible = activeSheet == ActiveSheet.LIBRARY,
            enter = ReaderMotion.sheetEnter(),
            exit = ReaderMotion.sheetExit(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 680.dp)
                .navigationBarsPadding()
        ) {
            LibrarySheet(
                books = state.library,
                activeBookId = state.book?.id.orEmpty(),
                bookProgressMap = state.bookProgressMap,
                isImporting = state.isImportingBook,
                onSelectBook = { viewModel.openLibraryBook(it) },
                onDeleteBook = { viewModel.deleteLibraryBook(it) },
                onAddBookFile = onPickBookFile,
                onImportPastedText = { title, text -> viewModel.importPastedText(title, text) },
                onClose = { activeSheet = ActiveSheet.NONE }
            )
        }

        AnimatedVisibility(
            visible = activeSheet == ActiveSheet.CHAPTERS,
            enter = ReaderMotion.sheetEnter(),
            exit = ReaderMotion.sheetExit(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 680.dp)
                .navigationBarsPadding()
        ) {
            ChaptersSheet(
                chapters = state.book?.chapters.orEmpty(),
                activeChapterIndex = state.chapterIndex,
                onSelectChapter = { viewModel.selectChapter(it) },
                onClose = { activeSheet = ActiveSheet.NONE }
            )
        }

        AnimatedVisibility(
            visible = activeSheet == ActiveSheet.SEARCH_BOOKMARKS,
            enter = ReaderMotion.sheetEnter(),
            exit = ReaderMotion.sheetExit(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 680.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            val (remChMin, remBookMin) = remember(state.book?.id, state.chapterIndex, state.activeParagraphIndex, settings.playbackSpeed) {
                estimateRemainingMinutes(state)
            }
            SearchAndBookmarksSheet(
                bookTitle = state.book?.title ?: "VoiceReader",
                chapterTitle = state.activeChapter?.title ?: "Bölüm",
                bookmarks = state.bookmarks,
                readingStats = state.readingStats,
                remainingChapterMinutes = remChMin,
                remainingBookMinutes = remBookMin,
                recapText = state.recapText,
                isLoadingRecap = state.isLoadingRecap,
                recapError = state.recapError,
                onSearch = { q -> viewModel.searchInBook(q) },
                onJumpToSearchResult = { r -> viewModel.jumpToPosition(r.chapterIndex, r.paragraphIndex) },
                onJumpToBookmark = { bm -> viewModel.jumpToBookmark(bm) },
                onUpdateBookmarkNote = { id, note -> viewModel.updateBookmarkNote(id, note) },
                onDeleteBookmark = { id -> viewModel.deleteBookmark(id) },
                onExportNotesMarkdown = onExportNotesMarkdown,
                onShareNotesMarkdown = onShareNotesMarkdown,
                onRequestRecap = { force -> viewModel.requestRecap(force) },
                onSetDailyGoalMinutes = { m -> viewModel.setDailyGoalMinutes(m) },
                onEnterFocusMode = { if (!state.focusReadingMode) viewModel.toggleFocusReadingMode() },
                onClose = { activeSheet = ActiveSheet.NONE }
            )
        }

        AnimatedVisibility(
            visible = activeSheet == ActiveSheet.SETTINGS,
            enter = ReaderMotion.sheetEnter(),
            exit = ReaderMotion.sheetExit(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 680.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            TtsSettingsSheet(
                state = state,
                onSelectEngineMode = { viewModel.selectEngineMode(it) },
                onSelectDeviceEngine = { viewModel.selectDeviceEngine(it) },
                onSelectDeviceVoice = { viewModel.selectDeviceVoice(it) },
                onRefreshDeviceTts = { viewModel.refreshDeviceTts() },
                onPreviewDeviceVoice = { viewModel.previewCurrentDeviceVoice() },
                onUpdateDevicePitch = { p -> viewModel.updateSettings { it.copy(deviceTtsPitch = p) } },
                onUpdateGeminiApiKey = { viewModel.setGeminiApiKey(it) },
                onTestGeminiConnection = { viewModel.testGeminiConnection(false) },
                onSelectGeminiModel = { id -> viewModel.updateSettings { it.copy(geminiModelId = id) } },
                onSelectGeminiVoice = { v -> viewModel.updateSettings { it.copy(geminiVoiceId = v) } },
                onUpdateCustomVoiceId = { v -> viewModel.updateSettings { it.copy(geminiCustomVoiceId = v) } },
                onUpdateGeminiStyle = { s -> viewModel.updateSettings { it.copy(geminiStylePrompt = s) } },
                onToggleGeminiStreaming = { en -> viewModel.updateSettings { it.copy(geminiStreaming = en) } },
                onToggleGeminiBatchMode = { en -> viewModel.updateSettings { it.copy(geminiBatchMode = en) } },
                onToggleAutoFallback = { en -> viewModel.setAutoFallbackToDeviceTts(en) },
                onPreviewGeminiVoice = { v -> viewModel.previewGeminiVoice(v) },
                onSetPrefetchCount = { c -> viewModel.updateSettings { it.copy(prefetchCount = c) } },
                onToggleDownloadChapter = { viewModel.toggleDownloadChapter() },
                onClearCache = { viewModel.clearCache() },
                onSetSpeed = { viewModel.setPlaybackSpeed(it) },
                onSetFontSize = { viewModel.setFontSize(it) },
                onSetFontFamily = { viewModel.setFontFamily(it) },
                onSetLineHeight = { viewModel.setLineHeight(it) },
                onSetSleepTimer = { viewModel.setSleepTimer(it) },
                onSetThemeMode = { viewModel.setThemeMode(it) },
                onToggleAutoScroll = { en -> viewModel.updateSettings { it.copy(autoScroll = en) } },
                onToggleBilingual = { en -> viewModel.updateSettings { it.copy(showBilingualText = en) } },
                onToggleAutoYerelSesLang = { en -> viewModel.setAutoSwitchYerelSesLanguage(en) },
                onToggleSentenceFocus = { en -> viewModel.setSentenceFocusHighlight(en) },
                onToggleFocusMode = {
                    viewModel.toggleFocusReadingMode()
                    activeSheet = ActiveSheet.NONE
                },
                onClose = { activeSheet = ActiveSheet.NONE }
            )
        }
    }
}

@Composable
private fun TopGlassBar(
    bookTitle: String,
    chapterTitle: String,
    chapterProgress: Float,
    engineMode: TtsEngineMode,
    engineAccent: Color,
    showChaptersButton: Boolean,
    onOpenLibrary: () -> Unit,
    onOpenChapters: () -> Unit,
    onOpenSearchBookmarks: () -> Unit,
    onToggleEngine: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalReaderPalette.current
    val haptic = LocalHapticFeedback.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = palette.surfaceGlass,
        border = BorderStroke(1.dp, palette.borderStrong),
        shadowElevation = if (palette.isDark) 14.dp else 6.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: Library, Chapters & Search/Bookmarks
            Row(verticalAlignment = Alignment.CenterVertically) {
                TopIconBtn(Icons.AutoMirrored.Rounded.MenuBook, "Kütüphane", onOpenLibrary)
                if (showChaptersButton) {
                    Spacer(Modifier.width(4.dp))
                    TopIconBtn(Icons.AutoMirrored.Rounded.FormatListBulleted, "Bölümler", onOpenChapters)
                }
                Spacer(Modifier.width(4.dp))
                TopIconBtn(Icons.Rounded.Search, "Arama ve yer imleri", onOpenSearchBookmarks)
            }

            // Center: Book & Chapter title
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = bookTitle,
                    color = palette.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = chapterTitle,
                    color = palette.textMuted,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Right: One-tap Engine Badge + Settings
            Row(verticalAlignment = Alignment.CenterVertically) {
                val badgeI = remember { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .pressBounce(badgeI, 0.90f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(engineAccent.copy(alpha = 0.16f))
                        .border(1.dp, engineAccent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .clickable(badgeI, null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleEngine()
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = if (engineMode == TtsEngineMode.GEMINI_TTS) {
                            Icons.Rounded.AutoAwesome
                        } else {
                            Icons.Rounded.PhoneAndroid
                        },
                        contentDescription = "Motor değiştir",
                        tint = engineAccent,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (engineMode == TtsEngineMode.GEMINI_TTS) "Gemini" else "Telefon",
                        color = engineAccent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.width(4.dp))
                TopIconBtn(Icons.Rounded.Tune, "Ses ayarları", onOpenSettings)
            }
        }
        ReadingProgressRail(
            progress = chapterProgress,
            accent = engineAccent,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .padding(horizontal = 14.dp)
        )
        }
    }
}

@Composable
private fun TopIconBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    val palette = LocalReaderPalette.current
    val iSource = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(34.dp)
            .pressBounce(iSource, 0.86f)
            .clip(CircleShape)
            .background(palette.surfacePill)
            .clickable(iSource, null, onClick = onClick)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = palette.textPrimary,
            modifier = Modifier.size(18.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ParagraphItem(
    paragraph: Paragraph,
    isActive: Boolean,
    isInActiveBatch: Boolean,
    isPlaying: Boolean,
    isCached: Boolean,
    isBookmarked: Boolean,
    fontSizeSp: Float,
    fontFamily: ReaderFontFamily,
    lineHeightMultiplier: Float,
    accent: Color,
    wordRange: Pair<Int, Int>?,
    sentenceRanges: List<Pair<Int, Int>>,
    sentenceIndex: Int,
    sentenceFocusHighlight: Boolean,
    focusReadingMode: Boolean,
    translation: String?,
    showBilingual: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val palette = LocalReaderPalette.current
    if (paragraph.isBreak) {
        Text(
            text = "✦   ✦   ✦",
            color = palette.textMuted.copy(alpha = 0.6f),
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
        )
        return
    }

    val highlighted = isActive || isInActiveBatch
    val bgColor by animateColorAsState(
        targetValue = when {
            isActive -> accent.copy(alpha = 0.12f)
            isInActiveBatch -> accent.copy(alpha = 0.08f)
            else -> Color.Transparent
        },
        animationSpec = tween(260, easing = VoiceReaderEasing),
        label = "pBg"
    )
    val spineColor by animateColorAsState(
        targetValue = when {
            isActive -> accent
            isInActiveBatch -> accent.copy(alpha = 0.65f)
            else -> Color.Transparent
        },
        animationSpec = tween(260, easing = VoiceReaderEasing),
        label = "pSpine"
    )
    val targetAlpha = when {
        highlighted -> 1f
        focusReadingMode -> 0.38f
        isPlaying -> 0.56f
        else -> 0.94f
    }
    val targetScale by animateFloatAsState(
        targetValue = if (isActive) 1.008f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "pScale"
    )
    val spineGlowTransition = rememberInfiniteTransition(label = "spinePulse")
    val spineGlowAlpha by spineGlowTransition.animateFloat(
        initialValue = 0.18f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "spineGlowAlpha"
    )
    val haptic = LocalHapticFeedback.current
    val iSource = remember { MutableInteractionSource() }

    val annotatedText = remember(
        paragraph.text,
        wordRange,
        sentenceRanges,
        sentenceIndex,
        sentenceFocusHighlight,
        isActive,
        accent,
        palette.textPrimary
    ) {
        buildAnnotatedString {
            append(paragraph.text)
            if (isActive && sentenceFocusHighlight && sentenceIndex in sentenceRanges.indices) {
                val sr = sentenceRanges[sentenceIndex]
                val sStart = sr.first.coerceIn(0, paragraph.text.length)
                val sEnd = sr.second.coerceIn(sStart, paragraph.text.length)
                if (sEnd > sStart) {
                    addStyle(
                        style = SpanStyle(
                            background = accent.copy(alpha = 0.14f),
                            color = palette.textPrimary
                        ),
                        start = sStart,
                        end = sEnd
                    )
                }
            }
            if (isActive && wordRange != null) {
                val start = wordRange.first.coerceIn(0, paragraph.text.length)
                val end = wordRange.second.coerceIn(start, paragraph.text.length)
                if (end > start) {
                    addStyle(
                        style = SpanStyle(
                            background = accent.copy(alpha = 0.34f),
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        ),
                        start = start,
                        end = end
                    )
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = targetAlpha
                scaleX = targetScale
                scaleY = targetScale
            }
            .pressBounce(iSource, 0.985f)
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .drawBehind {
                if (spineColor.alpha > 0.01f) {
                    if (isActive && isPlaying) {
                        drawRoundRect(
                            color = accent.copy(alpha = spineGlowAlpha),
                            topLeft = Offset(-2.dp.toPx(), 0f),
                            size = Size(8.dp.toPx(), size.height),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                    drawRoundRect(
                        color = spineColor,
                        topLeft = Offset.Zero,
                        size = Size(3.5.dp.toPx(), size.height),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                }
            }
            .combinedClickable(
                interactionSource = iSource,
                indication = null,
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
            .padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)
    ) {
        val bodyFont = when (fontFamily) {
            ReaderFontFamily.SERIF -> FontFamily.Serif
            ReaderFontFamily.SANS -> FontFamily.SansSerif
            ReaderFontFamily.MONO -> FontFamily.Monospace
        }
        val safeLineMult = lineHeightMultiplier.coerceIn(1.30f, 2.00f)

        AnimatedVisibility(
            visible = isBookmarked,
            enter = scaleIn(spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(180)),
            exit = scaleOut(tween(140)) + fadeOut(tween(140))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 4.dp)
            ) {
                Icon(
                    Icons.Rounded.Bookmark,
                    contentDescription = "Yer imli",
                    tint = BookmarkGold,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Yer imi",
                    color = BookmarkGold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Text(
            text = annotatedText,
            color = palette.textPrimary,
            fontSize = if (paragraph.isHeading) (fontSizeSp + 4.5f).sp else fontSizeSp.sp,
            lineHeight = if (paragraph.isHeading) {
                ((fontSizeSp + 4.5f) * (safeLineMult - 0.14f).coerceAtLeast(1.22f)).sp
            } else {
                (fontSizeSp * safeLineMult).sp
            },
            fontWeight = if (paragraph.isHeading) FontWeight.Bold else FontWeight.Normal,
            fontFamily = if (paragraph.isHeading) FontFamily.SansSerif else bodyFont
        )

        if (!translation.isNullOrBlank() && showBilingual) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = translation,
                color = palette.textSecondary,
                fontSize = (fontSizeSp - 2f).coerceAtLeast(12f).sp,
                lineHeight = ((fontSizeSp - 2f).coerceAtLeast(12f) * 1.48f).sp,
                fontFamily = FontFamily.SansSerif
            )
        }

        if (isCached && isActive) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "● Önbellekte hazır",
                color = palette.success,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
