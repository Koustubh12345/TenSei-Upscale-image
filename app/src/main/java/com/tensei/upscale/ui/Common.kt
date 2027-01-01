package com.tensei.upscale.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tensei.upscale.R
import com.tensei.upscale.ui.theme.Glass
import com.tensei.upscale.ui.theme.Ink
import com.tensei.upscale.ui.theme.Palette
import com.tensei.upscale.ui.theme.Paper
import kotlin.math.cos
import kotlin.math.sin

const val DESIGN_WIDTH_DP = 589f / 1.5f
val Int.px: Dp get() = (this / 1.5f).dp

val GoogleSans = FontFamily(
    Font(R.font.google_sans_600, FontWeight.SemiBold),
    Font(R.font.google_sans_700, FontWeight.Bold)
)

val LocalHaptics = staticCompositionLocalOf { true }

@Composable
fun Label(
    text: String,
    size: TextUnit,
    modifier: Modifier = Modifier,
    color: Color = Ink,
    bold: Boolean = true,
    align: TextAlign? = null,
    maxLines: Int = 2
) {
    Text(
        text, modifier = modifier, fontSize = size, color = color, textAlign = align,
        maxLines = maxLines, fontFamily = GoogleSans,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold
    )
}

fun Modifier.bouncy(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.94f else 1f,
        spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow), label = "press"
    )
    val haptic = LocalHapticFeedback.current
    val haptics = LocalHaptics.current
    graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(source, indication = null, enabled = enabled) {
            if (haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        }
}

@Composable
fun AppBackground(shift: Dp) {
    val transition = rememberInfiniteTransition(label = "drift")
    val angle by transition.animateFloat(
        0f, (2 * Math.PI).toFloat(),
        infiniteRepeatable(tween(14000, easing = LinearEasing)), label = "angle"
    )
    Box(Modifier.fillMaxSize().background(if (Palette.dark) Color(0xFF0E0E11) else Color(0xFFF8F8F8))) {
        @Composable
        fun art(modifier: Modifier) = Image(
            painterResource(R.drawable.bg_home), null,
            contentScale = ContentScale.FillBounds,
            modifier = modifier
                .wrapContentSize(Alignment.TopCenter, unbounded = true)
                .requiredSize(589.px, 1280.px)
        )
        if (Palette.dark) {
            Box(
                Modifier.fillMaxWidth().fillMaxHeight(0.55f).background(
                    Brush.verticalGradient(
                        listOf(Color(0xFFC63A1E), Color(0xFF8A2A17), Color(0xFF3A1610), Color(0xFF0E0E11))
                    )
                )
            )
        } else {
            art(Modifier)
            if (shift > 0.dp) art(Modifier.offset(y = shift))
        }
        Canvas(Modifier.fillMaxSize()) {
            fun glow(color: Color, x: Float, y: Float, radius: Float) = drawCircle(
                Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), Offset(x, y), radius),
                radius, Offset(x, y)
            )
            val w = size.width
            glow(Color(0x55FF3D1F), w * (0.55f + 0.25f * cos(angle)), w * (0.25f + 0.12f * sin(angle)), w * 0.55f)
            glow(Color(0x55FFC46B), w * (0.45f - 0.3f * cos(angle)), w * (0.75f + 0.15f * sin(angle * 2)), w * 0.45f)
        }
    }
}

@Composable
fun BlackButton(
    text: String,
    modifier: Modifier,
    fill: Float? = null,
    brush: Brush = Brush.horizontalGradient(listOf(Ink, Ink)),
    onClick: () -> Unit
) {
    val shine = rememberInfiniteTransition(label = "shine")
    val sweep by shine.animateFloat(
        0f, 1f, infiniteRepeatable(tween(3200, easing = LinearEasing)), label = "sweep"
    )
    Box(
        modifier = modifier.bouncy(onClick = onClick).clip(RoundedCornerShape(22.px)).background(brush),
        contentAlignment = Alignment.Center
    ) {
        if (fill != null) {
            Canvas(Modifier.matchParentSize()) {
                val w = size.width * fill
                drawRect(
                    Brush.horizontalGradient(listOf(Color(0xFFFF5A36), Color(0xFFFF9A4D))),
                    size = Size(w, size.height)
                )
            }
        }
        Canvas(Modifier.matchParentSize()) {
            val x = size.width * (sweep * 2.4f - 0.7f)
            val band = size.width * 0.22f
            drawRect(
                Brush.linearGradient(
                    listOf(Color.Transparent, Color(0x2EFFFFFF), Color.Transparent),
                    Offset(x, 0f), Offset(x + band, size.height)
                )
            )
        }
        Label(text, 15.5.sp, color = if (fill != null && !Palette.dark) Color.White else Paper, maxLines = 1)
    }
}

@Composable
fun <T> Segmented(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onSelect: (T) -> Unit
) {
    BoxWithConstraints(
        modifier.height(40.dp).clip(CircleShape).background(Paper).padding(3.dp)
    ) {
        val cell = maxWidth / options.size
        val x by animateDpAsState(
            cell * options.indexOf(selected).coerceAtLeast(0),
            spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow), label = "marker"
        )
        Box(Modifier.offset(x = x).width(cell).fillMaxHeight().clip(CircleShape).background(Ink))
        Row(Modifier.fillMaxSize()) {
            options.forEach { option ->
                val color by animateColorAsState(
                    if (option == selected) Paper else Ink, label = "text"
                )
                Box(
                    Modifier.weight(1f).fillMaxHeight().bouncy(enabled) { onSelect(option) },
                    contentAlignment = Alignment.Center
                ) { Label(label(option), 12.5.sp, color = color, maxLines = 1) }
            }
        }
    }
}

@Composable
fun RoundIcon(icon: Int, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(42.dp).bouncy(onClick = onClick).clip(CircleShape).background(Paper),
        contentAlignment = Alignment.Center
    ) {
        Image(painterResource(icon), description, Modifier.size(22.dp), colorFilter = ColorFilter.tint(Ink))
    }
}

fun Modifier.glass(): Modifier = clip(RoundedCornerShape(28.px)).background(Glass)
