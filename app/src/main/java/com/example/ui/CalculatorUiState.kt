package com.example.ui

import androidx.compose.runtime.Immutable
import com.example.domain.AppSettings
import com.example.domain.CalculationError
import com.example.domain.DecimalPrecision
import com.example.domain.HistoryAutoDelete
import com.example.domain.HistoryEntry
import com.example.domain.SeparatorStyle
import com.example.domain.ThemeMode

/**
 * Date header classification for grouped calculation history.
 */
@Immutable
sealed interface HistoryDateHeader {
    data object Today : HistoryDateHeader
    data object Yesterday : HistoryDateHeader
    data class DateLabel(val formattedDate: String) : HistoryDateHeader
}

/**
 * A chronological group of calculation history entries under a single date header.
 */
@Immutable
data class HistoryGroup(
    val header: HistoryDateHeader,
    val entries: List<HistoryEntry>
)

/**
 * Immutable UI state snapshot emitted by [CalculatorViewModel].
 */
@Immutable
data class CalculatorUiState(
    val rawExpression: String = "",
    val formattedExpression: String = "",
    val displayResult: String = "",
    val livePreview: String = "",
    val rawResultForCopy: String = "",
    val error: CalculationError = CalculationError.NONE,
    val isResultDisplayed: Boolean = false,
    val hasMemory: Boolean = false,
    val formattedMemory: String = "",
    val historyGroups: List<HistoryGroup> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val isSettingsLoaded: Boolean = false
)

/**
 * One-shot feedback events rendered by the UI layer (snackbars, etc.).
 */
sealed interface CalculatorFeedback {
    data object Copied : CalculatorFeedback
    data object Pasted : CalculatorFeedback
    data object NothingToPaste : CalculatorFeedback
    data object HistoryCleared : CalculatorFeedback
    data class EntryDeleted(val entry: HistoryEntry) : CalculatorFeedback
}

/**
 * User intents flowing unidirectionally from the UI into [CalculatorViewModel].
 */
sealed interface CalculatorAction {
    data class Digit(val digit: Char) : CalculatorAction
    data object DoubleZero : CalculatorAction
    data object Decimal : CalculatorAction
    data class Operator(val symbol: Char) : CalculatorAction
    data object Percent : CalculatorAction
    data object Backspace : CalculatorAction
    data object ClearAll : CalculatorAction
    data object Equals : CalculatorAction
    data object MemoryClear : CalculatorAction
    data object MemoryAdd : CalculatorAction
    data object MemorySubtract : CalculatorAction
    data object MemoryRecall : CalculatorAction
    data class PasteText(val rawText: String) : CalculatorAction
    data class LoadHistoryEntry(val entry: HistoryEntry) : CalculatorAction
    data class DeleteHistoryEntry(val entry: HistoryEntry) : CalculatorAction
    data class UndoDeleteHistoryEntry(val entry: HistoryEntry) : CalculatorAction
    data object ClearAllHistory : CalculatorAction
    data class SetThemeMode(val mode: ThemeMode) : CalculatorAction
    data class SetDynamicColor(val enabled: Boolean) : CalculatorAction
    data class SetHapticsEnabled(val enabled: Boolean) : CalculatorAction
    data class SetSoundEnabled(val enabled: Boolean) : CalculatorAction
    data class SetDecimalPrecision(val precision: DecimalPrecision) : CalculatorAction
    data class SetSeparatorStyle(val style: SeparatorStyle) : CalculatorAction
    data class SetKeepScreenOn(val enabled: Boolean) : CalculatorAction
    data class SetHistoryEnabled(val enabled: Boolean) : CalculatorAction
    data class SetHistoryAutoDelete(val policy: HistoryAutoDelete) : CalculatorAction
}
