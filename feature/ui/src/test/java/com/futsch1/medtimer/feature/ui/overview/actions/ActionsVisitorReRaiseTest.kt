package com.futsch1.medtimer.feature.ui.overview.actions

import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.FragmentActivity
import com.futsch1.medtimer.core.common.time.TimeAccess
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.repository.MedicineRepository
import com.futsch1.medtimer.core.domain.repository.ReminderEventRepository
import com.futsch1.medtimer.core.domain.repository.ReminderRepository
import com.futsch1.medtimer.feature.reminders.api.command.ReminderCommandBus
import com.futsch1.medtimer.feature.ui.event.PastReminderEvent
import com.futsch1.medtimer.feature.ui.event.PastReminderEventPreferences
import com.futsch1.medtimer.feature.ui.overview.VariableAmountHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verifyBlocking
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.time.Instant

/**
 * Coverage for re-raising an event: it drops the existing [ReminderEvent] row and leaves it to
 * scheduling to raise the occurrence again, and it hands back the stock the event had taken.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@OptIn(ExperimentalCoroutinesApi::class)
class ActionsVisitorReRaiseTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private val reminderEventRepository: ReminderEventRepository = mock()
    private val medicineRepository: MedicineRepository = mock()
    private val reminderRepository: ReminderRepository = mock()
    private val reminderEventCreator: ReminderEventCreator = mock()
    private val timeAccess: TimeAccess = mock()
    private val commandBus: ReminderCommandBus = mock()

    private lateinit var activity: FragmentActivity
    private lateinit var actionsVisitor: ActionsVisitor

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        activity = Robolectric.buildActivity(FragmentActivity::class.java).setup().get()
        activity.setTheme(com.google.android.material.R.style.Theme_MaterialComponents_Light_NoActionBar)

        actionsVisitor = ActionsVisitor(
            reminderEventRepository,
            medicineRepository,
            reminderRepository,
            activity,
            reminderEventCreator,
            commandBus,
            mock<VariableAmountHandler>(),
            CoroutineScope(testDispatcher)
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun reRaiseDeletesTheEventAndSchedulesTheNextNotification() {
        val reminderEvent = ReminderEvent.default().copy(
            reminderEventId = 42,
            reminderId = 1,
            status = ReminderEvent.ReminderStatus.TAKEN,
            remindedTimestamp = Instant.ofEpochSecond(720 * 60),
            processedTimestamp = Instant.ofEpochSecond(730 * 60),
            stockHandled = true,
        )
        val pastReminderEvent = PastReminderEvent(
            timeAccess,
            reminderEvent,
            PastReminderEventPreferences(),
            emptyList(),
        )

        actionsVisitor.startVisit(Button.RERAISE).use {
            actionsVisitor.visit(pastReminderEvent)
        }
        shadowOf(activity.mainLooper).idle()

        val dialog = ShadowDialog.getLatestDialog() as AlertDialog
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        shadowOf(activity.mainLooper).idle()

        verifyBlocking(reminderEventRepository) { delete(reminderEvent) }
        verifyBlocking(reminderEventRepository, never()) { update(any()) }
        verifyBlocking(commandBus) { scheduleNextNotification() }
    }
}
