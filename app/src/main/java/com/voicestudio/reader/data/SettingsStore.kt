package com.voicestudio.reader.data

import android.content.Context
import android.content.SharedPreferences
import com.voicestudio.reader.model.Bookmark
import com.voicestudio.reader.model.GeminiTtsModel
import com.voicestudio.reader.model.PresetGeminiStyles
import com.voicestudio.reader.model.ReaderFontFamily
import com.voicestudio.reader.model.ReaderSettings
import com.voicestudio.reader.model.ReaderThemeMode
import com.voicestudio.reader.model.ReadingStats
import com.voicestudio.reader.model.TtsEngineMode
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): ReaderSettings {
        val geminiApiKey = prefs.getString(KEY_GEMINI_API_KEY, "").orEmpty()
        val storedMode = prefs.getString(KEY_ENGINE_MODE, null)
        val engineMode = when (storedMode) {
            TtsEngineMode.GEMINI_TTS.name -> TtsEngineMode.GEMINI_TTS
            TtsEngineMode.DEVICE_TTS.name -> TtsEngineMode.DEVICE_TTS
            else -> if (geminiApiKey.isNotBlank()) TtsEngineMode.GEMINI_TTS else TtsEngineMode.DEVICE_TTS
        }

        val themeRaw = prefs.getString(KEY_THEME_MODE, ReaderThemeMode.MIDNIGHT.name)
        val themeMode = ReaderThemeMode.entries.firstOrNull { it.name == themeRaw }
            ?: ReaderThemeMode.MIDNIGHT

        val fontRaw = prefs.getString(KEY_FONT_FAMILY, ReaderFontFamily.SERIF.name)
        val fontFamily = ReaderFontFamily.entries.firstOrNull { it.name == fontRaw }
            ?: ReaderFontFamily.SERIF

        val activeBookId = prefs.getString(KEY_ACTIVE_BOOK_ID, "dark-matter") ?: "dark-matter"
        val (savedCh, savedP) = loadPosition(activeBookId)

        if (!prefs.getBoolean(KEY_V210_PREFETCH_MIGRATED, false)) {
            prefs.edit()
                .putInt(KEY_PREFETCH_COUNT, 0)
                .putBoolean(KEY_V210_PREFETCH_MIGRATED, true)
                .apply()
        }

        return ReaderSettings(
            activeBookId = activeBookId,
            lastChapterIndex = savedCh,
            lastParagraphIndex = savedP,
            ttsEngineMode = engineMode,
            deviceTtsEnginePackage = prefs.getString(KEY_ANDROID_TTS_ENGINE, "").orEmpty(),
            deviceTtsVoiceName = prefs.getString(KEY_ANDROID_TTS_VOICE, "").orEmpty(),
            deviceTtsPitch = prefs.getFloat(KEY_DEVICE_PITCH, 1.0f).coerceIn(0.6f, 1.5f),
            geminiApiKey = geminiApiKey,
            geminiModelId = GeminiTtsModel.fromId(
                prefs.getString(KEY_GEMINI_MODEL, GeminiTtsModel.FLASH_LITE_TTS.id)
            ).id,
            geminiVoiceId = prefs.getString(KEY_GEMINI_VOICE_ID, "Sulafat").orEmpty()
                .ifBlank { "Sulafat" },
            geminiCustomVoiceId = prefs.getString(KEY_GEMINI_CUSTOM_VOICE_ID, "").orEmpty(),
            geminiStylePrompt = prefs.getString(
                KEY_GEMINI_STYLE_PROMPT,
                PresetGeminiStyles.all.first().prompt
            ) ?: PresetGeminiStyles.all.first().prompt,
            geminiStreaming = prefs.getBoolean(KEY_GEMINI_STREAMING, true),
            geminiBatchMode = prefs.getBoolean(KEY_GEMINI_BATCH_MODE, true),
            autoFallbackToDeviceTts = prefs.getBoolean(KEY_AUTO_FALLBACK, true),
            autoSwitchYerelSesLanguage = prefs.getBoolean(KEY_AUTO_YERELSES_LANG, true),
            sentenceFocusHighlight = prefs.getBoolean(KEY_SENTENCE_FOCUS, true),
            prefetchCount = prefs.getInt(KEY_PREFETCH_COUNT, 0).coerceIn(0, 3),
            playbackSpeed = prefs.getFloat(KEY_PLAYBACK_SPEED, 1.0f).coerceIn(0.6f, 2.2f),
            fontSizeSp = prefs.getFloat(KEY_FONT_SIZE_SP, 17.5f).coerceIn(13f, 26f),
            fontFamily = fontFamily,
            lineHeightMultiplier = prefs.getFloat(KEY_LINE_HEIGHT, 1.58f).coerceIn(1.30f, 2.00f),
            themeMode = themeMode,
            autoScroll = prefs.getBoolean(KEY_AUTO_SCROLL, true),
            expressiveMode = prefs.getBoolean(KEY_EXPRESSIVE_MODE, true),
            liveTranslateToTurkish = prefs.getBoolean(KEY_LIVE_TRANSLATE_TR, false),
            showBilingualText = prefs.getBoolean(KEY_SHOW_BILINGUAL, true)
        )
    }

    fun save(settings: ReaderSettings) {
        prefs.edit()
            .putString(KEY_ACTIVE_BOOK_ID, settings.activeBookId)
            .putInt(KEY_LAST_CHAPTER, settings.lastChapterIndex)
            .putInt(KEY_LAST_PARAGRAPH, settings.lastParagraphIndex)
            .putString(KEY_ENGINE_MODE, settings.ttsEngineMode.name)
            .putString(KEY_ANDROID_TTS_ENGINE, settings.deviceTtsEnginePackage)
            .putString(KEY_ANDROID_TTS_VOICE, settings.deviceTtsVoiceName)
            .putFloat(KEY_DEVICE_PITCH, settings.deviceTtsPitch)
            .putString(KEY_GEMINI_API_KEY, settings.geminiApiKey)
            .putString(KEY_GEMINI_MODEL, settings.geminiModelId)
            .putString(KEY_GEMINI_VOICE_ID, settings.geminiVoiceId)
            .putString(KEY_GEMINI_CUSTOM_VOICE_ID, settings.geminiCustomVoiceId)
            .putString(KEY_GEMINI_STYLE_PROMPT, settings.geminiStylePrompt)
            .putBoolean(KEY_GEMINI_STREAMING, settings.geminiStreaming)
            .putBoolean(KEY_GEMINI_BATCH_MODE, settings.geminiBatchMode)
            .putBoolean(KEY_AUTO_FALLBACK, settings.autoFallbackToDeviceTts)
            .putBoolean(KEY_AUTO_YERELSES_LANG, settings.autoSwitchYerelSesLanguage)
            .putBoolean(KEY_SENTENCE_FOCUS, settings.sentenceFocusHighlight)
            .putInt(KEY_PREFETCH_COUNT, settings.prefetchCount)
            .putFloat(KEY_PLAYBACK_SPEED, settings.playbackSpeed)
            .putFloat(KEY_FONT_SIZE_SP, settings.fontSizeSp)
            .putString(KEY_FONT_FAMILY, settings.fontFamily.name)
            .putFloat(KEY_LINE_HEIGHT, settings.lineHeightMultiplier.coerceIn(1.30f, 2.00f))
            .putString(KEY_THEME_MODE, settings.themeMode.name)
            .putBoolean(KEY_AUTO_SCROLL, settings.autoScroll)
            .putBoolean(KEY_EXPRESSIVE_MODE, settings.expressiveMode)
            .putBoolean(KEY_LIVE_TRANSLATE_TR, settings.liveTranslateToTurkish)
            .putBoolean(KEY_SHOW_BILINGUAL, settings.showBilingualText)
            .apply()
    }

    fun savePosition(bookId: String, chapterIndex: Int, paragraphIndex: Int) {
        prefs.edit()
            .putString(KEY_ACTIVE_BOOK_ID, bookId)
            .putInt(KEY_LAST_CHAPTER, chapterIndex)
            .putInt(KEY_LAST_PARAGRAPH, paragraphIndex)
            .putInt("pos_${bookId}_ch", chapterIndex)
            .putInt("pos_${bookId}_p", paragraphIndex)
            .apply()
    }

    fun loadPosition(bookId: String): Pair<Int, Int> {
        val chKey = "pos_${bookId}_ch"
        val pKey = "pos_${bookId}_p"
        return if (prefs.contains(chKey) || prefs.contains(pKey)) {
            prefs.getInt(chKey, 0).coerceAtLeast(0) to prefs.getInt(pKey, 0).coerceAtLeast(0)
        } else {
            prefs.getInt(KEY_LAST_CHAPTER, 0).coerceAtLeast(0) to
                prefs.getInt(KEY_LAST_PARAGRAPH, 0).coerceAtLeast(0)
        }
    }

    fun loadBookmarks(): List<Bookmark> {
        val raw = prefs.getString(KEY_BOOKMARKS_JSON, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        Bookmark(
                            id = obj.optString("id"),
                            bookId = obj.optString("bookId"),
                            chapterIndex = obj.optInt("chapterIndex", 0),
                            chapterTitle = obj.optString("chapterTitle"),
                            paragraphIndex = obj.optInt("paragraphIndex", 0),
                            excerpt = obj.optString("excerpt"),
                            createdAtMs = obj.optLong("createdAtMs", 0L),
                            note = obj.optString("note", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveBookmarks(bookmarks: List<Bookmark>) {
        val arr = JSONArray()
        bookmarks.forEach { b ->
            arr.put(
                JSONObject().apply {
                    put("id", b.id)
                    put("bookId", b.bookId)
                    put("chapterIndex", b.chapterIndex)
                    put("chapterTitle", b.chapterTitle)
                    put("paragraphIndex", b.paragraphIndex)
                    put("excerpt", b.excerpt)
                    put("createdAtMs", b.createdAtMs)
                    put("note", b.note)
                }
            )
        }
        prefs.edit().putString(KEY_BOOKMARKS_JSON, arr.toString()).apply()
    }

    fun loadReadingStats(): ReadingStats {
        val today = LocalDate.now()
        val yesterdayStr = today.minusDays(1).toString()
        val todayStr = today.toString()

        val lastDate = prefs.getString(KEY_STATS_LAST_DATE, "").orEmpty()
        val rawTodaySec = prefs.getInt(KEY_STATS_TODAY_SEC, 0).coerceAtLeast(0)
        val totalSec = prefs.getInt(KEY_STATS_TOTAL_SEC, 0).coerceAtLeast(0)
        val goalMin = prefs.getInt(KEY_STATS_DAILY_GOAL_MIN, 20).coerceIn(5, 180)
        val rawStreak = prefs.getInt(KEY_STATS_STREAK_DAYS, 0).coerceAtLeast(0)

        val todaySec = if (lastDate == todayStr) rawTodaySec else 0
        val streak = when {
            lastDate == todayStr || lastDate == yesterdayStr -> rawStreak
            else -> 0
        }

        return ReadingStats(
            todayListeningSec = todaySec,
            totalListeningSec = totalSec,
            dailyGoalMinutes = goalMin,
            streakDays = streak,
            lastActiveDate = lastDate
        )
    }

    fun saveReadingStats(stats: ReadingStats) {
        prefs.edit()
            .putInt(KEY_STATS_TODAY_SEC, stats.todayListeningSec.coerceAtLeast(0))
            .putInt(KEY_STATS_TOTAL_SEC, stats.totalListeningSec.coerceAtLeast(0))
            .putInt(KEY_STATS_DAILY_GOAL_MIN, stats.dailyGoalMinutes.coerceIn(5, 180))
            .putInt(KEY_STATS_STREAK_DAYS, stats.streakDays.coerceAtLeast(0))
            .putString(KEY_STATS_LAST_DATE, stats.lastActiveDate)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "voicereader_prefs"

        // Backward-compatible v1.0.0 keys
        private const val KEY_ACTIVE_BOOK_ID = "active_book_id"
        private const val KEY_LAST_CHAPTER = "last_chapter_index"
        private const val KEY_LAST_PARAGRAPH = "last_paragraph_index"
        private const val KEY_ANDROID_TTS_ENGINE = "android_tts_engine"
        private const val KEY_ANDROID_TTS_VOICE = "android_tts_voice"
        private const val KEY_GEMINI_API_KEY = "gemini_api_key"
        private const val KEY_PREFETCH_COUNT = "prefetch_count"
        private const val KEY_PLAYBACK_SPEED = "playback_speed"
        private const val KEY_FONT_SIZE_SP = "font_size_sp"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_AUTO_SCROLL = "auto_scroll"
        private const val KEY_EXPRESSIVE_MODE = "expressive_mode"
        private const val KEY_LIVE_TRANSLATE_TR = "live_translate_tr"
        private const val KEY_SHOW_BILINGUAL = "show_bilingual"

        // New v2.0.0 keys
        private const val KEY_ENGINE_MODE = "vr_engine_mode"
        private const val KEY_GEMINI_MODEL = "vr_gemini_model"
        private const val KEY_GEMINI_VOICE_ID = "vr_gemini_voice_id"
        private const val KEY_GEMINI_CUSTOM_VOICE_ID = "vr_gemini_custom_voice_id"
        private const val KEY_GEMINI_STYLE_PROMPT = "vr_gemini_style_prompt"
        private const val KEY_GEMINI_STREAMING = "vr_gemini_streaming"
        private const val KEY_GEMINI_BATCH_MODE = "vr_gemini_batch_mode"
        private const val KEY_V210_PREFETCH_MIGRATED = "vr_v210_prefetch_migrated"
        private const val KEY_DEVICE_PITCH = "vr_device_pitch"

        // New v2.2.0 keys
        private const val KEY_FONT_FAMILY = "vr_font_family"
        private const val KEY_LINE_HEIGHT = "vr_line_height"
        private const val KEY_AUTO_FALLBACK = "vr_auto_fallback"
        private const val KEY_BOOKMARKS_JSON = "vr_bookmarks_json"

        // New v2.3.0 keys
        private const val KEY_AUTO_YERELSES_LANG = "vr_auto_yerelses_lang"
        private const val KEY_SENTENCE_FOCUS = "vr_sentence_focus"
        private const val KEY_STATS_TODAY_SEC = "vr_stats_today_sec"
        private const val KEY_STATS_TOTAL_SEC = "vr_stats_total_sec"
        private const val KEY_STATS_DAILY_GOAL_MIN = "vr_stats_daily_goal_min"
        private const val KEY_STATS_STREAK_DAYS = "vr_stats_streak_days"
        private const val KEY_STATS_LAST_DATE = "vr_stats_last_date"
    }
}
