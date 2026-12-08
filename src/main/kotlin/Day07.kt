import java.math.BigInteger
import kotlin.io.path.readText
import kotlin.math.roundToLong

class Day07 : Day {

    private typealias Var = Pair<String, Int> // (name, 0 = x, 1 = y)

    override fun partOne(filename: String, verbose: Boolean): LongCoordinate {
        val positions = mutableMapOf<String, LongCoordinate>()
        // Instructions we can't evaluate yet: name -> (delta, reference) / name -> (a, b)
        val pendingOffsets = mutableListOf<Triple<String, LongCoordinate, String>>()
        val pendingMidpoints = mutableListOf<Triple<String, String, String>>()
        val atRegex = Regex("""(\w+) is at ([+-]?\d+),([+-]?\d+)""")
        val offsetRegex = Regex("""(\w+) is ([+-]?\d+),([+-]?\d+) from (\w+)""")
        val betweenRegex = Regex("""(\w+) is between (\w+) and (\w+)""")
        for (line in filename.asPath().readText().lines()) {
            atRegex.matchEntire(line.trim())?.destructured?.let { (name, x, y) ->
                positions[name] = LongCoordinate(x.toLong(), y.toLong())
                return@let
            } ?: offsetRegex.matchEntire(line.trim())?.destructured?.let { (name, dx, dy, ref) ->
                pendingOffsets += Triple(name, LongCoordinate(dx.toLong(), dy.toLong()), ref)
                return@let
            } ?: betweenRegex.matchEntire(line.trim())?.destructured?.let { (name, a, b) ->
                pendingMidpoints += Triple(name, a, b)
            }
            // Anything else is an unrelated instruction, ignored.
        }
        // Resolve instructions whose dependencies are known, repeatedly, until target is placed.
        while ("SHOVEL" !in positions) {
            var progress = false

            pendingOffsets.removeAll { [name, delta, ref] ->
                val refPos = positions[ref] ?: return@removeAll false
                positions[name] = refPos + delta
                progress = true
                true
            }

            pendingMidpoints.removeAll { [name, a, b] ->
                val pa = positions[a] ?: return@removeAll false
                val pb = positions[b] ?: return@removeAll false
                positions[name] = LongCoordinate((pa.x + pb.x) / 2, (pa.y + pb.y) / 2)
                progress = true
                true
            }

            if (!progress) throw IllegalStateException("${"SHOVEL"} is unreachable from the given instructions")
        }
        return positions.getValue("SHOVEL")
    }

    /**
     * Part two: unlike SHOVEL, the location X cannot be resolved by forward
     * chaining - its instruction chain dead-ends at names (H, PVPN, HN, ...)
     * that are never defined. Instead, *all* instructions must be treated
     * simultaneously as exact linear constraints and solved with Gaussian
     * elimination. No instruction type mixes x- and y-coordinates, so the
     * system splits into two independent equation networks; eliminating the
     * connected component containing each X coordinate pins it uniquely:
     *
     *   X.x = 1222647/64 ~= 19103.859375
     *   X.y = 1254099/64 ~= 19595.296875
     *
     * The components eliminate to full consistency (no contradictory rows),
     * and in each RREF there is a row of the form 1*X = v, proving X is
     * uniquely determined even though most other names stay underdetermined.
     */
    override fun partTwo(filename: String, verbose: Boolean): LongCoordinate {
        val eqs = parseEquations(filename)
        val xv = solveComponentFor(eqs, "X" to 0)
        val yv = solveComponentFor(eqs, "X" to 1)
        if (verbose) {
            println("X exact: $xv, $yv (${xv.n.toDouble() / xv.d.toDouble()}, ${yv.n.toDouble() / yv.d.toDouble()})")
        }
        // Exact values have denominator 64 here; round to nearest integer for the answer.
        return LongCoordinate(round(xv), round(yv))
    }

    private fun round(r: Rat): Long = (r.n.toDouble() / r.d.toDouble()).roundToLong()

    // ---------- part two: exact Gaussian elimination ----------

    /** Exact rational number with reduced arbitrary-precision numerator/denominator. */
    private class Rat(num: BigInteger, den: BigInteger) {
        val n: BigInteger
        val d: BigInteger

        init {
            require(den.signum() != 0)
            var a = num
            var b = den
            if (b.signum() < 0) { a = -a; b = -b }
            val g = a.gcd(b)
            n = if (a.signum() == 0) BigInteger.ZERO else a / g
            d = if (a.signum() == 0) BigInteger.ONE else b / g
        }

        constructor(v: Long) : this(BigInteger.valueOf(v), BigInteger.ONE)

        val isZero: Boolean get() = n.signum() == 0

        operator fun times(o: Rat): Rat = Rat(n * o.n, d * o.d)
        operator fun minus(o: Rat): Rat = Rat(n * o.d - o.n * d, d * o.d)
        operator fun div(o: Rat): Rat = Rat(n * o.d, d * o.n)

        override fun equals(other: Any?): Boolean =
            other is Rat && other.n == n && other.d == d

        override fun hashCode(): Int = n.hashCode() * 31 + d.hashCode()
        override fun toString(): String = if (d == BigInteger.ONE) "$n" else "$n/$d"

        companion object {
            val ZERO = Rat(0L)
            val ONE = Rat(1L)
        }
    }

    /** One linear equation: sum(coeffs[v] * v) = rhs, with exact Rat coefficients. */
    private fun parseEquations(filename: String): List<Pair<Map<Var, Rat>, Rat>> {
        val eqs = mutableListOf<Pair<Map<Var, Rat>, Rat>>()

        val atRegex = Regex("""(\w+) is at ([+-]?\d+),([+-]?\d+)""")
        val offsetRegex = Regex("""(\w+) is ([+-]?\d+),([+-]?\d+) from (\w+)""")
        val betweenRegex = Regex("""(\w+) is between (\w+) and (\w+)""")

        for (line in filename.asPath().readText().lines()) {
            atRegex.matchEntire(line.trim())?.destructured?.let { [name, x, y] ->
                eqs += mutableMapOf((name to 0) to Rat.ONE) to Rat(x.toLong())
                eqs += mutableMapOf((name to 1) to Rat.ONE) to Rat(y.toLong())
                return@let
            } ?: offsetRegex.matchEntire(line.trim())?.destructured?.let { [name, dx, dy, ref] ->
                eqs += mutableMapOf((name to 0) to Rat.ONE, (ref to 0) to Rat(-1L)) to Rat(dx.toLong())
                eqs += mutableMapOf((name to 1) to Rat.ONE, (ref to 1) to Rat(-1L)) to Rat(dy.toLong())
                return@let
            } ?: betweenRegex.matchEntire(line.trim())?.destructured?.let { [name, a, b] ->
                for (c in 0..1) {
                    eqs += mutableMapOf(
                        (name to c) to Rat(2L),
                        (a to c) to Rat(-1L),
                        (b to c) to Rat(-1L),
                    ) to Rat.ZERO
                }
            }
        }
        return eqs
    }

    /**
     * Collects the connected component of equations reachable from [seed],
     * brings it to reduced row echelon form with exact arithmetic, and returns
     * the unique value of [seed] if a pivot row isolates it.
     */
    private fun solveComponentFor(
        eqs: List<Pair<Map<Var, Rat>, Rat>>,
        seed: Var,
    ): Rat {
        // Bipartite BFS: seed variable -> incident equations -> their variables -> ...
        val touching = mutableMapOf<Var, MutableList<Int>>()
        eqs.forEachIndexed { i, [coeffs, _] ->
            coeffs.keys.forEach { v -> touching.getOrPut(v) { mutableListOf() }.add(i) }
        }

        val compVars = hashSetOf(seed)
        val compEqs = hashSetOf<Int>()
        val stack = ArrayDeque<Var>().apply { addLast(seed) }
        while (stack.isNotEmpty()) {
            val v = stack.removeLast()
            for (i in touching[v].orEmpty()) {
                if (compEqs.add(i)) {
                    eqs[i].first.keys.forEach { u ->
                        if (compVars.add(u)) stack.addLast(u)
                    }
                }
            }
        }

        // Sparse matrix: each row is (col index -> coefficient) plus a rhs.
        val col = compVars.sortedWith(compareBy({ it.first }, { it.second })).withIndex().associate { [i, v] -> v to i }
        val nCols = col.size
        val rows = compEqs.map { i ->
            val [coeffs, rhs] = eqs[i]
            HashMap<Int, Rat>(coeffs.size + 1).apply {
                coeffs.forEach { [v, c] -> put(col.getValue(v), c) }
            } to rhs
        }.toMutableList()

        // Gauss-Jordan elimination with fixed column order.
        var r = 0
        val pivotRows = mutableListOf<Int>()
        for (c in 0 until nCols) {
            val p = (r until rows.size).firstOrNull { rows[it].first[c]?.isZero == false } ?: continue
            val tmp = rows[r]; rows[r] = rows[p]; rows[p] = tmp

            val [prow, prhs] = rows[r]
            val pv = prow.getValue(c)
            val norm = HashMap<Int, Rat>(prow.size)
            prow.forEach { [k, v] -> norm[k] = v / pv }
            val normRhs = prhs / pv
            rows[r] = norm to normRhs

            for (i in rows.indices) {
                if (i == r) continue
                val [ri, riRhs] = rows[i]
                val f = ri[c] ?: continue
                if (f.isZero) continue
                val updated = HashMap(ri)
                norm.forEach { [k, v] ->
                    val nv = (updated[k] ?: Rat.ZERO) - f * v
                    if (nv.isZero) updated.remove(k) else updated[k] = nv
                }
                rows[i] = updated to (riRhs - f * normRhs)
            }
            pivotRows += r
            r++
        }

        // A uniquely determined variable has a RREF row containing only its own column.
        val tc = col.getValue(seed)
        for (i in pivotRows) {
            val [coeffs, rhs] = rows[i]
            if (coeffs.size == 1 && coeffs.containsKey(tc)) return rhs
        }
        throw IllegalStateException("$seed is not uniquely determined by the instructions")
    }

    companion object : Day.Main("Day07.txt") {
        @JvmStatic
        fun main(args: Array<String>) = main()
    }
}
