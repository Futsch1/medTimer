package com.futsch1.medtimer.core.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.core.ui.preview.CoverageExcludedGenerated
import com.futsch1.medtimer.core.ui.preview.MedTimerPreview
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme

/**
 * A read-only text field that opens an editor for [value] on a tap: a picker, a docked picker or a text dialog.
 * Only that editor, or an action that [onLongClick] offers, changes [value].
 * A trailing pencil marks the field as editable.
 * [leadingIcon] names the kind of value.
 * [onLongClick], described by [onLongClickLabel] for accessibility services, runs on a long press.
 * It gets the anchor for a text toolbar, in root coordinates: the line of [value], at the horizontal center of the field.
 * [anchoredContent] shows in the layout of the field, so a [DockedPickerPopup] there anchors to the field.
 */
@Composable
fun EditValueField(
    value: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes leadingIcon: Int? = null,
    onLongClick: ((anchor: Rect) -> Unit)? = null,
    onLongClickLabel: String? = null,
    anchoredContent: @Composable () -> Unit = {},
) {
    val anchor = remember { ToolbarAnchor() }
    val lineHeight = with(LocalDensity.current) { MaterialTheme.typography.bodyLarge.lineHeight.toPx() }
    Box(modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(label) },
            leadingIcon = leadingIcon?.let { { FieldIcon(it) } },
            trailingIcon = { FieldIcon(R.drawable.pencil) },
        )
        // A read-only text field still takes focus and consumes taps, so an overlay gets the click.
        // The overlay covers only the outline, so the press and hover states match the outline shape.
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(top = labelCutoutPadding())
                .clip(OutlinedTextFieldDefaults.shape)
                .onGloballyPositioned { anchor.coordinates = it }
                .combinedClickable(
                    role = Role.Button,
                    onClickLabel = label,
                    onLongClick = onLongClick?.let { { it(anchor.rect(lineHeight)) } },
                    onLongClickLabel = onLongClickLabel,
                    onClick = onClick,
                ),
        )
        anchoredContent()
    }
}

private class ToolbarAnchor {
    var coordinates: LayoutCoordinates? = null

    // A zero-width rect of lineHeight at the center of the outline, where the single-line value sits.
    fun rect(lineHeight: Float): Rect {
        val coordinates = coordinates?.takeIf { it.isAttached } ?: return Rect.Zero
        val center = Offset(coordinates.size.width / 2f, coordinates.size.height / 2f)
        return Rect(
            coordinates.localToRoot(center.copy(y = center.y - lineHeight / 2)),
            coordinates.localToRoot(center.copy(y = center.y + lineHeight / 2)),
        )
    }
}

@Composable
private fun FieldIcon(@DrawableRes icon: Int) {
    Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(FIELD_ICON_SIZE))
}

// Bootstrap icons fill their whole frame, so the field draws them below the Material 3 icon size of 24dp.
private val FIELD_ICON_SIZE = 20.dp

/**
 * The space above the outline of an [OutlinedTextField] with a label.
 * The floating label sits in this space.
 * Material 3 uses half the line height of the bodySmall text style.
 */
@Composable
private fun labelCutoutPadding(): Dp =
    with(LocalDensity.current) { MaterialTheme.typography.bodySmall.lineHeight.toDp() / 2 }

@CoverageExcludedGenerated
@MedTimerPreview
@Composable
private fun EditValueFieldPreview() {
    MedTimerTheme {
        Surface {
            Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EditValueField(value = "08:05", label = "Time", onClick = {}, leadingIcon = R.drawable.clock)
                EditValueField(value = "1/8/2026", label = "Date", onClick = {}, leadingIcon = R.drawable.calendar3)
                EditValueField(value = "1 tablet", label = "Dosage", onClick = {})
            }
        }
    }
}
