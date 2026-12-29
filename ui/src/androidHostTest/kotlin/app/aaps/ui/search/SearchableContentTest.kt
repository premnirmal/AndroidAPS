package app.aaps.ui.search

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.aaps.core.interfaces.configuration.ConfigBuilder
import app.aaps.core.interfaces.sync.NsClient
import app.aaps.core.keys.StringNonKey
import app.aaps.core.keys.interfaces.Preferences
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SearchableContentTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var searchViewModel: SearchViewModel

    @Before
    fun setUp() {
        val nsClient: NsClient = mock {
            on { masterOrPairedClientFlow } doReturn MutableStateFlow(false)
            on { masterReachable } doReturn MutableStateFlow(true)
        }
        val configBuilder: ConfigBuilder = mock { on { activeSelectionChanges } doReturn emptyFlow() }
        val preferences: Preferences = mock { on { get(StringNonKey.SearchHistory) } doReturn "[]" }
        searchViewModel = SearchViewModel(mock(), mock(), nsClient, mock(), configBuilder, mock(), preferences, mock())
    }

    private fun show() = compose.setContent {
        MaterialTheme {
            val state by searchViewModel.uiState.collectAsStateWithLifecycle()
            SearchableContent(searchUiState = state, searchViewModel = searchViewModel, onResultClick = {}) {
                Text("Settings list")
            }
        }
    }

    @Test
    fun `only the content is shown while the search is not active`() {
        show()

        compose.onNodeWithText("Settings list").assertIsDisplayed()
        compose.onNodeWithText("Search").assertDoesNotExist()
        compose.onNodeWithText("No results found").assertDoesNotExist()
    }

    @Test
    fun `an active search shows a focused bar and the results, and clear closes them`() {
        show()

        compose.runOnIdle { searchViewModel.onSearchModeActivated() }
        compose.onNode(hasSetTextAction()).assertIsDisplayed().assertIsFocused()
        compose.onNodeWithText("No results found").assertIsDisplayed()

        compose.onNodeWithContentDescription("Clear").performClick()
        compose.waitForIdle()
        assertThat(searchViewModel.uiState.value.isSearchActive).isFalse()
        compose.onNodeWithText("No results found").assertDoesNotExist()
        compose.onNodeWithText("Settings list").assertIsDisplayed()
    }
}
