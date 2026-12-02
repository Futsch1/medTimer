package com.futsch1.medtimer

import android.graphics.Rect
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidViewBinding
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.fragment.NavHostFragment
import androidx.window.core.layout.WindowSizeClass.Companion.WIDTH_DP_MEDIUM_LOWER_BOUND
import com.futsch1.medtimer.databinding.ContentMainBinding
import com.futsch1.medtimer.core.ui.R as CoreUiR
import com.futsch1.medtimer.feature.ui.R as FeatureUiR

/**
 * Brings the focused View back into view once the content has shrunk above the keyboard. Below API 30 the
 * keyboard insets arrive in one step, and a NestedScrollView then keeps a scroll position that leaves the
 * focused field underneath the keyboard. From API 30 on it already stays in view; this is then a no-op.
 */
@Composable
private fun KeepFocusedViewAboveKeyboard() {
    val view = LocalView.current
    val imeVisible = WindowInsets.isImeVisible
    LaunchedEffect(imeVisible) {
        if (imeVisible) {
            // Wait for the layout that applies the keyboard padding.
            withFrameNanos {}
            view.rootView.findFocus()?.let { it.requestRectangleOnScreen(Rect(0, 0, it.width, it.height)) }
        }
    }
}

/**
 * The nav items are the only selectors with no container to scope them to: NavigationSuiteScaffold
 * exposes no modifier for the bar or rail itself, so each item stays addressable by its own tag.
 */
object NavTestTags {
    const val OVERVIEW = "nav_overview"
    const val MEDICINES = "nav_medicines"
    const val STOCKS = "nav_stocks"
    const val SYMPTOMS = "nav_symptoms"
    const val STATISTICS = "nav_statistics"
}

/**
 * Maps the window to a navigation layout: a side rail once the window is at least Medium width
 * (>= 600dp), a bottom bar below that. This intentionally keys on width only, overriding
 * NavigationSuiteScaffold's default (which falls back to a bottom bar when the height is compact —
 * i.e. a landscape phone — the opposite of what we want here).
 */
fun navSuiteType(windowAdaptiveInfo: WindowAdaptiveInfo): NavigationSuiteType =
    if (windowAdaptiveInfo.windowSizeClass.isWidthAtLeastBreakpoint(WIDTH_DP_MEDIUM_LOWER_BOUND)) {
        NavigationSuiteType.NavigationRail
    } else {
        NavigationSuiteType.NavigationBar
    }

private data class TopLevelNavItem(
    val destinationId: Int,
    val iconRes: Int,
    val labelRes: Int,
    val descriptionRes: Int,
    val testTag: String,
)

// Tab order for the bar and rail. Destination ids come from the nav graph in :feature:ui.
private val NAV_ITEMS = listOf(
    TopLevelNavItem(
        FeatureUiR.id.overviewTab,
        CoreUiR.drawable.calendar_event,
        CoreUiR.string.tab_overview,
        CoreUiR.string.overview_tab_description,
        NavTestTags.OVERVIEW
    ),
    TopLevelNavItem(
        FeatureUiR.id.medicinesTab,
        CoreUiR.drawable.capsule,
        CoreUiR.string.tab_medicine,
        CoreUiR.string.medicines_tab_description,
        NavTestTags.MEDICINES
    ),
    TopLevelNavItem(
        FeatureUiR.id.stocksTab,
        CoreUiR.drawable.box_arrow_in_down,
        CoreUiR.string.tab_stocks,
        CoreUiR.string.stocks_tab_description,
        NavTestTags.STOCKS
    ),
    TopLevelNavItem(
        FeatureUiR.id.symptomsTab,
        CoreUiR.drawable.clipboard_plus,
        CoreUiR.string.symptoms,
        CoreUiR.string.symptoms,
        NavTestTags.SYMPTOMS,
    ),
    TopLevelNavItem(
        FeatureUiR.id.statisticsTab,
        CoreUiR.drawable.bar_chart,
        CoreUiR.string.analysis,
        CoreUiR.string.statistics_tab_description,
        NavTestTags.STATISTICS
    ),
)

private val TOP_LEVEL_IDS = NAV_ITEMS.map { it.destinationId }.toSet()

/** Resolves a destination to a top-level id; child destinations return 0. */
internal fun topLevelDestinationId(destination: NavDestination): Int =
    destination.hierarchy.firstOrNull { it.id in TOP_LEVEL_IDS }?.id ?: 0

/**
 * Top-level navigation as an adaptive bar/rail. Each destination renders its own top app bar, so the
 * shell holds nothing but the Fragment NavHost; [onContentBound] hands it back to the activity for
 * wiring. Selection follows the NavController's current destination.
 */
@Composable
fun AppNavigationScaffold(
    onContentBound: (NavHostFragment) -> Unit,
    onNavItemClick: (NavController, Int) -> Unit,
) {
    var navController by remember { mutableStateOf<NavController?>(null) }
    var currentDestinationId by remember { mutableIntStateOf(0) }

    val navigationSuiteType = navSuiteType(currentWindowAdaptiveInfoV2())

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            NAV_ITEMS.forEach { navItem ->
                item(
                    selected = currentDestinationId == navItem.destinationId,
                    onClick = { navController?.let { onNavItemClick(it, navItem.destinationId) } },
                    icon = {
                        Icon(
                            painterResource(navItem.iconRes),
                            contentDescription = stringResource(navItem.descriptionRes)
                        )
                    },
                    label = { Text(stringResource(navItem.labelRes)) },
                    modifier = Modifier.testTag(navItem.testTag),
                )
            }
        },
        layoutType = navigationSuiteType,
    ) {
        KeepFocusedViewAboveKeyboard()
        // NavigationSuiteScaffold already consumes the space its bar or rail occupies, so padding the
        // full system bars here resolves to exactly the sides the content still has to avoid.
        // The keyboard is included so the Fragment content shrinks above it and scroll containers can
        // bring the focused field into view, rather than leaving it underneath the keyboard.
        Column(Modifier.windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.ime))) {
            AndroidViewBinding(ContentMainBinding::inflate, Modifier.weight(1f)) {
                // The update block runs on every recomposition; set up exactly once.
                if (navController == null) {
                    val fragment = root.getFragment<NavHostFragment>()
                    val controller = fragment.navController
                    controller.addOnDestinationChangedListener { _, destination, _ ->
                        topLevelDestinationId(destination).takeIf { it != 0 }?.let { currentDestinationId = it }
                    }
                    navController = controller
                    onContentBound(fragment)
                }
            }
        }
    }
}
