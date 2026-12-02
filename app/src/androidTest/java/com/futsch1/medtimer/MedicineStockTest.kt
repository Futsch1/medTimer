package com.futsch1.medtimer

import androidx.test.platform.app.InstrumentationRegistry
import com.adevinta.android.barista.rule.flaky.AllowFlaky
import com.futsch1.medtimer.core.common.helpers.MedicineHelper
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.utilities.scheduleRemindersNow
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.util.Calendar
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@HiltAndroidTest
class MedicineStockTest : MedTimerTestBase() {
    @Test
    @AllowFlaky(attempts = 3)
    fun medicineStockTest() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val notificationTitle = context.getString(R.string.out_of_stock_notification_title)

        seed.medicine("Test") {
            stock(amount = 10.5, refillSize = 10.8)
            intervalReminder("${amount(3.5)} pills", intervalWithinToday(10.minutes))
        }

        medicines.clickItem(0)
        medicineEditor.addStockReminder(threshold = "4")

        navigation.toOverview()

        // Mark reminder as taken, no out of stock reminder expected (7 left)
        overview.clickEventState(0)
        overview.clickAction(R.string.taken)
        overview.assertEventContains(MedicineHelper.formatAmount(10.5, "pills"))
        overview.assertEventContains(MedicineHelper.formatAmount(7.0, "pills"))
        notifications.assertNotPosted(notificationTitle)

        // Mark reminder as skipped (10.5 left)
        overview.clickEventState(0)
        overview.clickAction(R.string.skipped)
        notifications.assertNotPosted(notificationTitle)

        // Mark reminder as taken again, no out of stock reminder expected (7 left)
        overview.clickEventState(0)
        overview.clickAction(R.string.taken)
        notifications.assertNotPosted(notificationTitle)

        // Mark next instance as taken, out of stock reminder expected (3.5 left)
        overview.clickEventState(1)
        overview.clickAction(R.string.taken)
        notifications.assertPosted(notificationTitle)
        notifications.assertPosted(amount(3.5), title = notificationTitle)

        navigation.toMedicines()

        medicines.assertNameContains("⚠")
        medicines.assertNameContains("pills")
        medicines.clickItem(0)
        medicineEditor.assertStockAmount(MedicineHelper.formatAmount(3.5, "pills"))

        navigation.toOverview()
        manualDose.log("Test", amount = "12")
        overview.assertEventContains(MedicineHelper.formatAmount(3.5, "pills"))
        overview.assertEventContains(MedicineHelper.formatAmount(0.0, "pills"))

        navigation.toMedicines()

        medicines.clickItem(0)
        medicineEditor.refillNow()
        medicineEditor.assertStockAmount(MedicineHelper.formatAmount(10.8, "pills"))

        medicines.assertNameContains(MedicineHelper.formatAmount(10.8, "pills"))
        medicines.assertNameNotContains("⚠")
        medicines.assertNameContains("pills")
    }

    @Test
    @AllowFlaky(attempts = 3)
    fun tappingOutOfStockNotificationOpensOverviewOnItsDay() {
        val notificationTitle = InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.out_of_stock_notification_title)

        seed.medicine("TestMed") {
            stock(amount = 120.0, refillSize = 100.0)
            intervalReminder("130 pills", 10.minutes)
            stockReminder(threshold = 0.0)
        }

        navigation.toOverview()
        overview.clickEventState(0)
        overview.clickAction(R.string.taken)
        notifications.assertPosted(notificationTitle)

        val today = LocalDate.now()
        overview.selectDay(today.minusDays(7))
        navigation.toMedicines()

        notifications.inShade { open(notificationTitle.substring(0, 30)) }

        // Day selection lands asynchronously; the events only appear once the overview shows today.
        overview.assertEventContains("TestMed")
        navigation.assertOverviewShown()
        overview.assertDaySelected(today)
    }

    @Test
    @AllowFlaky(attempts = 3)
    fun hiddenMedicineNameInStockReminder() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext

        settings.click(R.string.privacy_settings, R.string.hide_med_name)

        seed.medicine("TestMed") {
            stock(amount = 120.0, refillSize = 100.0)
            intervalReminder("130 pills", 10.minutes)
            stockReminder(threshold = 0.0)
        }

        navigation.toOverview()
        overview.clickEventState(0)
        overview.clickAction(R.string.taken)

        notifications.inShade {
            await(context.getString(R.string.out_of_stock_notification_title).substring(0, 30))
            assertShows("T******")
            assertHidden("TestMed")
            clickAction("T******", R.string.refill_amount, MedicineHelper.formatAmount(100.0, "pills"))
        }

        navigation.toMedicines()

        medicines.clickItem(0)
        medicineEditor.assertRefillSize(MedicineHelper.formatAmount(100.0, "pills"))
    }

    @Test
    @AllowFlaky(attempts = 3)
    fun invalidReminderInputTest() {
        seed.medicine("Test")

        medicines.clickItem(0)

        medicineEditor.setStock(amount = amount(10.5))

        medicineEditor.openAddReminderDialog()
        medicineEditor.selectReminderType(R.string.expiration_reminder)
        medicineEditor.setReminderInput(R.string.remind_days_before_expiration, "something")
        medicineEditor.clickCreateReminder()
        medicineEditor.assertInvalidInputDisplayed()
        medicineEditor.cancelReminderDialog()

        medicineEditor.openAddReminderDialog()
        medicineEditor.selectReminderType(R.string.expiration_reminder)
        medicineEditor.setReminderInput(R.string.remind_days_before_expiration, "")
        medicineEditor.clickCreateReminder()
        medicineEditor.assertInvalidInputDisplayed()
        medicineEditor.cancelReminderDialog()

        medicineEditor.inStockSettings {
            preferences.click(R.string.create_expiration_date_reminder)
            medicineEditor.setReminderInput(R.string.remind_days_before_expiration, "")
            medicineEditor.clickCreateReminder()
            medicineEditor.assertInvalidInputDisplayed()
            medicineEditor.cancelReminderDialog()
        }
    }

    @Test
    @AllowFlaky(attempts = 3)
    fun stockReminderDialogSurvivesActivityRecreation() {
        val medicineId = seed.medicine("Test")
        medicines.clickItem(0)

        medicineEditor.inStockSettings {
            preferences.click(R.string.create_expiration_date_reminder)
            medicineEditor.setReminderInput(R.string.remind_days_before_expiration, "7")
            recreateActivity()
            medicineEditor.clickCreateReminder()
        }

        val reminder = runBlocking {
            withTimeout(15.seconds) { reminderRepository.getAllFlow(medicineId).first { it.isNotEmpty() } }
        }.single()
        assertEquals(ReminderType.EXPIRATION_DATE, reminder.reminderType)
        // The dialog stores the days before expiration as an epoch day.
        assertEquals(LocalDate.ofEpochDay(7), reminder.periodStart)
    }

    @Test
    @AllowFlaky(attempts = 3)
    fun stockAmountsAndRunOutEstimates() {
        val medicineId = seed.medicine("Test")

        medicines.clickItem(0)

        medicineEditor.setStock(amount = "", refillSize = "")
        medicineEditor.setStock(amount = "10005")
        medicineEditor.inStockSettings {
            preferences.assertSummary(R.string.remaining_stock, amount(10005.0))
            preferences.assertSummary(
                R.string.estimated_run_out_date,
                timeFormatter().localDateToString(frozenToday().plusDays(365))
            )
        }

        medicineEditor.addReminder("3 pills", earlierToday())
        medicineEditor.inStockSettings {
            preferences.assertSummary(R.string.remaining_stock, MedicineHelper.formatAmount(10005.0, "pills"))
            preferences.setValue(R.string.remaining_stock, "10")
            preferences.assertSummary(R.string.remaining_stock, MedicineHelper.formatAmount(10.0, "pills"))
            preferences.assertSummary(
                R.string.estimated_run_out_date,
                timeFormatter().localDateToString(frozenToday().plusDays(4))
            )

            preferences.setValue(R.string.remaining_stock, "13")
            preferences.assertSummary(
                R.string.estimated_run_out_date,
                timeFormatter().localDateToString(frozenToday().plusDays(5))
            )
        }

        seed.remindersOf(medicineId) { reminder("2 mg", laterToday()) }
        medicineEditor.assertDoseUnitWarningDisplayed("pills", "mg")
    }

    @Test
    @AllowFlaky(attempts = 3)
    fun allTaken() {
        settings.click(R.string.display_settings, R.string.combine_notifications)

        seed.medicine(TEST_MED) {
            stock(amount = 10.0)
            reminder("3", laterToday())
            reminder("2", laterToday())
        }

        medicines.clickItem(0)
        medicineEditor.addDailyStockReminder(threshold = "12", time = laterToday())
        navigation.toOverview()
        scheduleRemindersNow()
        notifications.inShade {
            assertShows(TEST_MED, timeoutMillis = 5_000)
            clickAction(TEST_MED, R.string.taken)
        }

        medicines.clickItem(0)
        medicineEditor.assertStockAmount("5")
    }

    @Test
    @AllowFlaky(attempts = 3)
    fun expirationDateTest() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val notificationTitle = context.getString(R.string.expiration_reminder)

        val expirationTime = Calendar.getInstance()
        val day = expirationTime.get(Calendar.DAY_OF_MONTH)
        expirationTime.set(Calendar.DAY_OF_MONTH, day + 7)

        seed.medicine("Test")

        medicines.clickItem(0)
        medicineEditor.inStockSettings {
            preferences.click(R.string.expiration_date)
            pickers.pickDate(expirationTime.time)
            preferences.click(R.string.clear_dates)
        }

        medicineEditor.addExpirationReminder(daysBefore = "10", time = earlierToday())

        navigation.toOverview()

        notifications.assertNotPosted(notificationTitle)

        navigation.toMedicines()
        medicines.clickItem(0)
        medicineEditor.inStockSettings {
            preferences.click(R.string.expiration_date)
            pickers.pickDate(expirationTime.time)
        }

        navigation.toOverview()

        overview.assertEventState(0, R.string.reminded)
        overview.clickEventState(0)
        overview.assertActionDisplayed(R.string.acknowledged)
        overview.closeActionMenu()

        notifications.inShade {
            assertShows(notificationTitle)
            dismiss(notificationTitle)
        }

        overview.assertEventState(0, R.string.taken)
        overview.clickEventState(0)
        overview.clickAction(R.string.delete)
        dialogs.confirm()

        notifications.assertNotPosted(notificationTitle)
        overview.assertEventCount(0)
    }

    @Test
    @AllowFlaky(attempts = 3)
    fun undoStockOnDeleteTest() {
        seed.medicine("Test") {
            stock(amount = 10.0)
            reminder("2 pills", laterToday())
        }

        navigation.toOverview()

        overview.clickEventState(0)
        overview.clickAction(R.string.taken)

        navigation.toMedicines()
        medicines.clickItem(0)
        medicineEditor.assertStockAmount(MedicineHelper.formatAmount(8.0, "pills"))

        navigation.toOverview()
        overview.clickEventState(0)
        overview.clickAction(R.string.delete)
        dialogs.confirm()

        navigation.toMedicines()
        medicines.clickItem(0)
        medicineEditor.assertStockAmount(MedicineHelper.formatAmount(10.0, "pills"))
    }

    @Test
    @AllowFlaky(attempts = 3)
    fun stockFollowsEventChangesTest() {
        seed.medicine("Test") {
            stock(amount = 10.0)
            reminder("2 pills", laterToday())
        }

        navigation.toOverview()

        overview.clickEventState(0)
        overview.clickAction(R.string.taken)
        assertStock(8.0)

        eventEditor.forEvent(0) { setAmount("3") }
        assertStock(7.0)

        eventEditor.forEvent(0) { markSkipped() }
        assertStock(10.0)

        eventEditor.forEvent(0) { markTaken() }
        assertStock(7.0)

        overview.clickEventState(0)
        overview.clickAction(R.string.re_raise_event)
        dialogs.confirm()
        assertStock(10.0)
    }

    private fun assertStock(pills: Double) {
        navigation.toMedicines()
        medicines.clickItem(0)
        medicineEditor.assertStockAmount(MedicineHelper.formatAmount(pills, "pills"))
        navigation.toOverview()
    }

    @Test
    @AllowFlaky(attempts = 3)
    fun dailyStockReminderCanBePaused() {
        val notificationTitle =
            InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.out_of_stock_notification_title)

        seed.medicine("Test")
        medicines.clickItem(0)
        medicineEditor.setStock(amount = amount(10.5))
        medicineEditor.addDailyStockReminder(threshold = "14", time = laterToday())

        notifications.assertNotPosted(notificationTitle)
        scheduleRemindersNow()
        notifications.assertPosted(notificationTitle)

        navigation.toMedicines()
        medicines.clickItem(0)
        reminders.inSettingsOf(0) { toggleEnabled() }
        notifications.inShade { dismiss(notificationTitle) }

        scheduleRemindersNow()
        notifications.assertNotPosted(notificationTitle)
    }
}
