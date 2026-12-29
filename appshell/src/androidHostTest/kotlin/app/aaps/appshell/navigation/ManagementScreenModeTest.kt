package app.aaps.appshell.navigation

import app.aaps.core.interfaces.protection.ProtectionCheck
import app.aaps.core.ui.compose.ScreenMode
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class ManagementScreenModeTest {

    @Test
    fun `bolus authorization cannot edit management presets`() {
        assertThat(managementScreenMode(ProtectionCheck.Protection.BOLUS)).isEqualTo(ScreenMode.PLAY)
        assertThat(managementScreenMode(ProtectionCheck.Protection.APPLICATION)).isEqualTo(ScreenMode.PLAY)
    }

    @Test
    fun `preferences authorization can edit management presets`() {
        assertThat(managementScreenMode(ProtectionCheck.Protection.PREFERENCES)).isEqualTo(ScreenMode.EDIT)
        assertThat(managementScreenMode(ProtectionCheck.Protection.MASTER)).isEqualTo(ScreenMode.EDIT)
    }

    @Test
    fun `the Adjustments route keeps its granted mode`() {
        assertThat(AppRoute.TrioTreatments.createRoute(ScreenMode.PLAY)).isEqualTo("trio_treatments?mode=PLAY")
        assertThat(AppRoute.TrioTreatments.createRoute(ScreenMode.EDIT)).isEqualTo("trio_treatments?mode=EDIT")
    }
}
