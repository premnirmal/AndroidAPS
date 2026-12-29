package app.aaps.ui.compose.main

import app.aaps.core.data.configuration.Constants
import app.aaps.core.data.time.SystemTimeZone
import app.aaps.core.interfaces.db.PersistenceLayer
import app.aaps.core.interfaces.profile.ProfileUtil
import app.aaps.core.interfaces.utils.DateUtil
import app.aaps.core.interfaces.utils.MidnightTime
import app.aaps.core.keys.UnitDoubleKey
import app.aaps.core.keys.interfaces.Preferences
import app.aaps.ui.compose.overview.TimeInRangeToday
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Extra overview data used by Trio, with the same lifetime as the main ViewModel. */
internal class TrioOverviewData(
    private val persistenceLayer: PersistenceLayer,
    private val preferences: Preferences,
    private val profileUtil: ProfileUtil,
    private val dateUtil: DateUtil,
    private val scope: CoroutineScope
) {
    private val _timeInRangeToday = MutableStateFlow<TimeInRangeToday?>(null)
    val timeInRangeToday: StateFlow<TimeInRangeToday?> = _timeInRangeToday.asStateFlow()
    private var timeInRangeTodayJob: Job? = null

    fun refreshTimeInRangeToday() {
        timeInRangeTodayJob?.cancel()
        timeInRangeTodayJob = scope.launch { updateTimeInRangeToday() }
    }

    suspend fun refreshTimeInRangeTodayNow() {
        timeInRangeTodayJob?.cancel()
        updateTimeInRangeToday()
    }

    /** Uses the overview marks and the same outer limits as the statistics reports. */
    private suspend fun updateTimeInRangeToday() {
        val start = MidnightTime.before(dateUtil.now(), SystemTimeZone.current())
        val end = dateUtil.now()
        val lowMgdl = profileUtil.convertToMgdlDetect(preferences.get(UnitDoubleKey.OverviewLowMark))
        val highMgdl = profileUtil.convertToMgdlDetect(preferences.get(UnitDoubleKey.OverviewHighMark))
        val veryLowMgdl = minOf(Constants.STATS_RANGE_VERY_LOW_MMOL * Constants.MMOLL_TO_MGDL, lowMgdl)
        val veryHighMgdl = maxOf(Constants.STATS_RANGE_VERY_HIGH_MMOL * Constants.MMOLL_TO_MGDL, highMgdl)
        val readings = persistenceLayer.getBgReadingsDataFromTimeToTime(start, end, true)
            .filter { it.value >= 39.0 }
        _timeInRangeToday.value = if (readings.isEmpty()) null
        else {
            var veryLow = 0
            var low = 0
            var inRange = 0
            var high = 0
            var veryHigh = 0
            readings.forEach {
                when {
                    it.value < veryLowMgdl   -> veryLow++
                    it.value < lowMgdl       -> low++
                    it.value <= highMgdl     -> inRange++
                    it.value <= veryHighMgdl -> high++
                    else                    -> veryHigh++
                }
            }
            val total = readings.size.toDouble()
            fun share(count: Int) = count * 100.0 / total
            TimeInRangeToday(
                veryLowPercent = share(veryLow),
                lowPercent = share(low),
                inRangePercent = share(inRange),
                highPercent = share(high),
                veryHighPercent = share(veryHigh)
            )
        }
    }
}
