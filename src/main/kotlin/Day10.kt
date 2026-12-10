import java.util.PriorityQueue
import java.util.ArrayDeque
import kotlin.io.path.readLines


class Day10: Day {
    override fun partOne(filename: String, verbose: Boolean): Long {
        val regions = parseRegions(filename)

        require(regions.isNotEmpty()) { "Input contains no regions" }
        return regions.mapIndexed { index, grid ->
            val instructions = minimumInstructions(grid)
            if (verbose) {
                println("Region ${index + 1}: $instructions instructions")
            }
            instructions
        }.reduce(Long::times)
    }

    override fun partTwo(filename: String, verbose: Boolean): Long {
        val regions = parseRegions(filename)

        require(regions.isNotEmpty()) { "Input contains no regions" }
        return regions.mapIndexed { index, grid ->
            val instructions = minimumBroadcastInstructions(grid)
            if (verbose) {
                println("Region ${index + 1}: $instructions broadcast instructions")
            }
            instructions
        }.reduce(Long::times)
    }

    private fun parseRegions(filename: String): List<List<String>> =
        filename.asPath().readLines()
            .fold(mutableListOf<MutableList<String>>()) { acc, line ->
                if (line.isBlank()) {
                    if (acc.isNotEmpty() && acc.last().isNotEmpty()) acc.add(mutableListOf())
                } else {
                    if (acc.isEmpty()) acc.add(mutableListOf())
                    acc.last().add(line)
                }
                acc
            }
            .filter { it.isNotEmpty() }

    private fun minimumInstructions(grid: List<String>): Long {
        val (robots, shelters, width) = parseRegion(grid)

        val shelterIndexes = shelters.withIndex().associate { [index, cell] -> cell to index }
        val costs = Array(robots.size) { IntArray(shelters.size) { UNREACHABLE } }
        robots.forEachIndexed { robotIndex, start ->
            val distances = shortestPaths(grid, width, start)
            shelters.forEach { shelter ->
                val distance = distances[shelter]
                if (distance >= 0) costs[robotIndex][shelterIndexes.getValue(shelter)] = distance
            }
        }

        return minimumAssignmentCost(costs)
    }

    private fun minimumBroadcastInstructions(grid: List<String>): Long {
        val (robots, shelters, width) = parseRegion(grid)
        val height = grid.size
        val shelterCells = shelters.toHashSet()
        val distancesToShelter = IntArray(height * width) { -1 }
        val queue = ArrayDeque<Int>()
        shelters.forEach { shelter ->
            distancesToShelter[shelter] = 0
            queue.addLast(shelter)
        }
        while (queue.isNotEmpty()) {
            val cell = queue.removeFirst()
            val row = cell / width
            val column = cell % width
            for (next in adjacentCells(row, column, width, height)) {
                if (next >= 0 && distancesToShelter[next] < 0 && grid[next / width][next % width] != '#') {
                    distancesToShelter[next] = distancesToShelter[cell] + 1
                    queue.addLast(next)
                }
            }
        }

        fun heuristic(positions: IntArray): Int {
            var maximum = 0
            var sum = 0
            for (position in positions) {
                val distance = distancesToShelter[position]
                check(distance >= 0) { "A robot cannot reach any shelter" }
                maximum = maxOf(maximum, distance)
                sum += distance
            }
            return maxOf(maximum, (sum + positions.size - 1) / positions.size)
        }

        val initial = Configuration(robots.sorted().toIntArray())
        val bestDistance = hashMapOf(initial to 0)
        val frontier = PriorityQueue(compareBy<SearchNode> { it.estimate }.thenBy { it.distance })
        frontier.add(SearchNode(initial, 0, heuristic(initial.positions)))

        while (frontier.isNotEmpty()) {
            val (configuration, distance, _) = frontier.remove()
            if (bestDistance[configuration] != distance) continue
            if (configuration.positions.all { it in shelterCells }) return distance.toLong()

            for (direction in BROADCAST_DIRECTIONS) {
                val nextPositions = broadcastMove(configuration.positions, direction, grid, width)
                val next = Configuration(nextPositions)
                if (next == configuration) continue
                val nextDistance = distance + 1
                if (nextDistance < (bestDistance[next] ?: Int.MAX_VALUE)) {
                    bestDistance[next] = nextDistance
                    frontier.add(SearchNode(next, nextDistance, nextDistance + heuristic(nextPositions)))
                }
            }
        }

        error("No broadcast instruction sequence can place every robot in a shelter")
    }

    private fun parseRegion(grid: List<String>): ParsedRegion {
        val width = grid.first().length
        require(grid.all { it.length == width }) { "Region must be rectangular" }

        val robots = mutableListOf<Int>()
        val shelters = mutableListOf<Int>()
        grid.forEachIndexed { row, line ->
            line.forEachIndexed { column, tile ->
                when (tile) {
                    '@' -> robots.add(row * width + column)
                    'S' -> shelters.add(row * width + column)
                    '.', '#' -> Unit
                    else -> error("Unexpected region tile '$tile'")
                }
            }
        }
        require(robots.isNotEmpty()) { "Region contains no robots" }
        require(robots.size == shelters.size) {
            "Region has ${robots.size} robots but ${shelters.size} shelters"
        }
        return ParsedRegion(robots, shelters, width)
    }

    private fun broadcastMove(
        positions: IntArray,
        direction: BroadcastDirection,
        grid: List<String>,
        width: Int,
    ): IntArray {
        val height = grid.size
        val nextPositions = positions.copyOf()
        val moving = BooleanArray(positions.size)
        val occupantAt = IntArray(height * width) { -1 }
        positions.forEachIndexed { index, cell -> occupantAt[cell] = index }

        positions.forEachIndexed { index, cell ->
            val row = cell / width
            val column = cell % width
            val nextRow = row + direction.rowDelta
            val nextColumn = column + direction.columnDelta
            if (nextRow in 0 until height && nextColumn in 0 until width &&
                grid[nextRow][nextColumn] != '#'
            ) {
                nextPositions[index] = nextRow * width + nextColumn
                moving[index] = true
            }
        }

        var changed: Boolean
        do {
            changed = false
            positions.indices.forEach { index ->
                if (moving[index]) {
                    val occupant = occupantAt[nextPositions[index]]
                    if (occupant >= 0 && !moving[occupant]) {
                        moving[index] = false
                        nextPositions[index] = positions[index]
                        changed = true
                    }
                }
            }
        } while (changed)

        return positions.indices
            .map { nextPositions[it] }
            .sorted()
            .toIntArray()
    }

    private fun adjacentCells(row: Int, column: Int, width: Int, height: Int): IntArray = intArrayOf(
        if (row > 0) (row - 1) * width + column else -1,
        if (column + 1 < width) row * width + column + 1 else -1,
        if (row + 1 < height) (row + 1) * width + column else -1,
        if (column > 0) row * width + column - 1 else -1,
    )

    private fun shortestPaths(grid: List<String>, width: Int, start: Int): IntArray {
        val height = grid.size
        val distances = IntArray(height * width) { -1 }
        val queue = ArrayDeque<Int>()
        distances[start] = 0
        queue.addLast(start)

        while (queue.isNotEmpty()) {
            val cell = queue.removeFirst()
            val row = cell / width
            val column = cell % width
            val nextCells = intArrayOf(
                if (row > 0) cell - width else -1,
                if (column + 1 < width) cell + 1 else -1,
                if (row + 1 < height) cell + width else -1,
                if (column > 0) cell - 1 else -1,
            )
            for (next in nextCells) {
                if (next >= 0 && distances[next] < 0 && grid[next / width][next % width] != '#') {
                    distances[next] = distances[cell] + 1
                    queue.addLast(next)
                }
            }
        }
        return distances
    }

    private fun minimumAssignmentCost(costs: Array<IntArray>): Long {
        val size = costs.size
        val rowPotential = LongArray(size + 1)
        val columnPotential = LongArray(size + 1)
        val matchedRow = IntArray(size + 1)
        val previousColumn = IntArray(size + 1)

        for (row in 1..size) {
            matchedRow[0] = row
            var currentColumn = 0
            val minimumReducedCost = LongArray(size + 1) { INFINITE_COST }
            val used = BooleanArray(size + 1)
            do {
                used[currentColumn] = true
                val currentRow = matchedRow[currentColumn]
                var delta = INFINITE_COST
                var nextColumn = 0
                for (column in 1..size) {
                    if (!used[column]) {
                        val reducedCost = costs[currentRow - 1][column - 1].toLong() -
                            rowPotential[currentRow] - columnPotential[column]
                        if (reducedCost < minimumReducedCost[column]) {
                            minimumReducedCost[column] = reducedCost
                            previousColumn[column] = currentColumn
                        }
                        if (minimumReducedCost[column] < delta) {
                            delta = minimumReducedCost[column]
                            nextColumn = column
                        }
                    }
                }
                check(delta < INFINITE_COST) { "No valid robot-to-shelter assignment exists" }
                for (column in 0..size) {
                    if (used[column]) {
                        rowPotential[matchedRow[column]] += delta
                        columnPotential[column] -= delta
                    } else {
                        minimumReducedCost[column] -= delta
                    }
                }
                currentColumn = nextColumn
            } while (matchedRow[currentColumn] != 0)

            do {
                val previous = previousColumn[currentColumn]
                matchedRow[currentColumn] = matchedRow[previous]
                currentColumn = previous
            } while (currentColumn != 0)
        }

        var total = 0L
        for (column in 1..size) {
            val cost = costs[matchedRow[column] - 1][column - 1]
            check(cost < UNREACHABLE) { "No valid robot-to-shelter assignment exists" }
            total += cost
        }
        return total
    }

    private data class ParsedRegion(val robots: List<Int>, val shelters: List<Int>, val width: Int)
    private data class SearchNode(val configuration: Configuration, val distance: Int, val estimate: Int)

    private class Configuration(val positions: IntArray) {
        private val hash = positions.contentHashCode()

        override fun equals(other: Any?) =
            other is Configuration && positions.contentEquals(other.positions)

        override fun hashCode() = hash
    }

    private enum class BroadcastDirection(val rowDelta: Int, val columnDelta: Int) {
        UP(-1, 0),
        RIGHT(0, 1),
        DOWN(1, 0),
        LEFT(0, -1),
    }

    companion object : Day.Main("Day10.txt") {
        private const val UNREACHABLE = Int.MAX_VALUE
        private const val INFINITE_COST = Long.MAX_VALUE / 4

        private val BROADCAST_DIRECTIONS = BroadcastDirection.entries

        @JvmStatic
        fun main(args: Array<String>) = main()
    }
}