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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cangshu.domain.Bill
import com.cangshu.viewmodel.formatBillTime

/**
 * 记账卡片（瀑布流）：金额 / 商户 / 支付方式 / 简短时间
 */
@Composable
fun BillCard(
    bill: Bill,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            if (bill.backgroundImagePath != null || bill.backgroundImageData != null) {
                AssetImageView(
                    imagePath = bill.backgroundImagePath,
                    imageData = bill.backgroundImageData,
                    contentDescription = bill.merchant ?: "账单",
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.6f)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
                Spacer(Modifier.height(10.dp))
            }

            Column(modifier = Modifier.padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
                Text(
                    text = if (bill.isExpense) "-${formatCurrency(bill.amount)}"
                    else "+${formatCurrency(bill.amount)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (bill.isExpense) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.primary
                )
                bill.merchant?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = bill.paymentMethod,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = formatBillTime(bill.date),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
