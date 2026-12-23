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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.example.domain.model.ThemeMode

@Immutable
data class MoneySemanticColors(
    val income: Color,
    val expense: Color,
    val warning: Color,
    val cardElevated: Color,
    val cardBorder: Color,
    val textSecondary: Color,
    val isDark: Boolean
)

val LocalMoneyColors = staticCompositionLocalOf {
    MoneySemanticColors(
        income = IncomeWhiteDark,
        expense = ExpenseAshDark,
        warning = WarningSilverDark,
        cardElevated = NoirCardElevated,
        cardBorder = NoirDivider,
        textSecondary = TextSecondaryDark,
        isDark = true
    )
}

private val MyMoneyDarkColorScheme = darkColorScheme(
    primary = PureWhiteAccent,
    onPrimary = NoirBackground,
    primaryContainer = NoirContainerDark,
    onPrimaryContainer = TextPrimaryDark,
    secondary = SilverSecondary,
    onSecondary = NoirBackground,
    secondaryContainer = NoirCardElevated,
    onSecondaryContainer = TextPrimaryDark,
    tertiary = WarningSilverDark,
    onTertiary = NoirBackground,
    background = NoirBackground,
    onBackground = TextPrimaryDark,
    surface = NoirCard,
    onSurface = TextPrimaryDark,
    surfaceVariant = NoirCardElevated,
    onSurfaceVariant = TextSecondaryDark,
    outline = NoirDivider,
    outlineVariant = NoirDivider,
    error = SilverSecondary,
    onError = NoirBackground
)

private val MyMoneyLightColorScheme = lightColorScheme(
    primary = InkBlackPrimary,
    onPrimary = PureWhiteCard,
    primaryContainer = InkContainerLight,
    onPrimaryContainer = TextPrimaryLight,
    secondary = CharcoalSecondary,
    onSecondary = PureWhiteCard,
    secondaryContainer = SoftAshCardElevated,
    onSecondaryContainer = TextPrimaryLight,
    tertiary = WarningCharcoalLight,
    onTertiary = PureWhiteCard,
    background = GalleryWhiteBackground,
    onBackground = TextPrimaryLight,
    surface = PureWhiteCard,
    onSurface = TextPrimaryLight,
    surfaceVariant = SoftAshCardElevated,
    onSurfaceVariant = TextSecondaryLight,
    outline = LightDivider,
    outlineVariant = LightDivider,
    error = CharcoalSecondary,
    onError = PureWhiteCard
)

private val MyMoneyShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MyMoneyTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (isDark) MyMoneyDarkColorScheme else MyMoneyLightColorScheme
    val semanticColors = if (isDark) {
        MoneySemanticColors(
            income = IncomeWhiteDark,
            expense = ExpenseAshDark,
            warning = WarningSilverDark,
            cardElevated = NoirCardElevated,
            cardBorder = NoirDivider,
            textSecondary = TextSecondaryDark,
            isDark = true
        )
    } else {
        MoneySemanticColors(
            income = IncomeInkLight,
            expense = ExpenseSlateLight,
            warning = WarningCharcoalLight,
            cardElevated = SoftAshCardElevated,
            cardBorder = LightDivider,
            textSecondary = TextSecondaryLight,
            isDark = false
        )
    }

    val locales = LocalConfiguration.current.locales
    val isKhmer = if (!locales.isEmpty) locales[0].language == "km" else false
    val typography = androidx.compose.runtime.remember(isKhmer) { buildMyMoneyTypography(isKhmer = isKhmer) }

    CompositionLocalProvider(LocalMoneyColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = MyMoneyShapes,
            content = content
        )
    }
}
