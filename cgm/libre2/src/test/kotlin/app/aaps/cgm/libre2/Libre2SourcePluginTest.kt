package app.aaps.cgm.libre2

import android.content.Context
import app.aaps.core.interfaces.logging.AAPSLogger
import app.aaps.core.interfaces.resources.ResourceHelper
import app.aaps.core.keys.interfaces.BooleanKeyWithChangeGuard
import app.aaps.core.keys.interfaces.Preferences
import app.aaps.core.ui.CoreUiStrings
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

class Libre2SourcePluginTest {

    private val context: Context = mock()
    private val preferences: Preferences = mock()
    private val healthConnect: Libre2HealthConnect = mock()
    private val rh: ResourceHelper = mock()
    private val logger: AAPSLogger = mock()

    private fun exportSetting(): BooleanKeyWithChangeGuard {
        val plugin = Libre2SourcePlugin(rh, logger, preferences, mock(), mock(), mock(), context, healthConnect)
        return plugin.getPreferenceScreenContent().items.filterIsInstance<BooleanKeyWithChangeGuard>().single()
    }

    @Test
    fun unavailableHealthConnectCannotBeEnabled() {
        whenever(healthConnect.isAvailable()).thenReturn(false)
        whenever(rh.gs(CoreUiStrings.health_connect_unavailable)).thenReturn("Unavailable")

        assertThat(exportSetting().guard(true)).isEqualTo("Unavailable")
        verifyNoInteractions(context)
    }

    @Test
    fun exportCanAlwaysBeTurnedOff() {
        assertThat(exportSetting().guard(false)).isNull()
        verifyNoInteractions(context, healthConnect)
    }
}
