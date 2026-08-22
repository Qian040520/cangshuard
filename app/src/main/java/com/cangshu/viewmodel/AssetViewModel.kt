package com.cangshu.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cangshu.data.config.AssetConfigStore
import com.cangshu.data.repository.AssetRepository
import com.cangshu.domain.Asset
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
 * 藏书 Tab 资产 ViewModel（支持自定义状态（上限 4）/ 自定义分类（无上限））
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AssetViewModel(
    private val repo: AssetRepository,
    private val config: AssetConfigStore
) : ViewModel() {

    /** 资产 / 心愿切换（true=藏书，false=心愿） */
    val isAsset = MutableStateFlow(true)

    /** 分类筛选（null=全部；"未分类"=空分类） */
    val categoryFilter = MutableStateFlow<String?>(null)

    /** 状态筛选（null=全部；值为自定义状态 id，如 s0/s1） */
    val statusFilter = MutableStateFlow<String?>(null)

    /** 标签筛选（null=全部） */
    val tagFilter = MutableStateFlow<String?>(null)

    /** 排序规则 / 方向 / 搜索 / 批量 */
    val sortRule = MutableStateFlow(SortRule.ADDED_TIME)
    val sortDirection = MutableStateFlow(SortDirection.DESCENDING)
    val searchQuery = MutableStateFlow("")
    val isSelectionMode = MutableStateFlow(false)
    val selectedIds = MutableStateFlow<Set<String>>(emptySet())

    /** 自定义状态 / 分类配置（响应式，设置页修改后实时生效） */
    val statuses = MutableStateFlow(config.statuses)
    val categories = MutableStateFlow(config.categories)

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
            if (category != null) {
                result = if (category == "未分类") {
                    result.filter { it.category.isNullOrBlank() }
                } else {
                    result.filter { it.category == category }
                }
            }
            if (status != null) result = result.filter { statusMatches(it.status, status) }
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

    /** 总览统计（状态分布按自定义状态动态统计） */
    val overview: StateFlow<OverviewStats> =
        combine(source, categoryFilter, statusFilter, statuses) { list, category, status, sts ->
            var result = list
            if (category != null) {
                result = if (category == "未分类") {
                    result.filter { it.category.isNullOrBlank() }
                } else {
                    result.filter { it.category == category }
                }
            }
            if (status != null) result = result.filter { statusMatches(it.status, status) }
            val totalValue = result.filter { it.shouldCountInTotal }.sumOf { it.price }
            val totalDaily = result.filter { it.shouldCountInDaily }.sumOf { it.dailyCost }
            val counts = sts.mapNotNull { s ->
                val c = result.count { statusMatches(it.status, s.id) }
                if (c > 0) s.name to c else null
            }
            OverviewStats(
                count = result.size,
                totalAssetValue = totalValue,
                totalDailyCost = totalDaily,
                statusCounts = counts
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OverviewStats())

    // ---- 自定义状态 / 分类配置操作 ----

    /** 新增状态；达到上限（4）返回 false 由 UI 提示 */
    fun addStatus(name: String): Boolean {
        val ok = config.addStatus(name)
        if (ok) statuses.value = config.statuses
        return ok
    }

    /** 编辑状态名（id 不变，不影响已存数据） */
    fun renameStatus(id: String, name: String) {
        config.renameStatus(id, name)
        statuses.value = config.statuses
    }

    /** 新增分类（无上限） */
    fun addCategory(name: String) {
        config.addCategory(name)
        categories.value = config.categories
    }

    /** 删除分类（已有条目的 category 文字保留原值，仅移出可选列表） */
    fun deleteCategory(name: String) {
        config.categories = config.categories.filter { it != name }
        categories.value = config.categories
        if (categoryFilter.value == name) categoryFilter.value = null
    }

    /** 状态 id → 名称（兼容旧枚举 raw：inService/retired/sold） */
    fun statusName(id: String?): String {
        if (id.isNullOrBlank()) return "未设置"
        statuses.value.firstOrNull { it.id == id }?.let { return it.name }
        AssetConfigStore.legacyStatusId(id)?.let { legacy ->
            statuses.value.firstOrNull { it.id == legacy }?.let { return it.name }
        }
        return "未命名"
    }

    /** 条目状态是否匹配筛选 id（兼容旧 raw 值） */
    fun statusMatches(assetStatus: String?, filterId: String): Boolean =
        assetStatus == filterId || AssetConfigStore.legacyStatusId(assetStatus) == filterId

    /** 当前可用分类（动态） */
    fun availableCategories(): List<String> = categories.value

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
    /** 状态分布（名称 → 数量，自定义状态动态统计，过滤数量为 0） */
    val statusCounts: List<Pair<String, Int>> = emptyList()
)
