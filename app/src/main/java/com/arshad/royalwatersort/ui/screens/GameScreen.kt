package com.arshad.royalwatersort.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshad.royalwatersort.ads.AdManager
import com.arshad.royalwatersort.ads.AnchoredBannerAd
import com.arshad.royalwatersort.data.PlayerProgress
import com.arshad.royalwatersort.game.BOTTLE_CAPACITY
import com.arshad.royalwatersort.game.GameUiState
import com.arshad.royalwatersort.game.GameViewModel
import com.arshad.royalwatersort.game.LevelType
import com.arshad.royalwatersort.game.UiToast
import com.arshad.royalwatersort.game.WaterPalette
import com.arshad.royalwatersort.ui.components.BOTTLE_ASPECT
import com.arshad.royalwatersort.ui.components.BottleGeometry
import com.arshad.royalwatersort.ui.components.BottleView
import com.arshad.royalwatersort.ui.components.CircleIconButton
import com.arshad.royalwatersort.ui.components.CoinChip
import com.arshad.royalwatersort.ui.components.ConfettiOverlay
import com.arshad.royalwatersort.ui.components.CrownIcon
import com.arshad.royalwatersort.ui.components.GoldTitle
import com.arshad.royalwatersort.ui.components.RoyalBackground
import com.arshad.royalwatersort.ui.components.RoyalButton
import com.arshad.royalwatersort.ui.components.RoyalDialog
import com.arshad.royalwatersort.ui.components.RoyalIcons
import com.arshad.royalwatersort.ui.components.StarsReveal
import com.arshad.royalwatersort.ui.components.ToolButton
import com.arshad.royalwatersort.ui.components.drawCoin
import com.arshad.royalwatersort.ui.components.findActivity
import com.arshad.royalwatersort.ui.theme.Royal
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun GameScreen(
    vm: GameViewModel,
    progress: PlayerProgress,
    onHome: () -> Unit,
    onSettings: () -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val activity = LocalContext.current.findActivity()

    BackHandler { onHome() }

    /** Rewarded ad helper: reward only when earned; if no ad, show a message and keep playing. */
    fun watchRewarded(onReward: () -> Unit) {
        val act = activity
        if (act == null) {
            vm.toast("Ad not available right now.")
            return
        }
        AdManager.showRewardedWhenReady(
            act,
            onRewarded = onReward,
            onUnavailable = { vm.toast("Ad not ready yet. Please try again in a moment.") },
            onLoading = { vm.toast("Loading ad...") },
        )
    }

    /** Interstitial every 3 completed levels, shown only after the Level Complete screen. */
    fun afterWin(action: () -> Unit) {
        val act = activity
        if (state.interstitialDue && act != null) {
            vm.consumeInterstitial()
            AdManager.showInterstitial(act) { action() }
        } else {
            action()
        }
    }

    RoyalBackground {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Column(Modifier.fillMaxSize()) {
                    GameTopBar(state, progress.coins, onHome, onSettings)

                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        if (state.loading) LoadingBoard() else Board(state, vm)
                        ToastHost(state.toast, vm::clearToast, Modifier.align(Alignment.TopCenter))
                    }

                    GameToolbar(
                        state = state,
                        onRestart = { vm.restart() },
                        onUndo = {
                            when {
                                state.busy -> Unit
                                !state.canUndo -> vm.toast("Nothing to undo yet.")
                                state.freeUndoLeft > 0 -> vm.undo(paidWithAd = false)
                                else -> watchRewarded { vm.undo(paidWithAd = true) }
                            }
                        },
                        onHint = {
                            when {
                                state.busy -> Unit
                                state.freeHintLeft > 0 -> vm.requestHint(paidWithAd = false)
                                else -> watchRewarded { vm.requestHint(paidWithAd = true) }
                            }
                        },
                        onAddBottle = {
                            when {
                                state.busy -> Unit
                                state.extraBottleUsed -> vm.toast("Max 1 extra bottle per level.")
                                else -> watchRewarded { vm.addExtraBottle() }
                            }
                        },
                    )
                }

                if (state.isWon) {
                    LevelCompleteOverlay(
                        state = state,
                        onNext = { afterWin { vm.nextLevel() } },
                        onReplay = { afterWin { vm.replay() } },
                        onHome = { afterWin { onHome() } },
                    )
                }
            }
            // Banner sits below the game area: it never covers bottles.
            AnchoredBannerAd()
        }
    }

    // ---- Popups ----
    state.lockedPopupId?.let { lockedId ->
        LockedBottleDialog(
            onWatch = {
                vm.dismissLockedPopup()
                // 1 rewarded ad = unlock ONLY the tapped bottle (by id)
                watchRewarded { vm.unlockBottle(lockedId) }
            },
            onDismiss = { vm.dismissLockedPopup() },
        )
    }

    // Never show "No Moves" in a win state.
    if (state.noMoves && !state.isWon && state.lockedPopupId == null) {
        NoMovesDialog(
            state = state,
            onUndo = {
                vm.dismissNoMoves()
                if (state.freeUndoLeft > 0) vm.undo(paidWithAd = false) else watchRewarded { vm.undo(paidWithAd = true) }
            },
            onUnlock = {
                state.bottles.firstOrNull { it.isLocked }?.let { vm.openLockedPopup(it.id) }
            },
            onAddBottle = {
                vm.dismissNoMoves()
                watchRewarded { vm.addExtraBottle() }
            },
            onRestart = {
                vm.dismissNoMoves()
                vm.restart()
            },
            onDismiss = { vm.dismissNoMoves() },
        )
    }

    if (state.showTutorial) {
        HowToPlayDialog(onDismiss = { vm.dismissTutorial() })
    }
}

// ====================================================================== top bar & banner

@Composable
private fun GameTopBar(state: GameUiState, coins: Int, onHome: () -> Unit, onSettings: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        CircleIconButton(Icons.Filled.Home, onHome, Modifier.align(Alignment.CenterStart), contentDescription = "Home")
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            GoldTitle("LEVEL ${state.level}", 26.sp)
            if (state.type != LevelType.NORMAL) TypeChip(state.type)
            else Text("Moves ${state.moves}", color = Royal.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically) {
            CoinChip(coins)
            Spacer(Modifier.width(8.dp))
            CircleIconButton(Icons.Filled.Settings, onSettings, size = 40.dp, contentDescription = "Settings")
        }
    }
}

/** "2 Empty Bottles Locked" - shown only when locked count > 0. */
@Composable
private fun LockedBanner(count: Int) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 4.dp)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(Royal.Card, Royal.CardLight, Royal.Card)))
            .border(1.5.dp, Royal.Gold.copy(alpha = 0.7f), shape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Filled.Lock, contentDescription = null, tint = Royal.Gold, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Column {
            Text(
                if (count == 1) "1 Empty Bottle Locked" else "$count Empty Bottles Locked",
                color = Royal.Ivory, fontWeight = FontWeight.Black, fontSize = 15.sp,
            )
            Text("Tap a locked bottle • 1 ad unlocks that bottle", color = Royal.Muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun GameToolbar(
    state: GameUiState,
    onRestart: () -> Unit,
    onUndo: () -> Unit,
    onHint: () -> Unit,
    onAddBottle: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        ToolButton(Icons.Filled.Refresh, "Restart", onRestart)
        ToolButton(
            RoyalIcons.Undo, "Undo", onUndo,
            badge = if (state.freeUndoLeft > 0) "${state.freeUndoLeft} FREE" else "AD",
            badgeColor = if (state.freeUndoLeft > 0) Royal.Emerald else Royal.Ruby,
            dimmed = !state.canUndo,
        )
        ToolButton(
            RoyalIcons.Hint, "Hint", onHint,
            badge = if (state.freeHintLeft > 0) "${state.freeHintLeft} FREE" else "AD",
            badgeColor = if (state.freeHintLeft > 0) Royal.Emerald else Royal.Ruby,
        )
        ToolButton(
            RoyalIcons.Bottle, "+Bottle", onAddBottle,
            badge = if (state.extraBottleUsed) "MAX" else "AD",
            badgeColor = if (state.extraBottleUsed) Royal.Violet else Royal.Ruby,
            dimmed = state.extraBottleUsed,
        )
    }
}

@Composable
private fun LoadingBoard() {
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(color = Royal.Gold, strokeWidth = 4.dp)
        Spacer(Modifier.height(12.dp))
        Text("Preparing royal potions…", color = Royal.Muted, fontSize = 14.sp)
    }
}

@Composable
private fun ToastHost(toast: UiToast?, onClear: (Long) -> Unit, modifier: Modifier = Modifier) {
    LaunchedEffect(toast?.id) {
        if (toast != null) {
            delay(2400)
            onClear(toast.id)
        }
    }
    Box(modifier.padding(top = 8.dp)) {
        if (toast != null) {
            key(toast.id) {
                val a = remember { Animatable(0f) }
                LaunchedEffect(Unit) { a.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 500f)) }
                Text(
                    toast.text,
                    color = Royal.Ivory,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .graphicsLayer {
                            alpha = a.value
                            translationY = (1f - a.value) * -40f
                        }
                        .padding(horizontal = 24.dp)
                        .shadow(10.dp, RoundedCornerShape(50))
                        .clip(RoundedCornerShape(50))
                        .background(Royal.Deep.copy(alpha = 0.95f))
                        .border(1.5.dp, Royal.Gold, RoundedCornerShape(50))
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                )
            }
        }
    }
}

// ====================================================================== board

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

@Composable
private fun Board(state: GameUiState, vm: GameViewModel) {
    val density = LocalDensity.current
    val pour = state.pour

    // Pour animation: move+tilt (move 0->1), water flow (fill 0->1), return (move 1->0)
    val move = remember { Animatable(0f) }
    val fill = remember { Animatable(0f) }
    LaunchedEffect(pour?.token) {
        if (pour == null) {
            move.snapTo(0f)
            fill.snapTo(0f)
            return@LaunchedEffect
        }
        fill.snapTo(0f)
        move.snapTo(0f)
        move.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
        fill.animateTo(1f, tween(240 + 120 * pour.amount, easing = LinearEasing))
        vm.onPourFilled(pour.token)
        move.animateTo(0f, tween(240, easing = FastOutSlowInEasing))
        vm.onPourFinished(pour.token)
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp)
    ) {
        val bottles = state.bottles
        val count = bottles.size.coerceAtLeast(1)
        val rows = when {
            count <= 5 -> 1
            count <= 10 -> 2
            else -> 3
        }
        val perRow = (count + rows - 1) / rows
        val wPx = constraints.maxWidth.toFloat()
        val hPx = constraints.maxHeight.toFloat()
        val topPad = with(density) { 30.dp.toPx() } // room for crowns / hint arrow on the first row
        val cellW = wPx / perRow
        val cellH = ((hPx - topPad) / rows).coerceAtLeast(1f)
        val maxBottleW = with(density) { 64.dp.toPx() }
        val bw = minOf(cellW * 0.66f, cellH / (BOTTLE_ASPECT + 1.05f), maxBottleW).coerceAtLeast(1f)
        val bh = bw * BOTTLE_ASPECT
        val geo = BottleGeometry(bw, bh)
        val bwDp = with(density) { bw.toDp() }
        val bhDp = with(density) { bh.toDp() }
        val cellWDp = with(density) { cellW.toDp() }
        val cellHDp = with(density) { cellH.toDp() }

        val centers = List(bottles.size) { i ->
            val row = i / perRow
            val col = i % perRow
            val inRow = minOf(perRow, bottles.size - row * perRow)
            val offsetX = (perRow - inRow) * cellW / 2f
            Offset(offsetX + (col + 0.5f) * cellW, topPad + row * cellH + cellH * 0.56f)
        }
        val targetIndex = if (pour != null) bottles.indexOfFirst { it.id == pour.toId } else -1

        // 1) Tap areas: one big cell per bottle (easy to hit, independent of animations)
        bottles.forEachIndexed { i, b ->
            val c = centers[i]
            key("tap-${b.id}") {
                Box(
                    Modifier
                        .offset { IntOffset((c.x - cellW / 2f).roundToInt(), (c.y - cellH / 2f).roundToInt()) }
                        .size(cellWDp, cellHDp)
                        .pointerInput(b.id) { detectTapGestures(onTap = { vm.onBottleTap(b.id) }) }
                )
            }
        }

        // 2) Bottles
        bottles.forEachIndexed { i, b ->
            key(b.id) {
                val isSource = pour?.fromId == b.id
                val isTarget = pour?.toId == b.id
                val lift by animateFloatAsState(
                    targetValue = if (state.selectedId == b.id || isSource) 1f else 0f,
                    animationSpec = spring(dampingRatio = 0.5f, stiffness = 520f),
                    label = "lift",
                )

                // Shake when tapping something that can't be picked / poured into
                val shakeX = remember { Animatable(0f) }
                val shakeToken = state.shake?.takeIf { it.bottleId == b.id }?.token
                LaunchedEffect(shakeToken) {
                    if (shakeToken != null) {
                        shakeX.snapTo(0f)
                        shakeX.animateTo(0f, keyframes {
                            durationMillis = 320
                            (-12f) at 40
                            12f at 100
                            (-8f) at 160
                            8f at 220
                            (-3f) at 280
                        })
                    }
                }

                val home = centers[i]
                var cx = home.x
                var cy = home.y - lift * bw * 0.42f
                var rot = 0f
                if (isSource && pour != null && targetIndex >= 0) {
                    val tc = centers[targetIndex]
                    val dir = when {
                        abs(tc.x - home.x) < 1f -> if (tc.x < wPx / 2f) -1f else 1f
                        tc.x > home.x -> 1f
                        else -> -1f
                    }
                    val before = b.layers.size + pour.amount
                    val angle = (52f + (BOTTLE_CAPACITY - before) * 9f + pour.amount * 3f).coerceIn(50f, 86f)
                    val rad = Math.toRadians(angle.toDouble())
                    val mouthX = tc.x
                    val mouthY = tc.y - bh / 2f - bw * 0.35f
                    val px = mouthX - dir * (bh / 2f) * sin(rad).toFloat()
                    val py = mouthY + (bh / 2f) * cos(rad).toFloat()
                    val m = move.value
                    cx = lerp(cx, px, m)
                    cy = lerp(cy, py, m)
                    rot = dir * angle * m
                }

                val displayLayers: List<Int>
                val extraColor: Int?
                val extraAmount: Float
                when {
                    pour != null && isSource -> {
                        displayLayers = b.layers
                        extraColor = pour.color
                        extraAmount = (1f - fill.value) * pour.amount
                    }
                    pour != null && isTarget -> {
                        displayLayers = b.layers.dropLast(pour.amount)
                        extraColor = pour.color
                        extraAmount = fill.value * pour.amount
                    }
                    else -> {
                        displayLayers = b.layers
                        extraColor = null
                        extraAmount = 0f
                    }
                }
                val crownReady = b.isComplete && !(isTarget && pour?.filled == false)
                val hintedId = state.hint?.let { (f, t) -> if (state.selectedId == f) t else f }

                BottleView(
                    layers = displayLayers,
                    extraColor = extraColor,
                    extraAmount = extraAmount,
                    isComplete = crownReady,
                    showCrown = crownReady,
                    isLocked = b.isLocked,
                    isSelected = state.selectedId == b.id,
                    isHinted = hintedId == b.id && pour == null,
                    isExtra = b.isExtra,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (cx - bw / 2f + shakeX.value * density.density).roundToInt(),
                                (cy - bh / 2f).roundToInt(),
                            )
                        }
                        .size(bwDp, bhDp)
                        .zIndex(if (isSource) 5f else 1f)
                        .graphicsLayer { rotationZ = rot },
                )
            }
        }

        // 3) Water stream from the tilted bottle into the target
        if (pour != null && targetIndex >= 0 && fill.value > 0f && fill.value < 1f) {
            val tc = centers[targetIndex]
            val target = bottles[targetIndex]
            val baseLevels = (target.layers.size - pour.amount).toFloat()
            val f = fill.value
            val surface = (tc.y - bh / 2f) + geo.surfaceY(baseLevels + f * pour.amount)
            val topY = tc.y - bh / 2f - bw * 0.35f
            val wc = WaterPalette.of(pour.color)
            Canvas(
                Modifier
                    .fillMaxSize()
                    .zIndex(4f)
            ) {
                val thin = if (f > 0.85f) ((1f - f) / 0.15f).coerceIn(0.3f, 1f) else 1f
                val sw = bw * 0.14f * thin
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(wc.dark, wc.main, wc.light, wc.main),
                        startX = tc.x - sw / 2f, endX = tc.x + sw / 2f,
                    ),
                    topLeft = Offset(tc.x - sw / 2f, topY),
                    size = Size(sw, (surface - topY).coerceAtLeast(0f)),
                    cornerRadius = CornerRadius(sw / 2f),
                )
                for (k in 0 until 5) {
                    val a = f * 34f + k * 1.3f
                    drawCircle(
                        wc.light.copy(alpha = 0.85f),
                        radius = sw * 0.32f,
                        center = Offset(tc.x + cos(a) * sw * 1.3f, surface - abs(sin(a)) * sw * 1.5f),
                    )
                }
            }
        }

        // 4) Hint arrow (also the Level 1 tutorial pointer)
        val hintedId = state.hint?.let { (f, t) -> if (state.selectedId == f) t else f }
        val hintIndex = if (hintedId != null && pour == null) bottles.indexOfFirst { it.id == hintedId } else -1
        if (hintIndex >= 0) {
            val c = centers[hintIndex]
            val bounce by rememberInfiniteTransition(label = "arrow").animateFloat(
                0f, 1f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "bounce",
            )
            val liftNow = if (state.selectedId == hintedId) bw * 0.42f else 0f
            val arrowSize = bw * 0.8f
            val arrowDp = with(density) { arrowSize.toDp() }
            Canvas(
                Modifier
                    .offset {
                        IntOffset(
                            (c.x - arrowSize / 2f).roundToInt(),
                            (c.y - bh / 2f - liftNow - bw * 0.95f - arrowSize - bounce * bw * 0.3f).roundToInt(),
                        )
                    }
                    .size(arrowDp)
                    .zIndex(6f)
            ) {
                val w = size.width
                val h = size.height
                val p = Path().apply {
                    moveTo(w * 0.32f, 0f)
                    lineTo(w * 0.68f, 0f)
                    lineTo(w * 0.68f, h * 0.45f)
                    lineTo(w * 0.95f, h * 0.45f)
                    lineTo(w * 0.5f, h)
                    lineTo(w * 0.05f, h * 0.45f)
                    lineTo(w * 0.32f, h * 0.45f)
                    close()
                }
                drawPath(p, Royal.goldBrush)
                drawPath(p, Royal.Deep, style = Stroke(w * 0.06f))
            }
        }
    }
}

// ====================================================================== overlays

@Composable
private fun LevelCompleteOverlay(state: GameUiState, onNext: () -> Unit, onReplay: () -> Unit, onHome: () -> Unit) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(200)
        appear.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 300f))
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f * appear.value.coerceIn(0f, 1f)))
            .pointerInput(Unit) { detectTapGestures { } } // block taps to the board
    ) {
        ConfettiOverlay(seed = state.level)
        val shape = RoundedCornerShape(30.dp)
        Column(
            Modifier
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
                .widthIn(max = 400.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = appear.value
                    scaleY = appear.value
                    alpha = appear.value.coerceIn(0f, 1f)
                }
                .shadow(24.dp, shape)
                .clip(shape)
                .background(Brush.verticalGradient(listOf(Royal.CardLight, Royal.Card, Royal.Deep)))
                .border(2.5.dp, Royal.goldBrush, shape)
                .padding(horizontal = 22.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CrownIcon(Modifier.size(70.dp))
            GoldTitle("LEVEL COMPLETE!", 28.sp)
            Text(
                "Level ${state.level} • ${state.moves} moves",
                color = Royal.Muted, fontSize = 14.sp, fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(14.dp))
            StarsReveal(state.stars)
            Spacer(Modifier.height(8.dp))
            Text(
                when (state.stars) {
                    3 -> "Magnificent, Your Majesty!"
                    2 -> "Splendid sorting!"
                    else -> "Well done!"
                },
                color = Royal.Ivory, fontSize = 17.sp, fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.3f))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Canvas(Modifier.size(22.dp)) { drawCoin(center, size.minDimension / 2f) }
                Spacer(Modifier.width(6.dp))
                Text("+${state.coinsEarned}", color = Royal.Gold, fontSize = 18.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.height(18.dp))
            RoyalButton("NEXT LEVEL", onNext, icon = Icons.Filled.PlayArrow, modifier = Modifier.fillMaxWidth(), fontSize = 20.sp)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RoyalButton("REPLAY", onReplay, gold = false, modifier = Modifier.weight(1f), fontSize = 15.sp, height = 48.dp)
                RoyalButton("HOME", onHome, gold = false, modifier = Modifier.weight(1f), fontSize = 15.sp, height = 48.dp)
            }
        }
    }
}

@Composable
private fun LockedBottleDialog(onWatch: () -> Unit, onDismiss: () -> Unit) {
    RoyalDialog(onDismiss = onDismiss, title = "Watch Ad to Unlock Bottle") {
        BottleView(
            layers = emptyList(),
            isLocked = true,
            modifier = Modifier.size(42.dp, 42.dp * BOTTLE_ASPECT),
        )
        Spacer(Modifier.height(14.dp))
        Text(
            "Watch 1 short video to unlock THIS bottle.\nOther locked bottles stay locked.",
            color = Royal.Ivory, fontSize = 15.sp, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))
        RoyalButton("WATCH AD", onWatch, icon = Icons.Filled.PlayArrow, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        RoyalButton("CANCEL", onDismiss, gold = false, modifier = Modifier.fillMaxWidth(), height = 46.dp, fontSize = 15.sp)
    }
}

@Composable
private fun NoMovesDialog(
    state: GameUiState,
    onUndo: () -> Unit,
    onUnlock: () -> Unit,
    onAddBottle: () -> Unit,
    onRestart: () -> Unit,
    onDismiss: () -> Unit,
) {
    RoyalDialog(onDismiss = onDismiss, title = "No Moves Left") {
        Text(
            "You're stuck! Pick a royal helper:",
            color = Royal.Muted, fontSize = 15.sp, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(14.dp))
        if (state.canUndo) {
            RoyalButton(
                "UNDO", onUndo, icon = RoyalIcons.Undo, modifier = Modifier.fillMaxWidth(),
                badge = if (state.freeUndoLeft > 0) "FREE" else "AD",
            )
            Spacer(Modifier.height(10.dp))
        }
        if (state.lockedCount > 0) {
            RoyalButton("UNLOCK BOTTLE", onUnlock, icon = Icons.Filled.Lock, modifier = Modifier.fillMaxWidth(), badge = "AD")
            Spacer(Modifier.height(10.dp))
        }
        if (!state.extraBottleUsed) {
            RoyalButton("+1 BOTTLE", onAddBottle, icon = RoyalIcons.Bottle, modifier = Modifier.fillMaxWidth(), badge = "AD")
            Spacer(Modifier.height(10.dp))
        }
        RoyalButton("RESTART", onRestart, gold = false, icon = Icons.Filled.Refresh, modifier = Modifier.fillMaxWidth())
    }
}
