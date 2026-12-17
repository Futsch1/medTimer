package com.futsch1.medtimer.feature.ui.overview.actions

import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.FragmentActivity
import com.futsch1.medtimer.core.common.time.TimeAccess
import com.futsch1.medtimer.core.datastore.PersistentDataDataSource
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.model.ReminderEvent.ReminderStatus
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.domain.model.ScheduledReminder
import com.futsch1.medtimer.core.domain.model.SimulatedReminder
import com.futsch1.medtimer.core.domain.model.UserPreferences
import com.futsch1.medtimer.core.domain.repository.MedicineRepository
import com.futsch1.medtimer.core.domain.repository.ReminderEventRepository
import com.futsch1.medtimer.core.domain.repository.ReminderRepository
import com.futsch1.medtimer.feature.reminders.api.command.ReminderCommandBus
import com.futsch1.medtimer.feature.ui.event.PastReminderEvent
import com.futsch1.medtimer.feature.ui.event.SimulatedReminderEvent
import com.futsch1.medtimer.feature.ui.overview.VariableAmountHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verifyBlocking
import org.mockito.kotlin.whenever
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@OptIn(ExperimentalCoroutinesApi::class)
class ActionsVisitorMixedActionsTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val reminderEventRepository: ReminderEventRepository = mock()
    private val reminderEventCreator: ReminderEventCreator = mock()
    private val preferencesDataSource: PreferencesDataSource = mock()
    private val persistentDataDataSource: PersistentDataDataSource = mock()
    private val timeAccess: TimeAccess = mock()
    private val commandBus: ReminderCommandBus = mock()

    private lateinit var activity: FragmentActivity
    private lateinit var actionsVisitor: ActionsVisitor

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        activity = Robolectric.buildActivity(FragmentActivity::class.java).setup().get()
        activity.setTheme(com.google.android.material.R.style.Theme_MaterialComponents_Light_NoActionBar)
        whenever(preferencesDataSource.preferences).thenReturn(MutableStateFlow(UserPreferences.default()))
        whenever(persistentDataDataSource.getPendingLocationSnoozes()).thenReturn(emptyList())
        whenever(timeAccess.now()).thenReturn(Instant.ofEpochSecond(36_060))
        actionsVisitor = ActionsVisitor(
            reminderEventRepository,
            mock<MedicineRepository>(),
            mock<ReminderRepository>(),
            activity,
            reminderEventCreator,
            commandBus,
            mock<VariableAmountHandler>(),
            CoroutineScope(testDispatcher),
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `should acknowledge a scheduled stock reminder when acknowledged is tapped`() {
        val scheduled = scheduledReminder(stock = true)
        val event = reminderEvent(10, type = ReminderType.OUT_OF_STOCK)
        runBlocking {
            whenever(
                reminderEventCreator.getOrCreateReminderEvent(
                    scheduled,
                    scheduled.timestamp.epochSecond
                )
            ).thenReturn(event)
        }

        dispatch(Button.ACKNOWLEDGED, MultipleActions(listOf(scheduledEvent(scheduled))))

        verifyBlocking(commandBus) { markReminderEvents(listOf(10), ReminderStatus.ACKNOWLEDGED) }
    }

    @Test
    fun `should map taken to acknowledged only for stock rows in a mixed selection`() {
        val stock = scheduledReminder(stock = true)
        val dose = scheduledReminder(stock = false)
        runBlocking {
            whenever(reminderEventCreator.getOrCreateReminderEvent(stock, stock.timestamp.epochSecond))
                .thenReturn(reminderEvent(10, type = ReminderType.OUT_OF_STOCK))
            whenever(reminderEventCreator.getOrCreateReminderEvent(dose, dose.timestamp.epochSecond))
                .thenReturn(reminderEvent(11))
        }

        dispatch(Button.TAKEN, MultipleActions(listOf(scheduledEvent(stock), scheduledEvent(dose))))

        verifyBlocking(commandBus) { markReminderEvents(listOf(10), ReminderStatus.ACKNOWLEDGED) }
        verifyBlocking(commandBus) { markReminderEvents(listOf(11), ReminderStatus.TAKEN) }
    }

    @Test
    fun `should skip only selected past reminders that allow skipping`() {
        val stock = pastEvent(10, type = ReminderType.OUT_OF_STOCK)
        val mandatory = pastEvent(11, cannotBeSkipped = true)
        val dose = pastEvent(12)

        dispatch(Button.SKIPPED, MultipleActions(listOf(stock, mandatory, dose)))

        verifyBlocking(commandBus) { markReminderEvents(listOf(12), ReminderStatus.SKIPPED) }
        verifyBlocking(commandBus, never()) { markReminderEvents(listOf(10), ReminderStatus.SKIPPED) }
        verifyBlocking(commandBus, never()) { markReminderEvents(listOf(11), ReminderStatus.SKIPPED) }
    }

    @Test
    fun `past stock events only offer acknowledge while raised`() {
        val raisedStock = ReminderEventActions(pastEvent(10, type = ReminderType.OUT_OF_STOCK)).visibleButtons
        val skippedStock = ReminderEventActions(
            pastEvent(11, type = ReminderType.OUT_OF_STOCK, status = ReminderStatus.SKIPPED)
        ).visibleButtons
        val pendingStock = ReminderEventActions(
            pastEvent(
                12,
                type = ReminderType.OUT_OF_STOCK,
                remindedTimestamp = Instant.ofEpochSecond(36_120),
            )
        ).visibleButtons

        assertEquals(listOf(Button.ACKNOWLEDGED), raisedStock)
        assertEquals(listOf(Button.DELETE), skippedStock)
        assertEquals(listOf(Button.DELETE), pendingStock)
    }

    @Test
    fun `should not acknowledge skipped stock events when confirming a mixed selection`() {
        val skippedStock = pastEvent(10, type = ReminderType.OUT_OF_STOCK, status = ReminderStatus.SKIPPED)
        val raisedDose = pastEvent(11)

        dispatch(Button.TAKEN, MultipleActions(listOf(skippedStock, raisedDose)))

        verifyBlocking(commandBus) { markReminderEvents(listOf(11), ReminderStatus.TAKEN) }
        verifyBlocking(commandBus, never()) { markReminderEvents(listOf(10), ReminderStatus.ACKNOWLEDGED) }
    }

    @Test
    fun `should delete only group events that offer delete`() {
        val completed = pastEvent(10, status = ReminderStatus.TAKEN)
        val raised = pastEvent(11)

        dispatch(Button.DELETE, MultipleActions(listOf(completed, raised)))

        val dialog = ShadowDialog.getLatestDialog() as AlertDialog
        assertTrue(dialog.isShowing)
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        shadowOf(activity.mainLooper).idle()

        verifyBlocking(reminderEventRepository) {
            update(completed.reminderEvent.copy(status = ReminderStatus.DELETED, stockHandled = false))
        }
        verifyBlocking(reminderEventRepository, never()) {
            update(raised.reminderEvent.copy(status = ReminderStatus.DELETED, stockHandled = false))
        }
    }

    private fun dispatch(button: Button, actions: MultipleActions) {
        runBlocking {
            actionsVisitor.startVisit(button).use {
                actions.buttonClicked(actionsVisitor)
            }
        }
        shadowOf(activity.mainLooper).idle()
    }

    private fun scheduledReminder(stock: Boolean) = ScheduledReminder(
        Medicine.default(),
        if (stock) Reminder.default().copy(outOfStockReminderType = Reminder.OutOfStockReminderType.ONCE)
        else Reminder.default(),
        Instant.ofEpochSecond(36_000),
    )

    private fun scheduledEvent(reminder: ScheduledReminder) = SimulatedReminderEvent(
        preferencesDataSource,
        SimulatedReminder(reminder, 0.0, 0.0),
        false,
    )

    private fun pastEvent(
        id: Int,
        type: ReminderType = ReminderType.TIME_BASED,
        status: ReminderStatus = ReminderStatus.RAISED,
        cannotBeSkipped: Boolean = false,
        remindedTimestamp: Instant = Instant.ofEpochSecond(36_000),
    ) = PastReminderEvent(
        preferencesDataSource,
        persistentDataDataSource,
        timeAccess,
        reminderEvent(id, type, status, cannotBeSkipped, remindedTimestamp),
        false,
    )

    private fun reminderEvent(
        id: Int,
        type: ReminderType = ReminderType.TIME_BASED,
        status: ReminderStatus = ReminderStatus.RAISED,
        cannotBeSkipped: Boolean = false,
        remindedTimestamp: Instant = Instant.ofEpochSecond(36_000),
    ) = ReminderEvent.default().copy(
        reminderEventId = id,
        reminderId = id,
        reminderType = type,
        status = status,
        remindedTimestamp = remindedTimestamp,
        cannotBeSkipped = cannotBeSkipped,
    )
}
