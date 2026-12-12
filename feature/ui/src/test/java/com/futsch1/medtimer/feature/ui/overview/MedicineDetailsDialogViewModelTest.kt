package com.futsch1.medtimer.feature.ui.overview

import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.model.ReminderTime
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.domain.repository.MedicineRepository
import com.futsch1.medtimer.core.domain.model.UserPreferences
import com.futsch1.medtimer.core.domain.repository.ReminderRepository
import com.futsch1.medtimer.core.ui.MedicineStringFormatter
import com.futsch1.medtimer.core.ui.ReminderSummaryFormatter
import com.futsch1.medtimer.core.ui.TimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@OptIn(ExperimentalCoroutinesApi::class)
class MedicineDetailsDialogViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private val medicineRepository: MedicineRepository = mock()
    private val reminderRepository: ReminderRepository = mock()
    private val app = RuntimeEnvironment.getApplication()
    private val preferencesDataSource: PreferencesDataSource = mock {
        on { preferences } doReturn MutableStateFlow(UserPreferences.default())
    }
    private val timeFormatter = TimeFormatter(app, preferencesDataSource)

    private val reminder = Reminder.default().copy(id = 7, medicineRelId = 3)
    private val medicine = Medicine.default().copy(id = 3, name = "Vitamin X 500 mg", notes = "Take with food")

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel() = MedicineDetailsDialogViewModel(
        reminderId = 7,
        medicineRepository = medicineRepository,
        reminderRepository = reminderRepository,
        reminderSummaryFormatter = ReminderSummaryFormatter(app, reminderRepository, medicineRepository, timeFormatter),
        medicineStringFormatter = MedicineStringFormatter(app, preferencesDataSource, timeFormatter),
        ioDispatcher = testDispatcher,
    )

    @Test
    fun loadsTheMedicineAndReminderOfTheEvent() = runTest(testDispatcher) {
        whenever(reminderRepository.getFlow(7)).thenReturn(flowOf(reminder))
        whenever(medicineRepository.getFlow(3)).thenReturn(flowOf(medicine))
        val viewModel = createViewModel()
        backgroundScope.launch { viewModel.uiState.collect {} }

        assertEquals(
            MedicineDetailsDialogUiState.Loaded(
                medicineName = "Vitamin X 500 mg",
                iconId = null,
                color = null,
                stockText = null,
                isOutOfStock = false,
                productionDate = null,
                expirationDate = null,
                isExpired = false,
                notes = "Take with food",
                reminderType = ReminderType.TIME_BASED,
                reminderSummary = listOf("Every day"),
            ),
            viewModel.uiState.value,
        )
    }

    @Test
    fun providesStockAndDatesWhenTheMedicineHasThem() = runTest(testDispatcher) {
        val expirationDate = LocalDate.now().minusDays(1)
        whenever(reminderRepository.getFlow(7)).thenReturn(flowOf(reminder))
        whenever(medicineRepository.getFlow(3)).thenReturn(
            flowOf(medicine.copy(amount = 12.0, productionDate = LocalDate.of(2025, 1, 31), expirationDate = expirationDate))
        )
        val viewModel = createViewModel()
        backgroundScope.launch { viewModel.uiState.collect {} }

        val state = viewModel.uiState.value as MedicineDetailsDialogUiState.Loaded
        assertEquals("12 left", state.stockText)
        assertEquals(LocalDate.of(2025, 1, 31), state.productionDate)
        assertEquals(expirationDate, state.expirationDate)
        assertEquals(true, state.isExpired)
    }

    @Test
    fun providesTheIconAndOnlyAnEnabledColor() = runTest(testDispatcher) {
        val medicineFlow = MutableStateFlow(medicine.copy(iconId = 5, color = COLOR, useColor = true))
        whenever(reminderRepository.getFlow(7)).thenReturn(flowOf(reminder))
        whenever(medicineRepository.getFlow(3)).thenReturn(medicineFlow)
        val viewModel = createViewModel()
        backgroundScope.launch { viewModel.uiState.collect {} }

        val state = viewModel.uiState.value as MedicineDetailsDialogUiState.Loaded
        assertEquals(5, state.iconId)
        assertEquals(COLOR, state.color)

        medicineFlow.value = medicineFlow.value.copy(useColor = false)
        assertEquals(null, (viewModel.uiState.value as MedicineDetailsDialogUiState.Loaded).color)
    }

    @Test
    fun showsTheReminderSummaryOneFactPerLine() = runTest(testDispatcher) {
        val start = Instant.parse("2026-12-01T07:00:00Z")
        whenever(reminderRepository.getFlow(7)).thenReturn(
            flowOf(reminder.copy(time = ReminderTime(240, isDuration = true), intervalStart = start, instructions = "Take with water"))
        )
        whenever(medicineRepository.getFlow(3)).thenReturn(flowOf(medicine))
        val viewModel = createViewModel()
        backgroundScope.launch { viewModel.uiState.collect {} }

        val state = viewModel.uiState.value as MedicineDetailsDialogUiState.Loaded
        assertEquals(ReminderType.CONTINUOUS_INTERVAL, state.reminderType)
        assertEquals(
            listOf("Every 4 hours", "Continuous interval starting from ${timeFormatter.toDateTimeString(start)}", "Take with water"),
            state.reminderSummary,
        )
    }

    @Test
    fun aDeletedReminderIsNotFound() = runTest(testDispatcher) {
        whenever(reminderRepository.getFlow(7)).thenReturn(flowOf(null))
        val viewModel = createViewModel()
        backgroundScope.launch { viewModel.uiState.collect {} }

        assertEquals(MedicineDetailsDialogUiState.NotFound, viewModel.uiState.value)
    }

    @Test
    fun aDeletedMedicineIsNotFound() = runTest(testDispatcher) {
        whenever(reminderRepository.getFlow(7)).thenReturn(flowOf(reminder))
        whenever(medicineRepository.getFlow(3)).thenReturn(flowOf(null))
        val viewModel = createViewModel()
        backgroundScope.launch { viewModel.uiState.collect {} }

        assertEquals(MedicineDetailsDialogUiState.NotFound, viewModel.uiState.value)
    }

    @Test
    fun followsChangesToTheMedicine() = runTest(testDispatcher) {
        val medicineFlow = MutableStateFlow<Medicine?>(medicine)
        whenever(reminderRepository.getFlow(7)).thenReturn(flowOf(reminder))
        whenever(medicineRepository.getFlow(3)).thenReturn(medicineFlow)
        val viewModel = createViewModel()
        backgroundScope.launch { viewModel.uiState.collect {} }

        medicineFlow.value = medicine.copy(notes = "Take after food")

        assertEquals("Take after food", (viewModel.uiState.value as MedicineDetailsDialogUiState.Loaded).notes)
    }

    private companion object {
        const val COLOR = 0xFF2E7D32.toInt()
    }
}
