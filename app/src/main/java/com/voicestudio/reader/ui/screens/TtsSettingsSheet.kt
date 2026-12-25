package com.voicestudio.reader.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voicestudio.reader.model.GeminiConnectionState
import com.voicestudio.reader.model.GeminiTtsModel
import com.voicestudio.reader.model.PresetGeminiStyles
import com.voicestudio.reader.model.PresetGeminiVoices
import com.voicestudio.reader.model.ReaderFontFamily
import com.voicestudio.reader.model.ReaderThemeMode
import com.voicestudio.reader.model.SleepTimerMode
import com.voicestudio.reader.model.TtsEngineMode
import com.voicestudio.reader.ui.ReaderUiState
import com.voicestudio.reader.ui.components.VoiceReaderEasing
import com.voicestudio.reader.ui.components.pressBounce
import com.voicestudio.reader.ui.theme.LocalReaderPalette
import java.util.Locale

@Composable
fun TtsSettingsSheet(
    state: ReaderUiState,
    onSelectEngineMode: (TtsEngineMode) -> Unit,
    onSelectDeviceEngine: (String) -> Unit,
    onSelectDeviceVoice: (String) -> Unit,
    onRefreshDeviceTts: () -> Unit,
    onPreviewDeviceVoice: () -> Unit,
    onUpdateDevicePitch: (Float) -> Unit,
    onUpdateGeminiApiKey: (String) -> Unit,
    onTestGeminiConnection: () -> Unit,
    onSelectGeminiModel: (String) -> Unit,
    onSelectGeminiVoice: (String) -> Unit,
    onUpdateCustomVoiceId: (String) -> Unit,
    onUpdateGeminiStyle: (String) -> Unit,
    onToggleGeminiStreaming: (Boolean) -> Unit,
    onToggleGeminiBatchMode: (Boolean) -> Unit,
    onToggleAutoFallback: (Boolean) -> Unit,
    onPreviewGeminiVoice: (String) -> Unit,
    onSetPrefetchCount: (Int) -> Unit,
    onToggleDownloadChapter: () -> Unit,
    onClearCache: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetFontSize: (Float) -> Unit,
    onSetFontFamily: (ReaderFontFamily) -> Unit,
    onSetLineHeight: (Float) -> Unit,
    onSetSleepTimer: (SleepTimerMode) -> Unit,
    onSetThemeMode: (ReaderThemeMode) -> Unit,
    onToggleAutoScroll: (Boolean) -> Unit,
    onToggleBilingual: (Boolean) -> Unit,
    onToggleAutoYerelSesLang: (Boolean) -> Unit,
    onToggleSentenceFocus: (Boolean) -> Unit,
    onToggleFocusMode: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalReaderPalette.current
    val settings = state.settings
    var showApiKey by rememberSaveable { mutableStateOf(false) }
    var voiceQuery by rememberSaveable { mutableStateOf("") }
    var apiKeyDraft by rememberSaveable(settings.geminiApiKey) { mutableStateOf(settings.geminiApiKey) }
    var customVoiceDraft by rememberSaveable(settings.geminiCustomVoiceId) {
        mutableStateOf(settings.geminiCustomVoiceId)
    }

    val allGeminiVoices = remember(state.remoteGeminiVoices, voiceQuery) {
        val combined = state.remoteGeminiVoices + PresetGeminiVoices.all
        if (voiceQuery.isBlank()) combined
        else combined.filter {
            it.name.contains(voiceQuery, ignoreCase = true) ||
                it.traitTr.contains(voiceQuery, ignoreCase = true)
        }
    }

    val filteredDeviceVoices = remember(state.deviceTtsVoices, voiceQuery) {
        val list = if (voiceQuery.isBlank()) state.deviceTtsVoices
        else state.deviceTtsVoices.filter {
            it.displayLabel.contains(voiceQuery, ignoreCase = true) ||
                it.name.contains(voiceQuery, ignoreCase = true)
        }
        list.take(40)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .imePadding(),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = palette.elevated,
        border = BorderStroke(1.dp, palette.borderStrong),
        shadowElevation = 24.dp
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 740.dp),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            item(key = "header", contentType = "header") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(42.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(palette.borderStrong)
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Ses Motoru & Görünüm",
                                color = palette.textPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Yalnızca Telefon TTS ve Gemini 3.8 TTS desteklenir",
                                color = palette.textMuted,
                                fontSize = 11.5.sp
                            )
                        }
                        val closeInteraction = remember { MutableInteractionSource() }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .pressBounce(closeInteraction, 0.88f)
                                .clip(CircleShape)
                                .background(palette.surfacePill)
                                .border(1.dp, palette.borderStrong, CircleShape)
                                .clickable(closeInteraction, null, onClick = onClose)
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Kapat",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Two-engine segmented selector (STRICTLY 2 ENGINES)
            item(key = "engine_selector", contentType = "engine_selector") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EngineChoiceCard(
                        title = "Telefon TTS",
                        subtitle = "Cihaz Motoru",
                        selected = settings.ttsEngineMode == TtsEngineMode.DEVICE_TTS,
                        accent = palette.accent,
                        icon = {
                            Icon(
                                Icons.Rounded.PhoneAndroid,
                                contentDescription = null,
                                tint = if (settings.ttsEngineMode == TtsEngineMode.DEVICE_TTS) palette.accent else palette.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        onClick = { onSelectEngineMode(TtsEngineMode.DEVICE_TTS) },
                        modifier = Modifier.weight(1f)
                    )
                    EngineChoiceCard(
                        title = "Gemini 3.8",
                        subtitle = "Gelişmiş AI TTS",
                        selected = settings.ttsEngineMode == TtsEngineMode.GEMINI_TTS,
                        accent = palette.accentSecondary,
                        icon = {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = if (settings.ttsEngineMode == TtsEngineMode.GEMINI_TTS) palette.accentSecondary else palette.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        onClick = { onSelectEngineMode(TtsEngineMode.GEMINI_TTS) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Engine-specific panel with smooth transition
            item(key = "engine_body", contentType = "engine_body") {
                AnimatedContent(
                    targetState = settings.ttsEngineMode,
                    transitionSpec = {
                        fadeIn(tween(220, easing = VoiceReaderEasing))
                            .togetherWith(fadeOut(tween(150)))
                    },
                    label = "enginePanel"
                ) { mode ->
                    if (mode == TtsEngineMode.DEVICE_TTS) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionHeader(
                                title = "Cihazdaki TTS Motoru",
                                actionLabel = "Yenile",
                                onAction = onRefreshDeviceTts
                            )
                            if (state.deviceTtsEngines.isEmpty()) {
                                Text(
                                    text = "Sistem TTS motoru yükleniyor veya bulunamadı.",
                                    color = palette.textMuted,
                                    fontSize = 12.sp
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    state.deviceTtsEngines.forEach { eng ->
                                        val isSelected = settings.deviceTtsEnginePackage == eng.packageName ||
                                            (settings.deviceTtsEnginePackage.isBlank() && eng == state.deviceTtsEngines.first())
                                        val isYerelSes = eng.packageName == "com.antigravity.yerelses"
                                        SelectableRowCard(
                                            title = if (isYerelSes) "${eng.label} · Önerilen" else eng.label,
                                            subtitle = if (isYerelSes) {
                                                "Yerel AI · %100 Çevrimdışı (Önerilen)"
                                            } else {
                                                eng.packageName
                                            },
                                            selected = isSelected,
                                            accent = if (isYerelSes) palette.success else palette.accent,
                                            onClick = { onSelectDeviceEngine(eng.packageName) }
                                        )
                                    }
                                }
                            }

                            SectionHeader(
                                title = "Ses Seçimi (${state.deviceTtsVoices.size})",
                                actionLabel = "Sesi Dene",
                                onAction = onPreviewDeviceVoice
                            )

                            OutlinedTextField(
                                value = voiceQuery,
                                onValueChange = { voiceQuery = it },
                                placeholder = { Text("Dil veya ses ara… (ör. tr, Türkçe, en)", fontSize = 12.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = readerFieldColors(palette.accent),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                filteredDeviceVoices.forEach { voice ->
                                    val selected = settings.deviceTtsVoiceName == voice.name
                                    SelectableRowCard(
                                        title = voice.displayLabel,
                                        subtitle = voice.localeTag,
                                        selected = selected,
                                        accent = palette.accent,
                                        onClick = { onSelectDeviceVoice(voice.name) }
                                    )
                                }
                            }

                            SliderSettingRow(
                                label = "Ses Tonu (Pitch)",
                                valueText = String.format(Locale.US, "%.2f×", settings.deviceTtsPitch),
                                value = settings.deviceTtsPitch,
                                valueRange = 0.6f..1.5f,
                                accent = palette.accent,
                                onValueChange = onUpdateDevicePitch
                            )

                            ToggleSettingRow(
                                title = "Otomatik TR ↔ EN Dil Geçişi (YerelSes)",
                                subtitle = "Metnin diline göre YerelSes M1 (TR) / F1 (EN) seçer",
                                checked = settings.autoSwitchYerelSesLanguage,
                                accent = palette.success,
                                onCheckedChange = onToggleAutoYerelSesLang
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            // API Key Block
                            SectionHeader(
                                title = "Gemini API Bağlantısı",
                                actionLabel = when (state.geminiConnection) {
                                    is GeminiConnectionState.Checking -> "Kontrol…"
                                    is GeminiConnectionState.Connected -> "Bağlı"
                                    else -> "Bağlantıyı Test Et"
                                },
                                onAction = {
                                    onUpdateGeminiApiKey(apiKeyDraft)
                                    onTestGeminiConnection()
                                }
                            )

                            OutlinedTextField(
                                value = apiKeyDraft,
                                onValueChange = {
                                    apiKeyDraft = it
                                    onUpdateGeminiApiKey(it)
                                },
                                label = { Text("Gemini API Anahtarı", fontSize = 12.sp) },
                                placeholder = { Text("AIza…", fontSize = 12.sp) },
                                singleLine = true,
                                visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    Icon(
                                        imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Anahtarı göster/gizle",
                                        tint = palette.textSecondary,
                                        modifier = Modifier
                                            .clickable { showApiKey = !showApiKey }
                                            .padding(6.dp)
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = readerFieldColors(palette.accentSecondary),
                                modifier = Modifier.fillMaxWidth()
                            )

                            ConnectionStatusBadge(state.geminiConnection)

                            // Model selection
                            SectionHeader(title = "Gemini 3.8 TTS Modeli")
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                GeminiTtsModel.entries.forEach { model ->
                                    SelectableRowCard(
                                        title = model.labelTr,
                                        subtitle = model.subtitleTr,
                                        selected = settings.geminiModelId == model.id,
                                        accent = palette.accentSecondary,
                                        onClick = { onSelectGeminiModel(model.id) }
                                    )
                                }
                            }

                            // Style presets
                            SectionHeader(title = "Konuşma Tarzı (speech_metadata)")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PresetGeminiStyles.all.forEach { preset ->
                                    val selected = settings.geminiStylePrompt == preset.prompt
                                    val chipInteraction = remember { MutableInteractionSource() }
                                    Box(
                                        modifier = Modifier
                                            .pressBounce(chipInteraction, 0.90f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (selected) palette.accentSecondarySoft else palette.surfacePill
                                            )
                                            .border(
                                                1.dp,
                                                if (selected) palette.accentSecondary else palette.borderStrong,
                                                RoundedCornerShape(12.dp)
                                            )
                                            .clickable(chipInteraction, null) {
                                                onUpdateGeminiStyle(preset.prompt)
                                            }
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = preset.labelTr,
                                            color = if (selected) palette.accentSecondary else palette.textPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }

                            // Voice selector
                            SectionHeader(
                                title = "Anlatıcı Sesi (${allGeminiVoices.size})",
                                actionLabel = "Önizle",
                                onAction = { onPreviewGeminiVoice(settings.effectiveGeminiVoiceId) }
                            )
                            OutlinedTextField(
                                value = voiceQuery,
                                onValueChange = { voiceQuery = it },
                                placeholder = { Text("Ses ara… (ör. Kore, Sulafat, Sıcak)", fontSize = 12.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = readerFieldColors(palette.accentSecondary),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                allGeminiVoices.chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        pair.forEach { v ->
                                            val isSelected = settings.geminiCustomVoiceId.isBlank() &&
                                                settings.geminiVoiceId == v.id
                                            val cardInteraction = remember { MutableInteractionSource() }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .pressBounce(cardInteraction, 0.94f)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(
                                                        if (isSelected) palette.accentSecondarySoft else palette.surfacePill
                                                    )
                                                    .border(
                                                        1.dp,
                                                        if (isSelected) palette.accentSecondary else palette.border,
                                                        RoundedCornerShape(14.dp)
                                                    )
                                                    .clickable(cardInteraction, null) {
                                                        onUpdateCustomVoiceId("")
                                                        customVoiceDraft = ""
                                                        onSelectGeminiVoice(v.id)
                                                    }
                                                    .padding(horizontal = 10.dp, vertical = 9.dp)
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = v.name,
                                                        color = palette.textPrimary,
                                                        fontSize = 12.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = if (v.isCustom) "Özel · ${v.traitTr}" else v.traitTr,
                                                        color = palette.textMuted,
                                                        fontSize = 10.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Icon(
                                                    Icons.Rounded.PlayArrow,
                                                    contentDescription = "Önizle",
                                                    tint = if (isSelected) palette.accentSecondary else palette.textMuted,
                                                    modifier = Modifier
                                                        .size(20.dp)
                                                        .clickable { onPreviewGeminiVoice(v.id) }
                                                )
                                            }
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = customVoiceDraft,
                                onValueChange = {
                                    customVoiceDraft = it
                                    onUpdateCustomVoiceId(it)
                                },
                                label = { Text("Özel / Klonlanmış Voice ID (isteğe bağlı)", fontSize = 12.sp) },
                                placeholder = { Text("voice_…", fontSize = 12.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = readerFieldColors(palette.accentSecondary),
                                modifier = Modifier.fillMaxWidth()
                            )

                            ToggleSettingRow(
                                title = "Uzun Blok Modu (Kota Dostu)",
                                subtitle = "Birden fazla paragrafı (~3.200 karakter) tek API isteğinde seslendirir",
                                checked = settings.geminiBatchMode,
                                accent = palette.accentSecondary,
                                onCheckedChange = onToggleGeminiBatchMode
                            )

                            ToggleSettingRow(
                                title = "Canlı Akış (Streaming)",
                                subtitle = "Sesi beklemeden anında çalmaya başlar (audio/l16)",
                                checked = settings.geminiStreaming,
                                accent = palette.accentSecondary,
                                onCheckedChange = onToggleGeminiStreaming
                            )

                            ToggleSettingRow(
                                title = "Otomatik Çevrimdışı Yedek",
                                subtitle = "Kota dolarsa veya hata olursa otomatik YerelSes / Telefon TTS'ye geçer",
                                checked = settings.autoFallbackToDeviceTts,
                                accent = palette.success,
                                onCheckedChange = onToggleAutoFallback
                            )

                            SliderSettingRow(
                                label = "Önceden Hazırlama (Prefetch)",
                                valueText = if (settings.prefetchCount == 0) {
                                    "0 (Kota tasarrufu)"
                                } else {
                                    "${settings.prefetchCount} ${if (settings.geminiBatchMode) "blok" else "paragraf"}"
                                },
                                value = settings.prefetchCount.toFloat(),
                                valueRange = 0f..3f,
                                steps = 2,
                                accent = palette.accentSecondary,
                                onValueChange = { onSetPrefetchCount(it.toInt()) }
                            )

                            // Cache & chapter download opposite-corner buttons
                            val mbText = String.format(Locale.US, "%.1f MB", state.cacheSizeBytes / (1024.0 * 1024.0))
                            val dl = state.chapterDownload
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ActionPillButton(
                                    label = "Önbelleği Temizle ($mbText)",
                                    icon = Icons.Rounded.DeleteOutline,
                                    accent = palette.danger,
                                    onClick = onClearCache
                                )
                                ActionPillButton(
                                    label = if (dl?.isRunning == true) {
                                        "İndiriliyor ${dl.completed}/${dl.total}"
                                    } else {
                                        "Bölümü İndir"
                                    },
                                    icon = Icons.Rounded.Download,
                                    accent = palette.accentSecondary,
                                    onClick = onToggleDownloadChapter
                                )
                            }
                        }
                    }
                }
            }

            // Common Reader & Playback Settings
            item(key = "common_settings", contentType = "common_settings") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Spacer(Modifier.height(2.dp))
                    SectionHeader(title = "Okuma & Tema")

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReaderThemeMode.entries.forEach { mode ->
                            val selected = settings.themeMode == mode
                            val iSource = remember { MutableInteractionSource() }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .pressBounce(iSource, 0.92f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) palette.accentSoft else palette.surfacePill)
                                    .border(
                                        1.dp,
                                        if (selected) palette.accent else palette.borderStrong,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable(iSource, null) { onSetThemeMode(mode) }
                                    .padding(vertical = 10.dp)
                            ) {
                                Text(
                                    text = mode.labelTr,
                                    color = if (selected) palette.accent else palette.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    SliderSettingRow(
                        label = "Okuma Hızı",
                        valueText = String.format(Locale.US, "%.1f×", settings.playbackSpeed),
                        value = settings.playbackSpeed,
                        valueRange = 0.6f..2.2f,
                        accent = palette.accent,
                        onValueChange = onSetSpeed
                    )

                    SliderSettingRow(
                        label = "Yazı Boyutu",
                        valueText = String.format(Locale.US, "%.0f sp", settings.fontSizeSp),
                        value = settings.fontSizeSp,
                        valueRange = 13f..26f,
                        accent = palette.accent,
                        onValueChange = onSetFontSize
                    )

                    SectionHeader(title = "Yazı Tipi")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReaderFontFamily.entries.forEach { family ->
                            val selected = settings.fontFamily == family
                            val iSource = remember { MutableInteractionSource() }
                            val previewFont = when (family) {
                                ReaderFontFamily.SERIF -> FontFamily.Serif
                                ReaderFontFamily.SANS -> FontFamily.SansSerif
                                ReaderFontFamily.MONO -> FontFamily.Monospace
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .pressBounce(iSource, 0.92f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) palette.accentSoft else palette.surfacePill)
                                    .border(
                                        1.dp,
                                        if (selected) palette.accent else palette.borderStrong,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable(iSource, null) { onSetFontFamily(family) }
                                    .padding(vertical = 9.dp, horizontal = 4.dp)
                            ) {
                                Text(
                                    text = family.labelTr.substringBefore(" ·"),
                                    color = if (selected) palette.accent else palette.textPrimary,
                                    fontSize = 12.5.sp,
                                    fontFamily = previewFont,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    SliderSettingRow(
                        label = "Satır Aralığı",
                        valueText = String.format(Locale.US, "%.2f×", settings.lineHeightMultiplier),
                        value = settings.lineHeightMultiplier,
                        valueRange = 1.30f..2.00f,
                        accent = palette.accent,
                        onValueChange = onSetLineHeight
                    )

                    SectionHeader(
                        title = "Uyku Zamanlayıcısı",
                        actionLabel = state.sleepTimerRemainingSec?.let { sec ->
                            val m = sec / 60
                            val s = sec % 60
                            String.format(Locale.US, "%d:%02d kaldı", m, s)
                        } ?: if (state.sleepTimerMode == SleepTimerMode.END_OF_CHAPTER) "Bölüm sonu" else null,
                        onAction = if (state.sleepTimerMode != SleepTimerMode.OFF) {
                            { onSetSleepTimer(SleepTimerMode.OFF) }
                        } else null
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SleepTimerMode.entries.forEach { mode ->
                            val selected = state.sleepTimerMode == mode
                            val iSource = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .pressBounce(iSource, 0.90f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) palette.accentSoft else palette.surfacePill)
                                    .border(
                                        1.dp,
                                        if (selected) palette.accent else palette.borderStrong,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable(iSource, null) { onSetSleepTimer(mode) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = mode.labelTr,
                                    color = if (selected) palette.accent else palette.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    ToggleSettingRow(
                        title = "Otomatik Kaydırma",
                        subtitle = "Aktif paragraf okunurken sayfayı ortala",
                        checked = settings.autoScroll,
                        accent = palette.accent,
                        onCheckedChange = onToggleAutoScroll
                    )

                    ToggleSettingRow(
                        title = "Çift Dilli Görünüm",
                        subtitle = "Türkçe çeviri ile orijinal metni birlikte göster",
                        checked = settings.showBilingualText,
                        accent = palette.accent,
                        onCheckedChange = onToggleBilingual
                    )

                    ToggleSettingRow(
                        title = "Aktif Cümle Vurgusu",
                        subtitle = "Okunan cümleyi yumuşak bir arka planla öne çıkarır",
                        checked = settings.sentenceFocusHighlight,
                        accent = palette.accent,
                        onCheckedChange = onToggleSentenceFocus
                    )

                    ToggleSettingRow(
                        title = "Odak Modu (Tam Ekran Okuma)",
                        subtitle = "Üst ve alt çubukları gizleyerek metne odaklanır",
                        checked = state.focusReadingMode,
                        accent = palette.accentSecondary,
                        onCheckedChange = { onToggleFocusMode() }
                    )

                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
private fun EngineChoiceCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    accent: Color,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalReaderPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.16f) else palette.surfacePill,
        label = "engBg"
    )
    val border by animateColorAsState(
        targetValue = if (selected) accent else palette.borderStrong,
        label = "engBorder"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .pressBounce(interactionSource, 0.94f)
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .border(1.4.dp, border, RoundedCornerShape(18.dp))
            .clickable(interactionSource, null, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 11.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(if (selected) accent.copy(alpha = 0.2f) else palette.elevated)
        ) {
            icon()
        }
        Spacer(Modifier.width(9.dp))
        Column {
            Text(
                text = title,
                color = palette.textPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = if (selected) accent else palette.textMuted,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val palette = LocalReaderPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = palette.textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
        if (actionLabel != null && onAction != null) {
            val iSource = remember { MutableInteractionSource() }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .pressBounce(iSource, 0.90f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(iSource, null, onClick = onAction)
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                if (actionLabel == "Yenile") {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                }
                Text(
                    text = actionLabel,
                    color = palette.accent,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun SelectableRowCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val palette = LocalReaderPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .pressBounce(interactionSource, 0.96f)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) accent.copy(alpha = 0.14f) else palette.surfacePill)
            .border(
                1.dp,
                if (selected) accent else palette.border,
                RoundedCornerShape(14.dp)
            )
            .clickable(interactionSource, null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = palette.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = palette.textMuted,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (selected) {
            Icon(
                Icons.Rounded.CheckCircle,
                contentDescription = "Seçili",
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun ConnectionStatusBadge(status: GeminiConnectionState) {
    val palette = LocalReaderPalette.current
    when (status) {
        GeminiConnectionState.Idle -> Unit
        GeminiConnectionState.Checking -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = palette.accentSecondary
                )
                Spacer(Modifier.width(8.dp))
                Text("Gemini API doğrulanıyor…", color = palette.textSecondary, fontSize = 11.5.sp)
            }
        }
        is GeminiConnectionState.Connected -> {
            Text(
                text = "● Bağlandı (${status.voiceCount} özel ses bulundu)",
                color = palette.success,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium
            )
        }
        is GeminiConnectionState.Error -> {
            Text(
                text = "● ${status.message}",
                color = palette.danger,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun SliderSettingRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accent: Color,
    steps: Int = 0,
    onValueChange: (Float) -> Unit
) {
    val palette = LocalReaderPalette.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(
                valueText,
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = palette.borderStrong
            )
        )
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalReaderPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surfacePill)
            .border(1.dp, palette.border, RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = palette.textMuted, fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accent
            )
        )
    }
}

@Composable
private fun ActionPillButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .pressBounce(interactionSource, 0.92f)
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .clickable(interactionSource, null, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            color = accent,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun readerFieldColors(accent: Color) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = accent,
    unfocusedBorderColor = LocalReaderPalette.current.borderStrong,
    focusedTextColor = LocalReaderPalette.current.textPrimary,
    unfocusedTextColor = LocalReaderPalette.current.textPrimary,
    focusedLabelColor = accent,
    unfocusedLabelColor = LocalReaderPalette.current.textMuted,
    cursorColor = accent
)
