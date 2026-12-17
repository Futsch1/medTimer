package com.futsch1.medtimer.feature.ui.overview.model

import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.feature.ui.event.ReminderEventContent
import com.futsch1.medtimer.feature.ui.event.ReminderEventState

abstract class OverviewEvent(private val preferencesDataSource: PreferencesDataSource) {
    abstract val stableKey: String
    abstract val timestamp: Long
    abstract val content: ReminderEventContent
    abstract val icon: Int
    abstract val color: Int?
    abstract val reminderId: Int
    abstract val cannotSkipMedicine: Boolean

    val cannotBeSkipped: Boolean
        get() = preferencesDataSource.preferences.value.cannotSkipReminders || cannotSkipMedicine

    val state: ReminderEventState
        get() = content.state

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as OverviewEvent
        return stableKey == other.stableKey && timestamp == other.timestamp && content == other.content && icon == other.icon && color == other.color
    }

    override fun hashCode(): Int {
        var result = stableKey.hashCode()
        result = 31 * result + timestamp.hashCode()
        result = 31 * result + content.hashCode()
        result = 31 * result + icon
        result = 31 * result + (color ?: 0)
        return result
    }
}
