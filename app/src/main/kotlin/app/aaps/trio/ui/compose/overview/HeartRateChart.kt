package app.aaps.trio.ui.compose.overview

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.aaps.core.interfaces.overview.graph.GraphDataPoint
import app.aaps.core.interfaces.utils.DateUtil
import app.aaps.core.ui.compose.AapsSpacing
import app.aaps.ui.R
import app.aaps.ui.compose.overview.graphs.chartTimeTicks
import app.aaps.ui.compose.overview.graphs.niceScale
import java.text.NumberFormat
import kotlin.math.ceil
import kotlin.math.roundToInt
import app.aaps.core.ui.R as CoreUiR

// Space above the plot, so the top grid label is not cut off.
private val HEART_RATE_TOP_PADDING = 6.dp

/** Length of one block of heart rate readings. Five minutes, the same as a glucose reading. */
internal const val HEART_RATE_BLOCK_MILLIS = 5 * 60_000L

/**
 * The heart rate in one block of time: the average of the readings and the lowest and highest one.
 *
 * The watch sends a reading about every minute, and single readings jump up and down a lot. Drawn
 * one by one they make thin spikes that hide the trend. Health Connect shows heart rate the same
 * way: an average line, with the lowest and highest readings as a faint bar behind it.
 */
internal data class HeartRateBlock(
    val startMillis: Long,
    val endMillis: Long,
    val average: Double,
    val min: Double,
    val max: Double
)

/**
 * Groups each segment into blocks of [blockMillis], aligned to the clock (08:00, 08:05, ...).
 * A block is cut at the start and end of its segment, so it does not reach into a gap.
 *
 * The last point of a segment only marks where the segment ends (see the overview cache), so it
 * is not counted as a reading. The result keeps one list per segment, so the line still has a
 * break where the watch sent nothing.
 */
internal fun heartRateBlocks(
    segments: List<List<GraphDataPoint>>,
    blockMillis: Long = HEART_RATE_BLOCK_MILLIS
): List<List<HeartRateBlock>> = segments.filter { it.isNotEmpty() }.map { segment ->
    val segmentStart = segment.first().timestamp
    val segmentEnd = segment.last().timestamp
    val readings = if (segment.size > 1) segment.dropLast(1) else segment
    readings
        .groupBy { it.timestamp.floorDiv(blockMillis) }
        .map { (block, points) ->
            val values = points.map { it.value }
            val start = maxOf(block * blockMillis, segmentStart)
            HeartRateBlock(
                startMillis = start,
                endMillis = minOf((block + 1) * blockMillis, segmentEnd).coerceAtLeast(start),
                average = values.average(),
                min = values.min(),
                max = values.max()
            )
        }
        .sortedBy { it.startMillis }
}

/**
 * The heart rate block at [timestamp], or null when there is none then. A time just outside a
 * block still counts when it is within [toleranceMillis] of it, because glucose readings and
 * heart rate readings are not taken at the same moment.
 */
internal fun heartRateBlockAt(
    blocks: List<List<HeartRateBlock>>,
    timestamp: Long,
    toleranceMillis: Long = INSPECT_STATUS_WINDOW_MILLIS
): HeartRateBlock? {
    val all = blocks.flatten()
    all.firstOrNull { timestamp >= it.startMillis && timestamp < it.endMillis }?.let { return it }
    fun distance(block: HeartRateBlock): Long =
        if (timestamp < block.startMillis) block.startMillis - timestamp else timestamp - block.endMillis
    return all.filter { distance(it) <= toleranceMillis }.minByOrNull { distance(it) }
}

/**
 * Text for the selection pill: the block average, and the lowest and highest reading when they
 * differ. Example: "64 (58–86)".
 */
@Composable
internal fun heartRateBlockText(block: HeartRateBlock): String {
    val numberFormat = remember { NumberFormat.getIntegerInstance() }
    val average = numberFormat.format(block.average.roundToInt())
    val min = block.min.roundToInt()
    val max = block.max.roundToInt()
    return if (min == max) average
    else stringResource(R.string.trio_heart_rate_with_range, average, numberFormat.format(min), numberFormat.format(max))
}

/** Step between horizontal grid lines, so the band shows a few round heart rate values. */
internal fun heartRateGridStep(span: Double): Double = when {
    span <= 20.0  -> 5.0
    span <= 50.0  -> 10.0
    span <= 100.0 -> 20.0
    else          -> 50.0
}

/**
 * Heart rate band under the Trio glucose chart. It is drawn on a Canvas from the same viewport
 * as the glucose chart ([viewportStartMillis] to [viewportEndMillis]), so it pans and zooms in
 * the same frame. Grid, labels, current time line and clock change lines match the glucose chart.
 *
 * Each [HeartRateBlock] is drawn as a faint bar from the lowest to the highest reading, with a
 * line at the average on top.
 *
 * @param blocks heart rate blocks from [heartRateBlocks], one list per segment
 * @param selectedMillis time of the reading or dose selected on the glucose chart, drawn as a line here too
 */
@Composable
internal fun HeartRateChart(
    blocks: List<List<HeartRateBlock>>,
    viewportStartMillis: Long,
    viewportEndMillis: Long,
    nowTimestamp: Long,
    clockChanges: List<Long>,
    selectedMillis: Long?,
    selectedColor: Color,
    heartRateColor: Color,
    height: Dp,
    dateUtil: DateUtil,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outline
    val noDataText = stringResource(CoreUiR.string.no_data)
    val numberFormat = remember { NumberFormat.getIntegerInstance() }

    Canvas(modifier = modifier.fillMaxWidth().height(height)) {
        val durationMillis = (viewportEndMillis - viewportStartMillis).coerceAtLeast(1L)
        fun xFor(millis: Long): Float = ((millis - viewportStartMillis).toFloat() / durationMillis) * size.width

        val axisLabelHeight = textMeasurer.measure("00", style = TextStyle(fontSize = 10.sp)).size.height.toFloat()
        val plotBottom = size.height - (BOTTOM_LABEL_GAP.toPx() + axisLabelHeight + BOTTOM_SAFETY_MARGIN.toPx())
        val plotTop = HEART_RATE_TOP_PADDING.toPx()
        val plotHeight = (plotBottom - plotTop).coerceAtLeast(1f)

        // Time grid lines and labels, as on the glucose chart
        for (tick in chartTimeTicks(viewportStartMillis, viewportEndMillis, size.width)) {
            val x = xFor(tick)
            if (tick !in clockChanges) {
                drawLine(
                    color = gridColor.copy(alpha = 0.2f),
                    start = Offset(x, 0f),
                    end = Offset(x, plotBottom),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            val label = textMeasurer.measure(dateUtil.timeString(tick), style = TextStyle(fontSize = 10.sp, color = labelColor))
            drawText(label, topLeft = Offset(x - label.size.width / 2f, plotBottom + BOTTOM_LABEL_GAP.toPx()))
        }

        // Only the blocks that reach into the viewport
        val visibleSegments = blocks
            .map { segment -> segment.filter { it.endMillis >= viewportStartMillis && it.startMillis <= viewportEndMillis } }
            .filter { it.isNotEmpty() }

        // Where the selected time meets the heart rate line, when there is a block then
        var selectedDot: Offset? = null
        if (visibleSegments.isEmpty()) {
            val label = textMeasurer.measure(noDataText, style = TextStyle(fontSize = 12.sp, color = labelColor))
            drawText(
                label,
                topLeft = Offset((size.width - label.size.width) / 2f, plotTop + (plotHeight - label.size.height) / 2f)
            )
        } else {
            val visibleBlocks = visibleSegments.flatten()
            val scale = niceScale(visibleBlocks.minOf { it.min }, visibleBlocks.maxOf { it.max })
            val ySpan = (scale.max - scale.min).coerceAtLeast(1.0)
            fun yFor(value: Double): Float = plotBottom - ((value - scale.min) / ySpan).toFloat() * plotHeight

            // Horizontal grid lines with value labels
            val yStep = heartRateGridStep(ySpan)
            var yValue = ceil(scale.min / yStep) * yStep
            while (yValue <= scale.max) {
                val y = yFor(yValue)
                drawLine(
                    color = gridColor.copy(alpha = 0.2f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                )
                val label = textMeasurer.measure(numberFormat.format(yValue), style = TextStyle(fontSize = 10.sp, color = labelColor))
                drawText(label, topLeft = Offset(Y_LABEL_INSET.toPx(), (y - label.size.height / 2f).coerceAtLeast(0f)))
                yValue += yStep
            }

            clipRect(left = 0f, top = 0f, right = size.width, bottom = plotBottom) {
                // Faint bar per block, from the lowest to the highest reading. A small gap keeps
                // the bars apart when they are wide enough to show one.
                val barGap = 1.dp.toPx()
                val minBarHeight = 1.dp.toPx()
                visibleBlocks.forEach { block ->
                    val left = xFor(block.startMillis)
                    val right = xFor(block.endMillis)
                    val inset = if (right - left > 3 * barGap) barGap / 2f else 0f
                    val top = yFor(block.max)
                    val bottom = yFor(block.min)
                    drawRect(
                        color = heartRateColor.copy(alpha = 0.25f),
                        topLeft = Offset(left + inset, top),
                        size = Size((right - left - 2 * inset).coerceAtLeast(1f), (bottom - top).coerceAtLeast(minBarHeight)),
                    )
                }

                // Average line: hold each block's average over the block, break the line between segments
                visibleSegments.forEach { segment ->
                    val path = Path()
                    segment.forEachIndexed { index, block ->
                        val y = yFor(block.average)
                        if (index == 0) {
                            path.moveTo(xFor(block.startMillis), y)
                        } else {
                            path.lineTo(xFor(block.startMillis), yFor(segment[index - 1].average))
                            path.lineTo(xFor(block.startMillis), y)
                        }
                        path.lineTo(xFor(block.endMillis), y)
                    }
                    drawPath(path, color = heartRateColor, style = Stroke(width = 1.5.dp.toPx()))
                }
            }

            selectedDot = selectedMillis?.let { millis ->
                heartRateBlockAt(blocks, millis)?.let { Offset(xFor(millis), yFor(it.average)) }
            }
        }

        // Current time line
        if (nowTimestamp in viewportStartMillis..viewportEndMillis) {
            val x = xFor(nowTimestamp)
            drawLine(
                color = labelColor.copy(alpha = 0.7f),
                start = Offset(x, 0f),
                end = Offset(x, plotBottom),
                strokeWidth = 1.5.dp.toPx(),
            )
        }

        clockChanges.forEach { timestamp ->
            val x = xFor(timestamp)
            drawLine(
                color = labelColor,
                start = Offset(x, 0f),
                end = Offset(x, plotBottom),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(AapsSpacing.small.toPx(), AapsSpacing.small.toPx())),
            )
        }

        // Selection line through the band, continuing the one on the glucose chart
        selectedMillis?.let { millis ->
            val x = xFor(millis)
            if (x in 0f..size.width) {
                drawLine(
                    color = selectedColor,
                    start = Offset(x, 0f),
                    end = Offset(x, plotBottom),
                    strokeWidth = 2.dp.toPx(),
                )
                selectedDot?.let { dot ->
                    drawCircle(heartRateColor, radius = 5.dp.toPx(), center = dot)
                    drawCircle(Color.White, radius = 2.dp.toPx(), center = dot)
                }
            }
        }
    }
}
