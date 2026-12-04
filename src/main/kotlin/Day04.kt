import kotlin.io.path.readLines

class Day04 : Day {
    override fun partOne(filename: String, verbose: Boolean): Long {
        val lines = filename.asPath().readLines()
        return lines.sumOf { PeriodFinder(it.length).minInstructions(it) }.toLong()
    }

    override fun partTwo(filename: String, verbose: Boolean): Long {
        val joined = filename.asPath().readLines().joinToString("")
        val periodFinder = PeriodFinder(joined.length)
        return periodFinder.minInstructions(joined).toLong()
    }

    /**
     * Finds the shortest printer-instruction sequence (period) for a barcode
     * pattern. Reusable across patterns; amortizes its scratch arrays.
     */
    class PeriodFinder(maxLen: Int) {
        // Scratch arrays, sized for the longest pattern we'll ever check.
        private val slotChar = CharArray(maxLen)   // color assigned to each residue slot
        private val slotStamp = IntArray(maxLen)    // which candidate p each slot was last claimed by

        /**
         * Candidate period p is feasible iff no two known positions that are
         * congruent mod p carry different colors. Single pass, aborts on the
         * first collision. Uses the "stamp" trick to avoid clearing slots
         * between candidates: a slot is unclaimed for period p exactly when
         * slotStamp[s] != p.
         */
        private fun feasible(pattern: String, p: Int): Boolean {
            for (i in pattern.indices) {
                val c = pattern[i]
                if (c == '?') continue
                val s = i % p
                if (slotStamp[s] != p) {
                    slotStamp[s] = p
                    slotChar[s] = c
                } else if (slotChar[s] != c) {
                    return false   // known position collides with a different color -> p is bad
                }
            }
            return true
        }

        /** Smallest feasible period; p == pattern.size always works, so this terminates. */
        fun minInstructions(pattern: String): Int {
            val n = pattern.length
            for (p in 1..n) {
                if (feasible(pattern, p)) return p
            }
            throw AssertionError("unreachable: p == n is always feasible")
        }
    }


    companion object : Day.Main("Day04.txt") {
        @JvmStatic
        fun main(args: Array<String>) = main()
    }
}