package com.example.ui

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import com.example.R
import com.example.domain.NumberFormatter
import com.example.ui.components.CalculatorDisplay
import com.example.ui.components.CalculatorKeypad
import com.example.ui.components.ClipboardHelper
import com.example.ui.history.HistoryPanel
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.CalculatorTheme

/**
 * Root composable hosting theme, keep-screen-on handling, snackbars, adaptive two-pane
 * layout (landscape/tablet vs portrait with shared-element style History transition),
 * and Settings navigation. No separate header bar: History and Settings live cleanly
 * inside the expanded display card alongside the memory chip.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun CalculatorApp(viewModel: CalculatorViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showHistoryView by rememberSaveable { mutableStateOf(false) }

    // Apply Keep Screen On flag dynamically based on user preference
    DisposableEffect(context, state.settings.keepScreenOn) {
        val window = (context as? Activity)?.window
        if (state.settings.keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Collect one-shot snackbar feedback events
    val copiedMsg = stringResource(R.string.snackbar_copied)
    val pastedMsg = stringResource(R.string.snackbar_pasted)
    val nothingToPasteMsg = stringResource(R.string.snackbar_nothing_to_paste)
    val historyClearedMsg = stringResource(R.string.snackbar_history_cleared)
    val entryDeletedMsg = stringResource(R.string.snackbar_entry_deleted)
    val undoLabel = stringResource(R.string.action_undo)

    LaunchedEffect(viewModel) {
        viewModel.feedback.collect { event ->
            when (event) {
                CalculatorFeedback.Copied -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(copiedMsg, duration = SnackbarDuration.Short)
                }
                CalculatorFeedback.Pasted -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(pastedMsg, duration = SnackbarDuration.Short)
                }
                CalculatorFeedback.NothingToPaste -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(nothingToPasteMsg, duration = SnackbarDuration.Short)
                }
                CalculatorFeedback.HistoryCleared -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(historyClearedMsg, duration = SnackbarDuration.Short)
                }
                is CalculatorFeedback.EntryDeleted -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val result = snackbarHostState.showSnackbar(
                        message = entryDeletedMsg,
                        actionLabel = undoLabel,
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.onAction(CalculatorAction.UndoDeleteHistoryEntry(event.entry))
                    }
                }
            }
        }
    }

    val onActionStable: (CalculatorAction) -> Unit = remember(viewModel) {
        { action -> viewModel.onAction(action) }
    }

    CalculatorTheme(
        themeMode = state.settings.themeMode,
        dynamicColor = state.settings.dynamicColor
    ) {
        if (showSettings) {
            SettingsScreen(
                settings = state.settings,
                onAction = onActionStable,
                onNavigateBack = { showSettings = false }
            )
        } else {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
            ) { innerPadding ->
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    val isTwoPane = maxWidth >= 600.dp || (maxWidth > maxHeight && maxWidth >= 520.dp)
                    val isCompactHeight = maxHeight < 520.dp
                    val currentLocale = LocalConfiguration.current.locales[0]
                    val decimalSeparator = remember(state.settings.separatorStyle, currentLocale) {
                        NumberFormatter.resolveSymbols(state.settings.separatorStyle, currentLocale).decimalSeparator
                    }

                    val copyLabel = stringResource(R.string.app_name)
                    val coroutineScope = rememberCoroutineScope()

                    val handleCopy: (String) -> Unit = remember(context, copyLabel, copiedMsg, snackbarHostState, coroutineScope) {
                        { text ->
                            if (text.isNotEmpty()) {
                                ClipboardHelper.copyText(context, copyLabel, text)
                                coroutineScope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    snackbarHostState.showSnackbar(copiedMsg, duration = SnackbarDuration.Short)
                                }
                            }
                        }
                    }

                    val handlePaste: () -> Unit = remember(context, onActionStable) {
                        {
                            val text = ClipboardHelper.readText(context).orEmpty()
                            onActionStable(CalculatorAction.PasteText(text))
                        }
                    }

                    val onOpenSettingsStable: () -> Unit = remember { { showSettings = true } }
                    val onOpenHistoryStable: () -> Unit = remember { { showHistoryView = true } }
                    val onCloseHistoryStable: () -> Unit = remember { { showHistoryView = false } }
                    val onSwipeDeleteStable: () -> Unit = remember(onActionStable) {
                        { onActionStable(CalculatorAction.Backspace) }
                    }
                    val onClearAllHistoryStable: () -> Unit = remember(onActionStable) {
                        { onActionStable(CalculatorAction.ClearAllHistory) }
                    }
                    val onCopyResultStable: (com.example.domain.HistoryEntry) -> Unit = remember(handleCopy) {
                        { entry -> handleCopy(entry.result) }
                    }
                    val onDeleteHistoryStable: (com.example.domain.HistoryEntry) -> Unit = remember(onActionStable) {
                        { entry -> onActionStable(CalculatorAction.DeleteHistoryEntry(entry)) }
                    }
                    val onCopyAllStable: (com.example.domain.HistoryEntry) -> Unit = remember(context, state.settings.separatorStyle, currentLocale, handleCopy) {
                        { entry ->
                            val exprDisplay = NumberFormatter.formatExpression(
                                entry.expression,
                                state.settings.separatorStyle,
                                currentLocale
                            )
                            handleCopy(context.getString(R.string.share_entry_format, exprDisplay, entry.result))
                        }
                    }
                    val onShareStable: (com.example.domain.HistoryEntry) -> Unit = remember(context, state.settings.separatorStyle, currentLocale) {
                        { entry ->
                            val exprDisplay = NumberFormatter.formatExpression(
                                entry.expression,
                                state.settings.separatorStyle,
                                currentLocale
                            )
                            ClipboardHelper.shareCalculation(context, exprDisplay, entry.result)
                        }
                    }

                    if (isTwoPane) {
                        // Adaptive landscape / tablet two-pane layout: calculator + permanent history panel
                        Row(modifier = Modifier.fillMaxSize()) {
                            Column(
                                modifier = Modifier
                                    .weight(1.18f)
                                    .fillMaxHeight()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 6.dp else 8.dp)
                            ) {
                                CalculatorDisplay(
                                    formattedExpression = state.formattedExpression,
                                    displayResult = state.displayResult,
                                    livePreview = state.livePreview,
                                    error = state.error,
                                    isResultDisplayed = state.isResultDisplayed,
                                    hasMemory = state.hasMemory,
                                    formattedMemory = state.formattedMemory,
                                    showHistoryButton = false,
                                    showHistoryDragHandle = false,
                                    onOpenHistory = {},
                                    onOpenSettings = onOpenSettingsStable,
                                    onResultCopy = { handleCopy(state.rawResultForCopy) },
                                    onDisplayCopy = {
                                        handleCopy(state.rawResultForCopy.ifEmpty { state.formattedExpression })
                                    },
                                    onDisplayPaste = handlePaste,
                                    onSwipeDelete = onSwipeDeleteStable,
                                    onSwipeDownOpenHistory = {},
                                    modifier = Modifier.weight(if (isCompactHeight) 0.30f else 0.31f)
                                )

                                CalculatorKeypad(
                                    decimalSeparator = decimalSeparator,
                                    hasMemory = state.hasMemory,
                                    hapticsEnabled = state.settings.hapticsEnabled,
                                    soundEnabled = state.settings.soundEnabled,
                                    compactHeight = isCompactHeight,
                                    onAction = onActionStable,
                                    modifier = Modifier.weight(if (isCompactHeight) 0.70f else 0.69f)
                                )
                            }

                            VerticalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            )

                            HistoryPanel(
                                groups = state.historyGroups,
                                historyEnabled = state.settings.historyEnabled,
                                separatorStyle = state.settings.separatorStyle,
                                showCloseButton = false,
                                onClose = {},
                                onEntryClick = { onActionStable(CalculatorAction.LoadHistoryEntry(it)) },
                                onCopyAll = onCopyAllStable,
                                onCopyResult = onCopyResultStable,
                                onShare = onShareStable,
                                onDelete = onDeleteHistoryStable,
                                onClearAll = onClearAllHistoryStable,
                                onOpenSettings = onOpenSettingsStable,
                                modifier = Modifier
                                    .weight(0.82f)
                                    .fillMaxHeight()
                            )
                        }
                    } else {
                        // Portrait / compact single-pane layout with shared-element style History transition
                        SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
                            AnimatedContent(
                                targetState = showHistoryView,
                                transitionSpec = {
                                    if (targetState) {
                                        (slideInVertically(
                                            animationSpec = spring(dampingRatio = 0.86f, stiffness = 360f),
                                            initialOffsetY = { -it / 5 }
                                        ) + fadeIn(tween(220))) togetherWith
                                            (fadeOut(tween(150)))
                                    } else {
                                        (fadeIn(tween(200))) togetherWith
                                            (slideOutVertically(
                                                animationSpec = tween(220),
                                                targetOffsetY = { -it / 5 }
                                            ) + fadeOut(tween(160)))
                                    }
                                },
                                label = "calc_history_transition"
                            ) { showingHistory ->
                                if (showingHistory) {
                                    BackHandler { showHistoryView = false }
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                            .sharedBounds(
                                                sharedContentState = rememberSharedContentState(key = "calc_surface"),
                                                animatedVisibilityScope = this@AnimatedContent
                                            ),
                                        shape = RoundedCornerShape(28.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        tonalElevation = 1.dp
                                    ) {
                                        HistoryPanel(
                                            groups = state.historyGroups,
                                            historyEnabled = state.settings.historyEnabled,
                                            separatorStyle = state.settings.separatorStyle,
                                            showCloseButton = true,
                                            onClose = onCloseHistoryStable,
                                            onEntryClick = { entry ->
                                                onActionStable(CalculatorAction.LoadHistoryEntry(entry))
                                                showHistoryView = false
                                            },
                                            onCopyAll = onCopyAllStable,
                                            onCopyResult = onCopyResultStable,
                                            onShare = onShareStable,
                                            onDelete = onDeleteHistoryStable,
                                            onClearAll = onClearAllHistoryStable,
                                            onOpenSettings = {
                                                showHistoryView = false
                                                showSettings = true
                                            }
                                        )
                                    }
                                } else {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .weight(0.30f)
                                                .fillMaxWidth()
                                                .sharedBounds(
                                                    sharedContentState = rememberSharedContentState(key = "calc_surface"),
                                                    animatedVisibilityScope = this@AnimatedContent
                                                )
                                        ) {
                                            CalculatorDisplay(
                                                formattedExpression = state.formattedExpression,
                                                displayResult = state.displayResult,
                                                livePreview = state.livePreview,
                                                error = state.error,
                                                isResultDisplayed = state.isResultDisplayed,
                                                hasMemory = state.hasMemory,
                                                formattedMemory = state.formattedMemory,
                                                showHistoryButton = true,
                                                showHistoryDragHandle = true,
                                                onOpenHistory = onOpenHistoryStable,
                                                onOpenSettings = onOpenSettingsStable,
                                                onResultCopy = { handleCopy(state.rawResultForCopy) },
                                                onDisplayCopy = {
                                                    handleCopy(state.rawResultForCopy.ifEmpty { state.formattedExpression })
                                                },
                                                onDisplayPaste = handlePaste,
                                                onSwipeDelete = onSwipeDeleteStable,
                                                onSwipeDownOpenHistory = onOpenHistoryStable,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }

                                        CalculatorKeypad(
                                            decimalSeparator = decimalSeparator,
                                            hasMemory = state.hasMemory,
                                            hapticsEnabled = state.settings.hapticsEnabled,
                                            soundEnabled = state.settings.soundEnabled,
                                            compactHeight = false,
                                            onAction = onActionStable,
                                            modifier = Modifier
                                                .weight(0.70f)
                                                .padding(bottom = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
