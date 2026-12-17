package com.futsch1.medtimer.processortests

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.SharedPreferences
import com.futsch1.medtimer.core.common.di.TimeAccessModule
import com.futsch1.medtimer.core.common.time.TimeAccess
import com.futsch1.medtimer.core.datastore.PersistentDataDataSource
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.datastore.di.DatastoreModule
import com.futsch1.medtimer.core.datastore.di.DefaultPreferences
import com.futsch1.medtimer.core.datastore.di.MedTimerPreferences
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.model.ReminderTime
import com.futsch1.medtimer.core.domain.model.UserPreferences
import com.futsch1.medtimer.core.domain.repository.BackupRepository
import com.futsch1.medtimer.core.domain.repository.MedicineRepository
import com.futsch1.medtimer.core.domain.repository.ReminderEventRepository
import com.futsch1.medtimer.core.domain.repository.ReminderRepository
import com.futsch1.medtimer.core.domain.repository.TagRepository
import com.futsch1.medtimer.database.DatabaseManager
import com.futsch1.medtimer.database.MedicineEntity
import com.futsch1.medtimer.database.MedicineRoomDatabase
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
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.ArgumentMatchers.anyDouble
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.anyList
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import javax.inject.Inject
import kotlin.random.Random

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@UninstallModules(
    DatabaseModule::class,
    DatastoreModule::class,
    TimeAccessModule::class
)
class SchedulingLoopFuzzTest {
    @get:Rule
    var hiltRule = HiltAndroidRule(this)

    val reminderContext = TestReminderContext()
    var zoneId: ZoneId = ZoneOffset.UTC

    @BindValue
    val boundAlarmManager: AlarmManager = reminderContext.alarmManagerMock

    @BindValue
    val boundNotificationManager: NotificationManager = reminderContext.notificationManagerFake.mock

    @BindValue
    val boundMedicineRepository: MedicineRepository = reminderContext.repositoryFakes.medicineRepositoryMock

    @BindValue
    val boundReminderRepository: ReminderRepository = reminderContext.repositoryFakes.reminderRepositoryMock

    @BindValue
    val boundReminderEventRepository: ReminderEventRepository = reminderContext.repositoryFakes.reminderEventRepositoryMock

    @BindValue
    val boundPreferencesDataSource: PreferencesDataSource = reminderContext.preferencesDataSourceMock

    @BindValue
    val boundPersistentDataDataSource: PersistentDataDataSource = reminderContext.persistentDataDataSourceMock

    @BindValue
    val boundTimeAccess: TimeAccess =
        object : TimeAccess {
            override fun systemZone(): ZoneId = zoneId
            override fun localDate(): LocalDate = reminderContext.localDate
            override fun now(): Instant = reminderContext.instant
        }

    @BindValue
    val boundMedicineRoomDatabase: MedicineRoomDatabase = mock()

    @BindValue
    val boundMedicineDao: MedicineDao = mock()

    @BindValue
    val boundReminderDao: ReminderDao = mock()

    @BindValue
    val boundReminderEventDao: ReminderEventDao = mock()

    @BindValue
    val boundTagDao: TagDao = mock()

    @BindValue
    val boundTagRepository: TagRepository = mock()

    @BindValue
    val boundDatabaseManager: DatabaseManager = mock()

    @BindValue
    val boundBackupRepository: BackupRepository = mock()

    @BindValue
    @DefaultPreferences
    val boundDefaultSharedPreferences: SharedPreferences = mock()

    @BindValue
    @MedTimerPreferences
    val boundMedTimerSharedPreferences: SharedPreferences = mock()

    @Inject
    lateinit var scheduleNextReminderNotificationProcessor: ScheduleNextReminderNotificationProcessor

    @Before
    fun init() {
        hiltRule.inject()
        `when`(runBlocking { reminderContext.repositoryFakes.medicineRepositoryMock.decreaseStock(anyInt(), anyDouble()) }).thenAnswer {
            val medicineId = it.arguments[0] as Int
            val amount = it.arguments[1] as Double
            val idx = reminderContext.repositoryFakes.medicines.indexOfFirst { m -> m.medicineId == medicineId }
            if (idx >= 0) {
                val medicine = reminderContext.repositoryFakes.medicines[idx]
                medicine.amount = (medicine.amount - amount).coerceAtLeast(0.0)
                reminderContext.repositoryFakes.buildMedicines().firstOrNull { built -> built.id == medicineId }
            } else {
                null
            }
        }
        `when`(runBlocking { reminderContext.repositoryFakes.reminderEventRepositoryMock.getLast(anyInt()) }).thenAnswer {
            val reminderId = it.arguments[0] as Int
            reminderContext.repositoryFakes.reminderEvents
                .filter { event -> event.reminderId == reminderId }
                .maxByOrNull { event -> event.remindedTimestamp }
                ?.toModel()
        }
    }

    @Test(timeout = 30_000)
    fun `fuzz all reminder combinations terminate without scheduling loops`() {
        val random = Random(42)
        val zones = listOf(ZoneOffset.UTC, ZoneId.of("Europe/Berlin"), ZoneId.of("America/New_York"))
        val baseDates = listOf(
            LocalDate.of(2026, 3, 29),
            LocalDate.of(2026, 10, 25),
            LocalDate.of(2026, 12, 19),
            LocalDate.of(2026, 12, 17)
        )

        for (caseIdx in 0 until 2000) {
            reminderContext.repositoryFakes.medicines.clear()
            reminderContext.repositoryFakes.reminders.clear()
            reminderContext.repositoryFakes.reminderEvents.clear()
            reminderContext.notificationManagerFake.activeNotifications.clear()

            zoneId = zones[random.nextInt(zones.size)]
            val date = baseDates[random.nextInt(baseDates.size)]
            val nowTime = LocalTime.of(random.nextInt(24), random.nextInt(60), random.nextInt(60))
            reminderContext.localDate = date
            reminderContext.instant = date.atTime(nowTime).atZone(zoneId).toInstant()

            reminderContext.userPreferences = UserPreferences.default().copy(
                weekendMode = random.nextBoolean(),
                weekendStartTime = LocalTime.of(random.nextInt(24), random.nextInt(60)),
                weekendEndTime = LocalTime.of(random.nextInt(24), random.nextInt(60)),
                weekendDays = DayOfWeek.entries.filter { random.nextBoolean() }.map { it.value.toString() }.toSet(),
                combineNotifications = random.nextBoolean(),
                repeatReminders = random.nextBoolean(),
            )

            val medicineCount = random.nextInt(1, 3)
            for (medicineId in 1..medicineCount) {
                reminderContext.repositoryFakes.medicines.add(
                    MedicineEntity("Med$medicineId").also {
                        it.medicineId = medicineId
                        it.amount = if (random.nextBoolean()) random.nextInt(0, 10).toDouble() else 0.0
                        it.expirationDate =
                            if (random.nextBoolean()) date.plusDays(random.nextInt(-2, 5).toLong()).toEpochDay() else 0L
                    }
                )
            }

            val createdReminders = populateRandomReminders(random, medicineCount, date)
            installBoundedGetForScheduling(caseIdx, date, nowTime, createdReminders)

            runBlocking {
                scheduleNextReminderNotificationProcessor.scheduleNextReminder()
            }
        }
    }

    private fun populateRandomReminders(
        random: Random,
        medicineCount: Int,
        date: LocalDate
    ): List<Reminder> {
        val reminderCount = random.nextInt(1, 5)
        val createdReminders = mutableListOf<Reminder>()
        for (reminderId in 1..reminderCount) {
            val medicineId = random.nextInt(1, medicineCount + 1)
            val created = date.minusDays(random.nextInt(0, 5).toLong()).atTime(random.nextInt(24), 0).atZone(zoneId).toInstant()
            val base = Reminder.default().copy(
                id = reminderId,
                medicineRelId = medicineId,
                createdTime = created,
                amount = "1",
                active = true,
                automaticallyTaken = random.nextInt(4) == 0,
                periodStart = if (random.nextInt(4) == 0) date.plusDays(random.nextInt(-3, 3).toLong()) else LocalDate.EPOCH,
                periodEnd = if (random.nextInt(4) == 0) date.plusDays(random.nextInt(-1, 5).toLong()) else LocalDate.EPOCH,
            )
            val reminder = randomReminderOfType(random, base, date, createdReminders)
            createdReminders.add(reminder)
            reminderContext.repositoryFakes.reminders.add(reminder.toEntity())

            val eventCount = random.nextInt(0, 4)
            for (eventIndex in 1..eventCount) {
                val reminded = reminderContext.instant.plusSeconds(random.nextLong(-48 * 3600, 6 * 3600))
                val status = ReminderEvent.ReminderStatus.entries[random.nextInt(ReminderEvent.ReminderStatus.entries.size)]
                val processed = if (status == ReminderEvent.ReminderStatus.TAKEN || status == ReminderEvent.ReminderStatus.SKIPPED) {
                    reminded.plusSeconds(random.nextLong(-3600, 3600))
                } else {
                    Instant.EPOCH
                }
                reminderContext.repositoryFakes.reminderEvents.add(
                    TestHelper.buildReminderEvent(reminderId, reminded).copy(
                        reminderEventId = reminderContext.repositoryFakes.reminderEvents.size + 1,
                        status = status,
                        processedTimestamp = processed,
                    ).toEntity()
                )
            }
        }
        return createdReminders
    }

    private fun randomReminderOfType(
        random: Random,
        base: Reminder,
        date: LocalDate,
        createdReminders: List<Reminder>
    ): Reminder {
        return when (random.nextInt(6)) {
            0 -> base.copy(
                time = ReminderTime(LocalTime.of(random.nextInt(24), random.nextInt(60))),
                consecutiveDays = random.nextInt(1, 4),
                pauseDays = random.nextInt(0, 3),
                cycleStartDay = date.minusDays(random.nextInt(0, 5).toLong()),
                days = if (random.nextInt(4) == 0) DayOfWeek.entries.filter { random.nextBoolean() } else emptyList(),
                activeDaysOfMonth = if (random.nextInt(4) == 0) (1..31).filter { random.nextBoolean() } else emptyList(),
            )

            1 -> base.copy(
                time = ReminderTime(random.nextInt(15, 720), isDuration = true),
                intervalStart = date.minusDays(random.nextInt(0, 3).toLong()).atTime(random.nextInt(24), 0).atZone(zoneId).toInstant(),
                intervalStartsFromProcessed = random.nextBoolean(),
            )

            2 -> base.copy(
                time = ReminderTime(random.nextInt(15, 720), isDuration = true),
                windowedInterval = true,
                intervalStartsFromProcessed = random.nextBoolean(),
                intervalStartTimeOfDay = LocalTime.of(random.nextInt(24), random.nextInt(60)),
                intervalEndTimeOfDay = LocalTime.of(random.nextInt(24), random.nextInt(60)),
            )

            3 -> {
                val source = createdReminders.randomOrNull(random)
                if (source != null) {
                    base.copy(
                        linkedReminderId = source.id,
                        time = ReminderTime(random.nextInt(0, 180), isDuration = true),
                    )
                } else {
                    base
                }
            }

            4 -> base.copy(
                time = ReminderTime(LocalTime.of(random.nextInt(24), random.nextInt(60))),
                outOfStockReminderType = Reminder.OutOfStockReminderType.entries[
                    random.nextInt(Reminder.OutOfStockReminderType.entries.size)
                ],
                outOfStockThreshold = random.nextInt(0, 10).toDouble(),
            )

            else -> base.copy(
                time = ReminderTime(LocalTime.of(random.nextInt(24), random.nextInt(60))),
                expirationReminderType = Reminder.ExpirationReminderType.entries[
                    random.nextInt(Reminder.ExpirationReminderType.entries.size)
                ],
                periodStart = LocalDate.ofEpochDay(random.nextInt(0, 10).toLong()),
            )
        }
    }

    private fun installBoundedGetForScheduling(
        caseIdx: Int,
        date: LocalDate,
        nowTime: LocalTime,
        createdReminders: List<Reminder>
    ) {
        var iterations = 0
        val maxIterations = 100
        `when`(runBlocking { reminderContext.repositoryFakes.reminderEventRepositoryMock.getForScheduling(anyList()) }).thenAnswer {
            iterations++
            check(iterations <= maxIterations) {
                "Scheduling loop exceeded $maxIterations iterations in fuzz case $caseIdx " +
                    "(zone=$zoneId, date=$date, now=$nowTime, prefs=${reminderContext.userPreferences}, " +
                    "reminders=$createdReminders, events=${reminderContext.repositoryFakes.reminderEvents.map { event -> event.toModel() }})"
            }
            @Suppress("UNCHECKED_CAST")
            val medicines = it.arguments[0] as List<Medicine>
            val activeReminders = medicines.flatMap { medicine -> medicine.reminders }.filter { reminder -> reminder.active }
            activeReminders.flatMap { reminder ->
                val all = reminderContext.repositoryFakes.reminderEvents
                    .filter { event -> event.reminderId == reminder.id }
                    .sortedByDescending { event -> event.remindedTimestamp }
                    .map { event -> event.toModel() }
                val lastTwo = all.take(2)
                if (lastTwo.isNotEmpty() && lastTwo.all { event -> event.remindedTimestamp > reminderContext.instant }) {
                    all
                } else {
                    lastTwo
                }
            }
        }
    }
}
