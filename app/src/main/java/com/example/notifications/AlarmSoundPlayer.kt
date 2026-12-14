package com.example.notifications

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object AlarmSoundPlayer {
    private const val ALARM_TIMEOUT_MS = 90_000L

    private var mediaPlayer: MediaPlayer? = null
    private var activeVibrator: Vibrator? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val timeoutRunnable = Runnable { stop() }

    private val _previewingRingtone = MutableStateFlow<AlarmRingtone?>(null)
    val previewingRingtone: StateFlow<AlarmRingtone?> = _previewingRingtone.asStateFlow()

    private val _isAlarmRinging = MutableStateFlow(false)
    val isAlarmRinging: StateFlow<Boolean> = _isAlarmRinging.asStateFlow()

    @Synchronized
    fun startAlarm(context: Context, ringtone: AlarmRingtone) {
        stopInternal()
        val appContext = context.applicationContext
        val shouldLoop = ringtone.loopOnAlarm
        val started = playRawAudio(
            context = appContext,
            ringtone = ringtone,
            loop = shouldLoop,
            onCompleted = if (shouldLoop) {
                null
            } else {
                {
                    synchronized(this@AlarmSoundPlayer) {
                        stopInternal()
                    }
                }
            },
        )
        _isAlarmRinging.value = started
        startVibration(appContext, repeat = shouldLoop)
        if (shouldLoop) {
            mainHandler.postDelayed(timeoutRunnable, ALARM_TIMEOUT_MS)
        }
    }

    @Synchronized
    fun togglePreview(context: Context, ringtone: AlarmRingtone) {
        if (_previewingRingtone.value == ringtone) {
            stopInternal()
            return
        }
        stopInternal()
        val appContext = context.applicationContext
        val started = playRawAudio(
            context = appContext,
            ringtone = ringtone,
            loop = false,
            onCompleted = {
                synchronized(this@AlarmSoundPlayer) {
                    if (_previewingRingtone.value == ringtone) {
                        stopInternal()
                    }
                }
            },
        )
        _previewingRingtone.value = if (started) ringtone else null
    }

    @Synchronized
    fun stop() {
        stopInternal()
    }

    private fun stopInternal() {
        mainHandler.removeCallbacks(timeoutRunnable)
        runCatching {
            mediaPlayer?.let { player ->
                if (player.isPlaying) {
                    player.stop()
                }
                player.release()
            }
        }
        mediaPlayer = null
        runCatching { activeVibrator?.cancel() }
        activeVibrator = null
        _previewingRingtone.value = null
        _isAlarmRinging.value = false
    }

    private fun playRawAudio(
        context: Context,
        ringtone: AlarmRingtone,
        loop: Boolean,
        onCompleted: (() -> Unit)?,
    ): Boolean {
        return runCatching {
            val player = MediaPlayer()
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            player.setAudioAttributes(attrs)
            context.resources.openRawResourceFd(ringtone.rawResId).use { afd ->
                player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }
            player.isLooping = loop
            player.setOnCompletionListener {
                onCompleted?.invoke()
            }
            player.setOnErrorListener { _, _, _ ->
                stopInternal()
                true
            }
            player.prepare()
            player.start()
            mediaPlayer = player
            true
        }.getOrElse {
            mediaPlayer = null
            false
        }
    }

    private fun startVibration(context: Context, repeat: Boolean) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            if (!vibrator.hasVibrator()) return
            activeVibrator = vibrator

            if (repeat) {
                val pattern = longArrayOf(0L, 450L, 350L, 450L, 800L)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(pattern, 0)
                }
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(350L, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(350L)
                }
            }
        }
    }
}
