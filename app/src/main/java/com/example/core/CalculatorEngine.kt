package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

object CalculatorEngine {

    private val binaryOperators = setOf("+", "-", "*", "/")
    private val displayOperators = setOf('+', '-', '×', '÷', '*', '/')

    fun evaluate(expression: String): Double? {
        val clean = expression
            .replace("×", "*")
            .replace("÷", "/")
            .replace(" ", "")
        if (clean.isEmpty()) return null

        return try {
            val tokens = tokenize(clean) ?: return null
            val result = parseExpression(tokens) ?: return null
            if (result.isNaN() || result.isInfinite()) null else result
        } catch (_: Exception) {
            null
        }
    }

    fun isDivisionByZero(expression: String): Boolean {
        val clean = expression
            .replace("×", "*")
            .replace("÷", "/")
            .replace(" ", "")
        if (clean.isEmpty() || !clean.contains("/")) return false
        val tokens = tokenize(clean) ?: return false
        return try {
            val res = parseExpression(tokens) ?: return false
            res.isNaN() || res.isInfinite()
        } catch (_: Exception) {
            false
        }
    }

    fun roundToCurrency(value: Double, maxDecimals: Int = 2): Double {
        if (!value.isFinite()) return 0.0
        val scale = maxDecimals.coerceIn(0, 6)
        val factor = 10.0.pow(scale)
        return (value * factor).roundToLong() / factor
    }

    fun formatResult(value: Double, maxDecimals: Int = 2): String {
        if (!value.isFinite()) return "0"
        val scale = maxDecimals.coerceIn(0, 6)
        val normalized = if (abs(value) < 1e-12) 0.0 else value
        val bd = BigDecimal.valueOf(normalized)
            .setScale(scale, RoundingMode.HALF_UP)
            .stripTrailingZeros()
        val plain = bd.toPlainString()
        return if (plain == "-0") "0" else plain
    }

    fun hasOperator(expression: String): Boolean {
        if (expression.isBlank()) return false
        for (i in expression.indices) {
            val c = expression[i]
            if (c == '%' || c == '+' || c == '×' || c == '÷' || c == '*' || c == '/' || c == '(' || c == ')') {
                return true
            }
            if (c == '-' && i > 0) return true
        }
        return false
    }

    /**
     * Formats an expression cleanly for display above the main amount (e.g., "(250 + 75) × 2").
     */
    fun formatExpressionDisplay(expression: String): String {
        if (expression.isBlank()) return ""
        val normalized = expression
            .replace("*", "×")
            .replace("/", "÷")
            .replace(" ", "")
        val sb = StringBuilder(normalized.length + 8)
        for (i in normalized.indices) {
            val ch = normalized[i]
            val prev = if (i > 0) normalized[i - 1] else null
            val isBinaryMinus = ch == '-' && prev != null && prev !in displayOperators && prev != '('
            when {
                ch == '+' || ch == '×' || ch == '÷' || isBinaryMinus -> {
                    if (sb.isNotEmpty() && sb.last() != ' ') sb.append(' ')
                    sb.append(ch)
                    if (i < normalized.lastIndex) sb.append(' ')
                }
                else -> sb.append(ch)
            }
        }
        return sb.toString().trimEnd()
    }

    /**
     * Handles smart financial keypad input with duplicate-decimal guards,
     * currency decimal-place limits, smart parentheses "()", operator replacement, and % formatting.
     */
    fun applyKeypadInput(
        currentExpression: String,
        key: String,
        maxDecimals: Int = 2,
        maxLength: Int = 32
    ): String {
        val decimalsAllowed = maxDecimals.coerceIn(0, 6)
        return when (key) {
            "C" -> ""
            "⌫" -> if (currentExpression.isNotEmpty()) currentExpression.dropLast(1) else ""
            "=" -> {
                val res = evaluate(currentExpression) ?: return currentExpression
                formatResult(res, decimalsAllowed)
            }
            "()" -> {
                val openDepth = currentExpression.count { it == '(' } - currentExpression.count { it == ')' }
                if (currentExpression.isEmpty()) {
                    return "("
                }
                val trimmed = if (currentExpression.endsWith('.')) currentExpression.trimEnd('.') else currentExpression
                if (trimmed.isEmpty()) return "("
                val last = trimmed.last()
                when {
                    last in displayOperators || last == '(' -> {
                        if (trimmed.length < maxLength) "$trimmed(" else trimmed
                    }
                    openDepth > 0 && (last.isDigit() || last == '%' || last == ')') -> {
                        if (trimmed.length < maxLength) "$trimmed)" else trimmed
                    }
                    last.isDigit() || last == '%' || last == ')' -> {
                        if (trimmed.length + 2 <= maxLength) "$trimmed×(" else trimmed
                    }
                    else -> trimmed
                }
            }
            "+", "-", "×", "÷" -> {
                if (currentExpression.isEmpty()) {
                    ""
                } else {
                    val trimmed = currentExpression.trimEnd('.')
                    if (trimmed.isEmpty()) return ""
                    val last = trimmed.last()
                    when {
                        last == '(' -> {
                            // Allow unary minus right after '(' (e.g., "(-5+10)")
                            if (key == "-" && trimmed.length < maxLength) "$trimmed-" else trimmed
                        }
                        last == '-' && trimmed.length >= 2 && trimmed[trimmed.lastIndex - 1] == '(' -> {
                            // Keep unary minus right after '(' from being replaced with '+', '×', or '÷'
                            trimmed
                        }
                        last in displayOperators -> {
                            trimmed.dropLast(1) + key
                        }
                        trimmed.length < maxLength -> {
                            trimmed + key
                        }
                        else -> trimmed
                    }
                }
            }
            "%" -> {
                if (currentExpression.isEmpty()) return ""
                val last = currentExpression.last()
                if ((last.isDigit() || last == ')') && currentExpression.length < maxLength) {
                    "$currentExpression%"
                } else {
                    currentExpression
                }
            }
            "." -> {
                if (decimalsAllowed == 0) return currentExpression
                if (currentExpression.endsWith("%")) return currentExpression
                if (currentExpression.endsWith(")")) {
                    return if (currentExpression.length + 3 <= maxLength) "$currentExpression×0." else currentExpression
                }
                val lastSegment = currentNumberSegment(currentExpression)
                if (lastSegment.contains(".")) {
                    currentExpression
                } else if (currentExpression.length < maxLength) {
                    currentExpression + if (lastSegment.isEmpty()) "0." else "."
                } else {
                    currentExpression
                }
            }
            "00" -> {
                var next = applyKeypadInput(currentExpression, "0", decimalsAllowed, maxLength)
                if (next != currentExpression || currentNumberSegment(next).contains(".")) {
                    next = applyKeypadInput(next, "0", decimalsAllowed, maxLength)
                }
                next
            }
            else -> {
                if (key.length != 1 || !key[0].isDigit()) return currentExpression
                val digit = key[0]
                if (currentExpression.length >= maxLength) return currentExpression
                // If user types a digit immediately after '%' or ')', insert multiplication cleanly
                val base = if (currentExpression.endsWith("%") || currentExpression.endsWith(")")) {
                    if (currentExpression.length + 2 > maxLength) return currentExpression
                    "$currentExpression×"
                } else {
                    currentExpression
                }
                val segment = currentNumberSegment(base)
                val dotIndex = segment.indexOf('.')
                if (dotIndex >= 0) {
                    val currentFractionDigits = segment.length - dotIndex - 1
                    if (currentFractionDigits >= decimalsAllowed) return base
                }
                if (segment == "0") {
                    if (digit == '0') base else base.dropLast(1) + digit
                } else {
                    base + digit
                }
            }
        }
    }

    private fun currentNumberSegment(expression: String): String {
        val lastBoundaryIndex = expression.indexOfLast { it in displayOperators || it == '(' || it == ')' }
        return if (lastBoundaryIndex == -1) expression else expression.substring(lastBoundaryIndex + 1)
    }

    private fun tokenize(input: String): List<String>? {
        val tokens = mutableListOf<String>()
        var i = 0
        while (i < input.length) {
            val c = input[i]
            when {
                c.isDigit() || c == '.' -> {
                    if (tokens.isNotEmpty() && (tokens.last() == ")" || tokens.last().endsWith("%"))) {
                        tokens.add("*")
                    }
                    val sb = StringBuilder()
                    var dotSeen = false
                    while (i < input.length && (input[i].isDigit() || input[i] == '.')) {
                        if (input[i] == '.') {
                            if (dotSeen) return null
                            dotSeen = true
                        }
                        sb.append(input[i])
                        i++
                    }
                    if (sb.toString() == ".") return null
                    if (i < input.length && input[i] == '%') {
                        sb.append('%')
                        i++
                    }
                    tokens.add(sb.toString())
                    continue
                }
                c == '(' -> {
                    // Implicit multiplication if '(' follows a number, '%', or ')'
                    if (tokens.isNotEmpty()) {
                        val prev = tokens.last()
                        if (prev == ")" || prev == "%" || (prev !in binaryOperators && prev != "(")) {
                            tokens.add("*")
                        }
                    }
                    tokens.add("(")
                }
                c == ')' -> {
                    tokens.add(")")
                }
                c == '%' -> {
                    // Standalone '%' directly after ')'
                    if (tokens.isNotEmpty() && tokens.last() == ")") {
                        tokens.add("%")
                    } else {
                        return null
                    }
                }
                c == '+' || c == '-' || c == '*' || c == '/' -> {
                    // Handle leading unary minus or unary minus right after '('
                    val isUnaryContext = tokens.isEmpty() || tokens.last() in binaryOperators || tokens.last() == "("
                    if (c == '-' && isUnaryContext) {
                        if (i + 1 < input.length && input[i + 1] == '(') {
                            tokens.add("-1")
                            tokens.add("*")
                            i++
                            continue
                        }
                        val sb = StringBuilder("-")
                        var dotSeen = false
                        i++
                        while (i < input.length && (input[i].isDigit() || input[i] == '.')) {
                            if (input[i] == '.') {
                                if (dotSeen) return null
                                dotSeen = true
                            }
                            sb.append(input[i])
                            i++
                        }
                        if (sb.length == 1 || sb.toString() == "-.") {
                            // Trailing unary minus while still typing inside '(' e.g. "(-"
                            if (i == input.length) return tokens
                            return null
                        }
                        if (i < input.length && input[i] == '%') {
                            sb.append('%')
                            i++
                        }
                        tokens.add(sb.toString())
                        continue
                    }
                    tokens.add(c.toString())
                }
                else -> return null
            }
            i++
        }
        return tokens
    }

    private fun parseExpression(tokens: List<String>): Double? {
        if (tokens.isEmpty()) return null
        val working = tokens.toMutableList()

        // Strip trailing incomplete open parentheses / binary operators during live typing
        while (working.isNotEmpty() && (working.last() == "(" || working.last() in binaryOperators)) {
            working.removeAt(working.lastIndex)
        }
        if (working.isEmpty()) return null

        // Auto-close any unclosed '(' so live preview stays smooth while user types inside parentheses
        var openBalance = working.count { it == "(" } - working.count { it == ")" }
        if (openBalance < 0) return null
        while (openBalance > 0) {
            working.add(")")
            openBalance--
        }

        // Iteratively resolve innermost parenthesized sub-expressions
        while (working.contains("(")) {
            val openIdx = working.lastIndexOf("(")
            val closeIdx = (openIdx + 1 until working.size).firstOrNull { working[it] == ")" } ?: return null
            val innerSlice = working.subList(openIdx + 1, closeIdx).toList()
            val innerVal = evaluateFlatTokens(innerSlice) ?: return null
            if (innerVal.isNaN() || innerVal.isInfinite()) return Double.NaN

            val hasTrailingPercent = closeIdx + 1 < working.size && working[closeIdx + 1] == "%"
            val replacementToken = if (hasTrailingPercent) "${innerVal}%" else innerVal.toString()
            val removeEnd = if (hasTrailingPercent) closeIdx + 1 else closeIdx
            for (k in removeEnd downTo openIdx) {
                working.removeAt(k)
            }
            working.add(openIdx, replacementToken)
        }

        if (working.contains(")")) return null
        return evaluateFlatTokens(working)
    }

    private fun evaluateFlatTokens(tokens: List<String>): Double? {
        if (tokens.isEmpty()) return null
        val effective = tokens.toMutableList()
        while (effective.isNotEmpty() && effective.last() in binaryOperators) {
            effective.removeAt(effective.lastIndex)
        }
        if (effective.isEmpty()) return null

        // Pass 1: * and / (higher precedence). Preserve % on standalone additive terms for Pass 2.
        val pass1 = mutableListOf<String>()
        var idx = 0
        while (idx < effective.size) {
            val tok = effective[idx]
            if ((tok == "*" || tok == "/") && pass1.isNotEmpty() && idx + 1 < effective.size) {
                val left = parseNumericToken(pass1.removeAt(pass1.lastIndex))
                val right = parseNumericToken(effective[idx + 1])
                val computed = if (tok == "*") left * right else {
                    if (right == 0.0) Double.NaN else left / right
                }
                pass1.add(computed.toString())
                idx += 2
            } else {
                pass1.add(tok)
                idx++
            }
        }

        // Pass 2: + and - (with financial percentage semantics: e.g. 1000 - 10% = 900, 1000 + 15% = 1150)
        var acc = parseNumericToken(pass1.first())
        var j = 1
        while (j + 1 < pass1.size) {
            val op = pass1[j]
            val rhsToken = pass1[j + 1]
            val rhs = if (rhsToken.endsWith("%")) {
                val pct = rhsToken.dropLast(1).toDouble()
                acc * (pct / 100.0)
            } else {
                rhsToken.toDouble()
            }
            acc = if (op == "+") acc + rhs else acc - rhs
            j += 2
        }
        return acc
    }

    private fun parseNumericToken(token: String): Double {
        return if (token.endsWith("%")) {
            token.dropLast(1).toDouble() / 100.0
        } else {
            token.toDouble()
        }
    }
}
