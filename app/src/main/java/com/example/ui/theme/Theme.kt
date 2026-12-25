package com.example.ui.theme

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

enum class ScreenThemePreset(val label: String) {
    OLED_BLACK("OLED Black"),
    TV_DARK("TradingView Dark"),
    PURE_WHITE("Pure White"),
    SEPIA("Eye-Care Sepia")
}

@Immutable
data class CandleStyleConfig(
    val bullBodyColor: Long = 0xFF00C896,
    val bearBodyColor: Long = 0xFFFF4976,
    val bullWickColor: Long = 0xFF00E5B0,
    val bearWickColor: Long = 0xFFFF5C8A,
    val bullBorderColor: Long = 0xFF00C896,
    val bearBorderColor: Long = 0xFFFF4976,
    val bodyAlpha: Float = 0.92f,
    val wickAlpha: Float = 1.0f,
    val gridAlpha: Float = 0.14f,
    val showWatermark: Boolean = true,
    val customChartBgColor: Long? = null
)

@Immutable
data class ApexPalette(
    val preset: ScreenThemePreset,
    val chartBackground: Color,
    val panelSurface: Color,
    val cardSurface: Color,
    val borderColor: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val bullColor: Color,
    val bearColor: Color,
    val accentCyan: Color,
    val accentAmber: Color,
    val accentViolet: Color,
    val isDark: Boolean
)

val LocalApexPalette = staticCompositionLocalOf {
    ApexPalette(
        preset = ScreenThemePreset.OLED_BLACK,
        chartBackground = Color.Black,
        panelSurface = ObsidianSurface,
        cardSurface = ObsidianCard,
        borderColor = ObsidianBorder,
        textPrimary = TextPrimaryDark,
        textMuted = SlateMuted,
        bullColor = BullEmerald,
        bearColor = BearCrimson,
        accentCyan = CyanPulse,
        accentAmber = AmberWhale,
        accentViolet = VioletInstitutional,
        isDark = true
    )
}

private val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

fun paletteForPreset(preset: ScreenThemePreset, customBg: Long? = null): ApexPalette {
    val overrideBg = customBg?.let { Color(it) }
    return when (preset) {
        ScreenThemePreset.OLED_BLACK -> ApexPalette(
            preset = preset,
            chartBackground = overrideBg ?: Color(0xFF000000),
            panelSurface = ObsidianSurface,
            cardSurface = ObsidianCard,
            borderColor = ObsidianBorder,
            textPrimary = TextPrimaryDark,
            textMuted = SlateMuted,
            bullColor = BullEmerald,
            bearColor = BearCrimson,
            accentCyan = CyanPulse,
            accentAmber = AmberWhale,
            accentViolet = VioletInstitutional,
            isDark = true
        )
        ScreenThemePreset.TV_DARK -> ApexPalette(
            preset = preset,
            chartBackground = overrideBg ?: TvDarkBg,
            panelSurface = TvDarkSurface,
            cardSurface = Color(0xFF232836),
            borderColor = TvDarkBorder,
            textPrimary = Color(0xFFD1D4DC),
            textMuted = Color(0xFF787B86),
            bullColor = Color(0xFF089981),
            bearColor = Color(0xFFF23645),
            accentCyan = Color(0xFF2962FF),
            accentAmber = AmberWhale,
            accentViolet = VioletInstitutional,
            isDark = true
        )
        ScreenThemePreset.PURE_WHITE -> ApexPalette(
            preset = preset,
            chartBackground = overrideBg ?: PureWhiteBg,
            panelSurface = PureWhiteSurface,
            cardSurface = Color(0xFFECF0F6),
            borderColor = PureWhiteBorder,
            textPrimary = PureWhiteInk,
            textMuted = Color(0xFF64748B),
            bullColor = Color(0xFF059669),
            bearColor = Color(0xFFE11D48),
            accentCyan = Color(0xFF0284C7),
            accentAmber = Color(0xFFD97706),
            accentViolet = Color(0xFF7C3AED),
            isDark = false
        )
        ScreenThemePreset.SEPIA -> ApexPalette(
            preset = preset,
            chartBackground = overrideBg ?: SepiaBg,
            panelSurface = SepiaSurface,
            cardSurface = Color(0xFFE3D8C5),
            borderColor = SepiaBorder,
            textPrimary = SepiaInk,
            textMuted = Color(0xFF6B5D4D),
            bullColor = Color(0xFF1F7A5C),
            bearColor = Color(0xFFB33A3A),
            accentCyan = Color(0xFF2A6F97),
            accentAmber = Color(0xFFB07219),
            accentViolet = Color(0xFF6D4C9E),
            isDark = false
        )
    }
}

@Composable
fun ApexChartTheme(
    preset: ScreenThemePreset = ScreenThemePreset.OLED_BLACK,
    customChartBgColor: Long? = null,
    content: @Composable () -> Unit
) {
    val palette = paletteForPreset(preset, customChartBgColor)
    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.accentCyan,
            onPrimary = Color(0xFF041016),
            secondary = palette.bullColor,
            onSecondary = Color(0xFF031711),
            tertiary = palette.accentAmber,
            background = palette.chartBackground,
            onBackground = palette.textPrimary,
            surface = palette.panelSurface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.cardSurface,
            onSurfaceVariant = palette.textMuted,
            error = palette.bearColor,
            outline = palette.borderColor
        )
    } else {
        lightColorScheme(
            primary = palette.accentCyan,
            onPrimary = Color.White,
            secondary = palette.bullColor,
            onSecondary = Color.White,
            tertiary = palette.accentAmber,
            background = palette.chartBackground,
            onBackground = palette.textPrimary,
            surface = palette.panelSurface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.cardSurface,
            onSurfaceVariant = palette.textMuted,
            error = palette.bearColor,
            outline = palette.borderColor
        )
    }

    CompositionLocalProvider(LocalApexPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
