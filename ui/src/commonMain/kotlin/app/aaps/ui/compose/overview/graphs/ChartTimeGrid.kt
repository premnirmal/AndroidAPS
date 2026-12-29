package app.aaps.ui.compose.overview.graphs

private val timeGridIntervalsMillis = longArrayOf(
    5 * 60_000L,
    15 * 60_000L,
    30 * 60_000L,
    3_600_000L,
    2 * 3_600_000L,
    4 * 3_600_000L,
    8 * 3_600_000L,
    12 * 3_600_000L,
    24 * 3_600_000L
)

/** The times of the vertical grid lines, shared by the Trio glucose chart and heart rate band so they always line up. */
fun chartTimeTicks(startMillis: Long, endMillis: Long, widthPx: Float): List<Long> {
    val minimumInterval = ((endMillis - startMillis) * (120f / widthPx.coerceAtLeast(1f))).toLong()
    val interval = timeGridIntervalsMillis.firstOrNull { it >= minimumInterval } ?: timeGridIntervalsMillis.last()
    val first = startMillis - startMillis.mod(interval)
    return buildList {
        var tick = if (first < startMillis) first + interval else first
        while (tick <= endMillis) {
            add(tick)
            tick += interval
        }
    }
}
