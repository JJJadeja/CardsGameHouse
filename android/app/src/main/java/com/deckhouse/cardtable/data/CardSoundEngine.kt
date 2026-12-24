package com.deckhouse.cardtable.data

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.Random
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Lightweight zero-asset procedural PCM sound engine for Club Regale.
 * Generates crisp, tactile card snaps, dealing flicks, flips, undo clicks,
 * ascending run-clear chords, chimes, chip clinks, and muted error thuds.
 */
object CardSoundEngine {
    private const val SAMPLE_RATE = 22050

    private val playExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "card-sound-play").apply { isDaemon = true }
    }
    private val releaseExecutor = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "card-sound-rel").apply { isDaemon = true }
    }

    @Volatile private var snapPcm: ShortArray? = null
    @Volatile private var flipPcm: ShortArray? = null
    @Volatile private var undoPcm: ShortArray? = null
    @Volatile private var chipPcm: ShortArray? = null
    @Volatile private var invalidPcm: ShortArray? = null
    @Volatile private var chimePcm: ShortArray? = null
    @Volatile private var runClearPcm: ShortArray? = null
    @Volatile private var losePcm: ShortArray? = null
    private val dealCache = HashMap<Int, ShortArray>()

    private val attrs: AudioAttributes by lazy {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }

    private val format: AudioFormat by lazy {
        AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
    }

    fun playCardSnap(enabled: Boolean) {
        if (!enabled) return
        playAsync { snapPcm ?: buildSnap().also { snapPcm = it } }
    }

    fun playCardDeal(enabled: Boolean, index: Int = 0) {
        if (!enabled) return
        val clamped = index.coerceIn(0, 12)
        val delayMs = (clamped * 38L)
        val play = {
            playAsync {
                synchronized(dealCache) {
                    dealCache.getOrPut(clamped) { buildDeal(clamped) }
                }
            }
        }
        if (delayMs <= 0L) play() else runCatching {
            releaseExecutor.schedule(play, delayMs, TimeUnit.MILLISECONDS)
        }
    }

    fun playCardFlip(enabled: Boolean) {
        if (!enabled) return
        playAsync { flipPcm ?: buildFlip().also { flipPcm = it } }
    }

    fun playCardUndo(enabled: Boolean) {
        if (!enabled) return
        playAsync { undoPcm ?: buildUndo().also { undoPcm = it } }
    }

    fun playChipClick(enabled: Boolean) {
        if (!enabled) return
        playAsync { chipPcm ?: buildChip().also { chipPcm = it } }
    }

    fun playInvalidBuzz(enabled: Boolean) {
        if (!enabled) return
        playAsync { invalidPcm ?: buildInvalid().also { invalidPcm = it } }
    }

    fun playTrumpChime(enabled: Boolean) {
        if (!enabled) return
        playAsync { chimePcm ?: buildChime().also { chimePcm = it } }
    }

    fun playRunClear(enabled: Boolean) {
        if (!enabled) return
        playAsync { runClearPcm ?: buildRunClear().also { runClearPcm = it } }
    }

    fun playMatchOutcome(enabled: Boolean, won: Boolean) {
        if (!enabled) return
        if (won) playTrumpChime(true)
        else playAsync { losePcm ?: buildLose().also { losePcm = it } }
    }

    private fun playAsync(pcmProvider: () -> ShortArray) {
        runCatching {
            playExecutor.execute {
                runCatching {
                    val pcm = pcmProvider()
                    val byteLen = pcm.size * 2
                    val track = AudioTrack.Builder()
                        .setAudioAttributes(attrs)
                        .setAudioFormat(format)
                        .setBufferSizeInBytes(byteLen.coerceAtLeast(256))
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build()
                    track.write(pcm, 0, pcm.size)
                    track.play()
                    val durationMs = ((pcm.size * 1000L) / SAMPLE_RATE) + 90L
                    releaseExecutor.schedule({
                        runCatching {
                            track.stop()
                            track.release()
                        }
                    }, durationMs, TimeUnit.MILLISECONDS)
                }
            }
        }
    }

    private fun toShort(sample: Double): Short =
        (sample.coerceIn(-1.0, 1.0) * 32767.0).toInt().toShort()

    /** Crisp card snap onto felt: short soft thump + tiny paper brush transient. */
    private fun buildSnap(): ShortArray {
        val len = (SAMPLE_RATE * 0.06).toInt()
        val out = ShortArray(len)
        val rng = Random(42L)
        var phase = 0.0
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE
            val freq = 300.0 * exp(-t * 26.0) + 88.0
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val tone = sin(phase) * exp(-t * 58.0) * 0.42
            val noise = (rng.nextDouble() * 2.0 - 1.0) * exp(-t * 145.0) * 0.28
            out[i] = toShort(tone + noise)
        }
        return out
    }

    /** Silky card deal flick with gentle rising pitch for waterfalls. */
    private fun buildDeal(index: Int): ShortArray {
        val len = (SAMPLE_RATE * 0.052).toInt()
        val out = ShortArray(len)
        val rng = Random(100L + index)
        var phase = 0.0
        val baseFreq = 400.0 + index * 22.0
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE
            val freq = baseFreq * exp(-t * 28.0) + 125.0
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val tone = sin(phase) * exp(-t * 68.0) * 0.24
            val brush = (rng.nextDouble() * 2.0 - 1.0) * exp(-t * 95.0) * 0.22
            out[i] = toShort(tone + brush)
        }
        return out
    }

    /** Quick airy flip when revealing a face-down card. */
    private fun buildFlip(): ShortArray {
        val len = (SAMPLE_RATE * 0.065).toInt()
        val out = ShortArray(len)
        val rng = Random(77L)
        var phase = 0.0
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE
            val freq = 220.0 + (t / 0.065) * 420.0
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val env = sin((t / 0.065) * PI)
            val brush = (rng.nextDouble() * 2.0 - 1.0) * env * 0.16
            val tone = sin(phase) * env * 0.18
            out[i] = toShort(tone + brush)
        }
        return out
    }

    /** Subtle soft reverse step click for Undo / Redo. */
    private fun buildUndo(): ShortArray {
        val len = (SAMPLE_RATE * 0.075).toInt()
        val out = ShortArray(len)
        var phase = 0.0
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE
            val freq = 360.0 - (t / 0.075) * 140.0
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val tone = sin(phase) * exp(-t * 42.0) * 0.26
            out[i] = toShort(tone)
        }
        return out
    }

    /** Crisp poker chip / parlor button clink. */
    private fun buildChip(): ShortArray {
        val len = (SAMPLE_RATE * 0.048).toInt()
        val out = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE
            val s = (sin(2.0 * PI * 1420.0 * t) * 0.16 + sin(2.0 * PI * 2180.0 * t) * 0.12) * exp(-t * 95.0)
            out[i] = toShort(s)
        }
        return out
    }

    /** Soft muted wooden thud for invalid moves (pleasant, never harsh). */
    private fun buildInvalid(): ShortArray {
        val len = (SAMPLE_RATE * 0.12).toInt()
        val out = ShortArray(len)
        var phase = 0.0
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE
            val freq = 148.0 - (t / 0.12) * 34.0
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val s = (sin(phase) + 0.35 * sin(2.0 * phase)) * exp(-t * 24.0) * 0.28
            out[i] = toShort(s)
        }
        return out
    }

    /** Warm golden parlor bell triad for wins, trumps, and highlights. */
    private fun buildChime(): ShortArray {
        val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.50)
        val noteStep = 0.07
        val totalSec = notes.size * noteStep + 0.34
        val len = (SAMPLE_RATE * totalSec).toInt()
        val out = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE
            var acc = 0.0
            for (idx in notes.indices) {
                val nt = t - idx * noteStep
                if (nt >= 0.0) {
                    val f = notes[idx]
                    val env = exp(-nt * 6.8) * (1.0 - exp(-nt * 120.0))
                    acc += (sin(2.0 * PI * f * nt) * 0.20 + sin(2.0 * PI * f * 2.0 * nt) * 0.05) * env
                }
            }
            out[i] = toShort(acc)
        }
        return out
    }

    /** Shimmering ascending run-clear fanfare for Spider K→A runs & foundations. */
    private fun buildRunClear(): ShortArray {
        val notes = doubleArrayOf(440.0, 554.37, 659.25, 880.0, 1108.73)
        val noteStep = 0.052
        val totalSec = notes.size * noteStep + 0.36
        val len = (SAMPLE_RATE * totalSec).toInt()
        val out = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE
            var acc = 0.0
            for (idx in notes.indices) {
                val nt = t - idx * noteStep
                if (nt >= 0.0) {
                    val f = notes[idx]
                    val env = exp(-nt * 5.8) * (1.0 - exp(-nt * 140.0))
                    acc += (sin(2.0 * PI * f * nt) * 0.18 + sin(2.0 * PI * f * 2.0 * nt) * 0.06) * env
                }
            }
            out[i] = toShort(acc)
        }
        return out
    }

    /** Gentle descending tone on round loss. */
    private fun buildLose(): ShortArray {
        val notes = doubleArrayOf(392.0, 329.63, 261.63)
        val noteStep = 0.095
        val totalSec = notes.size * noteStep + 0.28
        val len = (SAMPLE_RATE * totalSec).toInt()
        val out = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE
            var acc = 0.0
            for (idx in notes.indices) {
                val nt = t - idx * noteStep
                if (nt >= 0.0) {
                    val f = notes[idx]
                    val env = exp(-nt * 7.5) * (1.0 - exp(-nt * 90.0))
                    acc += sin(2.0 * PI * f * nt) * 0.18 * env
                }
            }
            out[i] = toShort(acc)
        }
        return out
    }
}
