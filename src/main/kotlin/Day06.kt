import kotlin.io.path.readLines

class Day06 : Day {
    override fun partOne(filename: String, verbose: Boolean): Long {
        val graph = parseManual(filename.asPath().readLines())
        return findMiddleLight(graph)
    }

    override fun partTwo(filename: String, verbose: Boolean): LongCoordinate {
        // Actual puzzle anchors.
        val anchors = mapOf(
            1L to LongCoordinate(47, 30),
            2L to LongCoordinate(29, 59),
            3L to LongCoordinate(56, 35),
        )
        return partTwo(filename, anchors)
    }

    internal fun partTwo(filename: String, anchors: Map<Long, LongCoordinate>): LongCoordinate {
        val graph = parseManual(filename.asPath().readLines())
        return locateLight(graph, anchors, 2026)
    }

    /** Adjacency map of the undirected light-connection graph. */
    private typealias Graph = Map<Long, Set<Long>>

    /** Parse the manual: lines like "5-7,6,2" into an undirected graph. */
    private fun parseManual(lines: List<String>): Graph {
        val adj = HashMap<Long, MutableSet<Long>>()
        fun connect(a: Long, b: Long) {
            adj.getOrPut(a) { HashSet() }.add(b)
            adj.getOrPut(b) { HashSet() }.add(a)
        }
        for (line in lines) {
            if (line.isBlank()) continue
            val [id, rest] = line.split('-', limit = 2)
            val a = id.trim().toLong()
            for (tok in rest.split(',')) connect(a, tok.trim().toLong())
        }
        return adj
    }

    /** BFS shortest-path distances from [src] to every node. */
    private  fun bfs(graph: Graph, src: Long): Map<Long, Long> {
        val dist = hashMapOf(src to 0L)
        val queue = ArrayDeque(listOf(src))
        while (queue.isNotEmpty()) {
            val v = queue.removeFirst()
            for (w in graph.getValue(v)) if (w !in dist) {
                dist[w] = dist.getValue(v) + 1
                queue.addLast(w)
            }
        }
        return dist
    }

    /** Corners are exactly the lights with two wires. */
    private fun findCorners(graph: Graph): List<Long> {
        val corners = graph.filterValues { it.size == 2 }.keys.toList()
        check(corners.size == 4) { "Expected 4 corner lights, found ${corners.size}" }
        return corners
    }

    /**
     * Determines the grid geometry: width, height, the four corner IDs, and
     * grid coordinates for every light. Corners are labeled so that
     * [Corners.origin] sits at (0,0), [Corners.xEnd] at (w-1,0),
     * [Corners.yEnd] at (0,h-1), [Corners.opposite] at (w-1,h-1).
     */
    private data class Corners(val origin: Long, val xEnd: Long, val yEnd: Long, val opposite: Long)

    private data class Geometry(
        val width: Long,
        val height: Long,
        val corners: Corners,
        /** Grid position of every light. */
        val positions: Map<Long, LongCoordinate>,
    )

    private fun analyzeGrid(graph: Graph): Geometry {
        val corners = findCorners(graph)
        val d0 = bfs(graph, corners[0])
        val others = corners.drop(1)
        // Farthest corner from c0 is the diagonal opposite.
        val opp = others.maxBy { d0.getValue(it) }
        val c1 = others.first { it != opp }   // defines the +x axis
        val c2 = others.last { it != opp }    // defines the +y axis
        val d1 = bfs(graph, c1)
        val d2 = bfs(graph, c2)

        val w = d0.getValue(c1) + 1
        val h = d0.getValue(c2) + 1

        // d0(v) = x + y,  d1(v) = (w-1-x) + y,  d2(v) = x + (h-1-y)
        val positions = HashMap<Long, LongCoordinate>(graph.size)
        for (v in graph.keys) {
            val x = (d0.getValue(v) - d1.getValue(v) + (w - 1)) / 2
            val y = (d0.getValue(v) - d2.getValue(v) + (h - 1)) / 2
            positions[v] = LongCoordinate(x, y)
        }
        check(positions.getValue(opp) == LongCoordinate(w - 1, h - 1)) { "Grid coordinates inconsistent" }

        return Geometry(w, h, Corners(corners[0], c1, c2, opp), positions)
    }

    /** Part 1: the light closest to being equidistant from all four corners. */
    private fun findMiddleLight(graph: Graph): Long {
        val geometry = analyzeGrid(graph)
        (val origin, val xEnd, val yEnd, val opposite) = geometry.corners
        val dA = bfs(graph, origin)
        val dB = bfs(graph, xEnd)
        val dC = bfs(graph, yEnd)
        val dD = bfs(graph, opposite)
        return graph.keys.minBy { v ->
            maxOf(dA.getValue(v), dB.getValue(v), dC.getValue(v), dD.getValue(v))
        }
    }

    /** A rigid flip/rotation: real = M * grid + t, M columns are unit axes. */
    private data class Transform(
        val ax: Long, val bx: Long,   // out.x = ax*gx + bx*gy + t.x
        val ay: Long, val by: Long,   // out.y = ay*gx + by*gy + t.y
        val t: LongCoordinate,
    ) {
        operator fun invoke(g: LongCoordinate) = LongCoordinate(ax * g.x + bx * g.y + t.x, ay * g.x + by * g.y + t.y)
    }

    /**
     * Solves the flip/rotation mapping grid space to real space from three
     * anchor correspondences (light id -> real coordinates).
     */
    private fun solveTransform(
        gridPositions: Map<Long, LongCoordinate>,
        anchors: Map<Long, LongCoordinate>,
    ): Transform {
        val [i1, i2, i3] = anchors.keys.toList().sorted()
        val g1 = gridPositions.getValue(i1)
        (val x, val y) = gridPositions.getValue(i2) - g1
        (val x1 = x, val y1 = y) = gridPositions.getValue(i3) - g1
        val p1 = anchors.getValue(i1)
        (val x2 = x, val y2 = y) = anchors.getValue(i2) - p1
        (val x3 = x, val y3 = y) = anchors.getValue(i3) - p1

        val det = x * y1 - y * x1
        check(det != 0L) { "Anchor lights are collinear" }

        // Per-row Cramer solution of  [gu  gv] * coeffs = [pu  pv]
        val ax = (x2 * y1 - y * x3) / det
        val bx = (x * x3 - x1 * x2) / det
        val ay = (y2 * y1 - y * y3) / det
        val by = (x * y3 - x1 * y2) / det
        // A flip/rotation must have exactly ±1 entries with orthogonal columns.
        check(ax * det == x2 * y1 - y * x3 &&
                bx * det == x * x3 - x1 * x2 &&
                ay * det == y2 * y1 - y * y3 &&
                by * det == x * y3 - x1 * y2
        ) {
            "Transform is not a rigid 90-degree flip/rotation"
        }
        val t = LongCoordinate(p1.x - ax * g1.x - bx * g1.y, p1.y - ay * g1.x - by * g1.y)

        val transform = Transform(ax, bx, ay, by, t)
        // Round-trip: every anchor must map back exactly.
        for ([id, p] in anchors) check(transform(gridPositions.getValue(id)) == p)
        return transform
    }

    /** Part 2: coordinates of [lightId] once the grid is correctly oriented. */
    private fun locateLight(
        graph: Graph,
        anchors: Map<Long, LongCoordinate>,
        @Suppress("SameParameterValue") lightId: Long,
    ): LongCoordinate {
        val geometry = analyzeGrid(graph)
        val transform = solveTransform(geometry.positions, anchors)
        return transform(geometry.positions.getValue(lightId))
    }

    companion object : Day.Main("Day06.txt") {
        @JvmStatic
        fun main(args: Array<String>) = main()
    }
}