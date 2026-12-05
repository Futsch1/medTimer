package com.futsch1.medtimer.feature.reminders.alarm

import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderAlarmActivityTest {
    @Test
    fun `gain increases linearly and stays within bounds`() {
        assertEquals(0f, ReminderAlarmActivity.alarmVolumeGain(0, 10_000), 0f)
        assertEquals(0.5f, ReminderAlarmActivity.alarmVolumeGain(5_000, 10_000), 0.0001f)
        assertEquals(1f, ReminderAlarmActivity.alarmVolumeGain(10_000, 10_000), 0f)
        assertEquals(1f, ReminderAlarmActivity.alarmVolumeGain(11_000, 10_000), 0f)
        assertEquals(0f, ReminderAlarmActivity.alarmVolumeGain(-100, 10_000), 0f)
        assertEquals(1f, ReminderAlarmActivity.alarmVolumeGain(0, 0), 0f)
    }
}
