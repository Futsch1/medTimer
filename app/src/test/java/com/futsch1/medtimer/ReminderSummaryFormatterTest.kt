package com.futsch1.medtimer

import android.app.AlarmManager
import android.app.NotificationManager
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.model.ReminderTime
import com.futsch1.medtimer.core.domain.model.UserPreferences
import com.futsch1.medtimer.core.domain.repository.MedicineRepository
import com.futsch1.medtimer.core.domain.repository.ReminderRepository
import com.futsch1.medtimer.core.ui.ReminderSummaryFormatter
import com.futsch1.medtimer.core.ui.TimeFormatter
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.MockedStatic
import org.mockito.Mockito.mockStatic
import org.mockito.Mockito.`when`
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = HiltTestApplication::class)
@HiltAndroidTest
class ReminderSummaryFormatterTest {
    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @BindValue
    val mockAlarmManager: AlarmManager = mock()

    @BindValue
    val mockNotificationManager: NotificationManager = mock()

    @BindValue
    val mockPreferenceDataSource: PreferencesDataSource = mock()

    private lateinit var mockReminderRepository: ReminderRepository
    private lateinit var mockMedicineRepository: MedicineRepository
    private lateinit var formatter: ReminderSummaryFormatter
    private lateinit var timeFormatter: TimeFormatter

    @Before
    fun setUp() {
        hiltRule.inject()
        mockReminderRepository = mock()
        mockMedicineRepository = mock()
        val app = RuntimeEnvironment.getApplication()
        val preferences = MutableStateFlow(UserPreferences.default())
        `when`(mockPreferenceDataSource.preferences).thenReturn(preferences)
        timeFormatter = TimeFormatter(app, mockPreferenceDataSource)
        formatter = ReminderSummaryFormatter(app, mockReminderRepository, mockMedicineRepository, timeFormatter)
    }

    @Test
    fun testFormatReminderSummaryInactive() = runBlocking {
        val medicine = Medicine.default()
        var reminder = Reminder.default().copy(medicineRelId = 1, active = false)

        assertEquals("Inactive, Every day", formatter.formatReminderSummary(reminder, medicine))

        reminder =
            reminder.copy(active = true, periodStart = LocalDate.of(2023, 1, 2), periodEnd = LocalDate.of(2023, 1, 4))
        val dateBefore = LocalDate.of(2023, 1, 1)
        val dateIn = LocalDate.of(2023, 1, 2)
        val mockedLocalDate: MockedStatic<LocalDate> = mockStatic(LocalDate::class.java)

        mockedLocalDate.`when`<LocalDate> { LocalDate.now() }.thenReturn(dateBefore)
        assertEquals("Inactive, Every day", formatter.formatReminderSummary(reminder, medicine))

        mockedLocalDate.`when`<LocalDate> { LocalDate.now() }.thenReturn(dateIn)
        assertEquals("Every day", formatter.formatReminderSummary(reminder, medicine))

        mockedLocalDate.close()
    }

    @Test
    fun testFormatReminderSummaryLimited() = runBlocking {
        val medicine = Medicine.default()
        var reminder = Reminder.default().copy(days = listOf(DayOfWeek.SUNDAY))

        assertEquals("Limited to some weekdays", formatter.formatReminderSummary(reminder, medicine))

        reminder = reminder.copy(activeDaysOfMonth = listOf(1))
        assertEquals(
            "Limited to some weekdays, Limited to some days of the month",
            formatter.formatReminderSummary(reminder, medicine)
        )

        reminder = reminder.copy(days = emptyList())
        assertEquals(
            "Limited to some days of the month, Every day",
            formatter.formatReminderSummary(reminder, medicine)
        )
    }

    @Test
    fun testFormatReminderSummaryCyclic() = runBlocking {
        val medicine = Medicine.default()
        val reminder =
            Reminder.default().copy(consecutiveDays = 4, pauseDays = 5, cycleStartDay = LocalDate.of(2024, 10, 4))
        assertEquals(
            "Cyclic reminder 4/5, first cycle start 10/4/24",
            formatter.formatReminderSummary(reminder, medicine)
        )
    }

    @Test
    fun testFormatReminderSummaryInstructions() = runBlocking {
        val medicine = Medicine.default()
        val reminder = Reminder.default().copy(active = false, instructions = "3")
        assertEquals("Inactive, Every day, 3", formatter.formatReminderSummary(reminder, medicine))
    }

    @Test
    fun testFormatReminderSummaryLinked() {
        val medicine = Medicine.default()
        var sourceReminder = Reminder.default()
        val sourceSourceReminder = Reminder.default()
        runBlocking {
            `when`(mockReminderRepository.fetch(2)).thenReturn(sourceReminder)
        }
        runBlocking {
            `when`(mockReminderRepository.fetch(3)).thenReturn(sourceSourceReminder)
        }

        val reminder = Reminder.default().copy(linkedReminderId = 2)

        runBlocking {
            assertEquals("After reminder at 8:00 AM", formatter.formatReminderSummary(reminder, medicine))
        }

        sourceReminder = sourceReminder.copy(linkedReminderId = 3, time = ReminderTime(3, isDuration = true))
        runBlocking {
            `when`(mockReminderRepository.fetch(2)).thenReturn(sourceReminder)
        }
        runBlocking {
            assertEquals("After reminder at 8:00 AM + 0:03", formatter.formatReminderSummary(reminder, medicine))
        }
    }

    @Test
    fun testFormatReminderSummaryLinkedLabelsMedicineTransitions() = runBlocking {
        val medicineA = Medicine.default().copy(id = 1, name = "Medicine A")
        val medicineB = Medicine.default().copy(id = 2, name = "Medicine B")
        val root = Reminder.default().copy(id = 1, medicineRelId = medicineA.id)
        val linkedInB = Reminder.default().copy(
            id = 2,
            medicineRelId = medicineB.id,
            linkedReminderId = root.id,
            time = ReminderTime(120, isDuration = true),
        )
        val reminder = Reminder.default().copy(id = 3, medicineRelId = medicineB.id, linkedReminderId = linkedInB.id)
        `when`(mockReminderRepository.fetch(linkedInB.id)).thenReturn(linkedInB)
        `when`(mockReminderRepository.fetch(root.id)).thenReturn(root)
        `when`(mockMedicineRepository.fetch(medicineA.id)).thenReturn(medicineA)

        assertEquals(
            "After reminder at 8:00 AM (Medicine A) + 2:00 (Medicine B)",
            formatter.formatReminderSummary(reminder, medicineB),
        )
    }

    @Test
    fun testFormatReminderSummaryOutOfStockIncludesReminderUnit() = runBlocking {
        val doseReminder = Reminder.default().copy(amount = "1 pill")
        val medicine = Medicine.default().copy(reminders = listOf(doseReminder))
        val reminder = Reminder.default().copy(
            outOfStockReminderType = Reminder.OutOfStockReminderType.ONCE,
            outOfStockThreshold = 2.0
        )

        assertEquals("Once when falling below threshold 2 pills", formatter.formatReminderSummary(reminder, medicine))
    }

    @Test
    fun testFormatReminderSummaryInterval() = runBlocking {
        val medicine = Medicine.default()
        val reminder = Reminder.default()
            .copy(time = ReminderTime(2, isDuration = true), intervalStart = Instant.ofEpochSecond(60))

        assertEquals(
            "Every 2 minutes, Continuous interval starting from 1/1/70 1:01 AM",
            formatter.formatReminderSummary(reminder, medicine)
        )
    }

    @Test
    fun testFormatReminderSummaryLinesSplitsIntoFacts() = runBlocking {
        val medicine = Medicine.default()
        val reminder = Reminder.default().copy(
            medicineRelId = 1,
            expirationReminderType = Reminder.ExpirationReminderType.DAILY,
            instructions = "Take with water",
        )

        val lines = formatter.formatReminderSummaryLines(reminder, medicine)

        assertEquals(listOf("Expiration date", "Daily", "Take with water"), lines)
        assertEquals(lines.joinToString(", "), formatter.formatReminderSummary(reminder, medicine))
    }
}
