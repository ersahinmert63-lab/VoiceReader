package com.voicestudio.reader.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media.session.MediaButtonReceiver
import com.voicestudio.reader.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PlaybackNotificationState(
    val title: String = "VoiceReader",
    val subtitle: String = "Hazır",
    val engineBadge: String = "Telefon TTS",
    val isPlaying: Boolean = false
)

object PlaybackServiceBridge {
    private val _state = MutableStateFlow(PlaybackNotificationState())
    val state: StateFlow<PlaybackNotificationState> = _state.asStateFlow()

    var onTogglePlayPause: (() -> Unit)? = null
    var onPrevious: (() -> Unit)? = null
    var onNext: (() -> Unit)? = null
    var onStop: (() -> Unit)? = null

    fun update(state: PlaybackNotificationState) {
        _state.value = state
    }
}

class PlaybackForegroundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var mediaSession: MediaSessionCompat

    override fun onCreate() {
        super.onCreate()
        createChannel()

        mediaSession = MediaSessionCompat(this, "VoiceReaderMediaSession").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() {
                    if (!PlaybackServiceBridge.state.value.isPlaying) {
                        PlaybackServiceBridge.onTogglePlayPause?.invoke()
                    }
                }

                override fun onPause() {
                    if (PlaybackServiceBridge.state.value.isPlaying) {
                        PlaybackServiceBridge.onTogglePlayPause?.invoke()
                    }
                }

                override fun onSkipToNext() {
                    PlaybackServiceBridge.onNext?.invoke()
                }

                override fun onSkipToPrevious() {
                    PlaybackServiceBridge.onPrevious?.invoke()
                }

                override fun onStop() {
                    PlaybackServiceBridge.onStop?.invoke()
                    stopSelf()
                }
            })
            isActive = true
        }

        val initialState = PlaybackServiceBridge.state.value
        updateMediaSession(initialState)
        val initial = buildNotification(initialState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                initial,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, initial)
        }

        scope.launch {
            PlaybackServiceBridge.state.collect { state ->
                updateMediaSession(state)
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIFICATION_ID, buildNotification(state))
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == Intent.ACTION_MEDIA_BUTTON) {
            MediaButtonReceiver.handleIntent(mediaSession, intent)
            return START_NOT_STICKY
        }
        when (intent?.action) {
            ACTION_TOGGLE -> PlaybackServiceBridge.onTogglePlayPause?.invoke()
            ACTION_PREV -> PlaybackServiceBridge.onPrevious?.invoke()
            ACTION_NEXT -> PlaybackServiceBridge.onNext?.invoke()
            ACTION_STOP -> {
                PlaybackServiceBridge.onStop?.invoke()
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        runCatching {
            mediaSession.isActive = false
            mediaSession.release()
        }
        scope.cancel()
        super.onDestroy()
    }

    private fun updateMediaSession(state: PlaybackNotificationState) {
        val playbackState = if (state.isPlaying) {
            PlaybackStateCompat.STATE_PLAYING
        } else {
            PlaybackStateCompat.STATE_PAUSED
        }
        val actions = PlaybackStateCompat.ACTION_PLAY or
            PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_PAUSE or
            PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
            PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
            PlaybackStateCompat.ACTION_STOP
        mediaSession.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(actions)
                .setState(playbackState, PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN, 1.0f)
                .build()
        )
        mediaSession.setMetadata(
            MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, state.title)
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, state.subtitle)
                .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, state.engineBadge)
                .build()
        )
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification(state: PlaybackNotificationState): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevIntent = serviceAction(ACTION_PREV, 1)
        val toggleIntent = serviceAction(ACTION_TOGGLE, 2)
        val nextIntent = serviceAction(ACTION_NEXT, 3)
        val stopIntent = serviceAction(ACTION_STOP, 4)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
            .setContentTitle(state.title)
            .setContentText("${state.subtitle} · ${state.engineBadge}")
            .setContentIntent(openIntent)
            .setOngoing(state.isPlaying)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(android.R.drawable.ic_media_previous, "Önceki", prevIntent)
            .addAction(
                if (state.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (state.isPlaying) "Duraklat" else "Oynat",
                toggleIntent
            )
            .addAction(android.R.drawable.ic_media_next, "Sonraki", nextIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Kapat", stopIntent)
            .setStyle(
                androidx.media.app.NotificationCompat.MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
            .build()
    }

    private fun serviceAction(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, PlaybackForegroundService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Sesli Kitap Oynatma",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "VoiceReader arka plan sesli okuma kontrolleri"
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "voicereader_playback"
        private const val NOTIFICATION_ID = 1001
        private const val ACTION_TOGGLE = "com.voicestudio.reader.TOGGLE"
        private const val ACTION_PREV = "com.voicestudio.reader.PREV"
        private const val ACTION_NEXT = "com.voicestudio.reader.NEXT"
        private const val ACTION_STOP = "com.voicestudio.reader.STOP"

        fun start(context: Context) {
            val intent = Intent(context, PlaybackForegroundService::class.java)
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stop(context: Context) {
            val intent = Intent(context, PlaybackForegroundService::class.java)
            runCatching { context.stopService(intent) }
        }
    }
}
