package com.futsch1.medtimer.database

import androidx.room.Embedded
import androidx.room.Relation
import com.futsch1.medtimer.core.domain.model.MedicineTracking
import com.futsch1.medtimer.core.domain.model.SubstanceStrength
import com.futsch1.medtimer.core.domain.model.TrackingMode

data class TrackingRelation(
    @Embedded val unit: MedicineUnitEntity,
    @Relation(parentColumn = "medicineId", entityColumn = "medicineId", entity = UnitSubstanceEntity::class)
    val strengths: List<StrengthRelation>,
) {
    fun toModel() = MedicineTracking(
        TrackingMode.valueOf(unit.mode),
        unit.name,
        strengths.sortedBy { it.link.position }.map {
            SubstanceStrength(it.substance.name, it.link.strength, it.link.measurementUnit)
        },
    )
}

data class StrengthRelation(
    @Embedded val link: UnitSubstanceEntity,
    @Relation(parentColumn = "substanceKey", entityColumn = "key")
    val substance: SubstanceEntity,
)
