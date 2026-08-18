package com.cangshu.data.local

import androidx.room.TypeConverter
import com.cangshu.domain.CustomField
import com.cangshu.domain.RevenueRecord
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * Room TypeConverter：复杂类型 ↔ JSON 字符串（Gson），对齐 CoreData JSON 字段
 */
class Converters {
    private val gson = Gson()

    @TypeConverter
    fun fromStringList(value: List<String>?): String =
        gson.toJson(value ?: emptyList<String>())

    @TypeConverter
    fun toStringList(value: String?): List<String> {
        if (value.isNullOrBlank()) return emptyList()
        return try {
            gson.fromJson(value, object : TypeToken<List<String>>() {}.type)
                ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    @TypeConverter
    fun fromRevenueRecordList(value: List<RevenueRecord>?): String =
        gson.toJson(value ?: emptyList<RevenueRecord>())

    @TypeConverter
    fun toRevenueRecordList(value: String?): List<RevenueRecord> {
        if (value.isNullOrBlank()) return emptyList()
        return try {
            gson.fromJson(value, object : TypeToken<List<RevenueRecord>>() {}.type)
                ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    @TypeConverter
    fun fromCustomFieldList(value: List<CustomField>?): String =
        gson.toJson(value ?: emptyList<CustomField>())

    @TypeConverter
    fun toCustomFieldList(value: String?): List<CustomField> {
        if (value.isNullOrBlank()) return emptyList()
        return try {
            gson.fromJson(value, object : TypeToken<List<CustomField>>() {}.type)
                ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }
}
