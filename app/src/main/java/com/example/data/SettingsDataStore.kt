package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AppSettings
import com.example.domain.DecimalPrecision
import com.example.domain.HistoryAutoDelete
import com.example.domain.SeparatorStyle
import com.example.domain.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.math.BigDecimal

private val Context.calculatorDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "calculator_preferences"
)

/**
 * Snapshot of persisted calculator state restored across app restarts and process death.
 */
data class PersistedCalculatorState(
    val expression: String = "",
    val isResultDisplayed: Boolean = false,
    val lastResultCanonical: String = "",
    val memoryValue: BigDecimal = BigDecimal.ZERO
)

/**
 * Preferences DataStore repository managing user settings, memory register, and session state.
 */
class SettingsRepository(context: Context) {

    private val appContext = context.applicationContext

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val DECIMAL_PRECISION = stringPreferencesKey("decimal_precision")
        val SEPARATOR_STYLE = stringPreferencesKey("separator_style")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val HISTORY_ENABLED = booleanPreferencesKey("history_enabled")
        val HISTORY_AUTO_DELETE = stringPreferencesKey("history_auto_delete")
        val MEMORY_VALUE = stringPreferencesKey("memory_value")
        val EXPRESSION = stringPreferencesKey("expression")
        val IS_RESULT_DISPLAYED = booleanPreferencesKey("is_result_displayed")
        val LAST_RESULT_CANONICAL = stringPreferencesKey("last_result_canonical")
    }

    val settingsFlow: Flow<AppSettings> = appContext.calculatorDataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.THEME_MODE].toEnumOrDefault(ThemeMode.SYSTEM),
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: false,
            decimalPrecision = prefs[Keys.DECIMAL_PRECISION].toEnumOrDefault(DecimalPrecision.AUTO),
            separatorStyle = prefs[Keys.SEPARATOR_STYLE].toEnumOrDefault(SeparatorStyle.INDIAN),
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: false,
            historyEnabled = prefs[Keys.HISTORY_ENABLED] ?: true,
            historyAutoDelete = prefs[Keys.HISTORY_AUTO_DELETE].toEnumOrDefault(HistoryAutoDelete.NEVER)
        )
    }

    val persistedStateFlow: Flow<PersistedCalculatorState> = appContext.calculatorDataStore.data.map { prefs ->
        val rawMem = prefs[Keys.MEMORY_VALUE].orEmpty()
        val memory = if (rawMem.isBlank() || rawMem.length > MAX_PERSISTED_MEMORY_LENGTH) {
            BigDecimal.ZERO
        } else {
            try {
                BigDecimal(rawMem)
            } catch (_: NumberFormatException) {
                BigDecimal.ZERO
            } catch (_: ArithmeticException) {
                BigDecimal.ZERO
            }
        }
        PersistedCalculatorState(
            expression = prefs[Keys.EXPRESSION].orEmpty(),
            isResultDisplayed = prefs[Keys.IS_RESULT_DISPLAYED] ?: false,
            lastResultCanonical = prefs[Keys.LAST_RESULT_CANONICAL].orEmpty(),
            memoryValue = memory
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        appContext.calculatorDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        appContext.calculatorDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        appContext.calculatorDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        appContext.calculatorDataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setDecimalPrecision(precision: DecimalPrecision) {
        appContext.calculatorDataStore.edit { it[Keys.DECIMAL_PRECISION] = precision.name }
    }

    suspend fun setSeparatorStyle(style: SeparatorStyle) {
        appContext.calculatorDataStore.edit { it[Keys.SEPARATOR_STYLE] = style.name }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        appContext.calculatorDataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun setHistoryEnabled(enabled: Boolean) {
        appContext.calculatorDataStore.edit { it[Keys.HISTORY_ENABLED] = enabled }
    }

    suspend fun setHistoryAutoDelete(policy: HistoryAutoDelete) {
        appContext.calculatorDataStore.edit { it[Keys.HISTORY_AUTO_DELETE] = policy.name }
    }

    suspend fun saveMemory(value: BigDecimal) {
        appContext.calculatorDataStore.edit {
            it[Keys.MEMORY_VALUE] = if (value.compareTo(BigDecimal.ZERO) == 0) {
                "0"
            } else {
                // Use toString() instead of toPlainString() so huge exponents stay compact
                value.stripTrailingZeros().toString()
            }
        }
    }

    suspend fun saveSessionState(
        expression: String,
        isResultDisplayed: Boolean,
        lastResultCanonical: String
    ) {
        appContext.calculatorDataStore.edit {
            it[Keys.EXPRESSION] = expression
            it[Keys.IS_RESULT_DISPLAYED] = isResultDisplayed
            it[Keys.LAST_RESULT_CANONICAL] = lastResultCanonical
        }
    }

    private inline fun <reified T : Enum<T>> String?.toEnumOrDefault(default: T): T {
        if (this == null) return default
        return enumValues<T>().firstOrNull { it.name == this } ?: default
    }

    private companion object {
        const val MAX_PERSISTED_MEMORY_LENGTH = 512
    }
}
