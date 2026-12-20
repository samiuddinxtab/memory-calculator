package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.CalculationError
import com.example.ui.theme.LocalCalculatorKeyColors
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.TabularFeatures
import kotlin.math.abs

/**
 * Full-height calculation display card featuring:
 * - Embedded top row with animated memory chip ("m = 5,465") on the left
 *   and History + Settings icon buttons on the right (replacing a separate header bar)
 * - Smoothly auto-shrinking (64sp -> 24sp), horizontally scrollable expression line with swipe-to-delete
 * - Live preview / large result line with TalkBack live region and tap-to-copy
 * - Long-press Copy/Paste context menu
 * - Swipe-down gesture and visual drag handle to open History
 */
@Composable
fun CalculatorDisplay(
    formattedExpression: String,
    displayResult: String,
    livePreview: String,
    error: CalculationError,
    isResultDisplayed: Boolean,
    hasMemory: Boolean,
    formattedMemory: String,
    showHistoryButton: Boolean,
    showHistoryDragHandle: Boolean,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onResultCopy: () -> Unit,
    onDisplayCopy: () -> Unit,
    onDisplayPaste: () -> Unit,
    onSwipeDelete: () -> Unit,
    onSwipeDownOpenHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val keyColors = LocalCalculatorKeyColors.current
    var showContextMenu by remember { mutableStateOf(false) }
    var verticalDragAccum by remember { mutableFloatStateOf(0f) }
    var horizontalDragAccum by remember { mutableFloatStateOf(0f) }
    val exprScrollState = rememberScrollState()

    val currentOnSwipeDelete by rememberUpdatedState(onSwipeDelete)
    val currentOnSwipeDownOpenHistory by rememberUpdatedState(onSwipeDownOpenHistory)

    val errorMessage = when (error) {
        CalculationError.DIVIDE_BY_ZERO -> stringResource(R.string.error_divide_by_zero)
        CalculationError.INVALID_EXPRESSION -> stringResource(R.string.error_invalid_expression)
        CalculationError.OVERFLOW -> stringResource(R.string.error_overflow)
        CalculationError.NONE -> ""
    }

    LaunchedEffect(formattedExpression) {
        if (exprScrollState.value != exprScrollState.maxValue) {
            exprScrollState.animateScrollTo(exprScrollState.maxValue)
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("calculator_display_surface")
            .pointerInput(showHistoryDragHandle) {
                if (showHistoryDragHandle) {
                    detectVerticalDragGestures(
                        onDragStart = { verticalDragAccum = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            verticalDragAccum += dragAmount
                            if (verticalDragAccum > 90f) {
                                verticalDragAccum = -1000f
                                currentOnSwipeDownOpenHistory()
                            }
                        }
                    )
                }
            },
        color = keyColors.displaySurface,
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        tonalElevation = 1.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onLongPress = { showContextMenu = true }
                    )
                }
                .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 10.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.Bottom,
                horizontalAlignment = Alignment.End
            ) {
                // Embedded top action row: Memory chip (left) + History & Settings icons (right)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = hasMemory,
                            enter = fadeIn(tween(180)) + scaleIn(
                                initialScale = 0.88f,
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = 500f)
                            ),
                            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.9f)
                        ) {
                            val memoryDesc = stringResource(R.string.cd_memory_indicator, formattedMemory)
                            Surface(
                                color = keyColors.memoryChipContainer,
                                shape = CircleShape,
                                border = BorderStroke(
                                    1.dp,
                                    keyColors.memoryChipContent.copy(alpha = 0.18f)
                                ),
                                modifier = Modifier
                                    .testTag("memory_indicator_chip")
                                    .semantics { contentDescription = memoryDesc }
                            ) {
                                Text(
                                    text = stringResource(R.string.memory_indicator_format, formattedMemory),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = TabularFeatures
                                    ),
                                    color = keyColors.memoryChipContent,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (showHistoryButton) {
                        IconButton(
                            onClick = onOpenHistory,
                            modifier = Modifier.testTag("action_open_history")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = stringResource(R.string.cd_open_history),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("action_open_settings")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.cd_open_settings),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f, fill = true))

                // Expression line: smoothly auto-shrinking (64sp -> 24sp), horizontally scrollable
                val exprText = formattedExpression.ifEmpty {
                    if (!isResultDisplayed && error == CalculationError.NONE) "0" else ""
                }
                val exprCd = if (formattedExpression.isEmpty()) {
                    stringResource(R.string.cd_display_empty)
                } else {
                    stringResource(R.string.cd_display_expression, formattedExpression)
                }
                val deleteHint = stringResource(R.string.cd_swipe_to_delete_hint)
                val exprWithHintCd = stringResource(R.string.cd_display_expression_with_hint, exprCd, deleteHint)

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 12.dp)
                        .testTag("expression_container")
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures(
                                onDragStart = { horizontalDragAccum = 0f },
                                onHorizontalDrag = { _, dragAmount ->
                                    horizontalDragAccum += dragAmount
                                },
                                onDragEnd = {
                                    if (abs(horizontalDragAccum) > 72f) {
                                        currentOnSwipeDelete()
                                    }
                                    horizontalDragAccum = 0f
                                }
                            )
                        }
                        .semantics {
                            contentDescription = exprWithHintCd
                        },
                    contentAlignment = Alignment.CenterEnd
                ) {
                    val exprLength = exprText.length
                    val targetExprSp = remember(exprLength, isResultDisplayed) {
                        if (isResultDisplayed) {
                            when {
                                exprLength <= 14 -> 26f
                                exprLength <= 22 -> 24f
                                else -> 24f
                            }
                        } else {
                            when {
                                exprLength <= 6 -> 64f
                                exprLength <= 8 -> 56f
                                exprLength <= 10 -> 48f
                                exprLength <= 13 -> 40f
                                exprLength <= 17 -> 32f
                                exprLength <= 22 -> 28f
                                else -> 24f
                            }
                        }
                    }
                    val animatedExprSp by animateFloatAsState(
                        targetValue = targetExprSp,
                        animationSpec = spring(
                            dampingRatio = 0.85f,
                            stiffness = 440f
                        ),
                        label = "expr_font_size"
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(exprScrollState, reverseScrolling = false),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = exprText,
                            fontFamily = OutfitFontFamily,
                            fontWeight = if (isResultDisplayed) FontWeight.Normal else FontWeight.Medium,
                            fontSize = animatedExprSp.sp,
                            lineHeight = (animatedExprSp * 1.12f).sp,
                            color = if (isResultDisplayed) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            softWrap = false,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFeatureSettings = TabularFeatures
                            ),
                            modifier = Modifier.testTag("expression_text")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Result / live preview / error row with TalkBack live region and tap-to-copy
                val primaryResultText = when {
                    error != CalculationError.NONE -> errorMessage
                    isResultDisplayed -> displayResult
                    livePreview.isNotEmpty() -> livePreview
                    else -> ""
                }
                val isErrorState = error != CalculationError.NONE
                val isLivePreviewOnly = !isResultDisplayed && !isErrorState && livePreview.isNotEmpty()
                val resultCd = if (primaryResultText.isNotEmpty()) {
                    stringResource(R.string.cd_display_result, primaryResultText)
                } else {
                    ""
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 12.dp)
                        .height(58.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .then(
                            if (primaryResultText.isNotEmpty() && !isErrorState) {
                                Modifier.clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(bounded = true),
                                    onClickLabel = stringResource(R.string.hint_tap_to_copy),
                                    onClick = onResultCopy
                                )
                            } else {
                                Modifier
                            }
                        )
                        .semantics {
                            liveRegion = LiveRegionMode.Polite
                            if (resultCd.isNotEmpty()) contentDescription = resultCd
                        }
                        .testTag("result_container"),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    AnimatedContent(
                        targetState = Triple(primaryResultText, isResultDisplayed, isErrorState),
                        transitionSpec = {
                            fadeIn(animationSpec = tween(160)) togetherWith fadeOut(animationSpec = tween(100))
                        },
                        label = "result_fade"
                    ) { (text, finalShown, errShown) ->
                        if (text.isNotEmpty()) {
                            val resultFontSize = when {
                                errShown -> 24.sp
                                finalShown && text.length <= 10 -> 50.sp
                                finalShown && text.length <= 14 -> 38.sp
                                finalShown -> 30.sp
                                isLivePreviewOnly -> 28.sp
                                else -> 28.sp
                            }
                            Text(
                                text = text,
                                fontFamily = OutfitFontFamily,
                                fontWeight = if (finalShown) FontWeight.SemiBold else FontWeight.Normal,
                                fontSize = resultFontSize,
                                lineHeight = (resultFontSize.value * 1.1f).sp,
                                color = when {
                                    errShown -> MaterialTheme.colorScheme.error
                                    finalShown -> MaterialTheme.colorScheme.onSurface
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.End,
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontFeatureSettings = TabularFeatures
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("result_text")
                            )
                        }
                    }
                }

                if (showHistoryDragHandle) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )
                    }
                }
            }

            // Long-press Copy / Paste dropdown menu
            DropdownMenu(
                expanded = showContextMenu,
                onDismissRequest = { showContextMenu = false }
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.menu_copy)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null
                        )
                    },
                    onClick = {
                        showContextMenu = false
                        onDisplayCopy()
                    },
                    modifier = Modifier.testTag("display_menu_copy")
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.menu_paste)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.ContentPaste,
                            contentDescription = null
                        )
                    },
                    onClick = {
                        showContextMenu = false
                        onDisplayPaste()
                    },
                    modifier = Modifier.testTag("display_menu_paste")
                )
            }
        }
    }
}
