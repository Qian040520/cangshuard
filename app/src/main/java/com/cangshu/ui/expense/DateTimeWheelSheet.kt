package com.cangshu.ui.expense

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
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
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
import com.cangshu.ui.components.WheelTimePicker
import com.cangshu.ui.theme.cardBg
import com.cangshu.ui.theme.hairline
import com.cangshu.ui.theme.textL1
import com.cangshu.ui.theme.textL2
import com.cangshu.ui.theme.textL3
import com.cangshu.ui.theme.trackColor
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * 日期 + 时间选择弹窗（iOS 闹钟式，UI 2.2）：
 * rXl 28dp 卡面 + 60% 遮罩（Android 12+ 背景 24dp 模糊）+ 入场 scale/fade 200ms；
 * M3 日历令牌化（选中日主蓝圆底白字）+ 时/分双滚轮 + 取消/确定双按钮。
 * 四种等价关闭（遮罩 / 返回键 / ✕ / 取消）均不回写。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateTimeWheelSheet(
    initialMs: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val cal = remember(initialMs) {
        Calendar.getInstance().apply { timeInMillis = initialMs }
    }
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMs)
    var hour by remember { mutableIntStateOf(cal.get(Calendar.HOUR_OF_DAY)) }
    var minute by remember { mutableIntStateOf(cal.get(Calendar.MINUTE)) }

    // 入场动画 scale 0.96→1.0 + fade，200ms
    val scale = remember { Animatable(0.96f) }
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { scale.animateTo(1f, tween(200)) }
        launch { alpha.animateTo(1f, tween(200)) }
    }

    // 遮罩背景模糊（Android 12+，低版本自动降级为纯 60% 遮罩）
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
                    // 消费空白处点击，避免穿透到遮罩误关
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
                        .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "选择日期与时间",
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

                // 日历（M3 令牌化：选中日主蓝圆底白字、星期行 L3、去标题行）
                DatePicker(
                    state = datePickerState,
                    title = null,
                    colors = DatePickerDefaults.colors(
                        containerColor = Color.Transparent,
                        selectedDayContainerColor = MaterialTheme.colorScheme.primary,
                        selectedDayContentColor = Color.White,
                        dayContentColor = textL1(),
                        todayContentColor = MaterialTheme.colorScheme.primary,
                        weekdayContentColor = textL3(),
                        subheadContentColor = textL2(),
                        yearContentColor = textL2(),
                        currentYearContentColor = textL1(),
                        selectedYearContainerColor = MaterialTheme.colorScheme.primary,
                        selectedYearContentColor = Color.White,
                        dividerColor = hairline()
                    )
                )

                // 时/分双滚轮
                WheelTimePicker(
                    initialHour = hour,
                    initialMinute = minute,
                    onTimeChange = { h, m ->
                        hour = h
                        minute = m
                    }
                )

                // 底部按钮：取消（track 底）/ 确定（主蓝）
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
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
                                val selectedDateMs = datePickerState.selectedDateMillis ?: initialMs
                                val resultCal = Calendar.getInstance().apply {
                                    timeInMillis = selectedDateMs
                                    set(Calendar.HOUR_OF_DAY, hour)
                                    set(Calendar.MINUTE, minute)
                                    set(Calendar.SECOND, 0)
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
