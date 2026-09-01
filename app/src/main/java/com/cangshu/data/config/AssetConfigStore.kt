package com.cangshu.data.config

import android.content.Context
import android.content.SharedPreferences
import com.cangshu.domain.AssetStats
import com.cangshu.domain.StatusOption
import com.google.gson.Gson

/**
 * 藏书自定义状态 / 分类配置（SharedPreferences + Gson 本地持久化，重启不丢失）
 * - 状态：默认 3 项（服役中/已退役/已卖出），用户可新增（上限 4）、编辑（改名）
 * - 分类：默认若干项，用户可新增，无数量上限
 */

/** 状态项实体定义在 domain 层（统计口径要用），此处保留旧名兼容既有调用 */
typealias StatusItem = StatusOption

class AssetConfigStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("asset_config", Context.MODE_PRIVATE)
    private val gson = Gson()

    /** 状态列表（id 稳定，改名不影响已存数据的 status 字段） */
    var statuses: List<StatusItem>
        get() = prefs.getString(KEY_STATUSES, null)?.let { json ->
            runCatching { gson.fromJson(json, Array<StatusItem>::class.java).toList() }.getOrNull()
        } ?: DEFAULT_STATUSES
        set(value) = prefs.edit().putString(KEY_STATUSES, gson.toJson(value)).apply()

    /** 分类列表（无数量上限） */
    var categories: List<String>
        get() = prefs.getString(KEY_CATEGORIES, null)?.let { json ->
            runCatching { gson.fromJson(json, Array<String>::class.java).toList() }.getOrNull()
        } ?: DEFAULT_CATEGORIES
        set(value) = prefs.edit().putString(KEY_CATEGORIES, gson.toJson(value)).apply()

    /** 新增状态；达到上限或重名返回 false */
    fun addStatus(name: String): Boolean {
        val clean = name.trim()
        if (clean.isEmpty()) return false
        val cur = statuses.toMutableList()
        if (cur.size >= MAX_STATUS) return false
        if (cur.any { it.name == clean }) return true
        cur.add(StatusItem("s${cur.size}", clean))
        statuses = cur
        return true
    }

    /** 编辑状态名（id 不变） */
    fun renameStatus(id: String, name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        statuses = statuses.map { if (it.id == id) it.copy(name = clean) else it }
    }

    /** 新增分类（无上限；重名忽略） */
    fun addCategory(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val cur = categories.toMutableList()
        if (cur.contains(clean)) return
        cur.add(clean)
        categories = cur
    }

    companion object {
        private const val KEY_STATUSES = "custom_statuses"
        private const val KEY_CATEGORIES = "custom_categories"

        /** 状态硬性上限 */
        const val MAX_STATUS = 4

        val DEFAULT_STATUSES = listOf(
            StatusItem("s0", "服役中"),
            StatusItem("s1", "已退役"),
            StatusItem("s2", "已卖出")
        )

        val DEFAULT_CATEGORIES = listOf(
            "数码", "图书", "服饰", "家居", "美妆", "食品", "运动", "游戏", "收藏", "其他"
        )

        /** 旧固定枚举 raw → 新配置 id 兼容映射（存量数据），实现收敛在 domain 层 */
        fun legacyStatusId(raw: String?): String? = AssetStats.legacyStatusId(raw)
    }
}
