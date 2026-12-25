package com.voicestudio.reader.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Literary Turkish translator backed by current Gemini Helium (`gemini-helium`)
 * via the stable Interactions API (`v1/interactions`).
 */
class GeminiTranslator(context: Context) {

    private val cacheRoot = File(context.filesDir, "translations").apply { mkdirs() }
    private val recapRoot = File(context.filesDir, "recaps").apply { mkdirs() }
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    fun getCached(bookId: String, paragraphId: String): String? {
        val file = cacheFile(bookId, paragraphId)
        return if (file.exists() && file.length() > 0) {
            runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
        } else null
    }

    suspend fun translateParagraph(
        apiKey: String,
        bookId: String,
        paragraphId: String,
        targetText: String,
        previousContext: String? = null,
        nextContext: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        val cached = getCached(bookId, paragraphId)
        if (!cached.isNullOrBlank()) return@withContext Result.success(cached)

        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException("Canlı Türkçe çeviri için Gemini API anahtarı gerekli.")
            )
        }

        val prompt = buildString {
            appendLine("Sen deneyimli bir Türkçe edebiyat ve bilimkurgu roman çevirmenisin.")
            appendLine("Kurallar:")
            appendLine("1. Deyimleri ve diyalogları Türkçe konuşma diline doğal uyarla.")
            appendLine("2. Sadece [HEDEF] paragrafının Türkçe çevirisini yaz; açıklama, not veya tırnak/etiket ekleme.")
            if (!previousContext.isNullOrBlank()) {
                appendLine("[ÖNCEKİ BAĞLAM]: ${previousContext.take(280)}")
            }
            appendLine("[HEDEF]: $targetText")
            if (!nextContext.isNullOrBlank()) {
                appendLine("[SONRAKİ BAĞLAM]: ${nextContext.take(280)}")
            }
        }

        val payload = JSONObject()
            .put("model", "gemini-helium")
            .put("store", false)
            .put("input", prompt)
            .put(
                "generation_config",
                JSONObject().put("thinking_level", "minimal")
            )
            .toString()

        val request = Request.Builder()
            .url(INTERACTIONS_URL)
            .header("x-goog-api-key", cleanKey)
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody(jsonMediaType))
            .build()

        runCatching {
            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Çeviri hatası (${resp.code})")
                }
                val translated = extractText(body).trim()
                if (translated.isEmpty()) {
                    throw IllegalStateException("Boş çeviri yanıtı alındı.")
                }
                cacheFile(bookId, paragraphId).apply {
                    parentFile?.mkdirs()
                    writeText(translated, Charsets.UTF_8)
                }
                translated
            }
        }
    }

    fun getCachedRecap(bookId: String, chapterIndex: Int): String? {
        val file = recapFile(bookId, chapterIndex)
        return if (file.exists() && file.length() > 0) {
            runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
        } else null
    }

    suspend fun summarizeRecap(
        apiKey: String,
        bookId: String,
        bookTitle: String,
        chapterIndex: Int,
        chapterTitle: String,
        recentText: String,
        forceRefresh: Boolean = false
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!forceRefresh) {
            val cached = getCachedRecap(bookId, chapterIndex)
            if (!cached.isNullOrBlank()) return@withContext Result.success(cached)
        }

        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException("Özet oluşturmak için Ayarlar'dan Gemini API anahtarı girin.")
            )
        }
        val clipped = recentText.trim().take(7_000)
        if (clipped.length < 40) {
            return@withContext Result.failure(
                IllegalStateException("Özetlenecek yeterli metin bulunamadı.")
            )
        }

        val prompt = buildString {
            appendLine("Sen yardımcı bir Türkçe sesli kitap asistanısın.")
            appendLine("Kitap: $bookTitle | Bölüm ${chapterIndex + 1}: $chapterTitle")
            appendLine("Görevin: Okuyucunun kaldığı yere kadar olan aşağıdaki metni, spoiler vermeden ve sadece 3 kısa Türkçe madde (• işaretiyle) halinde özetle. Giriş veya kapanış cümlesi yazma.")
            appendLine()
            appendLine("[METİN]:")
            appendLine(clipped)
        }

        val payload = JSONObject()
            .put("model", "gemini-helium")
            .put("store", false)
            .put("input", prompt)
            .put(
                "generation_config",
                JSONObject().put("thinking_level", "minimal")
            )
            .toString()

        val request = Request.Builder()
            .url(INTERACTIONS_URL)
            .header("x-goog-api-key", cleanKey)
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody(jsonMediaType))
            .build()

        runCatching {
            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Özet hatası (HTTP ${resp.code})")
                }
                val summary = extractText(body).trim()
                if (summary.isEmpty()) {
                    throw IllegalStateException("Boş özet yanıtı alındı.")
                }
                recapFile(bookId, chapterIndex).writeText(summary, Charsets.UTF_8)
                summary
            }
        }
    }

    private fun recapFile(bookId: String, chapterIndex: Int): File {
        val safeBook = bookId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return File(recapRoot, "${safeBook}_ch${chapterIndex}.txt")
    }

    private fun extractText(body: String): String {
        val root = JSONObject(body)
        val steps = root.optJSONArray("steps") ?: JSONArray()
        val sb = StringBuilder()
        for (i in 0 until steps.length()) {
            val step = steps.optJSONObject(i) ?: continue
            if (step.optString("type") != "model_output") continue
            val content = step.optJSONArray("content") ?: continue
            for (j in 0 until content.length()) {
                val part = content.optJSONObject(j) ?: continue
                if (part.optString("type") == "text") {
                    sb.append(part.optString("text"))
                }
            }
        }
        return sb.toString()
    }

    private fun cacheFile(bookId: String, paragraphId: String): File {
        val safeBook = bookId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val safePara = paragraphId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return File(File(cacheRoot, safeBook), "$safePara.txt")
    }

    companion object {
        private const val INTERACTIONS_URL =
            "https://generativelanguage.googleapis.com/v1/interactions"
    }
}
