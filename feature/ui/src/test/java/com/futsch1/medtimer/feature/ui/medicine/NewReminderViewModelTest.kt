package com.futsch1.medtimer.feature.ui.medicine

import com.futsch1.medtimer.core.domain.model.MedicineTracking
import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.domain.model.SubstanceStrength
import com.futsch1.medtimer.core.domain.model.TrackingMode
import com.futsch1.medtimer.core.domain.repository.ReminderRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Test
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class NewReminderViewModelTest {
    @Test
    fun `a scheduled dose reads a number in the configured unit`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repository: ReminderRepository = mock()
            val model = NewReminderViewModel(repository, mock())
            val tracking = MedicineTracking(TrackingMode.DOSAGE, "pill", listOf(SubstanceStrength("X", 45.0, "mg")))
            model.startNewReminder(1, 0.0, tracking)
            val draft = model.state.draft.copy(selectedType = ReminderType.TIME_BASED)
            model.updateDraft(draft.copy(amount = "2 pills"))
            assertFalse(model.createReminder())
            model.updateDraft(draft.copy(amount = "90 mg"))
            assertFalse(model.createReminder())

            model.updateDraft(draft.copy(amount = "90"))
            assertTrue(model.createReminder())
            advanceUntilIdle()
            val captor = argumentCaptor<Reminder>()
            verify(repository).create(captor.capture())
            assertEquals(2.0, captor.firstValue.doseUnits)
            assertEquals("90 mg", captor.firstValue.amount)
        } finally {
            Dispatchers.resetMain()
        }
    }
}
