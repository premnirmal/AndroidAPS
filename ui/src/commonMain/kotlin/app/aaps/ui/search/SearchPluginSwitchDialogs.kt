package app.aaps.ui.search

import androidx.compose.runtime.Composable
import app.aaps.core.ui.CoreUiStrings
import app.aaps.core.ui.compose.dialogs.OkCancelDialog
import app.aaps.core.ui.compose.stringResource

/**
 * The questions asked when a plugin is switched on or off from the search results. They are the
 * same questions the configuration screen asks.
 *
 * Every screen that shows [SearchResults] needs these dialogs, because the switch waits for the answer.
 */
@Composable
fun SearchPluginSwitchDialogs(searchUiState: SearchUiState, searchViewModel: SearchViewModel) {
    searchUiState.pluginSwitchConfirmation?.let { confirmation ->
        OkCancelDialog(
            title = stringResource(CoreUiStrings.configbuilder_switch_confirmation_title),
            message = stringResource(CoreUiStrings.configbuilder_switch_confirmation, confirmation.fromName, confirmation.toName),
            onConfirm = { searchViewModel.confirmPluginSwitch() },
            onDismiss = { searchViewModel.dismissPluginSwitch() }
        )
    }

    searchUiState.hardwarePumpConfirmation?.let { confirmation ->
        OkCancelDialog(
            title = stringResource(CoreUiStrings.confirmation),
            message = confirmation.message,
            onConfirm = { searchViewModel.confirmHardwarePump() },
            onDismiss = { searchViewModel.dismissHardwarePump() }
        )
    }
}
