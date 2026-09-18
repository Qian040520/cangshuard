package com.cangshu.ai

/**
 * AI 助手人设（语气模板）。
 *
 * 同一份 HealthReport 数据，不同人设只换措辞与语气包装，数据绝不因此改变。
 * 预设 3 个，用户可在后续版本自定义更多。
 */
enum class Persona(val id: String, val label: String, val tagline: String) {
    BUTLER("butler", "专业管家", "稳妥克制，只报数据"),
    FRIEND("friend", "吐槽朋友", "爱开玩笑，说话直接"),
    THRIFTY("thrifty", "精打细算师傅", "盯着每一分钱，爱算账");

    /** 欢迎语（{name} 由用户自定义的助手名字填充） */
    fun welcome(name: String): String = when (this) {
        BUTLER -> "嗨，我是 $name 👋 藏书和账单我都记着呢，想查点啥直接问，或者点下面的快捷问题。"
        FRIEND -> "嘿，我是 $name。你那点账我都盯着呢，想问啥直接说。"
        THRIFTY -> "$name 在呢。省钱的事交给我，先看看你最近的账。"
    }

    /** 回答语气包装：给正文加一层人设特征，数据文本不动 */
    fun flavor(text: String): String = when (this) {
        BUTLER -> text
        FRIEND -> "$text —— 别嫌我唠叨，我是为你好。"
        THRIFTY -> "$text 过日子，还是得精打细算。"
    }

    /** 无输入时引导语 */
    fun idleHint(name: String): String = when (this) {
        BUTLER -> "我在这儿，$name。有什么想知道的？"
        FRIEND -> "$name，别愣着，问点啥呗。"
        THRIFTY -> "$name，账单在这儿，随时来盘。"
    }

    companion object {
        fun from(id: String): Persona = entries.firstOrNull { it.id == id } ?: BUTLER
    }
}
