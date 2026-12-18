package com.example.shotbrain.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Light palette ("Бумажная картотека")
private val PaperCanvas = Color(0xFFF6F7F8)
private val PaperSurface = Color(0xFFFFFFFF)
private val PaperSurfaceMuted = Color(0xFFECEFF2)
private val PaperSurfaceHighest = Color(0xFFE3E7EC)
private val PaperInk = Color(0xFF14181D)
private val PaperInkSecondary = Color(0xFF525B66)
private val PaperBorder = Color(0xFFD5DCE4)
private val PaperBorderSubtle = Color(0xFFE4E8EE)

private val ArchivalBlueLight = Color(0xFF1B4AD1)
private val OnArchivalBlueLight = Color(0xFFFFFFFF)
private val ArchivalBlueContainerLight = Color(0xFFE6EEFF)
private val OnArchivalBlueContainerLight = Color(0xFF123499)

private val DangerLight = Color(0xFFC9322B)
private val OnDangerLight = Color(0xFFFFFFFF)
private val DangerContainerLight = Color(0xFFFDECEB)
private val OnDangerContainerLight = Color(0xFF8C1D18)

private val PinBrassLight = Color(0xFF8C5A00)
private val PinBrassContainerLight = Color(0xFFFBF1DB)

// Dark palette ("Просмотровый стол")
private val DarkroomCanvas = Color(0xFF101317)
private val DarkroomSurface = Color(0xFF181C22)
private val DarkroomSurfaceElevated = Color(0xFF222831)
private val DarkroomSurfaceHighest = Color(0xFF2B323D)
private val DarkroomInk = Color(0xFFE8ECF0)
private val DarkroomInkSecondary = Color(0xFF9AA4B2)
private val DarkroomBorder = Color(0xFF333B47)
private val DarkroomBorderSubtle = Color(0xFF232933)

private val ArchivalBlueDark = Color(0xFF7AA2FF)
private val OnArchivalBlueDark = Color(0xFF0A1A42)
private val ArchivalBlueContainerDark = Color(0xFF1C2E57)
private val OnArchivalBlueContainerDark = Color(0xFFD5E2FF)

private val DangerDark = Color(0xFFFF7A73)
private val OnDangerDark = Color(0xFF450B08)
private val DangerContainerDark = Color(0xFF4D1A17)
private val OnDangerContainerDark = Color(0xFFFFDAD6)

private val PinBrassDark = Color(0xFFE5B55C)
private val PinBrassContainerDark = Color(0xFF332815)

@Immutable
data class ArchiveColors(
    val imageHairline: Color,
    val snippetBackground: Color,
    val snippetHighlightBackground: Color,
    val snippetHighlightText: Color,
    val pinIcon: Color,
    val pinContainer: Color,
    val borderSubtle: Color,
    val scrimStrong: Color,
)

val LightArchiveColors = ArchiveColors(
    imageHairline = Color.Black.copy(alpha = 0.10f),
    snippetBackground = PaperSurface,
    snippetHighlightBackground = ArchivalBlueContainerLight,
    snippetHighlightText = OnArchivalBlueContainerLight,
    pinIcon = PinBrassLight,
    pinContainer = PinBrassContainerLight,
    borderSubtle = PaperBorderSubtle,
    scrimStrong = Color(0xCC14181D),
)

val DarkArchiveColors = ArchiveColors(
    imageHairline = Color.White.copy(alpha = 0.10f),
    snippetBackground = DarkroomSurface,
    snippetHighlightBackground = ArchivalBlueContainerDark,
    snippetHighlightText = OnArchivalBlueContainerDark,
    pinIcon = PinBrassDark,
    pinContainer = PinBrassContainerDark,
    borderSubtle = DarkroomBorderSubtle,
    scrimStrong = Color(0xD90A0D10),
)

val ArchiveLightColorScheme = lightColorScheme(
    primary = ArchivalBlueLight,
    onPrimary = OnArchivalBlueLight,
    primaryContainer = ArchivalBlueContainerLight,
    onPrimaryContainer = OnArchivalBlueContainerLight,
    secondary = PaperInkSecondary,
    onSecondary = Color.White,
    secondaryContainer = PaperSurfaceMuted,
    onSecondaryContainer = PaperInk,
    tertiary = PinBrassLight,
    onTertiary = Color.White,
    tertiaryContainer = PinBrassContainerLight,
    onTertiaryContainer = PinBrassLight,
    background = PaperCanvas,
    onBackground = PaperInk,
    surface = PaperSurface,
    onSurface = PaperInk,
    surfaceVariant = PaperSurfaceMuted,
    onSurfaceVariant = PaperInkSecondary,
    surfaceContainerLowest = PaperSurface,
    surfaceContainerLow = PaperCanvas,
    surfaceContainer = PaperSurfaceMuted,
    surfaceContainerHigh = PaperSurfaceHighest,
    surfaceContainerHighest = PaperSurfaceHighest,
    outline = PaperBorder,
    outlineVariant = PaperBorderSubtle,
    error = DangerLight,
    onError = OnDangerLight,
    errorContainer = DangerContainerLight,
    onErrorContainer = OnDangerContainerLight,
)

val ArchiveDarkColorScheme = darkColorScheme(
    primary = ArchivalBlueDark,
    onPrimary = OnArchivalBlueDark,
    primaryContainer = ArchivalBlueContainerDark,
    onPrimaryContainer = OnArchivalBlueContainerDark,
    secondary = DarkroomInkSecondary,
    onSecondary = DarkroomCanvas,
    secondaryContainer = DarkroomSurfaceElevated,
    onSecondaryContainer = DarkroomInk,
    tertiary = PinBrassDark,
    onTertiary = DarkroomCanvas,
    tertiaryContainer = PinBrassContainerDark,
    onTertiaryContainer = PinBrassDark,
    background = DarkroomCanvas,
    onBackground = DarkroomInk,
    surface = DarkroomSurface,
    onSurface = DarkroomInk,
    surfaceVariant = DarkroomSurfaceElevated,
    onSurfaceVariant = DarkroomInkSecondary,
    surfaceContainerLowest = DarkroomCanvas,
    surfaceContainerLow = DarkroomSurface,
    surfaceContainer = DarkroomSurfaceElevated,
    surfaceContainerHigh = DarkroomSurfaceHighest,
    surfaceContainerHighest = DarkroomSurfaceHighest,
    outline = DarkroomBorder,
    outlineVariant = DarkroomBorderSubtle,
    error = DangerDark,
    onError = OnDangerDark,
    errorContainer = DangerContainerDark,
    onErrorContainer = OnDangerContainerDark,
)
