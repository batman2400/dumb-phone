package com.example.dumbphone.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

val PureBlack = Color(0xFF000000)
val PureWhite = Color(0xFFFFFFFF)

@Immutable
data class MonoPalette(
    val background: Color,
    val surfaceSubtle: Color,
    val foreground: Color,
    val secondary: Color,
    val muted: Color,
    val hairline: Color,
    val alert: Color,
    val isDark: Boolean,
)

val DarkMonoPalette = MonoPalette(
    background = PureBlack,
    surfaceSubtle = Color(0xFF0E0E0E),
    foreground = PureWhite,
    secondary = Color(0xFFE5E5E5),
    muted = Color(0xFF888888),
    hairline = Color(0xFF222222),
    alert = Color(0xFFFF5555),
    isDark = true,
)

val LightMonoPalette = MonoPalette(
    background = PureWhite,
    surfaceSubtle = Color(0xFFF5F5F5),
    foreground = PureBlack,
    secondary = Color(0xFF222222),
    muted = Color(0xFF666666),
    hairline = Color(0xFFE0E0E0),
    alert = Color(0xFFCC2222),
    isDark = false,
)
