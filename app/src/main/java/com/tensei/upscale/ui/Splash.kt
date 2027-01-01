package com.tensei.upscale.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tensei.upscale.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun Splash(onReveal: () -> Unit, onDone: () -> Unit) {
    val tile = remember { Animatable(0f) }
    val star = remember { Animatable(0f) }
    val ring = remember { Animatable(0f) }
    val words = remember { Animatable(0f) }
    val leave = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch { tile.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 260f)) }
        launch {
            delay(90)
            star.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 170f))
        }
        launch {
            delay(260)
            ring.animateTo(1f, tween(850, easing = LinearOutSlowInEasing))
        }
        launch {
            delay(330)
            words.animateTo(1f, tween(480, easing = FastOutSlowInEasing))
        }
        delay(1250)
        onReveal()
        leave.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        onDone()
    }

    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = 1f - leave.value }
            .background(Brush.linearGradient(listOf(Color(0xFFF40D06), Color(0xFFFA4A1C), Color(0xFFFF8566))))
            .clickable(remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = 52.dp.toPx() + 90.dp.toPx() * ring.value
            drawCircle(
                Color.White.copy(alpha = 0.45f * (1f - ring.value)), radius,
                Offset(center.x, center.y), style = Stroke(2.dp.toPx())
            )
        }
        Box(
            Modifier.size(92.dp).graphicsLayer {
                val scale = (0.4f + 0.6f * tile.value) * (1f + 0.35f * leave.value)
                scaleX = scale
                scaleY = scale
                alpha = tile.value.coerceIn(0f, 1f)
            }.shadow(18.dp, RoundedCornerShape(26.dp)).clip(RoundedCornerShape(26.dp))
        ) {
            Image(
                painterResource(R.drawable.ic_launcher_back), null,
                Modifier.fillMaxSize().graphicsLayer { scaleX = 1.5f; scaleY = 1.5f }
            )
            Image(
                painterResource(R.drawable.ic_launcher_star), null,
                Modifier.fillMaxSize().graphicsLayer {
                    val scale = 1.5f * star.value
                    scaleX = scale
                    scaleY = scale
                    rotationZ = (1f - star.value) * -120f
                }
            )
        }
        Label(
            "TenSei Upscale", 21.sp,
            Modifier.graphicsLayer {
                alpha = words.value
                translationY = (86.dp + 14.dp * (1f - words.value)).toPx()
            },
            color = Color.White, maxLines = 1
        )
    }
}

val LocalRevealed = staticCompositionLocalOf { true }

@Composable
fun Modifier.entrance(order: Int, distance: Float = 40f): Modifier {
    val revealed = LocalRevealed.current
    val amount = remember { Animatable(0f) }
    LaunchedEffect(revealed) {
        if (revealed) {
            delay(70L * order)
            amount.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 210f))
        }
    }
    return graphicsLayer {
        alpha = amount.value.coerceIn(0f, 1f)
        translationY = (1f - amount.value) * distance.dp.toPx()
        val scale = 0.94f + 0.06f * amount.value
        scaleX = scale
        scaleY = scale
    }
}
