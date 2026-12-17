package com.futsch1.medtimer.core.ui.component

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.window.core.layout.WindowSizeClass.Companion.HEIGHT_DP_MEDIUM_LOWER_BOUND
import androidx.window.core.layout.WindowSizeClass.Companion.WIDTH_DP_MEDIUM_LOWER_BOUND
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.core.ui.preview.CoverageExcludedGenerated
import com.futsch1.medtimer.core.ui.preview.MedTimerPreview
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme

/**
 * Whether a dialog with a form uses the full-screen variant instead of the basic one.
 * Material 3 uses full-screen dialogs in windows of compact width only.
 * A window of compact height, such as a phone in landscape, also uses the full-screen variant,
 * so a phone keeps one variant in the two orientations.
 * See https://m3.material.io/components/dialogs/guidelines, section "Adaptive design".
 */
fun WindowAdaptiveInfo.prefersFullScreenDialog(): Boolean =
    !windowSizeClass.isWidthAtLeastBreakpoint(WIDTH_DP_MEDIUM_LOWER_BOUND) ||
            !windowSizeClass.isHeightAtLeastBreakpoint(HEIGHT_DP_MEDIUM_LOWER_BOUND)

// The width of a Material 3 full-screen dialog body is at most the width of a basic dialog.
private val BODY_MAX_WIDTH = 560.dp

// The padding of a Material 3 full-screen dialog body.
private val BODY_HORIZONTAL_PADDING = 24.dp
private val BODY_VERTICAL_PADDING = 8.dp
private val BODY_SPACING = 8.dp

/**
 * A Material 3 full-screen dialog:
 * a top app bar with a close icon, the [title], and the [confirmButton] above a scrolling body.
 *
 * The close icon and the back action call [onDismissRequest].
 * The caller decides whether to close the dialog or to ask about unsaved edits first.
 * Other dialogs, such as pickers or a prompt, can show above this dialog.
 *
 * A [scrollState] from the caller keeps the scroll position while the dialog is out of the composition.
 */
@Composable
fun FullScreenDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        // The content fills the window, and the window insets keep the body clear of the system bars and the keyboard.
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        FullScreenDialogScaffold(
            onClose = onDismissRequest,
            title = title,
            confirmButton = confirmButton,
            scrollState = scrollState,
            modifier = modifier,
            content = content,
        )
    }
}

@Composable
private fun FullScreenDialogScaffold(
    onClose: () -> Unit,
    title: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = title,
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(painterResource(R.drawable.x_lg), contentDescription = stringResource(R.string.close))
                    }
                },
                actions = { confirmButton() },
                scrollBehavior = scrollBehavior,
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        // A body holds form fields, so it uses the bodyLarge style, as ScrollableAlertDialog does.
        ProvideTextStyle(MaterialTheme.typography.bodyLarge) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .consumeWindowInsets(padding)
                    .verticalScroll(scrollState)
                    .padding(horizontal = BODY_HORIZONTAL_PADDING, vertical = BODY_VERTICAL_PADDING),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = BODY_MAX_WIDTH)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(BODY_SPACING),
                    content = content,
                )
            }
        }
    }
}

/** A preview cannot show the dialog window, so it shows the dialog layout. */
@CoverageExcludedGenerated
@MedTimerPreview
@Composable
private fun FullScreenDialogScaffoldPreview() {
    MedTimerTheme {
        FullScreenDialogScaffold(
            onClose = {},
            title = { Text("Edit event") },
            confirmButton = { TextButton(onClick = {}) { Text("Save") } },
            scrollState = rememberScrollState(),
        ) {
            Text("Vitamin X 500 mg")
            Text("Take with water after breakfast.")
        }
    }
}
