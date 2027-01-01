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

@Composable
fun AppRoot(vm: AppViewModel) {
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
