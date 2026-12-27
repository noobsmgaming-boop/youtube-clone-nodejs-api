package com.noobsmgaming.vuetube

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

class MusicPlaybackService : Service() {
    companion object {
        const val ACTION_PLAY = "com.noobsmgaming.vuetube.PLAY"
        const val ACTION_TOGGLE = "com.noobsmgaming.vuetube.TOGGLE"
        const val ACTION_STOP = "com.noobsmgaming.vuetube.STOP"
        const val EXTRA_TITLE = "title"
        const val EXTRA_ARTIST = "artist"
        private const val CHANNEL = "vuetube_playback"
        private const val NOTIFICATION_ID = 2101
    }
    private var player: MediaPlayer? = null
    private var title = "VueTube Music"
    private var artist = "Local audio"
    private lateinit var audioManager: AudioManager
    private var focusRequest: AudioFocusRequest? = null
    private var noisyReceiverRegistered = false
    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY && player?.isPlaying == true) {
                player?.pause()
                updateNotification()
            }
        }
    }
    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> player?.pause()
            AudioManager.AUDIOFOCUS_GAIN -> { player?.setVolume(1f,1f); if (player?.isPlaying == false) player?.start() }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> player?.setVolume(0.25f,0.25f)
        }
        updateNotification()
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
        createChannel()
        registerReceiver(noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        noisyReceiverRegistered = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY -> {
                title = intent.getStringExtra(EXTRA_TITLE) ?: "VueTube Music"
                artist = intent.getStringExtra(EXTRA_ARTIST) ?: "Local audio"
                startForeground(NOTIFICATION_ID,notification())
                requestFocus()
                try {
                    player?.release()
                    player = MediaPlayer().apply {
                        setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                        setDataSource(this@MusicPlaybackService,intent.data!!)
                        setOnPreparedListener { it.start(); updateNotification() }
                        setOnCompletionListener { updateNotification() }
                        setOnErrorListener { _,_,_ -> stopSelf(); true }
                        prepareAsync()
                    }
                } catch (_: Exception) { stopSelf() }
            }
            ACTION_TOGGLE -> { if (player?.isPlaying == true) player?.pause() else player?.start(); updateNotification() }
            ACTION_STOP -> { stopPlayback(); stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
        }
        return START_NOT_STICKY
    }

    private fun requestFocus() {
        if (Build.VERSION.SDK_INT >= 26) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setOnAudioFocusChangeListener(focusListener).build()
            focusRequest = req; audioManager.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(focusListener,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN)
        }
    }

    private fun notification(): Notification {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
        val toggle = PendingIntent.getService(this,1,Intent(this,MusicPlaybackService::class.java).setAction(ACTION_TOGGLE),flags)
        val stop = PendingIntent.getService(this,2,Intent(this,MusicPlaybackService::class.java).setAction(ACTION_STOP),flags)
        val open = PendingIntent.getActivity(this,3,Intent(this,MainActivity::class.java),flags)
        val playing = player?.isPlaying == true
        return NotificationCompat.Builder(this,CHANNEL)
            .setSmallIcon(android.R.drawable.ic_media_play).setContentTitle(title).setContentText(artist)
            .setContentIntent(open).setOnlyAlertOnce(true).setOngoing(playing)
            .addAction(if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,if (playing) "Pause" else "Play",toggle)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel,"Stop",stop).build()
    }

    private fun updateNotification() { (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(NOTIFICATION_ID,notification()) }
    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
            .createNotificationChannel(NotificationChannel(CHANNEL,"Music playback",NotificationManager.IMPORTANCE_LOW))
    }
    private fun stopPlayback() {
        player?.release(); player = null
        if (Build.VERSION.SDK_INT >= 26) focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
    }
    override fun onDestroy() {
        if (noisyReceiverRegistered) { try { unregisterReceiver(noisyReceiver) } catch (_: Exception) { } }
        stopPlayback()
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
