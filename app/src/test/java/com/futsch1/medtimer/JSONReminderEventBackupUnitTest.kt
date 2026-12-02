package com.futsch1.medtimer

import android.graphics.Color
import com.futsch1.medtimer.core.domain.backup.ReminderEventBackup
import com.futsch1.medtimer.core.domain.model.MedicineTracking
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.database.backup.JSONReminderEventBackup
import com.futsch1.medtimer.core.domain.model.SubstanceAmount
import com.futsch1.medtimer.core.domain.model.SubstanceStrength
import com.futsch1.medtimer.core.domain.model.TrackedDose
import com.futsch1.medtimer.core.domain.model.TrackingMode
import com.futsch1.medtimer.core.domain.repository.BackupRepository
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

internal class JSONReminderEventBackupUnitTest {
    // creates a backup object with a version number and a medicines array
    @Test
    fun testBackup() {
        val reminderEvents = listOf(ReminderEventBackup().apply {
            medicineName = "Medicine A"
            color = Color.RED
            useColor = true
            amount = "1"
            status = ReminderEvent.ReminderStatus.TAKEN
            remindedTimestamp = 1
            processedTimestamp = 2
            reminderId = 3
            iconId = 4

            tags = listOf("Tag A")
            lastIntervalReminderTimeInMinutes = 12
            notes = "Notes"
            reminderType = ReminderType.LINKED
            cannotBeSkipped = true
        })

        val jsonReminderEventBackup = JSONReminderEventBackup(mock())
        val result = assertNotNull(jsonReminderEventBackup.createBackupAsString(1, reminderEvents))

        // @formatter:off
        assertEquals("""
{
  "version": 1,
  "list": [
    {
      "medicineName": "Medicine A",
      "amount": "1",
      "color": -65536,
      "useColor": true,
      "status": "TAKEN",
      "remindedTimestamp": 1,
      "processedTimestamp": 2,
      "reminderId": 3,
      "iconId": 4,
      "tags": [
        "Tag A"
      ],
      "lastIntervalReminderTimeInMinutes": 12,
      "notes": "Notes",
      "reminderType": "LINKED",
      "stockBefore": -1.0,
      "stockAfter": -1.0,
      "stockUnit": "",
      "cannotBeSkipped": true
    }
  ]
}
""".trimIndent(), result)

        val parsedReminders =
            assertNotNull(jsonReminderEventBackup.parseBackup(result))
        compareListReminderEvents(parsedReminders, reminderEvents)
    }

    @Test
    fun `restore remaps the medicine id and retains compound dose amounts`() = runBlocking {
        val repository: BackupRepository = mock()
        val backup = JSONReminderEventBackup(repository, mapOf(10 to 30))
        val tracking = MedicineTracking(
            TrackingMode.UNITS, "pill",
            listOf(SubstanceStrength("X", 45.0, "mg"), SubstanceStrength("Y", 7.0, "mg")),
        )
        val event = ReminderEventBackup(medicineId = 10, trackedDose = TrackedDose(tracking, 2.0), stockHandled = true)
        val restored = assertNotNull(backup.parseBackup(backup.createBackupAsString(27, listOf(event))))
        backup.applyBackup(restored)

        verify(repository).insertReminderEvents(restored)
        assertEquals(30, restored.single().medicineId)
        assertEquals(true, restored.single().stockHandled)
        assertEquals(
            listOf(SubstanceAmount("X", 90.0, "mg"), SubstanceAmount("Y", 14.0, "mg")),
            restored.single().trackedDose?.substanceAmounts(),
        )
    }

    private fun compareListReminderEvents(
        actual: List<ReminderEventBackup>,
        expected: List<ReminderEventBackup>
    ) {
        assertEquals(expected.size, actual.size)
        for (i in actual.indices) {
            compareReminderEvent(actual[i], expected[i])
        }
    }

    private fun compareReminderEvent(reminderEvent1: ReminderEventBackup, reminderEvent2: ReminderEventBackup) {
        assertEquals(reminderEvent1.medicineName, reminderEvent2.medicineName)
        assertEquals(reminderEvent1.color, reminderEvent2.color)
        assertEquals(reminderEvent1.useColor, reminderEvent2.useColor)
        assertEquals(reminderEvent1.amount, reminderEvent2.amount)
        assertEquals(reminderEvent1.status, reminderEvent2.status)
        assertEquals(reminderEvent1.remindedTimestamp, reminderEvent2.remindedTimestamp)
        assertEquals(
            reminderEvent1.processedTimestamp,
            reminderEvent2.processedTimestamp
        )
        assertEquals(reminderEvent1.reminderId, reminderEvent2.reminderId)
        assertEquals(reminderEvent1.iconId, reminderEvent2.iconId)
        assertEquals(reminderEvent1.tags, reminderEvent2.tags)
        assertEquals(
            reminderEvent1.lastIntervalReminderTimeInMinutes,
            reminderEvent2.lastIntervalReminderTimeInMinutes
        )
        assertEquals(reminderEvent1.notes, reminderEvent2.notes)
        assertEquals(reminderEvent1.reminderType, reminderEvent2.reminderType)
        assertEquals(reminderEvent1.stockBefore, reminderEvent2.stockBefore)
        assertEquals(reminderEvent1.stockAfter, reminderEvent2.stockAfter)
        assertEquals(reminderEvent1.stockUnit, reminderEvent2.stockUnit)
        assertEquals(reminderEvent1.cannotBeSkipped, reminderEvent2.cannotBeSkipped)
    }
}
