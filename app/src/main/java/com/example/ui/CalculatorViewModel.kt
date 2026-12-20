package com.example.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.example.data.CalculatorDatabase
import com.example.data.HistoryRepository
import com.example.data.SettingsRepository
import com.example.domain.AppSettings
import com.example.domain.CalculationError
import com.example.domain.CalculationResult
import com.example.domain.CalculatorEngine
import com.example.domain.DecimalPrecision
import com.example.domain.HistoryAutoDelete
import com.example.domain.HistoryEntry
import com.example.domain.NumberFormatter
import com.example.domain.RepeatedOperation
import com.example.domain.SeparatorStyle
import com.example.domain.ThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Single ViewModel coordinating calculation logic, memory register,
 * Room history persistence, DataStore preferences, and process-death recovery.
 */
class CalculatorViewModel(
    private val engine: CalculatorEngine,
    private val historyRepository: HistoryRepository,
    private val settingsRepository: SettingsRepository,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    companion object {
        private const val KEY_EXPRESSION = "saved_expression"
        private const val KEY_RESULT_DISPLAYED = "saved_result_displayed"
        private const val KEY_LAST_RESULT_CANONICAL = "saved_last_result_canonical"
        private const val KEY_ERROR = "saved_error"
        private const val KEY_REPEAT_OP = "saved_repeat_op"
        private const val KEY_REPEAT_OPERAND = "saved_repeat_operand"
        private const val KEY_REPEAT_IS_PERCENT = "saved_repeat_is_percent"
    }

    private var currentExpression: String = savedStateHandle.get<String>(KEY_EXPRESSION).orEmpty()
    private var isResultDisplayed: Boolean = savedStateHandle.get<Boolean>(KEY_RESULT_DISPLAYED) ?: false
    private var lastResultCanonical: String = savedStateHandle.get<String>(KEY_LAST_RESULT_CANONICAL).orEmpty()
    private var currentError: CalculationError = restoreSavedError()
    private var lastRepeatedOp: RepeatedOperation? = restoreSavedRepeatedOp()
    private var memoryValue: BigDecimal = BigDecimal.ZERO
    private var currentSettings: AppSettings = AppSettings()
    private var lastPrunedPolicy: HistoryAutoDelete? = null
    private var rawHistoryEntries: List<HistoryEntry> = emptyList()
    private var hasModifiedSession = false
    private var hasModifiedMemory = false

    private var saveSessionJob: Job? = null
    private var saveMemoryJob: Job? = null

    private var cachedHistorySource: List<HistoryEntry>? = null
    private var cachedHistoryDate: LocalDate? = null
    private var cachedHistoryLocale: Locale? = null
    private var cachedHistoryGroups: List<HistoryGroup> = emptyList()
    private var cachedFormatterLocale: Locale? = null
    private var cachedDateFormatter: DateTimeFormatter? = null

    private val _uiState = MutableStateFlow(CalculatorUiState())
    val uiState: StateFlow<CalculatorUiState> = _uiState.asStateFlow()

    private val _feedback = MutableSharedFlow<CalculatorFeedback>(extraBufferCapacity = 8)
    val feedback: SharedFlow<CalculatorFeedback> = _feedback.asSharedFlow()

    init {
        if (currentExpression.isNotEmpty() || lastResultCanonical.isNotEmpty() || currentError != CalculationError.NONE) {
            emitState()
        }
        observeSettings()
        observeHistory()
        restorePersistedSession()
    }

    private fun restoreSavedError(): CalculationError {
        val raw = savedStateHandle.get<String>(KEY_ERROR) ?: return CalculationError.NONE
        return CalculationError.entries.firstOrNull { it.name == raw } ?: CalculationError.NONE
    }

    private fun restoreSavedRepeatedOp(): RepeatedOperation? {
        val opStr = savedStateHandle.get<String>(KEY_REPEAT_OP) ?: return null
        val opChar = opStr.firstOrNull() ?: return null
        val operandStr = savedStateHandle.get<String>(KEY_REPEAT_OPERAND) ?: return null
        val operand = parseBigDecimalSafe(operandStr) ?: return null
        val isPercent = savedStateHandle.get<Boolean>(KEY_REPEAT_IS_PERCENT) ?: false
        return RepeatedOperation(operator = opChar, operand = operand, isPercent = isPercent)
    }

    private fun saveRepeatedOpState(op: RepeatedOperation?) {
        lastRepeatedOp = op
        if (op == null) {
            savedStateHandle.remove<String>(KEY_REPEAT_OP)
            savedStateHandle.remove<String>(KEY_REPEAT_OPERAND)
            savedStateHandle.remove<Boolean>(KEY_REPEAT_IS_PERCENT)
        } else {
            savedStateHandle[KEY_REPEAT_OP] = op.operator.toString()
            savedStateHandle[KEY_REPEAT_OPERAND] = op.operand.toString()
            savedStateHandle[KEY_REPEAT_IS_PERCENT] = op.isPercent
        }
    }

    private fun saveErrorState(error: CalculationError) {
        currentError = error
        savedStateHandle[KEY_ERROR] = error.name
    }

    private fun observeSettings() {
        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                currentSettings = settings
                if (settings.historyAutoDelete != lastPrunedPolicy) {
                    lastPrunedPolicy = settings.historyAutoDelete
                    settings.historyAutoDelete.days?.let { days ->
                        historyRepository.pruneOlderThanDays(days)
                    }
                }
                emitState(overrideError = currentError.takeIf { it != CalculationError.NONE }, isSettingsLoaded = true)
            }
        }
    }

    private fun observeHistory() {
        viewModelScope.launch {
            historyRepository.historyFlow.collect { entries ->
                rawHistoryEntries = entries
                emitState(overrideError = currentError.takeIf { it != CalculationError.NONE })
            }
        }
    }

    private fun restorePersistedSession() {
        viewModelScope.launch {
            val persisted = settingsRepository.persistedStateFlow.first()
            if (!hasModifiedMemory) {
                memoryValue = persisted.memoryValue
            }
            if (!hasModifiedSession && currentExpression.isEmpty() && lastResultCanonical.isEmpty() && currentError == CalculationError.NONE) {
                currentExpression = persisted.expression
                isResultDisplayed = persisted.isResultDisplayed
                lastResultCanonical = persisted.lastResultCanonical
            }
            emitState(overrideError = currentError.takeIf { it != CalculationError.NONE })
        }
    }

    /**
     * Single entry point for all user actions from Compose UI.
     */
    fun onAction(action: CalculatorAction) {
        when (action) {
            is CalculatorAction.Digit -> handleDigit(action.digit)
            CalculatorAction.DoubleZero -> handleDoubleZero()
            CalculatorAction.Decimal -> handleDecimal()
            is CalculatorAction.Operator -> handleOperator(action.symbol)
            CalculatorAction.Percent -> handlePercent()
            CalculatorAction.Backspace -> handleBackspace()
            CalculatorAction.ClearAll -> handleClearAll()
            CalculatorAction.Equals -> handleEquals()
            CalculatorAction.MemoryClear -> handleMemoryClear()
            CalculatorAction.MemoryAdd -> handleMemoryDelta(isAdd = true)
            CalculatorAction.MemorySubtract -> handleMemoryDelta(isAdd = false)
            CalculatorAction.MemoryRecall -> handleMemoryRecall()
            is CalculatorAction.PasteText -> handlePaste(action.rawText)
            is CalculatorAction.LoadHistoryEntry -> handleLoadHistoryEntry(action.entry)
            is CalculatorAction.DeleteHistoryEntry -> handleDeleteHistoryEntry(action.entry)
            is CalculatorAction.UndoDeleteHistoryEntry -> handleUndoDeleteHistoryEntry(action.entry)
            CalculatorAction.ClearAllHistory -> handleClearAllHistory()
            is CalculatorAction.SetThemeMode -> viewModelScope.launch { settingsRepository.setThemeMode(action.mode) }
            is CalculatorAction.SetDynamicColor -> viewModelScope.launch { settingsRepository.setDynamicColor(action.enabled) }
            is CalculatorAction.SetHapticsEnabled -> viewModelScope.launch { settingsRepository.setHapticsEnabled(action.enabled) }
            is CalculatorAction.SetSoundEnabled -> viewModelScope.launch { settingsRepository.setSoundEnabled(action.enabled) }
            is CalculatorAction.SetDecimalPrecision -> viewModelScope.launch { settingsRepository.setDecimalPrecision(action.precision) }
            is CalculatorAction.SetSeparatorStyle -> viewModelScope.launch { settingsRepository.setSeparatorStyle(action.style) }
            is CalculatorAction.SetKeepScreenOn -> viewModelScope.launch { settingsRepository.setKeepScreenOn(action.enabled) }
            is CalculatorAction.SetHistoryEnabled -> viewModelScope.launch { settingsRepository.setHistoryEnabled(action.enabled) }
            is CalculatorAction.SetHistoryAutoDelete -> viewModelScope.launch {
                settingsRepository.setHistoryAutoDelete(action.policy)
                action.policy.days?.let { days -> historyRepository.pruneOlderThanDays(days) }
            }
        }
    }

    private fun handleDigit(digit: Char) {
        hasModifiedSession = true
        saveErrorState(CalculationError.NONE)
        if (isResultDisplayed) {
            currentExpression = digit.toString()
            isResultDisplayed = false
            lastResultCanonical = ""
            saveRepeatedOpState(null)
        } else {
            currentExpression = engine.appendDigit(currentExpression, digit)
        }
        persistAndEmit()
    }

    private fun handleDoubleZero() {
        hasModifiedSession = true
        saveErrorState(CalculationError.NONE)
        if (isResultDisplayed) {
            currentExpression = "0"
            isResultDisplayed = false
            lastResultCanonical = ""
            saveRepeatedOpState(null)
        } else {
            currentExpression = engine.appendDoubleZero(currentExpression)
        }
        persistAndEmit()
    }

    private fun handleDecimal() {
        hasModifiedSession = true
        saveErrorState(CalculationError.NONE)
        if (isResultDisplayed) {
            currentExpression = "0."
            isResultDisplayed = false
            lastResultCanonical = ""
            saveRepeatedOpState(null)
        } else {
            currentExpression = engine.appendDecimal(currentExpression)
        }
        persistAndEmit()
    }

    private fun handleOperator(symbol: Char) {
        hasModifiedSession = true
        saveErrorState(CalculationError.NONE)
        if (isResultDisplayed) {
            val base = lastResultCanonical.ifEmpty { currentExpression }
            currentExpression = engine.appendOperator(base, symbol)
            isResultDisplayed = false
            lastResultCanonical = ""
            saveRepeatedOpState(null)
        } else {
            currentExpression = engine.appendOperator(currentExpression, symbol)
        }
        persistAndEmit()
    }

    private fun handlePercent() {
        hasModifiedSession = true
        saveErrorState(CalculationError.NONE)
        if (isResultDisplayed) {
            val base = lastResultCanonical.ifEmpty { currentExpression }
            currentExpression = engine.appendPercent(base)
            isResultDisplayed = false
            lastResultCanonical = ""
            saveRepeatedOpState(null)
        } else {
            currentExpression = engine.appendPercent(currentExpression)
        }
        persistAndEmit()
    }

    private fun handleBackspace() {
        if (currentExpression.isEmpty() && !isResultDisplayed && currentError == CalculationError.NONE) return
        hasModifiedSession = true
        saveErrorState(CalculationError.NONE)
        if (isResultDisplayed) {
            val base = lastResultCanonical.ifEmpty { currentExpression }
            currentExpression = engine.backspace(base)
            isResultDisplayed = false
            lastResultCanonical = ""
            saveRepeatedOpState(null)
        } else {
            currentExpression = engine.backspace(currentExpression)
        }
        persistAndEmit()
    }

    private fun handleClearAll() {
        if (currentExpression.isEmpty() && lastResultCanonical.isEmpty() && !isResultDisplayed && currentError == CalculationError.NONE) return
        hasModifiedSession = true
        saveErrorState(CalculationError.NONE)
        currentExpression = ""
        isResultDisplayed = false
        lastResultCanonical = ""
        saveRepeatedOpState(null)
        persistAndEmit()
    }

    private fun handleEquals() {
        if (currentExpression.isEmpty() && lastResultCanonical.isEmpty()) return
        hasModifiedSession = true

        // Smart repeated "=": repeat last binary operation
        val repeated = lastRepeatedOp
        if (isResultDisplayed && repeated != null && lastResultCanonical.isNotEmpty()) {
            val currentVal = parseBigDecimalSafe(lastResultCanonical) ?: return
            when (val res = engine.applyRepeatedOperation(currentVal, repeated)) {
                is CalculationResult.Success -> {
                    val repeatExprCanonical = buildString {
                        append(NumberFormatter.toCanonicalString(currentVal))
                        append(repeated.operator)
                        append(
                            if (repeated.isPercent) {
                                "${NumberFormatter.toCanonicalString(repeated.operand.multiply(BigDecimal("100")))}%"
                            } else {
                                NumberFormatter.toCanonicalString(repeated.operand)
                            }
                        )
                    }
                    val formattedResult = formatResultValue(res.value)
                    currentExpression = repeatExprCanonical
                    lastResultCanonical = NumberFormatter.toCanonicalString(res.value)
                    isResultDisplayed = true
                    saveErrorState(CalculationError.NONE)
                    saveHistoryIfEnabled(repeatExprCanonical, formattedResult)
                    persistAndEmit()
                }
                is CalculationResult.Error -> {
                    saveRepeatedOpState(null)
                    isResultDisplayed = true
                    lastResultCanonical = ""
                    saveErrorState(res.error)
                    persistAndEmit(overrideError = res.error)
                }
                CalculationResult.Empty -> Unit
            }
            return
        }

        // Standard evaluation
        val evalExpr = engine.autoCloseParentheses(currentExpression)
        when (val result = engine.evaluate(evalExpr)) {
            is CalculationResult.Success -> {
                saveRepeatedOpState(engine.extractRepeatedOperation(evalExpr))
                val formattedResult = formatResultValue(result.value)
                currentExpression = evalExpr
                lastResultCanonical = NumberFormatter.toCanonicalString(result.value)
                isResultDisplayed = true
                saveErrorState(CalculationError.NONE)
                if (engine.shouldShowLivePreview(evalExpr)) {
                    saveHistoryIfEnabled(evalExpr, formattedResult)
                }
                persistAndEmit()
            }
            is CalculationResult.Error -> {
                isResultDisplayed = false
                lastResultCanonical = ""
                saveRepeatedOpState(null)
                saveErrorState(result.error)
                persistAndEmit(overrideError = result.error)
            }
            CalculationResult.Empty -> Unit
        }
    }

    private fun handleMemoryClear() {
        hasModifiedMemory = true
        memoryValue = BigDecimal.ZERO
        persistMemory(BigDecimal.ZERO)
        emitState(overrideError = currentError.takeIf { it != CalculationError.NONE })
    }

    private fun handleMemoryDelta(isAdd: Boolean) {
        if (_uiState.value.error != CalculationError.NONE) return
        val currentValue = currentEvaluatedValueOrNull() ?: return
        hasModifiedMemory = true
        memoryValue = try {
            val updated = if (isAdd) memoryValue.add(currentValue) else memoryValue.subtract(currentValue)
            NumberFormatter.normalizeZero(updated)
        } catch (_: ArithmeticException) {
            return
        }
        persistMemory(memoryValue)
        emitState(overrideError = currentError.takeIf { it != CalculationError.NONE })
    }

    private fun handleMemoryRecall() {
        if (memoryValue.compareTo(BigDecimal.ZERO) == 0) return
        hasModifiedSession = true
        val memCanonical = NumberFormatter.toCanonicalString(memoryValue)
        val isNegative = memCanonical.startsWith(NumberFormatter.CHAR_MINUS) || memCanonical.startsWith('-')
        if (isResultDisplayed || currentExpression.isEmpty() || _uiState.value.error != CalculationError.NONE) {
            currentExpression = memCanonical
            isResultDisplayed = false
            lastResultCanonical = ""
            saveRepeatedOpState(null)
            saveErrorState(CalculationError.NONE)
        } else {
            val last = currentExpression.last()
            val candidate = when {
                engine.isBinaryOperator(last) -> {
                    val safeMem = if (isNegative && (last == NumberFormatter.CHAR_MINUS || last == NumberFormatter.CHAR_PLUS)) {
                        "($memCanonical)"
                    } else {
                        memCanonical
                    }
                    currentExpression + safeMem
                }
                last == NumberFormatter.CHAR_PERCENT -> "$currentExpression×$memCanonical"
                else -> memCanonical
            }
            currentExpression = if (candidate.length <= CalculatorEngine.MAX_EXPRESSION_LENGTH) candidate else memCanonical
        }
        persistAndEmit()
    }

    private fun handlePaste(rawText: String) {
        val sanitized = NumberFormatter.sanitizePasteInput(rawText)
        if (sanitized.isEmpty()) {
            _feedback.tryEmit(CalculatorFeedback.NothingToPaste)
            return
        }
        hasModifiedSession = true
        saveErrorState(CalculationError.NONE)
        val normalizedPaste = engine.normalizeInput(sanitized)
        if (isResultDisplayed || currentExpression.isEmpty()) {
            currentExpression = normalizedPaste.take(CalculatorEngine.MAX_EXPRESSION_LENGTH)
            isResultDisplayed = false
            lastResultCanonical = ""
            saveRepeatedOpState(null)
        } else {
            val merged = mergePastedExpression(currentExpression, normalizedPaste)
            currentExpression = merged.take(CalculatorEngine.MAX_EXPRESSION_LENGTH)
        }
        _feedback.tryEmit(CalculatorFeedback.Pasted)
        persistAndEmit()
    }

    private fun mergePastedExpression(existing: String, pasted: String): String {
        val base = if (existing == "0" && pasted.first().isDigit()) "" else existing
        if (base.isEmpty()) return pasted

        var safePasted = pasted
        val lastBase = base.last()
        // Avoid duplicating decimal point across the paste boundary (e.g. "1.2" + ".3")
        val trailingSegment = base.takeLastWhile { it.isDigit() || it == NumberFormatter.CHAR_DOT }
        if (trailingSegment.contains(NumberFormatter.CHAR_DOT) && safePasted.startsWith(NumberFormatter.CHAR_DOT)) {
            safePasted = safePasted.drop(1)
        }
        // Collapse operator if both existing end and pasted start are binary operators
        val combined = if (engine.isBinaryOperator(lastBase) && safePasted.isNotEmpty() && engine.isBinaryOperator(safePasted.first())) {
            engine.normalizeInput(base + safePasted)
        } else {
            base + safePasted
        }
        return engine.normalizeInput(combined)
    }

    private fun handleLoadHistoryEntry(entry: HistoryEntry) {
        hasModifiedSession = true
        saveErrorState(CalculationError.NONE)
        currentExpression = entry.expression.take(CalculatorEngine.MAX_EXPRESSION_LENGTH)
        isResultDisplayed = false
        lastResultCanonical = ""
        saveRepeatedOpState(null)
        persistAndEmit()
    }

    private fun handleDeleteHistoryEntry(entry: HistoryEntry) {
        viewModelScope.launch {
            historyRepository.deleteEntry(entry.id)
            _feedback.tryEmit(CalculatorFeedback.EntryDeleted(entry))
        }
    }

    private fun handleUndoDeleteHistoryEntry(entry: HistoryEntry) {
        viewModelScope.launch {
            historyRepository.restoreEntry(entry)
        }
    }

    private fun handleClearAllHistory() {
        viewModelScope.launch {
            historyRepository.clearAll()
            _feedback.tryEmit(CalculatorFeedback.HistoryCleared)
        }
    }

    private fun currentEvaluatedValueOrNull(): BigDecimal? {
        if (isResultDisplayed && lastResultCanonical.isNotEmpty()) {
            return parseBigDecimalSafe(lastResultCanonical)
        }
        val eval = engine.evaluate(currentExpression)
        return (eval as? CalculationResult.Success)?.value
    }

    private fun parseBigDecimalSafe(raw: String): BigDecimal? {
        return try {
            BigDecimal(raw.replace(NumberFormatter.CHAR_MINUS, '-'))
        } catch (_: NumberFormatException) {
            null
        } catch (_: ArithmeticException) {
            null
        }
    }

    private fun saveHistoryIfEnabled(expression: String, formattedResult: String) {
        if (!currentSettings.historyEnabled) return
        viewModelScope.launch {
            historyRepository.addEntry(expression = expression, result = formattedResult)
        }
    }

    private fun persistMemory(value: BigDecimal) {
        saveMemoryJob?.cancel()
        saveMemoryJob = viewModelScope.launch {
            settingsRepository.saveMemory(value)
        }
    }

    private fun persistAndEmit(overrideError: CalculationError? = null) {
        val exprSnapshot = currentExpression
        val resultDisplayedSnapshot = isResultDisplayed
        val lastResultSnapshot = lastResultCanonical
        savedStateHandle[KEY_EXPRESSION] = exprSnapshot
        savedStateHandle[KEY_RESULT_DISPLAYED] = resultDisplayedSnapshot
        savedStateHandle[KEY_LAST_RESULT_CANONICAL] = lastResultSnapshot
        saveSessionJob?.cancel()
        saveSessionJob = viewModelScope.launch {
            settingsRepository.saveSessionState(
                expression = exprSnapshot,
                isResultDisplayed = resultDisplayedSnapshot,
                lastResultCanonical = lastResultSnapshot
            )
        }
        emitState(overrideError = overrideError)
    }

    private fun emitState(
        overrideError: CalculationError? = null,
        isSettingsLoaded: Boolean = _uiState.value.isSettingsLoaded
    ) {
        val sep = currentSettings.separatorStyle
        val prec = currentSettings.decimalPrecision
        val formattedExpr = NumberFormatter.formatExpression(currentExpression, sep)

        var displayResult = ""
        var livePreview = ""
        var rawCopy = ""
        var error = overrideError ?: CalculationError.NONE

        if (error == CalculationError.NONE) {
            if (isResultDisplayed && lastResultCanonical.isNotEmpty()) {
                val value = parseBigDecimalSafe(lastResultCanonical)
                if (value != null) {
                    displayResult = NumberFormatter.formatResult(value, prec, sep)
                    rawCopy = displayResult
                }
            } else if (currentExpression.isNotEmpty() && engine.shouldShowLivePreview(currentExpression)) {
                when (val eval = engine.evaluate(currentExpression)) {
                    is CalculationResult.Success -> {
                        livePreview = NumberFormatter.formatResult(eval.value, prec, sep)
                        rawCopy = livePreview
                    }
                    is CalculationResult.Error -> {
                        if (eval.error == CalculationError.DIVIDE_BY_ZERO || eval.error == CalculationError.OVERFLOW) {
                            error = eval.error
                        }
                    }
                    CalculationResult.Empty -> Unit
                }
            } else if (currentExpression.isNotEmpty()) {
                rawCopy = formattedExpr
            }
        }

        val hasMem = memoryValue.compareTo(BigDecimal.ZERO) != 0
        val formattedMem = if (hasMem) {
            NumberFormatter.formatResult(memoryValue, DecimalPrecision.AUTO, sep)
        } else {
            ""
        }

        val groupedHistory = getCachedHistoryGroups(rawHistoryEntries)

        _uiState.update {
            CalculatorUiState(
                rawExpression = currentExpression,
                formattedExpression = formattedExpr,
                displayResult = displayResult,
                livePreview = livePreview,
                rawResultForCopy = rawCopy,
                error = error,
                isResultDisplayed = isResultDisplayed,
                hasMemory = hasMem,
                formattedMemory = formattedMem,
                historyGroups = groupedHistory,
                settings = currentSettings,
                isSettingsLoaded = isSettingsLoaded
            )
        }
    }

    private fun formatResultValue(value: BigDecimal): String {
        return NumberFormatter.formatResult(
            value = value,
            precision = currentSettings.decimalPrecision,
            separatorStyle = currentSettings.separatorStyle
        )
    }

    private fun getCachedHistoryGroups(entries: List<HistoryEntry>): List<HistoryGroup> {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val locale = Locale.getDefault()
        if (entries === cachedHistorySource && today == cachedHistoryDate && locale == cachedHistoryLocale) {
            return cachedHistoryGroups
        }
        val formatter = if (locale == cachedFormatterLocale && cachedDateFormatter != null) {
            cachedDateFormatter!!
        } else {
            DateTimeFormatter.ofPattern("d MMMM yyyy", locale).also {
                cachedFormatterLocale = locale
                cachedDateFormatter = it
            }
        }
        val groups = groupHistoryByDate(entries, zone, today, formatter)
        cachedHistorySource = entries
        cachedHistoryDate = today
        cachedHistoryLocale = locale
        cachedHistoryGroups = groups
        return groups
    }

    private fun groupHistoryByDate(
        entries: List<HistoryEntry>,
        zone: ZoneId,
        today: LocalDate,
        formatter: DateTimeFormatter
    ): List<HistoryGroup> {
        if (entries.isEmpty()) return emptyList()
        val yesterday = today.minusDays(1)

        val groupedMap = LinkedHashMap<HistoryDateHeader, MutableList<HistoryEntry>>()
        for (entry in entries) {
            val entryDate = Instant.ofEpochMilli(entry.timestampMillis).atZone(zone).toLocalDate()
            val header = when (entryDate) {
                today -> HistoryDateHeader.Today
                yesterday -> HistoryDateHeader.Yesterday
                else -> HistoryDateHeader.DateLabel(entryDate.format(formatter))
            }
            groupedMap.getOrPut(header) { mutableListOf() }.add(entry)
        }

        return groupedMap.map { (header, list) -> HistoryGroup(header = header, entries = list) }
    }

    /**
     * Manual DI factory using [SavedStateHandle] and Application context.
     */
    class Factory : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            val application = checkNotNull(extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY])
            val savedStateHandle = extras.createSavedStateHandle()
            val database = CalculatorDatabase.getInstance(application)
            val historyRepository = HistoryRepository(database.historyDao())
            val settingsRepository = SettingsRepository(application)
            return CalculatorViewModel(
                engine = CalculatorEngine(),
                historyRepository = historyRepository,
                settingsRepository = settingsRepository,
                savedStateHandle = savedStateHandle
            ) as T
        }
    }
}
