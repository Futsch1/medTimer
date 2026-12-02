package com.futsch1.medtimer.feature.ui.statistics

import com.futsch1.medtimer.core.domain.model.MedicineTracking
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.model.SubstanceAmount
import com.futsch1.medtimer.core.domain.model.SubstanceStrength
import com.futsch1.medtimer.core.domain.model.TrackedDose
import com.futsch1.medtimer.core.domain.model.TrackingMode
import org.junit.Test
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.test.assertEquals

class StatisticsProviderTest {

    private val provider = StatisticsProvider()

    @Test
    fun `timing uses scheduled day and keeps early and late deltas while excluding unpaired doses`() {
        val scheduled = Instant.parse("2026-01-31T23:50:00Z")
        val early = ReminderEvent.default().copy(
            reminderId = 1, medicineId = 2, medicineName = "Old name", status = ReminderEvent.ReminderStatus.TAKEN,
            remindedTimestamp = scheduled, processedTimestamp = scheduled.minusSeconds(600),
        )
        val late = early.copy(processedTimestamp = scheduled.plusSeconds(1800))
        val skipped = early.copy(status = ReminderEvent.ReminderStatus.SKIPPED)
        val additional = early.copy(reminderId = -1)
        val missing = early.copy(processedTimestamp = Instant.EPOCH)
        val medicine = com.futsch1.medtimer.core.domain.model.Medicine.default().copy(id = 2, name = "Renamed")
        val timing = provider.timing(listOf(early, late, skipped, additional, missing), listOf(medicine), java.time.ZoneOffset.UTC)
        assertEquals(listOf(-10.0, 30.0), timing.map { it.value })
        assertEquals(listOf("Renamed", "Renamed"), timing.map { it.name })
        assertEquals(setOf(java.time.LocalDate.of(2026, 1, 31)), timing.map { it.day }.toSet())
    }

    @Test
    fun `totals use taken timestamps and saved amounts from single and compound medicines`() {
        val single = MedicineTracking(TrackingMode.DOSAGE, "pill", listOf(SubstanceStrength("X", 45.0, "mg")))
        val compound = MedicineTracking(
            TrackingMode.UNITS, "capsule",
            listOf(SubstanceStrength("x", 15.0, "mg"), SubstanceStrength("Y", 5.0, "mL")),
        )
        val takenOutsideScheduleWindow = event(daysAgo = 30).copy(
            processedTimestamp = Instant.now(),
            trackedDose = TrackedDose(single, 1.0),
        )
        val compoundDose = event(daysAgo = 1).copy(trackedDose = TrackedDose(compound, 2.0))
        val skipped = compoundDose.copy(status = ReminderEvent.ReminderStatus.SKIPPED)
        val old = event(daysAgo = 20).copy(trackedDose = TrackedDose(single, 4.0))
        val result = provider.substanceTotals(listOf(takenOutsideScheduleWindow, compoundDose, skipped, old), 7)
        assertEquals(listOf(SubstanceAmount("X", 75.0, "mg"), SubstanceAmount("Y", 10.0, "mL")), result)
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private fun event(
        status: ReminderEvent.ReminderStatus = ReminderEvent.ReminderStatus.TAKEN,
        daysAgo: Long = 1,
        medicineName: String = "Vitamin X",
    ) = ReminderEvent.default().copy(
        status = status,
        medicineName = medicineName,
        // Subtract an extra hour so we're safely within the target date, not near midnight
        remindedTimestamp = Instant.now().minus(daysAgo, ChronoUnit.DAYS).minus(1, ChronoUnit.HOURS),
    )
}
