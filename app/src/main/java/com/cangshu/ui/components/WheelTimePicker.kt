package com.cangshu.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cangshu.ui.theme.textL3

/**
 * 时/分双滚轮（00–23 / 00–59，1 分钟步进）+ 中间 24sp L3 冒号
 */
@Composable
fun WheelTimePicker(
    initialHour: Int,
    initialMinute: Int,
    onTimeChange: (hour: Int, minute: Int) -> Unit
) {
    var hour by remember { mutableIntStateOf(initialHour) }
    var minute by remember { mutableIntStateOf(initialMinute) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        WheelPicker(
            items = (0..23).toList(),
            initialIndex = initialHour,
            format = { it.toString().padStart(2, '0') },
            onItemSelected = { h, _ ->
                hour = h
                onTimeChange(h, minute)
            },
            modifier = Modifier.width(88.dp)
        )
        Text(
            text = ":",
            style = TextStyle(fontSize = 24.sp),
            color = textL3()
        )
        WheelPicker(
            items = (0..59).toList(),
            initialIndex = initialMinute,
            format = { it.toString().padStart(2, '0') },
            onItemSelected = { m, _ ->
                minute = m
                onTimeChange(hour, m)
            },
            modifier = Modifier.width(88.dp)
        )
    }
}
