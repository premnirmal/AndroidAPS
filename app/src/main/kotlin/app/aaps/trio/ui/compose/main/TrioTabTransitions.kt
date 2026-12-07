package app.aaps.trio.ui.compose.main

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.navigation.NavBackStackEntry
import app.aaps.appshell.navigation.AppRoute

/**
 * Length of the crossfade between two Trio tabs. Short, so a tab switch feels quick.
 */
private const val TabCrossfadeMillis = 200

/** The routes of the screens that the Trio bottom bar switches between. */
private val trioTabRoutes = setOf(
    AppRoute.Main.route,
    AppRoute.TrioTreatmentList.route,
    AppRoute.TrioTreatments.route,
    AppRoute.TrioSettings.route
)

private fun NavBackStackEntry.isTrioTab(): Boolean = destination.route in trioTabRoutes

/** True when this navigation goes from one Trio tab to another. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTrioTabSwitch(): Boolean =
    initialState.isTrioTab() && targetState.isTrioTab()

/**
 * The screen that is coming in when the user switches Trio tabs, or null for every other
 * navigation, so the caller can use its normal transition.
 *
 * A tab switch is a simple crossfade, with no scale or slide: tabs are side by side, not one on top
 * of the other. Each tab draws its own copy of the bottom bar in the same place, so in a crossfade
 * the bar stays where it is and only the selected tab changes. Used for a forward switch, a switch
 * back to the overview (which pops the back stack), and the back gesture to the overview, where the
 * gesture runs the same crossfade in reverse.
 */
fun AnimatedContentTransitionScope<NavBackStackEntry>.trioTabEnterTransition(): EnterTransition? =
    if (isTrioTabSwitch()) fadeIn(tween(TabCrossfadeMillis, easing = LinearEasing)) else null

/** The screen that is going out when the user switches Trio tabs. See [trioTabEnterTransition]. */
fun AnimatedContentTransitionScope<NavBackStackEntry>.trioTabExitTransition(): ExitTransition? =
    if (isTrioTabSwitch()) fadeOut(tween(TabCrossfadeMillis, easing = LinearEasing)) else null
