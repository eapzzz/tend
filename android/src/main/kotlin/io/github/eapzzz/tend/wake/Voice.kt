package io.github.eapzzz.tend.wake

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import android.util.Log
import kotlin.math.ceil

/** The sound and the shaking. Falls back from the chosen sound to the phone's own, and then to a plain beep: silence is never an answer. */
class Voice(private val context: Context, private val wake: Wake) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val shaker = context.getSystemService(VibratorManager::class.java).defaultVibrator
    private val alarm = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(alarm).build()
    private var player: MediaPlayer? = null
    private var beep: ToneGenerator? = null
    private var beeped = 0L
    private var share = 1f
    private var gain = 0f
    var on = false; private set
    /** The gentle sound of a nap is playing. */
    var soft = false; private set

    /** [loud] 1–100 of what the phone can do. */
    fun start(loud: Int, shake: Boolean, soft: Boolean) {
        if (on) return
        on = true
        this.soft = soft
        if (wake.volume == null) wake.volume = audio.getStreamVolume(AudioManager.STREAM_ALARM)
        level(loud)
        audio.requestAudioFocus(focus)
        play(listOfNotNull(wake.gentle.takeIf { soft && wake.unlocked }, wake.sound.takeIf { wake.unlocked }, RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_ALARM), RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)).distinct())
        if (shake && !soft) shaker.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 600, 500), 0), VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
    }

    private fun play(sounds: List<android.net.Uri>) {
        val uri = sounds.firstOrNull() ?: run { beep = runCatching { ToneGenerator(AudioManager.STREAM_ALARM, ToneGenerator.MAX_VOLUME) }.getOrNull(); return }
        val next = MediaPlayer()
        player = next
        fun on(problem: Any) { Log.w(Wake.TAG, "Cannot play this sound, taking the next one: $problem"); if (player === next) { next.release(); player = null; play(sounds.drop(1)) } }
        try {
            next.setAudioAttributes(alarm)
            next.setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
            next.setDataSource(context, uri)
            next.isLooping = true
            next.setOnPreparedListener { if (it === player) { it.setVolume(gain * share, gain * share); it.start() } }
            next.setOnErrorListener { _, what, extra -> on("$what/$extra"); true }
            next.prepareAsync()
        } catch (e: Exception) { on(e) }
    }

    /** The phone's alarm volume; asked for again and again while the keys must not silence it. */
    fun level(loud: Int) {
        val most = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        val step = ceil(most * loud / 100f).toInt().coerceIn(1, most)
        if (audio.getStreamVolume(AudioManager.STREAM_ALARM) != step) runCatching { audio.setStreamVolume(AudioManager.STREAM_ALARM, step, 0) }
        share = (loud / 100f / (step.toFloat() / most)).coerceIn(0.05f, 1f)
    }

    fun gain(v: Float, now: Long) {
        gain = v
        player?.let { runCatching { it.setVolume(v * share, v * share) } }
        beep?.let { if (now - beeped > 1_200) { beeped = now; it.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 900) } }
    }

    fun stop() {
        if (on) { shaker.cancel(); audio.abandonAudioFocusRequest(focus) }
        on = false
        player?.release(); player = null
        beep?.release(); beep = null
        wake.volume?.let { runCatching { audio.setStreamVolume(AudioManager.STREAM_ALARM, it, 0) }; wake.volume = null }
    }
}
