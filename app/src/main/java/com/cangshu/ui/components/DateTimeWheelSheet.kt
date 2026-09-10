package com.cangshu.ui.components

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.cangshu.ui.theme.cardBg
import com.cangshu.ui.theme.hairline
import com.cangshu.ui.theme.textL1
import com.cangshu.ui.theme.textL2
import com.cangshu.ui.theme.textL3
import com.cangshu.ui.theme.trackColor
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * 滚筒日期时间选择弹窗（iOS 闹钟式）：
 * 年/月/日 + 时/分五滚轮，日列随年月天数联动重建；
 * 快捷按钮「今天 / 昨天 / 上周」一键填充；取消/确定双按钮，四种关闭方式均不回写。
 */
@Composable
fun DateTimeWheelSheet(
    initialMs: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
    title: String = "选择日期与时间"
) {
    val initCal = remember(initialMs) {
        Calendar.getInstance().apply { timeInMillis = initialMs }
    }
    val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
    val years = remember { (currentYear - 10..currentYear + 2).toList() }

    var year by remember { mutableIntStateOf(initCal.get(Calendar.YEAR).coerceIn(years.first(), years.last())) }
    var month by remember { mutableIntStateOf(initCal.get(Calendar.MONTH) + 1) }
    var day by remember { mutableIntStateOf(initCal.get(Calendar.DAY_OF_MONTH)) }
    var hour by remember { mutableIntStateOf(initCal.get(Calendar.HOUR_OF_DAY)) }
    var minute by remember { mutableIntStateOf(initCal.get(Calendar.MINUTE)) }

    // 日列随年月联动：天数变化时钳制选中日并重建滚轮
    val daysInMonth = remember(year, month) {
        val c = Calendar.getInstance()
        c.set(year, month - 1, 1)
        c.getActualMaximum(Calendar.DAY_OF_MONTH)
    }
    if (day > daysInMonth) day = daysInMonth

    // 快捷填充后强制滚轮回位
    var wheelResetKey by remember { mutableIntStateOf(0) }
    fun applyQuick(offsetDays: Int) {
        val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offsetDays) }
        year = c.get(Calendar.YEAR).coerceIn(years.first(), years.last())
        month = c.get(Calendar.MONTH) + 1
        day = c.get(Calendar.DAY_OF_MONTH)
        hour = c.get(Calendar.HOUR_OF_DAY)
        minute = c.get(Calendar.MINUTE)
        wheelResetKey++
    }

    // 入场动画 scale 0.96→1.0 + fade，200ms
    val scale = remember { Animatable(0.96f) }
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { scale.animateTo(1f, tween(200)) }
        launch { alpha.animateTo(1f, tween(200)) }
    }

    // 遮罩背景模糊（Android 12+，低版本降级为纯 60% 遮罩）
    val view = LocalView.current
    val density = LocalDensity.current
    SideEffect {
        if (Build.VERSION.SDK_INT >= 31) {
            (view.parent as? DialogWindowProvider)?.window?.setBackgroundBlurRadius(
                with(density) { 24.dp.toPx() }.toInt()
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.6f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onDismiss() },
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .scale(scale.value)
                    .alpha(alpha.value)
                    .clip(RoundedCornerShape(28.dp))
                    .background(cardBg())
                    .border(1.dp, hairline(), RoundedCornerShape(28.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {},
                    horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 头部：标题 + 关闭
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = textL1(),
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "关闭",
                        tint = textL2(),
                        modifier = Modifier
                            .size(24.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onDismiss() }
                            .padding(4.dp)
                    )
                }

                // 快捷日期：今天 / 昨天 / 上周
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickDateChip(label = "今天", onClick = { applyQuick(0) }, modifier = Modifier.weight(1f))
                    QuickDateChip(label = "昨天", onClick = { applyQuick(-1) }, modifier = Modifier.weight(1f))
                    QuickDateChip(label = "上周", onClick = { applyQuick(-7) }, modifier = Modifier.weight(1f))
                }

                key(wheelResetKey) {
                    // 年 / 月 / 日 三滚轮（日列随年月天数重建）
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        WheelPicker(
                            items = years,
                            initialIndex = years.indexOf(year).coerceAtLeast(0),
                            format = { "${it}年" },
                            onItemSelected = { y, _ -> year = y },
                            modifier = Modifier.weight(1.2f)
                        )
                        WheelPicker(
                            items = (1..12).toList(),
                            initialIndex = month - 1,
                            format = { "${it}月" },
                            onItemSelected = { m, _ -> month = m },
                            modifier = Modifier.weight(1f)
                        )
                        key("$year-$month") {
                            WheelPicker(
                                items = (1..daysInMonth).toList(),
                                initialIndex = day - 1,
                                format = { "${it}日" },
                                onItemSelected = { d, _ -> day = d },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // 分隔线
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 2.dp)
                            .height(0.5.dp)
                            .background(hairline())
                    )

                    // 时 / 分 双滚轮
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        WheelPicker(
                            items = (0..23).toList(),
                            initialIndex = hour,
                            format = { it.toString().padStart(2, '0') },
                            onItemSelected = { h, _ -> hour = h },
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = ":",
                            style = MaterialTheme.typography.titleLarge,
                            color = textL3(),
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        WheelPicker(
                            items = (0..59).toList(),
                            initialIndex = minute,
                            format = { it.toString().padStart(2, '0') },
                            onItemSelected = { m, _ -> minute = m },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 底部按钮：取消（track 底）/ 确定（主蓝）
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(50))
                            .background(trackColor())
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onDismiss() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "取消",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            ),
                            color = textL2()
                        )
                    }

                    val confirmInteraction = remember { MutableInteractionSource() }
                    val pressed by confirmInteraction.collectIsPressedAsState()
                    val confirmScale by animateFloatAsState(
                        targetValue = if (pressed) 0.96f else 1f,
                        label = "confirmScale"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .scale(confirmScale)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable(
                                interactionSource = confirmInteraction,
                                indication = null
                            ) {
                                val resultCal = Calendar.getInstance().apply {
                                    set(
                                        year,
                                        month - 1,
                                        day.coerceAtMost(daysInMonth),
                                        hour,
                                        minute,
                                        0
                                    )
                                    set(Calendar.MILLISECOND, 0)
                                }
                                onConfirm(resultCal.timeInMillis)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "确定",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            ),
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

/** 快捷日期胶囊按钮：今天/昨天/上周 */
@Composable
private fun QuickDateChip(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val chipScale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        label = "quickChipScale"
    )
    Box(
        modifier = modifier
            .height(34.dp)
            .scale(chipScale)
            .clip(RoundedCornerShape(50))
            .background(trackColor())
            .border(0.5.dp, hairline(), RoundedCornerShape(50))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = textL2()
        )
    }
}
