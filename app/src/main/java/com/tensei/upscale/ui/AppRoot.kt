package com.tensei.upscale.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.tensei.upscale.AppViewModel
import com.tensei.upscale.Screen
import com.tensei.upscale.ui.theme.MyApplicationTheme
import com.tensei.upscale.ui.theme.Palette
import com.tensei.upscale.data.ThemeMode
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme

@Composable
fun AppRoot(vm: AppViewModel) {
    val dark = when (vm.settings.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    Palette.dark = dark
    val activity = LocalContext.current as? ComponentActivity
    LaunchedEffect(dark) {
        val clear = android.graphics.Color.TRANSPARENT
        activity?.enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(clear),
            navigationBarStyle = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
        )
    }
    NotificationPermission(vm.busy)
    MyApplicationTheme {
        val widthPx = LocalContext.current.resources.displayMetrics.widthPixels
        CompositionLocalProvider(
            LocalDensity provides Density(widthPx / DESIGN_WIDTH_DP, fontScale = 1f),
            LocalHaptics provides vm.settings.haptics
        ) {
            val density = LocalDensity.current
            val statusTop = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
            val navBottom = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
            val shift = (statusTop - 48.dp).coerceAtLeast(0.dp)

            BackHandler(vm.update != null || vm.screen != Screen.HOME || vm.preview != null) {
                when {
                    vm.update != null -> vm.dismissUpdate()
                    vm.screen != Screen.HOME -> vm.back()
                    vm.busy -> vm.cancel()
                    else -> vm.removePhoto()
                }
            }
            var splash by rememberSaveable { mutableStateOf(true) }
            var revealed by rememberSaveable { mutableStateOf(false) }
            Box(Modifier.fillMaxSize()) {
                AppBackground(shift)
                CompositionLocalProvider(LocalRevealed provides revealed) {
                    AnimatedContent(
                        targetState = vm.screen,
                        transitionSpec = {
                            val direction = if (targetState == Screen.HOME) -1 else 1
                            val motion = spring<androidx.compose.ui.unit.IntOffset>(dampingRatio = 0.82f, stiffness = 320f)
                            (slideInHorizontally(motion) { direction * it / 3 } + fadeIn(tween(280)) +
                                scaleIn(tween(360, easing = FastOutSlowInEasing), 0.94f)) togetherWith
                                (slideOutHorizontally(motion) { -direction * it / 5 } + fadeOut(tween(180)) +
                                    scaleOut(tween(260), 0.96f))
                        },
                        label = "screen"
                    ) { screen ->
                        when (screen) {
                            Screen.HOME -> HomeScreen(vm, shift, navBottom)
                            Screen.HISTORY -> HistoryScreen(vm, shift, navBottom)
                            Screen.SETTINGS -> SettingsScreen(vm, shift, navBottom)
                            Screen.VIEWER -> ViewerScreen(vm, shift, navBottom)
                        }
                    }
                }
                Notice(vm, 104.dp + shift)
                UpdateSheet(vm, navBottom + 16.dp)
                if (splash) Splash(onReveal = { revealed = true }, onDone = { splash = false })
            }
        }
    }
}

@Composable
private fun NotificationPermission(busy: Boolean) {
    val context = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(busy) {
        if (busy && android.os.Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) ask.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }
}
