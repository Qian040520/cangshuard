package com.cangshu.data.config

import android.content.Context
import android.content.SharedPreferences

/**
 * AI 助手配置（SharedPreferences 本地持久化，重启不丢失）。
 *
 * 模式对齐 AssetConfigStore：不碰 Room（避免动 cangshu.db 迁移），
 * 只存轻量偏好：助手名字、人设 id。
 */
class AiConfigStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("ai_config", Context.MODE_PRIVATE)

    /** 助手名字（用户自定义，默认「小藏」） */
    var name: String
        get() = prefs.getString(KEY_NAME, null)?.takeIf { it.isNotBlank() } ?: DEFAULT_NAME
        set(value) = prefs.edit().putString(KEY_NAME, value.trim()).apply()

    /** 人设 id（Persona.from 解析，非法值回落默认） */
    var personaId: String
        get() = prefs.getString(KEY_PERSONA, null) ?: DEFAULT_PERSONA
        set(value) = prefs.edit().putString(KEY_PERSONA, value).apply()

    companion object {
        private const val KEY_NAME = "assistant_name"
        private const val KEY_PERSONA = "assistant_persona"

        const val DEFAULT_NAME = "小藏"
        const val DEFAULT_PERSONA = "butler"
    }
}
