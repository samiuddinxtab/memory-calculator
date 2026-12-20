package com.example.domain

import com.example.domain.NumberFormatter.CHAR_CLOSE_PAREN
import com.example.domain.NumberFormatter.CHAR_DIVIDE
import com.example.domain.NumberFormatter.CHAR_DOT
import com.example.domain.NumberFormatter.CHAR_MINUS
import com.example.domain.NumberFormatter.CHAR_MULTIPLY
import com.example.domain.NumberFormatter.CHAR_OPEN_PAREN
import com.example.domain.NumberFormatter.CHAR_PERCENT
import com.example.domain.NumberFormatter.CHAR_PLUS
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * Pure Kotlin recursive-descent basic calculator engine using [BigDecimal] throughout.
 *
 * Supported features:
 * - Basic operators: +, −, ×, ÷
 * - Operator precedence: × and ÷ before + and −
 * - Parentheses (for pasted expressions, history, and engine tests) with auto-closing of unmatched '('
 * - Implicit multiplication: e.g. 2(3), (2)(3), 50%(200)
 * - Unary plus/minus: e.g. -(-5) = 5, 5×-3 = -15
 * - Duplicate operator collapsing: e.g. "5++3" -> "5+3"
 * - Real phone-calculator percent semantics:
 *   - 50% = 0.5
 *   - 200 + 10% = 220
 *   - 200 − 10% = 180
 *   - 200 × 10% = 20
 *   - 200 ÷ 10% = 2000
 * - Safe division-by-zero handling (returns [CalculationError.DIVIDE_BY_ZERO])
 * - Input manipulation helpers preventing invalid states like "007", "1.2.3", or "5+×"
 * - Repeated "=" extraction and evaluation
 */
class CalculatorEngine {

    companion object {
        // IEEE decimal128 internal precision (34 significant digits) so 0.1+0.2 == 0.3
        // and 1÷3×3 == 1 accurately before display rounding to 12 significant digits.
        private val INTERNAL_MC = MathContext(34, RoundingMode.HALF_UP)
        private val HUNDRED = BigDecimal("100")
        const val MAX_EXPRESSION_LENGTH = 200
    }

    private sealed interface Token {
        data class NumberToken(val value: BigDecimal, val raw: String) : Token
        data class OpToken(val op: Char) : Token
        data object OpenParen : Token
        data object CloseParen : Token
        data object Percent : Token
    }

    private data class EvalNode(
        val value: BigDecimal,
        val isPercentTerm: Boolean = false,
        val percentFactor: BigDecimal? = null
    )

    private class DivisionByZeroException : RuntimeException()
    private class InvalidExpressionException : RuntimeException()

    /**
     * Evaluates an expression string using [BigDecimal].
     * Automatically collapses duplicate binary operators like "5++3" and closes unmatched '('.
     */
    fun evaluate(rawExpression: String): CalculationResult {
        val normalized = normalizeInput(rawExpression)
        if (normalized.isEmpty()) return CalculationResult.Empty

        val trimmed = trimTrailingOperatorsForEvaluation(normalized)
        if (trimmed.isEmpty()) return CalculationResult.Empty

        val autoClosed = autoCloseParentheses(trimmed)
        val tokens = try {
            tokenize(autoClosed)
        } catch (_: InvalidExpressionException) {
            return CalculationResult.Error(CalculationError.INVALID_EXPRESSION)
        }

        if (tokens.isEmpty()) return CalculationResult.Empty

        return try {
            val parser = Parser(tokens)
            val result = parser.parseExpression()
            if (!parser.isAtEnd()) {
                CalculationResult.Error(CalculationError.INVALID_EXPRESSION)
            } else {
                CalculationResult.Success(NumberFormatter.normalizeZero(result.value))
            }
        } catch (_: DivisionByZeroException) {
            CalculationResult.Error(CalculationError.DIVIDE_BY_ZERO)
        } catch (_: ArithmeticException) {
            CalculationResult.Error(CalculationError.OVERFLOW)
        } catch (_: InvalidExpressionException) {
            CalculationResult.Error(CalculationError.INVALID_EXPRESSION)
        }
    }

    /**
     * Returns true if the expression contains an evaluable operator, parenthesis, or percent.
     */
    fun shouldShowLivePreview(expression: String): Boolean {
        val norm = normalizeInput(expression)
        if (norm.isEmpty()) return false
        return norm.any {
            it == CHAR_PLUS || it == CHAR_MINUS || it == CHAR_MULTIPLY ||
                it == CHAR_DIVIDE || it == CHAR_PERCENT ||
                it == CHAR_OPEN_PAREN || it == CHAR_CLOSE_PAREN
        } && !isJustSignedNumber(norm)
    }

    private fun isJustSignedNumber(norm: String): Boolean {
        val stripped = if (norm.startsWith(CHAR_MINUS) || norm.startsWith(CHAR_PLUS)) {
            norm.substring(1)
        } else {
            return false
        }
        return stripped.isNotEmpty() && stripped.all { it.isDigit() || it == CHAR_DOT }
    }

    /**
     * Appends a digit ('0'..'9') with leading-zero protection and implicit multiplication after ')' or '%'.
     */
    fun appendDigit(expression: String, digit: Char): String {
        if (expression.length >= MAX_EXPRESSION_LENGTH || !digit.isDigit()) return expression
        if (expression.isEmpty()) return digit.toString()

        val last = expression.last()
        if (last == CHAR_CLOSE_PAREN || last == CHAR_PERCENT) {
            return "$expression$CHAR_MULTIPLY$digit"
        }

        // Do not append digits directly onto a scientific-notation exponent (e.g. 1.23E+15)
        if (endsWithScientificNumber(expression)) {
            return if (expression.length + 2 <= MAX_EXPRESSION_LENGTH) {
                "$expression$CHAR_MULTIPLY$digit"
            } else {
                expression
            }
        }

        // Prevent leading zeros like "007"
        val currentNum = currentNumberSegment(expression)
        if (currentNum == "0") {
            return if (digit == '0') {
                expression
            } else {
                expression.dropLast(1) + digit
            }
        }

        return expression + digit
    }

    /**
     * Appends two zeros ("00") when extending an existing non-zero number or fractional value.
     * If the expression is empty or starting a new number, appends a single "0" so there are
     * no leading zeros. If the current number is already a standalone "0", leaves it unchanged.
     */
    fun appendDoubleZero(expression: String): String {
        if (expression.length >= MAX_EXPRESSION_LENGTH) return expression
        if (expression.isEmpty()) return "0"

        val last = expression.last()
        if (last == CHAR_CLOSE_PAREN || last == CHAR_PERCENT || endsWithScientificNumber(expression)) {
            return if (expression.length + 2 <= MAX_EXPRESSION_LENGTH) {
                "$expression${CHAR_MULTIPLY}0"
            } else {
                expression
            }
        }
        if (isBinaryOperator(last) || last == CHAR_OPEN_PAREN) {
            return "${expression}0"
        }

        val currentNum = currentNumberSegment(expression)
        if (currentNum == "0") {
            return expression
        }

        return if (expression.length + 2 <= MAX_EXPRESSION_LENGTH) {
            "${expression}00"
        } else {
            "${expression}0"
        }
    }

    /**
     * Appends a decimal point, preventing multiple decimal points inside the same number.
     */
    fun appendDecimal(expression: String): String {
        if (expression.length >= MAX_EXPRESSION_LENGTH) return expression
        if (expression.isEmpty()) return "0$CHAR_DOT"

        val last = expression.last()
        if (last == CHAR_CLOSE_PAREN || last == CHAR_PERCENT || endsWithScientificNumber(expression)) {
            return if (expression.length + 3 <= MAX_EXPRESSION_LENGTH) {
                "$expression${CHAR_MULTIPLY}0$CHAR_DOT"
            } else {
                expression
            }
        }
        if (isBinaryOperator(last) || last == CHAR_OPEN_PAREN) {
            return "${expression}0$CHAR_DOT"
        }

        val currentNum = currentNumberSegment(expression)
        if (currentNum.contains(CHAR_DOT)) return expression
        return expression + CHAR_DOT
    }

    /**
     * Appends a binary operator (+, −, ×, ÷), replacing a trailing operator if present.
     */
    fun appendOperator(expression: String, operator: Char): String {
        val op = normalizeOperatorChar(operator)
        if (!isBinaryOperator(op)) return expression

        if (expression.isEmpty()) {
            return if (op == CHAR_MINUS) "$CHAR_MINUS" else ""
        }

        val last = expression.last()
        if (last == CHAR_OPEN_PAREN) {
            return if (op == CHAR_MINUS) "$expression$CHAR_MINUS" else expression
        }

        if (isBinaryOperator(last)) {
            if (expression.length == 1 && last == CHAR_MINUS && op != CHAR_MINUS) {
                return ""
            }
            var end = expression.length
            while (end > 0 && isBinaryOperator(expression[end - 1])) {
                end--
            }
            val prefix = expression.substring(0, end)
            return if (prefix.isEmpty()) {
                if (op == CHAR_MINUS) "$CHAR_MINUS" else ""
            } else {
                prefix + op
            }
        }

        if (expression.length >= MAX_EXPRESSION_LENGTH) return expression
        return expression + op
    }

    /**
     * Appends '%' only after a digit or closing parenthesis (prevents '%%' or '+%').
     */
    fun appendPercent(expression: String): String {
        if (expression.isEmpty() || expression.length >= MAX_EXPRESSION_LENGTH) return expression
        val last = expression.last()
        return if (last.isDigit() || last == CHAR_CLOSE_PAREN) {
            "$expression$CHAR_PERCENT"
        } else {
            expression
        }
    }

    /**
     * Deletes the last character from the expression.
     */
    fun backspace(expression: String): String {
        return if (expression.isEmpty()) "" else expression.dropLast(1)
    }

    /**
     * Extracts the last top-level binary operation (e.g. "+ 3" from "5 + 3")
     * so repeated presses of "=" repeat the calculation.
     */
    fun extractRepeatedOperation(rawExpression: String): RepeatedOperation? {
        val norm = normalizeInput(rawExpression)
        if (norm.isEmpty()) return null
        val closed = autoCloseParentheses(trimTrailingOperatorsForEvaluation(norm))
        val tokens = try {
            tokenize(closed)
        } catch (_: Exception) {
            return null
        }
        if (tokens.size < 3) return null

        var depth = 0
        var lastOpIdx = -1
        for (i in tokens.indices.reversed()) {
            when (tokens[i]) {
                is Token.CloseParen -> depth++
                is Token.OpenParen -> depth--
                is Token.OpToken -> {
                    if (depth == 0 && i > 0) {
                        val prev = tokens[i - 1]
                        if (prev is Token.NumberToken || prev is Token.CloseParen || prev is Token.Percent) {
                            lastOpIdx = i
                            break
                        }
                    }
                }
                else -> Unit
            }
        }
        if (lastOpIdx < 0 || lastOpIdx == tokens.lastIndex) return null

        val op = (tokens[lastOpIdx] as Token.OpToken).op
        val rhsTokens = tokens.subList(lastOpIdx + 1, tokens.size)
        return try {
            val rhsParser = Parser(rhsTokens)
            val rhsNode = rhsParser.parseExpression()
            if (!rhsParser.isAtEnd()) return null
            if (rhsNode.isPercentTerm && rhsNode.percentFactor != null) {
                RepeatedOperation(operator = op, operand = rhsNode.percentFactor, isPercent = true)
            } else {
                RepeatedOperation(operator = op, operand = rhsNode.value, isPercent = false)
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Applies a [RepeatedOperation] to the current result for smart repeated "=".
     */
    fun applyRepeatedOperation(
        currentValue: BigDecimal,
        operation: RepeatedOperation
    ): CalculationResult {
        return try {
            val result = when (operation.operator) {
                CHAR_PLUS -> {
                    if (operation.isPercent) {
                        currentValue.add(currentValue.multiply(operation.operand, INTERNAL_MC), INTERNAL_MC)
                    } else {
                        currentValue.add(operation.operand, INTERNAL_MC)
                    }
                }
                CHAR_MINUS -> {
                    if (operation.isPercent) {
                        currentValue.subtract(currentValue.multiply(operation.operand, INTERNAL_MC), INTERNAL_MC)
                    } else {
                        currentValue.subtract(operation.operand, INTERNAL_MC)
                    }
                }
                CHAR_MULTIPLY -> currentValue.multiply(operation.operand, INTERNAL_MC)
                CHAR_DIVIDE -> {
                    if (operation.operand.compareTo(BigDecimal.ZERO) == 0) {
                        throw DivisionByZeroException()
                    }
                    currentValue.divide(operation.operand, INTERNAL_MC)
                }
                else -> throw InvalidExpressionException()
            }
            CalculationResult.Success(NumberFormatter.normalizeZero(result))
        } catch (_: DivisionByZeroException) {
            CalculationResult.Error(CalculationError.DIVIDE_BY_ZERO)
        } catch (_: ArithmeticException) {
            CalculationResult.Error(CalculationError.OVERFLOW)
        }
    }

    /**
     * Normalizes alternate ASCII operator characters into canonical symbols and collapses
     * consecutive duplicate binary operators (e.g. "5++3" -> "5+3", "5+×3" -> "5×3"),
     * while preserving valid unary minus signs such as "-(-5)" or "5×-3".
     */
    fun normalizeInput(raw: String): String {
        val base = raw.trim()
            .replace(" ", "")
            .replace('-', CHAR_MINUS)
            .replace('*', CHAR_MULTIPLY)
            .replace('/', CHAR_DIVIDE)
        if (base.isEmpty()) return ""

        val out = StringBuilder(base.length)
        for (ch in base) {
            if (isBinaryOperator(ch) && out.isNotEmpty() && isBinaryOperator(out.last())) {
                val prev = out.last()
                // Keep unary minus after ×, ÷, +, or another − (e.g. 5×−3 or −−5)
                val keepAsUnaryMinus = ch == CHAR_MINUS && (prev == CHAR_MULTIPLY || prev == CHAR_DIVIDE)
                if (keepAsUnaryMinus) {
                    out.append(ch)
                } else {
                    out.setCharAt(out.lastIndex, ch)
                }
            } else {
                out.append(ch)
            }
        }
        return out.toString()
    }

    /**
     * Counts unmatched opening parentheses.
     */
    fun unmatchedOpenParentheses(expression: String): Int {
        var balance = 0
        for (ch in expression) {
            when (ch) {
                CHAR_OPEN_PAREN -> balance++
                CHAR_CLOSE_PAREN -> if (balance > 0) balance--
            }
        }
        return balance
    }

    /**
     * Appends the required number of ')' to close unmatched '('.
     */
    fun autoCloseParentheses(expression: String): String {
        val missing = unmatchedOpenParentheses(expression)
        return if (missing > 0) expression + "$CHAR_CLOSE_PAREN".repeat(missing) else expression
    }

    fun isBinaryOperator(ch: Char): Boolean {
        return ch == CHAR_PLUS || ch == CHAR_MINUS || ch == CHAR_MULTIPLY || ch == CHAR_DIVIDE
    }

    private fun normalizeOperatorChar(ch: Char): Char = when (ch) {
        '-' -> CHAR_MINUS
        '*' -> CHAR_MULTIPLY
        '/' -> CHAR_DIVIDE
        else -> ch
    }

    private fun trimTrailingOperatorsForEvaluation(expr: String): String {
        var end = expr.length
        while (end > 0) {
            val ch = expr[end - 1]
            if (isBinaryOperator(ch) || ch == CHAR_OPEN_PAREN) {
                end--
            } else {
                break
            }
        }
        return expr.substring(0, end)
    }

    private fun currentNumberSegment(expression: String): String {
        var start = expression.length
        while (start > 0 && (expression[start - 1].isDigit() || expression[start - 1] == CHAR_DOT)) {
            start--
        }
        return expression.substring(start)
    }

    private fun endsWithScientificNumber(expression: String): Boolean {
        var idx = expression.length
        if (idx == 0 || !expression[idx - 1].isDigit()) return false
        while (idx > 0 && expression[idx - 1].isDigit()) idx--
        if (idx > 0 && (expression[idx - 1] == CHAR_PLUS || expression[idx - 1] == CHAR_MINUS || expression[idx - 1] == '-')) {
            idx--
        }
        return idx > 0 && (expression[idx - 1] == 'E' || expression[idx - 1] == 'e')
    }

    private fun tokenize(expr: String): List<Token> {
        val tokens = mutableListOf<Token>()
        var i = 0
        while (i < expr.length) {
            val ch = expr[i]
            when {
                ch.isDigit() || ch == CHAR_DOT -> {
                    val start = i
                    var hasDot = false
                    while (i < expr.length && (expr[i].isDigit() || expr[i] == CHAR_DOT)) {
                        if (expr[i] == CHAR_DOT) {
                            if (hasDot) throw InvalidExpressionException()
                            hasDot = true
                        }
                        i++
                    }
                    // Support scientific notation inside numbers (e.g. 1.23E+15 or 1E-10)
                    if (i < expr.length && (expr[i] == 'E' || expr[i] == 'e')) {
                        val expStart = i
                        i++
                        if (i < expr.length && (expr[i] == CHAR_PLUS || expr[i] == CHAR_MINUS || expr[i] == '-')) {
                            i++
                        }
                        val digitsStart = i
                        while (i < expr.length && expr[i].isDigit()) {
                            i++
                        }
                        if (i == digitsStart) {
                            i = expStart
                        }
                    }
                    val raw = expr.substring(start, i).replace(CHAR_MINUS, '-')
                    val bd = try {
                        BigDecimal(raw)
                    } catch (_: NumberFormatException) {
                        throw InvalidExpressionException()
                    } catch (_: ArithmeticException) {
                        throw InvalidExpressionException()
                    }
                    if (tokens.isNotEmpty() && (tokens.last() is Token.CloseParen || tokens.last() is Token.Percent)) {
                        tokens.add(Token.OpToken(CHAR_MULTIPLY))
                    }
                    tokens.add(Token.NumberToken(bd, raw))
                }
                ch == CHAR_OPEN_PAREN -> {
                    if (tokens.isNotEmpty()) {
                        val prev = tokens.last()
                        if (prev is Token.NumberToken || prev is Token.CloseParen || prev is Token.Percent) {
                            tokens.add(Token.OpToken(CHAR_MULTIPLY))
                        }
                    }
                    tokens.add(Token.OpenParen)
                    i++
                }
                ch == CHAR_CLOSE_PAREN -> {
                    tokens.add(Token.CloseParen)
                    i++
                }
                ch == CHAR_PERCENT -> {
                    tokens.add(Token.Percent)
                    i++
                }
                isBinaryOperator(ch) -> {
                    tokens.add(Token.OpToken(ch))
                    i++
                }
                ch.isWhitespace() -> i++
                else -> throw InvalidExpressionException()
            }
        }
        return tokens
    }

    /**
     * Recursive-descent grammar:
     * expression := term (( '+' | '−' ) term)*
     * term       := signed (( '×' | '÷' ) signed)*
     * signed     := ( '+' | '−' ) signed | postfix
     * postfix    := primary ('%')*
     * primary    := NUMBER | '(' expression ')'
     */
    private class Parser(private val tokens: List<Token>) {
        private var pos = 0

        fun isAtEnd(): Boolean = pos >= tokens.size

        fun parseExpression(): EvalNode {
            var left = parseTerm()
            while (pos < tokens.size) {
                val tok = tokens[pos]
                if (tok is Token.OpToken && (tok.op == CHAR_PLUS || tok.op == CHAR_MINUS)) {
                    pos++
                    val right = parseTerm()
                    val rhsVal = if (right.isPercentTerm && right.percentFactor != null) {
                        // Phone-calculator additive percent: 200 + 10% = 200 + (200 * 0.1) = 220
                        left.value.multiply(right.percentFactor, INTERNAL_MC)
                    } else {
                        right.value
                    }
                    val combined = if (tok.op == CHAR_PLUS) {
                        left.value.add(rhsVal, INTERNAL_MC)
                    } else {
                        left.value.subtract(rhsVal, INTERNAL_MC)
                    }
                    left = EvalNode(value = combined)
                } else {
                    break
                }
            }
            return left
        }

        private fun parseTerm(): EvalNode {
            var left = parseSigned()
            while (pos < tokens.size) {
                val tok = tokens[pos]
                if (tok is Token.OpToken && (tok.op == CHAR_MULTIPLY || tok.op == CHAR_DIVIDE)) {
                    pos++
                    val right = parseSigned()
                    val combined = if (tok.op == CHAR_MULTIPLY) {
                        left.value.multiply(right.value, INTERNAL_MC)
                    } else {
                        if (right.value.compareTo(BigDecimal.ZERO) == 0) {
                            throw DivisionByZeroException()
                        }
                        left.value.divide(right.value, INTERNAL_MC)
                    }
                    left = EvalNode(value = combined)
                } else {
                    break
                }
            }
            return left
        }

        private fun parseSigned(): EvalNode {
            if (pos < tokens.size) {
                val tok = tokens[pos]
                if (tok is Token.OpToken && (tok.op == CHAR_PLUS || tok.op == CHAR_MINUS)) {
                    pos++
                    val operand = parseSigned()
                    return if (tok.op == CHAR_MINUS) {
                        EvalNode(
                            value = operand.value.negate(),
                            isPercentTerm = operand.isPercentTerm,
                            percentFactor = operand.percentFactor?.negate()
                        )
                    } else {
                        operand
                    }
                }
            }
            return parsePostfix()
        }

        private fun parsePostfix(): EvalNode {
            var node = parsePrimary()
            while (pos < tokens.size && tokens[pos] is Token.Percent) {
                pos++
                val factor = node.value.divide(HUNDRED, INTERNAL_MC)
                node = EvalNode(
                    value = factor,
                    isPercentTerm = true,
                    percentFactor = factor
                )
            }
            return node
        }

        private fun parsePrimary(): EvalNode {
            if (pos >= tokens.size) throw InvalidExpressionException()
            return when (val tok = tokens[pos]) {
                is Token.NumberToken -> {
                    pos++
                    EvalNode(value = tok.value)
                }
                is Token.OpenParen -> {
                    pos++
                    val inner = parseExpression()
                    if (pos < tokens.size && tokens[pos] is Token.CloseParen) {
                        pos++
                    }
                    EvalNode(value = inner.value)
                }
                else -> throw InvalidExpressionException()
            }
        }
    }
}
