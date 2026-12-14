package com.futsch1.medtimer.feature.ui.medicine.dialogs

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class AddMedicineDialogTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val confirmed = mutableListOf<String>()
    private var dismissed = 0

    private fun show() {
        composeTestRule.setContent {
            MedTimerTheme {
                AddMedicineDialog(
                    onConfirm = { confirmed += it },
                    onDismissRequest = { dismissed++ })
            }
        }
    }

    @Test
    fun `a blank name cannot be confirmed`() {
        show()
        composeTestRule.onNodeWithText("OK").assertIsNotEnabled()

        composeTestRule.onNodeWithTag(AddMedicineTestTags.NAME_FIELD).performTextInput("   ")
        composeTestRule.onNodeWithText("OK").assertIsNotEnabled()
        composeTestRule.onNodeWithTag(AddMedicineTestTags.NAME_FIELD).performImeAction()

        assertEquals(emptyList(), confirmed)
    }

    @Test
    fun `OK confirms the trimmed name`() {
        show()
        composeTestRule.onNodeWithTag(AddMedicineTestTags.NAME_FIELD)
            .performTextInput("  Vitamin X 500 mg ")

        composeTestRule.onNodeWithText("OK").assertIsEnabled().performClick()

        assertEquals(listOf("Vitamin X 500 mg"), confirmed)
    }

    @Test
    fun `the keyboard's done action confirms the name`() {
        show()
        composeTestRule.onNodeWithTag(AddMedicineTestTags.NAME_FIELD).performTextInput("Medicine A")

        composeTestRule.onNodeWithTag(AddMedicineTestTags.NAME_FIELD).performImeAction()

        assertEquals(listOf("Medicine A"), confirmed)
    }

    @Test
    fun `cancel dismisses without confirming`() {
        show()

        composeTestRule.onNodeWithText("Cancel").performClick()

        assertEquals(1, dismissed)
        assertEquals(emptyList(), confirmed)
    }
}
