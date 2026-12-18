package com.arshad.royalwatersort.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arshad.royalwatersort.ads.AnchoredBannerAd
import com.arshad.royalwatersort.audio.Haptic
import com.arshad.royalwatersort.audio.Sfx
import com.arshad.royalwatersort.audio.SoundManager
import com.arshad.royalwatersort.data.PlayerProgress
import com.arshad.royalwatersort.game.LevelGenerator
import com.arshad.royalwatersort.game.LevelType
import com.arshad.royalwatersort.ui.components.BOTTLE_ASPECT
import com.arshad.royalwatersort.ui.components.BottleView
import com.arshad.royalwatersort.ui.components.CircleIconButton
import com.arshad.royalwatersort.ui.components.CoinChip
import com.arshad.royalwatersort.ui.components.CrownIcon
import com.arshad.royalwatersort.ui.components.GoldTitle
import com.arshad.royalwatersort.ui.components.RoyalBackground
import com.arshad.royalwatersort.ui.components.RoyalButton
import com.arshad.royalwatersort.ui.components.RoyalDialog
import com.arshad.royalwatersort.ui.components.RoyalIcons
import com.arshad.royalwatersort.ui.components.StarChip
import com.arshad.royalwatersort.ui.components.drawCoin
import com.arshad.royalwatersort.ui.components.pressScale
import com.arshad.royalwatersort.ui.theme.Royal
import androidx.compose.foundation.Canvas

@Composable
fun HomeScreen(
    progress: PlayerProgress,
    today: Long,
    onPlay: () -> Unit,
    onLevelMap: () -> Unit,
    onDailyReward: () -> Unit,
    onSettings: () -> Unit,
) {
    val bob = rememberInfiniteTransition(label = "home")
    val t by bob.animateFloat(0f, 1f, infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "bob")
    val pulse by bob.animateFloat(1f, 1.06f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "pulse")

    RoyalBackground {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            // Top bar
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoinChip(progress.coins)
                Spacer(Modifier.width(8.dp))
                StarChip(progress.totalStars)
                Spacer(Modifier.weight(1f))
                CircleIconButton(Icons.Filled.Settings, onSettings, contentDescription = "Settings")
            }

            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                CrownIcon(Modifier.size(86.dp).graphicsLayer { translationY = -t * 8f })
                GoldTitle("ROYAL", 52.sp, letterSpacing = 6.sp)
                Text("WATER SORT", color = Royal.Ivory, fontSize = 21.sp, fontWeight = FontWeight.Black, letterSpacing = 8.sp)
                Spacer(Modifier.height(26.dp))

                // Decorative bottles bobbing
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.Bottom) {
                    val demo = listOf(listOf(1, 0, 3, 4), listOf(2, 2, 2, 2), listOf(4, 3, 0, 1))
                    demo.forEachIndexed { i, layers ->
                        val dy = if (i == 1) -t * 14f else t * 8f
                        BottleView(
                            layers = layers,
                            isComplete = i == 1,
                            modifier = Modifier
                                .size(width = 40.dp, height = 40.dp * BOTTLE_ASPECT)
                                .graphicsLayer {
                                    translationY = dy
                                    rotationZ = if (i == 0) -6f else if (i == 2) 6f else 0f
                                },
                        )
                    }
                }
                Spacer(Modifier.height(30.dp))

                val type = LevelGenerator.typeOf(progress.currentLevel)
                Text(
                    "LEVEL ${progress.currentLevel}",
                    color = Royal.Ivory,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp,
                )
                if (type != LevelType.NORMAL) {
                    TypeChip(type, Modifier.padding(top = 4.dp))
                }
                Spacer(Modifier.height(12.dp))
                RoyalButton(
                    text = "PLAY",
                    onClick = onPlay,
                    icon = Icons.Filled.PlayArrow,
                    fontSize = 26.sp,
                    height = 66.dp,
                    modifier = Modifier
                        .width(230.dp)
                        .graphicsLayer {
                            scaleX = pulse
                            scaleY = pulse
                        },
                )
                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    HomeTile(RoyalIcons.Map, "Level Map", onLevelMap)
                    HomeTile(RoyalIcons.Gift, "Daily Reward", onDailyReward, showDot = progress.isDailyAvailable(today))
                }
            }
            AnchoredBannerAd()
        }
    }
}

@Composable
fun TypeChip(type: LevelType, modifier: Modifier = Modifier) {
    val (bg, label) = when (type) {
        LevelType.NORMAL -> Royal.Violet to "NORMAL"
        LevelType.HARD -> Royal.Amber to "HARD"
        LevelType.HARDEST -> Royal.Ruby to "👑 HARDEST"
    }
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(Brush.verticalGradient(listOf(bg, bg.copy(alpha = 0.75f))))
            .border(1.5.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 3.dp),
    ) {
        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
    }
}

@Composable
private fun HomeTile(icon: ImageVector, label: String, onClick: () -> Unit, showDot: Boolean = false) {
    val src = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(22.dp)
    Box(Modifier.pressScale(src)) {
        Column(
            Modifier
                .padding(top = 6.dp, end = 6.dp)
                .size(width = 136.dp, height = 92.dp)
                .shadow(10.dp, shape)
                .clip(shape)
                .background(Royal.purpleBrush)
                .border(2.dp, Royal.goldBrush, shape)
                .clickable(src, indication = null) {
                    SoundManager.play(Sfx.BUTTON)
                    SoundManager.haptic(Haptic.LIGHT)
                    onClick()
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = label, tint = Royal.Gold, modifier = Modifier.size(34.dp))
            Spacer(Modifier.height(6.dp))
            Text(label, color = Royal.Ivory, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        if (showDot) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .clip(RoundedCornerShape(50))
                    .background(Royal.Ruby)
                    .border(1.5.dp, Color.White, RoundedCornerShape(50))
                    .padding(horizontal = 7.dp, vertical = 1.dp)
            ) { Text("!", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp) }
        }
    }
}

// ------------------------------------------------------------------ Daily reward

val DAILY_REWARDS = listOf(20, 30, 40, 60, 80, 100, 200)

@Composable
fun DailyRewardDialog(
    progress: PlayerProgress,
    today: Long,
    onClaim: (day: Int, coins: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val available = progress.isDailyAvailable(today)
    val claimDay = progress.dailyDayToClaim(today)
    // Days already collected in the current streak
    val collectedUpTo = if (available) claimDay - 1 else progress.dailyStreak

    RoyalDialog(onDismiss = onDismiss, title = "Daily Reward") {
        Text(
            if (available) "Come back every day for bigger royal treasure!" else "Today's treasure is collected. See you tomorrow!",
            color = Royal.Muted, fontSize = 14.sp, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(14.dp))
        val rows = listOf(0..3, 4..6)
        rows.forEach { range ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                for (i in range) {
                    val day = i + 1
                    DayCell(
                        day = day,
                        coins = DAILY_REWARDS[i],
                        collected = day <= collectedUpTo,
                        today = available && day == claimDay,
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        if (available) {
            RoyalButton(
                text = "CLAIM ${DAILY_REWARDS[claimDay - 1]}",
                onClick = { onClaim(claimDay, DAILY_REWARDS[claimDay - 1]) },
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            RoyalButton(text = "OK", onClick = onDismiss, gold = false, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun DayCell(day: Int, coins: Int, collected: Boolean, today: Boolean) {
    val shape = RoundedCornerShape(14.dp)
    val border = when {
        today -> Royal.goldBrush
        else -> Brush.verticalGradient(listOf(Royal.Gold.copy(alpha = 0.35f), Royal.Gold.copy(alpha = 0.2f)))
    }
    Column(
        Modifier
            .size(width = if (day == 7) 74.dp else 62.dp, height = 78.dp)
            .clip(shape)
            .background(if (today) Brush.verticalGradient(listOf(Royal.Violet, Royal.Card)) else Royal.purpleBrush)
            .border(if (today) 2.5.dp else 1.dp, border, shape)
            .graphicsLayer { alpha = if (collected) 0.55f else 1f },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Day $day", color = Royal.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        if (collected) {
            Icon(Icons.Filled.Check, contentDescription = "Collected", tint = Royal.Emerald, modifier = Modifier.size(24.dp))
        } else {
            Canvas(Modifier.size(22.dp)) { drawCoin(center, size.minDimension / 2f) }
        }
        Spacer(Modifier.height(2.dp))
        Text("$coins", color = Royal.Ivory, fontSize = 13.sp, fontWeight = FontWeight.Black)
    }
}
