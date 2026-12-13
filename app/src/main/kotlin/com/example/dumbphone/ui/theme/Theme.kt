package com.example.dumbphone.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val MonochromeColorScheme = darkColorScheme(
    primary = PureWhite,
    onPrimary = PureBlack,
    secondary = SoftWhite,
    onSecondary = PureBlack,
    tertiary = MutedGray,
    onTertiary = PureBlack,
    background = PureBlack,
    onBackground = PureWhite,
    surface = PureBlack,
    onSurface = PureWhite,
    surfaceVariant = PureBlack,
    onSurfaceVariant = MutedGray,
    outline = HairlineGray,
    outlineVariant = HairlineGray,
    error = AlertRed,
    onError = PureBlack,
)

@Composable
fun DumbPhoneTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = MonochromeColorScheme,
        typography = DumbPhoneTypography,
        content = content,
    )
}
