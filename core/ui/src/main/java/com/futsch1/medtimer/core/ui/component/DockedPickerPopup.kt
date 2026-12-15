package com.futsch1.medtimer.core.ui.component

import android.graphics.Rect
import android.view.View
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.futsch1.medtimer.core.ui.R

private val DOCKED_PICKER_GAP = 4.dp

// The least space between a docked picker and the window edges.
private val DOCKED_PICKER_WINDOW_MARGIN = 8.dp

// Material 3 elevation level 3.
private val DOCKED_PICKER_ELEVATION = 6.dp

// The docked picker opens from and closes to the scale of a closed Material 3 menu.
private const val CLOSED_SCALE = 0.8f

/**
 * The container of a picker anchored to its field, as the Material 3 docked date picker.
 * Call it inside the layout of the field:
 * the picker shows below the field, or above the field when only the space above fits.
 * The back action and a tap outside the picker call [onDismissRequest].
 *
 * The picker scales and fades in from its field when [expanded] turns true, and out when it turns false.
 * Also call this composable with [expanded] false, so that the closing animation can run.
 * [content] leaves the composition after the closing animation, so its state starts fresh on the next opening.
 */
@Composable
fun DockedPickerPopup(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val expandedState = remember { MutableTransitionState(false) }
    expandedState.targetState = expanded
    if (!expandedState.currentState && !expandedState.targetState) return

    val density = LocalDensity.current
    val view = LocalView.current
    var transformOrigin by remember { mutableStateOf(TransformOrigin(0f, 0f)) }
    val positionProvider = remember(density, view) {
        with(density) {
            DockedPickerPositionProvider(
                gap = DOCKED_PICKER_GAP.roundToPx(),
                margin = DOCKED_PICKER_WINDOW_MARGIN.roundToPx(),
                visibleBounds = { view.visibleBoundsInWindow() },
                onTransformOriginChange = { transformOrigin = it },
            )
        }
    }
    // A focusable popup gets the keyboard input of the picker and the back action.
    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true),
    ) {
        val transition = rememberTransition(expandedState, label = "DockedPicker")
        val scaleSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
        val alphaSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
        val scale by transition.animateFloat(transitionSpec = { scaleSpec }) { if (it) 1f else CLOSED_SCALE }
        val alpha by transition.animateFloat(transitionSpec = { alphaSpec }) { if (it) 1f else 0f }
        Surface(
            modifier = modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
                this.transformOrigin = transformOrigin
            },
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = DOCKED_PICKER_ELEVATION,
            content = content,
        )
    }
}

/** The actions of a docked picker: [modeToggle] at the start, Cancel and [confirmButton] at the end. */
@Composable
internal fun DockedPickerActions(
    modeToggle: @Composable () -> Unit,
    onCancel: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        modeToggle()
        Spacer(modifier = Modifier.weight(1f))
        PickerCancelButton(onCancel)
        confirmButton()
    }
}

@Composable
internal fun PickerCancelButton(onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text(stringResource(R.string.cancel)) }
}

/**
 * The visible part of the screen, in the coordinates of the window of this view.
 * A dialog window can sit anywhere on the screen, so screen coordinates do not match the anchor bounds of a popup.
 */
private fun View.visibleBoundsInWindow(): IntRect {
    val frame = Rect()
    getWindowVisibleDisplayFrame(frame)
    val windowOrigin = IntArray(2)
    rootView.getLocationOnScreen(windowOrigin)
    return IntRect(frame.left, frame.top, frame.right, frame.bottom).translate(
        -windowOrigin[0],
        -windowOrigin[1]
    )
}

/**
 * Places a popup [gap] pixels below its anchor, or above the anchor when only the space above fits the popup.
 * When neither side fits, the popup keeps [margin] pixels to the bottom edge of the visible bounds, or to their top edge.
 * The popup aligns with the start edge of the anchor and stays [margin] pixels inside the visible bounds.
 *
 * [visibleBounds] is in the coordinates of the anchor window.
 * Compose gives a popup only the size of the visible screen, which is wrong for an anchor in a dialog window.
 * Without [visibleBounds], the visible bounds start at the window origin.
 * [onTransformOriginChange] gets the edge of the popup next to the anchor, where the popup scales from.
 */
internal class DockedPickerPositionProvider(
    private val gap: Int,
    private val margin: Int,
    private val visibleBounds: (() -> IntRect)? = null,
    private val onTransformOriginChange: (TransformOrigin) -> Unit = {},
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val bounds = visibleBounds?.invoke() ?: IntRect(IntOffset.Zero, windowSize)
        val start =
            if (layoutDirection == LayoutDirection.Ltr) anchorBounds.left else anchorBounds.right - popupContentSize.width
        val x = start.coerceAtMost(bounds.right - popupContentSize.width - margin)
            .coerceAtLeast(bounds.left + margin)
        val below = anchorBounds.bottom + gap
        val above = anchorBounds.top - gap - popupContentSize.height
        val y = when {
            below + popupContentSize.height <= bounds.bottom - margin -> below
            above >= bounds.top + margin -> above
            else -> (bounds.bottom - popupContentSize.height - margin).coerceAtLeast(bounds.top + margin)
        }
        onTransformOriginChange(
            transformOrigin(
                anchorBounds,
                IntRect(IntOffset(x, y), popupContentSize)
            )
        )
        return IntOffset(x, y)
    }
}

/** The center of the overlap of the popup and the anchor on each axis, or the popup edge nearest to the anchor. */
internal fun transformOrigin(anchor: IntRect, popup: IntRect): TransformOrigin {
    fun pivot(anchorStart: Int, anchorEnd: Int, popupStart: Int, popupEnd: Int): Float = when {
        popupStart >= anchorEnd -> 0f
        popupEnd <= anchorStart -> 1f
        popupEnd == popupStart -> 0f
        else -> ((maxOf(anchorStart, popupStart) + minOf(
            anchorEnd,
            popupEnd
        )) / 2 - popupStart).toFloat() / (popupEnd - popupStart)
    }
    return TransformOrigin(
        pivotFractionX = pivot(anchor.left, anchor.right, popup.left, popup.right),
        pivotFractionY = pivot(anchor.top, anchor.bottom, popup.top, popup.bottom),
    )
}
