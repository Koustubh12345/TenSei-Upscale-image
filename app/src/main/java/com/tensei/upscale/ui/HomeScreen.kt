package com.tensei.upscale.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import coil.size.Precision
import coil.request.ImageRequest
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tensei.upscale.AppViewModel
import com.tensei.upscale.ui.theme.Glass
import com.tensei.upscale.ui.theme.Ink
import com.tensei.upscale.ui.theme.Palette
import com.tensei.upscale.ui.theme.Paper
import com.tensei.upscale.Progress
import com.tensei.upscale.R
import com.tensei.upscale.Screen
import com.tensei.upscale.data.HistoryItem

@Composable
fun HomeScreen(vm: AppViewModel, shift: Dp, navBottom: Dp) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.pick(uri)
    }
    val openGallery = {
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
    val save = rememberSaver(vm)

    val view = LocalView.current
    DisposableEffect(vm.busy) {
        view.keepScreenOn = vm.busy
        onDispose { view.keepScreenOn = false }
    }

    val bottom = maxOf(48.px, navBottom + 8.dp)
    val result = vm.result
    val progress = vm.progress

    BoxWithConstraints(Modifier.fillMaxSize()) {
        Box(Modifier.offset(y = shift).entrance(0, -30f)) { Header(vm) }

        val preview = vm.preview
        val cardTop = 188.px + shift
        val room = maxHeight - cardTop - bottom - 73.px - 116.dp
        val cardWidth = 524.px
        val cardHeight = if (preview == null) 452.px else
            (cardWidth * (preview.height.toFloat() / preview.width)).coerceIn(minOf(240.px, room), room)
        val height by animateDpAsState(
            cardHeight, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessLow), label = "card"
        )

        Box(
            Modifier.offset(34.px, cardTop).size(cardWidth, height).entrance(1, 60f).clip(RoundedCornerShape(28.px))
        ) {
            AnimatedContent(
                targetState = preview,
                transitionSpec = {
                    (fadeIn(tween(450)) + scaleIn(tween(550, easing = FastOutSlowInEasing), 0.85f)) togetherWith
                        fadeOut(tween(200))
                },
                label = "photo"
            ) { photo ->
                if (photo == null) {
                    EmptyCard(openGallery)
                } else {
                    Box(Modifier.fillMaxSize().background(Color(0xFF101012))) {
                        val before = remember(photo) { photo.asImageBitmap() }
                        if (result == null) {
                            Image(before, "Your photo", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                        } else {
                            Compare(vm, result, photo)
                        }
                    }
                }
            }
            if (progress != null && preview != null) Working(progress, vm.live ?: preview)
        }

        if (preview != null) {
            Column(
                Modifier.offset(34.px, cardTop + height + 12.dp).width(cardWidth),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (result != null) {
                    Label(
                        "${result.sourceWidth}×${result.sourceHeight}  →  ${result.width}×${result.height}  ·  ${result.seconds}s",
                        13.sp, Modifier.fillMaxWidth(), align = TextAlign.Center
                    )
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                        RoundIcon(R.drawable.ic_share, "Share") { share(context, vm, result) }
                        SmallPill("Full view") { vm.open(result) }
                        SmallPill("New photo", openGallery)
                        RoundIcon(R.drawable.ic_close, "Close") { vm.removePhoto() }
                    }
                } else if (!vm.busy) {
                    Label("Auto size and color", 13.sp, Modifier.fillMaxWidth(), align = TextAlign.Center)
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                        SmallPill("Change photo", openGallery)
                        RoundIcon(R.drawable.ic_close, "Close") { vm.removePhoto() }
                    }
                }
            }
        }

        val shown by animateFloatAsState(progress?.fraction ?: 0f, tween(500), label = "fill")
        BlackButton(
            text = when {
                progress != null -> "Cancel  ·  ${(shown * 100).toInt()}%"
                result != null -> "Save to gallery"
                else -> "Enhance"
            },
            fill = if (progress != null) shown else null,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = bottom).size(525.px, 73.px).entrance(3, 70f)
        ) {
            when {
                progress != null -> vm.cancel()
                result != null -> save(result)
                else -> vm.enhance()
            }
        }
    }
}

@Composable
private fun Header(vm: AppViewModel) {
    val context = LocalContext.current
    var historyTurns by remember { mutableStateOf(0) }
    var gearTurns by remember { mutableStateOf(0) }
    val historyAngle by animateFloatAsState(historyTurns * -360f, tween(500), label = "history")
    val gearAngle by animateFloatAsState(gearTurns * 180f, tween(500), label = "gear")

    Box {
        Image(
            painterResource(R.drawable.ic_tensei_star), "TenSei community",
            Modifier.offset(26.px, 86.px).size(48.px).bouncy {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/getthefckoutofheree")))
            }
        )
        Image(
            painterResource(R.drawable.ic_wordmark), "TenSei Upscale",
            Modifier.offset(78.px, 88.px).size(228.px, 44.px)
        )
        Row(
            Modifier.offset(430.px, 78.px).size(127.px, 63.px).clip(CircleShape)
                .background(Paper).padding(horizontal = 9.px),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.weight(1f).fillMaxHeight().bouncy { historyTurns++; vm.screen = Screen.HISTORY },
                contentAlignment = Alignment.Center
            ) {
                Image(painterResource(R.drawable.ic_history), "History",
                    Modifier.size(38.px).graphicsLayer { rotationZ = historyAngle },
                    colorFilter = if (Palette.dark) ColorFilter.tint(Ink) else null)
            }
            Box(
                Modifier.weight(1f).fillMaxHeight().bouncy { gearTurns++; vm.screen = Screen.SETTINGS },
                contentAlignment = Alignment.Center
            ) {
                Image(painterResource(R.drawable.ic_settings), "Settings",
                    Modifier.size(38.px).graphicsLayer { rotationZ = gearAngle },
                    colorFilter = if (Palette.dark) ColorFilter.tint(Ink) else null)
            }
        }
    }
}

@Composable
private fun EmptyCard(onOpen: () -> Unit) {
    val float = rememberInfiniteTransition(label = "float")
    val lift by float.animateFloat(
        0f, 1f, infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "lift"
    )
    val pulse by float.animateFloat(
        0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "pulse"
    )
    Box(
        Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, indication = null, onClick = onOpen)
    ) {
        if (Palette.dark) Box(Modifier.fillMaxSize().clip(RoundedCornerShape(28.px)).background(Glass))
        else Image(painterResource(R.drawable.card_glass), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        Canvas(Modifier.offset(208.px, 64.px).size(107.px)) {
            for (i in 0..1) {
                val wave = (pulse + i * 0.5f) % 1f
                val grow = 26.dp.toPx() * wave
                drawRoundRect(
                    Color.White.copy(alpha = 0.5f * (1f - wave)),
                    Offset(-grow, -grow - lift * 6.dp.toPx()),
                    Size(size.width + grow * 2, size.height + grow * 2),
                    androidx.compose.ui.geometry.CornerRadius(32.px.toPx() + grow),
                    style = Stroke(1.5.dp.toPx())
                )
            }
        }
        Box(
            Modifier.offset(208.px, 64.px).size(107.px)
                .graphicsLayer { translationY = -lift * 6.dp.toPx() }
                .bouncy(onClick = onOpen).clip(RoundedCornerShape(32.px)).background(Paper),
            contentAlignment = Alignment.Center
        ) {
            val plus = Ink
            Canvas(Modifier.size(31.px)) {
                val stroke = size.width * 5f / 31f
                drawLine(plus, Offset(0f, center.y), Offset(size.width, center.y), stroke, StrokeCap.Butt)
                drawLine(plus, Offset(center.x, 0f), Offset(center.x, size.height), stroke, StrokeCap.Butt)
            }
        }
        Box(Modifier.offset(y = 195.px).fillMaxWidth().height(44.px), Alignment.Center) {
            Label("Choose a photo", 22.sp, color = if (Palette.dark) Ink else Color.White, maxLines = 1)
        }
        Box(Modifier.offset(y = 259.px).fillMaxWidth().height(30.px), Alignment.Center) {
            Label("JPG, PNG or WebP", 13.sp, maxLines = 1)
        }
        BlackButton(
            "Open gallery",
            Modifier.offset(57.px, 333.px).size(410.px, 72.px),
            brush = Brush.horizontalGradient(
                if (Palette.dark) listOf(Color.White, Color(0xFFD9D9DE)) else listOf(Color(0xFF474747), Color.Black)
            ),
            onClick = onOpen
        )
    }
}

@Composable
private fun SmallPill(text: String, onClick: () -> Unit) {
    Box(
        Modifier.height(42.dp).bouncy(onClick = onClick).clip(CircleShape).background(Paper)
            .padding(horizontal = 17.dp),
        contentAlignment = Alignment.Center
    ) { Label(text, 13.sp, maxLines = 1) }
}

@Composable
private fun Working(progress: Progress, live: android.graphics.Bitmap) {
    var previous by remember { mutableStateOf(live) }
    var current by remember { mutableStateOf(live) }
    val blend = remember { Animatable(1f) }
    LaunchedEffect(live) {
        previous = current
        current = live
        blend.snapTo(0f)
        blend.animateTo(1f, tween(150, easing = LinearEasing))
    }
    val fraction by animateFloatAsState(progress.fraction, tween(400), label = "line")

    Box(Modifier.fillMaxSize().background(Color(0xFF101012))) {
        Image(previous.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        Image(current.asImageBitmap(), "Enhancing", Modifier.fillMaxSize(), contentScale = ContentScale.Fit, alpha = blend.value)

        val detail = when {
            progress.total == 0 -> "Analyzing"
            progress.done == progress.total -> "Saving"
            else -> {
                val eta = progress.secondsLeft?.let {
                    if (it >= 60) "  ·  ${it / 60}m ${it % 60}s left" else "  ·  ${it}s left"
                } ?: ""
                "Enhancing ${(fraction * 100).toInt()}%$eta"
            }
        }
        Box(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp).clip(CircleShape)
                .background(Paper.copy(alpha = 0.9f)).padding(horizontal = 18.dp, vertical = 9.dp)
        ) { Label(detail, 13.sp, maxLines = 1) }
        Box(
            Modifier.align(Alignment.BottomStart).fillMaxWidth(fraction).height(4.dp)
                .background(Brush.horizontalGradient(listOf(Color(0xFFFF5A36), Color(0xFFFFB067))))
        )
    }
}

@Composable
private fun Compare(vm: AppViewModel, item: HistoryItem, original: android.graphics.Bitmap) {
    val context = LocalContext.current
    val split = remember(item.id) { Animatable(1f) }
    var dragged by remember(item.id) { mutableStateOf<Float?>(null) }
    var zoom by remember(item.id) { mutableStateOf(1f) }
    var pan by remember(item.id) { mutableStateOf(Offset.Zero) }
    var lastTap by remember(item.id) { mutableStateOf(0L) }
    LaunchedEffect(item.id) {
        split.animateTo(0f, tween(1100, delayMillis = 200, easing = FastOutSlowInEasing))
        split.animateTo(0.5f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow))
    }
    val before = remember(original) { original.asImageBitmap() }
    val request = remember(item.id) {
        ImageRequest.Builder(context).data(vm.historyStore.result(item)).size(4096).precision(Precision.INEXACT).build()
    }
    Box(
        Modifier.fillMaxSize().pointerInput(item.id) {
            fun limit(value: Offset) = Offset(
                value.x.coerceIn(-size.width * (zoom - 1f) / 2f, size.width * (zoom - 1f) / 2f),
                value.y.coerceIn(-size.height * (zoom - 1f) / 2f, size.height * (zoom - 1f) / 2f)
            )
            awaitEachGesture {
                val down = awaitFirstDown()
                val at = dragged ?: split.value
                val onHandle = kotlin.math.abs(down.position.x - at * size.width) < 32.dp.toPx()
                var moved = false
                var pinched = false
                do {
                    val event = awaitPointerEvent()
                    if ((event.changes.firstOrNull { it.id == down.id }?.position?.minus(down.position))
                            ?.getDistance()?.let { it > viewConfiguration.touchSlop } == true
                    ) moved = true
                    if (event.changes.count { it.pressed } > 1) {
                        pinched = true
                        zoom = (zoom * event.calculateZoom()).coerceIn(1f, 8f)
                        pan = limit(pan + event.calculatePan())
                        event.changes.forEach { it.consume() }
                    } else if (!pinched && moved) {
                        if (onHandle || zoom == 1f) {
                            event.changes.firstOrNull()?.let {
                                dragged = (it.position.x / size.width).coerceIn(0f, 1f)
                            }
                        } else {
                            pan = limit(pan + event.calculatePan())
                        }
                        event.changes.forEach { it.consume() }
                    }
                } while (event.changes.any { it.pressed })
                if (!moved && !pinched) {
                    val now = System.currentTimeMillis()
                    if (now - lastTap < 300) {
                        zoom = if (zoom > 1f) 1f else 3f
                        pan = if (zoom == 1f) Offset.Zero else limit(
                            Offset(size.width / 2f - down.position.x, size.height / 2f - down.position.y) * 2f
                        )
                        lastTap = 0L
                    } else {
                        lastTap = now
                    }
                }
            }
        }
    ) {
        val at = dragged ?: split.value
        val layer = Modifier.fillMaxSize().graphicsLayer {
            scaleX = zoom
            scaleY = zoom
            translationX = pan.x
            translationY = pan.y
        }
        Image(before, null, layer, contentScale = ContentScale.Fit)
        AsyncImage(request, "Enhanced", layer, contentScale = ContentScale.Fit)
        Image(
            before, "Original",
            layer.drawWithContent {
                val edge = (size.width * at - pan.x - size.width / 2f) / zoom + size.width / 2f
                clipRect(right = edge) { this@drawWithContent.drawContent() }
            },
            contentScale = ContentScale.Fit
        )
        Canvas(Modifier.fillMaxSize()) {
            val x = size.width * at
            drawLine(Color.White, Offset(x, 0f), Offset(x, size.height), 2.dp.toPx())
            drawCircle(Color.White, 16.dp.toPx(), Offset(x, center.y))
            val a = 5.dp.toPx()
            for (side in listOf(-1f, 1f)) {
                val tip = x + side * 9.dp.toPx()
                drawLine(Color.Black, Offset(tip, center.y), Offset(tip - side * a, center.y - a), 2.dp.toPx())
                drawLine(Color.Black, Offset(tip, center.y), Offset(tip - side * a, center.y + a), 2.dp.toPx())
            }
        }
        Tag("Before", Modifier.align(Alignment.TopStart))
        Tag(if (zoom > 1f) "After  ${"%.1f".format(zoom)}×" else "After", Modifier.align(Alignment.TopEnd))
    }
}

@Composable
private fun Tag(text: String, modifier: Modifier) {
    Box(
        modifier.padding(12.dp).clip(CircleShape).background(Color(0xA6000000))
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) { Label(text, 11.sp, color = Color.White) }
}
