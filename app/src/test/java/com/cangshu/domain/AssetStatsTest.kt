package com.cangshu.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * AssetStats 纯函数单测：legacyStatusId / statusMatches / filter / summarize / top*
 */
class AssetStatsTest {

    private fun asset(
        id: String = "a1",
        name: String = "物品",
        category: String? = null,
        price: Double = 100.0,
        status: String = AssetStatus.IN_SERVICE.raw,
        isSold: Boolean = false,
        excludeFromTotal: Boolean = false,
        excludeFromDailyCost: Boolean = false,
        tags: List<String> = emptyList()
    ) = Asset(
        id = id,
        name = name,
        category = category,
        price = price,
        status = status,
        isSold = isSold,
        excludeFromTotal = excludeFromTotal,
        excludeFromDailyCost = excludeFromDailyCost,
        tags = tags
    )

    private val statuses = listOf(
        StatusOption("s0", "服役中"),
        StatusOption("s1", "已退役"),
        StatusOption("s2", "已卖出")
    )

    @Test
    fun legacyStatusId_mapsOldRawToNewId() {
        assertEquals("s0", AssetStats.legacyStatusId("inService"))
        assertEquals("s1", AssetStats.legacyStatusId("retired"))
        assertEquals("s2", AssetStats.legacyStatusId("sold"))
        assertNull(AssetStats.legacyStatusId(null))
        assertNull(AssetStats.legacyStatusId("unknown"))
    }

    @Test
    fun statusMatches_acceptsNewIdAndLegacyRaw() {
        assertTrue(AssetStats.statusMatches("s0", "s0"))
        assertTrue(AssetStats.statusMatches("inService", "s0"))
        assertFalse(AssetStats.statusMatches("inService", "s1"))
    }

    @Test
    fun filterByCategory_nullReturnsAll() {
        val list = listOf(asset(category = "数码"), asset(category = null))
        assertEquals(2, AssetStats.filterByCategory(list, null).size)
    }

    @Test
    fun filterByCategory_uncategorizedMatchesBlank() {
        val list = listOf(asset(category = "数码"), asset(category = null), asset(category = ""))
        val result = AssetStats.filterByCategory(list, AssetStats.UNCATEGORIZED)
        assertEquals(2, result.size)
        assertTrue(result.none { it.category == "数码" })
    }

    @Test
    fun filterByStatus_compatibleWithLegacyRaw() {
        val list = listOf(asset(status = "inService"), asset(status = "s1"))
        assertEquals(1, AssetStats.filterByStatus(list, "s0").size)
    }

    @Test
    fun summarize_countsValueAndStatusDistribution() {
        val list = listOf(
            asset(id = "1", price = 100.0, status = "inService"),
            asset(id = "2", price = 200.0, status = "inService"),
            asset(id = "3", price = 50.0, status = "s1"),
            asset(id = "4", price = 999.0, status = "s2", isSold = true) // 已卖出，不计总额
        )
        val summary = AssetStats.summarize(list, statuses)
        assertEquals(4, summary.count)
        // 计入总额：排除已卖出 → 100 + 200 + 50 = 350
        assertEquals(350.0, summary.totalValue, 0.001)
        // 计入日均：仅服役中 → 100 + 200 = 300（无 purchaseDate 时 dailyCost = price）
        assertEquals(300.0, summary.totalDailyCost, 0.001)
        // 状态分布：服役中 2、已退役 1、已卖出 1
        assertEquals(listOf("服役中" to 2, "已退役" to 1, "已卖出" to 1), summary.statusCounts)
    }

    @Test
    fun topByCategory_groupsAndSortsDescending() {
        val list = listOf(
            asset(id = "1", category = "数码", price = 300.0),
            asset(id = "2", category = "图书", price = 100.0),
            asset(id = "3", category = "数码", price = 200.0)
        )
        val top = AssetStats.topByCategory(list, limit = 6)
        assertEquals("数码", top.first().first)
        assertEquals(500.0, top.first().second, 0.001)
    }

    @Test
    fun topByDailyCost_excludesNonService() {
        val list = listOf(
            asset(id = "1", price = 100.0, status = "inService"),
            asset(id = "2", price = 999.0, status = "s2", isSold = true)
        )
        val top = AssetStats.topByDailyCost(list)
        assertEquals(1, top.size)
        assertEquals("物品", top.first().first)
    }
}
