package com.futsch1.medtimer.robots

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.test.espresso.Espresso.pressBack
import com.adevinta.android.barista.assertion.BaristaVisibilityAssertions.assertContains
import com.adevinta.android.barista.assertion.BaristaVisibilityAssertions.assertNotContains
import com.adevinta.android.barista.interaction.BaristaClickInteractions.clickOn
import com.adevinta.android.barista.interaction.BaristaEditTextInteractions.writeTo
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.feature.ui.overview.MedicineDetailsTestTags

/** The editor behind an Overview event: its name, amount, timestamps, state and notes. */
class EventEditorRobot(
    private val ui: ComposeUi,
    private val overview: OverviewRobot,
) {
    private val details get() = ui.scope(MedicineDetailsTestTags.DIALOG)

    /** Opens the event at [index] from the Overview, runs [block] and returns to the Overview. */
    fun forEvent(index: Int, block: EventEditorRobot.() -> Unit) {
        overview.clickEvent(index)
        block()
        close()
    }

    /** Opens the event whose text contains [substring], runs [block] and returns to the Overview. */
    fun forEventContaining(substring: String, block: EventEditorRobot.() -> Unit) {
        overview.clickEventContaining(substring)
        block()
        close()
    }

    fun assertName(expected: String) = assertContains(NAME, expected)

    fun assertNameDoesNotContain(text: String) = assertNotContains(NAME, text)

    fun assertAmount(expected: String) = assertContains(AMOUNT, expected)

    fun assertNotes(expected: String) = assertContains(NOTES, expected)

    /** For events that open the read-only medicine details instead of the editor. */
    fun assertMedicineNotes(expected: String) = assertMedicineDetails(expected)

    fun assertMedicineDetails(expected: String) {
        details.awaitSelfExists()
        details.assertDisplayed(hasText(expected, substring = true))
    }

    fun assertRemindedAt(time: String, date: String) {
        assertContains(REMINDED_TIME, time)
        assertContains(REMINDED_DATE, date)
    }

    fun assertTakenAt(time: String, date: String) {
        assertContains(TAKEN_TIME, time)
        assertContains(TAKEN_DATE, date)
    }

    fun markTaken() = clickOn(com.futsch1.medtimer.feature.ui.R.id.takenToggleButton)

    fun markSkipped() = clickOn(com.futsch1.medtimer.feature.ui.R.id.skippedToggleButton)

    fun setAmount(text: String) = writeTo(AMOUNT, text)

    fun setNotes(text: String) = writeTo(NOTES, text)

    fun setRemindedAt(time: String, date: String) {
        writeTo(REMINDED_TIME, time)
        writeTo(REMINDED_DATE, date)
    }

    fun setTakenAt(time: String, date: String) {
        writeTo(TAKEN_TIME, time)
        writeTo(TAKEN_DATE, date)
    }

    /**
     * The medicine details are a Compose dialog with a close button.
     * The editor is a bottom sheet.
     */
    private fun close() {
        if (details.selfExists()) {
            details.click(hasText(ui.getString(R.string.close)) and hasClickAction())
            details.awaitGone()
        } else {
            pressBack()
        }
    }

    private companion object {
        val NAME = com.futsch1.medtimer.feature.ui.R.id.editEventName
        val AMOUNT = com.futsch1.medtimer.feature.ui.R.id.editEventAmount
        val NOTES = com.futsch1.medtimer.feature.ui.R.id.editEventNotes
        val REMINDED_TIME = com.futsch1.medtimer.feature.ui.R.id.editEventRemindedTimestamp
        val REMINDED_DATE = com.futsch1.medtimer.feature.ui.R.id.editEventRemindedDate
        val TAKEN_TIME = com.futsch1.medtimer.feature.ui.R.id.editEventTakenTimestamp
        val TAKEN_DATE = com.futsch1.medtimer.feature.ui.R.id.editEventTakenDate
    }
}
