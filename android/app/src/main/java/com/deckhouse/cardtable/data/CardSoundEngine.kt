package com.deckhouse.cardtable.data

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.SoundPool
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Random
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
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
 * Uses native 48 kHz synthesis written once to cacheDir as RIFF/WAVE PCM files and played
 * through Android's hardware-accelerated SoundPool (USAGE_MEDIA) so rapid deals & snaps
 * stay crisp, instant, and reliable across Android 6–16. Includes an AudioTrack.MODE_STREAM
 * fallback if SoundPool is still loading or unavailable.
 */
object CardSoundEngine {
    private const val SAMPLE_RATE = 48000
    private const val MAX_STREAMS = 12
    private const val MAX_FALLBACK_TRACKS = 4
    private const val SFX_CACHE_DIR = "sfx_v3"

    private val playExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "card-sound-play").apply { isDaemon = true }
    }
    private val releaseExecutor = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "card-sound-rel").apply { isDaemon = true }
    }
    private val initStarted = AtomicBoolean(false)

    @Volatile private var appContext: Context? = null
    @Volatile private var soundPool: SoundPool? = null
    private val soundIds = ConcurrentHashMap<String, Int>()
    private val idToKey = ConcurrentHashMap<Int, String>()
    private val loadedKeys = ConcurrentHashMap<String, Boolean>()
    private val activeFallbackTracks = ArrayDeque<AudioTrack>()

    @Volatile private var lastDiagnostic: String = "Not initialized"
    @Volatile private var loadedCount: Int = 0
    @Volatile private var totalCount: Int = 18

    private val snapCounter = AtomicInteger(0)
    private val flipCounter = AtomicInteger(0)
    private val dealCounter = AtomicInteger(0)

    @Volatile private var snapVariants: Array<ShortArray>? = null
    @Volatile private var dealVariants: Array<ShortArray>? = null
    @Volatile private var flipVariants: Array<ShortArray>? = null
    @Volatile private var undoPcm: ShortArray? = null
    @Volatile private var chipPcm: ShortArray? = null
    @Volatile private var invalidPcm: ShortArray? = null
    @Volatile private var chimePcm: ShortArray? = null
    @Volatile private var pushChimePcm: ShortArray? = null
    @Volatile private var runClearPcm: ShortArray? = null
    @Volatile private var losePcm: ShortArray? = null

    private val mediaAttrs: AudioAttributes by lazy {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
    }

    private val streamFormat: AudioFormat by lazy {
        AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
    }

    /**
     * Call once from MainActivity.onCreate(applicationContext).
     * Safe to call multiple times — only initializes SoundPool & WAV cache once.
     */
    fun init(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        if (!initStarted.compareAndSet(false, true)) return

        playExecutor.execute {
            runCatching {
                val pool = SoundPool.Builder()
                    .setMaxStreams(MAX_STREAMS)
                    .setAudioAttributes(mediaAttrs)
                    .build()
                pool.setOnLoadCompleteListener { _, sampleId, status ->
                    val key = synchronized(idToKey) { idToKey[sampleId] }
                    if (status == 0 && key != null) {
                        val wasLoaded = loadedKeys.put(key, true) == true
                        if (!wasLoaded) loadedCount += 1
                        lastDiagnostic = "SoundPool ready ($loadedCount/$totalCount)"
                    } else if (status != 0) {
                        lastDiagnostic = "SoundPool load err=$status (${key ?: sampleId})"
                    }
                }
                soundPool = pool

                val dir = File(ctx.cacheDir, SFX_CACHE_DIR).apply { mkdirs() }
                val assets = listOf<Pair<String, () -> ShortArray>>(
                    "snap_0" to { getSnap(0) },
                    "snap_1" to { getSnap(1) },
                    "snap_2" to { getSnap(2) },
                    "snap_3" to { getSnap(3) },
                    "deal_0" to { getDealBase(0) },
                    "deal_1" to { getDealBase(1) },
                    "deal_2" to { getDealBase(2) },
                    "deal_3" to { getDealBase(3) },
                    "flip_0" to { getFlip(0) },
                    "flip_1" to { getFlip(1) },
                    "flip_2" to { getFlip(2) },
                    "undo" to { getUndo() },
                    "chip" to { getChip() },
                    "invalid" to { getInvalid() },
                    "chime" to { getChime() },
                    "run_clear" to { getRunClear() },
                    "push_chime" to { getPushChime() },
                    "lose" to { getLose() }
                )
                totalCount = assets.size
                for ((key, provider) in assets) {
                    val file = File(dir, "$key.wav")
                    val pcm = provider()
                    if (!file.exists() || file.length() != (44L + pcm.size * 2L)) {
                        writeWavFile(file, pcm)
                    }
                    synchronized(idToKey) {
                        val sid = pool.load(file.absolutePath, 1)
                        if (sid > 0) {
                            soundIds[key] = sid
                            idToKey[sid] = key
                        }
                    }
                }
            }.onFailure { err ->
                lastDiagnostic = "SoundPool init failed: ${err.javaClass.simpleName}"
            }
        }
    }

    fun getMediaVolumePercent(context: Context): Int {
        return runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            ((cur * 100f) / max).toInt().coerceIn(0, 100)
        }.getOrDefault(-1)
    }

    fun getStatusSummary(context: Context): String {
        val vol = getMediaVolumePercent(context)
        val volLabel = when {
            vol == 0 -> "Media vol 0% (Muted!)"
            vol > 0 -> "Media vol $vol%"
            else -> "Media vol unknown"
        }
        return "$volLabel · $lastDiagnostic"
    }

    /** Plays a clear test sequence (card snap + parlor bell chime) regardless of mute toggle. */
    fun playTestSound() {
        playSoundKey("snap_0", rate = 1.0f) { getSnap(0) }
        runCatching {
            releaseExecutor.schedule({
                playSoundKey("chime", rate = 1.0f) { getChime() }
            }, 130L, TimeUnit.MILLISECONDS)
        }
    }

    private fun getSnap(idx: Int): ShortArray {
        val pool = snapVariants ?: Array(4) { buildSnap(it) }.also { snapVariants = it }
        return pool[idx and 3]
    }

    private fun getDealBase(variant: Int): ShortArray {
        val pool = dealVariants ?: Array(4) { buildDeal(0, it) }.also { dealVariants = it }
        return pool[variant and 3]
    }

    private fun getFlip(idx: Int): ShortArray {
        val pool = flipVariants ?: Array(3) { buildFlip(it) }.also { flipVariants = it }
        return pool[idx.coerceIn(0, 2)]
    }

    private fun getUndo(): ShortArray = undoPcm ?: buildUndo().also { undoPcm = it }
    private fun getChip(): ShortArray = chipPcm ?: buildChip().also { chipPcm = it }
    private fun getInvalid(): ShortArray = invalidPcm ?: buildInvalid().also { invalidPcm = it }
    private fun getChime(): ShortArray = chimePcm ?: buildChime().also { chimePcm = it }
    private fun getRunClear(): ShortArray = runClearPcm ?: buildRunClear().also { runClearPcm = it }
    private fun getPushChime(): ShortArray = pushChimePcm ?: buildPushChime().also { pushChimePcm = it }
    private fun getLose(): ShortArray = losePcm ?: buildLose().also { losePcm = it }

    fun playCardSnap(enabled: Boolean) {
        if (!enabled) return
        val idx = snapCounter.getAndIncrement() and 3
        playSoundKey("snap_$idx", rate = 1.0f) { getSnap(idx) }
    }

    fun playCardDeal(enabled: Boolean, index: Int = 0) {
        if (!enabled) return
        val clamped = index.coerceIn(0, 12)
        val delayMs = clamped * 36L
        val variant = (dealCounter.getAndIncrement() + clamped) and 3
        val rate = (1.0f + clamped.coerceAtMost(8) * 0.02f).coerceIn(0.8f, 1.35f)
        val play = {
            playSoundKey("deal_$variant", rate = rate) { getDealBase(variant) }
        }
        if (delayMs <= 0L) play() else runCatching {
            releaseExecutor.schedule(play, delayMs, TimeUnit.MILLISECONDS)
        }
    }

    fun playCardFlip(enabled: Boolean, delayMs: Long = 0L) {
        if (!enabled) return
        val idx = flipCounter.getAndIncrement() % 3
        val play = {
            playSoundKey("flip_$idx", rate = 1.0f) { getFlip(idx) }
        }
        if (delayMs <= 0L) play() else runCatching {
            releaseExecutor.schedule(play, delayMs, TimeUnit.MILLISECONDS)
        }
    }

    fun playCardUndo(enabled: Boolean) {
        if (!enabled) return
        playSoundKey("undo", rate = 1.0f) { getUndo() }
    }

    fun playChipClick(enabled: Boolean) {
        if (!enabled) return
        playSoundKey("chip", rate = 1.0f) { getChip() }
    }

    fun playInvalidBuzz(enabled: Boolean) {
        if (!enabled) return
        playSoundKey("invalid", rate = 1.0f) { getInvalid() }
    }

    fun playTrumpChime(enabled: Boolean) {
        if (!enabled) return
        playSoundKey("chime", rate = 1.0f) { getChime() }
    }

    fun playRunClear(enabled: Boolean) {
        if (!enabled) return
        playSoundKey("run_clear", rate = 1.0f) { getRunClear() }
    }

    fun playPushChime(enabled: Boolean) {
        if (!enabled) return
        playSoundKey("push_chime", rate = 1.0f) { getPushChime() }
    }

    fun playMatchOutcome(enabled: Boolean, won: Boolean) {
        if (!enabled) return
        if (won) playTrumpChime(true)
        else playSoundKey("lose", rate = 1.0f) { getLose() }
    }

    private fun playSoundKey(key: String, rate: Float, pcmProvider: () -> ShortArray) {
        val pool = soundPool
        val sid = soundIds[key]
        if (pool != null && sid != null && loadedKeys[key] == true) {
            val streamId = runCatching {
                pool.play(sid, 1.0f, 1.0f, 1, 0, rate.coerceIn(0.5f, 2.0f))
            }.getOrDefault(0)
            if (streamId != 0) {
                lastDiagnostic = "OK · SoundPool ($key)"
                return
            }
        }
        // Fallback: stream via AudioTrack.MODE_STREAM (avoids Android 15/16 MODE_STATIC silence)
        playViaStreamTrack(key, pcmProvider)
    }

    private fun playViaStreamTrack(key: String, pcmProvider: () -> ShortArray) {
        runCatching {
            playExecutor.execute {
                val pcm = runCatching { pcmProvider() }.getOrNull() ?: return@execute
                if (pcm.isEmpty()) return@execute
                // Append ~45ms trailing silence so AudioFlinger flushes the entire tail before stop()
                val tailSamples = SAMPLE_RATE / 22
                val payload = pcm.copyOf(pcm.size + tailSamples)
                val minBytes = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(4096)
                val bufBytes = maxOf(minBytes * 2, 16384)
                val track = runCatching {
                    val t = AudioTrack.Builder()
                        .setAudioAttributes(mediaAttrs)
                        .setAudioFormat(streamFormat)
                        .setBufferSizeInBytes(bufBytes)
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build()
                    if (t.state == AudioTrack.STATE_INITIALIZED) t else {
                        t.release()
                        null
                    }
                }.getOrNull()
                if (track == null) {
                    lastDiagnostic = "AudioTrack init failed ($key)"
                    return@execute
                }
                runCatching {
                    synchronized(activeFallbackTracks) {
                        while (activeFallbackTracks.size >= MAX_FALLBACK_TRACKS) {
                            val oldest = activeFallbackTracks.removeFirst()
                            runCatching {
                                if (oldest.playState == AudioTrack.PLAYSTATE_PLAYING) oldest.stop()
                                oldest.release()
                            }
                        }
                        activeFallbackTracks.addLast(track)
                    }
                    track.setVolume(1.0f)
                    track.play()
                    val written = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        track.write(payload, 0, payload.size, AudioTrack.WRITE_BLOCKING)
                    } else {
                        track.write(payload, 0, payload.size)
                    }
                    if (written <= 0) {
                        lastDiagnostic = "AudioTrack write err=$written ($key)"
                        synchronized(activeFallbackTracks) { activeFallbackTracks.remove(track) }
                        track.release()
                        return@execute
                    }
                    lastDiagnostic = "OK · AudioTrack ($key)"
                    val durationMs = ((payload.size * 1000L) / SAMPLE_RATE) + 180L
                    releaseExecutor.schedule({
                        val removed = synchronized(activeFallbackTracks) {
                            activeFallbackTracks.remove(track)
                        }
                        if (removed) {
                            runCatching {
                                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
                                track.release()
                            }
                        }
                    }, durationMs, TimeUnit.MILLISECONDS)
                }.onFailure { err ->
                    lastDiagnostic = "AudioTrack err: ${err.javaClass.simpleName}"
                    synchronized(activeFallbackTracks) { activeFallbackTracks.remove(track) }
                    runCatching { track.release() }
                }
            }
        }
    }

    private fun writeWavFile(file: File, pcm: ShortArray) {
        val dataBytes = pcm.size * 2
        val byteBuf = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        byteBuf.put('R'.code.toByte()).put('I'.code.toByte()).put('F'.code.toByte()).put('F'.code.toByte())
        byteBuf.putInt(36 + dataBytes)
        byteBuf.put('W'.code.toByte()).put('A'.code.toByte()).put('V'.code.toByte()).put('E'.code.toByte())
        byteBuf.put('f'.code.toByte()).put('m'.code.toByte()).put('t'.code.toByte()).put(' '.code.toByte())
        byteBuf.putInt(16) // PCM chunk size
        byteBuf.putShort(1) // PCM format
        byteBuf.putShort(1) // Mono
        byteBuf.putInt(SAMPLE_RATE)
        byteBuf.putInt(SAMPLE_RATE * 2) // Byte rate
        byteBuf.putShort(2) // Block align
        byteBuf.putShort(16) // Bits per sample
        byteBuf.put('d'.code.toByte()).put('a'.code.toByte()).put('t'.code.toByte()).put('a'.code.toByte())
        byteBuf.putInt(dataBytes)
        for (sample in pcm) {
            byteBuf.putShort(sample)
        }
        FileOutputStream(file).use { out ->
            out.write(byteBuf.array())
            out.flush()
        }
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
