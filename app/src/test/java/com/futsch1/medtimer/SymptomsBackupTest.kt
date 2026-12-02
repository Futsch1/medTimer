package com.futsch1.medtimer

import com.futsch1.medtimer.core.domain.model.Symptom
import com.futsch1.medtimer.core.domain.model.SymptomHistory
import com.futsch1.medtimer.core.domain.model.SymptomLog
import com.futsch1.medtimer.core.domain.repository.SymptomRepository
import com.futsch1.medtimer.database.backup.BackupManager
import com.futsch1.medtimer.database.backup.JSONSymptomsBackup
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SymptomsBackupTest {
    private val repository: SymptomRepository = mock()
    private val manager = BackupManager(
        mock(), mock(), null, null, null, mock(), mock(), mock(), repository,
        Dispatchers.Unconfined, Dispatchers.Unconfined,
    )

    @Test
    fun `restoring a medication backup without a symptom section retains symptom data`() = runBlocking {
        assertTrue(manager.restoreCombinedBackup("""{"medicines":{"version":27,"list":[]}}"""))
        verifyNoInteractions(repository)
    }

    @Test
    fun `symptoms-only backup round trips definitions, reminders, and logged values`() = runBlocking {
        val snapshot = SymptomHistory(
            listOf(Symptom(3, "Symptom A", 0, 10, reminderMinute = 540)),
            listOf(SymptomLog(6, 3, 20_001, 1_730_000_000_000, 4)),
        )
        val backup = JSONSymptomsBackup(repository).createBackup(27, listOf(snapshot))
        assertTrue(manager.restoreCombinedBackup("""{"symptoms":$backup}"""))
        verify(repository).restore(snapshot)
    }

    @Test
    fun `malformed symptom section does not replace existing entries`() = runBlocking {
        val invalid = JsonParser.parseString("""{"version":27,"list":[{}]}""")
        assertFalse(manager.restoreCombinedBackup("""{"symptoms":$invalid}"""))
        verifyNoInteractions(repository)
    }
}
