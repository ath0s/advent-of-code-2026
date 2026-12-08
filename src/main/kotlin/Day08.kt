import kotlin.io.path.readLines

class Day08: Day {
    override fun partOne(filename: String, verbose: Boolean): String {
        val [first, second, third] = filename.asPath().readLines()
        val seed = first.substringAfter(": ")
        val start = second.substringAfter(": ").toInt()
        val length = third.substringAfter(": ").toInt()
        val generated = StringBuilder(seed)
        var step = 1
        do {
            if (verbose) {
                println("Step $step:")
                println(generated)
                print(" ".repeat(step - 1))
                println("^".repeat(step))
            }

            val extensionStart = step - 1
            val extension = generated.substring(extensionStart, extensionStart + step)
            generated.append(extension.reversed())
            if (verbose) {
                println(generated)
                print(" ".repeat(generated.length - extension.length))
                println("^".repeat(extension.length))
                println()
            }

            step++
        } while (generated.length <= start + length)

        if (verbose) {
            println("Password starting at $start letter, $length letters long:")
            println(generated)
            print(" ".repeat(start - 1))
            println("^".repeat(length))
        }

        return generated.substring(start - 1, (start - 1) + length)
    }

    override fun partTwo(filename: String, verbose: Boolean): Any {
        val [first, second, third] = filename.asPath().readLines()
        val seed = first.substringAfter(": ")
        val start = second.substringAfter(": ").toLong() + 100_000_000_000_000L
        val length = third.substringAfter(": ").toInt()
        val firstIndex = start - 1
        val lastIndex = firstIndex + length - 1
        val seedLength = seed.length.toLong()

        fun lengthAfter(step: Long) = seedLength + step * (step + 1) / 2

        fun stepContaining(index: Long, upperBound: Long): Long {
            var low = 0L
            var high = upperBound
            while (low < high) {
                val middle = low + (high - low) / 2
                if (lengthAfter(middle) > index) {
                    high = middle
                } else {
                    low = middle + 1
                }
            }
            return low
        }

        fun characterAt(index: Long): Char {
            var position = index
            var upperBound = 1L
            while (lengthAfter(upperBound) <= position) {
                upperBound *= 2
            }

            var step = stepContaining(position, upperBound)
            while (position >= seedLength) {
                val previousLength = lengthAfter(step - 1)
                position = 2 * step - 2 - (position - previousLength)
                step--
                step = stepContaining(position, step)
            }
            return seed[position.toInt()]
        }

        val password = (firstIndex..lastIndex).map(::characterAt).joinToString("")
        if (verbose) {
            println("Password starting at $start letter, $length letters long:")
            println(password)
        }
        return password
    }

    companion object : Day.Main("Day08.txt") {
        @JvmStatic
        fun main(args: Array<String>) = main()
    }
}