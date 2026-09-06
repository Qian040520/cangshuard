package com.cangshu.data.config

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 每日耗尽预算配置（SharedPreferences 持久化 + StateFlow 响应式读取）
 *
 * budget = 0 表示未设置，记账页不显示每日耗尽进度条
 */
class DailyBudgetConfigStore(context: Context) {

    private val prefs =
        context.applicationContext.getSharedPreferences("daily_budget_config", Context.MODE_PRIVATE)

    private val _dailyBudget = MutableStateFlow(load())
    val dailyBudget: StateFlow<Double> = _dailyBudget.asStateFlow()

    fun setDailyBudget(value: Double) {
        val clamped = if (value.isFinite() && value > 0) value else 0.0
        _dailyBudget.value = clamped
        prefs.edit().putFloat(KEY_DAILY_BUDGET, clamped.toFloat()).apply()
    }

    private fun load(): Double =
        prefs.getFloat(KEY_DAILY_BUDGET, 0f).toDouble()

    companion object {
        private const val KEY_DAILY_BUDGET = "daily_budget"
    }
}
