import java.util.ArrayDeque
import java.util.PriorityQueue
import kotlin.io.path.readLines

class Day12 : Day {
    override fun partOne(filename: String, verbose: Boolean): Any {
        val rooms = parseRooms(filename)
        val roomSize = rooms.values.first().recursive.size
        var transfers = rooms.mapValues { [_, room] -> RoomTransfer.fromMap(room.map) }

        // The first pass deploys T's initial recursive map; the remaining passes perform the eight expansions.
        repeat(RECURSIVE_EXPANSIONS + 1) {
            transfers = rooms.mapValues { [_, room] -> compose(room.recursive, transfers, roomSize) }
        }

        val answer = transfers.getValue('T').distances[WEST][EAST]
        check(answer != UNREACHABLE) { "No path from the workshop's left edge to its right edge" }
        if (verbose) println("Shortest path: $answer")
        return answer
    }

    override fun partTwo(filename: String, verbose: Boolean): Any {
        TODO("Not yet implemented")
    }

    private fun parseRooms(filename: String): Map<Char, RoomDefinition> {
        val rooms = mutableMapOf<Char, RoomDefinition>()
        var name: Char? = null
        var recursive = mutableListOf<String>()
        var map = mutableListOf<String>()

        fun saveRoom() {
            name?.let {
                require(recursive.isNotEmpty() && map.isNotEmpty()) { "Room '$it' is incomplete" }
                rooms[it] = RoomDefinition(recursive.toList(), map.toList())
            }
        }

        for (line in filename.asPath().readLines()) {
            if (line.isBlank()) continue
            if (line.startsWith("Room \"")) {
                saveRoom()
                name = line.substringAfter("Room \"").substringBefore('"').single()
                recursive = mutableListOf()
                map = mutableListOf()
            } else if (line.all { it == '#' || it == '.' }) {
                map += line
            } else {
                recursive += line
            }
        }
        saveRoom()

        require('T' in rooms) { "The schematic does not define room 'T'" }
        val size = rooms.getValue('T').recursive.size
        for ([roomName, room] in rooms) {
            require(room.recursive.size == size && room.recursive.all { it.length == size }) {
                "Room '$roomName' recursive map must be a $size x $size square"
            }
            require(room.map.size == size && room.map.all { it.length == size }) {
                "Room '$roomName' mundane map must be a $size x $size square"
            }
            require(room.recursive.all { row -> row.all(rooms::containsKey) }) {
                "Room '$roomName' references an undefined room type"
            }
        }
        return rooms
    }

    private fun compose(
        recursiveMap: List<String>,
        childTransfers: Map<Char, RoomTransfer>,
        roomSize: Int,
    ): RoomTransfer {
        val nodeCount = roomSize * roomSize * SIDE_COUNT
        val graph = Array(nodeCount) { mutableListOf<Edge>() }
        fun node(row: Int, column: Int, side: Int) = (row * roomSize + column) * SIDE_COUNT + side

        for (row in 0 until roomSize) {
            for (column in 0 until roomSize) {
                val transfer = childTransfers.getValue(recursiveMap[row][column]).distances
                for (entrance in 0 until SIDE_COUNT) {
                    for (exit in 0 until SIDE_COUNT) {
                        if (entrance != exit && transfer[entrance][exit] != UNREACHABLE) {
                            graph[node(row, column, entrance)] += Edge(node(row, column, exit), transfer[entrance][exit])
                        }
                    }
                }

                if (column + 1 < roomSize) {
                    connect(graph, node(row, column, EAST), node(row, column + 1, WEST))
                }
                if (row + 1 < roomSize) {
                    connect(graph, node(row, column, SOUTH), node(row + 1, column, NORTH))
                }
            }
        }

        val result = Array(SIDE_COUNT) { LongArray(SIDE_COUNT) { UNREACHABLE } }
        for (entrance in 0 until SIDE_COUNT) {
            val distances = LongArray(nodeCount) { UNREACHABLE }
            val queue = PriorityQueue<QueueEntry>(compareBy(QueueEntry::distance))
            for (row in 0 until roomSize) {
                for (column in 0 until roomSize) {
                    val sideNode = when (entrance) {
                        NORTH -> row == 0
                        EAST -> column == roomSize - 1
                        SOUTH -> row == roomSize - 1
                        else -> column == 0
                    }
                    if (sideNode) {
                        val start = node(row, column, entrance)
                        distances[start] = 0
                        queue += QueueEntry(start, 0)
                    }
                }
            }

            while (queue.isNotEmpty()) {
                (val current = node, val distance) = queue.remove()
                if (distance != distances[current]) continue
                for ((val next = destination, val cost) in graph[current]) {
                    val nextDistance = distance + cost
                    if (nextDistance < distances[next]) {
                        distances[next] = nextDistance
                        queue += QueueEntry(next, nextDistance)
                    }
                }
            }

            for (exit in 0 until SIDE_COUNT) {
                for (row in 0 until roomSize) {
                    for (column in 0 until roomSize) {
                        val sideNode = when (exit) {
                            NORTH -> row == 0
                            EAST -> column == roomSize - 1
                            SOUTH -> row == roomSize - 1
                            else -> column == 0
                        }
                        if (sideNode) {
                            result[entrance][exit] = minOf(
                                result[entrance][exit],
                                distances[node(row, column, exit)],
                            )
                        }
                    }
                }
            }
        }
        return RoomTransfer(result)
    }

    private fun connect(graph: Array<MutableList<Edge>>, first: Int, second: Int) {
        graph[first] += Edge(second, 1)
        graph[second] += Edge(first, 1)
    }

    private data class RoomDefinition(val recursive: List<String>, val map: List<String>)
    private data class RoomTransfer(val distances: Array<LongArray>) {
        companion object {
            fun fromMap(map: List<String>): RoomTransfer {
                val size = map.size
                val sideCells = Array(SIDE_COUNT) { side ->
                    buildList {
                        for (row in 0 until size) {
                            for (column in 0 until size) {
                                val onSide = when (side) {
                                    NORTH -> row == 0
                                    EAST -> column == size - 1
                                    SOUTH -> row == size - 1
                                    else -> column == 0
                                }
                                if (onSide && map[row][column] == '.') add(row * size + column)
                            }
                        }
                    }
                }
                require(sideCells.all { it.isNotEmpty() }) { "A room is missing one or more wall openings" }

                val result = Array(SIDE_COUNT) { LongArray(SIDE_COUNT) { UNREACHABLE } }
                for (entrance in 0 until SIDE_COUNT) {
                    val cellDistances = IntArray(size * size) { Int.MAX_VALUE }
                    val queue = ArrayDeque<Int>()
                    for (cell in sideCells[entrance]) {
                        cellDistances[cell] = 0
                        queue.addLast(cell)
                    }

                    while (queue.isNotEmpty()) {
                        val cell = queue.removeFirst()
                        val row = cell / size
                        val column = cell % size
                        val nextDistance = cellDistances[cell] + 1
                        fun visit(next: Int) {
                            if (map[next / size][next % size] == '.' && cellDistances[next] == Int.MAX_VALUE) {
                                cellDistances[next] = nextDistance
                                queue.addLast(next)
                            }
                        }
                        if (row > 0) visit(cell - size)
                        if (row + 1 < size) visit(cell + size)
                        if (column > 0) visit(cell - 1)
                        if (column + 1 < size) visit(cell + 1)
                    }

                    for (exit in 0 until SIDE_COUNT) {
                        result[entrance][exit] = sideCells[exit]
                            .minOf { cellDistances[it].toLong() }
                            .let { if (it == Int.MAX_VALUE.toLong()) UNREACHABLE else it }
                    }
                }
                return RoomTransfer(result)
            }
        }
    }

    private data class Edge(val destination: Int, val cost: Long)
    private data class QueueEntry(val node: Int, val distance: Long)

    companion object : Day.Main("Day12.txt") {
        private const val RECURSIVE_EXPANSIONS = 8
        private const val SIDE_COUNT = 4
        private const val NORTH = 0
        private const val EAST = 1
        private const val SOUTH = 2
        private const val WEST = 3
        private const val UNREACHABLE = Long.MAX_VALUE

        @JvmStatic
        fun main(args: Array<String>) = main()
    }
}
