package com.cangshu.ui.theme

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.cangshu.util.ImageStorage
import java.io.File

/**
 * 背景类型（参考 QQ 音乐自定义背景）：
 * DEFAULT 跟随主题的 iOS 分组灰 / COLOR 纯色预设 / IMAGE 相册图片（可调模糊 + 压暗）
 */
enum class BackgroundType {
    DEFAULT, COLOR, IMAGE;

    val label: String
        get() = when (this) {
            DEFAULT -> "默认"
            COLOR -> "纯色"
            IMAGE -> "图片"
        }

    companion object {
        fun from(name: String?): BackgroundType =
            entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

/**
 * 全局背景配置（全部页面生效）。
 * 图片存 App 私有目录 background/（独立于 images/，不会被孤儿清理误删），
 * 文件丢失时按默认背景渲染，不渲染残缺路径。
 */
data class BackgroundConfig(
    val type: BackgroundType,
    /** COLOR 类型的纯色索引，对应 [PRESET_COLORS] */
    val colorIndex: Int,
    val imagePath: String?,
    /** 图片模糊半径 0..25dp（0 = 原图清晰） */
    val blurDp: Float,
    /** 压暗纱罩强度 0..1，主题底色覆盖，保证前景可读 */
    val dim: Float
) {
    fun effectiveImagePath(): String? =
        if (type == BackgroundType.IMAGE) imagePath?.takeIf { File(it).exists() } else null
}

/**
 * 背景持久化（SharedPreferences），与 ThemePrefs 同模式：
 * 写入时同步 BackgroundState，全局即时生效。
 */
class BackgroundPrefs(context: Context) {
    private val sp = context.getSharedPreferences("background_prefs", Context.MODE_PRIVATE)

    /** 启动时恢复 */
    fun load(): BackgroundConfig = BackgroundConfig(
        type = BackgroundType.from(sp.getString("type", null)),
        colorIndex = sp.getInt("color_index", 0).coerceIn(PRESET_COLORS.indices),
        imagePath = sp.getString("image_path", null),
        blurDp = sp.getFloat("blur_dp", 0f).coerceIn(0f, MAX_BLUR_DP),
        dim = sp.getFloat("dim", DEFAULT_DIM).coerceIn(0f, 1f)
    )

    fun setType(type: BackgroundType) {
        sp.edit().putString("type", type.name).apply()
        BackgroundState.config = BackgroundState.config.copy(type = type)
    }

    fun setColor(index: Int) {
        sp.edit().putInt("color_index", index).apply()
        BackgroundState.config = BackgroundState.config.copy(colorIndex = index)
    }

    fun setImage(path: String) {
        sp.edit().putString("image_path", path).apply()
        BackgroundState.config = BackgroundState.config.copy(imagePath = path)
    }

    fun setBlur(dp: Float) {
        sp.edit().putFloat("blur_dp", dp).apply()
        BackgroundState.config = BackgroundState.config.copy(blurDp = dp)
    }

    fun setDim(dim: Float) {
        sp.edit().putFloat("dim", dim).apply()
        BackgroundState.config = BackgroundState.config.copy(dim = dim)
    }

    /** 恢复默认：清配置 + 删除背景图文件 */
    fun reset(context: Context) {
        sp.edit().clear().apply()
        ImageStorage.deleteWallpaper(context)
        BackgroundState.config = BackgroundConfig(
            BackgroundType.DEFAULT, 0, null, 0f, DEFAULT_DIM
        )
    }

    companion object {
        /** 纯色背景预设（系统语义色系，压暗纱罩可再调） */
        val PRESET_COLORS = listOf(
            Color(0xFF0A84FF), // 蓝
            Color(0xFF30D158), // 绿
            Color(0xFF64D2FF), // 青
            Color(0xFFBF5AF2), // 紫
            Color(0xFFFF375F), // 粉红
            Color(0xFFFF9F0A), // 橙
            Color(0xFFFFD60A), // 黄
            Color(0xFF1C1C1E)  // 墨黑
        )

        /** 默认压暗程度：覆盖 40% 主题底色，前景可读性与背景可见度平衡 */
        const val DEFAULT_DIM = 0.40f

        /** 图片模糊上限（dp），QQ 音乐毛玻璃档位再上探一档 */
        const val MAX_BLUR_DP = 25f
    }
}

/**
 * 全局背景运行时状态：GradientBackground 与设置页共同读写，改动即时全局生效
 */
object BackgroundState {
    var config by mutableStateOf(
        BackgroundConfig(BackgroundType.DEFAULT, 0, null, 0f, BackgroundPrefs.DEFAULT_DIM)
    )
}
