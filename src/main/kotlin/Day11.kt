import kotlin.io.path.readLines

class Day11 : Day {
    private val instructionPattern = Regex("""acc = (acc|-?\d+) ([-+]) (acc|-?\d+)(?: if acc ([<>]) (-?\d+))?""")

    override fun partOne(filename: String, verbose: Boolean): Long {
        val instructions = parseInstructions(filename)

        return instructions.fold(2026L) { acc, instruction -> instruction(acc) }
    }

    override fun partTwo(filename: String, verbose: Boolean): Long {
        val instructions = parseInstructions(filename)
        val locations = instructions.asReversed().fold(listOf(Interval(2026L, 2026L))) { intervals, instruction ->
            normalize(intervals.flatMap(instruction::preimages))
        }

        if (verbose) {
            println("Matching location ranges: $locations")
        }

        return locations.sumOf { (start, end) -> end - start + 1 }
    }

    private fun parseInstructions(filename: String): List<Instruction> =
        filename.asPath().readLines().map { line ->
            val match = instructionPattern.matchEntire(line)
                ?: error("Cannot parse '$line'")
            val first = match.groupValues[1]
            val operator = match.groupValues[2]
            val third = match.groupValues[3]
            val [operation, operand] = when {
                first == "acc" && operator == "+" && third != "acc" ->
                    Operation.ADD to third.toLong()
                third == "acc" && operator == "-" && first != "acc" ->
                    Operation.SUBTRACT_FROM to first.toLong()
                else -> error("Cannot parse '$line'")
            }
            val condition = match.groups[4]?.let {
                val comparison = when (it.value) {
                    "<" -> Comparison.LESS_THAN
                    ">" -> Comparison.GREATER_THAN
                    else -> error("Cannot parse '$line'")
                }
                Condition(comparison, match.groupValues[5].toLong())
            }
            Instruction(operation, operand, condition)
        }

    private enum class Operation {
        ADD,
        SUBTRACT_FROM,
    }

    private enum class Comparison {
        LESS_THAN,
        GREATER_THAN,
    }

    private data class Condition(val comparison: Comparison, val threshold: Long) {
        fun matches(value: Long): Boolean =
            when (comparison) {
                Comparison.LESS_THAN -> value < threshold
                Comparison.GREATER_THAN -> value > threshold
            }

        fun matchingPart(interval: Interval): Interval? =
            when (comparison) {
                Comparison.LESS_THAN -> when {
                    interval.start >= threshold -> null
                    else -> interval.copy(end = minOf(interval.end, threshold - 1))
                }
                Comparison.GREATER_THAN -> when {
                    interval.end <= threshold -> null
                    else -> interval.copy(start = maxOf(interval.start, threshold + 1))
                }
            }

        fun nonMatchingPart(interval: Interval): Interval? =
            when (comparison) {
                Comparison.LESS_THAN -> when {
                    interval.end < threshold -> null
                    else -> interval.copy(start = maxOf(interval.start, threshold))
                }
                Comparison.GREATER_THAN -> when {
                    interval.start > threshold -> null
                    else -> interval.copy(end = minOf(interval.end, threshold))
                }
            }
    }

    private data class Interval(val start: Long, val end: Long) {
        init {
            require(start <= end)
        }
    }

    private data class Instruction(
        private val operation: Operation,
        private val operand: Long,
        private val condition: Condition?,
    ) {
        operator fun invoke(acc: Long): Long =
            if (condition == null || condition.matches(acc)) {
                when (operation) {
                    Operation.ADD -> acc + operand
                    Operation.SUBTRACT_FROM -> operand - acc
                }
            } else {
                acc
            }

        fun preimages(output: Interval): List<Interval> = buildList {
            condition?.nonMatchingPart(output)?.let(::add)

            val input = when (operation) {
                Operation.ADD -> Interval(output.start - operand, output.end - operand)
                Operation.SUBTRACT_FROM -> Interval(operand - output.end, operand - output.start)
            }
            add(condition?.matchingPart(input) ?: if (condition == null) input else return@buildList)
        }
    }

    private fun normalize(intervals: List<Interval>): List<Interval> =
        intervals.sortedBy { it.start }.fold(mutableListOf()) { result, interval ->
            val previous = result.lastOrNull()
            if (previous != null && (previous.end == Long.MAX_VALUE || interval.start <= previous.end + 1)) {
                result[result.lastIndex] = previous.copy(end = maxOf(previous.end, interval.end))
            } else {
                result.add(interval)
            }
            result
        }

    companion object : Day.Main("Day11.txt") {
        @JvmStatic
        fun main(args: Array<String>) = main()
    }
}