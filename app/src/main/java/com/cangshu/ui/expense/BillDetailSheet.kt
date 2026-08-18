package com.cangshu.ui.expense

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cangshu.domain.Bill
import com.cangshu.ui.components.AssetImageView
import com.cangshu.ui.components.formatCurrency
import com.cangshu.viewmodel.ExpenseViewModel
import com.cangshu.viewmodel.formatBillDate

/**
 * 账单详情 Sheet（查看 / 编辑 / 删除）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillDetailSheet(
    bill: Bill,
    viewModel: ExpenseViewModel,
    onDismiss: () -> Unit,
    onEdit: (Bill) -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            if (bill.backgroundImagePath != null || bill.backgroundImageData != null) {
                AssetImageView(
                    imagePath = bill.backgroundImagePath,
                    imageData = bill.backgroundImageData,
                    contentDescription = "账单图",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .padding(bottom = 16.dp)
                )
            }

            Text(
                text = (if (bill.isExpense) "-" else "+") + formatCurrency(bill.amount),
                style = MaterialTheme.typography.displaySmall,
                color = if (bill.isExpense) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(16.dp))
            DetailRow("时间", formatBillDate(bill.date))
            DetailRow("商户", bill.merchant ?: "—")
            DetailRow("位置", bill.location ?: "—")
            DetailRow("支付方式", bill.paymentMethod)
            DetailRow("类型", if (bill.isExpense) "支出" else "收入")
            bill.note?.takeIf { it.isNotBlank() }?.let { DetailRow("备注", it) }

            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { viewModel.delete(bill); onDismiss() },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                    Text("删除")
                }
                Button(
                    onClick = { onEdit(bill) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                    Text("编辑")
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(80.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
    }
}
