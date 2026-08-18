package com.cangshu.domain

/**
 * 资产状态（与 iOS 完全一致，raw 值不变）
 */
enum class AssetStatus(val raw: String, val label: String) {
    IN_SERVICE("inService", "服役中"),
    RETIRED("retired", "已退役"),
    SOLD("sold", "已卖出");

    companion object {
        fun from(raw: String): AssetStatus =
            entries.firstOrNull { it.raw == raw } ?: IN_SERVICE
    }
}

/**
 * 成本计算规则
 */
enum class CostCalcRule(val raw: String, val label: String) {
    PER_DAY("perDay", "按天"),
    PER_USE("perUse", "按次"),
    CUSTOM("custom", "自定义");

    companion object {
        fun from(raw: String): CostCalcRule =
            entries.firstOrNull { it.raw == raw } ?: PER_DAY
    }
}

/**
 * 目标日均模式
 */
enum class TargetDailyMode(val raw: String, val label: String) {
    NOT_SET("notSet", "不设定"),
    BY_PRICE("byPrice", "按价格"),
    BY_DATE("byDate", "按日期"),
    CUSTOM("custom", "自定义");

    companion object {
        fun from(raw: String): TargetDailyMode =
            entries.firstOrNull { it.raw == raw } ?: NOT_SET
    }
}

/**
 * 资产排序规则（7 种）
 */
enum class SortRule(val label: String) {
    DRAG_SORT("手动排序"),
    ADDED_TIME("添加时间"),
    PURCHASE_TIME("购买时间"),
    SERVICE_DAYS("服役天数"),
    ITEM_VALUE("物品价值"),
    DAILY_COST("日均消耗"),
    ITEM_STATUS("物品状态")
}

/**
 * 排序方向
 */
enum class SortDirection(val label: String) {
    ASCENDING("正序"),
    DESCENDING("倒序")
}

/**
 * 支付方式（与 iOS 顺序、文案一致）
 */
enum class PaymentMethod(val label: String) {
    WECHAT("微信"),
    ALIPAY("支付宝"),
    BANK_CARD("银行卡"),
    CASH("现金"),
    OTHER("其他")
}

/**
 * 记账排序规则（4 种）
 */
enum class BillSortRule(val label: String) {
    DATE_DESC("时间倒序"),
    DATE_ASC("时间正序"),
    AMOUNT_DESC("金额降序"),
    AMOUNT_ASC("金额升序")
}

/**
 * 记账筛选模式
 */
enum class BillFilterMode(val label: String) {
    YEAR("年"),
    MONTH("月"),
    DAY("日")
}
