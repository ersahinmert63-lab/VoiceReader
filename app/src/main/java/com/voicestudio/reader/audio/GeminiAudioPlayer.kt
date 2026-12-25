package com.voicestudio.reader.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import com.voicestudio.reader.data.GeminiTtsClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

class GeminiAudioPlayer(
    private val context: Context,
    private val client: GeminiTtsClient,
    private val onPlaybackComplete: () -> Unit,
    private val onBecomingNoisy: () -> Unit,
    private val onError: (String) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var mediaPlayer: MediaPlayer? = null
    private var audioTrack: AudioTrack? = null
    private var tickerJob: Job? = null
    private var streamJob: Job? = null
    private var activeCall: Call? = null
    private val streamCancelled = AtomicBoolean(false)
    private var receiverRegistered = false
    private var currentSpeed: Float = 1.0f
    private var currentVolume: Float = 1.0f

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _progress = MutableStateFlow(0f)
    val progress: StateFlow<Float> = _progress.asStateFlow()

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

    fun playWavFile(
        file: File,
        speed: Float,
        isPreview: Boolean = false
    ) {
        stop()
        currentSpeed = speed.coerceIn(0.6f, 2.2f)
        currentVolume = 1.0f
        requestAudioFocus()
        registerNoisyReceiver()

        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                setOnPreparedListener { player ->
                    runCatching {
                        player.playbackParams = PlaybackParams().setSpeed(currentSpeed)
                    }
                    runCatching {
                        player.setVolume(currentVolume, currentVolume)
                    }
                    _durationMs.value = player.duration.coerceAtLeast(1)
                    _positionMs.value = 0
                    _progress.value = 0f
                    player.start()
                    _isPlaying.value = true
                    startMediaTicker()
                }
                setOnCompletionListener {
                    stopMediaTicker()
                    _progress.value = 1f
                    _positionMs.value = _durationMs.value
                    _isPlaying.value = false
                    abandonAudioFocus()
                    unregisterNoisyReceiver()
                    if (!isPreview) onPlaybackComplete()
                }
                setOnErrorListener { _, what, extra ->
                    stop()
                    onError("Ses dosyası oynatılamadı ($what/$extra).")
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        }.onFailure { ex ->
            stop()
            onError("Ses oynatıcı hatası: ${ex.localizedMessage ?: "Bilinmiyor"}")
        }
    }

    fun streamAndPlay(
        apiKey: String,
        modelId: String,
        text: String,
        voiceId: String,
        stylePrompt: String?,
        speed: Float,
        cacheFile: File?,
        isPreview: Boolean = false,
        onFirstAudioChunk: () -> Unit = {}
    ) {
        stop()
        currentSpeed = speed.coerceIn(0.6f, 2.2f)
        currentVolume = 1.0f
        streamCancelled.set(false)
        requestAudioFocus()
        registerNoisyReceiver()

        val sampleRate = GeminiTtsClient.SAMPLE_RATE
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(8192)

        streamJob = scope.launch(Dispatchers.IO) {
            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrElse { ex ->
                withContext(Dispatchers.Main.immediate) {
                    onError("AudioTrack başlatılamadı: ${ex.localizedMessage}")
                }
                return@launch
            }

            audioTrack = track
            runCatching {
                track.playbackParams = PlaybackParams().setSpeed(currentSpeed)
            }
            runCatching {
                track.setVolume(currentVolume)
            }

            var started = false
            var totalBytes = 0L
            val estimatedDurationMs = ((text.split(Regex("\\s+")).count { it.isNotBlank() }
                .coerceAtLeast(1) / 2.4f) * 1000f / currentSpeed).toInt().coerceAtLeast(1200)

            withContext(Dispatchers.Main.immediate) {
                _durationMs.value = estimatedDurationMs
                _positionMs.value = 0
                _progress.value = 0f
            }

            val result = client.synthesizeStreaming(
                apiKey = apiKey,
                modelId = modelId,
                text = text,
                voiceId = voiceId,
                stylePrompt = stylePrompt,
                cacheOutputFile = cacheFile,
                cancelled = streamCancelled,
                onCallCreated = { call -> activeCall = call },
                onPcmChunk = { chunk ->
                    if (streamCancelled.get()) return@synthesizeStreaming
                    if (!started) {
                        started = true
                        runCatching { track.play() }
                        scope.launch(Dispatchers.Main.immediate) {
                            _isPlaying.value = true
                            onFirstAudioChunk()
                        }
                    }
                    totalBytes += chunk.size
                    runCatching { track.write(chunk, 0, chunk.size) }
                    val playedMs = ((totalBytes / 2.0) / sampleRate * 1000.0 / currentSpeed).toInt()
                    val dynDuration = maxOf(estimatedDurationMs, playedMs + 250)
                    _durationMs.value = dynDuration
                    _positionMs.value = playedMs
                    _progress.value = (playedMs.toFloat() / dynDuration.toFloat()).coerceIn(0f, 0.99f)
                }
            )

            if (streamCancelled.get()) {
                runCatching {
                    track.pause()
                    track.flush()
                    track.release()
                }
                audioTrack = null
                return@launch
            }

            result.onFailure { ex ->
                runCatching {
                    track.stop()
                    track.release()
                }
                audioTrack = null
                withContext(Dispatchers.Main.immediate) {
                    _isPlaying.value = false
                    abandonAudioFocus()
                    unregisterNoisyReceiver()
                    onError(ex.localizedMessage ?: "Gemini 3.8 canlı seslendirme hatası.")
                }
                return@launch
            }

            // Wait briefly for remaining buffer to drain naturally
            val totalFrames = totalBytes / 2L
            while (!streamCancelled.get() && isActive) {
                val played = runCatching { track.playbackHeadPosition.toLong() }.getOrDefault(totalFrames)
                if (played >= totalFrames - 256) break
                val playedMs = (played.toDouble() / sampleRate * 1000.0 / currentSpeed).toInt()
                val totalMs = (totalFrames.toDouble() / sampleRate * 1000.0 / currentSpeed).toInt()
                    .coerceAtLeast(1)
                _durationMs.value = totalMs
                _positionMs.value = playedMs.coerceAtMost(totalMs)
                _progress.value = (playedMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
                delay(60)
            }

            runCatching {
                track.stop()
                track.release()
            }
            audioTrack = null

            if (!streamCancelled.get()) {
                withContext(Dispatchers.Main.immediate) {
                    _progress.value = 1f
                    _positionMs.value = _durationMs.value
                    _isPlaying.value = false
                    abandonAudioFocus()
                    unregisterNoisyReceiver()
                    if (!isPreview) onPlaybackComplete()
                }
            }
        }
    }

    fun seekTo(fraction: Float) {
        val mp = mediaPlayer ?: return
        val dur = mp.duration
        if (dur > 0) {
            val pos = (fraction.coerceIn(0f, 0.99f) * dur).toInt()
            runCatching { mp.seekTo(pos) }
            _positionMs.value = pos
            _progress.value = fraction.coerceIn(0f, 1f)
        }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        currentVolume = clamped
        mediaPlayer?.let {
            runCatching { it.setVolume(clamped, clamped) }
        }
        audioTrack?.let {
            runCatching { it.setVolume(clamped) }
        }
    }

    fun updateSpeed(speed: Float) {
        currentSpeed = speed.coerceIn(0.6f, 2.2f)
        mediaPlayer?.let {
            if (_isPlaying.value) {
                runCatching { it.playbackParams = PlaybackParams().setSpeed(currentSpeed) }
            }
        }
        audioTrack?.let {
            runCatching { it.playbackParams = PlaybackParams().setSpeed(currentSpeed) }
        }
    }

    fun stop() {
        streamCancelled.set(true)
        runCatching { activeCall?.cancel() }
        activeCall = null
        streamJob?.cancel()
        streamJob = null
        stopMediaTicker()
        mediaPlayer?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        mediaPlayer = null
        audioTrack?.let { track ->
            runCatching {
                track.pause()
                track.flush()
                track.release()
            }
        }
        audioTrack = null
        _isPlaying.value = false
        abandonAudioFocus()
        unregisterNoisyReceiver()
    }

    fun release() = stop()

    private fun startMediaTicker() {
        stopMediaTicker()
        tickerJob = scope.launch {
            while (isActive) {
                val mp = mediaPlayer ?: break
                val pos = runCatching { mp.currentPosition }.getOrDefault(0)
                val dur = runCatching { mp.duration }.getOrDefault(1).coerceAtLeast(1)
                _positionMs.value = pos
                _durationMs.value = dur
                _progress.value = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                delay(75)
            }
        }
    }

    private fun stopMediaTicker() {
        tickerJob?.cancel()
        tickerJob = null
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
