package com.audiostream.receiver

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import java.io.DataInputStream
import java.net.Socket

class AudioReceiverService : Service() {
    companion object {
        private const val TAG = "AudioReceiver"
        private const val CHANNEL_ID = "receiver_channel"
        private const val NOTIF_ID = 1
        const val SAMPLE_RATE = 44100
        const val CHANNEL_CONFIG = AudioFormat.CHANNEL_OUT_STEREO
        const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
    }

    private var isRunning = false
    private var socket: Socket? = null
    private var audioTrack: AudioTrack? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIF_ID, buildNotification())
        val host = intent?.getStringExtra("HOST_IP") ?: "192.168.43.1"
        val port = intent?.getIntExtra("PORT", 9999) ?: 9999
        isRunning = true
        startReceiving(host, port)
        return START_STICKY
    }

    private fun startReceiving(host: String, port: Int) {
        Thread {
            var retries = 0
            while (isRunning && retries < 5) {
                try {
                    socket = Socket(host, port)
                    socket?.tcpNoDelay = true
                    socket?.setReceiveBufferSize(8192)
                    setupAudioTrack()
                    receiveAndPlay()
                } catch (e: Exception) {
                    Log.e(TAG, "Connection error: ${e.message}")
                    retries++
                    Thread.sleep(2000)
                }
            }
            if (retries >= 5) stopSelf()
        }.start()
    }

    private fun setupAudioTrack() {
        val bufferSize = AudioTrack.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT) * 4
        val audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
        audioManager.isSpeakerphoneOn = false
        audioManager.mode = AudioManager.MODE_NORMAL
        audioTrack = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(SAMPLE_RATE)
                        .setEncoding(AUDIO_FORMAT)
                        .setChannelMask(CHANNEL_CONFIG)
                        .build()
                )
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } else {
            AudioTrack(AudioManager.STREAM_MUSIC, SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT, bufferSize, AudioTrack.MODE_STREAM)
        }
        audioTrack?.setVolume(AudioTrack.getMaxVolume())
        audioTrack?.play()
    }

    private fun receiveAndPlay() {
        try {
            val inp = DataInputStream(socket!!.getInputStream())
            while (isRunning && socket?.isConnected == true) {
                val size = inp.readInt()
                val buffer = ByteArray(size)
                inp.readFully(buffer)
                audioTrack?.write(buffer, 0, size)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Receive error: ${e.message}")
        } finally {
            audioTrack?.stop()
            audioTrack?.release()
            socket?.close()
        }
    }

    private fun buildNotification(): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Audio Receiver", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Audio Receiver Active")
            .setContentText("Playing audio from Poco X7 Pro")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        audioTrack?.stop()
        audioTrack?.release()
        socket?.close()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
