package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class DulceriaExtendedColors(
    val gridLine: Color,
    val gridHeaderBg: Color,
    val zebraEven: Color,
    val zebraOdd: Color,
    val successText: Color,
    val successBg: Color,
    val specialPriceText: Color,
    val specialPriceBg: Color,
    val dangerText: Color,
    val dangerBg: Color
)

val LocalDulceriaColors = staticCompositionLocalOf {
    DulceriaExtendedColors(
        gridLine = GridHairline,
        gridHeaderBg = GridHeaderBg,
        zebraEven = PaperWhite,
        zebraOdd = ToastedCream,
        successText = PistachioMint,
        successBg = PistachioSoft,
        specialPriceText = HoneyAmber,
        specialPriceBg = HoneySoft,
        dangerText = BerryCherry,
        dangerBg = BerrySoft
    )
}

private val LightColorScheme = lightColorScheme(
    primary = CaramelPrimary,
    onPrimary = PaperWhite,
    primaryContainer = CaramelSoft,
    onPrimaryContainer = CaramelDark,
    secondary = HoneyAmber,
    onSecondary = PaperWhite,
    secondaryContainer = HoneySoft,
    onSecondaryContainer = CocoaInk,
    tertiary = PistachioMint,
    onTertiary = PaperWhite,
    tertiaryContainer = PistachioSoft,
    onTertiaryContainer = CocoaInk,
    background = CreamBg,
    onBackground = CocoaInk,
    surface = PaperWhite,
    onSurface = CocoaInk,
    surfaceVariant = ToastedCream,
    onSurfaceVariant = CocoaSecondary,
    surfaceContainerLowest = PaperWhite,
    surfaceContainerLow = CreamBg,
    surfaceContainer = ToastedCream,
    surfaceContainerHigh = DeepCream,
    outline = CinnamonMuted,
    outlineVariant = GridHairline,
    error = BerryCherry,
    onError = PaperWhite,
    errorContainer = BerrySoft,
    onErrorContainer = BerryCherry
)

private val DarkColorScheme = darkColorScheme(
    primary = CaramelLight,
    onPrimary = EspressoBg,
    primaryContainer = CaramelDark,
    onPrimaryContainer = CaramelSoft,
    secondary = HoneyAmber,
    onSecondary = EspressoBg,
    secondaryContainer = Color(0xFF4A3112),
    onSecondaryContainer = HoneySoft,
    tertiary = Color(0xFF7ED4A0),
    onTertiary = EspressoBg,
    tertiaryContainer = Color(0xFF1B472D),
    onTertiaryContainer = PistachioSoft,
    background = EspressoBg,
    onBackground = CreamInk,
    surface = EspressoSurface,
    onSurface = CreamInk,
    surfaceVariant = EspressoElevated,
    onSurfaceVariant = CreamSecondary,
    surfaceContainerLowest = EspressoBg,
    surfaceContainerLow = EspressoSurface,
    surfaceContainer = EspressoElevated,
    surfaceContainerHigh = Color(0xFF422D21),
    outline = CreamSecondary,
    outlineVariant = EspressoBorder,
    error = Color(0xFFFF8A93),
    onError = EspressoBg,
    errorContainer = Color(0xFF5C1820),
    onErrorContainer = BerrySoft
)

val DulceriaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun DulceriaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) {
        DulceriaExtendedColors(
            gridLine = EspressoBorder,
            gridHeaderBg = Color(0xFF3E291D),
            zebraEven = EspressoSurface,
            zebraOdd = EspressoElevated,
            successText = Color(0xFF7ED4A0),
            successBg = Color(0xFF1B472D),
            specialPriceText = Color(0xFFFFCA7A),
            specialPriceBg = Color(0xFF4A3112),
            dangerText = Color(0xFFFF8A93),
            dangerBg = Color(0xFF5C1820)
        )
    } else {
        DulceriaExtendedColors(
            gridLine = GridHairline,
            gridHeaderBg = GridHeaderBg,
            zebraEven = PaperWhite,
            zebraOdd = ToastedCream,
            successText = PistachioMint,
            successBg = PistachioSoft,
            specialPriceText = HoneyAmber,
            specialPriceBg = HoneySoft,
            dangerText = BerryCherry,
            dangerBg = BerrySoft
        )
    }

    CompositionLocalProvider(LocalDulceriaColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DulceriaTypography,
            shapes = DulceriaShapes,
            content = content
        )
    }
}
