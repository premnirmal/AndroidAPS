package app.aaps.core.ui.compose

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Height of a floating bottom bar that is drawn over the screen content.
 *
 * Some layouts (the Trio tabs) draw their bottom bar over the content, so the content can scroll
 * under it. A screen in such a layout adds this value as bottom padding *inside* its scrolling
 * content, so the last item can still scroll fully above the bar. Bottom controls that float over
 * the content (for example `AapsFloatingToolbarRow`) add it too, so they sit above the bar.
 *
 * It is `0.dp` when there is no floating bar, so every screen can read it without a check.
 */
val LocalBottomBarPadding = compositionLocalOf<Dp> { 0.dp }
