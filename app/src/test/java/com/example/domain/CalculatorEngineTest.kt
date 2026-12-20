package com.example.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.util.Locale

class CalculatorEngineTest {

    private val engine = CalculatorEngine()

    private fun evalFormatted(
        expr: String,
        precision: DecimalPrecision = DecimalPrecision.AUTO,
        style: SeparatorStyle = SeparatorStyle.NONE
    ): String {
        val result = engine.evaluate(expr)
        assertTrue("Expected success for '$expr' but got $result", result is CalculationResult.Success)
        val value = (result as CalculationResult.Success).value
        return NumberFormatter.formatResult(value, precision, style, Locale.US)
    }

    @Test
    fun decimalPrecision_zeroPointOnePlusZeroPointTwoEqualsZeroPointThree() {
        assertEquals("0.3", evalFormatted("0.1+0.2"))
    }

    @Test
    fun operatorPrecedence_twoPlusThreeTimesFourEqualsFourteen() {
        assertEquals("14", evalFormatted("2+3×4"))
        assertEquals("10", evalFormatted("20−20÷2"))
    }

    @Test
    fun parentheses_groupedEvaluation() {
        assertEquals("20", evalFormatted("(2+3)×4"))
    }

    @Test
    fun parentheses_autoClosesUnmatchedOpeningParens() {
        assertEquals("((2+3))", engine.autoCloseParentheses("((2+3"))
        assertEquals("5", evalFormatted("((2+3"))
    }

    @Test
    fun percent_phoneCalculatorSemantics() {
        assertEquals("220", evalFormatted("200+10%"))
        assertEquals("20", evalFormatted("200×10%"))
        assertEquals("0.5", evalFormatted("50%"))
        assertEquals("180", evalFormatted("200−10%"))
        assertEquals("2000", evalFormatted("200÷10%"))
    }

    @Test
    fun divisionByZero_returnsError() {
        assertEquals(
            CalculationResult.Error(CalculationError.DIVIDE_BY_ZERO),
            engine.evaluate("5÷0")
        )
        assertEquals(
            CalculationResult.Error(CalculationError.DIVIDE_BY_ZERO),
            engine.evaluate("0÷0")
        )
    }

    @Test
    fun duplicateOperators_collapsesFivePlusPlusThreeToFivePlusThree() {
        assertEquals("5+3", engine.normalizeInput("5++3"))
        assertEquals("8", evalFormatted("5++3"))

        var expr = ""
        expr = engine.appendDigit(expr, '5')
        expr = engine.appendOperator(expr, '+')
        expr = engine.appendOperator(expr, '+')
        expr = engine.appendDigit(expr, '3')
        assertEquals("5+3", expr)
        assertEquals("8", evalFormatted(expr))
    }

    @Test
    fun decimal_blocksSecondDotInSameNumber() {
        var expr = ""
        expr = engine.appendDigit(expr, '1')
        expr = engine.appendDecimal(expr)
        expr = engine.appendDigit(expr, '2')
        expr = engine.appendDecimal(expr)
        expr = engine.appendDigit(expr, '3')
        assertEquals("1.23", expr)
        assertEquals("0.", engine.appendDecimal(""))
        assertEquals("5+0.", engine.appendDecimal("5+"))
    }

    @Test
    fun doubleNegation_evaluatesToPositiveFive() {
        assertEquals("5", evalFormatted("-(-5)"))
        assertEquals("5", evalFormatted("−(−5)"))
    }

    @Test
    fun scientificNotation_largeProductUsesScientificNotation() {
        val result = evalFormatted("999999999999×999999999999")
        assertTrue("Expected scientific notation for huge product, got '$result'", result.contains("E+"))
        assertEquals("9.99999999998E+23", result)
    }

    @Test
    fun repeatingDecimal_oneDividedByThreeShowsTwelveDigits() {
        assertEquals("0.333333333333", evalFormatted("1÷3"))
    }

    @Test
    fun doubleZero_avoidsLeadingZerosAndExtendsValidNumbers() {
        assertEquals("0", engine.appendDoubleZero(""))
        assertEquals("0", engine.appendDoubleZero("0"))
        assertEquals("5+0", engine.appendDoubleZero("5+"))
        assertEquals("500", engine.appendDoubleZero("5"))
        assertEquals("1200", engine.appendDoubleZero("12"))
        assertEquals("0.00", engine.appendDoubleZero("0."))
        assertEquals("5+100", engine.appendDoubleZero("5+1"))
    }

    @Test
    fun chainedEquals_repeatsLastOperation() {
        val op = engine.extractRepeatedOperation("5+3")
        assertNotNull(op)
        val first = (engine.evaluate("5+3") as CalculationResult.Success).value
        val second = (engine.applyRepeatedOperation(first, op!!) as CalculationResult.Success).value
        val third = (engine.applyRepeatedOperation(second, op) as CalculationResult.Success).value
        assertEquals("8", NumberFormatter.formatResult(first, separatorStyle = SeparatorStyle.NONE))
        assertEquals("11", NumberFormatter.formatResult(second, separatorStyle = SeparatorStyle.NONE))
        assertEquals("14", NumberFormatter.formatResult(third, separatorStyle = SeparatorStyle.NONE))
    }

    @Test
    fun pasteSanitizer_stripsLettersCurrencyAndNormalizesSeparators() {
        assertEquals("1234.56+78.90", NumberFormatter.sanitizePasteInput("$1,234.56 + €78.90", Locale.US))
        assertEquals("1234.56", NumberFormatter.sanitizePasteInput("USD 1.234,56", Locale.GERMANY))
        assertEquals("25×4÷2", NumberFormatter.sanitizePasteInput("25 * 4 / 2", Locale.US))
    }

    @Test
    fun formatting_respectsPrecisionAndSeparatorStyles() {
        val bd = BigDecimal("14000.5")
        assertEquals("14,000.5", NumberFormatter.formatResult(bd, DecimalPrecision.AUTO, SeparatorStyle.COMMA))
        assertEquals("14,000.50", NumberFormatter.formatResult(bd, DecimalPrecision.FIXED_2, SeparatorStyle.COMMA))
        assertEquals("14.000,50", NumberFormatter.formatResult(bd, DecimalPrecision.FIXED_2, SeparatorStyle.PERIOD))
        assertEquals("14000.5000", NumberFormatter.formatResult(bd, DecimalPrecision.FIXED_4, SeparatorStyle.NONE))
    }

    @Test
    fun edgeCases_loneDecimalAndEmptyParensReturnInvalidExpression() {
        assertEquals(
            CalculationResult.Error(CalculationError.INVALID_EXPRESSION),
            engine.evaluate(".")
        )
        assertEquals(
            CalculationResult.Error(CalculationError.INVALID_EXPRESSION),
            engine.evaluate("5×()")
        )
        assertEquals(CalculationResult.Empty, engine.evaluate("   "))
        assertEquals(CalculationResult.Empty, engine.evaluate("−"))
    }

    @Test
    fun edgeCases_stackedPercentAndNegativeParenthesizedSubtraction() {
        assertEquals("0.005", evalFormatted("50%%"))
        assertEquals("15", evalFormatted("10−(−5)"))
        assertEquals("5", evalFormatted("10+(−5)"))
        assertEquals("−15", evalFormatted("5×−3"))
    }

    @Test
    fun edgeCases_scientificNotationGuardsAgainstDigitAndDecimalCorruption() {
        assertEquals("1.23E+15×2", engine.appendDigit("1.23E+15", '2'))
        assertEquals("1.23E+15×0", engine.appendDoubleZero("1.23E+15"))
        assertEquals("1.23E+15×0.", engine.appendDecimal("1.23E+15"))
        assertEquals("9.99999999998E+23", NumberFormatter.sanitizePasteInput("9.99999999998E+23", Locale.US))
        assertEquals("1.5E-10", NumberFormatter.sanitizePasteInput("1.5e-10", Locale.US))
        assertEquals("1.5E-10", NumberFormatter.sanitizePasteInput("1.5e−10", Locale.US))
    }

    @Test
    fun edgeCases_hugeExponentOverflowDoesNotReportDivideByZero() {
        val result = engine.evaluate("1E+2147483647×1E+2147483647")
        assertTrue(
            "Expected OVERFLOW or INVALID_EXPRESSION, got $result",
            result == CalculationResult.Error(CalculationError.OVERFLOW) ||
                result == CalculationResult.Error(CalculationError.INVALID_EXPRESSION)
        )
        // Also ensure formatting a value slightly past Int.MAX_VALUE exponent uses Long math cleanly
        val hugeSuccess = engine.evaluate("1E+2147483647×10") as CalculationResult.Success
        val formatted = NumberFormatter.formatResult(hugeSuccess.value, DecimalPrecision.AUTO, SeparatorStyle.NONE, Locale.US)
        assertEquals("1E+2147483648", formatted)
    }

    @Test
    fun edgeCases_hugePasteInputIsBoundedSafely() {
        val hugePaste = "9".repeat(5000)
        val sanitized = NumberFormatter.sanitizePasteInput(hugePaste, Locale.US)
        assertTrue("Sanitized paste should be capped", sanitized.length <= 2048)
    }

    @Test
    fun indianFormat_groupsThreeThenTwoDigits() {
        assertEquals("999", NumberFormatter.formatResult(BigDecimal("999"), DecimalPrecision.AUTO, SeparatorStyle.INDIAN))
        assertEquals("1,000", NumberFormatter.formatResult(BigDecimal("1000"), DecimalPrecision.AUTO, SeparatorStyle.INDIAN))
        assertEquals("5,24,895", NumberFormatter.formatResult(BigDecimal("524895"), DecimalPrecision.AUTO, SeparatorStyle.INDIAN))
        assertEquals("1,23,45,678.9", NumberFormatter.formatResult(BigDecimal("12345678.9"), DecimalPrecision.AUTO, SeparatorStyle.INDIAN))
        assertEquals("−5,24,895.50", NumberFormatter.formatResult(BigDecimal("-524895.5"), DecimalPrecision.FIXED_2, SeparatorStyle.INDIAN))
        assertEquals("5,24,895+10,000", NumberFormatter.formatExpression("524895+10000", SeparatorStyle.INDIAN))
        assertEquals("5,24,895", NumberFormatter.formatResult(BigDecimal("524895"), DecimalPrecision.AUTO, SeparatorStyle.LOCALE, Locale.forLanguageTag("en-IN")))
    }
}
