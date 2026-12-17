package com.futsch1.medtimer.robots

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.espresso.Espresso.pressBack
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.core.ui.component.SaveChangesTestTags
import com.futsch1.medtimer.feature.ui.event.EditEventTestTags
import com.futsch1.medtimer.feature.ui.overview.MedicineDetailsTestTags
import java.time.Instant
import java.time.ZoneId

/**
 * The editor behind an Overview event: its name, amount, timestamps, state and notes.
 * A phone shows the editor as a full-screen dialog with a close icon, a tablet as a basic dialog with Cancel.
 */
class EventEditorRobot(
    private val ui: ComposeUi,
    private val overview: OverviewRobot,
    private val pickers: ComposePickers,
) {
    private val editor get() = ui.scope(EditEventTestTags.DIALOG)
    private val reminded get() = editor.scope(EditEventTestTags.REMINDED)
    private val taken get() = editor.scope(EditEventTestTags.TAKEN)
    private val saveChanges get() = ui.scope(EditEventTestTags.SAVE_CHANGES)
    private val details get() = ui.scope(MedicineDetailsTestTags.DIALOG)

    /**
     * Opens the event at [index] from the Overview, runs [block] and returns to the Overview.
     * The editor closes with Save, the medicine details with Close.
     */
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

    /** Opens the event at [index], runs [block] and leaves the editor open. */
    fun openEvent(index: Int, block: EventEditorRobot.() -> Unit = {}) {
        overview.clickEvent(index)
        editor.awaitSelfExists()
        block()
    }

    fun assertName(expected: String) =
        assertShown(editor, hasTestTag(EditEventTestTags.NAME) and hasText(expected, substring = true))

    fun assertNameDoesNotContain(text: String) =
        editor.assertAbsent(hasTestTag(EditEventTestTags.NAME) and hasText(text, substring = true))

    fun assertAmount(expected: String) =
        assertShown(editor, hasTestTag(EditEventTestTags.AMOUNT) and hasText(expected, substring = true))

    fun assertNotes(expected: String) =
        assertShown(editor, hasTestTag(EditEventTestTags.NOTES) and hasText(expected, substring = true))

    /** For events that open the read-only medicine details instead of the editor. */
    fun assertMedicineNotes(expected: String) = assertMedicineDetails(expected)

    fun assertMedicineDetails(expected: String) {
        details.awaitSelfExists()
        details.assertDisplayed(hasText(expected, substring = true))
    }

    fun assertRemindedAt(time: String, date: String) = assertTimestamp(reminded, time, date)

    fun assertTakenAt(time: String, date: String) = assertTimestamp(taken, time, date)

    fun markTaken() = editor.click(hasTestTag(EditEventTestTags.STATUS_TAKEN))

    fun markSkipped() = editor.click(hasTestTag(EditEventTestTags.STATUS_SKIPPED))

    fun setAmount(text: String) = setText(EditEventTestTags.AMOUNT, text)

    fun setNotes(text: String) = setText(EditEventTestTags.NOTES, text)

    fun setRemindedAt(at: Instant) = setTimestamp(reminded, at)

    fun setTakenAt(at: Instant) = setTimestamp(taken, at)

    fun save() = clickButton(editor, hasTestTag(EditEventTestTags.SAVE))

    /**
     * Leaves the editor without saving the edits.
     * The basic dialog discards them with Cancel.
     * The full-screen dialog has a close icon instead, which asks about unsaved edits first.
     */
    fun cancel() {
        val cancelButton = hasTestTag(EditEventTestTags.CANCEL)
        if (editor.exists(cancelButton)) {
            clickButton(editor, cancelButton)
            return
        }
        editor.click(hasContentDescription(ui.getString(R.string.close)) and hasClickAction())
        if (saveChanges.selfExists()) {
            discardFromPrompt()
        }
        editor.awaitGone()
    }

    /**
     * Presses back in the editor. With edits, the editor asks whether to save them.
     * An open keyboard takes the first back press, so the keyboard closes first.
     */
    fun pressBackInEditor() {
        editor.awaitSelfExists()
        closeSoftKeyboard()
        pressBack()
    }

    fun assertAsksToSave() = saveChanges.awaitSelfExists()

    fun saveFromPrompt() = clickButton(saveChanges, hasTestTag(SaveChangesTestTags.SAVE))

    fun discardFromPrompt() = clickButton(saveChanges, hasTestTag(SaveChangesTestTags.DISCARD))

    fun assertEditorClosed() {
        editor.awaitGone()
        saveChanges.awaitGone()
    }

    private fun setText(tag: String, text: String) {
        scrollIntoView(editor, hasTestTag(tag)).performTextReplacement(text)
        editor.settle()
    }

    private fun assertTimestamp(section: UiScope, time: String, date: String) {
        assertShown(section.scope(EditEventTestTags.TIME), hasText(time, substring = true))
        assertShown(section.scope(EditEventTestTags.DATE), hasText(date, substring = true))
    }

    private fun setTimestamp(section: UiScope, at: Instant) {
        val dateTime = at.atZone(ZoneId.systemDefault())
        clickShown(section, hasTestTag(EditEventTestTags.TIME))
        pickers.pickTime(dateTime.toLocalTime())
        clickShown(section, hasTestTag(EditEventTestTags.DATE))
        pickers.pickDate(dateTime.toLocalDate())
    }

    /** The dialog scrolls, so a field below the fold comes into view first. */
    private fun scrollIntoView(scope: UiScope, matcher: SemanticsMatcher): SemanticsNodeInteraction {
        scope.awaitExists(matcher)
        return scope.node(matcher).performScrollTo()
    }

    private fun assertShown(scope: UiScope, matcher: SemanticsMatcher) {
        scrollIntoView(scope, matcher)
        scope.assertDisplayed(matcher)
    }

    private fun clickShown(scope: UiScope, matcher: SemanticsMatcher) {
        scrollIntoView(scope, matcher)
        scope.click(matcher)
    }

    private fun clickButton(scope: UiScope, button: SemanticsMatcher) {
        scope.click(button)
        scope.awaitGone()
    }

    private fun close() {
        if (editor.selfExists()) {
            save()
        } else {
            clickButton(details, hasText(ui.getString(R.string.close)) and hasClickAction())
        }
    }
}
