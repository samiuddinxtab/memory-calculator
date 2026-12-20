package com.example.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.domain.ThemeMode

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightUtilityFg,
    onSecondary = Color.White,
    secondaryContainer = LightOperatorBg,
    onSecondaryContainer = LightOperatorFg,
    tertiary = LightMemoryFg,
    onTertiary = Color.White,
    tertiaryContainer = LightMemoryBg,
    onTertiaryContainer = LightMemoryFg,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightBackground,
    onSurface = LightOnSurface,
    surfaceVariant = LightDigitBg,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightDisplaySurface,
    surfaceContainerLow = LightDisplaySurface,
    surfaceContainer = LightMemoryBg,
    surfaceContainerHigh = LightUtilityBg,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkUtilityFg,
    onSecondary = DarkBackground,
    secondaryContainer = DarkOperatorBg,
    onSecondaryContainer = DarkOperatorFg,
    tertiary = DarkMemoryFg,
    onTertiary = DarkBackground,
    tertiaryContainer = DarkMemoryBg,
    onTertiaryContainer = DarkMemoryFg,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkBackground,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkDigitBg,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkDisplaySurface,
    surfaceContainer = DarkMemoryBg,
    surfaceContainerHigh = DarkUtilityBg,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer
)

/**
 * Semantic key colors for every calculator button category and the memory chip.
 */
@Immutable
data class CalculatorKeyColors(
    val displaySurface: Color,
    val digitContainer: Color,
    val digitContent: Color,
    val operatorContainer: Color,
    val operatorContent: Color,
    val equalsContainer: Color,
    val equalsContent: Color,
    val clearContainer: Color,
    val clearContent: Color,
    val utilityContainer: Color,
    val utilityContent: Color,
    val memoryContainer: Color,
    val memoryContent: Color,
    val memoryActiveContainer: Color,
    val memoryActiveContent: Color,
    val memoryChipContainer: Color,
    val memoryChipContent: Color
)

val LocalCalculatorKeyColors = staticCompositionLocalOf {
    CalculatorKeyColors(
        displaySurface = LightDisplaySurface,
        digitContainer = LightDigitBg,
        digitContent = LightDigitFg,
        operatorContainer = LightOperatorBg,
        operatorContent = LightOperatorFg,
        equalsContainer = LightPrimary,
        equalsContent = LightOnPrimary,
        clearContainer = LightClearBg,
        clearContent = LightClearFg,
        utilityContainer = LightUtilityBg,
        utilityContent = LightUtilityFg,
        memoryContainer = LightMemoryBg,
        memoryContent = LightMemoryFg,
        memoryActiveContainer = LightMemoryActiveBg,
        memoryActiveContent = LightMemoryActiveFg,
        memoryChipContainer = LightMemoryChipBg,
        memoryChipContent = LightMemoryChipFg
    )
}

private val CalculatorShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun CalculatorTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val useAmoled = themeMode == ThemeMode.AMOLED
    val context = LocalContext.current

    val usingDynamic = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val baseScheme: ColorScheme = when {
        usingDynamic -> if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        useDark -> DarkColorScheme
        else -> LightColorScheme
    }

    val colorScheme = if (useAmoled) {
        baseScheme.copy(
            background = AmoledBlack,
            surface = AmoledBlack,
            surfaceContainerLowest = AmoledBlack,
            surfaceContainerLow = AmoledDisplaySurface,
            surfaceContainer = AmoledMemoryBg,
            surfaceContainerHigh = AmoledUtilityBg,
            surfaceVariant = AmoledDigitBg,
            outlineVariant = AmoledOutlineVariant,
            primary = if (usingDynamic) baseScheme.primary else AmoledPrimary,
            onPrimary = if (usingDynamic) baseScheme.onPrimary else AmoledOnPrimary
        )
    } else {
        baseScheme
    }

    val keyColors = if (usingDynamic) {
        CalculatorKeyColors(
            displaySurface = if (useAmoled) AmoledDisplaySurface else if (useDark) colorScheme.surfaceContainerLow else colorScheme.surfaceContainerLowest,
            digitContainer = if (useAmoled) AmoledDigitBg else if (useDark) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerLowest,
            digitContent = colorScheme.onSurface,
            operatorContainer = if (useAmoled) colorScheme.secondaryContainer.copy(alpha = 0.65f) else colorScheme.secondaryContainer,
            operatorContent = colorScheme.onSecondaryContainer,
            equalsContainer = colorScheme.primary,
            equalsContent = colorScheme.onPrimary,
            // Keep Clear unmistakably red-tinted even with Dynamic Color
            clearContainer = if (useAmoled) AmoledClearBg else if (useDark) DarkClearBg else LightClearBg,
            clearContent = if (useAmoled) AmoledClearFg else if (useDark) DarkClearFg else LightClearFg,
            utilityContainer = if (useAmoled) AmoledUtilityBg else colorScheme.surfaceContainerHighest,
            utilityContent = colorScheme.onSurface,
            // Keep Memory in its own distinct tertiary hue under Dynamic Color
            memoryContainer = if (useAmoled) AmoledMemoryBg else colorScheme.tertiaryContainer,
            memoryContent = if (useAmoled) AmoledMemoryFg else colorScheme.onTertiaryContainer,
            memoryActiveContainer = if (useAmoled) AmoledMemoryActiveBg else colorScheme.tertiary,
            memoryActiveContent = if (useAmoled) AmoledMemoryActiveFg else colorScheme.onTertiary,
            memoryChipContainer = if (useAmoled) AmoledMemoryChipBg else colorScheme.tertiaryContainer,
            memoryChipContent = if (useAmoled) AmoledMemoryChipFg else colorScheme.onTertiaryContainer
        )
    } else {
        when {
            useAmoled -> CalculatorKeyColors(
                displaySurface = AmoledDisplaySurface,
                digitContainer = AmoledDigitBg,
                digitContent = AmoledDigitFg,
                operatorContainer = AmoledOperatorBg,
                operatorContent = AmoledOperatorFg,
                equalsContainer = AmoledPrimary,
                equalsContent = AmoledOnPrimary,
                clearContainer = AmoledClearBg,
                clearContent = AmoledClearFg,
                utilityContainer = AmoledUtilityBg,
                utilityContent = AmoledUtilityFg,
                memoryContainer = AmoledMemoryBg,
                memoryContent = AmoledMemoryFg,
                memoryActiveContainer = AmoledMemoryActiveBg,
                memoryActiveContent = AmoledMemoryActiveFg,
                memoryChipContainer = AmoledMemoryChipBg,
                memoryChipContent = AmoledMemoryChipFg
            )
            useDark -> CalculatorKeyColors(
                displaySurface = DarkDisplaySurface,
                digitContainer = DarkDigitBg,
                digitContent = DarkDigitFg,
                operatorContainer = DarkOperatorBg,
                operatorContent = DarkOperatorFg,
                equalsContainer = DarkPrimary,
                equalsContent = DarkOnPrimary,
                clearContainer = DarkClearBg,
                clearContent = DarkClearFg,
                utilityContainer = DarkUtilityBg,
                utilityContent = DarkUtilityFg,
                memoryContainer = DarkMemoryBg,
                memoryContent = DarkMemoryFg,
                memoryActiveContainer = DarkMemoryActiveBg,
                memoryActiveContent = DarkMemoryActiveFg,
                memoryChipContainer = DarkMemoryChipBg,
                memoryChipContent = DarkMemoryChipFg
            )
            else -> CalculatorKeyColors(
                displaySurface = LightDisplaySurface,
                digitContainer = LightDigitBg,
                digitContent = LightDigitFg,
                operatorContainer = LightOperatorBg,
                operatorContent = LightOperatorFg,
                equalsContainer = LightPrimary,
                equalsContent = LightOnPrimary,
                clearContainer = LightClearBg,
                clearContent = LightClearFg,
                utilityContainer = LightUtilityBg,
                utilityContent = LightUtilityFg,
                memoryContainer = LightMemoryBg,
                memoryContent = LightMemoryFg,
                memoryActiveContainer = LightMemoryActiveBg,
                memoryActiveContent = LightMemoryActiveFg,
                memoryChipContainer = LightMemoryChipBg,
                memoryChipContent = LightMemoryChipFg
            )
        }
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                val lightBars = colorScheme.background.luminance() > 0.5f
                controller.isAppearanceLightStatusBars = lightBars
                controller.isAppearanceLightNavigationBars = lightBars
            }
        }
    }

    CompositionLocalProvider(LocalCalculatorKeyColors provides keyColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CalculatorTypography,
            shapes = CalculatorShapes,
            content = content
        )
    }
}
