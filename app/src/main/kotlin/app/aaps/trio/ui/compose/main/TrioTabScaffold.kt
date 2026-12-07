package app.aaps.trio.ui.compose.main

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import app.aaps.core.ui.compose.AapsSystemBarStyleEffect
import app.aaps.core.ui.compose.AapsTheme
import app.aaps.core.ui.compose.LocalBottomBarPadding
import app.aaps.ui.compose.main.TrioNavTab

@Composable
fun TrioTabScaffold(
    selectedTab: TrioNavTab,
    title: String,
    carbsRequired: Int,
    onTabSelected: (TrioNavTab) -> Unit,
    onBolusClick: () -> Unit,
    onCarbsClick: () -> Unit,
    onWizardClick: () -> Unit,
    activeSceneCount: Int = 0,
    onScenesClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    showTopBar: Boolean = true,
    topBarActions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    var showAddSheet by rememberSaveable { mutableStateOf(false) }
    // The glass bottom bar floats over the content and shows it blurred behind itself.
    val backdrop = rememberGlassBackdrop()
    AapsSystemBarStyleEffect()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0),
        topBar = {
            if (showTopBar) {
                TrioTopBar(
                    title = title,
                    actions = topBarActions
                )
            }
        },
        bottomBar = {
            TrioBottomBar(
                selectedTab = selectedTab,
                carbsRequired = carbsRequired,
                activeSceneCount = activeSceneCount,
                onScenesClick = onScenesClick,
                onTabSelected = onTabSelected,
                onAddClick = { showAddSheet = true },
                backdrop = backdrop
            )
        }
    ) { paddingValues ->
        // The screen goes all the way down, under the glass bar, so its content can scroll under
        // it. It gets only the top bar as padding. The bar height goes to LocalBottomBarPadding
        // instead: each screen adds it at the end of its scrolling content, so the last item can
        // still scroll above the bar. The bar already keeps clear of the system navigation bar,
        // so the screen must not add that space a second time.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .consumeWindowInsets(WindowInsets.navigationBars)
                .glassBackdropSource(backdrop)
        ) {
            CompositionLocalProvider(LocalBottomBarPadding provides paddingValues.calculateBottomPadding()) {
                content(PaddingValues(top = paddingValues.calculateTopPadding()))
            }
        }
    }

    if (showAddSheet) {
        TrioAddActionsSheet(
            onDismiss = { showAddSheet = false },
            onBolusClick = {
                showAddSheet = false
                onBolusClick()
            },
            onCarbsClick = {
                showAddSheet = false
                onCarbsClick()
            },
            onWizardClick = {
                showAddSheet = false
                onWizardClick()
            }
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun TrioTabScaffoldPreview() {
    MaterialTheme {
        TrioTabScaffold(
            selectedTab = TrioNavTab.Adjustments,
            title = "Adjustments",
            carbsRequired = 23,
            onTabSelected = {},
            onBolusClick = {},
            onCarbsClick = {},
            onWizardClick = {}
        ) { padding ->
            Text(
                text = "Trio Tab Content",
                modifier = Modifier.padding(padding)
            )
        }
    }
}
