import Day05.OverflowPolicy.DROP
import Day05.OverflowPolicy.NOOP
import kotlin.io.path.readText

class Day05 : Day {

    override fun partOne(filename: String, verbose: Boolean) =
        // Part 1: unbounded values, at most 3 presses, overflow = drop
        Microwave(parseButtons(filename.asPath().readText())).solve(3)

    override fun partTwo(filename: String, verbose: Boolean) =
        // Part 2: 4-digit screen, unlimited presses, overflow = no-op
        Microwave(parseButtons(filename.asPath().readText()), 9999, NOOP).solve()

    private sealed interface Button {
        /** Returns the new value, or null if the operation overflows Long. */
        fun apply(v: Long): Long?
    }

    private class Append(private val a: Long) : Button {
        private val shift = 10L.let { base ->
            var s = 1L
            repeat(a.toString().length) { s *= base }
            s
        }

        override fun apply(v: Long) = when (v) {
            0L -> a
            else -> runCatching { Math.addExact(Math.multiplyExact(v, shift), a) }.getOrNull()
        }
    }

    private class Multiply(private val a: Long) : Button {
        override fun apply(v: Long) = runCatching { Math.multiplyExact(v, a) }.getOrNull()
    }

    private class Divide(private val a: Long) : Button {
        override fun apply(v: Long) =
            if (a == 0L) v else v / a   // truncation == floor for non-negative values
    }

    private class Replace(private val from: String, private val to: String) : Button {
        override fun apply(v: Long) = v.toString().replace(from, to).toLongOrNull()
    }

    private object Oct : Button {
        // Digits of the octal representation: 123 -> "173" -> 173
        override fun apply(v: Long) = v.toString(8).toLongOrNull()
    }

    private object Bksp : Button {
        override fun apply(v: Long): Long? {
            val s = v.toString()
            return if (s.length <= 1) 0L else s.dropLast(1).toLongOrNull()
        }
    }

    private fun parseButtons(input: String): List<Button> =
        Regex("\\[([^]]+)]").findAll(input).map { m ->
            val label = m.groupValues[1]
            when {
                label == "oct" -> Oct
                label == "bksp" -> Bksp
                label.startsWith("*") -> Multiply(label.drop(1).toLong())
                label.startsWith("/") -> Divide(label.drop(1).toLong())
                label.contains("->") -> label.split("->").let { [a, b] -> Replace(a, b) }
                else -> Append(label.toLong())
            }
        }.toList()

    enum class OverflowPolicy {
        DROP,   // part 1: an overflowing result is discarded
        NOOP    // part 2: an overflowing result leaves the display unchanged
    }

    private class Microwave(
        private val buttons: List<Button>,
        private val cap: Long = Long.MAX_VALUE,
        private val overflowPolicy: OverflowPolicy = DROP,
    ) {
        /** Applies one button to v, honoring the cap and overflow policy. */
        private fun press(v: Long, b: Button): Long? {
            val r = b.apply(v) ?: return if (overflowPolicy == NOOP) v else null
            return if (r <= cap) r else if (overflowPolicy == NOOP) v else null
        }

        /** Sum of every distinct value reachable from 0 in at most [maxPresses] presses. */
        fun solve(maxPresses: Int = Int.MAX_VALUE): Long {
            val seen = mutableSetOf<Long>()
            var frontier = setOf(0L)
            seen += 0L
            for (_ in 0 until maxPresses) {
                if (frontier.isEmpty()) break
                frontier = frontier.asSequence()
                    .flatMap { v -> buttons.mapNotNull { press(v, it) } }
                    .filterNot { it in seen }
                    .toSet()
                seen += frontier
            }
            return seen.sum()
        }
    }

    companion object : Day.Main("Day05.txt") {
        @JvmStatic
        fun main(args: Array<String>) = main()
    }
}