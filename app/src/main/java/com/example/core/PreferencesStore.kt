package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.CandleStyleConfig
import com.example.ui.theme.ScreenThemePreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.apexPrefs by preferencesDataStore(name = "apexchart_prefs")

class PreferencesStore(private val context: Context) {
    private object Keys {
        val COINGLASS_API_KEY = stringPreferencesKey("coinglass_api_key")
        val THEME_PRESET = stringPreferencesKey("theme_preset")
        val FAVORITE_TOOLS = stringSetPreferencesKey("favorite_tools")
        val BULL_BODY = longPreferencesKey("bull_body")
        val BEAR_BODY = longPreferencesKey("bear_body")
        val BULL_WICK = longPreferencesKey("bull_wick")
        val BEAR_WICK = longPreferencesKey("bear_wick")
        val BODY_ALPHA = floatPreferencesKey("body_alpha")
        val GRID_ALPHA = floatPreferencesKey("grid_alpha")
        val SHOW_WATERMARK = booleanPreferencesKey("show_watermark")
        val CUSTOM_BG = longPreferencesKey("custom_bg")
        val HAS_CUSTOM_BG = booleanPreferencesKey("has_custom_bg")
        val CUSTOM_SCRIPT = stringPreferencesKey("custom_script")
    }

    val coinGlassApiKey: Flow<String> = context.apexPrefs.data.map {
        it[Keys.COINGLASS_API_KEY].orEmpty()
    }

    val themePreset: Flow<ScreenThemePreset> = context.apexPrefs.data.map { prefs ->
        val raw = prefs[Keys.THEME_PRESET]
        enumValues<ScreenThemePreset>().firstOrNull { it.name == raw } ?: ScreenThemePreset.OLED_BLACK
    }

    val favoriteTools: Flow<Set<String>> = context.apexPrefs.data.map { prefs ->
        prefs[Keys.FAVORITE_TOOLS] ?: setOf(
            "Crosshair",
            "Trend Line",
            "Horizontal Line",
            "Fib Retracement",
            "Rectangle",
            "Long Position",
            "Short Position",
            "Measure"
        )
    }

    val candleStyle: Flow<CandleStyleConfig> = context.apexPrefs.data.map { prefs ->
        CandleStyleConfig(
            bullBodyColor = prefs[Keys.BULL_BODY] ?: 0xFF00C896,
            bearBodyColor = prefs[Keys.BEAR_BODY] ?: 0xFFFF4976,
            bullWickColor = prefs[Keys.BULL_WICK] ?: 0xFF00E5B0,
            bearWickColor = prefs[Keys.BEAR_WICK] ?: 0xFFFF5C8A,
            bullBorderColor = prefs[Keys.BULL_BODY] ?: 0xFF00C896,
            bearBorderColor = prefs[Keys.BEAR_BODY] ?: 0xFFFF4976,
            bodyAlpha = prefs[Keys.BODY_ALPHA] ?: 0.92f,
            gridAlpha = prefs[Keys.GRID_ALPHA] ?: 0.14f,
            showWatermark = prefs[Keys.SHOW_WATERMARK] ?: true,
            customChartBgColor = if (prefs[Keys.HAS_CUSTOM_BG] == true) prefs[Keys.CUSTOM_BG] else null
        )
    }

    val customScript: Flow<String> = context.apexPrefs.data.map { prefs ->
        prefs[Keys.CUSTOM_SCRIPT] ?: """
            //@version=5
            indicator("Apex EMA Ribbon + FVG", overlay=true)
            fast = ema(close, 9)
            slow = ema(close, 21)
            plot(fast, color=cyan)
            plot(slow, color=amber)
        """.trimIndent()
    }

    suspend fun saveCoinGlassApiKey(key: String) {
        context.apexPrefs.edit { it[Keys.COINGLASS_API_KEY] = key.trim() }
    }

    suspend fun saveThemePreset(preset: ScreenThemePreset) {
        context.apexPrefs.edit {
            it[Keys.THEME_PRESET] = preset.name
            it[Keys.HAS_CUSTOM_BG] = false
        }
    }

    suspend fun saveFavoriteTools(tools: Set<String>) {
        context.apexPrefs.edit { it[Keys.FAVORITE_TOOLS] = tools }
    }

    suspend fun saveCandleStyle(style: CandleStyleConfig) {
        context.apexPrefs.edit { prefs ->
            prefs[Keys.BULL_BODY] = style.bullBodyColor
            prefs[Keys.BEAR_BODY] = style.bearBodyColor
            prefs[Keys.BULL_WICK] = style.bullWickColor
            prefs[Keys.BEAR_WICK] = style.bearWickColor
            prefs[Keys.BODY_ALPHA] = style.bodyAlpha
            prefs[Keys.GRID_ALPHA] = style.gridAlpha
            prefs[Keys.SHOW_WATERMARK] = style.showWatermark
            if (style.customChartBgColor != null) {
                prefs[Keys.HAS_CUSTOM_BG] = true
                prefs[Keys.CUSTOM_BG] = style.customChartBgColor
            } else {
                prefs[Keys.HAS_CUSTOM_BG] = false
            }
        }
    }

    suspend fun saveCustomScript(script: String) {
        context.apexPrefs.edit { it[Keys.CUSTOM_SCRIPT] = script }
    }
}
