package com.futsch1.medtimer.feature.ui.overview

import android.content.Context
import androidx.compose.material3.adaptive.Posture
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.window.core.layout.WindowSizeClass.Companion.BREAKPOINTS_V2
import androidx.window.core.layout.computeWindowSizeClass
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.repository.ReminderEventRepository
import com.futsch1.medtimer.core.ui.component.PickerTestTags
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import com.futsch1.medtimer.feature.ui.event.EditEventDialog
import com.futsch1.medtimer.feature.ui.event.EditEventDialogViewModel
import com.futsch1.medtimer.feature.ui.event.EditEventTestTags
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import kotlin.test.assertEquals
import com.futsch1.medtimer.core.ui.R as CoreUiR

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class EditEventDialogTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var dismissed = 0

    private fun show(widthDp: Float, heightDp: Float) {
        val repository: ReminderEventRepository = mock()
        whenever(repository.getFlow(EVENT.reminderEventId)).thenReturn(flowOf(EVENT))
        val viewModel = EditEventDialogViewModel(
            EVENT.reminderEventId,
            repository,
            mock(),
            mock(),
            CoroutineScope(Dispatchers.Unconfined),
            Dispatchers.Main,
        )
        composeTestRule.setContent {
            MedTimerTheme {
                EditEventDialog(
                    reminderEventId = EVENT.reminderEventId,
                    onDismissRequest = { dismissed++ },
                    windowAdaptiveInfo = WindowAdaptiveInfo(
                        BREAKPOINTS_V2.computeWindowSizeClass(
                            widthDp = widthDp,
                            heightDp = heightDp
                        ), Posture()
                    ),
                    viewModel = viewModel,
                )
            }
        }
        composeTestRule.onNodeWithTag(EditEventTestTags.DIALOG).assertExists()
    }

    private fun string(id: Int) = context.getString(id)

    private fun clickFirstTimeField() =
        composeTestRule.onAllNodesWithTag(EditEventTestTags.TIME).onFirst().performClick()

    @Test
    fun `a phone shows the full-screen editor with a close icon and no Cancel`() {
        show(widthDp = 411f, heightDp = 891f)

        composeTestRule.onNodeWithContentDescription(string(CoreUiR.string.close)).assertIsDisplayed()
        composeTestRule.onNodeWithTag(EditEventTestTags.CANCEL).assertDoesNotExist()
    }

    @Test
    fun `a phone in landscape also shows the full-screen editor`() {
        show(widthDp = 891f, heightDp = 411f)

        composeTestRule.onNodeWithContentDescription(string(CoreUiR.string.close)).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp")
    fun `a tablet shows the basic editor with Cancel`() {
        show(widthDp = 800f, heightDp = 1280f)

        composeTestRule.onNodeWithTag(EditEventTestTags.CANCEL).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(string(CoreUiR.string.close)).assertDoesNotExist()
    }

    @Test
    fun `the close icon closes the full-screen editor without edits`() {
        show(widthDp = 411f, heightDp = 891f)

        composeTestRule.onNodeWithContentDescription(string(CoreUiR.string.close)).performClick()

        assertEquals(1, dismissed)
    }

    @Test
    fun `the close icon asks to save edits above the full-screen editor`() {
        show(widthDp = 411f, heightDp = 891f)
        composeTestRule.onNodeWithTag(EditEventTestTags.NOTES).performTextReplacement("After breakfast")

        composeTestRule.onNodeWithContentDescription(string(CoreUiR.string.close)).performClick()

        composeTestRule.onNodeWithTag(EditEventTestTags.SAVE_CHANGES).assertIsDisplayed()
        composeTestRule.onNodeWithTag(EditEventTestTags.DIALOG).assertExists()
        assertEquals(0, dismissed)
    }

    @Test
    fun `a picker shows above the full-screen editor`() {
        show(widthDp = 411f, heightDp = 891f)

        clickFirstTimeField()

        composeTestRule.onNodeWithTag(PickerTestTags.TIME_PICKER).assertIsDisplayed()
        composeTestRule.onNodeWithTag(EditEventTestTags.DIALOG).assertExists()
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp")
    fun `a time picker docks to its field in the basic editor`() {
        show(widthDp = 800f, heightDp = 1280f)

        clickFirstTimeField()

        composeTestRule.onNodeWithTag(PickerTestTags.TIME_PICKER).assertIsDisplayed()
        composeTestRule.onNodeWithTag(EditEventTestTags.DIALOG).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp")
    fun `a date picker docks to its field in the basic editor`() {
        show(widthDp = 800f, heightDp = 1280f)

        composeTestRule.onAllNodesWithTag(EditEventTestTags.DATE).onFirst().performClick()

        composeTestRule.onNodeWithTag(PickerTestTags.DATE_PICKER).assertIsDisplayed()
        composeTestRule.onNodeWithTag(EditEventTestTags.DIALOG).assertIsDisplayed()
    }

    @Test
    fun `a date picker shows above the full-screen editor`() {
        show(widthDp = 411f, heightDp = 891f)

        composeTestRule.onAllNodesWithTag(EditEventTestTags.DATE).onFirst().performClick()

        composeTestRule.onNodeWithTag(PickerTestTags.DATE_PICKER).assertIsDisplayed()
        composeTestRule.onNodeWithTag(EditEventTestTags.DIALOG).assertExists()
    }

    private companion object {
        val EVENT: ReminderEvent = ReminderEvent.default().copy(
            reminderEventId = 7,
            medicineName = "Vitamin X 500 mg",
            amount = "1 tablet",
            status = ReminderEvent.ReminderStatus.TAKEN,
            remindedTimestamp = Instant.ofEpochSecond(1_790_000_000L),
            processedTimestamp = Instant.ofEpochSecond(1_790_000_300L),
        )
    }
}
