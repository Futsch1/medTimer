package com.futsch1.medtimer.core.ui.component

import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Test
import kotlin.test.assertEquals

class DockedPickerPositionProviderTest {

    private val provider = DockedPickerPositionProvider(gap = 4, margin = 8)
    private val window = IntSize(1000, 2000)
    private val picker = IntSize(400, 600)

    private fun position(anchor: IntRect, popup: IntSize = picker, direction: LayoutDirection = LayoutDirection.Ltr) =
        provider.calculatePosition(anchor, window, direction, popup)

    @Test
    fun `the picker shows below its field when it fits there`() {
        assertEquals(IntOffset(100, 364), position(IntRect(left = 100, top = 300, right = 500, bottom = 360)))
    }

    @Test
    fun `the picker shows above its field when only the space above fits`() {
        assertEquals(IntOffset(100, 896), position(IntRect(left = 100, top = 1500, right = 500, bottom = 1560)))
    }

    @Test
    fun `the picker keeps the margin to the bottom edge when neither side fits`() {
        assertEquals(IntOffset(100, 292), position(IntRect(left = 100, top = 500, right = 500, bottom = 560), popup = IntSize(400, 1700)))
    }

    @Test
    fun `the picker stays inside the window at the end edge`() {
        assertEquals(IntOffset(592, 364), position(IntRect(left = 800, top = 300, right = 990, bottom = 360)))
    }

    @Test
    fun `in a right-to-left layout the picker aligns with the right edge of its field`() {
        assertEquals(IntOffset(500, 364), position(IntRect(left = 500, top = 300, right = 900, bottom = 360), direction = LayoutDirection.Rtl))
    }

    @Test
    fun `in a dialog window the picker measures the space in the coordinates of the dialog`() {
        // The dialog window starts 500 px below the screen top, so the screen bottom is at 1500 in the dialog.
        val inDialog = DockedPickerPositionProvider(gap = 4, margin = 8, visibleBounds = { IntRect(left = -100, top = -500, right = 900, bottom = 1500) })

        val position = inDialog.calculatePosition(IntRect(left = 100, top = 1000, right = 500, bottom = 1060), window, LayoutDirection.Ltr, picker)

        assertEquals(IntOffset(100, 396), position)
    }

    @Test
    fun `a picker below its field scales from its top edge under the field`() {
        assertEquals(TransformOrigin(0.5f, 0f), transformOrigin(IntRect(100, 300, 300, 360), IntRect(0, 364, 400, 964)))
    }

    @Test
    fun `a picker above its field scales from its bottom edge`() {
        assertEquals(TransformOrigin(0.25f, 1f), transformOrigin(IntRect(0, 1500, 200, 1560), IntRect(0, 896, 400, 1496)))
    }
}
