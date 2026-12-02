package com.futsch1.medtimer.feature.ui.stocks

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.MedicineTracking
import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.model.SubstanceStrength
import com.futsch1.medtimer.core.domain.model.TrackingMode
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
class StocksScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val medicineA = Medicine.default().copy(id = 1, name = "Medicine A")
    private val medicineB = Medicine.default().copy(id = 2, name = "Medicine B", refillSize = 12.0)
    private val stockReminder = Reminder.default().copy(outOfStockReminderType = Reminder.OutOfStockReminderType.ONCE)
    private val actions = mutableListOf<Pair<String, Int>>()

    @Test
    fun `tapping a configured medicine offers its refill amount and refills that medicine`() {
        show(medicineA, medicineB)

        compose.onNodeWithText(medicineB.name).performClick()
        compose.onNodeWithText(context.getString(R.string.refill_amount, "12")).performClick()

        compose.runOnIdle { assertEquals(listOf("refill" to medicineB.id), actions) }
    }

    @Test
    fun `a medicine without a refill amount offers its stock settings`() {
        show(medicineA, medicineB)

        compose.onNodeWithText(medicineA.name).performClick()
        compose.onNodeWithText(text(R.string.refill_size)).performClick()

        compose.runOnIdle { assertEquals(listOf("configure" to medicineA.id), actions) }
    }

    @Test
    fun `an untracked medicine can open the low stock reminder editor`() {
        show(medicineA)

        compose.onNodeWithText(medicineA.name).performClick()
        compose.onNodeWithText(text(R.string.create_out_of_stock_reminder)).performClick()

        compose.runOnIdle { assertEquals(listOf("create" to medicineA.id), actions) }
    }

    @Test
    fun `a disabled reminder can be enabled and an active reminder shows its status`() {
        show(
            medicineA.copy(reminders = listOf(stockReminder.copy(active = false))),
            medicineB.copy(reminders = listOf(stockReminder)),
        )

        compose.onNodeWithText(medicineA.name).performClick()
        compose.onNodeWithText(text(R.string.out_of_stock_reminder)).performClick()
        compose.onNodeWithText(medicineB.name).performClick()
        compose.onNodeWithText(text(R.string.active)).assertIsDisplayed().assertHasNoClickAction()
        compose.onNodeWithText(text(R.string.create_out_of_stock_reminder)).assertDoesNotExist()

        compose.runOnIdle { assertEquals(listOf("enable" to medicineA.id), actions) }
    }

    @Test
    fun `stocks rounds daily use to two decimals and time left to days`() {
        val tracked = medicineA.copy(
            tracking = MedicineTracking(TrackingMode.DOSAGE, "pill", listOf(SubstanceStrength("X", 45.0, "mg"))),
        )
        showForecasts(listOf(StockForecast(tracked, 10.12345, "mg", 2.46667)))

        compose.onNodeWithText("10.12345 mg").assertIsDisplayed()
        compose.onNodeWithText("2.47 mg").assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.stocks_days_value, "4")).assertIsDisplayed()
    }

    private fun text(@StringRes res: Int) = context.getString(res)

    private fun show(vararg medicines: Medicine) =
        showForecasts(medicines.map { StockForecast(it, null, "", null) })

    private fun showForecasts(forecasts: List<StockForecast>) {
        compose.setContent {
            MedTimerTheme {
                StocksScreen(
                    forecasts = forecasts,
                    onRefill = { actions += "refill" to it },
                    onConfigureRefill = { actions += "configure" to it },
                    onCreateReminder = { actions += "create" to it.id },
                    onEnableReminder = { actions += "enable" to it },
                )
            }
        }
    }
}
