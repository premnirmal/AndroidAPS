package app.aaps.ui.compose.overview.graphs

import kotlin.test.Test
import kotlin.test.assertEquals

class ChartTimeGridTest {

    private val hour = 3_600_000L

    @Test
    fun ticksStayOnRoundTimesWhilePanning() {
        assertEquals(listOf(hour, 2 * hour, 3 * hour, 4 * hour, 5 * hour, 6 * hour), chartTimeTicks(30_001L, 6 * hour + 30_001L, 1080f))
        assertEquals(listOf(2 * hour, 3 * hour, 4 * hour, 5 * hour, 6 * hour, 7 * hour), chartTimeTicks(hour + 30_001L, 7 * hour + 30_001L, 1080f))
    }

    @Test
    fun ticksGetCloserWhenZoomedIn() {
        assertEquals(listOf(0L, hour / 2, hour), chartTimeTicks(0L, hour, 300f))
        assertEquals(listOf(0L, hour / 4, hour / 2), chartTimeTicks(0L, hour / 2, 300f))
    }
}
