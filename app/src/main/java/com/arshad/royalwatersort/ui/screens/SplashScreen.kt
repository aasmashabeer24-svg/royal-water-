package com.arshad.royalwatersort.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arshad.royalwatersort.ads.AdManager
import com.arshad.royalwatersort.ui.components.BOTTLE_ASPECT
import com.arshad.royalwatersort.ui.components.BottleView
import com.arshad.royalwatersort.ui.components.CrownIcon
import com.arshad.royalwatersort.ui.components.GoldTitle
import com.arshad.royalwatersort.ui.components.RoyalBackground
import com.arshad.royalwatersort.ui.components.findActivity
import com.arshad.royalwatersort.ui.theme.Royal
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val activity = LocalContext.current.findActivity()
    val crown = remember { Animatable(0f) }
    val title = remember { Animatable(0f) }
    val fill = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch { crown.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 180f)) }
        launch {
            delay(250)
            title.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
        }
        launch { fill.animateTo(1f, tween(1500, easing = LinearEasing)) }
        delay(1600)
        // App Open on game opening (not first install, max once / 4 h). Waits at most ~2.5 s, never blocks.
        if (activity != null) AdManager.showAppOpenOnLaunch(activity)
        onFinished()
    }

    RoyalBackground {
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            CrownIcon(
                Modifier
                    .size(110.dp)
                    .graphicsLayer {
                        scaleX = crown.value
                        scaleY = crown.value
                        rotationZ = (1f - crown.value) * -25f
                    }
            )
            Spacer(Modifier.height(6.dp))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    alpha = title.value
                    translationY = (1f - title.value) * 40f
                },
            ) {
                GoldTitle("ROYAL", 54.sp, letterSpacing = 6.sp)
                Text(
                    "WATER SORT",
                    color = Royal.Ivory,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 8.sp,
                )
            }
            Spacer(Modifier.height(36.dp))
            // A bottle that fills up as the game loads
            val level = fill.value * 4f
            val full = level.toInt().coerceAtMost(4)
            BottleView(
                layers = List(full) { listOf(0, 3, 1, 4)[it] },
                extraColor = if (full < 4) listOf(0, 3, 1, 4)[full] else null,
                extraAmount = level - full,
                isComplete = false,
                modifier = Modifier.size(width = 46.dp, height = 46.dp * BOTTLE_ASPECT),
            )
            Spacer(Modifier.height(28.dp))
            Box(
                Modifier
                    .width(180.dp)
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.12f))
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fill.value.coerceIn(0.02f, 1f))
                        .clip(RoundedCornerShape(50))
                        .background(Royal.goldHorizontal)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text("Polishing the crown jewels…", color = Royal.Muted, fontSize = 13.sp)
        }
    }
}
