package com.futsch1.medtimer.robots

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.futsch1.medtimer.feature.ui.overview.manualDose.ManualDoseTestTags
import java.time.LocalTime

/** Drives the Compose manual-dose dialog while keeping the test-facing picker vocabulary. */
class ManualDoseRobot(
    private val ui: ComposeUi,
    private val overview: OverviewRobot,
    private val pickers: ComposePickers,
) {
    private val dialog get() = ui.scope(ManualDoseTestTags.DIALOG)
    private val medicineList get() = dialog.scope(ManualDoseTestTags.MEDICINE_LIST)
    private val amountList get() = dialog.scope(ManualDoseTestTags.AMOUNT_LIST)

    /** Opens the dialog and runs [block] on it, for tests that assert what it offers. */
    fun inPicker(block: ManualDoseRobot.() -> Unit) {
        overview.logManualDose()
        dialog.awaitSelfExists()
        block()
    }

    fun log(name: String, amount: String, resetIntervalSummary: String? = null, time: LocalTime? = null) = inPicker {
        selectMedicine(name)
        selectAmount(amount)
        resetIntervalSummary?.let { summary ->
            dialog.click(hasTestTag(ManualDoseTestTags.INTERVAL_RESET_PICKER))
            ui.scope(ManualDoseTestTags.INTERVAL_RESET_MENU).click(hasText(summary))
            dialog.assertDisplayed(hasTestTag(ManualDoseTestTags.INTERVAL_RESET_PICKER) and hasText(summary))
        }
        if (time == null) confirmTime() else {
            openTimePicker()
            pickers.pickTime(time)
        }
        dialog.awaitGone()
    }

    /** Logs a custom medicine dose at the displayed dialog time, leaving the amount blank. */
    fun logCustom(name: String) = inPicker {
        chooseCustom(name)
        enterAmount("")
        dialog.click(hasTestTag(ManualDoseTestTags.LOG_CURRENT_TIME))
        dialog.awaitGone()
    }

    /** Chooses the dialog's Custom medicine action and enters the supplied name. */
    fun chooseCustom(name: String) {
        dialog.click(hasTestTag(ManualDoseTestTags.CUSTOM_BUTTON))
        enterCustomText(name)
        confirmCustomText()
        dialog.awaitSelfExists()
    }

    fun assertBlankCustomMedicineRejected() {
        dialog.click(hasTestTag(ManualDoseTestTags.CUSTOM_BUTTON))
        confirmCustomText()
        ui.scope(ManualDoseTestTags.CUSTOM_ERROR).self().assertIsDisplayed()
        ui.scope(ManualDoseTestTags.CUSTOM_CANCEL).clickSelf()
    }

    fun cancelPicker() = dialog.click(hasTestTag(ManualDoseTestTags.CANCEL))

    fun assertInitialMedicationChoices() {
        dialog.assertDisplayed(hasTestTag(ManualDoseTestTags.CUSTOM_BUTTON) and hasText("Use custom medication"))
        dialog.assertDisplayed(
            hasTestTag(ManualDoseTestTags.EXISTING_MEDICINE_BUTTON) and hasText("Use existing medication"),
        )
        dialog.assertDisplayed(hasTestTag(ManualDoseTestTags.MEDICINE_CHOICES_DIVIDER))
        dialog.assertAbsent(hasTestTag(ManualDoseTestTags.MEDICINE_SEARCH))
        dialog.assertAbsent(hasTestTag(ManualDoseTestTags.MEDICINE_LIST))
    }

    fun useExistingMedication() = dialog.click(hasTestTag(ManualDoseTestTags.EXISTING_MEDICINE_BUTTON))

    fun assertExistingMedicationListShown() {
        dialog.assertAbsent(hasTestTag(ManualDoseTestTags.EXISTING_MEDICINE_BUTTON))
        dialog.assertDisplayed(hasTestTag(ManualDoseTestTags.MEDICINE_CHOICES_DIVIDER))
        dialog.assertAbsent(hasTestTag(ManualDoseTestTags.RECENT_DOSE))
        dialog.assertDisplayed(hasTestTag(ManualDoseTestTags.MEDICINE_LIST))
    }

    fun assertMedicineSearchHidden() = dialog.assertAbsent(hasTestTag(ManualDoseTestTags.MEDICINE_SEARCH))

    /** Opens Custom amount and enters [amount]. An empty value is supported for legacy tests. */
    fun enterAmount(amount: String) {
        dialog.click(hasTestTag(ManualDoseTestTags.CUSTOM_BUTTON))
        enterCustomText(amount)
        confirmCustomText()
    }

    private fun enterCustomText(text: String) {
        val input = ui.scope(ManualDoseTestTags.CUSTOM_INPUT)
        input.awaitSelfExists()
        input.self().performTextClearance()
        if (text.isNotEmpty()) input.self().performTextInput(text)
        input.settle()
    }

    private fun confirmCustomText() {
        val confirm = ui.scope(ManualDoseTestTags.CUSTOM_CONFIRM)
        confirm.awaitSelfExists()
        confirm.clickSelf()
    }

    /** Opens the time picker and accepts its prefilled time captured when the dialog opened. */
    fun confirmTime() {
        openTimePicker()
        pickers.confirmTime()
    }

    fun openTimePicker() = dialog.click(hasTestTag(ManualDoseTestTags.ENTER_TIME))

    fun assertRecentDoseOffered(medicine: String, amount: String) {
        ensureRecentDoseVisible(medicine, amount)
        dialog.assertDisplayed(hasTestTag(ManualDoseTestTags.QUICK_LOG_LABEL))
        dialog.assertDisplayed(recentDoseMatcher(medicine, amount))
    }

    fun selectRecentDose(medicine: String, amount: String) {
        ensureRecentDoseVisible(medicine, amount)
        dialog.click(recentDoseMatcher(medicine, amount))
        dialog.awaitGone()
    }

    private fun ensureRecentDoseVisible(medicine: String, amount: String) {
        if (!dialog.exists(recentDoseMatcher(medicine, amount))) {
            medicineList.scrollToIndex(0)
        }
    }

    private fun selectMedicineIfPresent(label: String): Boolean {
        openExistingMedicationListIfNeeded()
        val item = hasTestTag(ManualDoseTestTags.MEDICINE_ENTRY)
        if (!medicineList.exists(item)) return false
        medicineList.scrollUntilText(
            itemMatcher = item,
            textMatcher = hasText(label),
            substring = label,
        )
        val entry = item and hasText(label)
        if (!medicineList.exists(entry)) return false
        medicineList.click(entry)
        return true
    }

    /** Types into the search field after opening the existing-medicine list. */
    fun search(query: String) {
        openExistingMedicationListIfNeeded()
        dialog.awaitExists(hasTestTag(ManualDoseTestTags.MEDICINE_SEARCH))
        dialog.node(hasTestTag(ManualDoseTestTags.MEDICINE_SEARCH)).performTextInput(query)
        dialog.settle()
    }

    fun assertMedicinesOffered(vararg labels: String) {
        openExistingMedicationListIfNeeded()
        medicineList.await {
            medicineList.textsUnder(hasTestTag(ManualDoseTestTags.MEDICINE_ENTRY)).sorted() == labels.sorted()
        }
    }

    fun selectMedicine(label: String) {
        check(selectMedicineIfPresent(label)) { "Medicine '$label' is not offered" }
    }

    private fun selectAmount(amount: String) {
        val item = hasTestTag(ManualDoseTestTags.AMOUNT_ENTRY)
        if (amountList.exists(item)) {
            amountList.scrollUntilText(
                itemMatcher = item,
                textMatcher = hasText(amount),
                substring = amount,
            )
            val entry = item and hasText(amount)
            if (amountList.exists(entry)) {
                amountList.click(entry)
                return
            }
        }

        dialog.click(hasTestTag(ManualDoseTestTags.CUSTOM_BUTTON))
        enterCustomText(amount)
        confirmCustomText()
    }

    private fun openExistingMedicationListIfNeeded() {
        if (dialog.exists(hasTestTag(ManualDoseTestTags.EXISTING_MEDICINE_BUTTON))) useExistingMedication()
    }

    private fun recentDoseMatcher(medicine: String, amount: String) =
        hasTestTag(ManualDoseTestTags.RECENT_DOSE) and hasText(medicine, substring = true) and
                hasText(amount, substring = true)
}
