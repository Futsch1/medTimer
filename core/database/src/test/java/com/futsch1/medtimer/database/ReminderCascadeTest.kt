package com.futsch1.medtimer.database

import androidx.room.Room
import com.futsch1.medtimer.database.dao.ReminderDao
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReminderCascadeTest {
    private lateinit var database: MedicineRoomDatabase
    private lateinit var reminderDao: ReminderDao

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            MedicineRoomDatabase::class.java,
        ).allowMainThreadQueries().build()
        reminderDao = database.reminderDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun deletingReminderDeletesLinkedDescendantsAcrossMedicines() {
        runBlocking {
            val rootId = reminderDao.create(ReminderEntity(medicineRelId = 1)).toInt()
            val childId = reminderDao.create(ReminderEntity(medicineRelId = 2, linkedReminderId = rootId)).toInt()
            val grandchildId = reminderDao.create(ReminderEntity(medicineRelId = 3, linkedReminderId = childId)).toInt()
            val unrelatedId = reminderDao.create(ReminderEntity(medicineRelId = 3)).toInt()

            reminderDao.deleteWithLinked(rootId)

            assertNull(reminderDao.fetch(rootId))
            assertNull(reminderDao.fetch(childId))
            assertNull(reminderDao.fetch(grandchildId))
            assertNotNull(reminderDao.fetch(unrelatedId))
        }
    }

    @Test
    fun deletingMedicineDeletesItsRemindersAndTheirLinkedDescendants() {
        runBlocking {
            val medicineDao = database.medicineDao()
            val medicineId = medicineDao.create(MedicineEntity(name = "Medicine A")).toInt()
            val otherMedicineId = medicineDao.create(MedicineEntity(name = "Medicine B")).toInt()
            val rootId = reminderDao.create(ReminderEntity(medicineRelId = medicineId)).toInt()
            val childId = reminderDao.create(ReminderEntity(medicineRelId = otherMedicineId, linkedReminderId = rootId)).toInt()
            val unrelatedId = reminderDao.create(ReminderEntity(medicineRelId = otherMedicineId)).toInt()

            MedicineRepositoryImpl(medicineDao, reminderDao, database).delete(medicineId)

            assertNull(medicineDao.fetch(medicineId))
            assertNull(reminderDao.fetch(rootId))
            assertNull(reminderDao.fetch(childId))
            assertNotNull(reminderDao.fetch(unrelatedId))
        }
    }

    @Test
    fun deletingCyclicLinksTerminatesAndRemovesBothReminders() {
        runBlocking {
            val firstId = reminderDao.create(ReminderEntity(medicineRelId = 1)).toInt()
            val secondId = reminderDao.create(ReminderEntity(medicineRelId = 2, linkedReminderId = firstId)).toInt()
            val first = checkNotNull(reminderDao.fetch(firstId))
            first.linkedReminderId = secondId
            reminderDao.update(first)

            reminderDao.deleteWithLinked(firstId)

            assertNull(reminderDao.fetch(firstId))
            assertNull(reminderDao.fetch(secondId))
        }
    }
}
