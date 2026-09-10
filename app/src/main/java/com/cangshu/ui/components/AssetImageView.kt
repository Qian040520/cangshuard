package com.cangshu.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import com.cangshu.ui.theme.LocalIsDark
import java.io.File

/**
 * 资产图片：只读文件路径（App 私有目录），不存在则显示占位。
 * v2 起移除 imageData BLOB，图片统一走文件路径。
 *
 * 默认 ContentScale.Crop：固定比例容器内居中裁切，避免 letterbox 留白；
 * 占位图：简约物品矢量图标 + 浅灰渐变背景（深色模式自动切换深灰渐变）。
 * 加载期间显示 shimmer 骨架屏。
 */
@Composable
fun AssetImageView(
    imagePath: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    cornerRadius: Dp = 0.dp
) {
    val shape = RoundedCornerShape(cornerRadius)
    if (imagePath != null && File(imagePath).exists()) {
        SubcomposeAsyncImage(
            model = File(imagePath),
            contentDescription = contentDescription,
            modifier = modifier.clip(shape),
            contentScale = contentScale,
            loading = {
                ShimmerImagePlaceholder(modifier = Modifier.fillMaxSize())
            },
            error = {
                ImagePlaceholder(Modifier.fillMaxSize())
            }
        )
    } else {
        ImagePlaceholder(modifier.clip(shape))
    }
}

@Composable
private fun ImagePlaceholder(modifier: Modifier = Modifier) {
    val isDark = LocalIsDark.current
    // 浅色：浅灰渐变；深色：深灰渐变（保持层级感）
    val brush = if (isDark) {
        Brush.verticalGradient(0f to androidx.compose.ui.graphics.Color(0xFF3A3A3C), 1f to androidx.compose.ui.graphics.Color(0xFF2C2C2E))
    } else {
        Brush.verticalGradient(0f to androidx.compose.ui.graphics.Color(0xFFF7F7FA), 1f to androidx.compose.ui.graphics.Color(0xFFEBEBF0))
    }
    Box(
        modifier = modifier.background(brush),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.Category,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxSize(0.38f)
        )
    }
}
