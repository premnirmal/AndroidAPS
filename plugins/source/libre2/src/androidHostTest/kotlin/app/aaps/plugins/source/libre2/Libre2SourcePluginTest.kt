package app.aaps.plugins.source.libre2

import app.aaps.core.interfaces.resources.TextResolver
import app.aaps.core.keys.interfaces.BooleanKeyWithChangeGuard
import app.aaps.core.ui.CoreUiStrings
import app.aaps.plugins.source.libre2.ports.Libre2HealthExport
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

class Libre2SourcePluginTest {

    private val healthExport: Libre2HealthExport = mock()
    private val rh: TextResolver = mock()

    private fun exportSetting(): BooleanKeyWithChangeGuard {
        val plugin = Libre2SourcePlugin(rh, mock(), mock(), mock(), mock(), mock(), mock(), mock(), healthExport, mock())
        return plugin.getPreferenceScreenContent().items.filterIsInstance<BooleanKeyWithChangeGuard>().single()
    }

    @Test
    fun unavailableHealthConnectCannotBeEnabled() {
        whenever(healthExport.requestPermission()).thenReturn(CoreUiStrings.health_connect_unavailable)
        whenever(rh.gs(CoreUiStrings.health_connect_unavailable)).thenReturn("Unavailable")

        assertThat(exportSetting().guard(true)).isEqualTo("Unavailable")
    }

    @Test
    fun availableHealthConnectCanBeEnabled() {
        whenever(healthExport.requestPermission()).thenReturn(null)

        assertThat(exportSetting().guard(true)).isNull()
    }

    @Test
    fun exportCanAlwaysBeTurnedOff() {
        assertThat(exportSetting().guard(false)).isNull()
        verifyNoInteractions(healthExport)
    }
}
