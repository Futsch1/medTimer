package com.futsch1.medtimer.feature.ui.medicine

import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.domain.repository.MedicineRepository
import com.futsch1.medtimer.core.domain.repository.ReminderRepository
import com.futsch1.medtimer.core.ui.TimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class NewReminderViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val medicineRepository: MedicineRepository = mock()
    private val reminderRepository: ReminderRepository = mock()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun linkedDraftCreatesReminderForTargetMedicineAndUsesDelay() {
        val reminder = requireNotNull(
            NewReminderDraft(
                selectedType = ReminderType.LINKED,
                time = LocalTime.of(23, 59),
                targetMedicineId = 0
            ).toReminder(medicineId = 12, linkedReminderId = 34)
        )

        assertEquals(12, reminder.medicineRelId)
        assertEquals(34, reminder.linkedReminderId)
        assertEquals(1439, reminder.time.minutes)
        assertTrue(reminder.time.isDuration)
        assertEquals("", reminder.amount)
    }

    @Test
    fun duplicateLinkedCreateIsIgnoredWhileSaveIsInProgress() = runTest(dispatcher) {
        val target = Medicine.default().copy(id = 2, name = "Medicine B")
        val source = Reminder.default().copy(id = 3, medicineRelId = 1)
        whenever(medicineRepository.getAll()).thenReturn(listOf(target))
        whenever(medicineRepository.fetch(target.id)).thenReturn(target)
        whenever(reminderRepository.fetch(source.id)).thenReturn(source)
        whenever(reminderRepository.create(any())).thenReturn(4)
        val viewModel = NewReminderViewModel(medicineRepository, reminderRepository, mock<TimeFormatter>())
        viewModel.startNewLinkedReminder(source)
        advanceUntilIdle()
        viewModel.updateDraft(viewModel.state.draft.copy(targetMedicineId = target.id))

        assertTrue(viewModel.createReminder())
        assertFalse(viewModel.createReminder())
        advanceUntilIdle()

        verify(reminderRepository, times(1)).create(any())
        assertTrue(viewModel.state.created)
        assertFalse(viewModel.hasActiveLinkedReminder)
        assertFalse(viewModel.createReminder())
    }
}
