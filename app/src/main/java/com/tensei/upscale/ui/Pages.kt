package com.tensei.upscale.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.tensei.upscale.AppViewModel
import com.tensei.upscale.ui.theme.Ink
import com.tensei.upscale.ui.theme.Muted
import com.tensei.upscale.ui.theme.Paper
import com.tensei.upscale.R
import com.tensei.upscale.data.HistoryItem
import com.tensei.upscale.data.SaveFormat
import com.tensei.upscale.data.ThemeMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun Page(
    title: String, vm: AppViewModel, shift: Dp, navBottom: Dp,
    action: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    Column(Modifier.fillMaxSize().padding(top = 52.dp + shift, start = 22.dp, end = 22.dp)) {
        Row(Modifier.fillMaxWidth().height(42.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundIcon(R.drawable.ic_back, "Back") { vm.back() }
            Label(title, 22.sp, Modifier.weight(1f).padding(start = 14.dp), color = Color.White, maxLines = 1)
            action()
        }
        Spacer(Modifier.height(20.dp))
        Column(Modifier.weight(1f).fillMaxWidth().padding(bottom = navBottom + 8.dp), content = content)
    }
}

@Composable
private fun Appear(index: Int, content: @Composable () -> Unit) {
    val amount = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        amount.animateTo(1f, tween(420, delayMillis = 45 * index.coerceAtMost(8), easing = FastOutSlowInEasing))
    }
    Box(Modifier.graphicsLayer {
        alpha = amount.value
        translationY = (1f - amount.value) * 36.dp.toPx()
    }) { content() }
}

@Composable
fun HistoryScreen(vm: AppViewModel, shift: Dp, navBottom: Dp) {
    val save = rememberSaver(vm)
    var confirmClear by remember { mutableStateOf(false) }
    Page("History", vm, shift, navBottom, action = {
        if (vm.history.isNotEmpty()) {
            Box(
                Modifier.height(36.dp).bouncy {
                    if (confirmClear) vm.clearHistory()
                    confirmClear = !confirmClear
                }.clip(CircleShape).background(if (confirmClear) Ink else Paper)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Label(if (confirmClear) "Tap to confirm" else "Clear all", 12.sp,
                    color = if (confirmClear) Paper else Ink)
            }
        }
    }) {
        if (vm.history.isEmpty()) {
            Appear(0) {
                Box(Modifier.fillMaxWidth().height(200.dp).glass(), Alignment.Center) {
                    Label("Nothing here yet.\nEnhanced photos will show up here.", 15.sp, align = TextAlign.Center)
                }
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(vm.history, key = { _, item -> item.id }) { index, item ->
                Appear(index) { HistoryRow(vm, item, save) }
            }
        }
    }
}

@Composable
private fun HistoryRow(vm: AppViewModel, item: HistoryItem, save: (HistoryItem) -> Unit) {
    val date = remember(item.id) { SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(Date(item.id)) }
    Row(
        Modifier.fillMaxWidth().bouncy { vm.open(item) }.glass().padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            vm.historyStore.before(item), null,
            Modifier.size(76.dp).clip(RoundedCornerShape(14.dp)), contentScale = ContentScale.Crop
        )
        Column(Modifier.weight(1f).padding(horizontal = 12.dp), Arrangement.spacedBy(3.dp)) {
            Label("${item.width}×${item.height}", 15.sp, maxLines = 1)
            Label(item.label, 12.sp, bold = false, maxLines = 1)
            Label(date, 12.sp, color = Muted, bold = false, maxLines = 1)
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            RoundIcon(R.drawable.ic_download, "Save") { save(item) }
            RoundIcon(R.drawable.ic_trash, "Delete") { vm.delete(item) }
        }
    }
}

@Composable
fun SettingsScreen(vm: AppViewModel, shift: Dp, navBottom: Dp) {
    val s = vm.settings
    Page("Settings", vm, shift, navBottom) {
        Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
            Appear(0) {
                Section("Theme", "System follows your phone's setting.") {
                    Segmented(ThemeMode.values().toList(), s.theme, { it.label }, Modifier.fillMaxWidth()) {
                        vm.update(s.copy(theme = it))
                    }
                }
            }
            Appear(0) {
                Section("File format", "Auto uses PNG only for pictures with transparency.") {
                    Segmented(SaveFormat.values().toList(), s.format, { it.label }, Modifier.fillMaxWidth()) {
                        vm.update(s.copy(format = it))
                    }
                }
            }
            Appear(1) {
                Box(Modifier.fillMaxWidth().glass().padding(horizontal = 18.dp, vertical = 8.dp)) {
                    Column {
                        Toggle("Save to gallery automatically", s.autoSave) { vm.update(s.copy(autoSave = it)) }
                        Toggle("Vibration on tap", s.haptics) { vm.update(s.copy(haptics = it)) }
                    }
                }
            }
            Appear(2) {
                Section("About", "Size and color are chosen automatically. Upscaling uses TenSeiNet, our own small model, fully on your phone.") {}
            }
            Appear(3) {
                Row(Modifier.fillMaxWidth().glass().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Label("Updates", 15.sp)
                        Label("Version ${com.tensei.upscale.BuildConfig.VERSION_NAME}", 12.sp, color = Muted, bold = false)
                    }
                    Box(
                        Modifier.bouncy { vm.checkForUpdate(manual = true) }.clip(CircleShape)
                            .background(Ink).padding(horizontal = 18.dp, vertical = 10.dp)
                    ) { Label("Check", 13.sp, color = Paper) }
                }
            }
            Appear(4) { Developer() }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun Developer() {
    val links = LocalUriHandler.current
    var open by rememberSaveable { mutableStateOf(false) }
    val turn by animateFloatAsState(if (open) 180f else 0f, tween(300), label = "chevron")
    Column(Modifier.fillMaxWidth().glass().padding(16.dp)) {
        Row(
            Modifier.fillMaxWidth().bouncy { open = !open },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Label("Developer", 15.sp, Modifier.weight(1f))
            Image(
                painterResource(R.drawable.ic_chevron), if (open) "Hide" else "Show",
                Modifier.size(22.dp).graphicsLayer { rotationZ = turn },
                colorFilter = ColorFilter.tint(Ink)
            )
        }
        AnimatedVisibility(open) {
            Column(Modifier.padding(top = 12.dp), Arrangement.spacedBy(10.dp)) {
                LinkRow(R.drawable.ic_code, "Koustubh Gaikwad", "GitHub profile") {
                    links.openUri("https://github.com/Koustubh12345")
                }
                LinkRow(R.drawable.ic_send, "Telegram", "t.me/TenseiMods") {
                    links.openUri("https://t.me/TenseiMods")
                }
            }
        }
    }
}

@Composable
private fun LinkRow(icon: Int, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().bouncy(onClick = onClick).clip(RoundedCornerShape(18.dp))
            .background(Paper).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(Ink), Alignment.Center) {
            Image(painterResource(icon), null, Modifier.size(20.dp), colorFilter = ColorFilter.tint(Paper))
        }
        Column(Modifier.padding(start = 12.dp)) {
            Label(title, 14.sp, maxLines = 1)
            Label(subtitle, 12.sp, color = Muted, bold = false, maxLines = 1)
        }
    }
}

@Composable
private fun Section(title: String, hint: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().glass().padding(16.dp), Arrangement.spacedBy(8.dp)) {
        Label(title, 15.sp)
        Label(hint, 12.sp, color = Muted, bold = false, maxLines = 3)
        content()
    }
}

@Composable
private fun Toggle(title: String, on: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Label(title, 14.sp, Modifier.weight(1f))
        Switch(
            on, change,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Paper, checkedTrackColor = Ink,
                uncheckedThumbColor = Ink, uncheckedTrackColor = Paper,
                uncheckedBorderColor = Ink
            )
        )
    }
}

@Composable
fun ViewerScreen(vm: AppViewModel, shift: Dp, navBottom: Dp) {
    val item = vm.viewing ?: return
    val context = androidx.compose.ui.platform.LocalContext.current
    val save = rememberSaver(vm)
    var zoom by remember { mutableStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var original by remember { mutableStateOf(false) }
    val transform = rememberTransformableState { zoomChange, panChange, _ ->
        zoom = (zoom * zoomChange).coerceIn(1f, 8f)
        pan = if (zoom == 1f) Offset.Zero else pan + panChange
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF0B0B0D))) {
        Box(
            Modifier.fillMaxSize()
                .pointerInput(item.id) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        val start = System.currentTimeMillis()
                        do {
                            val event = awaitPointerEvent()
                            val moved = event.changes.any {
                                (it.position - it.previousPosition).getDistance() > 4f
                            }
                            if (event.changes.size == 1 && !moved && System.currentTimeMillis() - start > 250) {
                                original = true
                            }
                        } while (event.changes.any { it.pressed })
                        original = false
                    }
                }
                .transformable(transform)
                .graphicsLayer { scaleX = zoom; scaleY = zoom; translationX = pan.x; translationY = pan.y }
        ) {
            val file = if (original) vm.historyStore.before(item) else vm.historyStore.result(item)
            val request = remember(file) {
                ImageRequest.Builder(context).data(file).size(4096).precision(Precision.INEXACT).build()
            }
            AsyncImage(request, "Picture", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 52.dp + shift, start = 22.dp, end = 22.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoundIcon(R.drawable.ic_back, "Back") { vm.back() }
            Spacer(Modifier.weight(1f))
            RoundIcon(R.drawable.ic_share, "Share") { share(context, vm, item) }
            Spacer(Modifier.width(10.dp))
            RoundIcon(R.drawable.ic_download, "Save") { save(item) }
        }
        Label(
            if (original) "Original" else "Pinch to zoom  ·  hold to see the original",
            13.sp,
            Modifier.align(Alignment.BottomCenter).padding(bottom = navBottom + 24.dp),
            color = Color.White
        )
    }
}
