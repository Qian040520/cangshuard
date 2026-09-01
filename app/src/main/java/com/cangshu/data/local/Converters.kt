package com.cangshu.data.local

import androidx.room.TypeConverter
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * Room TypeConverter：复杂类型 ↔ JSON 字符串（Gson）
 *
 * v2 后仅 additionalImages（List<String>）仍以 JSON 存储；
 * tags / revenueRecords / customFields 已拆成独立表。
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
}
