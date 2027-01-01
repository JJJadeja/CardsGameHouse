package com.deckhouse.cardtable.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.deckhouse.cardtable.data.CardSoundEngine
import com.deckhouse.cardtable.ui.theme.DeckColors
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

enum class JuiceTier(
    val shakeDp: Float,
    val durationMs: Int,
    val soundPoints: Int,
    val isHeavy: Boolean,
    val isFinale: Boolean
) {
    LIGHT(shakeDp = 0f, durationMs = 880, soundPoints = 10, isHeavy = false, isFinale = false),
    MEDIUM(shakeDp = 3.2f, durationMs = 980, soundPoints = 30, isHeavy = false, isFinale = false),
    HEAVY(shakeDp = 6.4f, durationMs = 1120, soundPoints = 80, isHeavy = true, isFinale = false),
    SLAM(shakeDp = 8.6f, durationMs = 1280, soundPoints = 100, isHeavy = true, isFinale = true)
}

@Stable
data class JuiceEvent(
    val epoch: Int,
    val ribbon: String,
    val badge: String?,
    val actor: String,
    val points: Int,
    val accent: Color,
    val isPlayer: Boolean,
    val tier: JuiceTier,
    val fromKey: String?,
    val toKey: String?,
    val soundEnabled: Boolean,
    val playSound: Boolean,
    val showScorePill: Boolean,
    val pillTextOverride: String?
)

/**
 * Shared reusable game-feel controller for any Club Regale table panel:
 * - Tiered damped table shake (LIGHT none -> MEDIUM bump -> HEAVY kick -> SLAM table shake)
 * - Synced 3-stage procedural audio (hit chime/chord -> airy whoosh -> lock-in ding)
 * - Reuses ComboBurstOverlay with zero duplicate popup cards
 */
@Stable
class TableJuiceController {
    var rootWindowOffset by mutableStateOf(Offset.Zero)
    val anchors = mutableStateMapOf<String, Offset>()
    var activeEvent by mutableStateOf<JuiceEvent?>(null)
        private set
    private var epochCounter by mutableIntStateOf(0)
    var finishedEpoch by mutableIntStateOf(0)
        private set
    val progress = Animatable(1f)

    val isActive: Boolean
        get() {
            val ev = activeEvent ?: return false
            return ev.epoch > finishedEpoch && progress.value < 1f
        }

    val currentProgress: Float
        get() = progress.value

    val dimStrength: Float
        get() {
            val ev = activeEvent ?: return 0f
            if (ev.tier == JuiceTier.LIGHT) return 0f
            val p = progress.value
            return when {
                p >= 1f -> 0f
                p < 0.10f -> (p / 0.10f).coerceIn(0f, 1f)
                p > 0.78f -> ((1f - p) / 0.22f).coerceIn(0f, 1f)
                else -> 1f
            }
        }

    fun shakeXdp(): Float {
        val ev = activeEvent ?: return 0f
        val p = progress.value
        if (ev.tier.shakeDp <= 0f || p >= 1f) return 0f
        val primary = if (p < 0.44f) exp(-(p / 0.44f) * 4.8f) * ev.tier.shakeDp * sin(p * 48f) else 0f
        val impact = if (ev.tier.isHeavy && p in 0.72f..0.90f) {
            exp(-((p - 0.72f) / 0.18f) * 5.2f) * 2.2f * sin((p - 0.72f) * 52f)
        } else 0f
        return primary + impact
    }

    fun shakeYdp(): Float {
        val ev = activeEvent ?: return 0f
        val p = progress.value
        if (ev.tier.shakeDp <= 0f || p >= 1f) return 0f
        val primary = if (p < 0.44f) exp(-(p / 0.44f) * 4.8f) * ev.tier.shakeDp * 0.62f * cos(p * 40f) else 0f
        val impact = if (ev.tier.isHeavy && p in 0.72f..0.90f) {
            exp(-((p - 0.72f) / 0.18f) * 5.2f) * 1.5f * cos((p - 0.72f) * 44f)
        } else 0f
        return primary + impact
    }

    fun shakeRotDeg(): Float {
        val ev = activeEvent ?: return 0f
        val p = progress.value
        if (!ev.tier.isHeavy || p >= 0.44f) return 0f
        return exp(-(p / 0.44f) * 4.8f) * (ev.tier.shakeDp / 8.6f) * 0.85f * sin(p * 36f)
    }

    fun trigger(
        ribbon: String,
        badge: String? = null,
        actor: String = "YOU",
        points: Int = 1,
        accent: Color = DeckColors.GoldAccent,
        isPlayer: Boolean = true,
        tier: JuiceTier = JuiceTier.MEDIUM,
        fromKey: String? = "arena",
        toKey: String? = null,
        soundEnabled: Boolean = true,
        playSound: Boolean = true,
        showScorePill: Boolean = true,
        pillTextOverride: String? = null
    ) {
        epochCounter += 1
        activeEvent = JuiceEvent(
            epoch = epochCounter,
            ribbon = ribbon,
            badge = badge,
            actor = actor,
            points = points.coerceAtLeast(1),
            accent = accent,
            isPlayer = isPlayer,
            tier = tier,
            fromKey = fromKey,
            toKey = toKey,
            soundEnabled = soundEnabled,
            playSound = playSound,
            showScorePill = showScorePill,
            pillTextOverride = pillTextOverride
        )
    }

    fun markFinished(epoch: Int) {
        if (epoch > finishedEpoch) {
            finishedEpoch = epoch
        }
        if (activeEvent?.epoch == epoch) {
            activeEvent = null
        }
    }

    fun clear() {
        if (epochCounter > finishedEpoch) {
            finishedEpoch = epochCounter
        }
        activeEvent = null
    }
}

@Composable
fun rememberTableJuiceController(): TableJuiceController = remember { TableJuiceController() }

fun Modifier.tableJuiceRoot(controller: TableJuiceController): Modifier =
    this.onGloballyPositioned { coords ->
        if (coords.isAttached) {
            controller.rootWindowOffset = coords.positionInWindow()
        }
    }

fun Modifier.tableJuiceAnchor(controller: TableJuiceController, key: String): Modifier =
    this.onGloballyPositioned { coords ->
        if (coords.isAttached) {
            controller.anchors[key] = coords.boundsInWindow().center
        }
    }

fun Modifier.tableJuiceShake(controller: TableJuiceController): Modifier =
    this.graphicsLayer {
        translationX = controller.shakeXdp() * density
        translationY = controller.shakeYdp() * density
        rotationZ = controller.shakeRotDeg()
    }

/**
 * Drives the juice animation timeline, 3-stage procedural audio, and renders the non-blocking burst overlay.
 * Place inside a Box(Modifier.fillMaxSize().tableJuiceRoot(juice)) wrapping the table layout.
 */
@Composable
fun TableJuiceOverlay(
    controller: TableJuiceController,
    safeTopDp: Dp = 110.dp,
    belowOffsetDp: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    val ev = controller.activeEvent ?: return
    if (ev.epoch <= controller.finishedEpoch) return
    val density = LocalDensity.current
    val cfg = LocalConfiguration.current

    LaunchedEffect(ev.epoch) {
        if (ev.epoch <= controller.finishedEpoch) return@LaunchedEffect
        controller.progress.snapTo(0f)
        controller.progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = ev.tier.durationMs, easing = LinearEasing)
        )
        controller.markFinished(ev.epoch)
    }

    val p = controller.progress.value
    val whooshCue = ev.playSound && ev.showScorePill && p >= 0.39f
    val impactCue = ev.playSound && ev.showScorePill && p >= 0.72f

    LaunchedEffect(ev.epoch) {
        if (!ev.playSound || ev.epoch <= controller.finishedEpoch) return@LaunchedEffect
        CardSoundEngine.playComboBeatHit(
            enabled = ev.soundEnabled,
            points = ev.tier.soundPoints,
            stepIndex = if (ev.tier == JuiceTier.HEAVY) 1 else 0,
            isFinale = ev.tier.isFinale
        )
    }
    LaunchedEffect(ev.epoch, whooshCue) {
        if (!whooshCue || ev.epoch <= controller.finishedEpoch) return@LaunchedEffect
        CardSoundEngine.playComboWhoosh(ev.soundEnabled, if (ev.tier.isHeavy) 1 else 0)
    }
    LaunchedEffect(ev.epoch, impactCue) {
        if (!impactCue || ev.epoch <= controller.finishedEpoch) return@LaunchedEffect
        CardSoundEngine.playComboImpact(ev.soundEnabled, ev.tier.isHeavy, if (ev.tier.isFinale) 2 else 0)
    }

    if (p >= 1f || ev.epoch <= controller.finishedEpoch) return

    val fallbackCenter = Offset(
        x = with(density) { (cfg.screenWidthDp * 0.5f).dp.toPx() },
        y = with(density) { (cfg.screenHeightDp * 0.45f).dp.toPx() }
    )
    val fromWin = ev.fromKey?.let { controller.anchors[it] } ?: controller.anchors["arena"]
    val centerLocal = if (fromWin != null) fromWin - controller.rootWindowOffset else fallbackCenter
    val toWin = ev.toKey?.let { controller.anchors[it] }
    val targetLocal = if (toWin != null) {
        toWin - controller.rootWindowOffset
    } else if (ev.isPlayer) {
        Offset(centerLocal.x, with(density) { (cfg.screenHeightDp * 0.80f).dp.toPx() })
    } else {
        Offset(centerLocal.x, with(density) { 108.dp.toPx() })
    }

    ComboBurstOverlay(
        progress = p,
        ribbonTitle = ev.ribbon,
        starBadgeText = ev.badge,
        actorLabel = ev.actor,
        pointsEarned = ev.points,
        accentColor = ev.accent,
        isPlayerScore = ev.isPlayer,
        centerOffset = centerLocal,
        targetOffset = targetLocal,
        safeTopY = with(density) { safeTopDp.toPx() },
        isMultiplierFinale = ev.tier.isFinale && !ev.badge.isNullOrBlank(),
        stepBadge = null,
        showScorePill = ev.showScorePill,
        pillTextOverride = ev.pillTextOverride,
        belowOffsetDp = belowOffsetDp,
        modifier = modifier.zIndex(42f)
    )
}
