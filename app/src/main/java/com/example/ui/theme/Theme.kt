package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class AppColorTheme(val key: String, val labelBn: String, val labelEn: String, val swatch: Color) {
    GREEN("green", "সবুজ", "Green", EmeraldPrimary),
    BLUE("blue", "নীল", "Blue", OceanBluePrimary),
    PURPLE("purple", "বেগুনি", "Purple", RoyalPurplePrimary),
    ORANGE("orange", "কমলা", "Orange", SunsetOrangePrimary),
    PINK("pink", "গোলাপি", "Pink", RosePinkPrimary),
    TEAL("teal", "টিল", "Teal", CoastalTealPrimary);

    companion object {
        fun fromKey(key: String?): AppColorTheme =
            entries.firstOrNull { it.key == key } ?: GREEN
    }
}

private fun buildLightScheme(theme: AppColorTheme): ColorScheme {
    val (primary, container) = when (theme) {
        AppColorTheme.GREEN -> EmeraldPrimary to EmeraldContainer
        AppColorTheme.BLUE -> OceanBluePrimary to OceanBlueContainer
        AppColorTheme.PURPLE -> RoyalPurplePrimary to RoyalPurpleContainer
        AppColorTheme.ORANGE -> SunsetOrangePrimary to SunsetOrangeContainer
        AppColorTheme.PINK -> RosePinkPrimary to RosePinkContainer
        AppColorTheme.TEAL -> CoastalTealPrimary to CoastalTealContainer
    }
    return lightColorScheme(
        primary = primary,
        onPrimary = Color.White,
        primaryContainer = container,
        onPrimaryContainer = InkDark,
        secondary = WarmAmber,
        onSecondary = Color.White,
        secondaryContainer = WarmAmberContainer,
        onSecondaryContainer = InkDark,
        background = WarmCanvasLight,
        onBackground = InkDark,
        surface = CardSurfaceLight,
        onSurface = InkDark,
        surfaceVariant = Color(0xFFECEFE9),
        onSurfaceVariant = InkMuted,
        outline = SoftOutlineLight,
        error = DangerRed,
        onError = Color.White
    )
}

private fun buildDarkScheme(theme: AppColorTheme): ColorScheme {
    val (primary, container) = when (theme) {
        AppColorTheme.GREEN -> EmeraldDarkPrimary to EmeraldDarkContainer
        AppColorTheme.BLUE -> OceanBlueDark to Color(0xFF0A395E)
        AppColorTheme.PURPLE -> RoyalPurpleDark to Color(0xFF42216B)
        AppColorTheme.ORANGE -> SunsetOrangeDark to Color(0xFF6B2405)
        AppColorTheme.PINK -> RosePinkDark to Color(0xFF6C0E37)
        AppColorTheme.TEAL -> CoastalTealDark to Color(0xFF064B46)
    }
    return darkColorScheme(
        primary = primary,
        onPrimary = Color(0xFF072118),
        primaryContainer = container,
        onPrimaryContainer = Color(0xFFEAF6F1),
        secondary = Color(0xFFFBBF24),
        onSecondary = Color(0xFF281A00),
        secondaryContainer = Color(0xFF553800),
        onSecondaryContainer = Color(0xFFFFE5B0),
        background = DarkCanvas,
        onBackground = Color(0xFFE7EFEA),
        surface = DarkSurface,
        onSurface = Color(0xFFE7EFEA),
        surfaceVariant = DarkSurfaceHigh,
        onSurfaceVariant = Color(0xFFACBCB4),
        outline = DarkOutline,
        error = Color(0xFFFF8989),
        onError = Color(0xFF440A0A)
    )
}

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun HossainSobujTheme(
    colorTheme: AppColorTheme = AppColorTheme.GREEN,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val scheme = if (darkTheme) buildDarkScheme(colorTheme) else buildLightScheme(colorTheme)
    MaterialTheme(
        colorScheme = scheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
