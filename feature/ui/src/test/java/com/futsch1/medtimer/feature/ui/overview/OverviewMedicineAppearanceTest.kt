package com.futsch1.medtimer.feature.ui.overview

import android.os.PowerManager
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.futsch1.medtimer.core.common.time.TimeAccess
import com.futsch1.medtimer.core.datastore.PersistentDataDataSource
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.PersistentData
import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.model.UserPreferences
import com.futsch1.medtimer.core.domain.repository.MedicineRepository
import com.futsch1.medtimer.core.domain.repository.ReminderEventRepository
import com.futsch1.medtimer.core.domain.repository.TagRepository
import com.futsch1.medtimer.feature.reminders.api.SimulatedReminders
import com.futsch1.medtimer.feature.ui.TagFilterViewModel
import com.futsch1.medtimer.feature.ui.overview.model.OverviewEvent
import com.futsch1.medtimer.feature.ui.overview.model.PastReminderEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@OptIn(ExperimentalCoroutinesApi::class)
class OverviewMedicineAppearanceTest {

    @Test
    fun `Home refreshes displayed medicine details on past days when the medicine changes`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val day = LocalDate.now().minusMonths(2)
        val medicine = Medicine.default().copy(
            id = 2,
            name = "Medicine A",
            color = 11,
            useColor = true,
            iconId = 3,
            reminders = listOf(Reminder.default().copy(id = 7, medicineRelId = 2)),
        )
        val events = listOf(
            event(1, 7, day), event(2, 7, day.minusDays(1)), event(3, -1, day),
            event(4, -1, day).copy(medicineId = medicine.id),
        )
        val medicines = MutableStateFlow(listOf(medicine))
        val medicineRepository: MedicineRepository = mock()
        whenever(medicineRepository.getAllFlow()).thenReturn(medicines)
        val eventRepository: ReminderEventRepository = mock()
        whenever(eventRepository.getAllFlow(any(), any())).thenReturn(flowOf(events))
        val tags: TagRepository = mock()
        whenever(tags.hasAny()).thenReturn(flowOf(false))
        whenever(tags.getAllFlow()).thenReturn(flowOf(emptyList()))
        whenever(tags.getMedicineTagsFlow()).thenReturn(flowOf(emptyList()))
        val preferences: PreferencesDataSource = mock()
        whenever(preferences.preferences).thenReturn(MutableStateFlow(UserPreferences.default()))
        val persistentData: PersistentDataDataSource = mock()
        whenever(persistentData.data).thenReturn(MutableStateFlow(PersistentData.default()))
        val simulations: SimulatedReminders = mock()
        whenever(simulations.simulatedReminders).thenReturn(MutableStateFlow(emptyList()))
        whenever(simulations.simulatedThrough).thenReturn(MutableStateFlow(LocalDate.MIN))
        val time: TimeAccess = mock()
        whenever(time.localDate()).thenReturn(day)
        whenever(time.systemZone()).thenReturn(ZoneId.systemDefault())
        whenever(time.now()).thenReturn(Instant.now())

        val tagFilter = TagFilterViewModel(persistentData, tags)
        val viewModel = OverviewViewModel(
            preferencesDataSource = preferences,
            persistentDataDataSource = persistentData,
            medicineRepository = medicineRepository,
            reminderEventRepository = eventRepository,
            simulatedRemindersRepository = simulations,
            reminderEventFactory = { event, current -> PastReminderEvent(preferences, persistentData, time, event, current) },
            simulatedReminderEventFactory = mock(),
            powerManager = mock<PowerManager>(),
            overviewDayRequests = OverviewDayRequests(),
            context = ApplicationProvider.getApplicationContext(),
            isDebugBuild = true,
            defaultDispatcher = dispatcher,
            tagFilterViewModel = tagFilter,
        )

        try {
            viewModel.selectDay(day)
            runCurrent()
            assertAppearance(viewModel.state.events.single { it.id == 1 }, "Medicine A", 3, 11)

            medicines.value = listOf(medicine.copy(name = "Renamed medicine", iconId = 9, color = 22))
            runCurrent()
            assertAppearance(viewModel.state.events.single { it.id == 1 }, "Renamed medicine", 9, 22)
            assertAppearance(viewModel.state.events.single { it.id == 3 }, "Saved label", 4, 17)
            assertAppearance(viewModel.state.events.single { it.id == 4 }, "Renamed medicine", 9, 22)

            viewModel.selectDay(day.minusDays(1))
            runCurrent()
            assertAppearance(viewModel.state.events.single(), "Renamed medicine", 9, 22)
        } finally {
            viewModel.viewModelScope.cancel()
            tagFilter.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }

    private fun event(id: Int, reminderId: Int, day: LocalDate): ReminderEvent {
        val timestamp = day.atTime(8, 0).atZone(ZoneId.systemDefault()).toInstant()
        return ReminderEvent.default().copy(
            reminderEventId = id,
            reminderId = reminderId,
            medicineName = "Saved label",
            status = ReminderEvent.ReminderStatus.TAKEN,
            remindedTimestamp = timestamp,
            processedTimestamp = timestamp,
            iconId = 4,
            color = 17,
            useColor = true,
        )
    }

    private fun assertAppearance(event: OverviewEvent, name: String, icon: Int, color: Int?) {
        assertEquals(name, event.content.medicineName)
        assertEquals(icon, event.icon)
        assertEquals(color, event.color)
    }
}
