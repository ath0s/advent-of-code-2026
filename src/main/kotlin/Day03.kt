class Day03 : Day {
    override fun partOne(filename: String, verbose: Boolean): Long {
        val map = filename.asPath().parseMatrix()
        var count = 0L
        map.forEachIndexed { coordinate, ch ->
            if (ch == '#') {
                count += map.countSquares(coordinate)
            }
        }
        return count
    }

    override fun partTwo(filename: String, verbose: Boolean): Any {
        val map = filename.asPath().parseMatrix()
        val points = map.filterIndexed { _, ch -> ch == '#' }
        val squares = mutableSetOf<Set<Coordinate>>()

        for (i in points.indices) {
            for (j in i + 1 until points.size) {
                val first = points[i]
                val second = points[j]
                (val x, val y) = second - first
                val perpendiculars = listOf(
                    Coordinate(-y, x),
                    Coordinate(y, -x)
                )

                perpendiculars.forEach { perpendicular ->
                    val corners = listOf(
                        first,
                        second,
                        second + perpendicular,
                        first + perpendicular
                    )
                    if (corners.all { it in map && map[it] == '#' }) {
                        squares.add(corners.toSet())
                    }
                }
            }
        }

        return squares.size.toLong()
    }

    private fun Array<Array<Char>>.countSquares(start: Coordinate): Long {
        var y = start.y + 1
        var x = start.x + 1
        var count = 0L
        while (y < size && x < this[y].size) {
            if (this[y][start.x] == '#' && this[start.y][x] == '#' && this[y][x] == '#') {
                count++
            }
            y++
            x++
        }
        return count
    }

    companion object : Day.Main("Day03.txt") {
        @JvmStatic
        fun main(args: Array<String>) = main()
    }
}