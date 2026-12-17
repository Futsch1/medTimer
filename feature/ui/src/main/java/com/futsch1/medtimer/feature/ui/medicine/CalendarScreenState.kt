package com.futsch1.medtimer.feature.ui.medicine

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.futsch1.medtimer.feature.ui.overview.model.OverviewEventContent
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentMapOf
import java.time.LocalDate

interface CalendarScreenState {
    val eventContent: ImmutableMap<LocalDate, List<OverviewEventContent>>
    val pastMonths: Int
    val futureMonths: Int
}

class MutableCalendarScreenState : CalendarScreenState {
    override var eventContent by mutableStateOf<ImmutableMap<LocalDate, List<OverviewEventContent>>>(persistentMapOf())
    override var pastMonths by mutableIntStateOf(0)
    override var futureMonths by mutableIntStateOf(0)
}
