package com.cangshu.data.config

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 定时本地备份配置（SharedPreferences 持久化 + StateFlow 响应式读取）
 *
 * mode = OFF 时关闭；DAILY / WEEKLY 到期后下次冷启动自动导出到
 * 系统 Download/藏书备份 目录（API 29+）或应用外部私有目录（旧机型）
 */
class AutoBackupConfigStore(context: Context) {

    enum class Mode(val label: String, val intervalMs: Long) {
        OFF("关闭", 0L),
        DAILY("每日", 24 * 60 * 60 * 1000L),
        WEEKLY("每周", 7 * 24 * 60 * 60 * 1000L);

        companion object {
            fun from(name: String?): Mode =
                entries.firstOrNull { it.name == name } ?: OFF
        }
    }

    private val prefs =
        context.applicationContext.getSharedPreferences("auto_backup_config", Context.MODE_PRIVATE)

    private val _mode = MutableStateFlow(loadMode())
    val mode: StateFlow<Mode> = _mode.asStateFlow()

    private val _lastBackupMs = MutableStateFlow(loadLast())
    val lastBackupMs: StateFlow<Long> = _lastBackupMs.asStateFlow()

    fun setMode(mode: Mode) {
        _mode.value = mode
        prefs.edit().putString(KEY_MODE, mode.name).apply()
    }

    fun markBackupDone() {
        val now = System.currentTimeMillis()
        _lastBackupMs.value = now
        prefs.edit().putLong(KEY_LAST, now).apply()
    }

    /** 距上次备份是否已到期（关闭或未到期返回 false） */
    fun isDue(): Boolean {
        val m = _mode.value
        if (m == Mode.OFF) return false
        val last = _lastBackupMs.value
        return last <= 0L || System.currentTimeMillis() - last >= m.intervalMs
    }

    private fun loadMode(): Mode = Mode.from(prefs.getString(KEY_MODE, null))

    private fun loadLast(): Long = prefs.getLong(KEY_LAST, 0L)

    companion object {
        private const val KEY_MODE = "mode"
        private const val KEY_LAST = "last_ms"
    }
}
