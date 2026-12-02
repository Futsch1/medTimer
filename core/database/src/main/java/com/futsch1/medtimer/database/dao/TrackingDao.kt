package com.futsch1.medtimer.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.futsch1.medtimer.core.domain.model.MedicineTracking
import com.futsch1.medtimer.database.MedicineUnitEntity
import com.futsch1.medtimer.database.SubstanceEntity
import com.futsch1.medtimer.database.UnitSubstanceEntity

@Dao
abstract class TrackingDao {
    @Upsert
    abstract suspend fun saveUnit(unit: MedicineUnitEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertSubstances(substances: List<SubstanceEntity>)

    @Query("DELETE FROM UnitSubstanceEntity WHERE medicineId = :medicineId")
    abstract suspend fun clearStrengths(medicineId: Int)

    @Insert
    abstract suspend fun insertStrengths(strengths: List<UnitSubstanceEntity>)

    @Transaction
    open suspend fun save(medicineId: Int, tracking: MedicineTracking) {
        saveUnit(MedicineUnitEntity(medicineId, tracking.unitName, tracking.mode.name))
        insertSubstances(tracking.strengths.map { SubstanceEntity(it.key, it.substance) })
        clearStrengths(medicineId)
        insertStrengths(tracking.strengths.mapIndexed { index, strength ->
            UnitSubstanceEntity(medicineId, strength.key, strength.amount, strength.measurementUnit, index)
        })
    }
}
