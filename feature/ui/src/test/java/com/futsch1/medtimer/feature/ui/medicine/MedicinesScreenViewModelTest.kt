package com.futsch1.medtimer.feature.ui.medicine

import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.repository.MedicineRepository
import com.futsch1.medtimer.feature.reminders.api.SimulatedReminders
import com.futsch1.medtimer.feature.ui.TagFilterViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.time.LocalDate
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class MedicinesScreenViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val medicineRepository: MedicineRepository = mock()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): MedicinesScreenViewModel {
        whenever(medicineRepository.getAllFlow()).thenReturn(flowOf(emptyList()))
        val tagFilterViewModel: TagFilterViewModel = mock()
        whenever(tagFilterViewModel.validTagIds).thenReturn(MutableStateFlow(null))
        val simulatedReminders: SimulatedReminders = mock()
        whenever(simulatedReminders.stockRunOutDates).thenReturn(MutableStateFlow(emptyMap()))
        whenever(simulatedReminders.simulatedThrough).thenReturn(MutableStateFlow(LocalDate.EPOCH))
        return MedicinesScreenViewModel(
            medicineRepository = medicineRepository,
            tagFilterViewModel = tagFilterViewModel,
            medicineIcons = mock(),
            medicineStringFormatter = mock(),
            simulatedRemindersRepository = simulatedReminders,
            ioDispatcher = testDispatcher,
        )
    }

    @Test
    fun addsTheMedicineAtTheHighestSortOrderAndReturnsItsId() = runTest(testDispatcher) {
        whenever(medicineRepository.getHighestSortOrder()).thenReturn(3.0)
        whenever(medicineRepository.create(any())).thenReturn(12)
        val viewModel = createViewModel()

        val id = viewModel.addMedicine("Vitamin X 500 mg")

        assertEquals(12, id)
        val created =
            argumentCaptor<Medicine>().apply { verify(medicineRepository).create(capture()) }.firstValue
        assertEquals(Medicine.default().copy(name = "Vitamin X 500 mg", sortOrder = 3.0), created)
    }
}
