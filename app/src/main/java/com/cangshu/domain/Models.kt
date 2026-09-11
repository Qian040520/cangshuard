package com.cangshu.domain

import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

/**
 * 收益记录（对齐 iOS RevenueRecord）
 */
data class RevenueRecord(
    val id: String = UUID.randomUUID().toString(),
    val amount: Double = 0.0,
    val date: Long? = null,   // epoch ms
    val note: String? = null
)

/**
 * 自定义字段（对齐 iOS CustomField）
 */
data class CustomField(
    val key: String = "",
    val value: String = ""
)

/**
 * 资产 / 心愿共用实体（Room 表 assets，靠 isAsset 区分）
 *
 * 心愿嵌套（v3）：isWishGroup=true 为心愿大类（抽屉），parentWishId 挂到所属大类下；
 * 大类的展示价格 = 子项 price 之和，自身 price 不参与统计。
 */
data class Asset(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val category: String? = null,
    val price: Double = 0.0,
    val purchaseDate: Long? = null,
    val status: String = AssetStatus.IN_SERVICE.raw,
    val costCalcRule: String = CostCalcRule.PER_DAY.raw,
    val targetDailyMode: String = TargetDailyMode.NOT_SET.raw,
    val targetDailyValue: Double = 0.0,
    val marketPrice: Double = 0.0,
    val isAsset: Boolean = true,
    val isPinned: Boolean = false,
    val isSold: Boolean = false,
    val excludeFromTotal: Boolean = false,
    val excludeFromDailyCost: Boolean = false,
    val isWishGroup: Boolean = false,
    val parentWishId: String? = null,
    val imagePath: String? = null,   // 主图文件路径（App 私有目录）
    val notes: String? = null,
    val tags: List<String> = emptyList(),
    val revenueRecords: List<RevenueRecord> = emptyList(),
    val customFields: List<CustomField> = emptyList(),
    val additionalImages: List<String> = emptyList(), // 文件路径 / base64
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * 记账实体（Room 表 bills）
 */
data class Bill(
    val id: String = UUID.randomUUID().toString(),
    val amount: Double = 0.0,
    val isExpense: Boolean = true,
    val date: Long = System.currentTimeMillis(),
    val year: Int = 0,
    val month: Int = 0,
    val day: Int = 0,
    val merchant: String? = null,
    val location: String? = null,
    val paymentMethod: String = PaymentMethod.WECHAT.label,
    val note: String? = null,
    val backgroundImagePath: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * 计算扩展（对齐 iOS AssetEntity+Extensions，双端结果一致）
 */
val Asset.serviceDays: Int
    get() {
        val pd = purchaseDate ?: return 0
        return maxOf(0, ChronoUnit.DAYS.between(Instant.ofEpochMilli(pd), Instant.now()).toInt())
    }

val Asset.dailyCost: Double
    get() = if (serviceDays > 0) price / serviceDays else price

/** 计入总资产：未排除且未卖出 */
val Asset.shouldCountInTotal: Boolean
    get() = !excludeFromTotal && !isSold

/** 计入日均：未排除且服役中（status 可能是旧 raw 或配置 id，归一化后比较） */
val Asset.shouldCountInDaily: Boolean
    get() = !excludeFromDailyCost &&
        AssetStats.normalizeStatusId(status) == AssetStats.STATUS_IN_SERVICE

/** 是否已卖出（兼容 status=sold / s2 与 isSold 标记） */
val Asset.isActuallySold: Boolean
    get() = isSold || AssetStats.normalizeStatusId(status) == AssetStats.STATUS_SOLD

/** 引用的全部图片文件路径（删除记录 / 清理孤儿缓存时用） */
val Asset.imagePaths: List<String>
    get() = listOfNotNull(imagePath) + additionalImages

val Bill.imagePaths: List<String>
    get() = listOfNotNull(backgroundImagePath)

fun Asset.copyWithTimestamp(): Asset = copy(updatedAt = System.currentTimeMillis())
