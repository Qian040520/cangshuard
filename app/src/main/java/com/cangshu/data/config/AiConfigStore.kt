package com.cangshu.data.config

import android.content.Context
import android.content.SharedPreferences
import com.cangshu.util.KeyStoreCrypto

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

    /** 语音朗读开关（回答后自动读出来） */
    var ttsEnabled: Boolean
        get() = prefs.getBoolean(KEY_TTS_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_TTS_ENABLED, value).apply()

    /** 音色（TTS Voice 的 name，null = 系统默认音色） */
    var ttsVoiceName: String?
        get() = prefs.getString(KEY_TTS_VOICE, null)
        set(value) {
            if (value == null) prefs.edit().remove(KEY_TTS_VOICE).apply()
            else prefs.edit().putString(KEY_TTS_VOICE, value).apply()
        }

    /** 云端大模型 API 地址（OpenAI 兼容，默认 DeepSeek） */
    var apiBaseUrl: String
        get() = prefs.getString(KEY_API_BASE_URL, null)?.takeIf { it.isNotBlank() } ?: DEFAULT_API_BASE_URL
        set(value) = prefs.edit().putString(KEY_API_BASE_URL, value.trim()).apply()

    /**
     * 云端大模型 API Key（用户自己去官网申请，在设置里填）。
     *
     * 落盘前经 Keystore AES/GCM 加密（见 KeyStoreCrypto），prefs 里只存密文。
     * 历史版本存的明文 Key 在首次读取时自动迁移为密文。
     */
    var apiKey: String
        get() {
            val stored = prefs.getString(KEY_API_KEY, null) ?: return ""
            val plain = KeyStoreCrypto.decrypt(stored)
            // 惰性迁移：读出来和存进去不一样，说明是历史明文，回写密文
            if (plain != stored) {
                prefs.edit().putString(KEY_API_KEY, KeyStoreCrypto.encrypt(plain)).apply()
            }
            return plain
        }
        set(value) = prefs.edit().putString(KEY_API_KEY, KeyStoreCrypto.encrypt(value.trim())).apply()

    /** 模型名（默认 deepseek-chat） */
    var apiModel: String
        get() = prefs.getString(KEY_API_MODEL, null)?.takeIf { it.isNotBlank() } ?: DEFAULT_API_MODEL
        set(value) = prefs.edit().putString(KEY_API_MODEL, value.trim()).apply()

    companion object {
        private const val KEY_NAME = "assistant_name"
        private const val KEY_PERSONA = "assistant_persona"
        private const val KEY_TTS_ENABLED = "assistant_tts_enabled"
        private const val KEY_TTS_VOICE = "assistant_tts_voice"
        private const val KEY_API_BASE_URL = "api_base_url"
        private const val KEY_API_KEY = "api_key"
        private const val KEY_API_MODEL = "api_model"

        const val DEFAULT_NAME = "小藏"
        const val DEFAULT_PERSONA = "butler"
        const val DEFAULT_API_BASE_URL = "https://api.deepseek.com"
        const val DEFAULT_API_MODEL = "deepseek-chat"
    }
}
