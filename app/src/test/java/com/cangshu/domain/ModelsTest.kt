package com.cangshu.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * domain 纯计算扩展单测：serviceDays / dailyCost / shouldCount* / isActuallySold / imagePaths
 */
class ModelsTest {

    private fun asset(
        price: Double = 100.0,
        purchaseDate: Long? = null,
        status: String = AssetStatus.IN_SERVICE.raw,
        isSold: Boolean = false,
        excludeFromTotal: Boolean = false,
        excludeFromDailyCost: Boolean = false,
        imagePath: String? = null,
        additionalImages: List<String> = emptyList()
    ) = Asset(
        id = "a1",
        name = "测试物品",
        price = price,
        purchaseDate = purchaseDate,
        status = status,
        isSold = isSold,
        excludeFromTotal = excludeFromTotal,
        excludeFromDailyCost = excludeFromDailyCost,
        imagePath = imagePath,
        additionalImages = additionalImages
    )

    private val daysAgo = { n: Long -> System.currentTimeMillis() - n * 24 * 60 * 60 * 1000 }

    @Test
    fun serviceDays_nullPurchaseDate_returnsZero() {
        assertEquals(0, asset(purchaseDate = null).serviceDays)
    }

    @Test
    fun serviceDays_futureDate_returnsZero() {
        assertEquals(0, asset(purchaseDate = System.currentTimeMillis() + 86_400_000L).serviceDays)
    }

    @Test
    fun serviceDays_tenDaysAgo_returnsAtLeastNine() {
        // 用宽松断言避免时钟/时区边界抖动
        assertTrue(asset(purchaseDate = daysAgo(10)).serviceDays in 9..11)
    }

    @Test
    fun dailyCost_withServiceDays_dividesPrice() {
        assertEquals(10.0, asset(price = 100.0, purchaseDate = daysAgo(10)).dailyCost, 1.0)
    }

    @Test
    fun dailyCost_withoutPurchaseDate_equalsPrice() {
        assertEquals(100.0, asset(price = 100.0, purchaseDate = null).dailyCost, 0.001)
    }

    @Test
    fun shouldCountInTotal_excludesByFlagOrSold() {
        assertTrue(asset().shouldCountInTotal)
        assertFalse(asset(excludeFromTotal = true).shouldCountInTotal)
        assertFalse(asset(isSold = true).shouldCountInTotal)
    }

    @Test
    fun shouldCountInDaily_excludesByFlagOrNonServiceStatus() {
        assertTrue(asset().shouldCountInDaily)
        assertFalse(asset(excludeFromDailyCost = true).shouldCountInDaily)
        assertFalse(asset(status = AssetStatus.SOLD.raw).shouldCountInDaily)
    }

    @Test
    fun isActuallySold_trueWhenFlagOrSoldStatus() {
        assertFalse(asset().isActuallySold)
        assertTrue(asset(isSold = true).isActuallySold)
        assertTrue(asset(status = AssetStatus.SOLD.raw).isActuallySold)
    }

    @Test
    fun imagePaths_combinesMainAndAdditional() {
        assertEquals(
            listOf("/img/main.jpg", "/img/e1.jpg", "/img/e2.jpg"),
            asset(
                imagePath = "/img/main.jpg",
                additionalImages = listOf("/img/e1.jpg", "/img/e2.jpg")
            ).imagePaths
        )
    }

    @Test
    fun imagePaths_nullMain_returnsOnlyAdditional() {
        assertEquals(listOf("/img/e1.jpg"), asset(imagePath = null, additionalImages = listOf("/img/e1.jpg")).imagePaths)
    }

    @Test
    fun billImagePaths_nullPath_returnsEmpty() {
        assertEquals(emptyList<String>(), Bill(id = "b1").imagePaths)
        assertEquals(listOf("/img/bg.jpg"), Bill(id = "b2", backgroundImagePath = "/img/bg.jpg").imagePaths)
    }
}
