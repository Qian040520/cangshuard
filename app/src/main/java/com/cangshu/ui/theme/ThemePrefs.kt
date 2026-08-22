package com.cangshu.ui.theme

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/**
 * 外观模式：跟随系统 / 白天 / 黑夜
 */
enum class ThemeMode {
    SYSTEM, LIGHT, DARK;

    val label: String
        get() = when (this) {
            SYSTEM -> "跟随系统"
            LIGHT -> "白天模式"
            DARK -> "黑夜模式"
        }

    companion object {
        fun from(name: String?): ThemeMode =
            entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

/**
 * 外观模式持久化（SharedPreferences），重启不丢失
 */
class ThemePrefs(context: Context) {
    private val sp = context.getSharedPreferences("theme_prefs", Context.MODE_PRIVATE)

    var mode: ThemeMode
        get() = ThemeMode.from(sp.getString("theme_mode", null))
        set(value) {
            sp.edit().putString("theme_mode", value.name).apply()
            // 同步到全局运行时状态，即时生效
            ThemeState.mode = value
        }
}

/**
 * 全局主题运行时状态（Compose 外也能读，MainActivity 组合时消费）
 */
object ThemeState {
    var mode by mutableStateOf(ThemeMode.SYSTEM)
}
