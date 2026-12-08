package app.aaps.cgm.libre2

import app.aaps.core.data.model.TrendArrow
import kotlin.math.abs

/**
 * Turns the one-minute Bluetooth values into one value every five minutes, the same way the Trio
 * iOS app (LibreTransmitter) does for a Libre 2 that is connected directly:
 *
 * - A value is stored only when at least [MIN_INTERVAL_MS] (4.5 minutes) have passed since the
 *   last stored value. This gives one value every five minutes.
 * - The value itself is not changed. Trio smooths only once before it stores a value, in its
 *   driver. Here the native algorithm already does that. A second smoothing for the loop only
 *   (Trio "Smooth Glucose") is the smoothing plugin of AAPS, which is also not uploaded.
 * - The trend arrow is made like Trio does it: from the change between the newest value and the
 *   value about 15 minutes before it, in mg/dL per minute, with Trio's limits (see [trendOf]).
 *
 * Nightscout, Health Connect, the loop and the screen all read the stored values, so all of them
 * get the same five-minute values.
 *
 * Pure Kotlin and not thread safe: the caller must hold its own lock.
 */
class Libre2FiveMinuteFilter {

    /** The one-minute values of the last 15 minutes, also the ones that are not stored. */
    private val recent = ArrayDeque<Libre2Reading>()

    /** Time of the last stored value, 0 when none is known. */
    var lastStored: Long = 0L
        private set

    /** Forget everything, for example when the sensor changes. */
    fun reset() {
        recent.clear()
        lastStored = 0L
    }

    /** Sets the time of the last stored value when it is newer, for example from the database after a restart. */
    fun knownStored(timestamp: Long) {
        if (timestamp > lastStored) lastStored = timestamp
    }

    /**
     * Adds one current value. Returns the value to store, with Trio's trend arrow, or null when the
     * last stored value is less than 4.5 minutes old.
     */
    fun offer(reading: Libre2Reading): Libre2Reading? {
        if (recent.none { it.timestamp == reading.timestamp }) recent.addLast(reading)
        // Keep only the window that the trend needs.
        recent.removeAll { it.timestamp < reading.timestamp - TREND_WINDOW_MS || it.timestamp > reading.timestamp }
        if (reading.timestamp - lastStored < MIN_INTERVAL_MS) return null
        lastStored = reading.timestamp
        return reading.copy(trend = trendFor(reading))
    }

    /**
     * Trio compares the newest value with the oldest one of the last 15 minutes. When there is not
     * yet enough history (for example just after a restart), the native trend of [newest] is kept,
     * because Trio always has 15 minutes of values in every Bluetooth packet.
     */
    private fun trendFor(newest: Libre2Reading): TrendArrow {
        val oldest = recent.minByOrNull { it.timestamp } ?: return newest.trend
        val minutes = (newest.timestamp - oldest.timestamp) / 60_000.0
        if (minutes * 60_000 < MIN_TREND_SPAN_MS) return newest.trend
        return trendOf((newest.mgdl - oldest.mgdl) / minutes)
    }

    /**
     * Older values (from an NFC scan) are only kept when they are not close to a value that is
     * already stored, like Trio does for back filled values. [stored] are the times of the stored values.
     */
    fun backfill(readings: List<Libre2Reading>, stored: List<Long>): List<Libre2Reading> {
        val kept = mutableListOf<Long>().apply { addAll(stored) }
        return readings.filter { reading ->
            val far = kept.none { abs(it - reading.timestamp) < BACKFILL_GAP_MS }
            if (far) kept += reading.timestamp
            far
        }
    }

    companion object {

        /** Same as Trio: a new value is used only 4.5 minutes after the last one. */
        const val MIN_INTERVAL_MS = 270_000L

        /** Same as Trio: a back filled value must be at least 3.5 minutes away from a stored one. */
        const val BACKFILL_GAP_MS = 210_000L

        /** Trio's oldest trend point is 15 minutes old. 30 seconds are added for timing jitter. */
        const val TREND_WINDOW_MS = 930_000L

        /** With less history than this, the native trend is used. */
        const val MIN_TREND_SPAN_MS = 300_000L

        /**
         * Trio's limits (LibreTransmitter `GetGlucoseTrend`), in mg/dL per minute.
         *
         * Two things are different on purpose, because they are bugs in Trio:
         * - Trio gives its trend points wrong times (0 to 6 minutes instead of 0 to 15 minutes), so
         *   its rates are about 2.5 times too high. Here the real times are used.
         * - Trio shows a flat arrow when glucose rises faster than 3.5 mg/dL per minute, and has no
         *   double up arrow. Here that is a double up arrow, like the double down arrow on the other side.
         *
         * A rate above 40 mg/dL per minute is not possible, so there is no arrow for it.
         */
        fun trendOf(mgdlPerMinute: Double): TrendArrow = when {
            mgdlPerMinute <= -3.5 -> TrendArrow.DOUBLE_DOWN
            mgdlPerMinute <= -2.0 -> TrendArrow.SINGLE_DOWN
            mgdlPerMinute <= -1.0 -> TrendArrow.FORTY_FIVE_DOWN
            mgdlPerMinute <= 1.0  -> TrendArrow.FLAT
            mgdlPerMinute <= 2.0  -> TrendArrow.FORTY_FIVE_UP
            mgdlPerMinute <= 3.5  -> TrendArrow.SINGLE_UP
            mgdlPerMinute <= 40.0 -> TrendArrow.DOUBLE_UP
            else                  -> TrendArrow.NONE
        }
    }
}
