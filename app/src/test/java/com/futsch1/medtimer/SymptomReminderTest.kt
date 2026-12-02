package com.futsch1.medtimer

import com.futsch1.medtimer.core.domain.model.Symptom
import com.futsch1.medtimer.core.domain.model.SymptomHistory
import com.futsch1.medtimer.core.domain.model.SymptomLog
import com.futsch1.medtimer.symptoms.plannedFor
import com.futsch1.medtimer.symptoms.unloggedDaily
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.assertEquals

class SymptomReminderTest {
    private val symptom = Symptom(1, "Symptom A", 0, 10, reminderMinute = 150)
    private val day = LocalDate.of(2026, 3, 29)

    @Test
    fun `on demand and archived definitions or logged days are excluded from reminders`() {
        val history = SymptomHistory(
            listOf(symptom, symptom.copy(id = 2, archived = true), symptom.copy(id = 3, reminderMinute = null)),
            listOf(SymptomLog(1, 1, day.toEpochDay(), 10, 4)),
        )
        assertEquals(emptyList(), history.unloggedDaily(day))
        assertEquals(listOf(symptom), history.unloggedDaily(day.plusDays(1)))
    }

    @Test
    fun `daily reminder follows the local clock through a spring time change`() {
        val zone = ZoneId.of("Europe/Rome")
        assertEquals(Instant.parse("2026-03-29T01:30:00Z"), plannedFor(symptom, day, zone))
        assertEquals(Instant.parse("2026-03-30T00:30:00Z"), plannedFor(symptom, day.plusDays(1), zone))
    }
}
