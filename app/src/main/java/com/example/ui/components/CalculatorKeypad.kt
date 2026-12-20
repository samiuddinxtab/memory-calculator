package com.example.ui.components

import android.view.HapticFeedbackConstants
import android.view.SoundEffectConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.NumberFormatter
import com.example.ui.CalculatorAction
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalCalculatorKeyColors
import com.example.ui.theme.OutfitFontFamily

/**
 * Stable, memoization-friendly calculator keypad.
 * Receives only primitive flags + decimal separator + callback so typing digits
 * never forces unnecessary recomposition of the entire keypad grid.
 */
@Composable
fun CalculatorKeypad(
    decimalSeparator: Char,
    hasMemory: Boolean,
    hapticsEnabled: Boolean,
    soundEnabled: Boolean,
    compactHeight: Boolean,
    onAction: (CalculatorAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val keyColors = LocalCalculatorKeyColors.current
    val rowSpacing = if (compactHeight) 6.dp else 8.dp
    val colSpacing = if (compactHeight) 6.dp else 8.dp

    // Gently cap font scaling inside compact key caps so labels stay unclipped on 360dp screens at 200% font scale.
    val systemFontScale = LocalDensity.current.fontScale
    val keyScaleFactor = remember(systemFontScale) {
        if (systemFontScale > 1.3f) 1.3f / systemFontScale else 1f
    }

    val triggerFeedback = remember(view, hapticsEnabled, soundEnabled) {
        {
            if (hapticsEnabled) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }
            if (soundEnabled) {
                view.playSoundEffect(SoundEffectConstants.CLICK)
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth()
    ) {
        val memoryHeightRatio = 1.0f
        val mainRowCount = 5
        val gapCount = mainRowCount // 1 gap between memory row and row 1 + 4 gaps between rows 1..5
        val availableKeyHeight = (maxHeight - rowSpacing * gapCount).coerceAtLeast(0.dp)
        val mainKeyHeight = availableKeyHeight / (mainRowCount + memoryHeightRatio)
        val memoryKeyHeight = mainKeyHeight * memoryHeightRatio

        val digitFontSize = ((if (compactHeight) 30f else 38f) * keyScaleFactor).sp
        val doubleZeroFontSize = ((if (compactHeight) 25f else 32f) * keyScaleFactor).sp
        val opFontSize = ((if (compactHeight) 32f else 42f) * keyScaleFactor).sp
        val utilFontSize = ((if (compactHeight) 27f else 33f) * keyScaleFactor).sp
        val pillFontSize = ((memoryKeyHeight.value * 0.40f)
            .coerceIn(16f, 26f) * keyScaleFactor).sp
        val cornerRadius = if (compactHeight) 20.dp else 26.dp

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(rowSpacing)
        ) {
            // Memory pill row: 4 evenly spaced keys (mc | m+ | m- | mr), height = 100% of main key height
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(memoryKeyHeight),
                horizontalArrangement = Arrangement.spacedBy(colSpacing)
            ) {
                PillKey(
                    label = stringResource(R.string.key_mc),
                    contentDesc = stringResource(R.string.cd_memory_clear),
                    tag = "key_mc",
                    containerColor = keyColors.memoryContainer,
                    contentColor = if (hasMemory) keyColors.digitContent else keyColors.memoryContent.copy(alpha = 0.55f),
                    fontSize = pillFontSize,
                    onClick = {
                        triggerFeedback()
                        onAction(CalculatorAction.MemoryClear)
                    },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                PillKey(
                    label = stringResource(R.string.key_m_plus),
                    contentDesc = stringResource(R.string.cd_memory_add),
                    tag = "key_m_plus",
                    containerColor = keyColors.memoryContainer,
                    contentColor = keyColors.digitContent,
                    fontSize = pillFontSize,
                    onClick = {
                        triggerFeedback()
                        onAction(CalculatorAction.MemoryAdd)
                    },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                PillKey(
                    label = stringResource(R.string.key_m_minus),
                    contentDesc = stringResource(R.string.cd_memory_subtract),
                    tag = "key_m_minus",
                    containerColor = keyColors.memoryContainer,
                    contentColor = keyColors.digitContent,
                    fontSize = pillFontSize,
                    onClick = {
                        triggerFeedback()
                        onAction(CalculatorAction.MemorySubtract)
                    },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                PillKey(
                    label = stringResource(R.string.key_mr),
                    contentDesc = stringResource(R.string.cd_memory_recall),
                    tag = "key_mr",
                    containerColor = if (hasMemory) keyColors.memoryActiveContainer else keyColors.memoryContainer,
                    contentColor = if (hasMemory) keyColors.memoryActiveContent else keyColors.memoryContent.copy(alpha = 0.50f),
                    fontSize = pillFontSize,
                    onClick = {
                        triggerFeedback()
                        onAction(CalculatorAction.MemoryRecall)
                    },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }

            // Main 4x5 keypad grid (all rows equal height = mainKeyHeight)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(mainKeyHeight * mainRowCount + rowSpacing * (mainRowCount - 1)),
                verticalArrangement = Arrangement.spacedBy(rowSpacing)
            ) {
            // Row 1: C | . | % | ÷
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(colSpacing)
            ) {
                CalcKeyButton(
                    label = stringResource(R.string.key_clear),
                    contentDesc = stringResource(R.string.cd_key_clear),
                    tag = "key_clear",
                    containerColor = keyColors.clearContainer,
                    contentColor = keyColors.clearContent,
                    fontSize = utilFontSize,
                    fontWeight = FontWeight.Medium,
                    cornerRadius = cornerRadius,
                    elevation = 0.5.dp,
                    onClick = {
                        triggerFeedback()
                        onAction(CalculatorAction.ClearAll)
                    },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                CalcKeyButton(
                    label = decimalSeparator.toString(),
                    contentDesc = stringResource(R.string.cd_key_decimal),
                    tag = "key_decimal",
                    containerColor = keyColors.utilityContainer,
                    contentColor = keyColors.utilityContent,
                    fontSize = opFontSize,
                    fontWeight = FontWeight.SemiBold,
                    cornerRadius = cornerRadius,
                    elevation = 1.dp,
                    onClick = {
                        triggerFeedback()
                        onAction(CalculatorAction.Decimal)
                    },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                CalcKeyButton(
                    label = stringResource(R.string.key_percent),
                    contentDesc = stringResource(R.string.cd_key_percent),
                    tag = "key_percent",
                    containerColor = keyColors.utilityContainer,
                    contentColor = keyColors.utilityContent,
                    fontSize = utilFontSize,
                    fontWeight = FontWeight.Medium,
                    cornerRadius = cornerRadius,
                    elevation = 1.dp,
                    onClick = {
                        triggerFeedback()
                        onAction(CalculatorAction.Percent)
                    },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                CalcKeyButton(
                    label = stringResource(R.string.key_divide),
                    contentDesc = stringResource(R.string.cd_key_divide),
                    tag = "key_divide",
                    containerColor = keyColors.operatorContainer,
                    contentColor = keyColors.operatorContent,
                    fontSize = opFontSize,
                    fontWeight = FontWeight.Medium,
                    cornerRadius = cornerRadius,
                    elevation = 1.5.dp,
                    onClick = {
                        triggerFeedback()
                        onAction(CalculatorAction.Operator(NumberFormatter.CHAR_DIVIDE))
                    },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }

            // Row 2: 7 | 8 | 9 | ×
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(colSpacing)
            ) {
                DigitKey('7', digitFontSize, cornerRadius, triggerFeedback, onAction, Modifier.weight(1f).fillMaxHeight())
                DigitKey('8', digitFontSize, cornerRadius, triggerFeedback, onAction, Modifier.weight(1f).fillMaxHeight())
                DigitKey('9', digitFontSize, cornerRadius, triggerFeedback, onAction, Modifier.weight(1f).fillMaxHeight())
                CalcKeyButton(
                    label = stringResource(R.string.key_multiply),
                    contentDesc = stringResource(R.string.cd_key_multiply),
                    tag = "key_multiply",
                    containerColor = keyColors.operatorContainer,
                    contentColor = keyColors.operatorContent,
                    fontSize = opFontSize,
                    fontWeight = FontWeight.Medium,
                    cornerRadius = cornerRadius,
                    elevation = 1.5.dp,
                    onClick = {
                        triggerFeedback()
                        onAction(CalculatorAction.Operator(NumberFormatter.CHAR_MULTIPLY))
                    },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }

            // Row 3: 4 | 5 | 6 | −
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(colSpacing)
            ) {
                DigitKey('4', digitFontSize, cornerRadius, triggerFeedback, onAction, Modifier.weight(1f).fillMaxHeight())
                DigitKey('5', digitFontSize, cornerRadius, triggerFeedback, onAction, Modifier.weight(1f).fillMaxHeight())
                DigitKey('6', digitFontSize, cornerRadius, triggerFeedback, onAction, Modifier.weight(1f).fillMaxHeight())
                CalcKeyButton(
                    label = stringResource(R.string.key_subtract),
                    contentDesc = stringResource(R.string.cd_key_subtract),
                    tag = "key_subtract",
                    containerColor = keyColors.operatorContainer,
                    contentColor = keyColors.operatorContent,
                    fontSize = opFontSize,
                    fontWeight = FontWeight.Medium,
                    cornerRadius = cornerRadius,
                    elevation = 1.5.dp,
                    onClick = {
                        triggerFeedback()
                        onAction(CalculatorAction.Operator(NumberFormatter.CHAR_MINUS))
                    },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }

            // Row 4: 1 | 2 | 3 | +
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(colSpacing)
            ) {
                DigitKey('1', digitFontSize, cornerRadius, triggerFeedback, onAction, Modifier.weight(1f).fillMaxHeight())
                DigitKey('2', digitFontSize, cornerRadius, triggerFeedback, onAction, Modifier.weight(1f).fillMaxHeight())
                DigitKey('3', digitFontSize, cornerRadius, triggerFeedback, onAction, Modifier.weight(1f).fillMaxHeight())
                CalcKeyButton(
                    label = stringResource(R.string.key_add),
                    contentDesc = stringResource(R.string.cd_key_add),
                    tag = "key_add",
                    containerColor = keyColors.operatorContainer,
                    contentColor = keyColors.operatorContent,
                    fontSize = opFontSize,
                    fontWeight = FontWeight.Medium,
                    cornerRadius = cornerRadius,
                    elevation = 1.5.dp,
                    onClick = {
                        triggerFeedback()
                        onAction(CalculatorAction.Operator(NumberFormatter.CHAR_PLUS))
                    },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }

            // Row 5: 00 | 0 | ⌫ (long-press clears) | =
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(colSpacing)
            ) {
                CalcKeyButton(
                    label = stringResource(R.string.key_double_zero),
                    contentDesc = stringResource(R.string.cd_key_double_zero),
                    tag = "key_00",
                    containerColor = keyColors.digitContainer,
                    contentColor = keyColors.digitContent,
                    fontSize = doubleZeroFontSize,
                    fontWeight = FontWeight.Medium,
                    cornerRadius = cornerRadius,
                    elevation = 1.dp,
                    onClick = {
                        triggerFeedback()
                        onAction(CalculatorAction.DoubleZero)
                    },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                DigitKey('0', digitFontSize, cornerRadius, triggerFeedback, onAction, Modifier.weight(1f).fillMaxHeight())
                CalcKeyButton(
                    label = null,
                    contentDesc = stringResource(R.string.cd_key_backspace),
                    tag = "key_backspace",
                    containerColor = keyColors.digitContainer,
                    contentColor = keyColors.digitContent,
                    fontSize = digitFontSize,
                    fontWeight = FontWeight.Medium,
                    cornerRadius = cornerRadius,
                    elevation = 1.dp,
                    onClick = {
                        triggerFeedback()
                        onAction(CalculatorAction.Backspace)
                    },
                    onLongClickLabel = stringResource(R.string.cd_key_clear),
                    onLongClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        if (soundEnabled) view.playSoundEffect(SoundEffectConstants.CLICK)
                        onAction(CalculatorAction.ClearAll)
                    },
                    iconContent = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Backspace,
                            contentDescription = null,
                            modifier = Modifier.size(if (compactHeight) 26.dp else 31.dp)
                        )
                    },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                CalcKeyButton(
                    label = stringResource(R.string.key_equals),
                    contentDesc = stringResource(R.string.cd_key_equals),
                    tag = "key_equals",
                    containerColor = keyColors.equalsContainer,
                    contentColor = keyColors.equalsContent,
                    fontSize = (opFontSize.value * 1.08f).sp,
                    fontWeight = FontWeight.Bold,
                    cornerRadius = cornerRadius,
                    elevation = 4.dp,
                    onClick = {
                        triggerFeedback()
                        onAction(CalculatorAction.Equals)
                    },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }
        }
    }
}

@Composable
private fun DigitKey(
    digit: Char,
    fontSize: TextUnit,
    cornerRadius: Dp,
    triggerFeedback: () -> Unit,
    onAction: (CalculatorAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val keyColors = LocalCalculatorKeyColors.current
    CalcKeyButton(
        label = digit.toString(),
        contentDesc = stringResource(R.string.cd_digit_format, digit.toString()),
        tag = "key_$digit",
        containerColor = keyColors.digitContainer,
        contentColor = keyColors.digitContent,
        fontSize = fontSize,
        fontWeight = FontWeight.Medium,
        cornerRadius = cornerRadius,
        elevation = 1.dp,
        onClick = {
            triggerFeedback()
            onAction(CalculatorAction.Digit(digit))
        },
        modifier = modifier
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PillKey(
    label: String,
    contentDesc: String,
    tag: String,
    containerColor: Color,
    contentColor: Color,
    fontSize: TextUnit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 650f),
        label = "pill_scale"
    )

    Surface(
        modifier = modifier
            .scale(scale)
            .testTag(tag)
            .semantics { contentDescription = contentDesc },
        shape = CircleShape,
        color = containerColor,
        tonalElevation = 1.dp,
        shadowElevation = 0.5.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = ripple(bounded = true),
                    role = Role.Button,
                    onClick = onClick
                )
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = fontSize,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CalcKeyButton(
    label: String?,
    contentDesc: String,
    tag: String,
    containerColor: Color,
    contentColor: Color,
    fontSize: TextUnit,
    fontWeight: FontWeight,
    cornerRadius: Dp,
    elevation: Dp,
    onClick: () -> Unit,
    onLongClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    iconContent: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 600f),
        label = "key_scale"
    )

    Surface(
        modifier = modifier
            .scale(scale)
            .testTag(tag)
            .semantics { contentDescription = contentDesc },
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        contentColor = contentColor,
        shadowElevation = elevation
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = ripple(bounded = true, color = contentColor.copy(alpha = 0.24f)),
                    role = Role.Button,
                    onClick = onClick,
                    onLongClickLabel = onLongClickLabel,
                    onLongClick = onLongClick
                )
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            if (iconContent != null) {
                iconContent()
            } else if (label != null) {
                Text(
                    text = label,
                    fontFamily = OutfitFontFamily,
                    fontWeight = fontWeight,
                    fontSize = fontSize,
                    color = contentColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}
