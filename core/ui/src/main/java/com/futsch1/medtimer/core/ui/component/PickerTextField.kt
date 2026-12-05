package com.futsch1.medtimer.core.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.futsch1.medtimer.core.ui.preview.MedTimerPreview
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme

/**
 * A read-only text field that opens a picker.
 * Only the picker changes [value].
 * [anchoredContent] shows in the layout of the field, so a [DockedPickerPopup] there anchors to the field.
 */
@Composable
fun PickerTextField(
    value: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    anchoredContent: @Composable () -> Unit = {},
) {
    Box(modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(label) },
        )
        // A read-only text field still takes focus and consumes taps, so an overlay gets the click.
        // The overlay covers only the outline, so the press and hover states match the outline shape.
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(top = labelCutoutPadding())
                .clip(OutlinedTextFieldDefaults.shape)
                .clickable(role = Role.Button, onClickLabel = label, onClick = onClick),
        )
        anchoredContent()
    }
}

/**
 * The space above the outline of an [OutlinedTextField] with a label.
 * The floating label sits in this space.
 * Material 3 uses half the line height of the bodySmall text style.
 */
@Composable
private fun labelCutoutPadding(): Dp =
    with(LocalDensity.current) { MaterialTheme.typography.bodySmall.lineHeight.toDp() / 2 }

@MedTimerPreview
@Composable
private fun PickerTextFieldPreview() {
    MedTimerTheme {
        Surface {
            Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PickerTextField(value = "08:05", label = "Time", onClick = {})
                PickerTextField(value = "1/8/2026", label = "Date", onClick = {})
            }
        }
    }
}
