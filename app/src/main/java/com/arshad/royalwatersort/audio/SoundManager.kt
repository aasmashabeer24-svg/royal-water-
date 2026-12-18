package com.arshad.royalwatersort.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

enum class Sfx { TAP, POUR, COMPLETE, WIN, ERROR, UNLOCK, COIN, BUTTON }
enum class Haptic { LIGHT, MEDIUM, SUCCESS, ERROR }

/**
 * Sound effects + haptic vibration.
 *
 * All sounds are SYNTHESISED in code on first launch (written once to the cache folder as tiny WAVs
 * and played through SoundPool). No audio files ship in the APK, so the app stays small and works offline.
 */
object SoundManager {

    @Volatile var soundOn: Boolean = true
    @Volatile var vibrationOn: Boolean = true

    private const val SAMPLE_RATE = 22050
    private const val CACHE_VERSION = "v1"

    private var soundPool: SoundPool? = null
    private val soundIds = ConcurrentHashMap<Sfx, Int>()
    private val loadedIds: MutableSet<Int> = ConcurrentHashMap.newKeySet()
    private var vibrator: Vibrator? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun init(context: Context) {
        if (soundPool != null) return
        val app = context.applicationContext

        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

        val pool = SoundPool.Builder()
            .setMaxStreams(6)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) loadedIds.add(sampleId)
        }
        soundPool = pool

        scope.launch {
            for (sfx in Sfx.entries) {
                try {
                    val file = File(app.cacheDir, "sfx_${CACHE_VERSION}_${sfx.name.lowercase()}.wav")
                    if (!file.exists() || file.length() < 100) writeWav(file, synth(sfx))
                    soundIds[sfx] = pool.load(file.absolutePath, 1)
                } catch (_: Exception) {
                    // A missing sound must never crash the game.
                }
            }
        }
    }

    fun play(sfx: Sfx, volume: Float = 1f, rate: Float = 1f) {
        if (!soundOn) return
        val pool = soundPool ?: return
        val id = soundIds[sfx] ?: return
        if (id !in loadedIds) return
        pool.play(id, volume, volume, 1, 0, rate.coerceIn(0.5f, 2f))
    }

    fun haptic(type: Haptic) {
        if (!vibrationOn) return
        val v = vibrator ?: return
        try {
            if (!v.hasVibrator()) return
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                    val effect = when (type) {
                        Haptic.LIGHT -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
                        Haptic.MEDIUM -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
                        Haptic.ERROR -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK)
                        Haptic.SUCCESS -> VibrationEffect.createWaveform(
                            longArrayOf(0, 40, 70, 40, 70, 90), intArrayOf(0, 160, 0, 200, 0, 255), -1
                        )
                    }
                    v.vibrate(effect)
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
                    val effect = when (type) {
                        Haptic.LIGHT -> VibrationEffect.createOneShot(12, 90)
                        Haptic.MEDIUM -> VibrationEffect.createOneShot(22, 160)
                        Haptic.ERROR -> VibrationEffect.createWaveform(longArrayOf(0, 30, 50, 30), -1)
                        Haptic.SUCCESS -> VibrationEffect.createWaveform(longArrayOf(0, 40, 70, 40, 70, 90), -1)
                    }
                    v.vibrate(effect)
                }
                else -> {
                    @Suppress("DEPRECATION")
                    v.vibrate(
                        when (type) {
                            Haptic.LIGHT -> 12L
                            Haptic.MEDIUM -> 22L
                            Haptic.ERROR -> 45L
                            Haptic.SUCCESS -> 80L
                        }
                    )
                }
            }
        } catch (_: Exception) {
        }
    }

    // ------------------------------------------------------------------ synthesis

    private fun synth(s: Sfx): ShortArray = when (s) {
        Sfx.TAP -> render(0.14) { t ->
            0.45 * sin(2 * PI * 1500 * t) * exp(-t * 35) + 0.15 * sin(2 * PI * 3900 * t) * exp(-t * 60)
        }

        Sfx.BUTTON -> render(0.09) { t -> 0.45 * sin(sweepPhase(t, 900.0, 480.0, 0.09)) * exp(-t * 40) }

        Sfx.POUR -> {
            val noise = Random(7)
            var lp = 0.0
            val bubbles = doubleArrayOf(0.0, 0.07, 0.15, 0.21, 0.29, 0.36, 0.44, 0.51)
            render(0.65) { t ->
                var v = 0.0
                for ((k, t0) in bubbles.withIndex()) {
                    val dt = t - t0
                    if (dt in 0.0..0.08) {
                        val f0 = 260.0 + (k % 3) * 60.0
                        v += 0.33 * sin(sweepPhase(dt, f0, f0 * 2.6, 0.08)) * exp(-dt * 38)
                    }
                }
                lp += 0.08 * (noise.nextDouble(-1.0, 1.0) - lp)
                val env = min(1.0, t / 0.05) * min(1.0, (0.65 - t) / 0.15)
                v + lp * 0.5 * env
            }
        }

        Sfx.COMPLETE -> render(0.95) { t ->
            bell(t, 1318.5) + bell(t - 0.07, 1568.0) + bell(t - 0.14, 2093.0)
        }

        Sfx.WIN -> render(1.6) { t ->
            val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.5)
            var v = 0.0
            for (i in notes.indices) v += brass(t - i * 0.12, notes[i], 0.22)
            for (f in notes) v += brass(t - 0.55, f, 1.0) * 0.6
            v * 0.55
        }

        Sfx.ERROR -> render(0.18) { t ->
            0.42 * (sin(2 * PI * 170 * t) + 0.3 * sin(2 * PI * 510 * t)) * exp(-t * 18)
        }

        Sfx.UNLOCK -> render(0.75) { t ->
            val sweep = if (t < 0.25) 0.3 * sin(sweepPhase(t, 500.0, 1400.0, 0.25)) * min(1.0, (0.25 - t) * 20 + 0.2) else 0.0
            sweep + bell(t - 0.22, 1760.0) * 1.2
        }

        Sfx.COIN -> render(0.42) { t ->
            if (t < 0.07) 0.3 * (sin(2 * PI * 988 * t) + 0.25 * sin(2 * PI * 2964 * t))
            else {
                val d = t - 0.07
                0.3 * (sin(2 * PI * 1318.5 * d) + 0.25 * sin(2 * PI * 3955.5 * d)) * exp(-d * 9)
            }
        }
    }

    /** Glass bell partial stack. Silent before its start time. */
    private fun bell(dt: Double, f: Double): Double {
        if (dt < 0) return 0.0
        val a = min(1.0, dt / 0.004)
        return a * 0.22 * (sin(2 * PI * f * dt) * exp(-dt * 6) + 0.4 * sin(2 * PI * f * 2.76 * dt) * exp(-dt * 14))
    }

    /** Warm "brass" tone for the fanfare. */
    private fun brass(dt: Double, f: Double, length: Double): Double {
        if (dt < 0 || dt > length + 0.3) return 0.0
        val attack = min(1.0, dt / 0.015)
        val release = if (dt > length) exp(-(dt - length) * 14) else 1.0
        val w = 2 * PI * f * dt
        return 0.16 * attack * release * exp(-dt * 1.2) *
            (sin(w) + 0.5 * sin(2 * w) + 0.28 * sin(3 * w) + 0.12 * sin(4 * w))
    }

    /** Phase of a linear frequency sweep f0 -> f1 over [dur] seconds. */
    private fun sweepPhase(t: Double, f0: Double, f1: Double, dur: Double): Double =
        2 * PI * (f0 * t + (f1 - f0) * t * t / (2 * dur))

    private inline fun render(seconds: Double, f: (Double) -> Double): ShortArray {
        val n = (seconds * SAMPLE_RATE).toInt()
        val fade = 0.006 * SAMPLE_RATE
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i / SAMPLE_RATE.toDouble()
            var v = f(t)
            val tail = (n - i) / fade
            if (tail < 1.0) v *= tail
            out[i] = (v.coerceIn(-1.0, 1.0) * 32767 * 0.9).toInt().toShort()
        }
        return out
    }

    private fun writeWav(file: File, pcm: ShortArray) {
        val dataLen = pcm.size * 2
        val buf = ByteBuffer.allocate(44 + dataLen).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("RIFF".toByteArray())
        buf.putInt(36 + dataLen)
        buf.put("WAVE".toByteArray())
        buf.put("fmt ".toByteArray())
        buf.putInt(16)
        buf.putShort(1)                       // PCM
        buf.putShort(1)                       // mono
        buf.putInt(SAMPLE_RATE)
        buf.putInt(SAMPLE_RATE * 2)           // byte rate
        buf.putShort(2)                       // block align
        buf.putShort(16)                      // bits per sample
        buf.put("data".toByteArray())
        buf.putInt(dataLen)
        for (s in pcm) buf.putShort(s)
        FileOutputStream(file).use { it.write(buf.array()) }
    }
}
