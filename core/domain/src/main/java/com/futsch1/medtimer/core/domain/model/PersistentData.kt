package com.futsch1.medtimer.core.domain.model

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.time.LocalDate

enum class StatisticFragment {
    CHARTS,
    TABLE,
    CALENDAR,
    LEVELS
}

enum class OverviewFilter {
    TAKEN, SKIPPED, SCHEDULED, RAISED
}

data class ManualDose(val medicineLabel: String?, val medicineId: Int?, val amount: String?)

class ManualDoses(encodedString: String, val maxDoses: Int = 3) {
    val doses: MutableList<ManualDose> = if (maxDoses <= 0) {
        mutableListOf()
    } else {
        decode(encodedString).distinctBy { it.identity() }.take(maxDoses).toMutableList()
    }

    fun addDose(dose: ManualDose) {
        if (maxDoses <= 0) return
        doses.removeAll { it.sameCombinationAs(dose) }
        doses.add(0, dose)
        while (doses.size > maxDoses) {
            doses.removeAt(doses.lastIndex)
        }
    }

    fun removeDose(dose: ManualDose) {
        doses.remove(dose)
    }

    fun encode(): String {
        return Gson().toJson(doses)
    }

    private fun ManualDose.sameCombinationAs(other: ManualDose): Boolean = identity() == other.identity()

    private fun ManualDose.identity() = Triple(medicineLabel?.trim(), medicineId, amount?.trim())

    private fun decode(encodedString: String): MutableList<ManualDose> {
        return try {
            val type = object : TypeToken<List<ManualDose>>() {}.type
            Gson().fromJson<List<ManualDose>>(encodedString, type)?.toMutableList() ?: mutableListOf()
        } catch (_: Exception) {
            mutableListOf()
        }
    }
}

data class PersistentData(
    val showNotifications: Boolean,
    val iconColor: Int,
    val activeStatisticsFragment: StatisticFragment,
    val analysisDays: Int,
    val batteryWarningShown: Boolean,
    val exactRemindersWarningShown: Boolean,
    val introShown: Boolean,
    val lastAutomaticBackup: LocalDate,
    val notificationId: Int,
    val lastManualDoses: ManualDoses,
    val filterTags: Set<String>,
    val checkedFilters: Set<OverviewFilter>
) {
    companion object {
        fun default(): PersistentData {
            return PersistentData(
                showNotifications = true,
                iconColor = 0,
                activeStatisticsFragment = StatisticFragment.CHARTS,
                analysisDays = 7,
                batteryWarningShown = false,
                exactRemindersWarningShown = false,
                introShown = false,
                lastAutomaticBackup = LocalDate.EPOCH,
                notificationId = 0,
                lastManualDoses = ManualDoses(""),
                filterTags = emptySet(),
                checkedFilters = emptySet()
            )
        }
    }
}
