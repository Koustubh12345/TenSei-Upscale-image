package com.tensei.upscale.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tensei.upscale.AppViewModel
import com.tensei.upscale.ui.theme.Muted
import com.tensei.upscale.ui.theme.Paper
import com.tensei.upscale.R
import kotlinx.coroutines.delay

@Composable
fun BoxScope.Notice(vm: AppViewModel, top: Dp) {
    val message = vm.notice
    var shown by remember { mutableStateOf("") }
    LaunchedEffect(message) {
        if (message != null) {
            shown = message
            delay(2400)
            vm.notice = null
        }
    }
    AnimatedVisibility(
        message != null,
        Modifier.align(Alignment.TopCenter).padding(top = top, start = 22.dp, end = 22.dp),
        enter = slideInVertically(spring(dampingRatio = 0.7f)) { -it * 2 } + fadeIn(),
        exit = slideOutVertically { -it * 2 } + fadeOut()
    ) {
        Row(
            Modifier.clip(CircleShape).background(Color.Black).padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(painterResource(R.drawable.ic_tensei_star), null, Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Label(shown, 13.sp, color = Color.White)
        }
    }
}

@Composable
fun UpdateSheet(vm: AppViewModel, bottom: Dp) {
    val update = vm.update
    AnimatedVisibility(update != null, enter = fadeIn(), exit = fadeOut()) {
        Box(
            Modifier.fillMaxSize().background(Color(0x99000000))
                .clickable(remember { MutableInteractionSource() }, indication = null) {}
        )
    }
    Box(Modifier.fillMaxSize(), Alignment.BottomCenter) {
        AnimatedVisibility(
            update != null,
            enter = slideInVertically(spring(dampingRatio = 0.8f)) { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut()
        ) {
            val info = update ?: return@AnimatedVisibility
            Column(
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = bottom).fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp)).background(Paper).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(painterResource(R.drawable.ic_tensei_star), null, Modifier.size(40.dp))
                Spacer(Modifier.height(10.dp))
                Label("Version ${info.version} is ready", 19.sp, align = TextAlign.Center)
                Label("${"%.1f".format(info.size / 1048576f)} MB", 12.sp, color = Muted)
                if (info.notes.isNotEmpty()) {
                    Box(Modifier.padding(top = 10.dp).heightIn(max = 130.dp).verticalScroll(rememberScrollState())) {
                        Label(info.notes, 13.sp, bold = false, maxLines = 40)
                    }
                }
                Spacer(Modifier.height(16.dp))
                val progress = vm.downloading
                BlackButton(
                    text = when {
                        progress != null -> "Downloading ${(progress * 100).toInt()}%"
                        vm.downloaded != null -> "Install"
                        else -> "Update now"
                    },
                    fill = progress,
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) { if (progress == null) vm.installUpdate() }
                Box(Modifier.padding(top = 6.dp).bouncy { vm.dismissUpdate() }.padding(10.dp)) {
                    Label("Later", 14.sp, color = Muted)
                }
            }
        }
    }
}
