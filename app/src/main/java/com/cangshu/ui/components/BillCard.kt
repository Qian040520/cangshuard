package com.cangshu.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cangshu.domain.Bill
import com.cangshu.ui.theme.AmountMStyle
import com.cangshu.ui.theme.expenseColor
import com.cangshu.ui.theme.incomeColor
import com.cangshu.ui.theme.textL1
import com.cangshu.ui.theme.textL3
import com.cangshu.viewmodel.formatBillTime

/**
 * 账单卡片（UI 2.2 三段式）：
 * 商户行（名称 15sp Medium L1 左 + 金额 amountM 右：支出 −红 / 收入 +绿）
 * + 信息行（支付方式 pill 左 · 时间 12sp L3 右）；背景截图 16:10 Crop 顶角裁切
 */
@Composable
fun BillCard(
    bill: Bill,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Column {
            if (bill.backgroundImagePath != null) {
                AssetImageView(
                    imagePath = bill.backgroundImagePath,
                    contentDescription = bill.merchant ?: "账单",
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.6f)
                        .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    cornerRadius = 0.dp
                )
                Spacer(Modifier.height(12.dp))
            }

            Column(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .padding(
                        // 无背景图时顶部同样需要内边距，避免内容贴住卡片上边缘
                        top = if (bill.backgroundImagePath == null) 14.dp else 0.dp,
                        bottom = 14.dp
                    )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    bill.merchant?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = textL1(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = if (bill.isExpense) "−${formatCurrency(bill.amount)}"
                        else "+${formatCurrency(bill.amount)}",
                        style = AmountMStyle,
                        color = if (bill.isExpense) expenseColor() else incomeColor()
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = bill.paymentMethod,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .background(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                RoundedCornerShape(50)
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                    Text(
                        text = formatBillTime(bill.date),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = textL3()
                    )
                }
            }
        }
    }
}
