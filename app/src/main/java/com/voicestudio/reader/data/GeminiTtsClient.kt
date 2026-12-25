package com.voicestudio.reader.data

import android.util.Base64
import com.voicestudio.reader.model.GeminiConnectionState
import com.voicestudio.reader.model.GeminiVoicePreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class GeminiTtsClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun verifyConnection(apiKey: String): GeminiConnectionState =
        withContext(Dispatchers.IO) {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) {
                return@withContext GeminiConnectionState.Error("Önce Gemini API anahtarını girin.")
            }
            val request = Request.Builder()
                .url("$VOICES_URL?page_size=20")
                .header("x-goog-api-key", cleanKey)
                .get()
                .build()
            try {
                client.newCall(request).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        val msg = parseApiError(resp.code, body)
                        return@withContext GeminiConnectionState.Error(msg)
                    }
                    val count = runCatching {
                        JSONObject(body).optJSONArray("voices")?.length() ?: 0
                    }.getOrDefault(0)
                    GeminiConnectionState.Connected(voiceCount = count)
                }
            } catch (e: Exception) {
                GeminiConnectionState.Error(
                    "Bağlantı kurulamadı: ${e.localizedMessage ?: "İnternet bağlantınızı kontrol edin."}"
                )
            }
        }

    suspend fun listRemoteVoices(apiKey: String): Result<List<GeminiVoicePreset>> =
        withContext(Dispatchers.IO) {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Önce Gemini API anahtarını girin."))
            }
            val request = Request.Builder()
                .url("$VOICES_URL?page_size=100")
                .header("x-goog-api-key", cleanKey)
                .get()
                .build()
            runCatching {
                client.newCall(request).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        throw IllegalStateException(parseApiError(resp.code, body))
                    }
                    val arr = JSONObject(body).optJSONArray("voices") ?: JSONArray()
                    val result = mutableListOf<GeminiVoicePreset>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val rawId = obj.optString("id").ifBlank {
                            obj.optString("name").substringAfterLast('/')
                        }
                        if (rawId.isBlank()) continue
                        val displayName = obj.optString("display_name").ifBlank { rawId }
                        val desc = obj.optString("description")
                            .ifBlank { obj.optString("gender").ifBlank { "Özel Ses" } }
                        result += GeminiVoicePreset(
                            id = rawId,
                            name = displayName,
                            traitTr = desc.take(36),
                            isCustom = true
                        )
                    }
                    result
                }
            }
        }

    fun synthesizeStreaming(
        apiKey: String,
        modelId: String,
        text: String,
        voiceId: String,
        stylePrompt: String?,
        cacheOutputFile: File?,
        cancelled: AtomicBoolean,
        onCallCreated: (Call) -> Unit = {},
        onPcmChunk: (ByteArray) -> Unit
    ): Result<Unit> = runCatching {
        val cleanKey = apiKey.trim()
        require(cleanKey.isNotEmpty()) { "Gemini API anahtarı tanımlı değil." }

        val payload = buildRequestPayload(
            modelId = modelId,
            text = text,
            voiceId = voiceId,
            stylePrompt = stylePrompt,
            stream = true
        )

        val request = Request.Builder()
            .url(INTERACTIONS_URL)
            .header("x-goog-api-key", cleanKey)
            .header("Content-Type", "application/json")
            .header("Accept", "text/event-stream")
            .post(payload.toRequestBody(jsonMediaType))
            .build()

        val call = client.newCall(request)
        onCallCreated(call)

        val pcmBuffer = if (cacheOutputFile != null) ByteArrayOutputStream() else null
        var receivedAnyAudio = false

        call.execute().use { resp ->
            if (!resp.isSuccessful) {
                val errBody = resp.body?.string().orEmpty()
                throw IllegalStateException(parseApiError(resp.code, errBody))
            }
            val bodyStream = resp.body?.byteStream()
                ?: throw IllegalStateException("Sunucu boş yanıt döndürdü.")

            BufferedReader(InputStreamReader(bodyStream, Charsets.UTF_8)).use { reader ->
                val dataLines = StringBuilder()
                while (!cancelled.get()) {
                    val line = reader.readLine() ?: break
                    if (line.startsWith("data:")) {
                        if (dataLines.isNotEmpty()) dataLines.append('\n')
                        dataLines.append(line.removePrefix("data:").trim())
                    } else if (line.isBlank() && dataLines.isNotEmpty()) {
                        val eventJson = dataLines.toString()
                        dataLines.setLength(0)
                        if (eventJson == "[DONE]") break
                        val chunk = extractStreamingAudioChunk(eventJson)
                        if (chunk != null && chunk.isNotEmpty()) {
                            receivedAnyAudio = true
                            pcmBuffer?.write(chunk)
                            onPcmChunk(chunk)
                        }
                    }
                }
                if (!cancelled.get() && dataLines.isNotEmpty()) {
                    val eventJson = dataLines.toString()
                    if (eventJson != "[DONE]") {
                        val chunk = extractStreamingAudioChunk(eventJson)
                        if (chunk != null && chunk.isNotEmpty()) {
                            receivedAnyAudio = true
                            pcmBuffer?.write(chunk)
                            onPcmChunk(chunk)
                        }
                    }
                }
            }
        }

        if (cancelled.get()) return@runCatching
        if (!receivedAnyAudio) {
            throw IllegalStateException("Gemini 3.8 ses verisi döndürmedi.")
        }
        if (cacheOutputFile != null && pcmBuffer != null && pcmBuffer.size() > 0) {
            writePcmAsWav(pcmBuffer.toByteArray(), cacheOutputFile)
        }
    }

    suspend fun synthesizeUnaryToWav(
        apiKey: String,
        modelId: String,
        text: String,
        voiceId: String,
        stylePrompt: String?,
        outputFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            require(cleanKey.isNotEmpty()) { "Gemini API anahtarı tanımlı değil." }

            val payload = buildRequestPayload(
                modelId = modelId,
                text = text,
                voiceId = voiceId,
                stylePrompt = stylePrompt,
                stream = false
            )

            val request = Request.Builder()
                .url(INTERACTIONS_URL)
                .header("x-goog-api-key", cleanKey)
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException(parseApiError(resp.code, body))
                }
                val audioPair = extractUnaryAudio(body)
                    ?: throw IllegalStateException("Gemini 3.8 yanıtında ses verisi bulunamadı.")
                val (audioBytes, mimeType) = audioPair
                outputFile.parentFile?.mkdirs()
                val tmp = File(outputFile.parentFile, "${outputFile.name}.tmp")
                if (mimeType.contains("l16", ignoreCase = true) || !hasRiffHeader(audioBytes)) {
                    writePcmAsWav(audioBytes, tmp)
                } else {
                    FileOutputStream(tmp).use { it.write(audioBytes) }
                }
                if (outputFile.exists()) outputFile.delete()
                if (!tmp.renameTo(outputFile)) {
                    tmp.copyTo(outputFile, overwrite = true)
                    tmp.delete()
                }
                outputFile
            }
        }
    }

    private fun buildRequestPayload(
        modelId: String,
        text: String,
        voiceId: String,
        stylePrompt: String?,
        stream: Boolean
    ): String {
        val textContent = JSONObject()
            .put("type", "text")
            .put("text", text)

        val cleanStyle = stylePrompt?.trim().orEmpty()
        if (cleanStyle.isNotEmpty()) {
            textContent.put(
                "annotations",
                JSONArray().put(
                    JSONObject()
                        .put("type", "speech_metadata")
                        .put("style", cleanStyle)
                )
            )
        }

        val inputArray = JSONArray().put(
            JSONObject()
                .put("type", "user_input")
                .put("content", JSONArray().put(textContent))
        )

        val responseFormat = JSONObject()
            .put("type", "audio")
            .put("mime_type", if (stream) "audio/l16" else "audio/wav")
            .put("sample_rate", SAMPLE_RATE)

        val speechConfig = JSONArray().put(
            JSONObject().put("voice", voiceId.trim().ifEmpty { "Sulafat" })
        )

        return JSONObject()
            .put("model", modelId)
            .put("store", false)
            .put("input", inputArray)
            .put("response_format", responseFormat)
            .put("generation_config", JSONObject().put("speech_config", speechConfig))
            .put("stream", stream)
            .toString()
    }

    private fun extractStreamingAudioChunk(eventJson: String): ByteArray? {
        return runCatching {
            val obj = JSONObject(eventJson)
            val eventType = obj.optString("event_type")
            if (eventType == "error") {
                val msg = obj.optJSONObject("error")?.optString("message")
                    ?: obj.optString("message")
                    ?: "Gemini yayın hatası"
                throw IllegalStateException(msg)
            }
            if (eventType != "step.delta") return null
            val delta = obj.optJSONObject("delta") ?: return null
            if (delta.optString("type") != "audio") return null
            val b64 = delta.optString("data")
            if (b64.isEmpty()) return null
            Base64.decode(b64, Base64.DEFAULT)
        }.getOrElse { ex ->
            if (ex is IllegalStateException) throw ex
            null
        }
    }

    private fun extractUnaryAudio(jsonBody: String): Pair<ByteArray, String>? {
        val root = JSONObject(jsonBody)
        val steps = root.optJSONArray("steps") ?: return null
        var lastAudio: Pair<ByteArray, String>? = null
        for (i in 0 until steps.length()) {
            val step = steps.optJSONObject(i) ?: continue
            if (step.optString("type") != "model_output") continue
            val content = step.optJSONArray("content") ?: continue
            for (j in 0 until content.length()) {
                val item = content.optJSONObject(j) ?: continue
                if (item.optString("type") == "audio") {
                    val b64 = item.optString("data")
                    if (b64.isNotEmpty()) {
                        val mime = item.optString("mime_type", "audio/wav")
                        lastAudio = Base64.decode(b64, Base64.DEFAULT) to mime
                    }
                }
            }
        }
        return lastAudio
    }

    private fun parseApiError(httpCode: Int, body: String): String {
        val extracted = runCatching {
            val root = JSONObject(body)
            root.optJSONObject("error")?.optString("message")
                ?.takeIf { it.isNotBlank() }
                ?: root.optString("message").takeIf { it.isNotBlank() }
        }.getOrNull()

        return when (httpCode) {
            401, 403 -> "API anahtarı geçersiz veya yetkisiz ($httpCode)."
            404 -> "Seçilen Gemini 3.8 TTS modeli bulunamadı ($httpCode)."
            429 -> "Gemini günlük/dakikalık kota sınırına ulaşıldı (429). Üst bardan tek dokunuşla Telefon TTS'e geçebilirsiniz."
            else -> extracted?.let { "Gemini hatası ($httpCode): ${it.take(140)}" }
                ?: "Gemini HTTP hatası: $httpCode"
        }
    }

    private fun hasRiffHeader(bytes: ByteArray): Boolean =
        bytes.size >= 4 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte()

    companion object {
        const val SAMPLE_RATE = 24_000
        private const val INTERACTIONS_URL =
            "https://generativelanguage.googleapis.com/v1beta/interactions"
        private const val VOICES_URL =
            "https://generativelanguage.googleapis.com/v1beta/voices"

        fun writePcmAsWav(
            pcmBytes: ByteArray,
            outputFile: File,
            sampleRate: Int = SAMPLE_RATE,
            channels: Int = 1,
            bitsPerSample: Int = 16
        ) {
            outputFile.parentFile?.mkdirs()
            val byteRate = sampleRate * channels * bitsPerSample / 8
            val blockAlign = channels * bitsPerSample / 8
            val totalDataLen = pcmBytes.size + 36
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray(Charsets.US_ASCII))
                putInt(totalDataLen)
                put("WAVE".toByteArray(Charsets.US_ASCII))
                put("fmt ".toByteArray(Charsets.US_ASCII))
                putInt(16) // PCM chunk size
                putShort(1) // PCM format
                putShort(channels.toShort())
                putInt(sampleRate)
                putInt(byteRate)
                putShort(blockAlign.toShort())
                putShort(bitsPerSample.toShort())
                put("data".toByteArray(Charsets.US_ASCII))
                putInt(pcmBytes.size)
            }.array()

            val tmp = File(outputFile.parentFile, "${outputFile.name}.tmp")
            FileOutputStream(tmp).use { out ->
                out.write(header)
                out.write(pcmBytes)
            }
            if (outputFile.exists()) outputFile.delete()
            if (!tmp.renameTo(outputFile)) {
                tmp.copyTo(outputFile, overwrite = true)
                tmp.delete()
            }
        }
    }
}
