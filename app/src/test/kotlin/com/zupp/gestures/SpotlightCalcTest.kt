package com.zupp.gestures

import com.zupp.gestures.data.SpotlightCalc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotlightCalcTest {

    // ------------------------------------------------------------- math basics

    @Test
    fun operatorPrecedence() {
        val r = SpotlightCalc.compute("2+3*4")
        assertNotNull(r)
        assertEquals("14", r!!.resultText)
        assertEquals("14", r.copyText)
        assertEquals("2+3×4", r.expressionLabel)
    }

    @Test
    fun parenthesesOverridePrecedence() {
        assertEquals("20", SpotlightCalc.compute("(2+3)*4")!!.resultText)
        assertEquals("20", SpotlightCalc.compute("((2+3))*(4)")!!.resultText)
    }

    @Test
    fun decimalsAndLeadingDot() {
        assertEquals("1.75", SpotlightCalc.compute(".5 + 1.25")!!.resultText)
        assertEquals("2.5", SpotlightCalc.compute("1.5+1")!!.resultText)
    }

    @Test
    fun unarySigns() {
        assertEquals("-2", SpotlightCalc.compute("-5+3")!!.resultText)
        assertEquals("-6", SpotlightCalc.compute("-(2+4)")!!.resultText)
    }

    @Test
    fun exponentRightAssociative() {
        assertEquals("8", SpotlightCalc.compute("2^3")!!.resultText)
        assertEquals("512", SpotlightCalc.compute("2**9")!!.resultText)
        assertEquals("1.41421", SpotlightCalc.compute("2^0.5")!!.resultText)
    }

    @Test
    fun postfixPercentDividesByHundred() {
        val r = SpotlightCalc.compute("200*20%")
        assertNotNull(r)
        assertEquals("40", r!!.resultText)
        assertEquals("200×20%", r.expressionLabel)
    }

    @Test
    fun percentOfPattern() {
        val r = SpotlightCalc.compute("20% of 85")
        assertNotNull(r)
        assertEquals("17", r!!.resultText)
        assertEquals("20% of 85", r.expressionLabel)
    }

    @Test
    fun unicodeMultiplyAndDivide() {
        assertEquals("40", SpotlightCalc.compute("10 × 4")!!.resultText)
        assertEquals("2.5", SpotlightCalc.compute("10 ÷ 4")!!.resultText)
        // x between digits is multiplication
        assertEquals("6", SpotlightCalc.compute("2x3")!!.resultText)
    }

    @Test
    fun divisionByZeroReturnsNull() {
        assertNull(SpotlightCalc.compute("1/0"))
        assertNull(SpotlightCalc.compute("5/(3-3)"))
    }

    @Test
    fun malformedExpressionsReturnNull() {
        assertNull(SpotlightCalc.compute("2+"))
        assertNull(SpotlightCalc.compute("(2+3"))
        assertNull(SpotlightCalc.compute(""))
        assertNull(SpotlightCalc.compute("   "))
        assertNull(SpotlightCalc.compute("2..3+1"))
        assertNull(SpotlightCalc.compute("2 3"))
        assertNull(SpotlightCalc.compute("2^999999")) // Infinity -> fail silent
    }

    @Test
    fun bareNumbersReturnNull() {
        assertNull(SpotlightCalc.compute("100"))
        assertNull(SpotlightCalc.compute("42"))
        assertNull(SpotlightCalc.compute("2026"))
        assertNull(SpotlightCalc.compute("1.5")) // version string
        assertNull(SpotlightCalc.compute("-5"))
        assertNull(SpotlightCalc.compute("20%")) // bare percent, no other operator
    }

    @Test
    fun appNamesReturnNull() {
        assertNull(SpotlightCalc.compute("spotify"))
        assertNull(SpotlightCalc.compute("chrome"))
        assertNull(SpotlightCalc.compute("gmail"))
        assertNull(SpotlightCalc.compute("android 17"))
        assertNull(SpotlightCalc.compute("winrar"))
        assertNull(SpotlightCalc.compute("gmail 2"))
    }

    // ------------------------------------------------------------- conversions

    @Test
    fun kilometersToMiles() {
        val r = SpotlightCalc.compute("5 km to mi")
        assertNotNull(r)
        assertEquals("5 km", r!!.expressionLabel)
        assertEquals("3.10686 mi", r.resultText)
        assertEquals("3.10686", r.copyText)
    }

    @Test
    fun tightFormWithoutSpaces() {
        val r = SpotlightCalc.compute("5km to mi")
        assertNotNull(r)
        assertEquals("3.10686 mi", r!!.resultText)
    }

    @Test
    fun celsiusToFahrenheit() {
        val r = SpotlightCalc.compute("100 c to f")
        assertNotNull(r)
        assertEquals("100 °C", r!!.expressionLabel)
        assertEquals("212 °F", r.resultText)
        assertEquals("212", r.copyText)
    }

    @Test
    fun fahrenheitToCelsiusTightForm() {
        val r = SpotlightCalc.compute("32f to c")
        assertNotNull(r)
        assertEquals("0 °C", r!!.resultText)
        assertEquals("0", r.copyText)
    }

    @Test
    fun kilogramsToPounds() {
        val r = SpotlightCalc.compute("1 kg to lb")
        assertNotNull(r)
        assertEquals("2.20462 lb", r!!.resultText)
        assertEquals("2.20462", r.copyText)
    }

    @Test
    fun gigabytesToMegabytesDecimal() {
        val r = SpotlightCalc.compute("1 gb to mb")
        assertNotNull(r)
        assertEquals("1000 MB", r!!.resultText)
        assertEquals("1000", r.copyText)
    }

    @Test
    fun minutesToHours() {
        val r = SpotlightCalc.compute("90 min to h")
        assertNotNull(r)
        assertEquals("1.5 h", r!!.resultText)
    }

    @Test
    fun inchAsUnitWithInSeparator() {
        // "in" before "to" is the inch unit, not the separator.
        val r = SpotlightCalc.compute("5 in to cm")
        assertNotNull(r)
        assertEquals("12.7 cm", r!!.resultText)
        // "in" as separator: meters to feet.
        val r2 = SpotlightCalc.compute("5 m in ft")
        assertNotNull(r2)
        assertEquals("16.4042 ft", r2!!.resultText)
    }

    @Test
    fun unknownUnitsAndCurrenciesReturnNull() {
        assertNull(SpotlightCalc.compute("10 usd to inr"))
        assertNull(SpotlightCalc.compute("5 eur to gbp"))
        assertNull(SpotlightCalc.compute("10 rs to usd"))
        assertNull(SpotlightCalc.compute("5 blorp to km"))
        // Mixed categories must not convert.
        assertNull(SpotlightCalc.compute("5 km to lb"))
        assertNull(SpotlightCalc.compute("100 c to km"))
    }

    @Test
    fun copyTextIsPlainUngroupedNumber() {
        val r = SpotlightCalc.compute("1000000+1")
        assertNotNull(r)
        assertEquals("1000001", r!!.copyText)
        assertTrue(r.copyText.none { it == ',' || it == ' ' })
    }

    @Test
    fun overlongQueryReturnsNullWithoutRecursing() {
        val deep = "(".repeat(500) + "1" + ")".repeat(500)
        assertNull(SpotlightCalc.compute(deep))
        val longMath = "1+".repeat(300) + "1"
        assertNull(SpotlightCalc.compute(longMath))
    }
}
