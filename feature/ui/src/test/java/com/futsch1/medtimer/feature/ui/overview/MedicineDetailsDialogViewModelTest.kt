package com.futsch1.medtimer.feature.ui.overview

import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.model.ReminderTime
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.domain.repository.MedicineRepository
import com.futsch1.medtimer.core.domain.repository.ReminderRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@OptIn(ExperimentalCoroutinesApi::class)
class MedicineDetailsDialogViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private val medicineRepository: MedicineRepository = mock()
    private val reminderRepository: ReminderRepository = mock()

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
                stock = null,
                isOutOfStock = false,
                productionDate = null,
                expirationDate = null,
                isExpired = false,
                notes = "Take with food",
                reminder = ReminderDetails(
                    type = ReminderType.TIME_BASED,
                    isActive = true,
                    instructions = null,
                    schedule = ReminderSchedule.TimeBased(weekdays = emptyList(), daysOfMonthLimited = false, cycle = null),
                ),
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
        assertEquals(12.0, state.stock?.amount)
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

    private suspend fun TestScope.detailsOf(shownReminder: Reminder): ReminderDetails {
        whenever(reminderRepository.getFlow(7)).thenReturn(flowOf(shownReminder))
        whenever(medicineRepository.getFlow(3)).thenReturn(flowOf(medicine))
        val viewModel = createViewModel()
        backgroundScope.launch { viewModel.uiState.collect {} }
        return (viewModel.uiState.value as MedicineDetailsDialogUiState.Loaded).reminder
    }

    @Test
    fun describesAContinuousIntervalByItsParts() = runTest(testDispatcher) {
        val start = Instant.parse("2026-12-01T07:00:00Z")
        val details = detailsOf(reminder.copy(time = ReminderTime(240, isDuration = true), intervalStart = start, instructions = "Take with water"))

        assertEquals(
            ReminderDetails(
                type = ReminderType.CONTINUOUS_INTERVAL,
                isActive = true,
                instructions = "Take with water",
                schedule = ReminderSchedule.Interval(everyMinutes = 240, window = IntervalWindow.Continuous(start)),
            ),
            details,
        )
    }

    @Test
    fun describesAPausedWindowedIntervalByItsDailyWindow() = runTest(testDispatcher) {
        val details = detailsOf(
            reminder.copy(
                time = ReminderTime(120, isDuration = true),
                windowedInterval = true,
                intervalStartTimeOfDay = LocalTime.of(8, 0),
                intervalEndTimeOfDay = LocalTime.of(22, 0),
                active = false,
            )
        )

        assertEquals(false, details.isActive)
        assertEquals(ReminderSchedule.Interval(120, IntervalWindow.Daily(LocalTime.of(8, 0), LocalTime.of(22, 0))), details.schedule)
    }

    @Test
    fun describesATimeBasedReminderByItsLimitsAndCycle() = runTest(testDispatcher) {
        val details = detailsOf(
            reminder.copy(
                days = listOf(DayOfWeek.FRIDAY, DayOfWeek.MONDAY),
                activeDaysOfMonth = listOf(1, 15),
                consecutiveDays = 21,
                pauseDays = 7,
                cycleStartDay = LocalDate.of(2026, 11, 1),
            )
        )

        assertEquals(
            ReminderSchedule.TimeBased(
                weekdays = listOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
                daysOfMonthLimited = true,
                cycle = Cycle(consecutiveDays = 21, pauseDays = 7, start = LocalDate.of(2026, 11, 1)),
            ),
            details.schedule,
        )
    }

    @Test
    fun allWeekdaysAndAllDaysOfTheMonthAreNoLimit() = runTest(testDispatcher) {
        val details = detailsOf(reminder.copy(days = DayOfWeek.entries.toList(), activeDaysOfMonth = (1..31).toList()))

        assertEquals(ReminderSchedule.TimeBased(weekdays = emptyList(), daysOfMonthLimited = false, cycle = null), details.schedule)
    }

    @Test
    fun describesALinkedChainByTheFirstTimeAndTheDelaysAfterIt() = runTest(testDispatcher) {
        val first = Reminder.default().copy(id = 1, time = ReminderTime(LocalTime.of(8, 0)))
        val middle = Reminder.default().copy(id = 2, linkedReminderId = 1, time = ReminderTime(30, isDuration = true))
        val last = Reminder.default().copy(id = 4, linkedReminderId = 2, time = ReminderTime(90, isDuration = true))
        whenever(reminderRepository.fetch(1)).thenReturn(first)
        whenever(reminderRepository.fetch(2)).thenReturn(middle)
        whenever(reminderRepository.fetch(4)).thenReturn(last)

        val details = detailsOf(reminder.copy(linkedReminderId = 4, time = ReminderTime(15, isDuration = true)))

        assertEquals(ReminderSchedule.Linked(LocalTime.of(8, 0), listOf(Duration.ofMinutes(30), Duration.ofMinutes(90))), details.schedule)
    }

    @Test
    fun aLinkedChainWithADeletedReminderHasNoBaseTime() = runTest(testDispatcher) {
        whenever(reminderRepository.fetch(4)).thenReturn(null)

        val details = detailsOf(reminder.copy(linkedReminderId = 4))

        assertEquals(ReminderSchedule.Linked(baseTime = null, delays = emptyList()), details.schedule)
    }

    @Test
    fun describesStockAndExpirationReminders() = runTest(testDispatcher) {
        val outOfStock = detailsOf(
            reminder.copy(outOfStockReminderType = Reminder.OutOfStockReminderType.DAILY, outOfStockThreshold = 2.0)
        )
        assertEquals(ReminderSchedule.OutOfStock(Reminder.OutOfStockReminderType.DAILY, 2.0, unit = ""), outOfStock.schedule)

        val expiration = detailsOf(reminder.copy(expirationReminderType = Reminder.ExpirationReminderType.ONCE))
        assertEquals(ReminderSchedule.Expiration(Reminder.ExpirationReminderType.ONCE), expiration.schedule)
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
