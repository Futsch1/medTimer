package com.futsch1.medtimer.feature.ui.medicine

import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.AnnotatedString
import androidx.test.core.app.ApplicationProvider
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class EditDoseFieldTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `editing a reminder shows its unit separately and submits only the number`() {
        var saved: String? = null
        compose.setContent {
            MedTimerTheme {
                EditTextButton(
                    label = "Dose",
                    value = "45 mg",
                    inputValue = "45",
                    unit = "mg",
                    onConfirm = { saved = it },
                )
            }
        }

        compose.onNodeWithText("45 mg").performClick()
        val field = compose.onNodeWithTag(EditMedicineTestTags.EDIT_VALUE_INPUT)
        field.assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("45")))
        field.performTextReplacement("2 pills")
        field.assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("45")))
        field.performTextReplacement("90")

        val context = ApplicationProvider.getApplicationContext<Context>()
        compose.onNodeWithText(context.getString(R.string.ok)).performClick()
        compose.runOnIdle { assertEquals("90", saved) }
    }
}
