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
import com.example.model.AppThemeKey
import com.example.model.BanglaFontOption
import com.example.model.DarkModePreference

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private fun lightSchemeFor(key: AppThemeKey): ColorScheme = when (key) {
    AppThemeKey.EMERALD -> lightColorScheme(
        primary = EmeraldPrimary,
        onPrimary = EmeraldOnPrimary,
        primaryContainer = EmeraldPrimaryContainer,
        onPrimaryContainer = EmeraldOnPrimaryContainer,
        secondary = EmeraldSecondary,
        onSecondary = EmeraldOnSecondary,
        secondaryContainer = EmeraldSecondaryContainer,
        onSecondaryContainer = EmeraldOnSecondaryContainer,
        tertiary = EmeraldTertiary,
        background = EmeraldBackground,
        onBackground = Color(0xFF171D1B),
        surface = EmeraldSurface,
        onSurface = Color(0xFF171D1B),
        surfaceVariant = EmeraldSurfaceVariant,
        onSurfaceVariant = Color(0xFF424945),
        outline = EmeraldOutline
    )

    AppThemeKey.INDIGO -> lightColorScheme(
        primary = IndigoPrimary,
        onPrimary = Color.White,
        primaryContainer = IndigoPrimaryContainer,
        onPrimaryContainer = IndigoOnPrimaryContainer,
        secondary = IndigoSecondary,
        onSecondary = Color.White,
        secondaryContainer = IndigoSecondaryContainer,
        onSecondaryContainer = Color(0xFF2D1600),
        background = IndigoBackground,
        onBackground = Color(0xFF151923),
        surface = Color.White,
        onSurface = Color(0xFF151923),
        surfaceVariant = IndigoSurfaceVariant,
        onSurfaceVariant = Color(0xFF434957),
        outline = Color(0xFF747B8C)
    )

    AppThemeKey.TERRACOTTA -> lightColorScheme(
        primary = TerracottaPrimary,
        onPrimary = Color.White,
        primaryContainer = TerracottaPrimaryContainer,
        onPrimaryContainer = TerracottaOnPrimaryContainer,
        secondary = TerracottaSecondary,
        onSecondary = Color.White,
        secondaryContainer = TerracottaSecondaryContainer,
        onSecondaryContainer = Color(0xFF00211B),
        background = TerracottaBackground,
        onBackground = Color(0xFF211819),
        surface = Color.White,
        onSurface = Color(0xFF211819),
        surfaceVariant = TerracottaSurfaceVariant,
        onSurfaceVariant = Color(0xFF524344),
        outline = Color(0xFF837273)
    )

    AppThemeKey.VIOLET -> lightColorScheme(
        primary = VioletPrimary,
        onPrimary = Color.White,
        primaryContainer = VioletPrimaryContainer,
        onPrimaryContainer = VioletOnPrimaryContainer,
        secondary = VioletSecondary,
        onSecondary = Color.White,
        secondaryContainer = VioletSecondaryContainer,
        onSecondaryContainer = Color(0xFF00201D),
        background = VioletBackground,
        onBackground = Color(0xFF1A1724),
        surface = Color.White,
        onSurface = Color(0xFF1A1724),
        surfaceVariant = VioletSurfaceVariant,
        onSurfaceVariant = Color(0xFF484355),
        outline = Color(0xFF797388)
    )
}

private fun darkSchemeFor(key: AppThemeKey): ColorScheme = when (key) {
    AppThemeKey.EMERALD -> darkColorScheme(
        primary = EmeraldDarkPrimary,
        onPrimary = EmeraldDarkOnPrimary,
        primaryContainer = EmeraldDarkPrimaryContainer,
        onPrimaryContainer = EmeraldPrimaryContainer,
        secondary = Color(0xFFEFC173),
        onSecondary = Color(0xFF432C00),
        secondaryContainer = Color(0xFF604100),
        background = EmeraldDarkBackground,
        onBackground = Color(0xFFE2EAE6),
        surface = EmeraldDarkSurface,
        onSurface = Color(0xFFE2EAE6),
        surfaceVariant = EmeraldDarkSurfaceVariant,
        onSurfaceVariant = Color(0xFFBDC8C3)
    )

    AppThemeKey.INDIGO -> darkColorScheme(
        primary = IndigoDarkPrimary,
        onPrimary = Color(0xFF002D6C),
        primaryContainer = IndigoDarkPrimaryContainer,
        onPrimaryContainer = IndigoPrimaryContainer,
        secondary = Color(0xFFFFB878),
        onSecondary = Color(0xFF4A2600),
        background = IndigoDarkBackground,
        onBackground = Color(0xFFE4E8F2),
        surface = IndigoDarkSurface,
        onSurface = Color(0xFFE4E8F2),
        surfaceVariant = Color(0xFF282F40),
        onSurfaceVariant = Color(0xFFC1C7D7)
    )

    AppThemeKey.TERRACOTTA -> darkColorScheme(
        primary = TerracottaDarkPrimary,
        onPrimary = Color(0xFF560A18),
        primaryContainer = TerracottaDarkPrimaryContainer,
        onPrimaryContainer = TerracottaPrimaryContainer,
        secondary = Color(0xFF8CD5C6),
        onSecondary = Color(0xFF003730),
        background = TerracottaDarkBackground,
        onBackground = Color(0xFFF3E4E5),
        surface = TerracottaDarkSurface,
        onSurface = Color(0xFFF3E4E5),
        surfaceVariant = Color(0xFF3A292B),
        onSurfaceVariant = Color(0xFFD6C2C4)
    )

    AppThemeKey.VIOLET -> darkColorScheme(
        primary = VioletDarkPrimary,
        onPrimary = Color(0xFF2E086B),
        primaryContainer = VioletDarkPrimaryContainer,
        onPrimaryContainer = VioletPrimaryContainer,
        secondary = Color(0xFF7DE0D6),
        onSecondary = Color(0xFF003733),
        background = VioletDarkBackground,
        onBackground = Color(0xFFEAE5F5),
        surface = VioletDarkSurface,
        onSurface = Color(0xFFEAE5F5),
        surfaceVariant = Color(0xFF2D283E),
        onSurfaceVariant = Color(0xFFC9C2D8)
    )
}

@Composable
fun ProshnoMakerTheme(
    themeKey: AppThemeKey = AppThemeKey.EMERALD,
    darkModePreference: DarkModePreference = DarkModePreference.SYSTEM,
    fontOption: BanglaFontOption = BanglaFontOption.HIND_SILIGURI,
    content: @Composable () -> Unit
) {
    val isDark = when (darkModePreference) {
        DarkModePreference.SYSTEM -> isSystemInDarkTheme()
        DarkModePreference.LIGHT -> false
        DarkModePreference.DARK -> true
    }
    val colorScheme = if (isDark) darkSchemeFor(themeKey) else lightSchemeFor(themeKey)

    MaterialTheme(
        colorScheme = colorScheme,
        typography = buildAppTypography(fontOption.composeFamily()),
        shapes = AppShapes,
        content = content
    )
}
