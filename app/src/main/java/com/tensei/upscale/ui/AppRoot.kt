package com.tensei.upscale.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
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
            Box(Modifier.fillMaxSize()) {
                AppBackground(shift)
                AnimatedContent(
                    targetState = vm.screen,
                    transitionSpec = {
                        val direction = if (targetState == Screen.HOME) -1 else 1
                        val motion = tween<androidx.compose.ui.unit.IntOffset>(380, easing = FastOutSlowInEasing)
                        (slideInHorizontally(motion) { direction * it / 4 } + fadeIn(tween(300))) togetherWith
                            (slideOutHorizontally(motion) { -direction * it / 4 } + fadeOut(tween(180)))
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
                Notice(vm, 104.dp + shift)
                UpdateSheet(vm, navBottom + 16.dp)
            }
        }
    }
}
