package com.example.dumbphone.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.dumbphone.data.preferences.ThemeMode

val LocalMonoPalette = staticCompositionLocalOf { DarkMonoPalette }

object MonoTheme {
    val colors: MonoPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalMonoPalette.current
}

private val MonochromeDarkScheme = darkColorScheme(
    primary = DarkMonoPalette.foreground,
    onPrimary = DarkMonoPalette.background,
    secondary = DarkMonoPalette.secondary,
    onSecondary = DarkMonoPalette.background,
    tertiary = DarkMonoPalette.muted,
    onTertiary = DarkMonoPalette.background,
    background = DarkMonoPalette.background,
    onBackground = DarkMonoPalette.foreground,
    surface = DarkMonoPalette.background,
    onSurface = DarkMonoPalette.foreground,
    surfaceVariant = DarkMonoPalette.background,
    onSurfaceVariant = DarkMonoPalette.muted,
    outline = DarkMonoPalette.hairline,
    outlineVariant = DarkMonoPalette.hairline,
    error = DarkMonoPalette.alert,
    onError = DarkMonoPalette.background,
)

private val MonochromeLightScheme = lightColorScheme(
    primary = LightMonoPalette.foreground,
    onPrimary = LightMonoPalette.background,
    secondary = LightMonoPalette.secondary,
    onSecondary = LightMonoPalette.background,
    tertiary = LightMonoPalette.muted,
    onTertiary = LightMonoPalette.background,
    background = LightMonoPalette.background,
    onBackground = LightMonoPalette.foreground,
    surface = LightMonoPalette.background,
    onSurface = LightMonoPalette.foreground,
    surfaceVariant = LightMonoPalette.background,
    onSurfaceVariant = LightMonoPalette.muted,
    outline = LightMonoPalette.hairline,
    outlineVariant = LightMonoPalette.hairline,
    error = LightMonoPalette.alert,
    onError = LightMonoPalette.background,
)

@Composable
fun DumbPhoneTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val targetPalette = if (isDark) DarkMonoPalette else LightMonoPalette
    val colorSpec = tween<androidx.compose.ui.graphics.Color>(
        durationMillis = MonoMotion.DurationCalm,
        easing = MonoMotion.EaseInOut,
    )
    val background by animateColorAsState(targetPalette.background, colorSpec, label = "bg")
    val surfaceSubtle by animateColorAsState(targetPalette.surfaceSubtle, colorSpec, label = "surfaceSubtle")
    val foreground by animateColorAsState(targetPalette.foreground, colorSpec, label = "fg")
    val secondary by animateColorAsState(targetPalette.secondary, colorSpec, label = "secondary")
    val muted by animateColorAsState(targetPalette.muted, colorSpec, label = "muted")
    val hairline by animateColorAsState(targetPalette.hairline, colorSpec, label = "hairline")
    val alert by animateColorAsState(targetPalette.alert, colorSpec, label = "alert")

    val palette = MonoPalette(
        background = background,
        surfaceSubtle = surfaceSubtle,
        foreground = foreground,
        secondary = secondary,
        muted = muted,
        hairline = hairline,
        alert = alert,
        isDark = isDark,
    )
    val colorScheme = if (isDark) MonochromeDarkScheme else MonochromeLightScheme

    CompositionLocalProvider(LocalMonoPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DumbPhoneTypography,
            content = content,
        )
    }
}
