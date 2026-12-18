package com.arshad.royalwatersort.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.arshad.royalwatersort.audio.Haptic
import com.arshad.royalwatersort.audio.Sfx
import com.arshad.royalwatersort.audio.SoundManager
import com.arshad.royalwatersort.ui.theme.Royal
import com.arshad.royalwatersort.ui.theme.TitleFont
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// ---------------------------------------------------------------- helpers

fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

/** Button press effect: smooth squash while pressed, springy release. */
fun Modifier.pressScale(source: MutableInteractionSource, pressed: Float = 0.9f): Modifier = composed {
    val isPressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(
        targetValue = if (isPressed) pressed else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 700f),
        label = "press",
    )
    this.graphicsLayer {
        scaleX = s
        scaleY = s
    }
}

private fun feedbackClick() {
    SoundManager.play(Sfx.BUTTON)
    SoundManager.haptic(Haptic.LIGHT)
}

// ---------------------------------------------------------------- background

/** Deep purple / navy night with soft glows and twinkling stars. */
@Composable
fun RoyalBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val stars = remember {
        val r = Random(42)
        List(48) { Triple(r.nextFloat(), r.nextFloat() * 0.8f, r.nextFloat()) }
    }
    val transition = rememberInfiniteTransition(label = "bg")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing)),
        label = "twinkle",
    )
    Box(
        modifier
            .fillMaxSize()
            .drawBehind {
                if (size.minDimension <= 1f) return@drawBehind
                drawRect(Brush.verticalGradient(listOf(Color(0xFF2B0F63), Royal.Deep, Royal.Night)))
                val top = Offset(size.width * 0.5f, size.height * 0.16f)
                drawCircle(
                    Brush.radialGradient(listOf(Royal.Violet.copy(alpha = 0.55f), Color.Transparent), top, size.width * 0.95f),
                    radius = size.width * 0.95f, center = top,
                )
                drawCircle(
                    Brush.radialGradient(listOf(Royal.Gold.copy(alpha = 0.10f), Color.Transparent), top, size.width * 0.45f),
                    radius = size.width * 0.45f, center = top,
                )
                val bl = Offset(0f, size.height * 0.92f)
                drawCircle(
                    Brush.radialGradient(listOf(Royal.Navy.copy(alpha = 0.8f), Color.Transparent), bl, size.width * 0.9f),
                    radius = size.width * 0.9f, center = bl,
                )
                stars.forEachIndexed { i, (x, y, s) ->
                    val a = 0.2f + 0.6f * ((sin(phase + i * 1.7f) + 1f) / 2f)
                    drawCircle(
                        Color.White.copy(alpha = a * (0.35f + 0.65f * s)),
                        radius = 0.7.dp.toPx() + s * 1.5.dp.toPx(),
                        center = Offset(x * size.width, y * size.height),
                    )
                }
            },
        content = content,
    )
}

// ---------------------------------------------------------------- text

@OptIn(ExperimentalTextApi::class)
@Composable
fun GoldTitle(text: String, fontSize: TextUnit, modifier: Modifier = Modifier, letterSpacing: TextUnit = 1.sp) {
    Text(
        text = text,
        modifier = modifier,
        textAlign = TextAlign.Center,
        style = TextStyle(
            brush = Royal.goldBrush,
            fontFamily = TitleFont,
            fontWeight = FontWeight.Black,
            fontSize = fontSize,
            letterSpacing = letterSpacing,
            shadow = Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 5f), 10f),
        ),
    )
}

// ---------------------------------------------------------------- buttons

@Composable
fun RoyalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    gold: Boolean = true,
    icon: ImageVector? = null,
    fontSize: TextUnit = 18.sp,
    height: Dp = 54.dp,
    badge: String? = null,
) {
    val src = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(50)
    val bg = if (gold) Royal.goldBrush else Brush.verticalGradient(listOf(Color(0xFF7440E0), Color(0xFF3B1689)))
    val fg = if (gold) Royal.Deep else Royal.Ivory
    Box(modifier.pressScale(src)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(height)
                .shadow(10.dp, shape, spotColor = if (gold) Royal.Gold else Royal.Violet)
                .clip(shape)
                .background(bg)
                .border(2.dp, if (gold) Royal.GoldLight.copy(alpha = 0.9f) else Royal.Gold.copy(alpha = 0.55f), shape)
                .clickable(src, indication = null) {
                    feedbackClick()
                    onClick()
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .clip(shape)
                    .background(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.35f), 0.5f to Color.Transparent))
            )
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 18.dp)) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(text, color = fg, fontSize = fontSize, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            }
        }
        if (badge != null) Badge(badge, Modifier.align(Alignment.TopEnd))
    }
}

@Composable
fun Badge(text: String, modifier: Modifier = Modifier, color: Color = Royal.Ruby) {
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(color)
            .border(1.5.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(50))
            .padding(horizontal = 6.dp, vertical = 1.dp),
    ) {
        Text(text, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
fun CircleIconButton(
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    contentDescription: String? = null,
    showDot: Boolean = false,
) {
    val src = remember { MutableInteractionSource() }
    Box(modifier.pressScale(src)) {
        Box(
            Modifier
                .size(size)
                .shadow(8.dp, CircleShape)
                .clip(CircleShape)
                .background(Royal.purpleBrush)
                .border(2.dp, Royal.goldBrush, CircleShape)
                .clickable(src, indication = null) {
                    feedbackClick()
                    onClick()
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription, tint = Royal.Gold, modifier = Modifier.size(size * 0.5f))
        }
        if (showDot) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(Royal.Ruby)
                    .border(1.5.dp, Color.White, CircleShape)
            )
        }
    }
}

/** Square tool button with label and optional badge (Undo, Hint, Restart, +Bottle). */
@Composable
fun ToolButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
    badgeColor: Color = Royal.Ruby,
    dimmed: Boolean = false,
) {
    val src = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(18.dp)
    Box(modifier.pressScale(src).graphicsLayer { alpha = if (dimmed) 0.55f else 1f }) {
        Column(
            Modifier
                .padding(top = 6.dp, end = 4.dp)
                .size(width = 66.dp, height = 62.dp)
                .shadow(8.dp, shape)
                .clip(shape)
                .background(Royal.purpleBrush)
                .border(1.5.dp, Royal.Gold.copy(alpha = 0.7f), shape)
                .clickable(src, indication = null) {
                    feedbackClick()
                    onClick()
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = label, tint = Royal.Gold, modifier = Modifier.size(26.dp))
            Spacer(Modifier.height(2.dp))
            Text(label, color = Royal.Ivory, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        if (badge != null) Badge(badge, Modifier.align(Alignment.TopEnd), badgeColor)
    }
}

// ---------------------------------------------------------------- chips

@Composable
fun CoinChip(coins: Int, modifier: Modifier = Modifier) {
    Chip(modifier) {
        Canvas(Modifier.size(20.dp)) { drawCoin(center, size.minDimension / 2f) }
        Spacer(Modifier.width(6.dp))
        Text("$coins", color = Royal.Ivory, fontWeight = FontWeight.Black, fontSize = 15.sp)
    }
}

@Composable
fun StarChip(stars: Int, modifier: Modifier = Modifier) {
    Chip(modifier) {
        Canvas(Modifier.size(20.dp)) { drawStar(center, size.minDimension / 2f, true) }
        Spacer(Modifier.width(6.dp))
        Text("$stars", color = Royal.Ivory, fontWeight = FontWeight.Black, fontSize = 15.sp)
    }
}

@Composable
private fun Chip(modifier: Modifier, content: @Composable () -> Unit) {
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.35f))
            .border(1.5.dp, Royal.Gold.copy(alpha = 0.6f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

// ---------------------------------------------------------------- drawing

fun DrawScope.drawCoin(center: Offset, r: Float) {
    drawCircle(Brush.verticalGradient(listOf(Royal.GoldLight, Royal.Gold, Royal.GoldDark), center.y - r, center.y + r), r, center)
    drawCircle(Royal.GoldDark, r * 0.72f, center, style = Stroke(r * 0.14f))
    drawCircle(Color.White.copy(alpha = 0.6f), r * 0.18f, Offset(center.x - r * 0.35f, center.y - r * 0.35f))
}

fun starPath(center: Offset, outer: Float, inner: Float = outer * 0.48f): Path = Path().apply {
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) outer else inner
        val a = -PI / 2 + i * PI / 5
        val x = center.x + (r * cos(a)).toFloat()
        val y = center.y + (r * sin(a)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

fun DrawScope.drawStar(center: Offset, r: Float, filled: Boolean) {
    val p = starPath(center, r)
    if (filled) {
        drawPath(p, Brush.verticalGradient(listOf(Royal.GoldLight, Royal.Gold, Royal.GoldDark), center.y - r, center.y + r))
        drawPath(p, Royal.GoldDark, style = Stroke(r * 0.08f))
    } else {
        drawPath(p, Color.Black.copy(alpha = 0.35f))
        drawPath(p, Royal.Muted.copy(alpha = 0.5f), style = Stroke(r * 0.08f))
    }
}

/** Gold crown with jewels. [width] is the crown width in px. */
fun DrawScope.drawCrown(center: Offset, width: Float) {
    val w = width
    val h = w * 0.72f
    val left = center.x - w / 2f
    val top = center.y - h / 2f
    val body = Path().apply {
        moveTo(left + w * 0.04f, top + h * 0.82f)
        lineTo(left, top + h * 0.22f)
        lineTo(left + w * 0.27f, top + h * 0.52f)
        lineTo(left + w * 0.5f, top + h * 0.02f)
        lineTo(left + w * 0.73f, top + h * 0.52f)
        lineTo(left + w, top + h * 0.22f)
        lineTo(left + w * 0.96f, top + h * 0.82f)
        close()
    }
    val gold = Brush.verticalGradient(listOf(Royal.GoldLight, Royal.Gold, Royal.GoldDark), top, top + h)
    drawPath(body, gold)
    drawPath(body, Royal.GoldDark, style = Stroke(w * 0.035f))
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Royal.Gold, Royal.GoldDark), top + h * 0.74f, top + h),
        topLeft = Offset(left + w * 0.02f, top + h * 0.74f),
        size = Size(w * 0.96f, h * 0.26f),
        cornerRadius = CornerRadius(h * 0.08f),
    )
    listOf(
        Offset(left, top + h * 0.22f),
        Offset(left + w * 0.5f, top + h * 0.02f),
        Offset(left + w, top + h * 0.22f),
    ).forEach { drawCircle(Royal.GoldLight, w * 0.075f, it) }
    drawCircle(Color(0xFFE8334A), w * 0.075f, Offset(center.x, top + h * 0.87f))
    drawCircle(Color(0xFF2F6BFF), w * 0.055f, Offset(left + w * 0.24f, top + h * 0.87f))
    drawCircle(Color(0xFF1FBF5A), w * 0.055f, Offset(left + w * 0.76f, top + h * 0.87f))
    drawCircle(Color.White.copy(alpha = 0.7f), w * 0.03f, Offset(center.x - w * 0.02f, top + h * 0.84f))
}

@Composable
fun CrownIcon(modifier: Modifier = Modifier) {
    Canvas(modifier) { drawCrown(center, size.width * 0.92f) }
}

/** Animated row of 3 stars that pop in one after another. */
@Composable
fun StarsReveal(stars: Int, modifier: Modifier = Modifier, starSize: Dp = 54.dp) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
        for (i in 0 until 3) {
            val scale = remember { Animatable(0f) }
            LaunchedEffect(stars) {
                kotlinx.coroutines.delay(350L + i * 260L)
                if (i < stars) {
                    SoundManager.play(Sfx.COIN, volume = 0.7f, rate = 1f + i * 0.12f)
                    SoundManager.haptic(Haptic.LIGHT)
                }
                scale.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 260f))
            }
            val big = if (i == 1) starSize * 1.25f else starSize
            Canvas(
                Modifier
                    .size(big)
                    .graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                    }
            ) { drawStar(center, size.minDimension / 2f, filled = i < stars) }
        }
    }
}

// ---------------------------------------------------------------- confetti

private class ConfettiParticle(
    val x: Float, val y: Float, val vx: Float, val vy: Float,
    val rot: Float, val vr: Float, val color: Color,
    val w: Float, val h: Float, val wobble: Float,
)

private val confettiColors = listOf(
    Color(0xFFF7C948), Color(0xFFFFEAA8), Color(0xFFE8334A), Color(0xFF2F6BFF),
    Color(0xFF1FBF5A), Color(0xFF9B4DFF), Color(0xFFFF5FB4), Color(0xFF1FE0E0),
)

/** Gold & jewel confetti rain. Runs ~4.5 s for each new [seed]. */
@Composable
fun ConfettiOverlay(seed: Int, modifier: Modifier = Modifier) {
    val particles = remember(seed) {
        val r = Random(seed * 31 + 7)
        List(150) {
            ConfettiParticle(
                x = r.nextFloat(), y = -0.05f - r.nextFloat() * 0.5f,
                vx = (r.nextFloat() - 0.5f) * 0.22f, vy = 0.22f + r.nextFloat() * 0.4f,
                rot = r.nextFloat() * 360f, vr = (r.nextFloat() - 0.5f) * 720f,
                color = confettiColors[r.nextInt(confettiColors.size)],
                w = 5f + r.nextFloat() * 5f, h = 8f + r.nextFloat() * 8f,
                wobble = r.nextFloat() * 6.28f,
            )
        }
    }
    var time by remember(seed) { mutableFloatStateOf(0f) }
    LaunchedEffect(seed) {
        val start = withFrameNanos { it }
        while (time < 4.6f) {
            val now = withFrameNanos { it }
            time = (now - start) / 1_000_000_000f
        }
    }
    Canvas(modifier.fillMaxSize()) {
        val t = time
        if (t >= 4.6f) return@Canvas
        val fade = if (t > 3.6f) (4.6f - t).coerceIn(0f, 1f) else 1f
        for (p in particles) {
            val x = (p.x + p.vx * t + sin(p.wobble + t * 3f) * 0.02f) * size.width
            val y = (p.y + p.vy * t + 0.07f * t * t) * size.height
            if (y < -40f || y > size.height + 40f) continue
            val pw = p.w * density
            val ph = p.h * density * abs(cos(t * 4f + p.wobble)).coerceAtLeast(0.2f)
            rotate(p.rot + p.vr * t, Offset(x, y)) {
                drawRect(p.color.copy(alpha = fade), Offset(x - pw / 2f, y - ph / 2f), Size(pw, ph))
            }
        }
    }
}

// ---------------------------------------------------------------- dialog

@Composable
fun RoyalDialog(
    onDismiss: () -> Unit,
    title: String? = null,
    dismissOnOutside: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = dismissOnOutside,
            dismissOnBackPress = true,
        ),
    ) {
        val appear = remember { Animatable(0.7f) }
        LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 420f)) }
        val shape = RoundedCornerShape(28.dp)
        Column(
            Modifier
                .padding(22.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = appear.value
                    scaleY = appear.value
                }
                .shadow(24.dp, shape)
                .clip(shape)
                .background(Brush.verticalGradient(listOf(Royal.CardLight, Royal.Card, Royal.Deep)))
                .border(2.dp, Royal.goldBrush, shape)
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (title != null) {
                GoldTitle(title, 26.sp)
                Spacer(Modifier.height(14.dp))
            }
            content()
        }
    }
}

// ---------------------------------------------------------------- icons

/** Small set of custom icons (Material Design paths, Apache 2.0) so we skip the large extended icon library. */
object RoyalIcons {
    val Undo: ImageVector by lazy {
        icon("Undo", "M12.5,8c-2.65,0 -5.05,0.99 -6.9,2.6L2,7v9h9l-3.62,-3.62c1.39,-1.16 3.16,-1.88 5.12,-1.88 3.54,0 6.55,2.31 7.6,5.5l2.37,-0.78C21.08,11.03 17.15,8 12.5,8z")
    }
    val Hint: ImageVector by lazy {
        icon("Hint", "M9,21c0,0.55 0.45,1 1,1h4c0.55,0 1,-0.45 1,-1v-1L9,20v1zM12,2C8.14,2 5,5.14 5,9c0,2.38 1.19,4.47 3,5.74L8,17c0,0.55 0.45,1 1,1h6c0.55,0 1,-0.45 1,-1v-2.26c1.81,-1.27 3,-3.36 3,-5.74 0,-3.86 -3.14,-7 -7,-7z")
    }
    val Map: ImageVector by lazy {
        icon("Map", "M20.5,3l-0.16,0.03L15,5.1 9,3 3.36,4.9c-0.21,0.07 -0.36,0.25 -0.36,0.48V20.5c0,0.28 0.22,0.5 0.5,0.5l0.16,-0.03L9,18.9l6,2.1 5.64,-1.9c0.21,-0.07 0.36,-0.25 0.36,-0.48V3.5c0,-0.28 -0.22,-0.5 -0.5,-0.5zM15,19l-6,-2.11V5l6,2.11V19z")
    }
    val Gift: ImageVector by lazy {
        icon("Gift", "M20,6h-2.18c0.11,-0.31 0.18,-0.65 0.18,-1 0,-1.66 -1.34,-3 -3,-3 -1.05,0 -1.96,0.54 -2.5,1.35l-0.5,0.67 -0.5,-0.68C10.96,2.54 10.05,2 9,2 7.34,2 6,3.34 6,5c0,0.35 0.07,0.69 0.18,1H4c-1.11,0 -1.99,0.89 -1.99,2L2,19c0,1.11 0.89,2 2,2h16c1.11,0 2,-0.89 2,-2V8c0,-1.11 -0.89,-2 -2,-2zM15,4c0.55,0 1,0.45 1,1s-0.45,1 -1,1 -1,-0.45 -1,-1 0.45,-1 1,-1zM9,4c0.55,0 1,0.45 1,1s-0.45,1 -1,1 -1,-0.45 -1,-1 0.45,-1 1,-1zM20,19H4v-2h16v2zM20,14H4V8h5.08L7,10.83 8.62,12 11,8.76l1,-1.36 1,1.36L15.38,12 17,10.83 14.92,8H20v6z")
    }
    val Bottle: ImageVector by lazy {
        icon("Bottle", "M9,2h6v2h-1v3.2c2.3,0.9 4,3.1 4,5.8v7c0,1.1 -0.9,2 -2,2H8c-1.1,0 -2,-0.9 -2,-2v-7c0,-2.7 1.7,-4.9 4,-5.8V4H9V2zM8,14v6h8v-6H8z")
    }

    private fun icon(name: String, path: String): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).addPath(pathData = addPathNodes(path), fill = SolidColor(Color.Black)).build()
}
