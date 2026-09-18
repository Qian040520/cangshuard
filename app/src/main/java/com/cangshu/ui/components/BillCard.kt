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
import androidx.compose.foundation.layout.size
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
import com.cangshu.ui.theme.CangshuTokens
import com.cangshu.ui.theme.expenseColor
import com.cangshu.ui.theme.incomeColor
import com.cangshu.ui.theme.textL1
import com.cangshu.ui.theme.textL3
import com.cangshu.viewmodel.formatBillTime

/**
 * 账单卡片 — iOS 规范列表行
 *
 * 规范：左侧缩略图圆角 12dp，右侧金额（支出红 / 收入绿）+ 时间灰色。
 * 中间列放商户名与支付方式胶囊；无背景截图时缩略图位留空，文字顶到左边。
 *
 * 形态变化：原先是「顶部通栏截图 + 下方两行」的瀑布流卡，
 * 现在换成单行式列表，配合记账页的单列滚动。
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            bill.backgroundImagePath?.let { path ->
                AssetImageView(
                    imagePath = path,
                    contentDescription = bill.merchant ?: "账单",
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(CangshuTokens.Radius.sm))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    cornerRadius = CangshuTokens.Radius.sm
                )
                Spacer(Modifier.width(12.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bill.merchant?.takeIf { it.isNotBlank() } ?: "未命名账单",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = textL1(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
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
            }

            Spacer(Modifier.width(10.dp))
            // 右列：金额在上（语义色）、时间在下（灰），与规范「右侧金额 + 时间灰色」一致
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (bill.isExpense) "−${formatCurrency(bill.amount)}"
                    else "+${formatCurrency(bill.amount)}",
                    style = AmountMStyle,
                    color = if (bill.isExpense) expenseColor() else incomeColor()
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = formatBillTime(bill.date),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = textL3()
                )
            }
        }
    }
}
