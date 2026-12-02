package com.futsch1.medtimer.database

import androidx.room.TypeConverter
import com.futsch1.medtimer.core.domain.model.TrackedDose
import com.google.gson.Gson
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

class Converters {
    @TypeConverter
    fun fromString(value: String): MutableList<Boolean> =
        json.decodeFromString(booleanListSerializer, value).toMutableList()

    @TypeConverter
    fun fromList(list: MutableList<Boolean>): String =
        json.encodeToString(booleanListSerializer, list)

    @TypeConverter
    fun doubleListFromString(value: String): MutableList<Double> =
        json.decodeFromString(doubleListSerializer, value).toMutableList()

    @TypeConverter
    fun fromDoubleList(list: MutableList<Double>): String =
        json.encodeToString(doubleListSerializer, list)

    @TypeConverter
    fun fromStringString(value: String): List<String> =
        json.decodeFromString(stringListSerializer, value)

    @TypeConverter
    fun fromStringList(list: List<String>): String =
        json.encodeToString(stringListSerializer, list)

    @TypeConverter
    fun trackedDoseFromJson(value: String?): TrackedDose? =
        value?.let { gson.fromJson(it, TrackedDose::class.java) }

    @TypeConverter
    fun trackedDoseToJson(dose: TrackedDose?): String? = dose?.let { gson.toJson(it) }

    private companion object {
        val gson = Gson()
        val json = Json
        val booleanListSerializer = ListSerializer(Boolean.serializer())
        val doubleListSerializer = ListSerializer(Double.serializer())
        val stringListSerializer = ListSerializer(String.serializer())
    }
}
