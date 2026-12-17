package com.futsch1.medtimer.feature.ui.event

import com.futsch1.medtimer.core.domain.model.ReminderType
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId

internal const val PREVIEW_CAPSULE_ICON_ID = -1
internal const val PREVIEW_BOTTLE_ICON_ID = -2
internal val PREVIEW_EVENT_DATE: LocalDate = LocalDate.of(2026, 5, 28)

private val previewEventTime = PREVIEW_EVENT_DATE.atTime(8, 0).atZone(ZoneId.systemDefault()).toInstant()

private class PreviewReminderEvent(
    override val reminderId: Int,
    override val content: ReminderEventContent,
    override val icon: Int = 0,
    override val color: Int? = null,
) : ReminderEventBase(false) {
    override val stableKey = "preview:$reminderId"
    override val timestamp = requireNotNull(content.time).epochSecond
    override val cannotSkipMedicine = false
}

private val previewReminderEvents = listOf(
    PreviewReminderEvent(
        reminderId = 1,
        content = ReminderEventContent(
            state = ReminderEventState.TAKEN,
            reminderType = ReminderType.TIME_BASED,
            time = previewEventTime,
            medicineName = "Vitamin D",
            dose = "1 tablet",
            takenTime = previewEventTime.plus(Duration.ofMinutes(42)),
            interval = Duration.ofMinutes(150),
            stock = StockChange(before = 12.0, after = 11.0, unit = "tablets"),
        ),
        icon = PREVIEW_CAPSULE_ICON_ID,
    ),
    PreviewReminderEvent(
        reminderId = 2,
        content = ReminderEventContent(
            state = ReminderEventState.RAISED,
            reminderType = ReminderType.TIME_BASED,
            time = previewEventTime.plus(Duration.ofHours(4)),
            medicineName = "Ibuprofen for occasional headaches",
            dose = "2 tablets",
        ),
        color = 0xFF64B5F6.toInt(),
    ),
    PreviewReminderEvent(
        reminderId = 3,
        content = ReminderEventContent(
            state = ReminderEventState.PENDING,
            reminderType = ReminderType.TIME_BASED,
            time = previewEventTime.plus(Duration.ofHours(4)),
            medicineName = "Magnesium",
            dose = "1 tablet",
            stock = StockChange(before = 8.0, after = 7.0, unit = "tablets"),
        ),
        icon = PREVIEW_CAPSULE_ICON_ID,
        color = 0xFF81C784.toInt(),
    ),
    PreviewReminderEvent(
        reminderId = 4,
        content = ReminderEventContent(
            state = ReminderEventState.SKIPPED,
            reminderType = ReminderType.TIME_BASED,
            time = previewEventTime.plus(Duration.ofHours(4)),
            medicineName = "Selen",
            dose = "3 tablets",
        ),
    ),
    PreviewReminderEvent(
        reminderId = 5,
        content = ReminderEventContent(
            state = ReminderEventState.TAKEN,
            reminderType = ReminderType.TIME_BASED,
            time = previewEventTime.plus(Duration.ofHours(8)),
            medicineName = "Antibiotic",
            dose = "1 capsule",
            takenTime = previewEventTime.plus(Duration.ofHours(8)).plus(Duration.ofMinutes(12)),
        ),
        icon = PREVIEW_BOTTLE_ICON_ID,
        color = 0xFFFFD54F.toInt(),
    ),
    PreviewReminderEvent(
        reminderId = 6,
        content = ReminderEventContent(
            state = ReminderEventState.TAKEN,
            reminderType = ReminderType.CONTINUOUS_INTERVAL,
            time = previewEventTime,
            medicineName = "Ibuprofen",
            dose = "",
        ),
    ),
    PreviewReminderEvent(
        reminderId = 7,
        content = ReminderEventContent(
            state = ReminderEventState.TAKEN,
            reminderType = ReminderType.CONTINUOUS_INTERVAL,
            time = previewEventTime,
            medicineName = "Ibuprofen",
            dose = "",
            useRelativeTime = true,
            takenTime = previewEventTime.plus(Duration.ofMinutes(42)),
        ),
    ),
    PreviewReminderEvent(
        reminderId = 8,
        content = ReminderEventContent(
            state = ReminderEventState.TAKEN,
            reminderType = ReminderType.CONTINUOUS_INTERVAL,
            time = previewEventTime,
            medicineName = "Paracetamol",
            dose = "500 mg",
            stock = StockChange(before = 12.0, after = 11.0, unit = "pcs"),
        ),
    ),
    PreviewReminderEvent(
        reminderId = 9,
        content = ReminderEventContent(
            state = ReminderEventState.SKIPPED,
            reminderType = ReminderType.EXPIRATION_DATE,
            time = previewEventTime,
            medicineName = "Amoxicillin",
            dose = "250 mg",
            expirationDate = LocalDate.of(2026, 12, 1),
        ),
    ),
)

private val previewEventContents = previewReminderEvents.map { it.content }

internal fun previewReminderEventBases(): List<ReminderEventBase> = previewReminderEvents

internal fun previewReminderEventContents(): List<ReminderEventContent> = previewEventContents
