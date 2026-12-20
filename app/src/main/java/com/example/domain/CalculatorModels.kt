package com.example.domain

import java.math.BigDecimal

/**
 * Application visual theme options.
 */
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    AMOLED
}

/**
 * Controls how many decimal digits are shown in formatted results.
 */
enum class DecimalPrecision(val fixedScale: Int?) {
    AUTO(null),
    FIXED_2(2),
    FIXED_4(4),
    FIXED_6(6),
    FIXED_8(8)
}

/**
 * Controls thousands grouping and decimal symbols for display formatting.
 */
enum class SeparatorStyle {
    INDIAN,
    LOCALE,
    COMMA,
    SPACE,
    PERIOD,
    NONE
}

/**
 * Automatic pruning schedule for saved history entries.
 */
enum class HistoryAutoDelete(val days: Int?) {
    NEVER(null),
    DAYS_7(7),
    DAYS_30(30)
}

/**
 * Persisted user preferences.
 */
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val soundEnabled: Boolean = false,
    val decimalPrecision: DecimalPrecision = DecimalPrecision.AUTO,
    val separatorStyle: SeparatorStyle = SeparatorStyle.INDIAN,
    val keepScreenOn: Boolean = false,
    val historyEnabled: Boolean = true,
    val historyAutoDelete: HistoryAutoDelete = HistoryAutoDelete.NEVER
)

/**
 * Domain model representing a completed calculation saved in history.
 */
data class HistoryEntry(
    val id: Long = 0L,
    val expression: String,
    val result: String,
    val timestampMillis: Long
)

/**
 * Error states produced by the calculation engine.
 */
enum class CalculationError {
    NONE,
    DIVIDE_BY_ZERO,
    INVALID_EXPRESSION,
    OVERFLOW
}

/**
 * Outcome of evaluating a mathematical expression.
 */
sealed interface CalculationResult {
    data class Success(val value: BigDecimal) : CalculationResult
    data class Error(val error: CalculationError) : CalculationResult
    data object Empty : CalculationResult
}

/**
 * Represents the trailing binary operation used when pressing "=" repeatedly.
 */
data class RepeatedOperation(
    val operator: Char,
    val operand: BigDecimal,
    val isPercent: Boolean = false
)
