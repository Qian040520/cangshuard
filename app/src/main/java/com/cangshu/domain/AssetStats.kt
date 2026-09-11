package com.cangshu.domain

/**
 * 自定义状态选项（id 稳定，改名不影响已存数据的 status 字段）
 */
data class StatusOption(val id: String, val name: String)

/**
 * 藏书统计口径（纯函数，无 Android 依赖）
 *
 * 背景：藏书页总览与趋势页原本各自 filter + sumOf 算一遍，
 * 两处逻辑重复且容易漂移。这里收敛成唯一实现，UI 只负责渲染。
 */
object AssetStats {

    const val UNCATEGORIZED = "未分类"

    data class Summary(
        val count: Int = 0,
        val totalValue: Double = 0.0,
        val totalDailyCost: Double = 0.0,
        /** 状态分布（名称 → 数量，过滤掉数量为 0 的状态） */
        val statusCounts: List<Pair<String, Int>> = emptyList()
    )

    private val LEGACY_STATUS_IDS = mapOf(
        "inService" to "s0",
        "retired" to "s1",
        "sold" to "s2"
    )

    /** 默认状态 id：id 稳定，用户在设置里改名不影响口径判断 */
    const val STATUS_IN_SERVICE = "s0"
    const val STATUS_RETIRED = "s1"
    const val STATUS_SOLD = "s2"

    /** 旧固定枚举 raw → 新配置 id（存量数据兼容） */
    fun legacyStatusId(raw: String?): String? = raw?.let { LEGACY_STATUS_IDS[it] }

    /** 归一化为配置 id：legacy raw 与配置 id 都收敛到同一表示 */
    fun normalizeStatusId(raw: String?): String? = legacyStatusId(raw) ?: raw

    /** 条目状态是否匹配筛选 id（兼容旧 raw 值） */
    fun statusMatches(assetStatus: String?, filterId: String): Boolean =
        assetStatus == filterId || legacyStatusId(assetStatus) == filterId

    /** 分类筛选（"未分类" 等价于空分类） */
    fun filterByCategory(assets: List<Asset>, category: String?): List<Asset> =
        when {
            category == null -> assets
            category == UNCATEGORIZED -> assets.filter { it.category.isNullOrBlank() }
            else -> assets.filter { it.category == category }
        }

    fun filterByStatus(assets: List<Asset>, status: String?): List<Asset> =
        if (status == null) assets else assets.filter { statusMatches(it.status, status) }

    /** 分类 + 状态组合筛选 */
    fun filter(assets: List<Asset>, category: String?, status: String?): List<Asset> =
        filterByStatus(filterByCategory(assets, category), status)

    /** 总览统计：与筛选口径一致（计入总额 / 计入日均的规则同一套） */
    fun summarize(
        assets: List<Asset>,
        statusOptions: List<StatusOption>,
        category: String? = null,
        status: String? = null
    ): Summary {
        val result = filter(assets, category, status)
        return Summary(
            count = result.size,
            totalValue = result.filter { it.shouldCountInTotal }.sumOf { it.price },
            totalDailyCost = result.filter { it.shouldCountInDaily }.sumOf { it.dailyCost },
            statusCounts = statusOptions.mapNotNull { s ->
                val c = result.count { statusMatches(it.status, s.id) }
                if (c > 0) s.name to c else null
            }
        )
    }

    /** 分类金额 Top N（口径同总览：只统计计入总额的条目） */
    fun topByCategory(assets: List<Asset>, limit: Int = 6): List<Pair<String, Double>> =
        assets.filter { it.shouldCountInTotal }
            .groupBy { it.category?.takeIf { c -> c.isNotBlank() } ?: UNCATEGORIZED }
            .map { (k, v) -> k to v.sumOf { it.price } }
            .sortedByDescending { it.second }
            .take(limit)

    fun topByDailyCost(assets: List<Asset>, limit: Int = 6): List<Pair<String, Double>> =
        assets.filter { it.shouldCountInDaily }
            .sortedByDescending { it.dailyCost }
            .take(limit)
            .map { it.name.ifBlank { UNNAMED } to it.dailyCost }

    fun topByValue(assets: List<Asset>, limit: Int = 6): List<Pair<String, Double>> =
        assets.filter { it.shouldCountInTotal }
            .sortedByDescending { it.price }
            .take(limit)
            .map { it.name.ifBlank { UNNAMED } to it.price }

    private const val UNNAMED = "未命名"
}
