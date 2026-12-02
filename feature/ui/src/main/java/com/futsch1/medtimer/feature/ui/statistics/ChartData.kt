package com.futsch1.medtimer.feature.ui.statistics

import androidx.compose.runtime.Immutable
import com.futsch1.medtimer.core.domain.model.SubstanceAmount
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

// Decoupled from Vico: ViewModel builds this; composables map it to chart-library types.
data class MedicinePerDayData(
    val epochDays: List<Long>,
    val series: List<MedicineDaySeries>,
)

data class MedicineDaySeries(
    val medicineName: String,
    val counts: List<Int>,
)

// One aggregation of a single events read: the per-day bar series plus the windowed and all-time
// taken/skipped tallies the pie charts need. StatisticsProvider builds it; the ViewModel formats it.
data class ChartsData(
    val perDay: MedicinePerDayData,
    val period: StatisticsProvider.TakenSkipped,
    val total: StatisticsProvider.TakenSkipped,
    val substances: List<SubstanceAmount> = emptyList(),
)

@Immutable
data class ChartsState(
    val perDay: MedicinePerDayData,
    val dayLabels: ImmutableList<String>,
    val seriesColors: ImmutableList<Int>,
    val takenPeriod: Long,
    val skippedPeriod: Long,
    val takenTotal: Long,
    val skippedTotal: Long,
    val days: Int,
    val substances: ImmutableList<SubstanceAmount> = persistentListOf(),
)
