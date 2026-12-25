package com.voicestudio.reader.model

enum class ReaderThemeMode(val labelTr: String) {
    MIDNIGHT("Gece"),
    PAPER("Kağıt"),
    SEPIA("Sepya")
}

enum class ReaderFontFamily(val labelTr: String) {
    SERIF("Serif · Kitap"),
    SANS("Sans · Modern"),
    MONO("Mono · Teknik")
}

enum class SleepTimerMode(val labelTr: String, val minutes: Int?) {
    OFF("Kapalı", null),
    MIN_15("15 dk", 15),
    MIN_30("30 dk", 30),
    MIN_45("45 dk", 45),
    END_OF_CHAPTER("Bölüm Sonu", null)
}

data class Bookmark(
    val id: String,
    val bookId: String,
    val chapterIndex: Int,
    val chapterTitle: String,
    val paragraphIndex: Int,
    val excerpt: String,
    val createdAtMs: Long,
    val note: String = ""
)

data class ReadingStats(
    val todayListeningSec: Int = 0,
    val totalListeningSec: Int = 0,
    val dailyGoalMinutes: Int = 20,
    val streakDays: Int = 0,
    val lastActiveDate: String = ""
)

data class SearchResultItem(
    val chapterIndex: Int,
    val chapterTitle: String,
    val paragraphIndex: Int,
    val snippet: String
)

enum class TtsEngineMode(
    val labelTr: String,
    val shortLabelTr: String,
    val subtitleTr: String
) {
    DEVICE_TTS(
        labelTr = "Telefon TTS",
        shortLabelTr = "Telefon TTS",
        subtitleTr = "Cihazdaki sistem ses motorları (Google TTS, VoxSherpa vb.)"
    ),
    GEMINI_TTS(
        labelTr = "Gemini 3.8 TTS",
        shortLabelTr = "Gemini 3.8",
        subtitleTr = "Google Gemini 3.8 gelişmiş yapay zeka anlatıcısı"
    )
}

enum class GeminiTtsModel(
    val id: String,
    val labelTr: String,
    val subtitleTr: String
) {
    FLASH_TTS(
        id = "gemini-3.8-flash-tts",
        labelTr = "Gemini 3.8 Flash TTS",
        subtitleTr = "En yüksek ifade gücü ve doğal roman anlatımı"
    ),
    FLASH_LITE_TTS(
        id = "gemini-3.8-flash-lite-tts",
        labelTr = "Gemini 3.8 Flash-Lite TTS",
        subtitleTr = "Hızlı başlangıç ve ekonomik uzun okuma"
    );

    companion object {
        fun fromId(id: String?): GeminiTtsModel =
            entries.firstOrNull { it.id == id } ?: FLASH_LITE_TTS
    }
}

data class GeminiVoicePreset(
    val id: String,
    val name: String,
    val traitTr: String,
    val isCustom: Boolean = false
)

object PresetGeminiVoices {
    val all: List<GeminiVoicePreset> = listOf(
        GeminiVoicePreset("Kore", "Kore", "Net & Dengeli"),
        GeminiVoicePreset("Sulafat", "Sulafat", "Sıcak & Edebi"),
        GeminiVoicePreset("Charon", "Charon", "Derin & Bilgilendirici"),
        GeminiVoicePreset("Zephyr", "Zephyr", "Parlak & Canlı"),
        GeminiVoicePreset("Puck", "Puck", "Enerjik & Neşeli"),
        GeminiVoicePreset("Fenrir", "Fenrir", "Heyecanlı & Dinamik"),
        GeminiVoicePreset("Leda", "Leda", "Genç & Akıcı"),
        GeminiVoicePreset("Orus", "Orus", "Tok & Kararlı"),
        GeminiVoicePreset("Aoede", "Aoede", "Ferah & Doğal"),
        GeminiVoicePreset("Callirrhoe", "Callirrhoe", "Rahat & Akıcı"),
        GeminiVoicePreset("Autonoe", "Autonoe", "Açık & Parlak"),
        GeminiVoicePreset("Enceladus", "Enceladus", "Nefesli & Yumuşak"),
        GeminiVoicePreset("Iapetus", "Iapetus", "Berrak & Anlaşılır"),
        GeminiVoicePreset("Umbriel", "Umbriel", "Sakin & Rahat"),
        GeminiVoicePreset("Algieba", "Algieba", "Pürüzsüz & Kadife"),
        GeminiVoicePreset("Despina", "Despina", "Akıcı & İpeksi"),
        GeminiVoicePreset("Erinome", "Erinome", "Temiz & Keskin"),
        GeminiVoicePreset("Algenib", "Algenib", "Boğuk & Karakterli"),
        GeminiVoicePreset("Rasalgethi", "Rasalgethi", "Belgesel & Otoriter"),
        GeminiVoicePreset("Laomedeia", "Laomedeia", "Pozitif & Dinamik"),
        GeminiVoicePreset("Achernar", "Achernar", "Yumuşak & Huzurlu"),
        GeminiVoicePreset("Alnilam", "Alnilam", "Güçlü & Tok"),
        GeminiVoicePreset("Schedar", "Schedar", "Dengeli & Düzgün"),
        GeminiVoicePreset("Gacrux", "Gacrux", "Olgun & Güven Veren"),
        GeminiVoicePreset("Pulcherrima", "Pulcherrima", "İleri & Vurgulu"),
        GeminiVoicePreset("Achird", "Achird", "Samimi & Dostane"),
        GeminiVoicePreset("Zubenelgenubi", "Zubenelgenubi", "Günlük & Doğal"),
        GeminiVoicePreset("Vindemiatrix", "Vindemiatrix", "Nazik & Sakin"),
        GeminiVoicePreset("Sadachbia", "Sadachbia", "Canlı & İfadeli"),
        GeminiVoicePreset("Sadaltager", "Sadaltager", "Bilge & Düşünceli")
    )

    fun findById(id: String): GeminiVoicePreset? = all.firstOrNull { it.id == id }
}

data class GeminiStylePreset(
    val id: String,
    val labelTr: String,
    val prompt: String
)

object PresetGeminiStyles {
    val all: List<GeminiStylePreset> = listOf(
        GeminiStylePreset(
            id = "literary",
            labelTr = "Edebi & Sıcak",
            prompt = "warm, immersive literary audiobook narrator, natural pacing and subtle emotion"
        ),
        GeminiStylePreset(
            id = "cinematic",
            labelTr = "Sinematik & Dramatik",
            prompt = "cinematic, dramatic storyteller with clear pauses and rich emotional depth"
        ),
        GeminiStylePreset(
            id = "calm",
            labelTr = "Sakin Gece",
            prompt = "calm, soothing, slightly slower bedtime narrator with soft warm tone"
        ),
        GeminiStylePreset(
            id = "energetic",
            labelTr = "Enerjik & Akıcı",
            prompt = "lively, engaging, crisp and energetic reader with natural rhythm"
        ),
        GeminiStylePreset(
            id = "documentary",
            labelTr = "Belgesel & Net",
            prompt = "clear, measured, articulate documentary narrator with steady tone"
        )
    )
}

data class DeviceTtsEngineInfo(
    val packageName: String,
    val label: String
)

data class DeviceTtsVoiceInfo(
    val name: String,
    val displayLabel: String,
    val localeTag: String,
    val isNetwork: Boolean
)

enum class AudioSource(val labelTr: String) {
    NONE("Hazır"),
    DEVICE_TTS("Telefon TTS"),
    GEMINI_STREAM("Gemini 3.8 Canlı"),
    GEMINI_CACHED("Gemini 3.8 Önbellek")
}

data class Paragraph(
    val id: String,
    val text: String,
    val isHeading: Boolean = false,
    val isBreak: Boolean = false
)

data class Chapter(
    val id: String,
    val index: Int,
    val title: String,
    val wordCount: Int,
    val paragraphs: List<Paragraph>
)

data class Book(
    val id: String,
    val title: String,
    val author: String,
    val language: String = "en",
    val format: String = "JSON",
    val defaultVoiceId: String = "Sulafat",
    val defaultVoiceName: String = "Sulafat",
    val chapters: List<Chapter> = emptyList()
)

data class LibraryBookSummary(
    val id: String,
    val title: String,
    val author: String,
    val format: String,
    val chapterCount: Int,
    val wordCount: Int,
    val isBundled: Boolean = false
)

data class ChapterDownloadProgress(
    val chapterId: String,
    val completed: Int,
    val total: Int,
    val isRunning: Boolean
)

sealed interface GeminiConnectionState {
    data object Idle : GeminiConnectionState
    data object Checking : GeminiConnectionState
    data class Connected(val voiceCount: Int) : GeminiConnectionState
    data class Error(val message: String) : GeminiConnectionState
}

data class ReaderSettings(
    val activeBookId: String = "dark-matter",
    val lastChapterIndex: Int = 0,
    val lastParagraphIndex: Int = 0,
    val ttsEngineMode: TtsEngineMode = TtsEngineMode.DEVICE_TTS,
    val deviceTtsEnginePackage: String = "",
    val deviceTtsVoiceName: String = "",
    val deviceTtsPitch: Float = 1.0f,
    val geminiApiKey: String = "",
    val geminiModelId: String = GeminiTtsModel.FLASH_LITE_TTS.id,
    val geminiVoiceId: String = "Sulafat",
    val geminiCustomVoiceId: String = "",
    val geminiStylePrompt: String = PresetGeminiStyles.all.first().prompt,
    val geminiStreaming: Boolean = true,
    val geminiBatchMode: Boolean = true,
    val autoFallbackToDeviceTts: Boolean = true,
    val autoSwitchYerelSesLanguage: Boolean = true,
    val sentenceFocusHighlight: Boolean = true,
    val prefetchCount: Int = 0,
    val playbackSpeed: Float = 1.0f,
    val fontSizeSp: Float = 17.5f,
    val fontFamily: ReaderFontFamily = ReaderFontFamily.SERIF,
    val lineHeightMultiplier: Float = 1.58f,
    val themeMode: ReaderThemeMode = ReaderThemeMode.MIDNIGHT,
    val autoScroll: Boolean = true,
    val expressiveMode: Boolean = true,
    val liveTranslateToTurkish: Boolean = false,
    val showBilingualText: Boolean = true
) {
    val effectiveGeminiVoiceId: String
        get() = geminiCustomVoiceId.trim().takeIf { it.isNotEmpty() } ?: geminiVoiceId

    val effectiveGeminiModel: GeminiTtsModel
        get() = GeminiTtsModel.fromId(geminiModelId)
}
