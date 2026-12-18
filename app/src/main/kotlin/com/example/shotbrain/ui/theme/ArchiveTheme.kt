package com.example.shotbrain.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

val LocalArchiveColors = staticCompositionLocalOf { LightArchiveColors }
val LocalArchiveTextStyles = staticCompositionLocalOf { ArchiveExtraTypography }
val LocalReducedMotion = staticCompositionLocalOf { false }

object ArchiveThemeTokens {
    val colors: ArchiveColors
        @Composable
        @ReadOnlyComposable
        get() = LocalArchiveColors.current

    val textStyles: ArchiveTextStyles
        @Composable
        @ReadOnlyComposable
        get() = LocalArchiveTextStyles.current

    val reducedMotion: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalReducedMotion.current
}

@Composable
fun ArchiveTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    reducedMotion: Boolean = rememberReducedMotionEnabled(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) ArchiveDarkColorScheme else ArchiveLightColorScheme
    val archiveColors = if (darkTheme) DarkArchiveColors else LightArchiveColors

    CompositionLocalProvider(
        LocalArchiveColors provides archiveColors,
        LocalArchiveTextStyles provides ArchiveExtraTypography,
        LocalReducedMotion provides reducedMotion,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ArchiveTypography,
            content = content,
        )
    }
}
