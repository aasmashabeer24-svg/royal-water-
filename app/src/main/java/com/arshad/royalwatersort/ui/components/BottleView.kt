package com.arshad.royalwatersort.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arshad.royalwatersort.game.BOTTLE_CAPACITY
import com.arshad.royalwatersort.game.WaterPalette
import com.arshad.royalwatersort.ui.theme.Royal
import kotlin.math.max

/** Bottle proportions: height = width * this. */
const val BOTTLE_ASPECT = 3.3f

/** Shared geometry so the game board can aim the pour stream exactly at the water surface. */
class BottleGeometry(val w: Float, val h: Float) {
    val lipH = w * 0.16f
    val bodyW = w * 0.82f
    val bodyL = (w - bodyW) / 2f
    val bodyTop = lipH * 0.7f
    val stroke = w * 0.065f
    val innerL = bodyL + stroke
    val innerR = bodyL + bodyW - stroke
    val innerW = innerR - innerL
    val innerBottom = h - stroke
    val capacityTop = lipH + h * 0.07f
    val layerH = (innerBottom - capacityTop) / BOTTLE_CAPACITY

    fun surfaceY(levels: Float): Float = innerBottom - levels * layerH

    fun glassPath(): Path = Path().apply {
        addRoundRect(
            RoundRect(
                left = bodyL, top = bodyTop, right = bodyL + bodyW, bottom = h,
                topLeftCornerRadius = CornerRadius(w * 0.05f),
                topRightCornerRadius = CornerRadius(w * 0.05f),
                bottomRightCornerRadius = CornerRadius(bodyW / 2f),
                bottomLeftCornerRadius = CornerRadius(bodyW / 2f),
            )
        )
    }

    fun innerPath(): Path = Path().apply {
        addRoundRect(
            RoundRect(
                left = innerL, top = bodyTop + stroke, right = innerR, bottom = innerBottom,
                topLeftCornerRadius = CornerRadius.Zero,
                topRightCornerRadius = CornerRadius.Zero,
                bottomRightCornerRadius = CornerRadius(innerW / 2f),
                bottomLeftCornerRadius = CornerRadius(innerW / 2f),
            )
        )
    }
}

/**
 * A glass bottle with gradient water.
 * [extraColor]/[extraAmount] draw a fractional layer on top - used while water is flowing.
 */
@Composable
fun BottleView(
    layers: List<Int>,
    modifier: Modifier = Modifier,
    extraColor: Int? = null,
    extraAmount: Float = 0f,
    isComplete: Boolean = false,
    showCrown: Boolean = isComplete,
    isLocked: Boolean = false,
    isSelected: Boolean = false,
    isHinted: Boolean = false,
    isExtra: Boolean = false,
) {
    val crownScale by animateFloatAsState(
        targetValue = if (showCrown) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.38f, stiffness = 280f),
        label = "crown",
    )
    val glow by animateFloatAsState(if (showCrown) 1f else 0f, tween(500), label = "glow")
    val pulse = if (isHinted) {
        val t = rememberInfiniteTransition(label = "hint")
        val v by t.animateFloat(0.25f, 1f, infiniteRepeatable(tween(550), RepeatMode.Reverse), label = "hintPulse")
        v
    } else 0f

    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val g = BottleGeometry(size.width, size.height)
            val glass = g.glassPath()

            // Glows: completed (gold), hint (pulsing gold), selected (white)
            if (glow > 0.01f) {
                for (k in 1..4) {
                    drawPath(glass, Royal.Gold.copy(alpha = 0.16f * glow / k), style = Stroke(g.stroke + k * 4.dp.toPx()))
                }
            }
            if (isHinted) drawPath(glass, Royal.GoldLight.copy(alpha = 0.75f * pulse), style = Stroke(g.stroke + 7.dp.toPx()))
            if (isSelected) drawPath(glass, Color.White.copy(alpha = 0.30f), style = Stroke(g.stroke + 6.dp.toPx()))

            // Glass body (back side)
            drawPath(
                glass,
                Brush.horizontalGradient(
                    listOf(Color.White.copy(alpha = 0.13f), Color.White.copy(alpha = 0.03f), Color.White.copy(alpha = 0.10f)),
                    startX = g.bodyL, endX = g.bodyL + g.bodyW,
                ),
            )
            if (isLocked) drawPath(glass, Color.Black.copy(alpha = 0.38f))

            // Water
            clipPath(g.innerPath()) {
                var level = 0f
                var consumedExtra = false
                var i = 0
                while (i < layers.size) {
                    var j = i
                    while (j + 1 < layers.size && layers[j + 1] == layers[i]) j++
                    var count = (j - i + 1).toFloat()
                    if (j == layers.lastIndex && extraColor == layers[i] && extraAmount > 0f) {
                        count += extraAmount
                        consumedExtra = true
                    }
                    drawWater(g, level, count, layers[i])
                    level += count
                    i = j + 1
                }
                if (!consumedExtra && extraColor != null && extraAmount > 0.001f) {
                    drawWater(g, level, extraAmount, extraColor)
                    level += extraAmount
                }
                if (level > 0.01f) {
                    val y = g.surfaceY(level)
                    drawRect(
                        Color.White.copy(alpha = 0.38f),
                        Offset(g.innerL, y),
                        Size(g.innerW, max(1.5.dp.toPx(), g.layerH * 0.07f)),
                    )
                }
                // inner depth shading on the edges
                drawRect(
                    Brush.horizontalGradient(
                        0f to Color.Black.copy(alpha = 0.22f), 0.18f to Color.Transparent,
                        0.82f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.28f),
                        startX = g.innerL, endX = g.innerR,
                    ),
                    Offset(g.innerL, 0f), Size(g.innerW, g.h),
                )
            }

            // Shine
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.6f), Color.White.copy(alpha = 0.14f), Color.Transparent),
                    startY = g.lipH, endY = g.h * 0.8f,
                ),
                topLeft = Offset(g.bodyL + g.bodyW * 0.16f, g.lipH + g.h * 0.05f),
                size = Size(g.bodyW * 0.12f, g.h * 0.62f),
                cornerRadius = CornerRadius(g.bodyW * 0.06f),
            )
            drawCircle(Color.White.copy(alpha = 0.55f), g.bodyW * 0.045f, Offset(g.bodyL + g.bodyW * 0.74f, g.lipH + g.h * 0.1f))

            // Outline
            val outline = when {
                isComplete -> Royal.goldBrush
                isExtra -> SolidColor(Color(0xFF8FF5F5).copy(alpha = 0.9f))
                isLocked -> SolidColor(Royal.Gold.copy(alpha = 0.55f))
                else -> SolidColor(Color.White.copy(alpha = 0.72f))
            }
            drawPath(
                glass, outline,
                style = Stroke(
                    width = g.stroke * 0.55f,
                    pathEffect = if (isLocked) PathEffect.dashPathEffect(floatArrayOf(10f, 8f)) else null,
                ),
            )

            // Lip / rim
            drawRoundRect(
                brush = if (isComplete) Royal.goldBrush
                else Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.9f), Color.White.copy(alpha = 0.45f)), 0f, g.lipH),
                topLeft = Offset.Zero,
                size = Size(g.w, g.lipH),
                cornerRadius = CornerRadius(g.lipH / 2f),
            )

            // Crown pops above a completed bottle
            if (crownScale > 0.01f) drawCrown(Offset(g.w / 2f, -g.w * 0.42f), g.w * 1.05f * crownScale)
        }

        if (isLocked) {
            Column(
                Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(0.86f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(0.8f)
                        .aspectRatio(1f)
                        .clip(CircleShape)
                        .background(Royal.Deep.copy(alpha = 0.9f))
                        .border(1.5.dp, Royal.goldBrush, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = Royal.Gold, modifier = Modifier.fillMaxSize(0.58f))
                }
                Spacer(Modifier.height(5.dp))
                AdBadge()
            }
        }
    }
}

@Composable
fun AdBadge(modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(Royal.goldBrush)
            .border(1.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(50))
            .padding(horizontal = 5.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text("▶ AD", color = Royal.Deep, fontSize = 9.sp, fontWeight = FontWeight.Black, maxLines = 1)
    }
}

private fun DrawScope.drawWater(g: BottleGeometry, from: Float, amount: Float, color: Int) {
    val c = WaterPalette.of(color)
    val bottom = if (from <= 0f) g.h else g.surfaceY(from)
    val top = g.surfaceY(from + amount)
    drawRect(
        Brush.horizontalGradient(
            listOf(c.dark, c.main, c.light, c.main, c.dark),
            startX = g.innerL, endX = g.innerR,
        ),
        Offset(g.innerL, top),
        Size(g.innerW, bottom - top + 0.5f),
    )
}
