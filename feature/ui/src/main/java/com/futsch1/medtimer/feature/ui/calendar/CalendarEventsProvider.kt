package com.futsch1.medtimer.feature.ui.calendar

import com.futsch1.medtimer.core.common.helpers.MedicineHelper
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.model.SimulatedReminder
import com.futsch1.medtimer.core.domain.repository.MedicineRepository
import com.futsch1.medtimer.core.domain.repository.ReminderEventRepository
import com.futsch1.medtimer.feature.reminders.api.SimulatedReminders
import com.futsch1.medtimer.feature.ui.event.PastReminderEvent
import com.futsch1.medtimer.feature.ui.event.PastReminderEventPreferences
import com.futsch1.medtimer.feature.ui.event.ReminderEventContent
import com.futsch1.medtimer.feature.ui.event.SimulatedReminderEvent
import com.futsch1.medtimer.feature.ui.event.SimulatedReminderEventPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject

// Shared data flow for Statistics and medicine Compose calendars. Both sources are bounded to the
// calendar's displayed months before entries are bucketed by day.
class CalendarEventsProvider @Inject constructor(
    private val medicineRepository: MedicineRepository,
    private val reminderEventRepository: ReminderEventRepository,
    private val simulatedRemindersRepository: SimulatedReminders,
    private val reminderEventFactory: PastReminderEvent.Factory,
    private val simulatedReminderEventFactory: SimulatedReminderEvent.Factory
) {

    fun structuredEventsFlow(
        medicineId: Int,
        pastMonths: Int
    ): Flow<Map<LocalDate, List<ReminderEventContent>>> {
        val currentMonth = YearMonth.now()
        val zone = ZoneId.systemDefault()
        val startInstant = currentMonth.minusMonths(pastMonths.toLong())
            .atDay(1)
            .atStartOfDay(zone)
            .toInstant()

        return combine(
            reminderEventRepository.getAllFlow(
                startInstant,
                ReminderEvent.statusValuesWithoutDelete
            ),
            simulatedRemindersRepository.simulatedReminders,
            medicineRepository.getFlow(medicineId)
        ) { pastEvents, simulatedReminders, medicine ->
            buildEntriesByDay(pastEvents, simulatedReminders, medicine)
        }
    }

    suspend fun getStructuredEvents(
        medicineId: Int,
        pastMonths: Int
    ): Map<LocalDate, List<ReminderEventContent>> =
        structuredEventsFlow(medicineId, pastMonths).first()

    private fun buildEntriesByDay(
        pastEvents: List<ReminderEvent>,
        simulatedReminders: List<SimulatedReminder>,
        medicine: Medicine?
    ): Map<LocalDate, List<ReminderEventContent>> {
        val zone = ZoneId.systemDefault()

        val entriesByDay = LinkedHashMap<LocalDate, MutableList<ReminderEventContent>>()

        for (reminderEvent in pastEvents) {
            if (medicine == null ||
                medicine.name == MedicineHelper.normalizeMedicineName(reminderEvent.medicineName)
            ) {
                val day = reminderEvent.remindedTimestamp.atZone(zone).toLocalDate()
                entriesByDay.getOrPut(day) { mutableListOf() }
                    .add(
                        reminderEventFactory.create(
                            reminderEvent,
                            PastReminderEventPreferences(),
                            emptyList()
                        ).content
                    )
            }
        }

        simulatedReminders
            .filter { simulatedReminder -> medicine == null || simulatedReminder.scheduledReminder.medicine.id == medicine.id }
            .forEach { simulatedReminder ->
                entriesByDay
                    .getOrPut(
                        simulatedReminder.scheduledReminder.timestamp.atZone(zone).toLocalDate()
                    ) { mutableListOf() }
                    .add(
                        simulatedReminderEventFactory.create(
                            simulatedReminder,
                            SimulatedReminderEventPreferences()
                        ).content
                    )
            }

        return entriesByDay
    }
}
