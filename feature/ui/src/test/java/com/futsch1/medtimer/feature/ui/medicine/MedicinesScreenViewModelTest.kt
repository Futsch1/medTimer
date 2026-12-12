package com.futsch1.medtimer.feature.ui.medicine

import com.futsch1.medtimer.core.domain.repository.MedicineRepository
import com.futsch1.medtimer.feature.reminders.api.SimulatedReminders
import com.futsch1.medtimer.feature.ui.TagFilterViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.time.LocalDate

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
}
