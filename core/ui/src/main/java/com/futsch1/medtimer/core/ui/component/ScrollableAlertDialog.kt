package com.futsch1.medtimer.core.ui.component

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass.Companion.HEIGHT_DP_MEDIUM_LOWER_BOUND
import com.futsch1.medtimer.core.ui.preview.CoverageExcludedGenerated
import com.futsch1.medtimer.core.ui.preview.MedTimerPreview
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme

/**
 * An [AlertDialog] with a scrollable body.
 * The buttons stay visible while the body scrolls.
 *
 * The back action and a tap outside the dialog call [onDismissRequest].
 * With an [icon], AlertDialog centers the title below the icon.
 * In a window of compact height, such as a phone in landscape,
 * the dialog shows no icon, so the body gets more height.
 *
 * A [scrollState] from the caller keeps the scroll position while the dialog is out of the composition.
 */
@Composable
fun ScrollableAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    windowAdaptiveInfo: WindowAdaptiveInfo = currentWindowAdaptiveInfoV2(),
    scrollState: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val compactHeight =
        !windowAdaptiveInfo.windowSizeClass.isHeightAtLeastBreakpoint(HEIGHT_DP_MEDIUM_LOWER_BOUND)
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = modifier,
        dismissButton = dismissButton,
        icon = icon.takeUnless { compactHeight },
        title = title,
        text = { ScrollableBody(scrollState, content) },
    )
}

/**
 * AlertDialog keeps the buttons visible below the text slot.
 * Only this body scrolls.
 */
@Composable
private fun ScrollableBody(scrollState: ScrollState, content: @Composable ColumnScope.() -> Unit) {
    // The text slot uses the supporting-text style.
    // A body can hold form fields, so the body uses the bodyLarge style.
    ProvideTextStyle(MaterialTheme.typography.bodyLarge) {
        Column(
            modifier = Modifier.verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

@CoverageExcludedGenerated
@MedTimerPreview
@Composable
private fun ScrollableBodyPreview() {
    MedTimerTheme {
        Surface {
            ScrollableBody(rememberScrollState()) {
                Text("Vitamin X 500 mg, 20 pills left")
                Text("Take with water after breakfast.")
            }
        }
    }
}
