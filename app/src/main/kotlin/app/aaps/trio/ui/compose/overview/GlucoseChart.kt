package app.aaps.trio.ui.compose.overview

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.aaps.core.interfaces.overview.graph.BgDataPoint
import app.aaps.core.interfaces.overview.graph.BgRange
import app.aaps.core.interfaces.overview.graph.BgType
import app.aaps.core.interfaces.overview.graph.BasalGraphData
import app.aaps.core.interfaces.overview.graph.BolusGraphPoint
import app.aaps.core.interfaces.overview.graph.CobGraphData
import app.aaps.core.interfaces.overview.graph.GraphConfig
import app.aaps.core.interfaces.overview.graph.GraphDataPoint
import app.aaps.core.interfaces.overview.graph.IobGraphData
import app.aaps.core.interfaces.overview.graph.TargetLineData
import app.aaps.core.interfaces.overview.graph.TreatmentGraphData
import app.aaps.core.interfaces.utils.DateUtil
import app.aaps.core.ui.compose.AapsSpacing
import app.aaps.core.ui.compose.AapsTheme
import app.aaps.core.ui.compose.LocalDateUtil
import app.aaps.core.ui.compose.LocalPreferences
import app.aaps.core.ui.compose.preference.PreviewPreferences
import app.aaps.shared.impl.utils.DateUtilImpl
import app.aaps.core.ui.R as CoreUiR
import app.aaps.ui.compose.overview.graphs.GraphViewModel
import app.aaps.ui.compose.overview.graphs.ChartConfig
import app.aaps.ui.compose.overview.graphs.allPoints
import app.aaps.ui.compose.overview.graphs.chartTimeTicks
import app.aaps.ui.compose.overview.graphs.graphClockChanges
import app.aaps.ui.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import java.text.NumberFormat
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private const val HOUR_MILLIS = 3_600_000L
private const val DEFAULT_VIEWPORT_MILLIS = 6 * HOUR_MILLIS
private const val MIN_VIEWPORT_MILLIS = 30 * 60_000L
// On first render the viewport shows 75% history and 25% future, so "now" sits at 75% of the width.
private const val FUTURE_POSITION_FRACTION = 0.25
private val ZOOM_CYCLE_MILLIS = listOf(12 * HOUR_MILLIS, 6 * HOUR_MILLIS, 3 * HOUR_MILLIS)
private const val MIN_FLING_VELOCITY_PX_PER_SEC = 50f
// Kept at 0 so the plot spans the full width and the Y-axis value labels overlay the left of the
// plot. The gutter term is left in the layout maths as the plot origin in case a non-zero gutter is ever wanted again.
private val LEFT_GUTTER = 0.dp
// Small inset so the Y-axis value labels are not flush against the very left edge. The labels are
// drawn on top of the plot so there is no blank strip on the left.
internal val Y_LABEL_INSET = 2.dp
internal val BOTTOM_LABEL_GAP = 4.dp
internal val BOTTOM_SAFETY_MARGIN = 6.dp
private const val SCROLL_TO_LATEST_MILLIS = 700
private const val INSPECT_MATCH_MILLIS = 300_000L
internal const val INSPECT_STATUS_WINDOW_MILLIS = 150_000L
// How close (in pixels) a tap must land to a reading or bolus marker to select it.
private const val TAP_MATCH_PX = 24f
private val INSPECT_EDGE_ZONE = 44.dp
private const val LIVE_EDGE_TOLERANCE_MILLIS = 2_000L

// Band layout, top to bottom: basal strip, glucose area, IOB/COB strip, then the time axis labels.
private val BASAL_STRIP_HEIGHT = 36.dp
private val STRIP_TO_GLUCOSE_GAP = 8.dp
private val GLUCOSE_TO_IOB_GAP = 8.dp
private val IOB_STRIP_HEIGHT = 42.dp
private val BOLUS_MARKER_TOP_MARGIN = 10.dp
private const val BOLUS_VALUE_THRESHOLD_UNITS = 0.5
// Smoothed readings further apart than this are not joined, so a sensor gap shows as a gap.
private const val SMOOTHED_LINE_MAX_GAP_MILLIS = 15 * 60_000L
// Height of the heart rate band under the glucose chart, the same as the old Vico heart rate graph.
internal val HEART_RATE_BAND_HEIGHT = GraphConfig.DEFAULT_GRAPH_HEIGHT_DP.dp

/**
 * The part of a time-sorted list within [start, end], found by binary search. When [includeBounds]
 * is true the range is widened by one on each side so the point just before [start] and just after
 * [end] are kept as well. This is needed for step lines (such as the target line) whose points are
 * stored compressed: only the moments where the value changes are kept, so a constant value across
 * the whole graph is just two points at the extreme edges. Clipping strictly to the viewport would
 * drop both and the line would disappear while scrolling; keeping the bounding neighbours lets the
 * line span the full width at any scroll position.
 */
internal inline fun <T> List<T>.sliceByMillis(start: Long, end: Long, includeBounds: Boolean = false, millis: (T) -> Long): List<T> {
    if (isEmpty()) return this
    var lo = 0
    var hi = size
    while (lo < hi) {
        val mid = (lo + hi) ushr 1
        if (millis(this[mid]) < start) lo = mid + 1 else hi = mid
    }
    val from = if (includeBounds) (lo - 1).coerceAtLeast(0) else lo
    hi = size
    while (lo < hi) {
        val mid = (lo + hi) ushr 1
        if (millis(this[mid]) <= end) lo = mid + 1 else hi = mid
    }
    val until = if (includeBounds) (lo + 1).coerceAtMost(size) else lo
    return subList(from, until)
}

/**
 * Splits a time-ordered curve (ascending by x) into the part up to [nowX] (past/actual) and the
 * part from [nowX] onward (future/predicted), interpolating a shared point exactly at [nowX] so
 * the two halves join without a visible gap. Used to draw the remaining IOB/COB as a dashed line,
 * matching the solid-then-dashed treatment already used for the BG forecast. Returns two empty
 * paths when [points] has fewer than 2 entries, since a single point cannot be drawn as a line.
 */
private fun splitPastFuture(points: List<Offset>, nowX: Float): Pair<Path, Path> {
    val past = Path()
    val future = Path()
    if (points.size < 2) return past to future
    var pastStarted = false
    var futureStarted = false
    points.forEachIndexed { index, point ->
        if (point.x <= nowX) {
            if (!pastStarted) {
                past.moveTo(point.x, point.y)
                pastStarted = true
            } else {
                past.lineTo(point.x, point.y)
            }
        } else {
            if (!futureStarted) {
                val prev = points.getOrNull(index - 1)
                val boundary = if (prev != null && prev.x < point.x) {
                    val t = (nowX - prev.x) / (point.x - prev.x)
                    Offset(nowX, prev.y + (point.y - prev.y) * t)
                } else {
                    // No earlier point to interpolate from (the whole curve is in the future):
                    // still start the dashed segment exactly at nowX, using this point's value.
                    Offset(nowX, point.y)
                }
                if (pastStarted) past.lineTo(boundary.x, boundary.y) else past.moveTo(boundary.x, boundary.y)
                future.moveTo(boundary.x, boundary.y)
                futureStarted = true
            }
            future.lineTo(point.x, point.y)
        }
    }
    return past to future
}

/** Builds the filled area under a curve, from the first offset down to [baseline] and back. */
private fun buildFillPath(offsets: List<Offset>, baseline: Float): Path = Path().apply {
    moveTo(offsets.first().x, baseline)
    offsets.forEach { lineTo(it.x, it.y) }
    lineTo(offsets.last().x, baseline)
    close()
}

/** Splits time-sorted readings into runs, starting a new run where two readings are more than [maxGapMillis] apart. */
private fun splitAtGaps(readings: List<BgDataPoint>, maxGapMillis: Long): List<List<BgDataPoint>> {
    val runs = mutableListOf<MutableList<BgDataPoint>>()
    readings.forEach { reading ->
        val current = runs.lastOrNull()
        if (current == null || reading.timestamp - current.last().timestamp > maxGapMillis) {
            runs.add(mutableListOf(reading))
        } else {
            current.add(reading)
        }
    }
    return runs
}

/**
 * Slopes for a monotone cubic curve through [points] (Fritsch-Carlson). Unlike a plain spline, the
 * curve never goes above or below the readings it joins, so it does not show peaks that did not happen.
 */
private fun monotoneTangents(points: List<Offset>): FloatArray {
    val n = points.size
    val tangents = FloatArray(n)
    if (n < 2) return tangents
    val slopes = FloatArray(n - 1) { i ->
        val dx = points[i + 1].x - points[i].x
        if (dx == 0f) 0f else (points[i + 1].y - points[i].y) / dx
    }
    tangents[0] = slopes[0]
    tangents[n - 1] = slopes[n - 2]
    for (i in 1 until n - 1) {
        tangents[i] = if (slopes[i - 1] * slopes[i] <= 0f) 0f else (slopes[i - 1] + slopes[i]) / 2f
    }
    for (i in 0 until n - 1) {
        if (slopes[i] == 0f) {
            tangents[i] = 0f
            tangents[i + 1] = 0f
            continue
        }
        val a = tangents[i] / slopes[i]
        val b = tangents[i + 1] / slopes[i]
        val sum = a * a + b * b
        if (sum > 9f) {
            val scale = 3f / sqrt(sum)
            tangents[i] = scale * a * slopes[i]
            tangents[i + 1] = scale * b * slopes[i]
        }
    }
    return tangents
}

/**
 * Pannable, pinch-zoomable glucose chart with fling and double-tap zoom (12h/6h/3h). Bands from top
 * to bottom: basal, glucose, IOB/COB. Adapted from TrioFollower's GlucoseChart to draw from the
 * existing AndroidAPS [GraphViewModel] data (user units, millisecond timestamps).
 *
 * Each event in [resetEvents] moves the chart back to its launch position and zoom.
 */
@Composable
fun GlucoseChart(
    graphViewModel: GraphViewModel,
    resetEvents: Flow<Unit>,
    height: Dp,
    modifier: Modifier = Modifier,
    heartRateEnabled: Boolean = false
) {
    val readings by graphViewModel.bgReadingsFlow.collectAsStateWithLifecycle()
    val bucketedReadings by graphViewModel.bucketedDataFlow.collectAsStateWithLifecycle()
    val predictions by graphViewModel.predictionsFlow.collectAsStateWithLifecycle()
    val chartConfig by graphViewModel.chartConfigFlow.collectAsStateWithLifecycle()
    val nowTimestamp by graphViewModel.nowTimestamp.collectAsStateWithLifecycle()
    val treatments by graphViewModel.treatmentGraphFlow.collectAsStateWithLifecycle()
    val basal by graphViewModel.basalGraphFlow.collectAsStateWithLifecycle()
    val iobData by graphViewModel.iobGraphFlow.collectAsStateWithLifecycle()
    val cobData by graphViewModel.cobGraphFlow.collectAsStateWithLifecycle()
    val targetLine by graphViewModel.targetLineFlow.collectAsStateWithLifecycle()
    // The heart rate flow is only read when the heart rate band is shown
    val heartRateSegments = if (heartRateEnabled) graphViewModel.heartRateGraphFlow.collectAsStateWithLifecycle().value.segments else null

    Column(modifier = modifier) {
        GlucoseChartContent(
            readings = readings,
            bucketedReadings = bucketedReadings,
            predictions = predictions,
            chartConfig = chartConfig,
            nowTimestamp = nowTimestamp,
            treatments = treatments,
            basal = basal,
            iobData = iobData,
            cobData = cobData,
            targetLine = targetLine,
            resetEvents = resetEvents,
            height = height,
            heartRateSegments = heartRateSegments,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun GlucoseChartContent(
    readings: List<BgDataPoint>,
    bucketedReadings: List<BgDataPoint>,
    predictions: List<BgDataPoint>,
    chartConfig: ChartConfig,
    nowTimestamp: Long,
    treatments: TreatmentGraphData,
    basal: BasalGraphData,
    iobData: IobGraphData,
    cobData: CobGraphData,
    targetLine: TargetLineData,
    resetEvents: Flow<Unit>,
    height: Dp,
    modifier: Modifier = Modifier,
    heartRateSegments: List<List<GraphDataPoint>>? = null,
    dateUtil: DateUtil = LocalDateUtil.current,
) {
    // bucketedReadings holds the smoothed values (see [app.aaps.core.data.iob.InMemoryGlucoseValue.recalculated]).
    // Keep a separate raw series for drawing, and prefer smoothed values at shared timestamps for
    // inspection and markers, matching the regular AAPS glucose graph.
    val rawReadingsAsc = remember(readings) {
        readings.sortedBy(BgDataPoint::timestamp)
    }
    val readingsAsc = remember(readings, bucketedReadings) {
        val toShow = bucketedReadings.ifEmpty {
            readings
        }
        toShow.sortedBy(BgDataPoint::timestamp).distinctBy(BgDataPoint::timestamp)
    }
    // Always draw the forecast lines when prediction data is present. The persisted graph config
    // (or simple mode) can leave the PREDICTIONS overlay off, which would hide them here, so this
    // chart does not gate on it.
    val visiblePredictions = remember(predictions) {
        predictions.sortedBy(BgDataPoint::timestamp)
    }
    val boluses = remember(treatments) { treatments.boluses.filter { it.isValid && it.amount > 0.0 } }
    val carbEntries = remember(treatments) { treatments.carbs.filter { it.isValid && it.amount > 0.0 } }
    val basalSegments = remember(basal) { basal.actualBasal.sortedBy(GraphDataPoint::timestamp) }
    val iobPointsAsc = remember(iobData) { iobData.allPoints() }
    val cobPointsAsc = remember(cobData) { cobData.allPoints() }
    val targetPointsAsc = remember(targetLine) { targetLine.targets.sortedBy(GraphDataPoint::timestamp) }
    val basalCeiling = remember(basal) { basal.maxBasal.coerceAtLeast(0.1) }
    val activeProfileBasalRate = remember(basal, nowTimestamp) {
        basal.profileBasal
            .takeIf { it.size >= 2 && it.last().timestamp >= nowTimestamp }
            ?.lastOrNull { it.timestamp <= nowTimestamp }
            ?.value
    }

    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val colors = AapsTheme.generalColors
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outline
    val coroutineScope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    val basalColor = colors.trioBasal
    val bolusColor = colors.trioInsulin
    val carbColor = colors.cobPrediction
    val iobColor = colors.iobPrediction
    val cobColor = colors.cobPrediction
    val targetColor = colors.loopClosed
    val heartRateColor = AapsTheme.generalColors.trioHeartRate
    val lowThresholdColor = colors.trioBgLowThreshold
    val highThresholdColor = colors.trioBgHighThreshold
    val lowColor = colors.bgLow
    val highColor = colors.bgHigh
    val predictionColors = mapOf(
        BgType.IOB_PREDICTION to colors.iobPrediction,
        BgType.COB_PREDICTION to colors.cobPrediction,
        BgType.A_COB_PREDICTION to colors.aCobPrediction,
        BgType.UAM_PREDICTION to colors.uamPrediction,
        BgType.ZT_PREDICTION to colors.ztPrediction
    )

    val numberFormat = remember {
        NumberFormat.getNumberInstance().apply {
            minimumFractionDigits = 0
            maximumFractionDigits = 1
        }
    }
    val profileBasalLabel = activeProfileBasalRate?.let {
        stringResource(CoreUiR.string.pump_base_basal_rate_dynamic, numberFormat.format(it))
    }
    val basalLabelBackground = MaterialTheme.colorScheme.surfaceVariant

    fun rangeColor(range: BgRange): Color = when (range) {
        BgRange.HIGH     -> highColor
        BgRange.IN_RANGE -> colors.bgInRange
        BgRange.LOW      -> lowColor
    }

    val lowMark = chartConfig.lowMark
    val highMark = chartConfig.highMark

    val dataMinMillis = (rawReadingsAsc.firstOrNull()?.timestamp ?: readingsAsc.firstOrNull()?.timestamp)
        ?: (nowTimestamp - DEFAULT_VIEWPORT_MILLIS)
    val forecastEndMillis = visiblePredictions.lastOrNull()?.timestamp ?: nowTimestamp
    val futureMillis = (forecastEndMillis - nowTimestamp).coerceAtLeast(0L)
    // Always reserve a 25% future strip at the resting position, even when the prediction is short,
    // and let the user scroll forward as far as the prediction reaches.
    val restingFutureMillis = (DEFAULT_VIEWPORT_MILLIS * FUTURE_POSITION_FRACTION).toLong()
    val dataMaxMillis = nowTimestamp + maxOf(futureMillis, restingFutureMillis)
    val maxViewportMillis = (dataMaxMillis - dataMinMillis).coerceAtLeast(DEFAULT_VIEWPORT_MILLIS)

    // Resting position: "now" at 75% of the width, so the right 25% shows the future prediction.
    fun liveEdgeMillis(durationMillis: Long) = nowTimestamp + (durationMillis * FUTURE_POSITION_FRACTION).toLong()

    // Saved, so the chart keeps its position and zoom when the user opens another screen and comes back.
    var viewportDurationMillis by rememberSaveable { mutableLongStateOf(DEFAULT_VIEWPORT_MILLIS) }
    var viewportEndMillis by rememberSaveable { mutableLongStateOf(liveEdgeMillis(DEFAULT_VIEWPORT_MILLIS)) }
    var canvasWidthPx by remember { mutableFloatStateOf(0f) }
    var flingJob by remember { mutableStateOf<Job?>(null) }
    var resetJob by remember { mutableStateOf<Job?>(null) }
    var zoomCycleIndex by rememberSaveable { mutableIntStateOf(-1) }
    var lastFollowedEndMillis by rememberSaveable { mutableLongStateOf(viewportEndMillis) }
    val timeZone = TimeZone.currentSystemDefault()
    val clockChanges = remember(viewportEndMillis, viewportDurationMillis, timeZone) {
        graphClockChanges(viewportEndMillis - viewportDurationMillis, viewportEndMillis, timeZone)
            .map { it.timestamp }
    }
    val clockChangeDescription = stringResource(R.string.trio_graph_clock_change)
    var inspectX by remember { mutableStateOf<Float?>(null) }
    // A tap picks the nearest reading or bolus and keeps it selected until the user taps elsewhere.
    var tapSelection by remember { mutableStateOf<ChartTapSelection?>(null) }
    // Info button opens the prediction/gesture legend
    var showPredictionInfo by remember { mutableStateOf(false) }

    val leftGutterPx = with(density) { LEFT_GUTTER.toPx() }

    val currentNowTimestamp by rememberUpdatedState(nowTimestamp)
    val currentDataMinMillis by rememberUpdatedState(dataMinMillis)
    val currentDataMaxMillis by rememberUpdatedState(dataMaxMillis)
    val currentMaxViewportMillis by rememberUpdatedState(maxViewportMillis)
    val currentReadings by rememberUpdatedState(readingsAsc)
    val currentBoluses by rememberUpdatedState(boluses)

    val inspectFingerX = inspectX
    val inspectReading: BgDataPoint? = if (inspectFingerX != null && canvasWidthPx > leftGutterPx) {
        val fraction = ((inspectFingerX - leftGutterPx) / (canvasWidthPx - leftGutterPx)).coerceIn(0f, 1f)
        val timeMillis = viewportEndMillis - viewportDurationMillis + (fraction * viewportDurationMillis).toLong()
        readingsAsc
            .sliceByMillis(timeMillis - INSPECT_MATCH_MILLIS, timeMillis + INSPECT_MATCH_MILLIS) { it.timestamp }
            .minByOrNull { abs(it.timestamp - timeMillis) }
    } else {
        null
    }
    // Press-hold inspect takes precedence; otherwise a tap keeps a reading or bolus selected.
    val tapBg = (tapSelection as? ChartTapSelection.Bg)?.reading
    val tapBolus = (tapSelection as? ChartTapSelection.Bolus)?.bolus
    val selectedReading: BgDataPoint? = inspectReading ?: tapBg
    val selectedBolus: BolusGraphPoint? = if (inspectReading == null) tapBolus else null
    val selectedIob = selectedReading?.let { reading ->
        iobPointsAsc
            .sliceByMillis(reading.timestamp - INSPECT_STATUS_WINDOW_MILLIS, reading.timestamp + INSPECT_STATUS_WINDOW_MILLIS) { it.timestamp }
            .minByOrNull { abs(it.timestamp - reading.timestamp) }?.value
    }
    val selectedCob = selectedReading?.let { reading ->
        cobPointsAsc
            .sliceByMillis(reading.timestamp - INSPECT_STATUS_WINDOW_MILLIS, reading.timestamp + INSPECT_STATUS_WINDOW_MILLIS) { it.timestamp }
            .minByOrNull { abs(it.timestamp - reading.timestamp) }?.value
    }
    val heartRateBlocks = remember(heartRateSegments) { heartRateSegments?.let { heartRateBlocks(it) } }
    val selectedHeartRate = selectedReading?.let { reading ->
        heartRateBlocks?.let { heartRateBlockAt(it, reading.timestamp) }
    }
    LaunchedEffect(inspectReading?.timestamp) {
        if (inspectReading != null) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    // While inspecting, a finger near either edge scrolls the chart (faster the closer to the edge).
    val currentInspectX by rememberUpdatedState(inspectX)
    val isInspecting = inspectX != null
    LaunchedEffect(isInspecting) {
        if (!isInspecting) return@LaunchedEffect
        val zonePx = with(density) { INSPECT_EDGE_ZONE.toPx() }
        var lastNanos = System.nanoTime()
        while (true) {
            delay(16)
            val nowNanos = System.nanoTime()
            val seconds = (nowNanos - lastNanos) / 1e9
            lastNanos = nowNanos
            val x = currentInspectX ?: break
            val leftDepth = ((leftGutterPx + zonePx - x) / zonePx).coerceIn(0f, 1f)
            val rightDepth = ((x - (canvasWidthPx - zonePx)) / zonePx).coerceIn(0f, 1f)
            val depth = maxOf(leftDepth, rightDepth)
            if (depth <= 0f) continue
            val direction = if (rightDepth > 0f) 1 else -1
            val deltaMillis = (direction * depth * viewportDurationMillis * 0.5 * seconds).toLong()
            val minEnd = currentDataMinMillis + viewportDurationMillis
            viewportEndMillis = (viewportEndMillis + deltaMillis).coerceIn(minEnd, maxOf(minEnd, currentDataMaxMillis))
        }
    }

    // Keeps targetTimeMillis at targetFraction of the chart width for the given duration, clamped to
    // the data range. Used by pinch, double-tap and fling.
    fun applyViewport(targetTimeMillis: Long, targetFraction: Float, requestedDurationMillis: Long) {
        val newDuration = requestedDurationMillis.coerceIn(MIN_VIEWPORT_MILLIS, currentMaxViewportMillis)
        var newStart = targetTimeMillis - (targetFraction * newDuration).toLong()
        var newEnd = newStart + newDuration
        if (newStart < currentDataMinMillis) {
            newEnd += currentDataMinMillis - newStart
            newStart = currentDataMinMillis
        }
        if (newEnd > currentDataMaxMillis) {
            newStart -= newEnd - currentDataMaxMillis
            newEnd = currentDataMaxMillis
        }
        newStart = newStart.coerceAtLeast(currentDataMinMillis)
        viewportDurationMillis = newEnd - newStart
        viewportEndMillis = newEnd
    }

    // A position saved long ago can be older than all data. The chart would be empty there, so start
    // at the launch position instead.
    LaunchedEffect(Unit) {
        if (viewportEndMillis <= dataMinMillis) {
            viewportDurationMillis = DEFAULT_VIEWPORT_MILLIS
            viewportEndMillis = liveEdgeMillis(DEFAULT_VIEWPORT_MILLIS)
            lastFollowedEndMillis = viewportEndMillis
            zoomCycleIndex = -1
        }
    }

    // After each refresh, glide to the newest data when the viewport is still at the live edge.
    LaunchedEffect(nowTimestamp, forecastEndMillis) {
        // A running reset already moves to the newest data.
        if (resetJob?.isActive == true) return@LaunchedEffect
        val startEnd = viewportEndMillis
        val targetEnd = liveEdgeMillis(viewportDurationMillis)
        val atLiveEdge = startEnd >= lastFollowedEndMillis - LIVE_EDGE_TOLERANCE_MILLIS
        if (atLiveEdge && targetEnd != startEnd) {
            flingJob?.cancel()
            animate(0f, 1f, animationSpec = tween(SCROLL_TO_LATEST_MILLIS, easing = FastOutSlowInEasing)) { fraction, _ ->
                if (resetJob?.isActive != true) {
                    viewportEndMillis = startEnd + ((targetEnd - startEnd) * fraction).toLong()
                    // Updated on every frame, so the chart still follows if the glide is cut short.
                    lastFollowedEndMillis = viewportEndMillis
                }
            }
        }
    }

    // Glide back to the launch position and zoom. The target is read on every frame, so a reading
    // that arrives during the glide is included. After it the chart follows new data again.
    LaunchedEffect(resetEvents) {
        resetEvents.collect {
            flingJob?.cancel()
            resetJob?.cancel()
            tapSelection = null
            zoomCycleIndex = -1
            val startEnd = viewportEndMillis
            val startDuration = viewportDurationMillis
            resetJob = coroutineScope.launch {
                animate(0f, 1f, animationSpec = tween(SCROLL_TO_LATEST_MILLIS, easing = FastOutSlowInEasing)) { fraction, _ ->
                    val targetEnd = currentNowTimestamp + restingFutureMillis
                    lastFollowedEndMillis = targetEnd
                    viewportDurationMillis = startDuration + ((DEFAULT_VIEWPORT_MILLIS - startDuration) * fraction).toLong()
                    viewportEndMillis = startEnd + ((targetEnd - startEnd) * fraction).toLong()
                }
            }
        }
    }

    // One gesture area for the glucose chart and the heart rate band below it, so panning,
    // zooming, tapping and press-hold work on both and both always show the same time window.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { canvasWidthPx = it.width.toFloat() }
            .pointerInput(Unit) {
                detectChartGestures(
                    onTouchDown = {
                        flingJob?.cancel()
                        resetJob?.cancel()
                    },
                    onGesture = { centroid, pan, zoom ->
                        val chartWidthPx = canvasWidthPx - leftGutterPx
                        if (chartWidthPx > 0f) {
                            val oldDuration = viewportDurationMillis
                            val oldStart = viewportEndMillis - oldDuration
                            val centroidFraction = ((centroid.x - leftGutterPx) / chartWidthPx).coerceIn(0f, 1f)
                            val centroidTimeMillis = oldStart + (centroidFraction * oldDuration).toLong()
                            val requestedDuration = (oldDuration / zoom).toLong()
                            val newDurationForPanScale = requestedDuration
                                .coerceIn(MIN_VIEWPORT_MILLIS, currentMaxViewportMillis)
                            val millisPerPx = newDurationForPanScale / chartWidthPx
                            val adjustedTargetMillis = centroidTimeMillis - (pan.x * millisPerPx).toLong()
                            applyViewport(adjustedTargetMillis, centroidFraction, requestedDuration)
                        }
                    },
                    onFlingVelocity = { velocityPxPerSec ->
                        val chartWidthPx = canvasWidthPx - leftGutterPx
                        if (chartWidthPx > 0f && abs(velocityPxPerSec) > MIN_FLING_VELOCITY_PX_PER_SEC) {
                            val durationAtFlingStart = viewportDurationMillis
                            val millisPerPx = durationAtFlingStart / chartWidthPx
                            flingJob = coroutineScope.launch {
                                var previousValue = 0f
                                AnimationState(initialValue = 0f, initialVelocity = velocityPxPerSec)
                                    .animateDecay(exponentialDecay()) {
                                        val deltaMillis = ((value - previousValue) * millisPerPx).toLong()
                                        previousValue = value
                                        var newEnd = viewportEndMillis - deltaMillis
                                        var newStart = newEnd - durationAtFlingStart
                                        var hitBoundary = false
                                        if (newStart < currentDataMinMillis) {
                                            newStart = currentDataMinMillis
                                            newEnd = newStart + durationAtFlingStart
                                            hitBoundary = true
                                        }
                                        if (newEnd > currentDataMaxMillis) {
                                            newEnd = currentDataMaxMillis
                                            newStart = newEnd - durationAtFlingStart
                                            hitBoundary = true
                                        }
                                        viewportEndMillis = newEnd
                                        if (hitBoundary) cancelAnimation()
                                    }
                            }
                        }
                    },
                    onInspectStart = { x ->
                        flingJob?.cancel()
                        tapSelection = null
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        inspectX = x
                    },
                    onInspectMove = { x -> inspectX = x },
                    onInspectEnd = { inspectX = null },
                    onTap = { tapPosition ->
                        val chartWidthPx = canvasWidthPx - leftGutterPx
                        if (chartWidthPx > 0f) {
                            val duration = viewportDurationMillis
                            val start = viewportEndMillis - duration
                            val tapFraction = ((tapPosition.x - leftGutterPx) / chartWidthPx).coerceIn(0f, 1f)
                            val tapTimeMillis = start + (tapFraction * duration).toLong()
                            // A dose or reading counts as "hit" when it is within this many pixels of the tap.
                            val matchMillis = (TAP_MATCH_PX / chartWidthPx * duration).toLong()
                            val nearestBolus = currentBoluses.minByOrNull { abs(it.timestamp - tapTimeMillis) }
                            val nearestReading = currentReadings.minByOrNull { abs(it.timestamp - tapTimeMillis) }
                            tapSelection = when {
                                nearestBolus != null && abs(nearestBolus.timestamp - tapTimeMillis) <= matchMillis     ->
                                    ChartTapSelection.Bolus(nearestBolus)

                                nearestReading != null && abs(nearestReading.timestamp - tapTimeMillis) <= matchMillis ->
                                    ChartTapSelection.Bg(nearestReading)

                                else                                                                                   -> null
                            }
                        }
                    },
                    onDoubleTap = { tapPosition ->
                        tapSelection = null
                        val chartWidthPx = canvasWidthPx - leftGutterPx
                        if (chartWidthPx > 0f) {
                            zoomCycleIndex = (zoomCycleIndex + 1) % ZOOM_CYCLE_MILLIS.size
                            val oldDuration = viewportDurationMillis
                            val oldStart = viewportEndMillis - oldDuration
                            val tapFraction = ((tapPosition.x - leftGutterPx) / chartWidthPx).coerceIn(0f, 1f)
                            val tapTimeMillis = oldStart + (tapFraction * oldDuration).toLong()
                            applyViewport(tapTimeMillis, tapFraction, ZOOM_CYCLE_MILLIS[zoomCycleIndex])
                        }
                    },
                )
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics {
                        if (clockChanges.isNotEmpty()) contentDescription = clockChangeDescription
                    },
            ) {
                val viewportStartMillis = viewportEndMillis - viewportDurationMillis
                val sorted = readingsAsc.sliceByMillis(viewportStartMillis, viewportEndMillis) { it.timestamp }
                val rawSorted = rawReadingsAsc.sliceByMillis(viewportStartMillis, viewportEndMillis) { it.timestamp }

                val leftGutter = LEFT_GUTTER.toPx()
                val chartWidth = size.width - leftGutter

                val axisLabelHeight = textMeasurer.measure("00", style = TextStyle(fontSize = 10.sp)).size.height.toFloat()
                val bottomAxisPx = BOTTOM_LABEL_GAP.toPx() + axisLabelHeight + BOTTOM_SAFETY_MARGIN.toPx()

                val basalStripPx = BASAL_STRIP_HEIGHT.toPx()
                val glucoseTop = basalStripPx + STRIP_TO_GLUCOSE_GAP.toPx()
                val iobBottom = size.height - bottomAxisPx
                val iobTop = iobBottom - IOB_STRIP_HEIGHT.toPx()
                val glucoseBottom = iobTop - GLUCOSE_TO_IOB_GAP.toPx()
                val glucoseChartHeight = (glucoseBottom - glucoseTop).coerceAtLeast(1f)

                // Leave 10% below and 20% above the visible readings and predictions.
                val visibleValues = (sorted + rawSorted).map { it.value } +
                    visiblePredictions.sliceByMillis(viewportStartMillis, viewportEndMillis) { it.timestamp }.map { it.value }
                // The axis always reaches the low and high marks, so the target band stays visible
                val yMin = minOf(0.9 * (visibleValues.minOrNull() ?: lowMark), lowMark)
                val yMax = maxOf(1.2 * (visibleValues.maxOrNull() ?: highMark), highMark)
                val ySpan = (yMax - yMin).coerceAtLeast(0.1)

                fun xFor(millis: Long): Float =
                    leftGutter + ((millis - viewportStartMillis).toFloat() / viewportDurationMillis) * chartWidth

                fun yFor(value: Double): Float {
                    return glucoseBottom - (((value - yMin) / ySpan).toFloat()) * glucoseChartHeight
                }

                // Horizontal gridlines with value labels.
                val yStep = chooseYGridStep(ySpan)
                var yValue = ceil(yMin / yStep) * yStep
                while (yValue < yMax) {
                    val y = yFor(yValue)
                    drawLine(
                        color = gridColor.copy(alpha = 0.2f),
                        start = Offset(leftGutter, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                    val label = textMeasurer.measure(numberFormat.format(yValue), style = TextStyle(fontSize = 10.sp, color = labelColor))
                    drawText(label, topLeft = Offset(Y_LABEL_INSET.toPx(), y - label.size.height / 2f))
                    yValue += yStep
                }

                val dashLength = AapsSpacing.glucoseThresholdDashLength.toPx()
                val thresholdDash = PathEffect.dashPathEffect(floatArrayOf(dashLength, dashLength))
                if (lowMark in yMin..yMax) {
                    drawLine(
                        color = lowThresholdColor,
                        start = Offset(leftGutter, yFor(lowMark)),
                        end = Offset(size.width, yFor(lowMark)),
                        strokeWidth = AapsSpacing.glucoseThresholdStrokeWidth.toPx(),
                        pathEffect = thresholdDash,
                    )
                }
                if (highMark in yMin..yMax) {
                    drawLine(
                        color = highThresholdColor,
                        start = Offset(leftGutter, yFor(highMark)),
                        end = Offset(size.width, yFor(highMark)),
                        strokeWidth = AapsSpacing.glucoseThresholdStrokeWidth.toPx(),
                        pathEffect = thresholdDash,
                    )
                }

                // Time grid lines; spacing adapts to keep lines roughly a finger apart
                for (tick in chartTimeTicks(viewportStartMillis, viewportEndMillis, chartWidth)) {
                    val x = xFor(tick)
                    if (tick !in clockChanges) {
                        drawLine(
                            color = gridColor.copy(alpha = 0.2f),
                            start = Offset(x, 0f),
                            end = Offset(x, iobBottom),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                    val label = textMeasurer.measure(dateUtil.timeString(tick), style = TextStyle(fontSize = 10.sp, color = labelColor))
                    drawText(label, topLeft = Offset(x - label.size.width / 2f, iobBottom + BOTTOM_LABEL_GAP.toPx()))
                }

                // Current time line.
                if (nowTimestamp in viewportStartMillis..viewportEndMillis) {
                    val x = xFor(nowTimestamp)
                    drawLine(
                        color = labelColor.copy(alpha = 0.7f),
                        start = Offset(x, 0f),
                        end = Offset(x, iobBottom),
                        strokeWidth = 1.5.dp.toPx(),
                    )
                }

                // Basal strip: 0 U/hr at the top, filled area grows downward.
                val visibleBasal = basalSegments.sliceByMillis(viewportStartMillis, viewportEndMillis) { it.timestamp }
                fun basalYFor(rate: Double): Float =
                    ((rate / basalCeiling).coerceIn(0.0, 1.0) * basalStripPx).toFloat()

                if (visibleBasal.size >= 2) {
                    val stripTop = 0f
                    val fillPath = Path()
                    val linePath = Path()
                    visibleBasal.forEachIndexed { index, point ->
                        val x = xFor(point.timestamp)
                        val y = basalYFor(point.value)
                        if (index == 0) {
                            fillPath.moveTo(x, stripTop)
                            fillPath.lineTo(x, y)
                            linePath.moveTo(x, y)
                        } else {
                            // Step: hold the previous rate until this transition.
                            val prevY = basalYFor(visibleBasal[index - 1].value)
                            fillPath.lineTo(x, prevY)
                            linePath.lineTo(x, prevY)
                            fillPath.lineTo(x, y)
                            linePath.lineTo(x, y)
                        }
                    }
                    val lastX = xFor(visibleBasal.last().timestamp.coerceAtMost(viewportEndMillis))
                    fillPath.lineTo(lastX, stripTop)
                    fillPath.close()
                    drawPath(fillPath, color = basalColor.copy(alpha = 0.3f))
                    drawPath(linePath, color = basalColor, style = Stroke(width = 1.5.dp.toPx()))
                }

                if (activeProfileBasalRate != null && profileBasalLabel != null) {
                    val y = basalYFor(activeProfileBasalRate)
                    val label = textMeasurer.measure(
                        profileBasalLabel,
                        style = TextStyle(fontSize = 11.sp, color = basalColor)
                    )
                    val padding = AapsSpacing.small.toPx()
                    val labelWidth = label.size.width + 2 * padding
                    val labelHeight = label.size.height + 2 * padding
                    val labelLeft = (size.width - labelWidth).coerceAtLeast(0f)
                    val labelTop = (y - labelHeight / 2).coerceIn(0f, (basalStripPx - labelHeight).coerceAtLeast(0f))
                    drawLine(
                        color = basalColor,
                        start = Offset(leftGutter, y),
                        end = Offset(labelLeft, y),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                    )
                    drawRoundRect(
                        color = basalLabelBackground,
                        topLeft = Offset(labelLeft, labelTop),
                        size = Size(labelWidth, labelHeight),
                        cornerRadius = CornerRadius(AapsSpacing.medium.toPx()),
                    )
                    drawText(label, topLeft = Offset(labelLeft + padding, labelTop + padding))
                }

                // Predictions (forecast) as dashed lines per type.
                val predictionDash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                visiblePredictions.groupBy(BgDataPoint::type).forEach { (type, values) ->
                    val color = predictionColors[type] ?: return@forEach
                    val points = values
                        .filter { it.timestamp in viewportStartMillis..viewportEndMillis }
                        .map { Offset(xFor(it.timestamp), yFor(it.value)) }
                    if (points.size >= 2) {
                        val line = Path().apply {
                            moveTo(points.first().x, points.first().y)
                            points.drop(1).forEach { lineTo(it.x, it.y) }
                        }
                        drawPath(line, color = color.copy(alpha = 0.7f), style = Stroke(width = 2.dp.toPx(), pathEffect = predictionDash))
                    }
                }

                // Target line (temp target or profile target midpoint). Include the bounding points so
                // the step line spans the full width at any scroll position instead of vanishing when
                // both compressed endpoints fall outside the viewport.
                val visibleTargets = targetPointsAsc.sliceByMillis(viewportStartMillis, viewportEndMillis, includeBounds = true) { it.timestamp }
                if (visibleTargets.size >= 2) {
                    val path = Path()
                    visibleTargets.forEachIndexed { index, point ->
                        val x = xFor(point.timestamp)
                        val y = yFor(point.value)
                        if (index == 0) {
                            path.moveTo(x, y)
                        } else {
                            path.lineTo(x, yFor(visibleTargets[index - 1].value))
                            path.lineTo(x, y)
                        }
                    }
                    // Clip to the glucose plot area so the bounding points that lie outside the viewport
                    // do not paint over the Y-axis labels, the basal strip, or the time-axis labels.
                    clipRect(left = leftGutter, top = glucoseTop, right = size.width, bottom = glucoseBottom) {
                        drawPath(path, color = targetColor.copy(alpha = 0.5f), style = Stroke(width = 2.dp.toPx()))
                    }
                }

                // Raw readings (when shown) are outlined dots, as in BgGraphCompose; the smoothed line is drawn on top.
                rawSorted.forEach { reading ->
                    drawCircle(
                        color = rangeColor(reading.range),
                        radius = 3.dp.toPx(),
                        center = Offset(xFor(reading.timestamp), yFor(reading.value)),
                        alpha = 0.2f,
                    )
                }

                // Smoothed readings are a smooth line colored by BG range. The points just outside the
                // viewport are kept so the line reaches the edges, and the line breaks over sensor gaps.
                val lineReadings = readingsAsc.sliceByMillis(viewportStartMillis, viewportEndMillis, includeBounds = true) { it.timestamp }
                clipRect(left = leftGutter, top = glucoseTop, right = size.width, bottom = glucoseBottom) {
                    splitAtGaps(lineReadings, SMOOTHED_LINE_MAX_GAP_MILLIS).forEach { run ->
                        val points = run.map { Offset(xFor(it.timestamp), yFor(it.value)) }
                        val tangents = monotoneTangents(points)
                        for (i in 0 until points.size - 1) {
                            val start = points[i]
                            val end = points[i + 1]
                            val third = (end.x - start.x) / 3f
                            val segment = Path().apply {
                                moveTo(start.x, start.y)
                                cubicTo(
                                    start.x + third, start.y + tangents[i] * third,
                                    end.x - third, end.y - tangents[i + 1] * third,
                                    end.x, end.y
                                )
                            }
                            drawPath(
                                segment,
                                color = rangeColor(run[i].range),
                                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }
                }

                // Smoothed readings are also drawn as filled dots on the line, as in BgGraphCompose.
                sorted.forEach { reading ->
                    drawCircle(
                        color = rangeColor(reading.range),
                        radius = 3.dp.toPx(),
                        center = Offset(xFor(reading.timestamp), yFor(reading.value)),
                    )
                }

                // Bolus markers sit just above the BG curve at the time of the dose.
                boluses.filter { it.timestamp in viewportStartMillis..viewportEndMillis }.forEach { bolus ->
                    val x = xFor(bolus.timestamp)
                    val nearbyValue = sorted.minByOrNull { abs(it.timestamp - bolus.timestamp) }?.value
                    val curveY = nearbyValue?.let { yFor(it) } ?: (glucoseTop + BOLUS_MARKER_TOP_MARGIN.toPx())
                    val apexY = (curveY - 14.dp.toPx()).coerceAtLeast(glucoseTop + BOLUS_MARKER_TOP_MARGIN.toPx())
                    val markerPath = Path().apply {
                        moveTo(x - 4.dp.toPx(), apexY - 8.dp.toPx())
                        lineTo(x + 4.dp.toPx(), apexY - 8.dp.toPx())
                        lineTo(x, apexY)
                        close()
                    }
                    drawPath(markerPath, color = bolusColor)
                    if (bolus.amount >= BOLUS_VALUE_THRESHOLD_UNITS) {
                        val amountLabel = textMeasurer.measure(bolus.label, style = TextStyle(fontSize = 9.sp, color = bolusColor))
                        drawText(
                            amountLabel,
                            topLeft = Offset(x - amountLabel.size.width / 2f, apexY - 8.dp.toPx() - amountLabel.size.height - 2.dp.toPx()),
                        )
                    }
                }

                // Carb markers: triangle below the nearest reading, sized by grams.
                carbEntries.filter { it.timestamp in viewportStartMillis..viewportEndMillis }.forEach { carb ->
                    val x = xFor(carb.timestamp)
                    val grams = carb.amount
                    val nearbyValue = sorted.minByOrNull { abs(it.timestamp - carb.timestamp) }?.value
                    val centerY = nearbyValue?.let { yFor(it) }?.plus(20.dp.toPx()) ?: (glucoseBottom - 20.dp.toPx())
                    val width = minOf(6.0 + grams * 0.25, 20.0).dp.toPx()
                    val markerHeight = width * 0.9f
                    val gramsLabel = textMeasurer.measure(carb.label, style = TextStyle(fontSize = 9.sp, color = carbColor))
                    val topY = (centerY - markerHeight / 2f)
                        .coerceAtMost(glucoseBottom - markerHeight - gramsLabel.size.height - 2.dp.toPx())
                        .coerceAtLeast(glucoseTop)
                    val markerPath = Path().apply {
                        moveTo(x, topY)
                        lineTo(x + width / 2f, topY + markerHeight)
                        lineTo(x - width / 2f, topY + markerHeight)
                        close()
                    }
                    drawPath(markerPath, color = carbColor)
                    drawText(gramsLabel, topLeft = Offset(x - gramsLabel.size.width / 2f, topY + markerHeight + 1.dp.toPx()))
                }

                // COB curve in the IOB strip, on its own grams scale, drawn under IOB.
                val cobLinePoints = cobPointsAsc.sliceByMillis(
                    viewportStartMillis,
                    viewportEndMillis,
                    includeBounds = true
                ) { it.timestamp }
                val maxCobGrams = cobLinePoints.maxOfOrNull { it.value } ?: 0.0
                if (cobLinePoints.size >= 2 && maxCobGrams > 0.0) {
                    val cobScale = maxCobGrams.coerceAtLeast(10.0)
                    fun cobOffset(point: GraphDataPoint): Offset {
                        val fraction = (point.value / cobScale).coerceIn(0.0, 1.0)
                        return Offset(xFor(point.timestamp), iobBottom - (fraction * (iobBottom - iobTop)).toFloat())
                    }
                    val cobOffsets = cobLinePoints.map(::cobOffset)
                    drawPath(buildFillPath(cobOffsets, iobBottom), color = cobColor.copy(alpha = 0.2f))
                    val (pastLine, futureLine) = splitPastFuture(cobOffsets, xFor(nowTimestamp))
                    drawPath(pastLine, color = cobColor, style = Stroke(width = 1.5.dp.toPx()))
                    drawPath(futureLine, color = cobColor, style = Stroke(width = 1.5.dp.toPx(), pathEffect = predictionDash))
                }

                // IOB curve.
                val iobPoints = iobPointsAsc.sliceByMillis(viewportStartMillis, viewportEndMillis) { it.timestamp }
                if (iobPoints.size >= 2) {
                    val maxIob = iobPoints.maxOf { it.value }.coerceAtLeast(0.5)
                    fun iobYFor(units: Double): Float {
                        val fraction = (units / maxIob).coerceIn(0.0, 1.0)
                        return iobBottom - (fraction * (iobBottom - iobTop)).toFloat()
                    }
                    val iobOffsets = iobPoints.map { Offset(xFor(it.timestamp), iobYFor(it.value)) }
                    drawPath(buildFillPath(iobOffsets, iobBottom), color = iobColor.copy(alpha = 0.35f))
                    val (pastLine, futureLine) = splitPastFuture(iobOffsets, xFor(nowTimestamp))
                    drawPath(pastLine, color = iobColor, style = Stroke(width = 1.5.dp.toPx()))
                    drawPath(futureLine, color = iobColor, style = Stroke(width = 1.5.dp.toPx(), pathEffect = predictionDash))
                }

                clockChanges.forEach { timestamp ->
                    val x = xFor(timestamp)
                    drawLine(
                        color = labelColor,
                        start = Offset(x, 0f),
                        end = Offset(x, iobBottom),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(AapsSpacing.small.toPx(), AapsSpacing.small.toPx()),
                        ),
                    )
                }

                // Inspected point: a line through all bands and a highlighted dot on the reading.
                selectedReading?.let { reading ->
                    val selectionX = xFor(reading.timestamp)
                    if (selectionX in leftGutter..size.width) {
                        drawLine(
                            color = labelColor.copy(alpha = 0.9f),
                            start = Offset(selectionX, 0f),
                            end = Offset(selectionX, iobBottom),
                            strokeWidth = 2.dp.toPx(),
                        )
                        val dotCenter = Offset(selectionX, yFor(reading.value))
                        drawCircle(rangeColor(reading.range), radius = 7.5.dp.toPx(), center = dotCenter)
                        drawCircle(Color.White, radius = 3.dp.toPx(), center = dotCenter)
                    }
                }

                // Selected bolus: a vertical marker line so the tapped dose is easy to spot.
                selectedBolus?.let { bolus ->
                    val selectionX = xFor(bolus.timestamp)
                    if (selectionX in leftGutter..size.width) {
                        drawLine(
                            color = bolusColor.copy(alpha = 0.9f),
                            start = Offset(selectionX, 0f),
                            end = Offset(selectionX, iobBottom),
                            strokeWidth = 2.dp.toPx(),
                        )
                    }
                }
            }

            selectedReading?.let { reading ->
                ChartSelectionPill(
                    time = dateUtil.timeString(reading.timestamp),
                    glucose = numberFormat.format(reading.value),
                    glucoseColor = rangeColor(reading.range),
                    iob = selectedIob?.let { numberFormat.format(it) + " U" } ?: "–",
                    cob = selectedCob?.let { "${it.roundToInt()} g" } ?: "–",
                    heartRate = heartRateBlocks?.let { selectedHeartRate?.let { heartRateBlockText(it) } ?: "–" },
                    heartRateColor = heartRateColor,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 2.dp),
                )
            }

            selectedBolus?.let { bolus ->
                ChartBolusPill(
                    time = dateUtil.timeString(bolus.timestamp),
                    bolus = bolus.label,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 2.dp),
                )
            }

            // Info button overlaid at the bottom-end of the graph.
            IconButton(
                onClick = { showPredictionInfo = true },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = AapsSpacing.extraLarge),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = stringResource(R.string.trio_graph_prediction_info),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        heartRateBlocks?.let { blocks ->
            HeartRateChart(
                blocks = blocks,
                viewportStartMillis = viewportEndMillis - viewportDurationMillis,
                viewportEndMillis = viewportEndMillis,
                nowTimestamp = nowTimestamp,
                clockChanges = clockChanges,
                selectedMillis = selectedReading?.timestamp ?: selectedBolus?.timestamp,
                selectedColor = if (selectedReading == null && selectedBolus != null) bolusColor.copy(alpha = 0.9f) else labelColor.copy(alpha = 0.9f),
                heartRateColor = heartRateColor,
                height = HEART_RATE_BAND_HEIGHT,
                dateUtil = dateUtil,
            )
        }
    }

    if (showPredictionInfo) {
        PredictionLegendBottomSheet(onDismiss = { showPredictionInfo = false })
    }
}

@Preview(showBackground = true, widthDp = 400, heightDp = 500)
@Composable
private fun GlucoseChartPreview() {
    val now = System.currentTimeMillis()
    // 6 hours of 5-minute readings: a smooth curve for the smoothed series, raw values scattered around it.
    val minutesAgo = (72 downTo 0).map { it * 5 }
    val smoothedValues = minutesAgo.map { 140.0 + 55.0 * sin(it / 60.0) }
    val rawValues = smoothedValues.mapIndexed { index, value -> value + if (index % 2 == 0) 6.0 else -5.0 }
    fun rangeFor(value: Double) = when {
        value >= 180.0 -> BgRange.HIGH
        value < 70.0   -> BgRange.LOW
        else           -> BgRange.IN_RANGE
    }
    val rawReadings = minutesAgo.zip(rawValues).map { (ago, value) ->
        BgDataPoint(
            timestamp = now - ago * 60_000L,
            value = value,
            range = rangeFor(value),
            type = BgType.REGULAR
        )
    }
    val smoothedReadings = minutesAgo.zip(smoothedValues).map { (ago, value) ->
        BgDataPoint(
            timestamp = now - ago * 60_000L,
            value = value,
            range = rangeFor(value),
            type = BgType.BUCKETED
        )
    }
    val context = LocalContext.current
    val dateUtil = DateUtilImpl(context)
    CompositionLocalProvider(
        LocalPreferences provides PreviewPreferences,
    ) {
        AapsTheme {
            GlucoseChartContent(
                readings = rawReadings,
                bucketedReadings = smoothedReadings,
                predictions = emptyList(),
                chartConfig = ChartConfig(highMark = 180.0, lowMark = 70.0),
                nowTimestamp = now,
                treatments = TreatmentGraphData(emptyList(), emptyList(), emptyList(), emptyList(), emptyList()),
                basal = BasalGraphData(emptyList(), emptyList(), 0.0),
                iobData = IobGraphData(emptyList(), emptyList()),
                cobData = CobGraphData(emptyList(), emptyList()),
                targetLine = TargetLineData(emptyList()),
                resetEvents = emptyFlow(),
                height = 500.dp,
                modifier = Modifier.fillMaxWidth(),
                dateUtil = dateUtil
            )
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun PredictionLegendBottomSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AapsSpacing.extraLarge),
            verticalArrangement = Arrangement.spacedBy(AapsSpacing.medium)
        ) {
            Text(
                text = stringResource(R.string.trio_graph_prediction_info),
                style = MaterialTheme.typography.titleLarge
            )
            PredictionLegendItem(
                title = stringResource(R.string.trio_graph_prediction_iob_title),
                description = stringResource(R.string.trio_graph_prediction_iob_description),
                color = AapsTheme.generalColors.iobPrediction
            )
            PredictionLegendItem(
                title = stringResource(R.string.trio_graph_prediction_cob_title),
                description = stringResource(R.string.trio_graph_prediction_cob_description),
                color = AapsTheme.generalColors.cobPrediction
            )
            PredictionLegendItem(
                title = stringResource(R.string.trio_graph_prediction_acob_title),
                description = stringResource(R.string.trio_graph_prediction_acob_description),
                color = AapsTheme.generalColors.aCobPrediction
            )
            PredictionLegendItem(
                title = stringResource(R.string.trio_graph_prediction_uam_title),
                description = stringResource(R.string.trio_graph_prediction_uam_description),
                color = AapsTheme.generalColors.uamPrediction
            )
            PredictionLegendItem(
                title = stringResource(R.string.trio_graph_prediction_zt_title),
                description = stringResource(R.string.trio_graph_prediction_zt_description),
                color = AapsTheme.generalColors.ztPrediction
            )
            Text(
                text = stringResource(R.string.trio_graph_gesture_help_title),
                style = MaterialTheme.typography.titleLarge
            )
            GestureHelpItem(text = stringResource(R.string.trio_graph_gesture_pinch))
            GestureHelpItem(text = stringResource(R.string.trio_graph_gesture_double_tap))
            GestureHelpItem(text = stringResource(R.string.trio_graph_gesture_scroll))
        }
    }
}

@Composable
private fun GestureHelpItem(text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(AapsSpacing.medium),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val bulletColor = MaterialTheme.colorScheme.onSurfaceVariant
        Canvas(
            modifier = Modifier
                .padding(top = AapsSpacing.small)
                .size(AapsSpacing.small)
        ) {
            drawCircle(color = bulletColor)
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun PredictionLegendItem(
    title: String,
    description: String,
    color: Color
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(AapsSpacing.medium),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(
            modifier = Modifier
                .padding(top = AapsSpacing.medium)
                .size(AapsSpacing.xxLarge)
        ) {
            drawLine(
                color = color,
                start = Offset.Zero,
                end = Offset(size.width, 0f),
                strokeWidth = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 8.dp.toPx()))
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun chooseYGridStep(span: Double): Double = when {
    span <= 8.0   -> 1.0
    span <= 20.0  -> 2.0
    span <= 120.0 -> 20.0
    else          -> 50.0
}

/** What a tap on the chart has selected: a glucose reading or a bolus dose. */
private sealed interface ChartTapSelection {
    data class Bg(val reading: BgDataPoint) : ChartTapSelection
    data class Bolus(val bolus: BolusGraphPoint) : ChartTapSelection
}
