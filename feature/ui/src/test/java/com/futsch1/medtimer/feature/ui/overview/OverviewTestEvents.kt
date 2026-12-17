package com.futsch1.medtimer.feature.ui.overview

import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.domain.model.UserPreferences
import com.futsch1.medtimer.feature.ui.event.ReminderEventBase
import com.futsch1.medtimer.feature.ui.event.ReminderEventContent
import com.futsch1.medtimer.feature.ui.event.ReminderEventState
import kotlinx.coroutines.flow.MutableStateFlow
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.time.Instant

/** A minimal [ReminderEventBase] for tests that only care about its time, its name and its state. */
internal class TestOverviewEvent(
    id: Int,
    override val timestamp: Long,
    medicineName: String,
    state: ReminderEventState = ReminderEventState.PENDING,
    override val reminderId: Int = id,
) : ReminderEventBase(testPreferencesDataSource()) {
    override val stableKey = "test:$id"
    override val content = ReminderEventContent(
        state = state,
        reminderType = ReminderType.TIME_BASED,
        time = Instant.ofEpochSecond(timestamp),
        medicineName = medicineName,
        dose = "",
    )
    override val icon = 0
    override val color: Int? = null
    override val cannotSkipMedicine = false
}

private fun testPreferencesDataSource(): PreferencesDataSource {
    val preferencesDataSource: PreferencesDataSource = mock()
    whenever(preferencesDataSource.preferences).thenReturn(MutableStateFlow(UserPreferences.default()))
    return preferencesDataSource
}
