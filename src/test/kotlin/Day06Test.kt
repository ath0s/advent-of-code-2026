import kotlin.test.assertEquals

class Day06Test : DayTest<Day06>("Day06_test.txt") {
    override val partOneExpected = 6L
    override val partTwoExpected = LongCoordinate(12,22)

    // val anchors = mapOf(1L to Pt(11, 20), 2L to Pt(10, 22), 3L to Pt(12, 20))
    override fun `Part Two`() {
        assumeNotNull(filenamePartTwo)
        val anchors = mapOf(1L to LongCoordinate(11, 20), 2L to LongCoordinate(10, 22), 3L to LongCoordinate(12, 20))

        val result = target.partTwo(filenamePartTwo, anchors)

        assertEquals(partTwoExpected, result)
    }
}