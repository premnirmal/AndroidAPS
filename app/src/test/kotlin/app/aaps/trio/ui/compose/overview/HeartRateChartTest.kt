package app.aaps.trio.ui.compose.overview

import app.aaps.core.interfaces.overview.graph.GraphDataPoint
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class HeartRateChartTest {

    private val minute = 60_000L

    private fun point(minutes: Long, bpm: Double) = GraphDataPoint(minutes * minute, bpm)

    // Built like the overview cache does it: one point per reading, the last point closes the segment.
    private val segments = listOf(
        listOf(point(0, 60.0), point(1, 90.0), point(2, 60.0), point(5, 70.0), point(6, 72.0), point(7, 72.0)),
        listOf(point(30, 100.0), point(31, 100.0))
    )

    @Test
    fun `readings are grouped into five minute blocks with average, lowest and highest`() {
        val blocks = heartRateBlocks(segments)

        assertThat(blocks).hasSize(2)
        assertThat(blocks[0]).containsExactly(
            HeartRateBlock(startMillis = 0L, endMillis = 5 * minute, average = 70.0, min = 60.0, max = 90.0),
            HeartRateBlock(startMillis = 5 * minute, endMillis = 7 * minute, average = 71.0, min = 70.0, max = 72.0)
        ).inOrder()
        assertThat(blocks[1]).containsExactly(
            HeartRateBlock(startMillis = 30 * minute, endMillis = 31 * minute, average = 100.0, min = 100.0, max = 100.0)
        )
    }

    @Test
    fun `the closing point of a segment is not counted as a reading`() {
        // Without this the last reading would count twice in the average
        val blocks = heartRateBlocks(listOf(listOf(point(0, 60.0), point(1, 80.0), point(2, 80.0))))

        assertThat(blocks.single().single().average).isEqualTo(70.0)
    }

    @Test
    fun `a block is cut at the start of its segment`() {
        val blocks = heartRateBlocks(listOf(listOf(point(3, 60.0), point(4, 60.0))))

        assertThat(blocks.single().single().startMillis).isEqualTo(3 * minute)
        assertThat(blocks.single().single().endMillis).isEqualTo(4 * minute)
    }

    @Test
    fun `a time inside a block gets that block`() {
        val blocks = heartRateBlocks(segments)

        assertThat(heartRateBlockAt(blocks, 0L)?.average).isEqualTo(70.0)
        assertThat(heartRateBlockAt(blocks, 4 * minute)?.average).isEqualTo(70.0)
        assertThat(heartRateBlockAt(blocks, 5 * minute)?.average).isEqualTo(71.0)
        assertThat(heartRateBlockAt(blocks, 7 * minute)?.average).isEqualTo(71.0)
        assertThat(heartRateBlockAt(blocks, 30 * minute)?.average).isEqualTo(100.0)
    }

    @Test
    fun `a time in a gap between segments has no heart rate`() {
        assertThat(heartRateBlockAt(heartRateBlocks(segments), 20 * minute, toleranceMillis = 2 * minute)).isNull()
    }

    @Test
    fun `a time just outside a block uses that block`() {
        val blocks = heartRateBlocks(segments)

        assertThat(heartRateBlockAt(blocks, 8 * minute, toleranceMillis = 2 * minute)?.average).isEqualTo(71.0)
        assertThat(heartRateBlockAt(blocks, 29 * minute, toleranceMillis = 2 * minute)?.average).isEqualTo(100.0)
        assertThat(heartRateBlockAt(blocks, -1 * minute, toleranceMillis = 2 * minute)?.average).isEqualTo(70.0)
    }

    @Test
    fun `no readings means no heart rate`() {
        assertThat(heartRateBlocks(emptyList())).isEmpty()
        assertThat(heartRateBlocks(listOf(emptyList()))).isEmpty()
        assertThat(heartRateBlockAt(emptyList(), 0L)).isNull()
    }

    @Test
    fun `grid step keeps a few round values in the band`() {
        assertThat(heartRateGridStep(10.0)).isEqualTo(5.0)
        assertThat(heartRateGridStep(40.0)).isEqualTo(10.0)
        assertThat(heartRateGridStep(80.0)).isEqualTo(20.0)
        assertThat(heartRateGridStep(150.0)).isEqualTo(50.0)
    }
}
