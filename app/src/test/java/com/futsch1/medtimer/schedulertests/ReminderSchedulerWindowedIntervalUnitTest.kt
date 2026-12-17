package com.futsch1.medtimer.schedulertests

import com.futsch1.medtimer.core.common.time.TimeAccess
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.schedulertests.TestHelper.assertReminded
import org.junit.Test
import org.mockito.Mockito
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReminderSchedulerWindowedIntervalUnitTest {
    @Test
    fun scheduleWindowedIntervalReminder() {
        val mockTimeAccess: TimeAccess = Mockito.mock()
        Mockito.`when`(mockTimeAccess.systemZone()).thenReturn(ZoneId.of("Z"))
        Mockito.`when`(mockTimeAccess.localDate()).thenReturn(LocalDate.EPOCH)
        val scheduler = ReminderSchedulerUnitTest.getScheduler(mockTimeAccess)

        val medicine = TestHelper.buildTestMedicine(1, "Test")
        var reminder = TestHelper.buildReminder(1, 1, "1", 480, 1).copy(
            intervalStart = Instant.ofEpochSecond(1),
            windowedInterval = true,
            intervalStartsFromProcessed = false,
            intervalStartTimeOfDay = LocalTime.of(2, 0),
            intervalEndTimeOfDay = LocalTime.of(11, 40)
        )
        medicine.reminders.add(reminder)

        val medicineList = mutableListOf(medicine)

        val reminderEventList: MutableList<ReminderEvent> = mutableListOf()

        var scheduledReminders = scheduler.schedule(medicineList.map { it.toMedicine() }, reminderEventList)
        assertReminded(
            scheduledReminders,
            TestHelper.on(1, 120),
            medicine.toMedicine(),
            reminder
        )

        reminderEventList.add(TestHelper.buildReminderEvent(1, TestHelper.on(1, 120)))
        scheduledReminders = scheduler.schedule(medicineList.map { it.toMedicine() }, reminderEventList)
        assertReminded(
            scheduledReminders,
            TestHelper.on(1, 600),
            medicine.toMedicine(),
            reminder
        )

        reminderEventList.add(TestHelper.buildReminderEvent(1, TestHelper.on(1, 600)))
        scheduledReminders = scheduler.schedule(medicineList.map { it.toMedicine() }, reminderEventList)
        assertReminded(
            scheduledReminders,
            TestHelper.on(2, 120),
            medicine.toMedicine(),
            reminder
        )

        reminder = reminder.copy(intervalStartsFromProcessed = true)
        medicine.reminders[0] = reminder
        scheduledReminders = scheduler.schedule(medicineList.map { it.toMedicine() }, reminderEventList)
        assertEquals(0, scheduledReminders.size)

        Mockito.`when`(mockTimeAccess.localDate()).thenReturn(LocalDate.EPOCH.plusDays(1))
        reminderEventList.add(
            TestHelper.buildReminderEvent(1, TestHelper.on(2, 120)).copy(processedTimestamp = TestHelper.on(2, 121))
        )
        scheduledReminders = scheduler.schedule(medicineList.map { it.toMedicine() }, reminderEventList)
        assertReminded(
            scheduledReminders,
            TestHelper.on(2, 601),
            medicine.toMedicine(),
            reminder
        )

        reminderEventList[2] = reminderEventList[2].copy(processedTimestamp = TestHelper.on(2, 601))
        scheduledReminders = scheduler.schedule(medicineList.map { it.toMedicine() }, reminderEventList)
        assertReminded(
            scheduledReminders,
            TestHelper.on(3, 120),
            medicine.toMedicine(),
            reminder
        )
    }

    @Test
    fun scheduleWindowedIntervalReminderPause() {
        val scheduler = ReminderSchedulerUnitTest.getScheduler(3)

        val fullMedicine = TestHelper.buildTestMedicine(1, "Test")
        val reminder = TestHelper.buildReminder(1, 1, "1", 480, 1).copy(
            intervalStart = Instant.ofEpochSecond(1),
            windowedInterval = true,
            intervalStartsFromProcessed = false,
            intervalStartTimeOfDay = LocalTime.of(2, 0),
            intervalEndTimeOfDay = LocalTime.of(11, 40)
        )
        fullMedicine.reminders.add(reminder)

        val medicineList = listOf(fullMedicine)

        val reminderEventList: MutableList<ReminderEvent> = mutableListOf()
        reminderEventList.add(TestHelper.buildReminderEvent(1, TestHelper.on(1, 130)))

        val scheduledReminders = scheduler.schedule(medicineList.map { it.toMedicine() }, reminderEventList)
        assertReminded(
            scheduledReminders,
            TestHelper.on(4, 120),
            fullMedicine.toMedicine(),
            reminder
        )
    }

    @Test
    fun scheduleWindowedIntervalReminderCreated() {
        val scheduler = ReminderSchedulerUnitTest.getScheduler(0)

        val medicine = TestHelper.buildTestMedicine(1, "Test")
        val reminder = TestHelper.buildReminder(1, 1, "1", 480, 1).copy(
            createdTime = TestHelper.on(1, 130),
            intervalStart = Instant.ofEpochSecond(1),
            windowedInterval = true,
            intervalStartsFromProcessed = false,
            intervalStartTimeOfDay = LocalTime.of(2, 0),
            intervalEndTimeOfDay = LocalTime.of(11, 40)
        )
        medicine.reminders.add(reminder)

        val medicineList = mutableListOf(medicine)

        val reminderEventList: MutableList<ReminderEvent> = mutableListOf()

        val scheduledReminders = scheduler.schedule(medicineList.map { it.toMedicine() }, reminderEventList)
        assertReminded(
            scheduledReminders,
            TestHelper.on(2, 120),
            medicine.toMedicine(),
            reminder
        )
    }

    @Test
    fun scheduleWindowedIntervalReminderNextDay() {
        val mockTimeAccess: TimeAccess = Mockito.mock()
        Mockito.`when`(mockTimeAccess.systemZone()).thenReturn(ZoneId.of("Z"))
        Mockito.`when`(mockTimeAccess.localDate()).thenReturn(LocalDate.EPOCH)
        val scheduler = ReminderSchedulerUnitTest.getScheduler(mockTimeAccess)

        val medicine = TestHelper.buildTestMedicine(1, "Test")
        val reminder = TestHelper.buildReminder(1, 1, "1", 600, 1).copy(
            intervalStart = Instant.ofEpochSecond(1),
            windowedInterval = true,
            intervalStartsFromProcessed = false,
            intervalStartTimeOfDay = LocalTime.of(16, 40),
            intervalEndTimeOfDay = LocalTime.of(3, 20)
        )
        medicine.reminders.add(reminder)

        val medicineList = mutableListOf(medicine)

        val reminderEventList: MutableList<ReminderEvent> = mutableListOf()

        var scheduledReminders = scheduler.schedule(medicineList.map { it.toMedicine() }, reminderEventList)
        assertReminded(
            scheduledReminders,
            TestHelper.on(1, 1000),
            medicine.toMedicine(),
            reminder
        )

        reminderEventList.add(TestHelper.buildReminderEvent(1, TestHelper.on(1, 1000)))
        scheduledReminders = scheduler.schedule(medicineList.map { it.toMedicine() }, reminderEventList)
        assertReminded(
            scheduledReminders,
            TestHelper.on(2, 160),
            medicine.toMedicine(),
            reminder
        )

        reminderEventList.add(TestHelper.buildReminderEvent(1, TestHelper.on(2, 160)))
        scheduledReminders = scheduler.schedule(medicineList.map { it.toMedicine() }, reminderEventList)

        assertReminded(
            scheduledReminders,
            TestHelper.on(2, 1000),
            medicine.toMedicine(),
            reminder
        )

        reminderEventList.add(TestHelper.buildReminderEvent(1, TestHelper.on(2, 1000)))
        Mockito.`when`(mockTimeAccess.localDate()).thenReturn(LocalDate.EPOCH.plusDays(1))
        scheduledReminders = scheduler.schedule(medicineList.map { it.toMedicine() }, reminderEventList)

        assertReminded(
            scheduledReminders,
            TestHelper.on(3, 160),
            medicine.toMedicine(),
            reminder
        )

        reminderEventList.add(TestHelper.buildReminderEvent(1, TestHelper.on(3, 160)))
        scheduledReminders = scheduler.schedule(medicineList.map { it.toMedicine() }, reminderEventList)

        assertReminded(
            scheduledReminders,
            TestHelper.on(3, 1000),
            medicine.toMedicine(),
            reminder
        )
    }

    @Test
    fun windowedIntervalStartsFromProcessedDoesNotLoopOnUnprocessedEvent() {
        val mockTimeAccess: TimeAccess = Mockito.mock()
        Mockito.`when`(mockTimeAccess.systemZone()).thenReturn(ZoneId.of("Z"))
        Mockito.`when`(mockTimeAccess.localDate()).thenReturn(LocalDate.EPOCH)
        val scheduler = ReminderSchedulerUnitTest.getScheduler(mockTimeAccess)

        val medicine = TestHelper.buildTestMedicine(1, "Test")
        val reminder = TestHelper.buildReminder(1, 1, "1", 60, 1).copy(
            intervalStart = Instant.ofEpochSecond(1),
            windowedInterval = true,
            intervalStartsFromProcessed = true,
            intervalStartTimeOfDay = LocalTime.of(0, 0),
            intervalEndTimeOfDay = LocalTime.of(23, 59)
        )
        medicine.reminders.add(reminder)

        val processedTime = TestHelper.on(1, 120)
        val processedEvent = TestHelper.buildReminderEvent(1, processedTime).copy(
            processedTimestamp = processedTime,
            status = ReminderEvent.ReminderStatus.TAKEN
        )

        var scheduledReminders = scheduler.schedule(
            listOf(medicine.toMedicine()),
            listOf(processedEvent)
        )
        assertEquals(1, scheduledReminders.size)
        assertEquals(processedTime.plusSeconds(60 * 60L), scheduledReminders[0].timestamp)

        val unprocessedEvent = TestHelper.buildReminderEvent(1, processedTime.plusSeconds(60 * 60L))
        scheduledReminders = scheduler.schedule(
            listOf(medicine.toMedicine()),
            listOf(processedEvent, unprocessedEvent)
        )

        assertTrue(
            scheduledReminders.isEmpty(),
            "An unprocessed event at the next windowed interval must block re-scheduling, " +
                    "otherwise the notification loop would fire continuously"
        )
    }


    @Test
    fun scheduleIntervalAfterEnd() {
        val mockTimeAccess: TimeAccess = Mockito.mock()
        Mockito.`when`(mockTimeAccess.systemZone()).thenReturn(ZoneId.of("Z"))
        Mockito.`when`(mockTimeAccess.localDate()).thenReturn(LocalDate.EPOCH.plusDays(1))
        val scheduler = ReminderSchedulerUnitTest.getScheduler(mockTimeAccess)

        val medicine = TestHelper.buildTestMedicine(1, "Test")
        val reminder = TestHelper.buildReminder(1, 1, "1", 12 * 60, 1).copy(
            intervalStart = Instant.ofEpochSecond(1),
            windowedInterval = true,
            intervalStartsFromProcessed = true,
            intervalStartTimeOfDay = LocalTime.of(5, 0),
            intervalEndTimeOfDay = LocalTime.of(23, 59)
        )
        medicine.reminders.add(reminder)

        val processedEvents = listOf(
            TestHelper.buildReminderEvent(1, TestHelper.on(1, 5 * 60)).copy(
                processedTimestamp = TestHelper.on(1, 5 * 60),
                status = ReminderEvent.ReminderStatus.TAKEN
            ), TestHelper.buildReminderEvent(1, TestHelper.on(2, 10)).copy(
                processedTimestamp = TestHelper.on(2, 10),
                status = ReminderEvent.ReminderStatus.TAKEN
            )
        )

        val scheduledReminders = scheduler.schedule(
            listOf(medicine.toMedicine()),
            processedEvents
        )
        assertEquals(1, scheduledReminders.size)
        assertEquals(TestHelper.on(2, 5 * 60), scheduledReminders[0].timestamp)

    }

    @Test
    fun `should continue windowed intervals after a reminder is processed after midnight`() {
        val mockTimeAccess: TimeAccess = Mockito.mock()
        Mockito.`when`(mockTimeAccess.systemZone()).thenReturn(ZoneId.of("Z"))
        Mockito.`when`(mockTimeAccess.localDate()).thenReturn(LocalDate.EPOCH.plusDays(1))
        val scheduler = ReminderSchedulerUnitTest.getScheduler(mockTimeAccess)

        val medicine = TestHelper.buildTestMedicine(1, "Test")
        val reminder = TestHelper.buildReminder(1, 1, "1", 12 * 60, 1).copy(
            intervalStart = Instant.ofEpochSecond(1),
            windowedInterval = true,
            intervalStartsFromProcessed = true,
            intervalStartTimeOfDay = LocalTime.of(5, 0),
            intervalEndTimeOfDay = LocalTime.of(23, 59)
        )
        medicine.reminders.add(reminder)

        val reminderEvents = mutableListOf(
            TestHelper.buildReminderEvent(1, TestHelper.on(1, 5 * 60)).copy(
                processedTimestamp = TestHelper.on(1, 5 * 60),
                status = ReminderEvent.ReminderStatus.TAKEN
            ),
            TestHelper.buildReminderEvent(1, TestHelper.on(1, 17 * 60)).copy(
                processedTimestamp = TestHelper.on(2, 10),
                status = ReminderEvent.ReminderStatus.TAKEN
            )
        )

        var scheduledReminders = scheduler.schedule(listOf(medicine.toMedicine()), reminderEvents)
        assertReminded(scheduledReminders, TestHelper.on(2, 5 * 60), medicine.toMedicine(), reminder)

        reminderEvents.add(
            TestHelper.buildReminderEvent(1, TestHelper.on(2, 5 * 60)).copy(
                processedTimestamp = TestHelper.on(2, 5 * 60),
                status = ReminderEvent.ReminderStatus.TAKEN
            )
        )
        scheduledReminders = scheduler.schedule(listOf(medicine.toMedicine()), reminderEvents)
        assertReminded(scheduledReminders, TestHelper.on(2, 17 * 60), medicine.toMedicine(), reminder)

        reminderEvents.add(
            TestHelper.buildReminderEvent(1, TestHelper.on(2, 17 * 60)).copy(
                processedTimestamp = TestHelper.on(2, 17 * 60),
                status = ReminderEvent.ReminderStatus.TAKEN
            )
        )
        Mockito.`when`(mockTimeAccess.localDate()).thenReturn(LocalDate.EPOCH.plusDays(2))
        scheduledReminders = scheduler.schedule(listOf(medicine.toMedicine()), reminderEvents)
        assertReminded(scheduledReminders, TestHelper.on(3, 5 * 60), medicine.toMedicine(), reminder)
    }

    @Test
    fun `should keep scheduling within an overnight window after midnight`() {
        val mockTimeAccess: TimeAccess = Mockito.mock()
        Mockito.`when`(mockTimeAccess.systemZone()).thenReturn(ZoneId.of("Z"))
        Mockito.`when`(mockTimeAccess.localDate()).thenReturn(LocalDate.EPOCH.plusDays(1))
        val scheduler = ReminderSchedulerUnitTest.getScheduler(mockTimeAccess)

        val medicine = TestHelper.buildTestMedicine(1, "Test")
        val reminder = TestHelper.buildReminder(1, 1, "1", 60, 1).copy(
            intervalStart = Instant.ofEpochSecond(1),
            windowedInterval = true,
            intervalStartsFromProcessed = true,
            intervalStartTimeOfDay = LocalTime.of(16, 40),
            intervalEndTimeOfDay = LocalTime.of(3, 20)
        )
        medicine.reminders.add(reminder)

        val lateProcessedEvent = TestHelper.buildReminderEvent(1, TestHelper.on(1, 23 * 60)).copy(
            processedTimestamp = TestHelper.on(2, 90),
            status = ReminderEvent.ReminderStatus.TAKEN
        )

        val scheduledReminders = scheduler.schedule(listOf(medicine.toMedicine()), listOf(lateProcessedEvent))

        assertReminded(scheduledReminders, TestHelper.on(2, 2 * 60 + 30), medicine.toMedicine(), reminder)
    }

    @Test
    fun `should start the next overnight window when the next interval falls outside the previous window`() {
        val mockTimeAccess: TimeAccess = Mockito.mock()
        Mockito.`when`(mockTimeAccess.systemZone()).thenReturn(ZoneId.of("Z"))
        Mockito.`when`(mockTimeAccess.localDate()).thenReturn(LocalDate.EPOCH.plusDays(1))
        val scheduler = ReminderSchedulerUnitTest.getScheduler(mockTimeAccess)

        val medicine = TestHelper.buildTestMedicine(1, "Test")
        val reminder = TestHelper.buildReminder(1, 1, "1", 4 * 60, 1).copy(
            intervalStart = Instant.ofEpochSecond(1),
            windowedInterval = true,
            intervalStartsFromProcessed = true,
            intervalStartTimeOfDay = LocalTime.of(16, 40),
            intervalEndTimeOfDay = LocalTime.of(3, 20)
        )
        medicine.reminders.add(reminder)

        val lateProcessedEvent = TestHelper.buildReminderEvent(1, TestHelper.on(1, 23 * 60)).copy(
            processedTimestamp = TestHelper.on(2, 90),
            status = ReminderEvent.ReminderStatus.TAKEN
        )

        val scheduledReminders = scheduler.schedule(listOf(medicine.toMedicine()), listOf(lateProcessedEvent))

        assertReminded(scheduledReminders, TestHelper.on(2, 16 * 60 + 40), medicine.toMedicine(), reminder)
    }

    @Test
    fun `should schedule next window when last event is after window end`() {
        val mockTimeAccess: TimeAccess = Mockito.mock()
        Mockito.`when`(mockTimeAccess.systemZone()).thenReturn(ZoneId.of("Z"))
        Mockito.`when`(mockTimeAccess.localDate()).thenReturn(LocalDate.EPOCH)
        val scheduler = ReminderSchedulerUnitTest.getScheduler(mockTimeAccess)

        val medicine = TestHelper.buildTestMedicine(1, "Test")
        val reminder = TestHelper.buildReminder(1, 1, "1", 120, 1).copy(
            intervalStart = Instant.ofEpochSecond(1),
            windowedInterval = true,
            intervalStartsFromProcessed = false,
            intervalStartTimeOfDay = LocalTime.of(8, 0),
            intervalEndTimeOfDay = LocalTime.of(20, 0)
        )
        medicine.reminders.add(reminder)

        val eventAfterEnd = TestHelper.buildReminderEvent(1, TestHelper.on(1, 21 * 60))
        val scheduledReminders = scheduler.schedule(listOf(medicine.toMedicine()), listOf(eventAfterEnd))

        assertReminded(scheduledReminders, TestHelper.on(2, 8 * 60), medicine.toMedicine(), reminder)
    }

    @Test
    fun `should not schedule before reminded time when windowed interval is taken early`() {
        val mockTimeAccess: TimeAccess = Mockito.mock()
        Mockito.`when`(mockTimeAccess.systemZone()).thenReturn(ZoneId.of("Z"))
        Mockito.`when`(mockTimeAccess.localDate()).thenReturn(LocalDate.EPOCH)
        val scheduler = ReminderSchedulerUnitTest.getScheduler(mockTimeAccess)

        val medicine = TestHelper.buildTestMedicine(1, "Test")
        val reminder = TestHelper.buildReminder(1, 1, "1", 120, 1).copy(
            intervalStart = Instant.ofEpochSecond(1),
            windowedInterval = true,
            intervalStartsFromProcessed = true,
            intervalStartTimeOfDay = LocalTime.of(8, 0),
            intervalEndTimeOfDay = LocalTime.of(20, 0)
        )
        medicine.reminders.add(reminder)

        val earlyTakenEvent = TestHelper.buildReminderEvent(1, TestHelper.on(1, 12 * 60)).copy(
            processedTimestamp = TestHelper.on(1, 9 * 60 + 30),
            status = ReminderEvent.ReminderStatus.TAKEN
        )
        val scheduledReminders = scheduler.schedule(listOf(medicine.toMedicine()), listOf(earlyTakenEvent))

        assertReminded(scheduledReminders, TestHelper.on(1, 14 * 60), medicine.toMedicine(), reminder)
    }

    @Test
    fun `should schedule after future edited event in windowed interval`() {
        val mockTimeAccess: TimeAccess = Mockito.mock()
        Mockito.`when`(mockTimeAccess.systemZone()).thenReturn(ZoneId.of("Z"))
        Mockito.`when`(mockTimeAccess.localDate()).thenReturn(LocalDate.EPOCH)
        val scheduler = ReminderSchedulerUnitTest.getScheduler(mockTimeAccess)

        val medicine = TestHelper.buildTestMedicine(1, "Test")
        val reminder = TestHelper.buildReminder(1, 1, "1", 120, 1).copy(
            intervalStart = Instant.ofEpochSecond(1),
            windowedInterval = true,
            intervalStartsFromProcessed = true,
            intervalStartTimeOfDay = LocalTime.of(8, 0),
            intervalEndTimeOfDay = LocalTime.of(20, 0)
        )
        medicine.reminders.add(reminder)

        val futureEditedEvent = TestHelper.buildReminderEvent(1, TestHelper.on(3, 15 * 60)).copy(
            processedTimestamp = TestHelper.on(1, 10 * 60),
            status = ReminderEvent.ReminderStatus.TAKEN
        )
        val scheduledReminders = scheduler.schedule(listOf(medicine.toMedicine()), listOf(futureEditedEvent))

        assertReminded(scheduledReminders, TestHelper.on(3, 17 * 60), medicine.toMedicine(), reminder)
    }
}
