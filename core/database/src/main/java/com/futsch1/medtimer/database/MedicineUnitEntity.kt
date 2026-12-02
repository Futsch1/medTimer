package com.futsch1.medtimer.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    foreignKeys = [ForeignKey(
        entity = MedicineEntity::class,
        parentColumns = ["medicineId"],
        childColumns = ["medicineId"],
        onDelete = ForeignKey.CASCADE,
    )],
)
data class MedicineUnitEntity(@PrimaryKey val medicineId: Int, val name: String, val mode: String)

@Entity
data class SubstanceEntity(@PrimaryKey val key: String, val name: String)

@Entity(
    primaryKeys = ["medicineId", "substanceKey"],
    indices = [Index("substanceKey")],
    foreignKeys = [
        ForeignKey(
            entity = MedicineUnitEntity::class,
            parentColumns = ["medicineId"],
            childColumns = ["medicineId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(entity = SubstanceEntity::class, parentColumns = ["key"], childColumns = ["substanceKey"]),
    ],
)
data class UnitSubstanceEntity(
    val medicineId: Int,
    val substanceKey: String,
    val strength: Double,
    val measurementUnit: String,
    val position: Int,
)
