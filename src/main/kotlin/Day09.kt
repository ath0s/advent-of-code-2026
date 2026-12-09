import kotlin.io.path.readLines
import java.util.ArrayDeque

class Day09: Day {
    override fun partOne(filename: String, verbose: Boolean): Any {
        val mainboard = Mainboard(filename)
        mainboard.deduce()
        return mainboard.printTime()
    }

    override fun partTwo(filename: String, verbose: Boolean): Any {
        val mainboard = Mainboard(filename)
        mainboard.deduce()
        check(mainboard.repairAsSingleLoop()) { "No single-loop repair exists for this mainboard" }
        return mainboard.printTime()
    }

    private class Mainboard(filename: String) {
        private val rows = filename.asPath().readLines()
        private val height = rows.size
        private val width = rows.firstOrNull()?.length ?: 0
        private val cellCount = height * width
        private val directions = intArrayOf(1, 2, 4, 8)
        private val oppositeDirections = intArrayOf(4, 8, 1, 2)
        private val rowOffsets = intArrayOf(-1, 0, 1, 0)
        private val columnOffsets = intArrayOf(0, 1, 0, -1)
        private val pipeMasks = intArrayOf(5, 10, 6, 12, 3, 9, 0)
        private val printTimes = longArrayOf(2, 3, 5, 7, 11, 13, 0)
        private val neighbors = Array(cellCount) { cell ->
            val row = cell / width
            val column = cell % width
            IntArray(4) { direction ->
                val neighborRow = row + rowOffsets[direction]
                val neighborColumn = column + columnOffsets[direction]
                if (neighborRow in 0 until height && neighborColumn in 0 until width) {
                    neighborRow * width + neighborColumn
                } else {
                    -1
                }
            }
        }
        private val domains = IntArray(cellCount)
        private val changes = ArrayList<Int>()
        private val nonObstructionCount: Int

        init {
            require(height > 0 && width > 0 && rows.all { it.length == width }) {
                "The mainboard must be a non-empty rectangular grid"
            }
            for (row in rows.indices) {
                for (column in 0 until width) {
                    val cell = row * width + column
                    val shapeIndex = when (val tile = rows[row][column]) {
                        '.' -> -1
                        '#' -> 6
                        '|' -> 0
                        '-' -> 1
                        'F' -> 2
                        '7' -> 3
                        'L' -> 4
                        'J' -> 5
                        else -> error("Unknown tile '$tile'")
                    }
                    domains[cell] = if (shapeIndex == -1) {
                        (1 shl 6) - 1
                    } else {
                        1 shl shapeIndex
                    }
                }
            }
            nonObstructionCount = rows.sumOf { line -> line.count { it != '#' } }
        }

        fun deduce() {
            check(propagate(-1)) { "The mainboard has inconsistent trace constraints" }
            changes.clear()
        }

        fun printTime(): Long {
            var total = 0L
            for (cell in domains.indices) {
                val domain = domains[cell]
                check(domain != 0) { "The mainboard has inconsistent trace constraints" }
                if (Integer.bitCount(domain) == 1 && domain != 1 shl 6) {
                    val shape = Integer.numberOfTrailingZeros(domain)
                    val row = cell / width
                    val column = cell % width
                    total += printTimes[shape] * (1L + row + 1000L * column)
                }
            }
            return total
        }

        fun repairAsSingleLoop(): Boolean = searchForLoop()

        private fun searchForLoop(): Boolean {
            if (!singleLoopStillPossible()) return false

            val branchCell = selectBranchCell()
            if (branchCell == -1) return true

            var options = domains[branchCell]
            while (options != 0) {
                val option = options and -options
                options = options xor option
                val checkpoint = changes.size
                changes.add(branchCell)
                changes.add(domains[branchCell])
                domains[branchCell] = option
                if (propagate(branchCell) && searchForLoop()) return true
                rollback(checkpoint)
            }
            return false
        }

        private fun selectBranchCell(): Int {
            var bestCell = -1
            var bestOptionCount = Int.MAX_VALUE
            var bestScore = Int.MIN_VALUE
            for (cell in domains.indices) {
                val optionCount = Integer.bitCount(domains[cell])
                if (optionCount !in 2..bestOptionCount) continue
                var score = 0
                for (neighbor in neighbors[cell]) {
                    if (neighbor >= 0) {
                        score += 7 - Integer.bitCount(domains[neighbor])
                    }
                }
                if (optionCount < bestOptionCount || score > bestScore) {
                    bestCell = cell
                    bestOptionCount = optionCount
                    bestScore = score
                }
            }
            return bestCell
        }

        private fun propagate(seed: Int): Boolean {
            val queue = ArrayDeque<Int>()
            val queued = BooleanArray(cellCount)

            fun enqueue(cell: Int) {
                if (!queued[cell]) {
                    queued[cell] = true
                    queue.addLast(cell)
                }
            }

            if (seed < 0) {
                for (cell in domains.indices) enqueue(cell)
            } else {
                enqueue(seed)
                for (neighbor in neighbors[seed]) {
                    if (neighbor >= 0) enqueue(neighbor)
                }
            }

            while (queue.isNotEmpty()) {
                val cell = queue.removeFirst()
                queued[cell] = false
                val oldDomain = domains[cell]
                var remaining = 0
                var candidates = oldDomain
                while (candidates != 0) {
                    val candidate = candidates and -candidates
                    candidates = candidates xor candidate
                    val shape = pipeMasks[Integer.numberOfTrailingZeros(candidate)]
                    var supported = true
                    for (direction in directions.indices) {
                        val neighbor = neighbors[cell][direction]
                        val connects = shape and directions[direction] != 0
                        if (neighbor < 0) {
                            if (connects) supported = false
                        } else {
                            var neighborCandidates = domains[neighbor]
                            var hasSupport = false
                            while (neighborCandidates != 0) {
                                val neighborCandidate = neighborCandidates and -neighborCandidates
                                neighborCandidates = neighborCandidates xor neighborCandidate
                                val neighborShape = pipeMasks[Integer.numberOfTrailingZeros(neighborCandidate)]
                                if ((neighborShape and oppositeDirections[direction] != 0) == connects) {
                                    hasSupport = true
                                    break
                                }
                            }
                            if (!hasSupport) supported = false
                        }
                        if (!supported) break
                    }
                    if (supported) remaining = remaining or candidate
                }

                if (remaining == 0) return false
                if (remaining != oldDomain) {
                    changes.add(cell)
                    changes.add(oldDomain)
                    domains[cell] = remaining
                    for (neighbor in neighbors[cell]) {
                        if (neighbor >= 0) enqueue(neighbor)
                    }
                }
            }
            return true
        }

        private fun singleLoopStillPossible(): Boolean {
            val commonShapes = IntArray(cellCount) { 15 }
            val possibleShapes = IntArray(cellCount)
            for (cell in domains.indices) {
                var candidates = domains[cell]
                while (candidates != 0) {
                    val candidate = candidates and -candidates
                    candidates = candidates xor candidate
                    val shape = pipeMasks[Integer.numberOfTrailingZeros(candidate)]
                    commonShapes[cell] = commonShapes[cell] and shape
                    possibleShapes[cell] = possibleShapes[cell] or shape
                }
            }

            val parent = IntArray(cellCount) { cell ->
                if (domains[cell] == 1 shl 6) -1 else cell
            }
            val componentSize = IntArray(cellCount) { if (parent[it] == -1) 0 else 1 }

            fun findRoot(cell: Int): Int {
                var root = cell
                while (parent[root] != root) root = parent[root]
                var current = cell
                while (parent[current] != current) {
                    val next = parent[current]
                    parent[current] = root
                    current = next
                }
                return root
            }

            fun join(first: Int, second: Int): Boolean {
                var firstRoot = findRoot(first)
                var secondRoot = findRoot(second)
                if (firstRoot == secondRoot) return componentSize[firstRoot] == nonObstructionCount
                if (componentSize[firstRoot] < componentSize[secondRoot]) {
                    val swap = firstRoot
                    firstRoot = secondRoot
                    secondRoot = swap
                }
                parent[secondRoot] = firstRoot
                componentSize[firstRoot] += componentSize[secondRoot]
                return true
            }

            for (cell in domains.indices) {
                for (direction in intArrayOf(1, 2)) {
                    val neighbor = neighbors[cell][direction]
                    if (neighbor >= 0 &&
                        commonShapes[cell] and directions[direction] != 0 &&
                        commonShapes[neighbor] and oppositeDirections[direction] != 0 &&
                        !join(cell, neighbor)
                    ) {
                        return false
                    }
                }
            }

            val firstTrace = domains.indexOfFirst { it != 1 shl 6 }
            if (firstTrace == -1) return false
            val visited = BooleanArray(cellCount)
            val queue = ArrayDeque<Int>()
            queue.addLast(firstTrace)
            visited[firstTrace] = true
            var reachable = 0
            while (queue.isNotEmpty()) {
                val cell = queue.removeFirst()
                reachable++
                for (direction in directions.indices) {
                    val neighbor = neighbors[cell][direction]
                    if (neighbor < 0 || visited[neighbor] ||
                        possibleShapes[cell] and directions[direction] == 0 ||
                        possibleShapes[neighbor] and oppositeDirections[direction] == 0
                    ) continue
                    visited[neighbor] = true
                    queue.addLast(neighbor)
                }
            }
            return reachable == nonObstructionCount
        }

        private fun rollback(checkpoint: Int) {
            while (changes.size > checkpoint) {
                val oldDomain = changes.removeAt(changes.lastIndex)
                val cell = changes.removeAt(changes.lastIndex)
                domains[cell] = oldDomain
            }
        }
    }

    companion object : Day.Main("Day09.txt") {
        @JvmStatic
        fun main(args: Array<String>) = main()
    }
}