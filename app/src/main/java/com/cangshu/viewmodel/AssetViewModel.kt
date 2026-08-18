package com.cangshu.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cangshu.data.repository.AssetRepository
import com.cangshu.domain.Asset
import com.cangshu.domain.AssetStatus
import com.cangshu.domain.SortDirection
import com.cangshu.domain.SortRule
import com.cangshu.domain.dailyCost
import com.cangshu.domain.isActuallySold
import com.cangshu.domain.serviceDays
import com.cangshu.domain.shouldCountInDaily
import com.cangshu.domain.shouldCountInTotal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi

/**
 * 藏书 Tab 资产 ViewModel（对齐 iOS AssetViewModel 全部公开 API）
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AssetViewModel(private val repo: AssetRepository) : ViewModel() {

    /** 资产 / 心愿切换（true=藏书，false=心愿） */
    val isAsset = MutableStateFlow(true)

    /** 分类筛选（null=全部） */
    val categoryFilter = MutableStateFlow<String?>(null)

    /** 状态筛选（null=全部） */
    val statusFilter = MutableStateFlow<String?>(null)

    /** 标签筛选（null=全部） */
    val tagFilter = MutableStateFlow<String?>(null)

    /** 排序规则 */
    val sortRule = MutableStateFlow(SortRule.ADDED_TIME)

    /** 排序方向 */
    val sortDirection = MutableStateFlow(SortDirection.DESCENDING)

    /** 搜索关键字 */
    val searchQuery = MutableStateFlow("")

    /** 批量多选状态 */
    val isSelectionMode = MutableStateFlow(false)
    val selectedIds = MutableStateFlow<Set<String>>(emptySet())

    /** 原始数据流（随 isAsset 切换） */
    private val source = isAsset.flatMapLatest { isAsset ->
        repo.observeAssets(isAsset)
    }

    /** 全部资产（不受 Tab/筛选影响，供趋势页使用） */
    val allAssets: StateFlow<List<Asset>> =
        repo.observeAssets(true).stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

    /** 全部资产（已按搜索 + 标签 + 分类 + 状态筛选 + 排序处理） */
    val assets: StateFlow<List<Asset>> =
        combine(
            source,
            categoryFilter,
            statusFilter,
            sortRule,
            sortDirection
        ) { list, category, status, rule, direction ->
            var result = list
            // 「未分类」需要匹配 category 为 null/空 的资产
            if (category != null) {
                result = if (category == "未分类") {
                    result.filter { it.category.isNullOrBlank() }
                } else {
                    result.filter { it.category == category }
                }
            }
            if (status != null) result = result.filter { it.status == status }
            sortAssets(result, rule, direction)
        }.combine(tagFilter) { list, tag ->
            if (tag == null) list else list.filter { it.tags.contains(tag) }
        }.combine(searchQuery) { list, query ->
            if (query.isBlank()) list
            else list.filter {
                it.name.contains(query, ignoreCase = true) ||
                    it.tags.any { t -> t.contains(query, ignoreCase = true) }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 总览统计（对齐 iOS：totalAssetValue / totalDailyCost / count） */
    val overview: StateFlow<OverviewStats> =
        combine(source, categoryFilter, statusFilter) { list, category, status ->
            var result = list
            if (category != null) {
                result = if (category == "未分类") {
                    result.filter { it.category.isNullOrBlank() }
                } else {
                    result.filter { it.category == category }
                }
            }
            if (status != null) result = result.filter { it.status == status }
            val totalValue = result.filter { it.shouldCountInTotal }.sumOf { it.price }
            val totalDaily = result.filter { it.shouldCountInDaily }.sumOf { it.dailyCost }
            OverviewStats(
                count = result.size,
                totalAssetValue = totalValue,
                totalDailyCost = totalDaily,
                inService = result.count { it.status == AssetStatus.IN_SERVICE.raw },
                retired = result.count { it.status == AssetStatus.RETIRED.raw },
                sold = result.count { it.isActuallySold }
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OverviewStats())

    fun availableCategories(): List<String> = listOf("数码", "未分类", "自定义")

    fun setCategory(category: String?) { categoryFilter.value = category }
    fun setStatus(status: String?) { statusFilter.value = status }
    fun setTagFilter(tag: String?) { tagFilter.value = tag }
    fun setSortRule(rule: SortRule) { sortRule.value = rule }
    fun setSortDirection(direction: SortDirection) { sortDirection.value = direction }
    fun setSearchQuery(q: String) { searchQuery.value = q }

    /** 当前可见资产的所有标签（去重，供标签筛选弹窗） */
    fun allTags(): List<String> =
        assets.value.flatMap { it.tags }.distinct().sorted()

    fun enterSelectionMode() {
        isSelectionMode.value = true
        selectedIds.value = emptySet()
    }

    fun exitSelectionMode() {
        isSelectionMode.value = false
        selectedIds.value = emptySet()
    }

    fun toggleSelected(id: String) {
        val current = selectedIds.value.toMutableSet()
        if (!current.add(id)) current.remove(id)
        selectedIds.value = current
    }

    fun selectAll() {
        selectedIds.value = assets.value.map { it.id }.toSet()
    }

    fun deselectAll() {
        selectedIds.value = emptySet()
    }

    fun upsert(asset: Asset) = viewModelScope.launch {
        repo.upsert(asset)
    }

    /** 按 id 加载单个资产（编辑模式用），挂起函数供 LaunchedEffect 调用 */
    suspend fun getById(id: String): Asset? = repo.getById(id)

    fun delete(asset: Asset) = viewModelScope.launch {
        repo.delete(asset)
    }

    fun deleteSelected() = viewModelScope.launch {
        repo.deleteMany(selectedIds.value.toList())
        exitSelectionMode()
    }

    /** 批量转为心愿（藏书→心愿） */
    fun moveSelectedToWishlist() = viewModelScope.launch {
        repo.updateIsAsset(selectedIds.value.toList(), false)
        exitSelectionMode()
    }

    /** 批量修改分类 */
    fun setCategoryForSelected(category: String?) = viewModelScope.launch {
        repo.updateCategory(selectedIds.value.toList(), category)
        exitSelectionMode()
    }

    /** 批量添加标签 */
    fun addTagForSelected(tag: String) = viewModelScope.launch {
        repo.addTags(selectedIds.value.toList(), tag)
        exitSelectionMode()
    }

    private fun sortAssets(list: List<Asset>, rule: SortRule, direction: SortDirection): List<Asset> {
        val comparator: Comparator<Asset> = when (rule) {
            SortRule.DRAG_SORT -> compareBy { it.createdAt }
            SortRule.ADDED_TIME -> compareBy { it.createdAt }
            SortRule.PURCHASE_TIME -> compareBy { it.purchaseDate ?: 0L }
            SortRule.SERVICE_DAYS -> compareBy { it.serviceDays }
            SortRule.ITEM_VALUE -> compareBy { it.price }
            SortRule.DAILY_COST -> compareBy { it.dailyCost }
            SortRule.ITEM_STATUS -> compareBy { it.status }
        }
        val sorted = list.sortedWith(comparator)
        return if (direction == SortDirection.DESCENDING) sorted.reversed() else sorted
    }
}

data class OverviewStats(
    val count: Int = 0,
    val totalAssetValue: Double = 0.0,
    val totalDailyCost: Double = 0.0,
    val inService: Int = 0,
    val retired: Int = 0,
    val sold: Int = 0
)
