package com.futsch1.medtimer.processortests

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import com.futsch1.medtimer.core.common.di.TimeAccessModule
import com.futsch1.medtimer.core.datastore.di.DatastoreModule
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.model.UserPreferences
import com.futsch1.medtimer.database.MedicineEntity
import com.futsch1.medtimer.database.dao.MedicineDao
import com.futsch1.medtimer.database.dao.ReminderDao
import com.futsch1.medtimer.database.dao.ReminderEventDao
import com.futsch1.medtimer.database.dao.TagDao
import com.futsch1.medtimer.database.di.DatabaseModule
import com.futsch1.medtimer.database.toModel.toEntity
import com.futsch1.medtimer.database.toModel.toModel
import com.futsch1.medtimer.feature.reminders.ScheduleNextReminderNotificationProcessor
import com.futsch1.medtimer.schedulertests.TestHelper
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.UninstallModules
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.anyList
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.ArgumentMatchers.eq
import org.mockito.Mockito.never
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import javax.inject.Inject

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@UninstallModules(
    DatabaseModule::class,
    DatastoreModule::class,
    TimeAccessModule::class
)
class ScheduleNextReminderNotificationProcessorTest {
    @get:Rule
    var hiltRule = HiltAndroidRule(this)

    @Before
    fun init() {
        hiltRule.inject()
    }

    val reminderContext = TestReminderContext()

    @BindValue
    val boundAlarmManager: AlarmManager = reminderContext.alarmManagerMock

    @BindValue
    val boundNotificationManager: NotificationManager = reminderContext.notificationManagerFake.mock

    @BindValue
    val boundMedicineRepository: com.futsch1.medtimer.core.domain.repository.MedicineRepository =
        reminderContext.repositoryFakes.medicineRepositoryMock

    @BindValue
    val boundReminderRepository: com.futsch1.medtimer.core.domain.repository.ReminderRepository =
        reminderContext.repositoryFakes.reminderRepositoryMock

    @BindValue
    val boundReminderEventRepository: com.futsch1.medtimer.core.domain.repository.ReminderEventRepository =
        reminderContext.repositoryFakes.reminderEventRepositoryMock

    @BindValue
    val boundPreferencesDataSource: com.futsch1.medtimer.core.datastore.PreferencesDataSource =
        reminderContext.preferencesDataSourceMock

    @BindValue
    val boundPersistentDataDataSource: com.futsch1.medtimer.core.datastore.PersistentDataDataSource =
        reminderContext.persistentDataDataSourceMock

    @BindValue
    val boundTimeAccess: com.futsch1.medtimer.core.common.time.TimeAccess =
        object : com.futsch1.medtimer.core.common.time.TimeAccess {
            override fun systemZone(): java.time.ZoneId = java.time.ZoneId.of("UTC")
            override fun localDate(): LocalDate = reminderContext.localDate
            override fun now(): java.time.Instant = reminderContext.instant
        }

    @BindValue
    val boundMedicineRoomDatabase: com.futsch1.medtimer.database.MedicineRoomDatabase = org.mockito.Mockito.mock()

    @BindValue
    val boundMedicineDao: MedicineDao = org.mockito.Mockito.mock()

    @BindValue
    val boundReminderDao: ReminderDao = org.mockito.Mockito.mock()

    @BindValue
    val boundReminderEventDao: ReminderEventDao = org.mockito.Mockito.mock()

    @BindValue
    val boundTagDao: TagDao = org.mockito.Mockito.mock()

    @BindValue
    val boundTagRepository: com.futsch1.medtimer.core.domain.repository.TagRepository = org.mockito.Mockito.mock()

    @BindValue
    val boundDatabaseManager: com.futsch1.medtimer.database.DatabaseManager = org.mockito.Mockito.mock()

    @BindValue
    val boundBackupRepository: com.futsch1.medtimer.core.domain.repository.BackupRepository = org.mockito.Mockito.mock()

    @BindValue
    @com.futsch1.medtimer.core.datastore.di.DefaultPreferences
    val boundDefaultSharedPreferences: android.content.SharedPreferences = org.mockito.Mockito.mock()

    @BindValue
    @com.futsch1.medtimer.core.datastore.di.MedTimerPreferences
    val boundMedTimerSharedPreferences: android.content.SharedPreferences = org.mockito.Mockito.mock()

    @Inject
    lateinit var scheduleNextReminderNotificationProcessor: ScheduleNextReminderNotificationProcessor

    @Test
    fun noReminder() {
        runBlocking {
            scheduleNextReminderNotificationProcessor.scheduleNextReminder()
        }

        verify(reminderContext.alarmManagerMock, times(1)).cancel(any<PendingIntent>())
        verify(reminderContext.alarmManagerMock, never()).setAndAllowWhileIdle(anyInt(), anyLong(), any())
    }

    @Test(timeout = 5_000)
    fun processedIntervalWithEditedRemindedTimeSchedulesAfterBothTimestamps() {
        val medicineId = 1
        val reminderId = 1
        val now = LocalDate.now(ZoneOffset.UTC).plusDays(1).atTime(12, 45).toInstant(ZoneOffset.UTC)
        val processedAt = now.minusSeconds(2 * 24 * 60 * 60L + 15 * 60)
        val poisonTimestamp = now.plusSeconds(15 * 60)
        val expectedNextAlarm = poisonTimestamp.plusSeconds(24 * 60 * 60L)
        reminderContext.instant = now
        reminderContext.localDate = now.atZone(ZoneOffset.UTC).toLocalDate()

        reminderContext.repositoryFakes.medicines.add(MedicineEntity("Test").also { it.medicineId = medicineId })
        val reminder = TestHelper.buildReminder(medicineId, reminderId, "1", 24 * 60, 1).copy(
            intervalStart = processedAt,
            intervalStartsFromProcessed = true
        )
        reminderContext.repositoryFakes.reminders.add(reminder.toEntity())

        val editedEvent = TestHelper.buildReminderEvent(reminderId, poisonTimestamp)
            .copy(
                reminderEventId = 1,
                status = ReminderEvent.ReminderStatus.TAKEN,
                processedTimestamp = processedAt
            )
        reminderContext.repositoryFakes.reminderEvents.add(editedEvent.toEntity())

        var schedulingFetches = 0
        val eventRepository = reminderContext.repositoryFakes.reminderEventRepositoryMock
        `when`(runBlocking { eventRepository.getForScheduling(anyList()) }).thenAnswer {
            schedulingFetches++
            check(schedulingFetches <= 1) { "The same overdue reminder was scheduled again" }
            reminderContext.repositoryFakes.reminderEvents.map { it.toModel() }
        }

        runBlocking {
            scheduleNextReminderNotificationProcessor.scheduleNextReminder()
        }

        assertEquals(1, schedulingFetches)
        assertEquals(1, reminderContext.repositoryFakes.reminderEvents.size)
        verify(reminderContext.alarmManagerMock, times(1)).setAndAllowWhileIdle(
            eq(AlarmManager.RTC_WAKEUP),
            eq(expectedNextAlarm.toEpochMilli()),
            any()
        )
        verify(reminderContext.alarmManagerMock, never()).cancel(any<PendingIntent>())
    }

    @Test
    fun scheduleReminder() {
        reminderContext.repositoryFakes.medicines.add(MedicineEntity("Test").also { it.medicineId = 1 })
        reminderContext.repositoryFakes.reminders.add(TestHelper.buildReminder(1, 1, "1", 600, 1).toEntity())

        runBlocking {
            scheduleNextReminderNotificationProcessor.scheduleNextReminder()
        }

        verify(reminderContext.alarmManagerMock, times(1)).setAndAllowWhileIdle(anyInt(), eq(600 * 60 * 1000L), any())
    }

    @Test(timeout = 5_000)
    fun windowedIntervalWithWeekendModePastEndSchedulesNextDay() {
        // Saturday 2026-12-19 22:30 UTC
        val saturday = LocalDate.of(2026, 12, 19)
        reminderContext.localDate = saturday
        reminderContext.instant = saturday.atTime(22, 30).toInstant(ZoneOffset.UTC)
        reminderContext.userPreferences = UserPreferences.default().copy(
            weekendMode = true,
            weekendDays = setOf(DayOfWeek.SATURDAY.value.toString()),
            weekendStartTime = LocalTime.of(0, 0),
            weekendEndTime = LocalTime.of(22, 0),
        )
        reminderContext.repositoryFakes.medicines.add(MedicineEntity("Test").also { it.medicineId = 1 })
        val reminder = TestHelper.buildReminder(1, 1, "1", 120, 1).copy(
            createdTime = saturday.minusDays(2).atTime(8, 0).toInstant(ZoneOffset.UTC),
            windowedInterval = true,
            intervalStartsFromProcessed = false,
            intervalStartTimeOfDay = LocalTime.of(8, 0),
            intervalEndTimeOfDay = LocalTime.of(20, 0),
        )
        reminderContext.repositoryFakes.reminders.add(reminder.toEntity())
        reminderContext.repositoryFakes.reminderEvents.add(
            TestHelper.buildReminderEvent(1, saturday.minusDays(1).atTime(19, 0).toInstant(ZoneOffset.UTC)).toEntity()
        )

        var schedulingFetches = 0
        val eventRepository = reminderContext.repositoryFakes.reminderEventRepositoryMock
        `when`(runBlocking { eventRepository.getForScheduling(anyList()) }).thenAnswer {
            schedulingFetches++
            check(schedulingFetches <= 5) { "Windowed interval with weekend mode looped" }
            reminderContext.repositoryFakes.reminderEvents.map { it.toModel() }
        }

        runBlocking {
            scheduleNextReminderNotificationProcessor.scheduleNextReminder()
        }

        assertEquals(2, schedulingFetches)
        val expectedNextAlarm = saturday.plusDays(1).atTime(8, 0).toInstant(ZoneOffset.UTC)
        verify(reminderContext.alarmManagerMock, times(1)).setAndAllowWhileIdle(
            eq(AlarmManager.RTC_WAKEUP),
            eq(expectedNextAlarm.toEpochMilli()),
            any()
        )
    }

    @Test(timeout = 5_000)
    fun windowedIntervalWithEventAfterWindowEndSchedulesNextDay() {
        val day = LocalDate.of(2026, 12, 17)
        reminderContext.localDate = day
        reminderContext.instant = day.atTime(22, 0).toInstant(ZoneOffset.UTC)
        reminderContext.repositoryFakes.medicines.add(MedicineEntity("Test").also { it.medicineId = 1 })
        val reminder = TestHelper.buildReminder(1, 1, "1", 120, 1).copy(
            createdTime = day.minusDays(2).atTime(8, 0).toInstant(ZoneOffset.UTC),
            windowedInterval = true,
            intervalStartsFromProcessed = false,
            intervalStartTimeOfDay = LocalTime.of(8, 0),
            intervalEndTimeOfDay = LocalTime.of(20, 0),
        )
        reminderContext.repositoryFakes.reminders.add(reminder.toEntity())
        reminderContext.repositoryFakes.reminderEvents.add(
            TestHelper.buildReminderEvent(1, day.atTime(21, 0).toInstant(ZoneOffset.UTC)).toEntity()
        )

        var schedulingFetches = 0
        val eventRepository = reminderContext.repositoryFakes.reminderEventRepositoryMock
        `when`(runBlocking { eventRepository.getForScheduling(anyList()) }).thenAnswer {
            schedulingFetches++
            check(schedulingFetches <= 2) { "Windowed interval with event after window end looped" }
            reminderContext.repositoryFakes.reminderEvents.map { it.toModel() }
        }

        runBlocking {
            scheduleNextReminderNotificationProcessor.scheduleNextReminder()
        }

        assertEquals(1, schedulingFetches)
        val expectedNextAlarm = day.plusDays(1).atTime(8, 0).toInstant(ZoneOffset.UTC)
        verify(reminderContext.alarmManagerMock, times(1)).setAndAllowWhileIdle(
            eq(AlarmManager.RTC_WAKEUP),
            eq(expectedNextAlarm.toEpochMilli()),
            any()
        )
    }

    @Test(timeout = 5_000)
    fun windowedIntervalTakenEarlySchedulesAfterRemindedTime() {
        val day = LocalDate.of(2026, 12, 17)
        reminderContext.localDate = day
        reminderContext.instant = day.atTime(12, 5).toInstant(ZoneOffset.UTC)
        reminderContext.repositoryFakes.medicines.add(MedicineEntity("Test").also { it.medicineId = 1 })
        val reminder = TestHelper.buildReminder(1, 1, "1", 120, 1).copy(
            createdTime = day.minusDays(2).atTime(8, 0).toInstant(ZoneOffset.UTC),
            windowedInterval = true,
            intervalStartsFromProcessed = true,
            intervalStartTimeOfDay = LocalTime.of(8, 0),
            intervalEndTimeOfDay = LocalTime.of(20, 0),
        )
        reminderContext.repositoryFakes.reminders.add(reminder.toEntity())
        reminderContext.repositoryFakes.reminderEvents.add(
            TestHelper.buildReminderEvent(1, day.atTime(12, 0).toInstant(ZoneOffset.UTC)).copy(
                status = ReminderEvent.ReminderStatus.TAKEN,
                processedTimestamp = day.atTime(9, 30).toInstant(ZoneOffset.UTC),
            ).toEntity()
        )

        var schedulingFetches = 0
        val eventRepository = reminderContext.repositoryFakes.reminderEventRepositoryMock
        `when`(runBlocking { eventRepository.getForScheduling(anyList()) }).thenAnswer {
            schedulingFetches++
            check(schedulingFetches <= 2) { "Early taken windowed interval looped" }
            reminderContext.repositoryFakes.reminderEvents.map { it.toModel() }
        }

        runBlocking {
            scheduleNextReminderNotificationProcessor.scheduleNextReminder()
        }

        assertEquals(1, schedulingFetches)
        val expectedNextAlarm = day.atTime(14, 0).toInstant(ZoneOffset.UTC)
        verify(reminderContext.alarmManagerMock, times(1)).setAndAllowWhileIdle(
            eq(AlarmManager.RTC_WAKEUP),
            eq(expectedNextAlarm.toEpochMilli()),
            any()
        )
    }

    @Test(timeout = 5_000)
    fun processedWindowedIntervalWithEditedRemindedTimeSchedulesAfterRemindedTime() {
        val day = LocalDate.of(2026, 12, 17)
        reminderContext.localDate = day
        reminderContext.instant = day.atTime(12, 45).toInstant(ZoneOffset.UTC)
        reminderContext.repositoryFakes.medicines.add(MedicineEntity("Test").also { it.medicineId = 1 })
        val reminder = TestHelper.buildReminder(1, 1, "1", 120, 1).copy(
            createdTime = day.minusDays(2).atTime(8, 0).toInstant(ZoneOffset.UTC),
            windowedInterval = true,
            intervalStartsFromProcessed = true,
            intervalStartTimeOfDay = LocalTime.of(8, 0),
            intervalEndTimeOfDay = LocalTime.of(20, 0),
        )
        reminderContext.repositoryFakes.reminders.add(reminder.toEntity())
        reminderContext.repositoryFakes.reminderEvents.add(
            TestHelper.buildReminderEvent(1, day.atTime(13, 0).toInstant(ZoneOffset.UTC)).copy(
                status = ReminderEvent.ReminderStatus.TAKEN,
                processedTimestamp = day.minusDays(2).atTime(12, 30).toInstant(ZoneOffset.UTC),
            ).toEntity()
        )

        var schedulingFetches = 0
        val eventRepository = reminderContext.repositoryFakes.reminderEventRepositoryMock
        `when`(runBlocking { eventRepository.getForScheduling(anyList()) }).thenAnswer {
            schedulingFetches++
            check(schedulingFetches <= 2) { "Edited windowed interval looped" }
            reminderContext.repositoryFakes.reminderEvents.map { it.toModel() }
        }

        runBlocking {
            scheduleNextReminderNotificationProcessor.scheduleNextReminder()
        }

        assertEquals(1, schedulingFetches)
        val expectedNextAlarm = day.atTime(15, 0).toInstant(ZoneOffset.UTC)
        verify(reminderContext.alarmManagerMock, times(1)).setAndAllowWhileIdle(
            eq(AlarmManager.RTC_WAKEUP),
            eq(expectedNextAlarm.toEpochMilli()),
            any()
        )
    }
}