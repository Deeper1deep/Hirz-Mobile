package com.deeper.hirz.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Hirz surfaces: near-black, one faint green cast at the top of the screen.
val HirzInk = Color(0xFF07090A)
val HirzInkTop = Color(0xFF0A0E0D)
val HirzInkDeep = Color(0xFF060808)
val HirzSurface = Color(0xFF101615)
val HirzSurfaceHigh = Color(0xFF161D1B)

// The only accent. State only: active tab, on switch, granted, successful unlock.
val HirzPrimary = Color(0xFF34D399)
val HirzPrimaryDeep = Color(0xFF0B3B2E)

val HirzText = Color(0xFFECF1EF)
val HirzTextSoft = Color(0xFFCBD7D2)
val HirzTextDim = Color(0xFF8E9B95)
val HirzTextMuted = Color(0xFF6C7974)
val HirzTextFaint = Color(0xFF5F6C67)

val HirzHairline = Color(0x0BFFFFFF)
val HirzWhiteLow = Color(0x14FFFFFF)
val HirzWarning = Color(0xFFF0B429)
val HirzDanger = Color(0xFFE5484D)

// Depth comes from gradient and shadow, never from borders.
val HirzCardBrush = Brush.verticalGradient(
    listOf(Color(0x0FFFFFFF), Color(0x05FFFFFF), Color(0x02FFFFFF)),
)
val HirzButtonBrush = Brush.verticalGradient(
    listOf(Color(0xFFF2F7F4), Color(0xFFDDE6E1)),
)
val HirzSoftButtonBrush = Brush.verticalGradient(
    listOf(Color(0x17FFFFFF), Color(0x09FFFFFF)),
)
val HirzTileBrush = Brush.verticalGradient(
    listOf(Color(0x1AFFFFFF), Color(0x07FFFFFF)),
)
val HirzBackgroundBrush = Brush.verticalGradient(
    listOf(HirzInkTop, HirzInk, HirzInkDeep),
)
val HirzTopGlowBrush = Brush.verticalGradient(
    listOf(Color(0x1A34D399), Color(0x0834D399), Color(0x0034D399)),
)
