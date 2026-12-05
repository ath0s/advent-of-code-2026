import org.intellij.lang.annotations.Language
import kotlin.time.measureTimedValue

interface Day {

    fun partOne(@Language("file-reference") filename: String, verbose: Boolean = false): Any

    fun partTwo(@Language("file-reference") filename: String, verbose: Boolean = false): Any

    abstract class Main(@Language("file-reference") private val filename: String) {

        fun main(verbose: Boolean = false) {
            val day = Day()

            println(day::class.simpleName)

            fun runPart(function: (String, Boolean) -> Any, name: String) {
                try {
                    measureTimedValue { function(filename, verbose) }.run {
                        println("$name: $value\t($duration)")
                    }
                } catch(_: NotImplementedError) {
                    println("$name: <not implemented")
                }
            }

            runPart(day::partOne, "Part One")
            runPart(day::partTwo, "Part Two")
        }

        private fun Day() =
            javaClass.declaringClass.kotlin.newInstance<Day>()
    }
}

