package com.example.domain

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Pure Kotlin locale-aware formatter and paste sanitizer for the calculator.
 * Uses [BigDecimal] exclusively and never converts values through Double.
 */
object NumberFormatter {

    const val CHAR_PLUS = '+'
    const val CHAR_MINUS = '−'
    const val CHAR_MULTIPLY = '×'
    const val CHAR_DIVIDE = '÷'
    const val CHAR_PERCENT = '%'
    const val CHAR_OPEN_PAREN = '('
    const val CHAR_CLOSE_PAREN = ')'
    const val CHAR_DOT = '.'

    private val DISPLAY_MATH_CONTEXT = MathContext(12, RoundingMode.HALF_UP)
    private val SCIENTIFIC_HIGH_THRESHOLD = BigDecimal("1E12")
    private val SCIENTIFIC_LOW_THRESHOLD = BigDecimal("1E-9")
    private val HUNDRED = BigDecimal("100")
    private const val MAX_RAW_PASTE_LENGTH = 2048

    data class Symbols(
        val decimalSeparator: Char,
        val groupingSeparator: Char?,
        val useIndianGrouping: Boolean = false
    )

    /**
     * Resolves the effective decimal and thousands separator for the given style and locale.
     */
    fun resolveSymbols(
        style: SeparatorStyle,
        locale: Locale = Locale.getDefault()
    ): Symbols {
        return when (style) {
            SeparatorStyle.INDIAN -> Symbols(
                decimalSeparator = '.',
                groupingSeparator = ',',
                useIndianGrouping = true
            )
            SeparatorStyle.LOCALE -> {
                val dfs = DecimalFormatSymbols.getInstance(locale)
                Symbols(
                    decimalSeparator = dfs.decimalSeparator,
                    groupingSeparator = dfs.groupingSeparator,
                    useIndianGrouping = locale.country.equals("IN", ignoreCase = true)
                )
            }
            SeparatorStyle.COMMA -> Symbols(decimalSeparator = '.', groupingSeparator = ',')
            SeparatorStyle.SPACE -> Symbols(decimalSeparator = '.', groupingSeparator = '\u2009')
            SeparatorStyle.PERIOD -> Symbols(decimalSeparator = ',', groupingSeparator = '.')
            SeparatorStyle.NONE -> Symbols(decimalSeparator = '.', groupingSeparator = null)
        }
    }

    /**
     * Formats a [BigDecimal] result according to precision and separator preferences.
     * Caps output at ~12 significant digits and switches to scientific notation for
     * very large (>= 1e12) or very tiny (< 1e-9) magnitudes.
     */
    fun formatResult(
        value: BigDecimal,
        precision: DecimalPrecision = DecimalPrecision.AUTO,
        separatorStyle: SeparatorStyle = SeparatorStyle.INDIAN,
        locale: Locale = Locale.getDefault()
    ): String {
        val normalized = normalizeZero(value)
        if (normalized.compareTo(BigDecimal.ZERO) == 0) {
            return if (precision.fixedScale != null) {
                val symbols = resolveSymbols(separatorStyle, locale)
                "0${symbols.decimalSeparator}${"0".repeat(precision.fixedScale)}"
            } else {
                "0"
            }
        }

        val absVal = normalized.abs()
        val useScientific = absVal >= SCIENTIFIC_HIGH_THRESHOLD || absVal < SCIENTIFIC_LOW_THRESHOLD
        val symbols = resolveSymbols(separatorStyle, locale)

        if (useScientific) {
            val rounded = normalized.round(DISPLAY_MATH_CONTEXT).stripTrailingZeros()
            return formatScientific(rounded, symbols.decimalSeparator)
        }

        val formattedPlain = if (precision.fixedScale != null) {
            normalized.setScale(precision.fixedScale, RoundingMode.HALF_UP).toPlainString()
        } else {
            val rounded = normalizeZero(normalized.round(DISPLAY_MATH_CONTEXT).stripTrailingZeros())
            rounded.toPlainString()
        }

        return formatNumberString(formattedPlain, symbols)
    }

    /**
     * Formats a canonical expression (using ASCII '.', '−', '×', '÷', '+', etc.) into
     * a display string with thousands grouping and localized decimal points.
     */
    fun formatExpression(
        canonicalExpression: String,
        separatorStyle: SeparatorStyle = SeparatorStyle.INDIAN,
        locale: Locale = Locale.getDefault()
    ): String {
        if (canonicalExpression.isEmpty()) return ""
        val symbols = resolveSymbols(separatorStyle, locale)
        val out = StringBuilder(canonicalExpression.length + 8)
        var i = 0
        while (i < canonicalExpression.length) {
            val ch = canonicalExpression[i]
            if (ch.isDigit() || ch == CHAR_DOT) {
                val start = i
                while (i < canonicalExpression.length &&
                    (canonicalExpression[i].isDigit() || canonicalExpression[i] == CHAR_DOT)
                ) {
                    i++
                }
                val numToken = canonicalExpression.substring(start, i)
                out.append(formatNumberString(numToken, symbols))
            } else if (ch == 'E' && i + 1 < canonicalExpression.length &&
                (canonicalExpression[i + 1] == '+' || canonicalExpression[i + 1] == '-' ||
                    canonicalExpression[i + 1] == CHAR_MINUS || canonicalExpression[i + 1].isDigit())
            ) {
                // Keep scientific notation exponents ungrouped
                out.append('E')
                i++
                if (i < canonicalExpression.length && (canonicalExpression[i] == '+' || canonicalExpression[i] == '-' || canonicalExpression[i] == CHAR_MINUS)) {
                    out.append(if (canonicalExpression[i] == CHAR_MINUS) '-' else canonicalExpression[i])
                    i++
                }
                while (i < canonicalExpression.length && canonicalExpression[i].isDigit()) {
                    out.append(canonicalExpression[i])
                    i++
                }
            } else {
                out.append(ch)
                i++
            }
        }
        return out.toString()
    }

    /**
     * Produces a clean canonical string for a [BigDecimal] suitable for placing back into
     * an expression (ASCII '.', no grouping separators, trailing zeros stripped).
     */
    fun toCanonicalString(value: BigDecimal): String {
        val normalized = normalizeZero(value.round(DISPLAY_MATH_CONTEXT).stripTrailingZeros())
        if (normalized.compareTo(BigDecimal.ZERO) == 0) return "0"
        val absVal = normalized.abs()
        return if (absVal >= SCIENTIFIC_HIGH_THRESHOLD || absVal < SCIENTIFIC_LOW_THRESHOLD) {
            // Keep plain string if small enough to be safely editable, else scientific
            formatScientific(normalized, '.')
        } else {
            normalized.toPlainString()
        }
    }

    /**
     * Formats a raw numeric string (with optional leading '-' / '−' and optional '.')
     * with grouping separators on the integer part and localized decimal separator.
     */
    internal fun formatNumberString(raw: String, symbols: Symbols): String {
        if (raw.isEmpty()) return ""
        val negative = raw.startsWith('-') || raw.startsWith(CHAR_MINUS)
        val unsigned = if (negative) raw.substring(1) else raw
        val dotIndex = unsigned.indexOf('.')
        val intPart = if (dotIndex >= 0) unsigned.substring(0, dotIndex) else unsigned
        val fracPart = if (dotIndex >= 0) unsigned.substring(dotIndex + 1) else null

        val groupedInt = if (symbols.groupingSeparator != null && intPart.length > 3) {
            val sb = StringBuilder(intPart.length + intPart.length / 2)
            if (symbols.useIndianGrouping) {
                // Indian system: keep the last 3 digits, then group preceding digits in pairs (e.g. 5,24,895)
                val lastThreeStart = intPart.length - 3
                val prefix = intPart.substring(0, lastThreeStart)
                var count = 0
                val reversedPrefix = StringBuilder(prefix.length + prefix.length / 2)
                for (idx in prefix.length - 1 downTo 0) {
                    if (count > 0 && count % 2 == 0) {
                        reversedPrefix.append(symbols.groupingSeparator)
                    }
                    reversedPrefix.append(prefix[idx])
                    count++
                }
                sb.append(reversedPrefix.reverse())
                sb.append(symbols.groupingSeparator)
                sb.append(intPart.substring(lastThreeStart))
                sb.toString()
            } else {
                var count = 0
                for (idx in intPart.length - 1 downTo 0) {
                    if (count > 0 && count % 3 == 0) {
                        sb.append(symbols.groupingSeparator)
                    }
                    sb.append(intPart[idx])
                    count++
                }
                sb.reverse().toString()
            }
        } else {
            intPart
        }

        val result = StringBuilder()
        if (negative) result.append(CHAR_MINUS)
        result.append(groupedInt)
        if (dotIndex >= 0) {
            result.append(symbols.decimalSeparator)
            if (fracPart != null) result.append(fracPart)
        }
        return result.toString()
    }

    private fun formatScientific(value: BigDecimal, decimalSeparator: Char): String {
        val unscaled = value.stripTrailingZeros()
        val unscaledDigits = unscaled.unscaledValue().abs().toString()
        val exponent = unscaledDigits.length.toLong() - 1L - unscaled.scale().toLong()
        val sign = if (unscaled.signum() < 0) "$CHAR_MINUS" else ""
        val mantissa = if (unscaledDigits.length == 1) {
            unscaledDigits
        } else {
            "${unscaledDigits[0]}$decimalSeparator${unscaledDigits.substring(1)}"
        }
        val expSign = if (exponent >= 0L) "+" else "-"
        return "$sign${mantissa}E$expSign${kotlin.math.abs(exponent)}"
    }

    /**
     * Normalizes negative zero to positive zero.
     */
    fun normalizeZero(value: BigDecimal): BigDecimal {
        return if (value.compareTo(BigDecimal.ZERO) == 0) BigDecimal.ZERO else value
    }

    /**
     * Sanitizes clipboard text before pasting into the calculator expression.
     * Strips letters, currency symbols, and whitespace; interprets commas and periods
     * based on structure and locale; maps common ASCII operators to canonical symbols.
     */
    fun sanitizePasteInput(
        raw: String,
        locale: Locale = Locale.getDefault()
    ): String {
        if (raw.isBlank()) return ""
        val dfs = DecimalFormatSymbols.getInstance(locale)
        val localeDecimal = dfs.decimalSeparator

        // Cap oversized clipboard payloads early to keep main-thread processing instantaneous
        val pre = raw.take(MAX_RAW_PASTE_LENGTH)
            .trim()
            .replace('*', CHAR_MULTIPLY)
            .replace('x', CHAR_MULTIPLY)
            .replace('X', CHAR_MULTIPLY)
            .replace('/', CHAR_DIVIDE)
            .replace('-', CHAR_MINUS)
            .replace('–', CHAR_MINUS)
            .replace('—', CHAR_MINUS)
            .replace('\u00A0', ' ')
            .replace('\u2009', ' ')

        // Keep digits, separators (.,), operators, parentheses, percent, and valid scientific 'E±digits'
        val filtered = buildString {
            var idx = 0
            while (idx < pre.length) {
                val ch = pre[idx]
                when {
                    ch.isDigit() ||
                        ch == '.' || ch == ',' ||
                        ch == CHAR_PLUS || ch == CHAR_MINUS ||
                        ch == CHAR_MULTIPLY || ch == CHAR_DIVIDE ||
                        ch == CHAR_OPEN_PAREN || ch == CHAR_CLOSE_PAREN ||
                        ch == CHAR_PERCENT -> {
                        append(ch)
                        idx++
                    }
                    (ch == 'E' || ch == 'e') && isNotEmpty() && last().isDigit() -> {
                        var expIdx = idx + 1
                        val signChar = if (expIdx < pre.length && (pre[expIdx] == CHAR_PLUS || pre[expIdx] == CHAR_MINUS)) {
                            pre[expIdx++].let { if (it == CHAR_MINUS) '-' else '+' }
                        } else {
                            '+'
                        }
                        val digitsStart = expIdx
                        while (expIdx < pre.length && pre[expIdx].isDigit()) {
                            expIdx++
                        }
                        if (expIdx > digitsStart) {
                            append('E')
                            append(signChar)
                            append(pre.substring(digitsStart, expIdx))
                            idx = expIdx
                        } else {
                            idx++
                        }
                    }
                    else -> idx++
                }
            }
        }

        if (filtered.isEmpty()) return ""

        // Process each numeric segment independently to resolve thousands vs decimal separators
        val out = StringBuilder()
        var i = 0
        while (i < filtered.length) {
            val ch = filtered[i]
            if (ch.isDigit() || ch == '.' || ch == ',') {
                val start = i
                while (i < filtered.length &&
                    (filtered[i].isDigit() || filtered[i] == '.' || filtered[i] == ',')
                ) {
                    i++
                }
                val token = filtered.substring(start, i)
                out.append(normalizeNumberToken(token, localeDecimal))
            } else if (ch == 'E' && i + 1 < filtered.length) {
                // Keep scientific exponent untouched
                out.append('E')
                i++
                if (i < filtered.length && (filtered[i] == '+' || filtered[i] == '-')) {
                    out.append(filtered[i])
                    i++
                }
                while (i < filtered.length && filtered[i].isDigit()) {
                    out.append(filtered[i])
                    i++
                }
            } else {
                out.append(ch)
                i++
            }
        }

        return out.toString()
    }

    private fun normalizeNumberToken(token: String, localeDecimal: Char): String {
        val lastDot = token.lastIndexOf('.')
        val lastComma = token.lastIndexOf(',')

        val decimalChar: Char? = when {
            lastDot >= 0 && lastComma >= 0 -> if (lastDot > lastComma) '.' else ','
            lastDot >= 0 -> {
                val dotCount = token.count { it == '.' }
                if (dotCount > 1) null else if (localeDecimal == ',' && token.length - lastDot - 1 == 3) null else '.'
            }
            lastComma >= 0 -> {
                val commaCount = token.count { it == ',' }
                if (commaCount > 1) null else {
                    val digitsAfter = token.length - lastComma - 1
                    if (localeDecimal == ',' || digitsAfter != 3) ',' else null
                }
            }
            else -> null
        }

        val sb = StringBuilder()
        var usedDecimal = false
        for (idx in token.indices) {
            val c = token[idx]
            when {
                c.isDigit() -> sb.append(c)
                decimalChar != null && c == decimalChar -> {
                    val isLast = (c == '.' && idx == lastDot) || (c == ',' && idx == lastComma)
                    if (isLast && !usedDecimal) {
                        sb.append('.')
                        usedDecimal = true
                    }
                }
            }
        }
        return sb.toString()
    }

    /**
     * Helper to convert a percentage number into a decimal factor (x / 100).
     */
    fun toPercentFactor(value: BigDecimal, mathContext: MathContext): BigDecimal {
        return value.divide(HUNDRED, mathContext)
    }
}
