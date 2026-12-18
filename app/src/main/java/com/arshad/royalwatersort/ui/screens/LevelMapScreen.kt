package com.arshad.royalwatersort.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arshad.royalwatersort.audio.Haptic
import com.arshad.royalwatersort.audio.Sfx
import com.arshad.royalwatersort.audio.SoundManager
import com.arshad.royalwatersort.data.PlayerProgress
import com.arshad.royalwatersort.game.LevelGenerator
import com.arshad.royalwatersort.game.LevelType
import com.arshad.royalwatersort.ui.components.CircleIconButton
import com.arshad.royalwatersort.ui.components.GoldTitle
import com.arshad.royalwatersort.ui.components.RoyalBackground
import com.arshad.royalwatersort.ui.components.StarChip
import com.arshad.royalwatersort.ui.components.drawStar
import com.arshad.royalwatersort.ui.components.pressScale
import com.arshad.royalwatersort.ui.theme.Royal

@Composable
fun LevelMapScreen(progress: PlayerProgress, onBack: () -> Unit, onPlayLevel: (Int) -> Unit) {
    // Show at least 300 levels, and keep growing if the player goes beyond.
    val total = maxOf(LevelGenerator.TOTAL_LEVELS, ((progress.currentLevel + 19) / 20) * 20)
    val gridState = rememberLazyGridState(initialFirstVisibleItemIndex = (progress.currentLevel - 9).coerceAtLeast(0))
    val pulse by rememberInfiniteTransition(label = "map").animateFloat(
        1f, 1.1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "cur",
    )

    RoyalBackground {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircleIconButton(Icons.AutoMirrored.Filled.ArrowBack, onBack, contentDescription = "Back")
                Spacer(Modifier.weight(1f))
                GoldTitle("Royal Map", 28.sp)
                Spacer(Modifier.weight(1f))
                StarChip(progress.totalStars)
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                Legend(Royal.Amber, "Hard")
                Spacer(Modifier.width(14.dp))
                Legend(Royal.Ruby, "Hardest")
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                state = gridState,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                items(total, key = { it }) { index ->
                    val level = index + 1
                    LevelMedal(
                        level = level,
                        stars = progress.starsFor(level),
                        unlocked = level <= progress.currentLevel,
                        current = level == progress.currentLevel,
                        pulse = pulse,
                        onClick = { onPlayLevel(level) },
                    )
                }
            }
        }
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(label, color = Royal.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun LevelMedal(level: Int, stars: Int, unlocked: Boolean, current: Boolean, pulse: Float, onClick: () -> Unit) {
    val type = LevelGenerator.typeOf(level)
    val ring = when (type) {
        LevelType.NORMAL -> Royal.goldBrush
        LevelType.HARD -> Brush.verticalGradient(listOf(Color(0xFFFFC27A), Royal.Amber))
        LevelType.HARDEST -> Brush.verticalGradient(listOf(Color(0xFFFF8A99), Royal.Ruby))
    }
    val fill = when {
        current -> Royal.goldBrush
        unlocked -> Brush.verticalGradient(listOf(Royal.Violet, Royal.Card))
        else -> Brush.verticalGradient(listOf(Color(0xFF2A1F45), Color(0xFF15102A)))
    }
    val src = remember { MutableInteractionSource() }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .pressScale(src)
                .graphicsLayer {
                    val s = if (current) pulse else 1f
                    scaleX = s
                    scaleY = s
                }
                .size(62.dp)
                .shadow(if (unlocked) 8.dp else 0.dp, CircleShape)
                .clip(CircleShape)
                .background(fill)
                .border(if (type == LevelType.NORMAL) 2.dp else 3.dp, ring, CircleShape)
                .clickable(src, indication = null, enabled = unlocked) {
                    SoundManager.play(Sfx.BUTTON)
                    SoundManager.haptic(Haptic.LIGHT)
                    onClick()
                },
            contentAlignment = Alignment.Center,
        ) {
            if (unlocked) {
                Text(
                    "$level",
                    color = if (current) Royal.Deep else Royal.Ivory,
                    fontSize = if (level >= 100) 18.sp else 21.sp,
                    fontWeight = FontWeight.Black,
                )
            } else {
                Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = Royal.Muted.copy(alpha = 0.6f), modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
            for (i in 0 until 3) {
                Canvas(Modifier.size(14.dp)) { drawStar(center, size.minDimension / 2f, filled = i < stars) }
            }
        }
    }
}
