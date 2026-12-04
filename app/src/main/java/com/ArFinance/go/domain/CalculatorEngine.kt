package com.ArFinance.go.domain

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.roundToLong

object CalculatorEngine {

    sealed class EvalResult {
        data class Success(val value: BigDecimal, val roundedRupiah: Long) : EvalResult()
        data class Error(val message: String) : EvalResult()
    }

    fun evaluate(rawExpression: String): EvalResult {
        val normalized = rawExpression
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace(",", ".")
            .replace("\\s+".toRegex(), "")

        if (normalized.isEmpty()) {
            return EvalResult.Success(BigDecimal.ZERO, 0L)
        }

        return try {
            val tokens = tokenize(normalized)
            if (tokens.isEmpty()) {
                return EvalResult.Success(BigDecimal.ZERO, 0L)
            }
            val parser = Parser(tokens)
            val result = parser.parseExpression()
            if (parser.hasMore()) {
                return EvalResult.Error("Ekspresi tidak valid")
            }
            val clean = result.stripTrailingZeros()
            val rounded = clean.setScale(0, RoundingMode.HALF_UP).longValueExact()
            EvalResult.Success(clean, rounded)
        } catch (e: ArithmeticException) {
            EvalResult.Error(e.message ?: "Tidak dapat membagi dengan nol")
        } catch (e: IllegalArgumentException) {
            EvalResult.Error(e.message ?: "Input tidak valid")
        } catch (_: Exception) {
            EvalResult.Error("Input tidak valid")
        }
    }

    private sealed class Token {
        data class Number(val value: BigDecimal) : Token()
        data class Op(val symbol: Char) : Token()
        data object Percent : Token()
    }

    private fun tokenize(input: String): List<Token> {
        val tokens = mutableListOf<Token>()
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            when {
                ch.isDigit() || ch == '.' -> {
                    val start = i
                    var dotCount = 0
                    while (i < input.length && (input[i].isDigit() || input[i] == '.')) {
                        if (input[i] == '.') dotCount++
                        if (dotCount > 1) throw IllegalArgumentException("Desimal tidak valid")
                        i++
                    }
                    val numStr = input.substring(start, i)
                    if (numStr == ".") throw IllegalArgumentException("Angka tidak valid")
                    tokens.add(Token.Number(BigDecimal(numStr)))
                }
                ch == '%' -> {
                    tokens.add(Token.Percent)
                    i++
                }
                ch in charArrayOf('+', '-', '*', '/') -> {
                    tokens.add(Token.Op(ch))
                    i++
                }
                else -> throw IllegalArgumentException("Karakter tidak dikenali")
            }
        }
        return tokens
    }

    private class Parser(private val tokens: List<Token>) {
        private var pos = 0

        fun hasMore(): Boolean = pos < tokens.size

        fun parseExpression(): BigDecimal {
            var left = parseTerm()
            while (pos < tokens.size) {
                val token = tokens[pos]
                if (token is Token.Op && (token.symbol == '+' || token.symbol == '-')) {
                    pos++
                    val right = parseTerm()
                    left = if (token.symbol == '+') left.add(right) else left.subtract(right)
                } else {
                    break
                }
            }
            return left
        }

        private fun parseTerm(): BigDecimal {
            var left = parseFactor()
            while (pos < tokens.size) {
                val token = tokens[pos]
                if (token is Token.Op && (token.symbol == '*' || token.symbol == '/')) {
                    pos++
                    val right = parseFactor()
                    left = if (token.symbol == '*') {
                        left.multiply(right)
                    } else {
                        if (right.compareTo(BigDecimal.ZERO) == 0) {
                            throw ArithmeticException("Pembagian dengan nol tidak diizinkan")
                        }
                        left.divide(right, 8, RoundingMode.HALF_UP)
                    }
                } else {
                    break
                }
            }
            return left
        }

        private fun parseFactor(): BigDecimal {
            if (pos >= tokens.size) throw IllegalArgumentException("Ekspresi belum lengkap")
            val token = tokens[pos]
            var value = when (token) {
                is Token.Op -> {
                    if (token.symbol == '-') {
                        pos++
                        parseFactor().negate()
                    } else if (token.symbol == '+') {
                        pos++
                        parseFactor()
                    } else {
                        throw IllegalArgumentException("Operator tidak valid")
                    }
                }
                is Token.Number -> {
                    pos++
                    token.value
                }
                else -> throw IllegalArgumentException("Urutan tidak valid")
            }
            while (pos < tokens.size && tokens[pos] is Token.Percent) {
                pos++
                value = value.divide(BigDecimal(100), 8, RoundingMode.HALF_UP)
            }
            return value
        }
    }

    fun formatResultNumber(value: BigDecimal): String {
        val stripped = value.stripTrailingZeros()
        return if (stripped.scale() <= 0) {
            stripped.toPlainString()
        } else {
            stripped.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
        }
    }

    fun safePositiveRupiah(value: BigDecimal): Long {
        val rounded = value.toDouble().roundToLong()
        return if (rounded < 0L) 0L else rounded
    }
}
