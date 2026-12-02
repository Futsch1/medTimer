package com.futsch1.medtimer.database

import android.content.Context
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.MedicineTracking
import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.model.SubstanceAmount
import com.futsch1.medtimer.core.domain.model.SubstanceStrength
import com.futsch1.medtimer.core.domain.model.TrackedDose
import com.futsch1.medtimer.core.domain.model.TrackingMode
import com.futsch1.medtimer.database.toBackup.toBackup
import com.futsch1.medtimer.database.toBackup.toEntity
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MedicineTrackingRepositoryTest {
    @Test
    fun `configuration preserves physical stock and shared ingredients across mode switches and backups`() = runBlocking {
        val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, MedicineRoomDatabase::class.java).build()
        try {
            val medicines = MedicineRepositoryImpl(db.medicineDao(), db.reminderDao(), db)
            val reminders = ReminderRepositoryImpl(db.reminderDao(), db.medicineDao(), db)
            val backups = BackupRepositoryImpl(db.medicineDao(), db.reminderDao(), db.reminderEventDao(), db.tagDao(), db)
            val a = medicines.create(Medicine.default().copy(name = "A", amount = 900.0, refillSize = 900.0))
            val doseId = reminders.create(Reminder.default().copy(medicineRelId = a, amount = "45 mg"))
            val single = MedicineTracking(TrackingMode.DOSAGE, "pill", listOf(SubstanceStrength("X", 45.0, "mg")))
            assertTrue(medicines.configureTracking(a, single))
            assertEquals(20.0, medicines.fetch(a)?.amount)
            assertEquals(1.0, reminders.fetch(doseId)?.doseUnits)
            val afterDose = assertNotNull(medicines.decreaseStock(a, 1.0))
            assertEquals(855.0, single.displayAmount(afterDose.amount))

            assertTrue(medicines.configureTracking(a, single.copy(mode = TrackingMode.UNITS)))
            assertEquals(19.0, medicines.fetch(a)?.amount)
            assertEquals(20.0, medicines.fetch(a)?.refillSize)
            assertEquals(1.0, reminders.fetch(doseId)?.doseUnits)
            reminders.update(assertNotNull(reminders.fetch(doseId)).copy(amount = "0.5 pill"))
            assertEquals(0.5, reminders.fetch(doseId)?.doseUnits)

            val b = medicines.create(Medicine.default().copy(name = "B"))
            val compound = single.copy(
                unitName = "capsule",
                mode = TrackingMode.UNITS,
                strengths = listOf(SubstanceStrength("x", 10.0, "mg"), SubstanceStrength("Y", 7.0, "mL")),
            )
            assertFalse(medicines.configureTracking(b, compound.copy(mode = TrackingMode.DOSAGE)))
            assertTrue(medicines.configureTracking(b, compound))
            assertEquals(45.0, medicines.fetch(a)?.tracking?.strengths?.single()?.amount)
            assertEquals(listOf(10.0, 7.0), medicines.fetch(b)?.tracking?.strengths?.map { it.amount })
            val saved = backups.getMedicineBackup().single { it.medicine.medicineId == b }.medicine
            val restored = backups.insertMedicine(saved)
            assertEquals(medicines.fetch(b)?.tracking, medicines.fetch(restored)?.tracking)

            val snapshot = TrackedDose(single, 1.0)
            val event = ReminderEventEntity(medicineName = "A", medicineId = a, trackedDose = snapshot, stockHandled = true, remindedTimestamp = 1)
            db.reminderEventDao().create(event.toBackup().toEntity())
            val stored = backups.getReminderEventBackup().single()
            assertEquals(listOf(SubstanceAmount("X", 45.0, "mg")), stored.trackedDose?.substanceAmounts())
            assertEquals(a, stored.medicineId)
            assertEquals(true, stored.stockHandled)
        } finally {
            db.close()
        }
    }
}
