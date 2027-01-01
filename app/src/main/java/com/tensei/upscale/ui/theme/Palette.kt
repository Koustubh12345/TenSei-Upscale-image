package com.tensei.upscale.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

object Palette {
    var dark by mutableStateOf(false)
}

val Ink: Color get() = if (Palette.dark) Color(0xFFF2F2F4) else Color.Black
val Paper: Color get() = if (Palette.dark) Color(0xFF232328) else Color.White
val Muted: Color get() = if (Palette.dark) Color(0xFFA6A6AE) else Color(0xFF5E5E5E)
val Glass: Color get() = if (Palette.dark) Color(0xCC1C1C21) else Color(0xB3FFFFFF)
