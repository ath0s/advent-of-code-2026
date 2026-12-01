import java.util.Comparator.reverseOrder
import kotlin.io.path.readLines

class Day01 : Day {
    override fun partOne(filename: String, verbose: Boolean) =
        findValues(filename, verbose, reverseOrder())

    override fun partTwo(filename: String, verbose: Boolean)=
        findValues(filename, verbose, naturalOrder())

    private fun findValues(filename: String, verbose: Boolean, comparator: Comparator<Int>): Long {
        val [first, second, third] = filename.asPath().readLines()
            .map(String::toLong)
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedWith(compareBy(comparator) { [_, count] -> count })
            .map { [value] -> value }
            .take(3)

        if (verbose) {
            println("Found $first, $second and $third")
        }

        return first * second * third
    }

    companion object : Day.Main("Day01.txt") {

        @JvmStatic
        fun main(args: Array<String>) = main()
    }
}