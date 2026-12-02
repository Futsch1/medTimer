package com.futsch1.medtimer.feature.ui.helpers

import android.widget.EditText
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class DecimalQuantityInputTest {
    @Test
    fun `pasting a dose with a unit leaves the number unchanged`() {
        val input = EditText(ApplicationProvider.getApplicationContext()).apply {
            useDecimalInput()
            setText("2")
        }

        input.text.replace(0, input.length(), "90 mg")
        assertEquals("2", input.text.toString())
        input.text.replace(0, input.length(), "2.5")
        assertEquals("2.5", input.text.toString())
    }
}
