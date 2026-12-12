package ai.doubleassistant.agent

import java.math.BigDecimal
import java.time.OffsetDateTime

class CalculatorTool : AgentTool {
    override val name = "calculator"
    override val risk = ActionRisk.SAFE

    override suspend fun execute(arguments: Map<String, Any?>): ToolOutcome {
        val expression = arguments["expression"] as? String
            ?: return ToolOutcome.Failure("Missing expression")
        return try {
            val value = ArithmeticExpression(expression).evaluate()
            ToolOutcome.Success(BigDecimal.valueOf(value).stripTrailingZeros().toPlainString())
        } catch (error: IllegalArgumentException) {
            ToolOutcome.Failure(error.message ?: "Invalid arithmetic expression")
        }
    }
}

class CurrentTimeTool : AgentTool {
    override val name = "current_time"
    override val risk = ActionRisk.SAFE

    override suspend fun execute(arguments: Map<String, Any?>): ToolOutcome =
        ToolOutcome.Success(OffsetDateTime.now().toString())
}

/** Small arithmetic parser: no scripting, variables, reflection, or arbitrary code execution. */
internal class ArithmeticExpression(private val source: String) {
    private var index = 0

    fun evaluate(): Double {
        require(source.isNotBlank()) { "Expression is blank" }
        require(source.length <= 256) { "Expression is too long" }
        val result = parseExpression()
        skipWhitespace()
        require(index == source.length) { "Unexpected character at position $index" }
        require(result.isFinite()) { "Result is not finite" }
        return result
    }

    private fun parseExpression(): Double {
        var value = parseTerm()
        while (true) {
            skipWhitespace()
            value = when (peek()) {
                '+' -> {
                    index++
                    value + parseTerm()
                }
                '-' -> {
                    index++
                    value - parseTerm()
                }
                else -> return value
            }
        }
    }

    private fun parseTerm(): Double {
        var value = parseFactor()
        while (true) {
            skipWhitespace()
            value = when (peek()) {
                '*' -> {
                    index++
                    value * parseFactor()
                }
                '/' -> {
                    index++
                    val divisor = parseFactor()
                    require(divisor != 0.0) { "Division by zero" }
                    value / divisor
                }
                else -> return value
            }
        }
    }

    private fun parseFactor(): Double {
        skipWhitespace()
        return when (peek()) {
            '+' -> {
                index++
                parseFactor()
            }
            '-' -> {
                index++
                -parseFactor()
            }
            '(' -> {
                index++
                val value = parseExpression()
                skipWhitespace()
                require(peek() == ')') { "Missing closing parenthesis" }
                index++
                value
            }
            else -> parseNumber()
        }
    }

    private fun parseNumber(): Double {
        skipWhitespace()
        val start = index
        var decimalPoints = 0
        while (index < source.length) {
            val character = source[index]
            if (character == '.') {
                decimalPoints++
                require(decimalPoints <= 1) { "Invalid number" }
                index++
            } else if (character.isDigit()) {
                index++
            } else {
                break
            }
        }
        require(index > start) { "Expected a number at position $start" }
        return source.substring(start, index).toDoubleOrNull()
            ?: throw IllegalArgumentException("Invalid number")
    }

    private fun skipWhitespace() {
        while (index < source.length && source[index].isWhitespace()) index++
    }

    private fun peek(): Char? = source.getOrNull(index)
}
