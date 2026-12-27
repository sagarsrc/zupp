package com.zupp.gestures.data

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.pow

/**
 * Single offline calculator / unit-conversion result for Spotlight search.
 *
 * @property expressionLabel human label, e.g. "42 × 18" or "5 km".
 * @property resultText formatted result, e.g. "756" or "3.10686 mi".
 * @property copyText plain value to copy to clipboard, e.g. "756" or "3.10686".
 */
data class CalcResult(
    val expressionLabel: String,
    val resultText: String,
    val copyText: String,
)

/**
 * Pure, offline calculator + unit-conversion engine for Spotlight search.
 *
 * Supports arithmetic expressions (+ - * / × ÷ ^ **, unary signs, parentheses, decimals,
 * postfix percent, "N% of M") and unit conversions ("5 km to mi", "72F to C").
 * Never throws; returns null for anything that is not a confident calculation.
 *
 * Pure Kotlin / JVM only (no Android imports) so it runs in local JUnit4 unit tests.
 */
object SpotlightCalc {

    // ------------------------------------------------------------------ public

    fun compute(query: String): CalcResult? {
        val q = query.trim()
        if (q.isEmpty()) return null
        if (q.length > MAX_QUERY_LENGTH) return null // guard against pathological recursion
        try {
            convertUnits(q)?.let { return it }
            return computeMath(q)
        } catch (_: Throwable) {
            return null
        }
    }

    // ------------------------------------------------------------------ units

    private data class Unit(val factor: Double, val display: String)

    /** factor = how many base units one of this unit is (base: m, g, ml, B, m/s, s). */
    private val UNITS: Map<String, Map<String, Unit>> = mapOf(
        "length" to mapOf(
            "mm" to Unit(0.001, "mm"),
            "cm" to Unit(0.01, "cm"),
            "m" to Unit(1.0, "m"),
            "km" to Unit(1000.0, "km"),
            "in" to Unit(0.0254, "in"),
            "inch" to Unit(0.0254, "in"),
            "inches" to Unit(0.0254, "in"),
            "ft" to Unit(0.3048, "ft"),
            "foot" to Unit(0.3048, "ft"),
            "feet" to Unit(0.3048, "ft"),
            "yd" to Unit(0.9144, "yd"),
            "mi" to Unit(1609.344, "mi"),
            "mile" to Unit(1609.344, "mi"),
            "miles" to Unit(1609.344, "mi"),
        ),
        "weight" to mapOf(
            "mg" to Unit(0.001, "mg"),
            "g" to Unit(1.0, "g"),
            "kg" to Unit(1000.0, "kg"),
            "oz" to Unit(28.349523125, "oz"),
            "lb" to Unit(453.59237, "lb"),
            "lbs" to Unit(453.59237, "lb"),
        ),
        "volume" to mapOf(
            "ml" to Unit(1.0, "ml"),
            "l" to Unit(1000.0, "l"),
            "liter" to Unit(1000.0, "l"),
            "litre" to Unit(1000.0, "l"),
            "liters" to Unit(1000.0, "l"),
            "litres" to Unit(1000.0, "l"),
            "tsp" to Unit(4.92892, "tsp"),
            "tbsp" to Unit(14.7868, "tbsp"),
            "cup" to Unit(236.588, "cup"),
            "cups" to Unit(236.588, "cup"),
            "floz" to Unit(29.5735, "fl oz"),
            "pt" to Unit(473.176, "pt"),
            "qt" to Unit(946.353, "qt"),
            "gal" to Unit(3785.41, "gal"),
        ),
        "data" to mapOf(
            "b" to Unit(1.0, "B"),
            "kb" to Unit(1e3, "KB"),
            "mb" to Unit(1e6, "MB"),
            "gb" to Unit(1e9, "GB"),
            "tb" to Unit(1e12, "TB"),
            "kib" to Unit(1024.0, "KiB"),
            "mib" to Unit(1048576.0, "MiB"),
            "gib" to Unit(1073741824.0, "GiB"),
        ),
        "speed" to mapOf(
            "mps" to Unit(1.0, "m/s"),
            "m/s" to Unit(1.0, "m/s"),
            "kmh" to Unit(1.0 / 3.6, "km/h"),
            "km/h" to Unit(1.0 / 3.6, "km/h"),
            "kph" to Unit(1.0 / 3.6, "km/h"),
            "mph" to Unit(0.44704, "mph"),
            "knot" to Unit(0.514444, "kn"),
            "kn" to Unit(0.514444, "kn"),
        ),
        "time" to mapOf(
            "ms" to Unit(0.001, "ms"),
            "s" to Unit(1.0, "s"),
            "sec" to Unit(1.0, "s"),
            "secs" to Unit(1.0, "s"),
            "min" to Unit(60.0, "min"),
            "mins" to Unit(60.0, "min"),
            "h" to Unit(3600.0, "h"),
            "hr" to Unit(3600.0, "h"),
            "hrs" to Unit(3600.0, "h"),
            "hour" to Unit(3600.0, "h"),
            "hours" to Unit(3600.0, "h"),
            "d" to Unit(86400.0, "d"),
            "day" to Unit(86400.0, "d"),
            "days" to Unit(86400.0, "d"),
            "wk" to Unit(604800.0, "wk"),
            "week" to Unit(604800.0, "wk"),
            "weeks" to Unit(604800.0, "wk"),
        ),
    )

    private val TEMP_ALIASES: Map<String, String> = mapOf(
        "c" to "c", "°c" to "c", "celsius" to "c",
        "f" to "f", "°f" to "f", "fahrenheit" to "f",
        "k" to "k", "kelvin" to "k",
    )
    private val TEMP_DISPLAY = mapOf("c" to "°C", "f" to "°F", "k" to "K")

    private val CONV_REGEX = Regex(
        """^\s*([0-9]+(?:\.[0-9]+)?)\s*([a-z°/%]+)\s*(?:to|in|->)\s*([a-z°/%]+)\s*$""",
        RegexOption.IGNORE_CASE,
    )

    private fun convertUnits(query: String): CalcResult? {
        val m = CONV_REGEX.matchEntire(query) ?: return null
        val numberStr = m.groupValues[1]
        val value = numberStr.toDoubleOrNull() ?: return null
        val fromRaw = m.groupValues[2].lowercase()
        val toRaw = m.groupValues[3].lowercase()

        // Currency codes (usd, inr, eur, ...) simply are not in any table -> null.
        val fromTemp = TEMP_ALIASES[fromRaw]
        val toTemp = TEMP_ALIASES[toRaw]
        if (fromTemp != null || toTemp != null) {
            if (fromTemp == null || toTemp == null) return null
            val celsius = when (fromTemp) {
                "c" -> value
                "f" -> (value - 32.0) * 5.0 / 9.0
                else -> value - 273.15
            }
            val converted = when (toTemp) {
                "c" -> celsius
                "f" -> celsius * 9.0 / 5.0 + 32.0
                else -> celsius + 273.15
            }
            if (converted.isNaN() || converted.isInfinite()) return null
            val resultStr = formatNumber(converted)
            return CalcResult(
                expressionLabel = "$numberStr ${TEMP_DISPLAY.getValue(fromTemp)}",
                resultText = "$resultStr ${TEMP_DISPLAY.getValue(toTemp)}",
                copyText = resultStr,
            )
        }

        for (table in UNITS.values) {
            val from = table[fromRaw]
            val to = table[toRaw]
            if (from != null && to != null) {
                val converted = value * from.factor / to.factor
                if (converted.isNaN() || converted.isInfinite()) return null
                val resultStr = formatNumber(converted)
                return CalcResult(
                    expressionLabel = "$numberStr ${from.display}",
                    resultText = "$resultStr ${to.display}",
                    copyText = resultStr,
                )
            }
        }
        return null
    }

    // ------------------------------------------------------------------ math

    /** "20% of 85" -> "(20/100)*85". */
    private val PERCENT_OF_REGEX =
        Regex("""(\d+(?:\.\d+)?)\s*%\s*of\b""", RegexOption.IGNORE_CASE)

    /** "x"/"X" as multiplication only when sitting between digits / spaces / parens. */
    private val X_MULT_REGEX = Regex("""(?<=[\d)\s])[xX](?=[\d(\s])""")

    private val VALID_CHARS_REGEX = Regex("""^[0-9.+\-*/^()%]+$""")

    private val WHITESPACE_REGEX = Regex("""\s+""")

    /** A lone number with only postfix percent(s) — not a real calculation. */
    private val BARE_PERCENT_REGEX = Regex("""^[+-]?(?:\d+(?:\.\d+)?|\.\d+)%+$""")

    private fun computeMath(rawQuery: String): CalcResult? {
        var expr = rawQuery.trim()
        val hadPercentOf = PERCENT_OF_REGEX.containsMatchIn(expr)
        expr = PERCENT_OF_REGEX.replace(expr) { m -> "(${m.groupValues[1]}/100)*" }
        expr = expr.replace("×", "*").replace("÷", "/")
        expr = X_MULT_REGEX.replace(expr, "*")
        expr = expr.replace("**", "^")
        expr = expr.replace(" ", "").replace("\t", "")

        if (expr.isEmpty() || !VALID_CHARS_REGEX.matches(expr)) return null
        if (BARE_PERCENT_REGEX.matches(expr)) return null // bare "20%" is not a calculation

        val parser = Parser(expr)
        val value = parser.parse() ?: return null
        if (!parser.hasOp && !hadPercentOf) return null // bare number / version string
        if (value.isNaN() || value.isInfinite()) return null

        val resultStr = formatNumber(value)
        return CalcResult(
            expressionLabel = prettyMathLabel(rawQuery),
            resultText = resultStr,
            copyText = resultStr,
        )
    }

    private fun prettyMathLabel(raw: String): String {
        var s = raw.trim()
        s = X_MULT_REGEX.replace(s, "×")
        s = s.replace("×", "×") // already unicode
        s = s.replace('*', '×').replace('/', '÷')
        s = WHITESPACE_REGEX.replace(s, " ")
        return s
    }

    /** Recursive-descent parser over a normalised expression string. */
    private class Parser(private val s: String) {
        private var pos = 0
        var hasOp = false
            private set

        fun parse(): Double? {
            val v = parseExpr() ?: return null
            return if (pos == s.length) v else null
        }

        private fun peek(): Char = if (pos < s.length) s[pos] else '�'

        // expr := term (('+'|'-') term)*
        private fun parseExpr(): Double? {
            var acc = parseTerm() ?: return null
            while (true) {
                val c = peek()
                if (c != '+' && c != '-') break
                pos++
                hasOp = true
                val rhs = parseTerm() ?: return null
                acc = if (c == '+') acc + rhs else acc - rhs
            }
            return acc
        }

        // term := factor (('*'|'/') factor)*
        private fun parseTerm(): Double? {
            var acc = parseFactor() ?: return null
            while (true) {
                val c = peek()
                if (c != '*' && c != '/') break
                pos++
                hasOp = true
                val rhs = parseFactor() ?: return null
                if (c == '/') {
                    if (rhs == 0.0) return null // division by zero -> fail silent
                    acc /= rhs
                } else {
                    acc *= rhs
                }
            }
            return acc
        }

        // factor := sign* postfix ('^' factor)?   (right-assoc, "-2^2" = -(2^2))
        private fun parseFactor(): Double? {
            var negatives = 0
            while (peek() == '+' || peek() == '-') {
                if (peek() == '-') negatives++
                pos++
            }
            var base = parsePostfix() ?: return null
            if (peek() == '^') {
                pos++
                hasOp = true
                val exp = parseFactor() ?: return null
                base = base.pow(exp)
            }
            return if (negatives % 2 == 1) -base else base
        }

        // postfix := primary ('%')*
        private fun parsePostfix(): Double? {
            var v = parsePrimary() ?: return null
            while (peek() == '%') {
                pos++
                hasOp = true
                v /= 100.0
            }
            return v
        }

        private fun parsePrimary(): Double? {
            val c = peek()
            if (c == '(') {
                pos++
                val v = parseExpr() ?: return null
                if (peek() != ')') return null
                pos++
                hasOp = true
                return v
            }
            return parseNumber()
        }

        private fun parseNumber(): Double? {
            val start = pos
            var dots = 0
            var digits = 0
            while (pos < s.length) {
                val ch = s[pos]
                if (ch == '.') {
                    dots++
                    if (dots > 1) return null
                    pos++
                } else if (ch.isDigit()) {
                    digits++
                    pos++
                } else {
                    break
                }
            }
            if (digits == 0) return null
            return s.substring(start, pos).toDoubleOrNull()
        }
    }

    // ------------------------------------------------------------------ format

    private const val MAX_QUERY_LENGTH = 200

    private val SIX_SIG = MathContext(6, RoundingMode.HALF_UP)

    /**
     * Integers stay exact; everything else rounds to up to 6 significant digits with
     * trailing zeros/dot stripped. Never scientific notation.
     */
    internal fun formatNumber(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return value.toString()
        if (value == Math.rint(value) && Math.abs(value) < 1e15) {
            return value.toLong().toString()
        }
        val rounded = BigDecimal(value.toString()).round(SIX_SIG).stripTrailingZeros()
        return rounded.toPlainString()
    }
}
