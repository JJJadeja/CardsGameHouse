package com.deckhouse.cardtable.data

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.Random
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Studio-grade zero-asset procedural card foley & parlor audio engine for Club Regale.
 *
 * Uses 44.1 kHz synthesis with biquad-filtered pink/linen noise bursts, dual cardstock
 * slap transients, damped felt-table thumps, clay-chip ceramic ticks, muted mahogany
 * double-knocks, and warm celesta-style harmonic parlor bells — zero harsh sine beeps.
 */
object CardSoundEngine {
    private const val SAMPLE_RATE = 44100

    private val playExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "card-sound-play").apply { isDaemon = true }
    }
    private val releaseExecutor = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "card-sound-rel").apply { isDaemon = true }
    }
    private const val MAX_ACTIVE_TRACKS = 8
    private val activeTracks = ArrayDeque<AudioTrack>()

    private val snapCounter = AtomicInteger(0)
    private val flipCounter = AtomicInteger(0)
    private val dealCounter = AtomicInteger(0)

    @Volatile private var snapVariants: Array<ShortArray>? = null
    @Volatile private var flipVariants: Array<ShortArray>? = null
    @Volatile private var undoPcm: ShortArray? = null
    @Volatile private var chipPcm: ShortArray? = null
    @Volatile private var invalidPcm: ShortArray? = null
    @Volatile private var chimePcm: ShortArray? = null
    @Volatile private var pushChimePcm: ShortArray? = null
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
        val idx = (snapCounter.getAndIncrement() and 3)
        playAsync {
            val pool = snapVariants ?: Array(4) { buildSnap(it) }.also { snapVariants = it }
            pool[idx]
        }
    }

    fun playCardDeal(enabled: Boolean, index: Int = 0) {
        if (!enabled) return
        val clamped = index.coerceIn(0, 12)
        val delayMs = clamped * 36L
        val variant = (dealCounter.getAndIncrement() + clamped) and 3
        val key = (clamped shl 2) or variant
        val play = {
            playAsync {
                synchronized(dealCache) {
                    dealCache.getOrPut(key) { buildDeal(clamped, variant) }
                }
            }
        }
        if (delayMs <= 0L) play() else runCatching {
            releaseExecutor.schedule(play, delayMs, TimeUnit.MILLISECONDS)
        }
    }

    fun playCardFlip(enabled: Boolean, delayMs: Long = 0L) {
        if (!enabled) return
        val idx = flipCounter.getAndIncrement() and 2
        val play = {
            playAsync {
                val pool = flipVariants ?: Array(3) { buildFlip(it) }.also { flipVariants = it }
                pool[idx]
            }
        }
        if (delayMs <= 0L) play() else runCatching {
            releaseExecutor.schedule(play, delayMs, TimeUnit.MILLISECONDS)
        }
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

    fun playPushChime(enabled: Boolean) {
        if (!enabled) return
        playAsync { pushChimePcm ?: buildPushChime().also { pushChimePcm = it } }
    }

    fun playMatchOutcome(enabled: Boolean, won: Boolean) {
        if (!enabled) return
        if (won) playTrumpChime(true)
        else playAsync { losePcm ?: buildLose().also { losePcm = it } }
    }

    private fun playAsync(pcmProvider: () -> ShortArray) {
        runCatching {
            playExecutor.execute {
                val pcm = runCatching { pcmProvider() }.getOrNull() ?: return@execute
                if (pcm.isEmpty()) return@execute
                val rawBytes = pcm.size * 2
                val minBytes = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(4096)
                val bufBytes = maxOf(rawBytes, minBytes)
                val padded = if (bufBytes / 2 > pcm.size) pcm.copyOf(bufBytes / 2) else pcm
                val track = buildStaticTrack(bufBytes, attrs)
                    ?: buildStaticTrack(
                        bufBytes,
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    ?: return@execute
                runCatching {
                    val written = track.write(padded, 0, padded.size)
                    if (written <= 0) {
                        track.release()
                        return@execute
                    }
                    track.setVolume(1.0f)
                    synchronized(activeTracks) {
                        while (activeTracks.size >= MAX_ACTIVE_TRACKS) {
                            val oldest = activeTracks.removeFirst()
                            runCatching {
                                if (oldest.playState == AudioTrack.PLAYSTATE_PLAYING) oldest.stop()
                                oldest.release()
                            }
                        }
                        activeTracks.addLast(track)
                    }
                    track.play()
                    val durationMs = ((padded.size * 1000L) / SAMPLE_RATE) + 180L
                    releaseExecutor.schedule({
                        val shouldRelease = synchronized(activeTracks) {
                            activeTracks.remove(track)
                        }
                        if (shouldRelease) {
                            runCatching {
                                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                                    track.stop()
                                }
                                track.release()
                            }
                        }
                    }, durationMs, TimeUnit.MILLISECONDS)
                }.onFailure {
                    synchronized(activeTracks) { activeTracks.remove(track) }
                    runCatching { track.release() }
                }
            }
        }
    }

    private fun buildStaticTrack(bufBytes: Int, audioAttrs: AudioAttributes): AudioTrack? {
        return runCatching {
            val t = AudioTrack.Builder()
                .setAudioAttributes(audioAttrs)
                .setAudioFormat(format)
                .setBufferSizeInBytes(bufBytes)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            if (t.state == AudioTrack.STATE_INITIALIZED) t else {
                t.release()
                null
            }
        }.getOrNull()
    }

    /** Soft analog limiter so card snaps & chimes stay crisp and audible on phone speakers. */
    private fun toShort(sample: Double): Short =
        (tanh(sample * 1.42) * 31000.0).toInt().coerceIn(-32767, 32767).toShort()

    /** Smooth raised-cosine fade-in/out to eliminate clicks and buffer-end AudioTrack pops. */
    private fun applyEdgeFade(out: ShortArray, fadeInSamples: Int, fadeOutSamples: Int) {
        val len = out.size
        val inCount = fadeInSamples.coerceAtMost(len / 2)
        val outCount = fadeOutSamples.coerceAtMost(len / 2)
        for (i in 0 until inCount) {
            val g = 0.5 * (1.0 - cos(PI * i / inCount))
            out[i] = (out[i] * g).toInt().toShort()
        }
        for (i in 0 until outCount) {
            val g = 0.5 * (1.0 + cos(PI * i / outCount))
            val idx = len - outCount + i
            out[idx] = (out[idx] * g).toInt().toShort()
        }
    }

    /** Lightweight 2-pole RBJ biquad filter for realistic paper/felt frequency shaping. */
    private class Biquad {
        private var b0 = 1.0
        private var b1 = 0.0
        private var b2 = 0.0
        private var a1 = 0.0
        private var a2 = 0.0
        private var z1 = 0.0
        private var z2 = 0.0

        fun bandpass(freqHz: Double, q: Double) {
            val f = freqHz.coerceIn(40.0, SAMPLE_RATE * 0.45)
            val w0 = 2.0 * PI * f / SAMPLE_RATE
            val alpha = sin(w0) / (2.0 * q.coerceAtLeast(0.25))
            val a0 = 1.0 + alpha
            b0 = alpha / a0
            b1 = 0.0
            b2 = -alpha / a0
            a1 = (-2.0 * cos(w0)) / a0
            a2 = (1.0 - alpha) / a0
        }

        fun lowpass(freqHz: Double, q: Double = 0.707) {
            val f = freqHz.coerceIn(40.0, SAMPLE_RATE * 0.45)
            val w0 = 2.0 * PI * f / SAMPLE_RATE
            val cosW = cos(w0)
            val alpha = sin(w0) / (2.0 * q.coerceAtLeast(0.25))
            val a0 = 1.0 + alpha
            b0 = ((1.0 - cosW) * 0.5) / a0
            b1 = (1.0 - cosW) / a0
            b2 = ((1.0 - cosW) * 0.5) / a0
            a1 = (-2.0 * cosW) / a0
            a2 = (1.0 - alpha) / a0
        }

        fun highpass(freqHz: Double, q: Double = 0.707) {
            val f = freqHz.coerceIn(30.0, SAMPLE_RATE * 0.45)
            val w0 = 2.0 * PI * f / SAMPLE_RATE
            val cosW = cos(w0)
            val alpha = sin(w0) / (2.0 * q.coerceAtLeast(0.25))
            val a0 = 1.0 + alpha
            b0 = ((1.0 + cosW) * 0.5) / a0
            b1 = (-(1.0 + cosW)) / a0
            b2 = ((1.0 + cosW) * 0.5) / a0
            a1 = (-2.0 * cosW) / a0
            a2 = (1.0 - alpha) / a0
        }

        fun process(x: Double): Double {
            val y = b0 * x + z1
            z1 = b1 * x - a1 * y + z2
            z2 = b2 * x - a2 * y
            return y
        }
    }

    /** Pink-weighted noise for organic cardstock & wool-felt texture (less harsh hiss than white noise). */
    private class PinkNoise(seed: Long) {
        private val rng = Random(seed)
        private var b0 = 0.0
        private var b1 = 0.0
        private var b2 = 0.0

        fun next(): Double {
            val white = rng.nextDouble() * 2.0 - 1.0
            b0 = 0.997 * b0 + white * 0.029
            b1 = 0.985 * b1 + white * 0.032
            b2 = 0.950 * b2 + white * 0.048
            return (b0 + b1 + b2 + white * 0.24) * 1.4
        }

        fun nextWhite(): Double = rng.nextDouble() * 2.0 - 1.0
    }

    /**
     * Realistic cardstock snap onto wool felt:
     *  - Dull table-baize low thump (no synth pitch sweep)
     *  - Edge contact click at t=0ms
     *  - Flat air-cushion linen slap at t=5.5ms
     *  - Soft tail friction settling into felt
     */
    private fun buildSnap(variant: Int): ShortArray {
        val durSec = 0.095
        val len = (SAMPLE_RATE * durSec).toInt()
        val out = ShortArray(len)
        val pink = PinkNoise(401L + variant * 73L)
        val pink2 = PinkNoise(911L + variant * 37L)

        val jitter = (variant - 1.5) * 0.06
        val bpEdge = Biquad().apply { bandpass(1650.0 * (1.0 + jitter), 1.05) }
        val bpSlap = Biquad().apply { bandpass(980.0 * (1.0 - jitter * 0.5), 0.85) }
        val bpLinen = Biquad().apply { bandpass(2450.0 * (1.0 + jitter * 0.4), 1.15) }
        val lpFelt = Biquad().apply { lowpass(145.0 + variant * 10.0, 0.78) }

        val slapOffset = 0.006 + variant * 0.0008
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE
            val nP = pink.next()
            val nP2 = pink2.next()

            // Soft cardstock edge touch (pink noise, zero harsh white crackle)
            val edgeEnv = exp(-t * 240.0) * (1.0 - exp(-t * 1600.0))
            val edge = bpEdge.process(nP2) * edgeEnv * 0.92

            // Warm flat linen card slap onto green wool baize
            val ts = t - slapOffset
            val slapEnv = if (ts >= 0.0) exp(-ts * 115.0) * (1.0 - exp(-ts * 1200.0)) else 0.0
            val slap = bpSlap.process(nP) * slapEnv * 1.45

            // Delicate coated-stock brush overtone (smooth, never piercing)
            val linenEnv = if (ts >= 0.0) exp(-ts * 165.0) * (1.0 - exp(-ts * 1800.0)) else 0.0
            val linen = bpLinen.process(nP2) * linenEnv * 0.42

            // Smooth damped felt-table body thump (half-sine pulse, zero hard step click)
            val bodyPulse = if (t in 0.0..0.009) sin(PI * t / 0.009) else 0.0
            val felt = lpFelt.process(bodyPulse * 1.25 + nP * exp(-t * 95.0) * 0.35) * 0.72

            out[i] = toShort((edge + slap + linen + felt) * 1.24)
        }
        applyEdgeFade(out, fadeInSamples = 48, fadeOutSamples = 420)
        return out
    }

    /**
     * Realistic card deal flick:
     *  - Smooth thumb release transient off the top of the deck
     *  - Silky sweeping wool-felt swoosh (moving bandpass filter)
     *  - Subtle feather-light landing tick
     */
    private fun buildDeal(index: Int, variant: Int): ShortArray {
        val durSec = 0.098
        val len = (SAMPLE_RATE * durSec).toInt()
        val out = ShortArray(len)
        val pink = PinkNoise(1200L + index * 29L + variant * 113L)
        val pink2 = PinkNoise(2300L + index * 19L + variant * 97L)

        val pitchLift = 1.0 + (index.coerceAtMost(8) * 0.02) + (variant - 1.5) * 0.025
        val bpFlick = Biquad().apply { bandpass(2350.0 * pitchLift, 1.25) }
        val bpSlide = Biquad()
        val bpLand = Biquad().apply { bandpass(1250.0 * pitchLift, 0.95) }
        val lpBody = Biquad().apply { lowpass(165.0, 0.78) }

        val landAt = 0.044 + (variant * 0.0025)
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE
            val nP = pink.next()
            val nP2 = pink2.next()

            // Deck thumb-edge flick
            val flickEnv = exp(-t * 220.0) * (1.0 - exp(-t * 1800.0))
            val flick = bpFlick.process(nP2) * flickEnv * 0.85

            // Silky card gliding across baize/air (sweeping bandpass 980Hz -> 2300Hz -> 1300Hz)
            val norm = (t / 0.068).coerceIn(0.0, 1.0)
            val sweepFreq = (980.0 + sin(norm * PI) * 1320.0) * pitchLift
            bpSlide.bandpass(sweepFreq, 1.1)
            val slideEnv = sin(norm * PI) * exp(-t * 22.0) * 0.9
            val slide = bpSlide.process(nP) * slideEnv * 1.2

            // Soft landing tick with smooth half-sine felt bump
            val tl = t - landAt
            val landEnv = if (tl >= 0.0) exp(-tl * 180.0) * (1.0 - exp(-tl * 1500.0)) else 0.0
            val land = bpLand.process(nP) * landEnv * 0.75
            val bodyPulse = if (tl in 0.0..0.008) sin(PI * tl / 0.008) else 0.0
            val body = lpBody.process(bodyPulse * 0.8) * 0.42

            // Gently attenuate trailing cards in rapid deal cascades so waves stay airy & unclipped
            val cascadeGain = if (index == 0) 1.16 else 0.92
            out[i] = toShort((flick + slide + land + body) * cascadeGain)
        }
        applyEdgeFade(out, fadeInSamples = 48, fadeOutSamples = 420)
        return out
    }

    /**
     * Realistic card turn / flip:
     *  - Subtle cardstock flex snap
     *  - Airy paper arc flutter (sweeping bandpass noise)
     *  - Delicate touch-down on felt
     */
    private fun buildFlip(variant: Int): ShortArray {
        val durSec = 0.115
        val len = (SAMPLE_RATE * durSec).toInt()
        val out = ShortArray(len)
        val pink = PinkNoise(3100L + variant * 61L)
        val white = PinkNoise(4100L + variant * 43L)

        val jitter = (variant - 1) * 0.05
        val bpFlex = Biquad().apply { bandpass(2850.0 * (1.0 + jitter), 1.6) }
        val bpFlutter = Biquad()
        val bpSettle = Biquad().apply { bandpass(1400.0 * (1.0 - jitter), 0.9) }

        val settleAt = 0.068
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE
            val nP = pink.next()
            val nW = white.nextWhite()

            // Card edge flex
            val flexEnv = exp(-t * 240.0) * (1.0 - exp(-t * 3600.0))
            val flex = bpFlex.process(nW) * flexEnv * 0.9

            // Mid-air paper flutter as face turns upward
            val arc = (t / 0.088).coerceIn(0.0, 1.0)
            bpFlutter.bandpass((950.0 + sin(arc * PI) * 1850.0) * (1.0 + jitter), 1.15)
            val flutterEnv = sin(arc * PI) * sqrt(arc.coerceAtLeast(0.001)) * 0.85
            val flutter = bpFlutter.process(nP) * flutterEnv * 1.1

            // Soft landing settle
            val ts = t - settleAt
            val settleEnv = if (ts >= 0.0) exp(-ts * 190.0) * (1.0 - exp(-ts * 2400.0)) else 0.0
            val settle = bpSettle.process(nP) * settleEnv * 0.92

            out[i] = toShort(flex + flutter + settle)
        }
        applyEdgeFade(out, fadeInSamples = 48, fadeOutSamples = 460)
        return out
    }

    /** Soft reverse felt-slide brush for Undo / Redo. */
    private fun buildUndo(): ShortArray {
        val durSec = 0.095
        val len = (SAMPLE_RATE * durSec).toInt()
        val out = ShortArray(len)
        val pink = PinkNoise(5500L)
        val bpSlide = Biquad()
        val bpClick = Biquad().apply { bandpass(1650.0, 1.2) }
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE
            val u = (t / durSec).coerceIn(0.0, 1.0)
            // Sweeps slightly downward — feels like gently pulling a card back into place
            bpSlide.bandpass(1950.0 - u * 1050.0, 1.15)
            val slideEnv = sin(u * PI) * 0.82
            val slide = bpSlide.process(pink.next()) * slideEnv * 0.92
            val click = bpClick.process(pink.next()) * exp(-t * 260.0) * 0.35
            out[i] = toShort(slide + click)
        }
        applyEdgeFade(out, fadeInSamples = 48, fadeOutSamples = 420)
        return out
    }

    /** Crisp clay-composite casino chip clack (dual ceramic transients, smooth fades). */
    private fun buildChip(): ShortArray {
        val durSec = 0.068
        val len = (SAMPLE_RATE * durSec).toInt()
        val out = ShortArray(len)
        val white = PinkNoise(6100L)
        val hpTick = Biquad().apply { highpass(2200.0, 0.85) }
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE
            val click = hpTick.process(white.next()) * exp(-t * 420.0) * 0.48
            val ceramic1 = (
                sin(2.0 * PI * 3240.0 * t) * 0.12 +
                    sin(2.0 * PI * 4790.0 * t) * 0.08 +
                    sin(2.0 * PI * 6120.0 * t) * 0.04
                ) * exp(-t * 145.0)
            val t2 = t - 0.011
            val ceramic2 = if (t2 >= 0.0) {
                (sin(2.0 * PI * 3480.0 * t2) * 0.08 + sin(2.0 * PI * 5220.0 * t2) * 0.05) * exp(-t2 * 175.0)
            } else 0.0
            out[i] = toShort(click + ceramic1 + ceramic2)
        }
        applyEdgeFade(out, fadeInSamples = 32, fadeOutSamples = 260)
        return out
    }

    /** Warm muted mahogany double-knock for illegal moves (zero ugly buzz). */
    private fun buildInvalid(): ShortArray {
        val durSec = 0.17
        val len = (SAMPLE_RATE * durSec).toInt()
        val out = ShortArray(len)
        val pink = PinkNoise(7100L)
        val lpWood1 = Biquad().apply { lowpass(440.0, 2.1) }
        val lpWood2 = Biquad().apply { lowpass(340.0, 2.0) }
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE
            val n = pink.next()
            val imp1 = if (t < 0.005) (1.0 - t / 0.005) else 0.0
            val tap1 = lpWood1.process(imp1 * 2.4 + n * exp(-t * 170.0) * 0.55) * exp(-t * 28.0) * 1.05
            val t2 = t - 0.058
            val imp2 = if (t2 in 0.0..0.005) (1.0 - t2 / 0.005) else 0.0
            val tap2 = if (t2 >= 0.0) {
                lpWood2.process(imp2 * 2.1 + n * exp(-t2 * 185.0) * 0.48) * exp(-t2 * 30.0) * 0.92
            } else 0.0
            out[i] = toShort(tap1 + tap2)
        }
        applyEdgeFade(out, fadeInSamples = 24, fadeOutSamples = 320)
        return out
    }

    /** Warm celesta / parlor chime harmonic voice (soft attack, silky decay). */
    private fun parlorBellVoice(nt: Double, freq: Double, decay: Double, amp: Double): Double {
        if (nt < 0.0) return 0.0
        val attack = 1.0 - exp(-nt * 180.0)
        val h1 = sin(2.0 * PI * freq * nt) * exp(-nt * decay)
        val h2 = sin(2.0 * PI * freq * 2.002 * nt) * exp(-nt * decay * 1.85) * 0.28
        val h3 = sin(2.0 * PI * freq * 3.0 * nt) * exp(-nt * decay * 3.2) * 0.09
        val hammer = sin(2.0 * PI * freq * 4.01 * nt) * exp(-nt * 48.0) * 0.045
        return (h1 + h2 + h3 + hammer) * attack * amp
    }

    /** Golden parlor bell triad for wins, trumps, and highlights. */
    private fun buildChime(): ShortArray {
        val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.50)
        val noteStep = 0.068
        val totalSec = notes.size * noteStep + 0.65
        val len = (SAMPLE_RATE * totalSec).toInt()
        val out = ShortArray(len)
        val lpWarm = Biquad().apply { lowpass(4800.0, 0.707) }
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE
            var acc = 0.0
            for (idx in notes.indices) {
                acc += parlorBellVoice(t - idx * noteStep, notes[idx], 4.6, 0.34)
            }
            out[i] = toShort(lpWarm.process(acc))
        }
        return out
    }

    /** Shimmering card-riffle sweep + ascending warm parlor chord for Spider K→A clears & milestones. */
    private fun buildRunClear(): ShortArray {
        val notes = doubleArrayOf(440.0, 554.37, 659.25, 880.0, 1108.73)
        val noteStep = 0.056
        val totalSec = notes.size * noteStep + 0.72
        val len = (SAMPLE_RATE * totalSec).toInt()
        val out = ShortArray(len)
        val pink = PinkNoise(8800L)
        val bpRiffle = Biquad()
        val lpWarm = Biquad().apply { lowpass(5200.0, 0.707) }
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE
            var acc = 0.0
            // Subtle rapid cardstock flutter underneath (6 micro snaps over ~180ms)
            if (t < 0.24) {
                val u = t / 0.24
                bpRiffle.bandpass(1600.0 + u * 2200.0, 1.3)
                val flutter = 0.55 + 0.45 * sin(2.0 * PI * 36.0 * t)
                acc += bpRiffle.process(pink.next()) * sin(u * PI) * flutter * 0.26
            }
            for (idx in notes.indices) {
                acc += parlorBellVoice(t - idx * noteStep, notes[idx], 4.2, 0.30)
            }
            out[i] = toShort(lpWarm.process(acc))
        }
        return out
    }

    /** Neutral warm two-note parlor bell interval for Push / No Qualify outcomes. */
    private fun buildPushChime(): ShortArray {
        val notes = doubleArrayOf(587.33, 659.25)
        val noteStep = 0.085
        val totalSec = notes.size * noteStep + 0.50
        val len = (SAMPLE_RATE * totalSec).toInt()
        val out = ShortArray(len)
        val lpWarm = Biquad().apply { lowpass(3600.0, 0.707) }
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE
            var acc = 0.0
            for (idx in notes.indices) {
                acc += parlorBellVoice(t - idx * noteStep, notes[idx], 5.0, 0.31)
            }
            out[i] = toShort(lpWarm.process(acc))
        }
        return out
    }

    /** Restrained damped parlor cadence for round loss / Game Over. */
    private fun buildLose(): ShortArray {
        val notes = doubleArrayOf(392.0, 349.23, 293.66, 261.63)
        val noteStep = 0.105
        val totalSec = notes.size * noteStep + 0.55
        val len = (SAMPLE_RATE * totalSec).toInt()
        val out = ShortArray(len)
        val lpWarm = Biquad().apply { lowpass(2600.0, 0.707) }
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE
            var acc = 0.0
            for (idx in notes.indices) {
                acc += parlorBellVoice(t - idx * noteStep, notes[idx], 5.4, 0.30)
            }
            out[i] = toShort(lpWarm.process(acc))
        }
        return out
    }
}
