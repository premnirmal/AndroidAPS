package app.aaps.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.aaps.core.ui.compose.AapsSpacing

/**
 * Shows [content], and covers it with a search bar and the results while the search is active.
 *
 * Nothing is shown for the search while it is not active, so the screen needs its own button that
 * calls [SearchViewModel.onSearchModeActivated].
 * The content stays composed under the results, so its scroll position is kept when the search closes.
 *
 * @param searchUiState Current state of [searchViewModel]
 * @param searchViewModel Runs the search and switches plugins from the results
 * @param onResultClick Called when a result is clicked
 * @param modifier Modifier for the whole area
 * @param content The screen to show while the search is not active
 */
@Composable
fun SearchableContent(
    searchUiState: SearchUiState,
    searchViewModel: SearchViewModel,
    onResultClick: (SearchIndexEntry) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(modifier = modifier.fillMaxSize()) {
        content()
        if (searchUiState.isSearchActive) {
            Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                M3SearchBar(
                    queryField = searchViewModel.queryField,
                    isActive = true,
                    onQueryChange = { searchViewModel.onQueryChanged(it) },
                    onClearClick = { searchViewModel.clearQuery() },
                    onActiveChange = { active -> if (!active) searchViewModel.onSearchModeDeactivated() },
                    modifier = Modifier.padding(horizontal = AapsSpacing.extraLarge, vertical = AapsSpacing.medium)
                )
                SearchResults(
                    results = searchUiState.results,
                    wikiResults = searchUiState.wikiResults,
                    isSearching = searchUiState.isSearching,
                    isSearchingWiki = searchUiState.isSearchingWiki,
                    wikiOffline = searchUiState.wikiOffline,
                    revision = searchUiState.revision,
                    onResultClick = onResultClick,
                    onPluginToggle = { plugin -> searchViewModel.togglePlugin(plugin) },
                    query = searchUiState.query,
                    history = searchUiState.history,
                    onHistoryClick = { searchViewModel.onHistorySelected(it) },
                    onHistoryRemove = { searchViewModel.removeFromHistory(it) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
    SearchPluginSwitchDialogs(searchUiState, searchViewModel)
}
