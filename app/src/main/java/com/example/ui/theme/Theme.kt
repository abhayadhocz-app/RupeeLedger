package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.local.ThemeMode

@Immutable
data class RupeeSemanticColors(
    val income: Color,
    val expense: Color,
    val transfer: Color,
    val creditCard: Color,
    val warning: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val cardBorder: Color
)

val LocalRupeeColors = staticCompositionLocalOf {
    RupeeSemanticColors(
        income = IncomeGreenLight,
        expense = ExpenseRedLight,
        transfer = TransferBlueLight,
        creditCard = GoldAccent,
        warning = WarningAmberLight,
        heroStart = EmeraldPrimary,
        heroEnd = EmeraldVibrant,
        cardBorder = LightOutline
    )
}

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = EmeraldPrimary,
    secondary = GoldAccent,
    onSecondary = Color.White,
    secondaryContainer = GoldContainerLight,
    onSecondaryContainer = Color(0xFF472C00),
    tertiary = TransferBlueLight,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    error = ExpenseRedLight,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldBright,
    onPrimary = Color(0xFF04261F),
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = EmeraldBright,
    secondary = GoldLight,
    onSecondary = Color(0xFF2D1D00),
    secondaryContainer = GoldContainerDark,
    onSecondaryContainer = GoldLight,
    tertiary = TransferBlueDark,
    onTertiary = Color(0xFF002438),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    error = ExpenseRedDark,
    onError = Color(0xFF3F0B0B)
)

@Composable
fun RupeeLedgerTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme
    val semanticColors = if (isDark) {
        RupeeSemanticColors(
            income = IncomeGreenDark,
            expense = ExpenseRedDark,
            transfer = TransferBlueDark,
            creditCard = GoldLight,
            warning = WarningAmberDark,
            heroStart = Color(0xFF0A3A31),
            heroEnd = Color(0xFF115E4E),
            cardBorder = DarkOutline
        )
    } else {
        RupeeSemanticColors(
            income = IncomeGreenLight,
            expense = ExpenseRedLight,
            transfer = TransferBlueLight,
            creditCard = GoldAccent,
            warning = WarningAmberLight,
            heroStart = Color(0xFF083D34),
            heroEnd = Color(0xFF0E6A58),
            cardBorder = LightOutline
        )
    }

    CompositionLocalProvider(LocalRupeeColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
