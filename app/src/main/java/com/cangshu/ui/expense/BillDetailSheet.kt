package com.cangshu.ui.expense

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.cangshu.domain.Bill
import com.cangshu.ui.components.AssetImageView
import com.cangshu.ui.components.CangshuSheet
import com.cangshu.ui.components.DetailActionBar
import com.cangshu.ui.components.DetailInfoRow
import com.cangshu.ui.components.GlassButton
import com.cangshu.ui.components.GlassCard
import com.cangshu.ui.components.formatCurrency
import com.cangshu.ui.theme.AmountXLStyle
import com.cangshu.ui.theme.CangshuTokens
import com.cangshu.ui.theme.expenseColor
import com.cangshu.ui.theme.incomeColor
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
    CangshuSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            if (bill.backgroundImagePath != null) {
                AssetImageView(
                    imagePath = bill.backgroundImagePath,
                    contentDescription = "账单图",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    // 规范顶部大图圆角 32dp（与 Sheet 顶角同档）
                    cornerRadius = CangshuTokens.Radius.sheet
                )
                Spacer(Modifier.height(16.dp))
            }

            Text(
                text = (if (bill.isExpense) "−" else "+") + formatCurrency(bill.amount),
                style = AmountXLStyle,
                color = if (bill.isExpense) expenseColor() else incomeColor()
            )

            Spacer(Modifier.height(16.dp))
            // 信息区：磨砂分组卡 + 行式排列 + 行间细分割线
            val infoLines = buildList {
                add("时间" to formatBillDate(bill.date))
                add("商户" to (bill.merchant ?: "—"))
                add("位置" to (bill.location ?: "—"))
                add("支付方式" to bill.paymentMethod)
                add("类型" to if (bill.isExpense) "支出" else "收入")
                bill.note?.takeIf { it.isNotBlank() }?.let { add("备注" to it) }
            }
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = CangshuTokens.Radius.md
            ) {
                Column {
                    infoLines.forEachIndexed { i, (label, value) ->
                        DetailInfoRow(
                            label = label,
                            value = value,
                            showDivider = i != infoLines.lastIndex
                        )
                    }
                }
            }

            // 底部操作栏：磨砂容器，删除（灰底红字）/ 编辑（蓝色胶囊）
            Spacer(Modifier.height(20.dp))
            DetailActionBar {
                GlassButton(
                    onClick = { viewModel.delete(bill); onDismiss() },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Outlined.Delete, contentDescription = null,
                        modifier = Modifier.padding(end = 4.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
                GlassButton(
                    onClick = { onEdit(bill) },
                    modifier = Modifier.weight(1f),
                    tinted = true
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.padding(end = 4.dp), tint = Color.White)
                    Text("编辑", color = Color.White)
                }
            }
        }
    }
}
