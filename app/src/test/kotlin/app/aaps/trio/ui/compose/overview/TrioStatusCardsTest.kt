package app.aaps.trio.ui.compose.overview

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.aaps.core.data.model.ActiveSceneState
import app.aaps.core.data.model.Scene
import app.aaps.core.data.model.TT
import app.aaps.core.interfaces.navigation.ElementType
import app.aaps.core.ui.compose.navigation.NavigationRequest
import app.aaps.ui.compose.main.TempTargetChipState
import app.aaps.ui.compose.main.TempTargetUiState
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// A plain Application, so the test does not start MainApp.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class)
class TrioStatusCardsTest {

    @get:Rule
    val compose = createComposeRule()

    private val scene = ActiveSceneState(
        scene = Scene(id = "1", name = "Running"),
        activatedAt = 0L,
        durationMs = 3_600_000L
    )
    private val tempTarget = TempTargetUiState(
        text = "140 mg/dL",
        rangeText = "140 mg/dL",
        remainingText = "(20 min)",
        state = TempTargetChipState.Active,
        progress = 0.5f,
        reason = TT.Reason.ACTIVITY,
        recordId = 7L
    )
    private val hasProgressBar = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)
    private val navigation = mutableListOf<NavigationRequest>()

    private fun show(
        activeScene: ActiveSceneState?,
        tempTarget: TempTargetUiState,
        sceneExpired: Boolean = false,
        profileName: String = "Standard",
        profileProgress: Float = 0f,
        profileSceneManaged: Boolean = false
    ) {
        compose.setContent {
            MaterialTheme {
                TrioStatusCards(
                    activeSceneState = activeScene,
                    sceneExpired = sceneExpired,
                    now = 0L,
                    formatDuration = { "60 min" },
                    onEndScene = {},
                    onDismissScene = {},
                    endSceneEnabled = true,
                    tempTarget = tempTarget,
                    tempTargetSceneManaged = false,
                    profileName = profileName,
                    profileNameOnly = "Standard",
                    profilePercentage = 80,
                    profileTargetRangeText = "90-110 mg/dL",
                    profileProgress = profileProgress,
                    profileSceneManaged = profileSceneManaged,
                    onNavigate = { navigation += it }
                )
            }
        }
    }

    private fun assertTempTargetCardShown() {
        compose.onNodeWithText("140 mg/dL", substring = true).assertIsDisplayed()
        compose.onNodeWithText("(20 min)").assertIsDisplayed()
        // Only one target is on the screen: the profile card does not show its own one.
        compose.onNodeWithText("Profile at 80%").assertIsDisplayed()
        compose.onNodeWithText("90-110 mg/dL", substring = true).assertDoesNotExist()
    }

    @Test
    fun activeScene_withTempTarget_showsBothCards() {
        show(scene, tempTarget)

        compose.onNodeWithText("Running").assertIsDisplayed()
        assertTempTargetCardShown()
    }

    @Test
    fun endedScene_withTempTarget_showsBothCards() {
        show(scene, tempTarget, sceneExpired = true)

        compose.onNodeWithText("Running").assertIsDisplayed()
        assertTempTargetCardShown()
    }

    @Test
    fun tempTarget_withoutScene_showsTempTargetCard() {
        show(null, tempTarget)

        compose.onNodeWithText("Running").assertDoesNotExist()
        assertTempTargetCardShown()
    }

    @Test
    fun activeScene_withoutTempTarget_showsProfileTarget() {
        show(scene, TempTargetUiState(rangeText = "90-110 mg/dL"))

        compose.onNodeWithText("Running").assertIsDisplayed()
        compose.onNodeWithText("Profile at 80% · 90-110 mg/dL").assertIsDisplayed()
    }

    @Test
    fun adjustedTarget_isShownNextToTheProfileTarget() {
        show(null, TempTargetUiState(rangeText = "120 mg/dL", state = TempTargetChipState.Adjusted))

        compose.onNodeWithText("Profile at 80% · 90-110 mg/dL (adjusted to 120 mg/dL)").assertIsDisplayed()
    }

    @Test
    fun profileSetByScene_hidesRemainingTimeAndProgress() {
        show(
            scene, TempTargetUiState(), sceneExpired = true,
            profileName = "Standard (30 min)", profileProgress = 0.3f, profileSceneManaged = true
        )

        compose.onNodeWithText("Standard").assertIsDisplayed()
        compose.onNodeWithText("Standard (30 min)").assertDoesNotExist()
        // The ended scene and the missing temp target have no bar, so a bar could only be the profile one.
        compose.onNode(hasProgressBar).assertDoesNotExist()
    }

    @Test
    fun timedProfileWithoutScene_showsRemainingTimeAndProgress() {
        show(null, TempTargetUiState(), profileName = "Standard (30 min)", profileProgress = 0.3f)

        compose.onNodeWithText("Standard (30 min)").assertIsDisplayed()
        compose.onNode(hasProgressBar).assertExists()
    }

    @Test
    fun tapOnTempTargetCard_opensTempTargetManagement() {
        show(scene, tempTarget)

        compose.onNodeWithText("140 mg/dL", substring = true).performClick()

        assertThat(navigation).containsExactly(NavigationRequest.Element(ElementType.TEMP_TARGET_MANAGEMENT))
    }
}
