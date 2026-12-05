import kotlin.io.path.readText
import kotlin.text.forEach

class Day02 : Day {
    override fun partOne(filename: String, verbose: Boolean): Long {
        if (verbose) {
            distances.forEach { [from, destinations] ->
                println("$from:")
                destinations.forEach { [destination, distance] ->
                    println("   $destination = $distance")
                }
            }
        }
        val program = filename.asPath().readText()

        return program.totalDistance(verbose)
    }

    override fun partTwo(filename: String, verbose: Boolean): Long {
        val program = StringBuilder(filename.asPath().readText())
        var current = 'r'
        program.forEachIndexed { index, next ->
            val currentDistances = distances[current]!!.entries
                .sortedByDescending { [_, distance] -> distance }
                .map { [to] -> to }

            for (replacement in currentDistances) {
                val replacementIndex = program.indexOf(replacement, index)
                if (replacementIndex >= 0) {
                    if (replacement != next) {
                        if (verbose) {
                            print("$program -> ")
                        }
                        program[index] = replacement
                        program[replacementIndex] = next
                        if (verbose) {
                            println("$program")
                        }
                    }
                    break
                }
            }
            current = program[index]
        }
        if (verbose) {
            println("$program")
        }
        return program.toString().totalDistance(verbose)
    }

    private fun String.totalDistance(verbose: Boolean): Long {
        var distance = 0L
        var from = 'r'

        forEach { to ->
            val nextDistance = distances[from]!![to]!!
            if (verbose) {
                println("Move from $from to $to = $nextDistance")
            }
            distance += nextDistance
            from = to
        }
        return distance
    }

    private val distances = PATTERN.mapIndexed { fromIndex, from ->
        from to PATTERN.mapIndexed { toIndex, to ->
            val distance = toIndex - fromIndex
            to to if (distance < 1) PATTERN.length + distance else distance
        }.toMap()
    }.toMap()

    companion object : Day.Main("Day02.txt") {

        private const val PATTERN = "roygbv"

        @JvmStatic
        fun main(args: Array<String>) = main()
    }
}
