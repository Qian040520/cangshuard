package com.cangshu.util

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice

/**
 * AI 助手语音朗读（TTS）：回答后把文本读出来。
 *
 * 单例，用系统 TTS 引擎（国产机自带语音引擎提供中文音色，无 GMS 依赖）。
 * 音色通过 Voice 的 name 持久化选择，换设备/换引擎后若 name 失效则回落默认。
 */
object AiTts {

    private var tts: TextToSpeech? = null
    private var pendingVoiceName: String? = null

    /** 初始化（幂等）；voiceName 为已保存的音色，init 完成后再应用 */
    fun init(context: Context, voiceName: String?) {
        pendingVoiceName = voiceName
        if (tts != null) {
            applyVoice(voiceName)
            return
        }
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                applyVoice(pendingVoiceName)
            }
        }
    }

    private fun applyVoice(name: String?) {
        val t = tts ?: return
        if (name != null) {
            t.voices.firstOrNull { it.name == name }?.let { t.voice = it }
        }
    }

    /** 可用中文音色（TTS 就绪前返回空列表） */
    fun chineseVoices(): List<Voice> =
        tts?.voices?.filter { it.locale.language == "zh" }?.sortedBy { it.name } ?: emptyList()

    /** 朗读（覆盖之前的朗读） */
    fun speak(text: String) {
        val t = tts ?: return
        t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "ai_reply_${System.currentTimeMillis()}")
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.shutdown()
        tts = null
    }
}
