package app.aaps.ui.compose.treatments.viewmodels

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.aaps.core.data.model.GV
import app.aaps.core.data.time.T
import app.aaps.core.interfaces.db.PersistenceLayer
import app.aaps.core.interfaces.db.observeChanges
import app.aaps.core.interfaces.logging.AAPSLogger
import app.aaps.core.interfaces.logging.LTag
import app.aaps.core.interfaces.iob.IobCobCalculator
import app.aaps.core.interfaces.profile.ProfileUtil
import app.aaps.core.interfaces.resources.TextResolver
import app.aaps.core.interfaces.utils.DateUtil
import app.aaps.ui.compose.treatments.viewmodels.TreatmentConstants.BG_HISTORY_DAYS
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** ViewModel for the read-only BG tab of the treatments history. */
@Stable
@Inject
class BgViewModel(
    private val persistenceLayer: PersistenceLayer,
    private val iobCobCalculator: IobCobCalculator,
    val profileUtil: ProfileUtil,
    val rh: TextResolver,
    val dateUtil: DateUtil,
    private val aapsLogger: AAPSLogger
) : ViewModel() {

    private val _uiState = MutableStateFlow(BgUiState())
    val uiState: StateFlow<BgUiState> = _uiState.asStateFlow()

    init {
        loadData()
        observeChanges()
    }

    fun loadData() {
        viewModelScope.launch {
            try {
                val from = dateUtil.now() - T.days(BG_HISTORY_DAYS).msecs()
                val values = persistenceLayer.getBgReadingsDataFromTime(from, false)
                // The overview shows the 5-minute series, so the same values are shown here.
                val smoothed = iobCobCalculator.ads.getBucketedDataTableCopy().orEmpty().associate { it.timestamp to it.smoothed }
                // With smoothing off no value is smoothed, and only the raw values are shown
                val smoothingOn = smoothed.values.any { it != null }
                val items = values.map { BgItemData(it, smoothed[it.timestamp], smoothingOn) }
                _uiState.update { it.copy(values = items, isLoading = false) }
            } catch (e: Exception) {
                aapsLogger.error(LTag.UI, "Failed to load BG values", e)
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    @OptIn(FlowPreview::class)
    private fun observeChanges() {
        persistenceLayer
            .observeChanges<GV>()
            .debounce(1000L)
            .onEach { loadData() }
            .launchIn(viewModelScope)
    }
}

@Immutable
data class BgUiState(
    val values: List<BgItemData> = emptyList(),
    val isLoading: Boolean = true
)

/** A glucose value with its smoothed value, or null when smoothing gave none. [smoothingOn] is false when smoothing is off. */
@Immutable
data class BgItemData(val gv: GV, val smoothed: Double?, val smoothingOn: Boolean)
