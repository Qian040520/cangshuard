package com.cangshu.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Photo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import java.io.File

/**
 * 资产图片：只读文件路径（App 私有目录），不存在则显示占位。
 * v2 起移除 imageData BLOB，图片统一走文件路径。
 *
 * 默认 ContentScale.Crop：固定比例容器内居中裁切，避免 letterbox 留白；
 * 需要完整显示原始比例时调用处显式传 ContentScale.Fit。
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
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.Photo,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxSize(0.4f)
        )
    }
}
