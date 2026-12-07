package app.aaps.trio.ui.compose.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AreaChart
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.aaps.core.interfaces.navigation.ElementType
import app.aaps.core.ui.compose.AapsSpacing
import app.aaps.core.ui.compose.navigation.icon
import app.aaps.ui.R
import app.aaps.ui.compose.main.TrioNavTab
import app.aaps.core.ui.R as CoreUiR

/** On wide screens the bar stops growing at this width and stays centered. */
private val GlassBarMaxWidth = 600.dp

/** Padding inside the bar, around each tab and around each tab icon (same as StockTicker). */
private val GlassItemPadding = 6.dp

/** Tab label text, the same values as the StockTicker bar. */
private val GlassLabelMaxFontSize = 11.sp
private val GlassLabelLineHeight = 16.sp
private val GlassLabelLetterSpacing = 0.5.sp

/** When a label does not fit, all labels get smaller in steps of this many sp, down to the minimum. */
private val GlassLabelMinFontSize = 7.sp
private const val GlassLabelFontStep = 0.5f

/** Where a badge sits on a tab icon: it starts at the middle of the icon, a little above its top. */
private val GlassBadgeOffsetX = 12.dp
private val GlassBadgeOffsetY = (-6).dp

/** Alpha of the soft highlight behind the selected tab icon. */
private const val SelectedHighlightAlpha = 0.10f

/** Alpha of the outline around the selected tab highlight. */
private const val SelectedHighlightBorderAlpha = 0.18f

/**
 * Trio bottom navigation in a "liquid glass" style.
 *
 * The tabs sit in a floating, rounded glass bar. The add (+) button is a separate round glass
 * button on the right. Both show a blurred copy of the content in [backdrop] behind them, so the
 * caller must draw its content edge to edge, under this bar, and add the bar height as bottom
 * padding to its scrolling content.
 */
@Composable
fun TrioBottomBar(
    selectedTab: TrioNavTab,
    carbsRequired: Int,
    onTabSelected: (TrioNavTab) -> Unit,
    onAddClick: () -> Unit,
    backdrop: GlassBackdrop,
    activeSceneCount: Int = 0,
    onScenesClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // The box fills the width so the caller can place it like any bottom bar; the row inside is
    // capped and centered on wide screens.
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = AapsSpacing.extraLarge, end = AapsSpacing.extraLarge, bottom = AapsSpacing.medium),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = GlassBarMaxWidth)
                // Without this the row height is not bounded, and fillMaxHeight() on the add
                // button would make it as tall as the screen.
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(AapsSpacing.large),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassSurface(
                backdrop = backdrop,
                shape = GlassBarShape,
                modifier = Modifier.weight(1f)
            ) {
                val overviewLabel = stringResource(R.string.trio_tab_overview)
                val historyLabel = stringResource(CoreUiR.string.history)
                val scenesLabel = stringResource(CoreUiR.string.scenes)
                val settingsLabel = stringResource(CoreUiR.string.settings)
                // All labels use one text size: the largest size at which every label fits in its
                // tab. The size is known once the bar width is known.
                var barWidthPx by remember { mutableIntStateOf(0) }
                val labelStyle = rememberTabLabelStyle(
                    labels = listOf(overviewLabel, historyLabel, scenesLabel, settingsLabel),
                    barWidthPx = barWidthPx
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { barWidthPx = it.width }
                        .padding(GlassItemPadding),
                    horizontalArrangement = Arrangement.spacedBy(GlassItemPadding),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassTabItem(
                        selected = selectedTab == TrioNavTab.Overview,
                        onClick = { onTabSelected(TrioNavTab.Overview) },
                        icon = Icons.Default.AreaChart,
                        label = overviewLabel,
                        labelStyle = labelStyle,
                        contentDescription = if (carbsRequired > 0) {
                            stringResource(R.string.trio_tab_carbs_required, overviewLabel, carbsRequired)
                        } else {
                            overviewLabel
                        },
                        badge = if (carbsRequired > 0) {
                            { Badge { Text(stringResource(R.string.trio_carbs_required_badge, carbsRequired)) } }
                        } else {
                            null
                        },
                        modifier = Modifier.weight(1f)
                    )
                    GlassTabItem(
                        selected = selectedTab == TrioNavTab.Treatments,
                        onClick = { onTabSelected(TrioNavTab.Treatments) },
                        icon = Icons.Default.Medication,
                        label = historyLabel,
                        labelStyle = labelStyle,
                        modifier = Modifier.weight(1f)
                    )
                    val sceneCountDescription = stringResource(R.string.trio_active_scene_count, activeSceneCount)
                    GlassTabItem(
                        selected = false,
                        onClick = onScenesClick,
                        icon = ElementType.SCENE.icon(),
                        label = scenesLabel,
                        labelStyle = labelStyle,
                        badge = if (activeSceneCount > 0) {
                            { Badge { Text(activeSceneCount.toString()) } }
                        } else {
                            null
                        },
                        stateDescription = sceneCountDescription,
                        modifier = Modifier.weight(1f)
                    )
                    GlassTabItem(
                        selected = selectedTab == TrioNavTab.Settings,
                        onClick = { onTabSelected(TrioNavTab.Settings) },
                        icon = Icons.Default.Settings,
                        label = settingsLabel,
                        labelStyle = labelStyle,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // The add button: a separate round glass button on the far right. It takes the bar
            // height and is as wide as it is tall, so it is a circle.
            val addDescription = stringResource(R.string.trio_add_action)
            GlassSurface(
                backdrop = backdrop,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(1f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onAddClick)
                        .semantics { contentDescription = addDescription },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

/**
 * One tab in the glass bar: the icon with its label under it, as in the StockTicker bar. The
 * selected tab gets a soft round highlight behind its icon, in the same glass style as the bar,
 * instead of the solid Material indicator. The label gets smaller to stay on one line in a narrow
 * tab, so it is never cut off or wrapped.
 *
 * A screen reader reads [contentDescription], which is [label] unless the caller adds more (for
 * example the carbs that are needed), and [stateDescription] if there is one. The visible label and
 * the badge are not read a second time.
 *
 * Nothing in the tab is clipped, so a [badge] can be wider than the space next to the icon (for
 * example "120g") and is still shown in full. Only the press ripple is clipped to the tab shape,
 * on its own layer behind the content.
 */
@Composable
private fun GlassTabItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    label: String,
    labelStyle: TextStyle,
    modifier: Modifier = Modifier,
    contentDescription: String = label,
    stateDescription: String? = null,
    badge: (@Composable () -> Unit)? = null
) {
    val highlightColor = MaterialTheme.colorScheme.onSurface.copy(alpha = SelectedHighlightAlpha)
    val highlightBorder = MaterialTheme.colorScheme.onSurface.copy(alpha = SelectedHighlightBorderAlpha)
    // Like StockTicker: every tab uses the primary color, and only the soft highlight behind the
    // icon shows which tab is selected.
    val tint = MaterialTheme.colorScheme.primary
    val interactionSource = remember { MutableInteractionSource() }
    Box(modifier = modifier) {
        // The ripple, clipped to the tab shape. The tab above it is not clipped.
        Spacer(
            modifier = Modifier
                .matchParentSize()
                .clip(GlassBarShape)
                .indication(interactionSource, ripple())
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .selectable(
                    selected = selected,
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Tab,
                    onClick = onClick
                )
                .semantics {
                    this.contentDescription = contentDescription
                    if (stateDescription != null) this.stateDescription = stateDescription
                }
                .padding(GlassItemPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AapsSpacing.extraSmall)
        ) {
            // The highlight circle is drawn with a shaped background and border, not a clip, so
            // it does not cut off the badge.
            Box(
                modifier = Modifier
                    .then(
                        if (selected) {
                            Modifier
                                .background(highlightColor, CircleShape)
                                .border(1.dp, highlightBorder, CircleShape)
                        } else {
                            Modifier
                        }
                    )
                    .padding(GlassItemPadding),
                contentAlignment = Alignment.Center
            ) {
                Box(modifier = Modifier.size(24.dp)) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (badge != null) {
                        // On the top right of the icon: the badge starts at the middle of the icon
                        // and is as wide as its text needs, even wider than the icon.
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset(x = GlassBadgeOffsetX, y = GlassBadgeOffsetY)
                                .wrapContentSize(align = Alignment.TopStart, unbounded = true)
                                .clearAndSetSemantics {}
                        ) {
                            badge()
                        }
                    }
                }
            }
            BasicText(
                text = label,
                modifier = Modifier
                    .fillMaxWidth()
                    // Already read as part of contentDescription above.
                    .clearAndSetSemantics {},
                style = labelStyle.copy(color = tint),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * The label text style of the tabs, the same for all of them: the largest size from
 * [GlassLabelMaxFontSize] down to [GlassLabelMinFontSize] at which every one of [labels] fits on one
 * line in its tab. [barWidthPx] is the width of the row of tabs, padding included; until it is known
 * the largest size is used.
 *
 * It does not use the AAPS typography, so the bar has the same size as the StockTicker bar: a light
 * 11 sp label with a 16 sp line height. The system font size still applies.
 */
@Composable
private fun rememberTabLabelStyle(labels: List<String>, barWidthPx: Int): TextStyle {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(labels, barWidthPx, textMeasurer, density) {
        val baseStyle = TextStyle(
            fontWeight = FontWeight.Light,
            fontSize = GlassLabelMaxFontSize,
            lineHeight = GlassLabelLineHeight,
            letterSpacing = GlassLabelLetterSpacing,
            textAlign = TextAlign.Center
        )
        if (barWidthPx <= 0) return@remember baseStyle
        // The row has padding on both sides and between the tabs, and each tab has padding on
        // both sides of its label.
        val padding = with(density) { GlassItemPadding.toPx() }
        val tabWidth = (barWidthPx - padding * (labels.size + 1)) / labels.size
        val labelWidth = tabWidth - 2 * padding
        var fontSize = GlassLabelMaxFontSize
        while (fontSize > GlassLabelMinFontSize) {
            val style = baseStyle.copy(fontSize = fontSize)
            val allFit = labels.all { label ->
                textMeasurer.measure(label, style, maxLines = 1, softWrap = false).size.width <= labelWidth
            }
            if (allFit) break
            fontSize = (fontSize.value - GlassLabelFontStep).sp
        }
        baseStyle.copy(fontSize = fontSize)
    }
}

@Preview(showBackground = true)
@Composable
private fun TrioBottomBarPreview() {
    MaterialTheme {
        TrioBottomBar(
            selectedTab = TrioNavTab.Overview,
            carbsRequired = 23,
            activeSceneCount = 1,
            onTabSelected = {},
            onAddClick = {},
            backdrop = rememberGlassBackdrop()
        )
    }
}
