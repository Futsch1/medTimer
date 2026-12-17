package com.futsch1.medtimer.feature.ui.event

abstract class ReminderEventBase(private val remindersCannotBeSkipped: Boolean) {
    abstract val stableKey: String
    abstract val timestamp: Long
    abstract val content: ReminderEventContent
    abstract val icon: Int
    abstract val color: Int?
    abstract val reminderId: Int
    abstract val cannotSkipMedicine: Boolean

    val cannotBeSkipped: Boolean
        get() = remindersCannotBeSkipped || cannotSkipMedicine

    val state: ReminderEventState
        get() = content.state

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as ReminderEventBase
        return stableKey == other.stableKey && timestamp == other.timestamp && content == other.content && icon == other.icon && color == other.color && cannotBeSkipped == other.cannotBeSkipped
    }

    override fun hashCode(): Int {
        var result = stableKey.hashCode()
        result = 31 * result + timestamp.hashCode()
        result = 31 * result + content.hashCode()
        result = 31 * result + icon
        result = 31 * result + cannotBeSkipped.hashCode()
        result = 31 * result + (color ?: 0)
        return result
    }
}
