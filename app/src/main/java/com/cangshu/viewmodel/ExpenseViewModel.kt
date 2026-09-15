package com.cangshu.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import android.content.Context
import android.net.Uri
import com.cangshu.data.config.DailyBudgetConfigStore
import com.cangshu.data.local.toDomain
import com.cangshu.data.repository.BillRepository
import com.cangshu.domain.Bill
import com.cangshu.domain.BillFilterMode
import com.cangshu.domain.BillSortRule
import com.cangshu.util.ImageStorage
import com.cangshu.util.OcrHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * 记账 ViewModel（对齐 iOS ExpenseViewModel）
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExpenseViewModel(
    private val repo: BillRepository,
    private val budgetStore: DailyBudgetConfigStore
) : ViewModel() {

    /** 每日耗尽预算（0 = 未设置，不显示进度条） */
    val dailyBudget: StateFlow<Double> = budgetStore.dailyBudget

    fun setDailyBudget(value: Double) = budgetStore.setDailyBudget(value)

    /** 今日支出（每日耗尽进度条专用，不受筛选模式影响，SQL 聚合直出） */
    val todayExpense: StateFlow<Double> = run {
        val today = Calendar.getInstance()
        repo.observeDaySums(
            today.get(Calendar.YEAR),
            today.get(Calendar.MONTH) + 1,
            today.get(Calendar.DAY_OF_MONTH)
        ).map { it.expense }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)
    }

    /** 筛选模式：年 / 月 / 日 */
    val filterMode = MutableStateFlow(BillFilterMode.MONTH)

    /** 排序规则 */
    val sortRule = MutableStateFlow(BillSortRule.DATE_DESC)

    /** 当前定位年月日（默认今天） */
    val currentDate = MutableStateFlow(Calendar.getInstance())

    /** 自定义时间段（null = 按年/月/日模式）；设置后优先 */
    val customRange = MutableStateFlow<Pair<Long, Long>?>(null)

    /** 自定义时间段标题（如「08.01 - 08.17」） */
    val customRangeTitle = MutableStateFlow<String?>(null)

    /** 当前筛选条件对应的聚合流（统计面板：SQL SUM 直出，不拉全表） */
    private val sumsSource = combine(filterMode, currentDate, customRange) { mode, cal, range ->
        if (range != null) {
            repo.observeRangeSums(range.first, range.second)
        } else {
            when (mode) {
                BillFilterMode.YEAR -> repo.observeYearSums(cal.get(Calendar.YEAR))
                BillFilterMode.MONTH -> repo.observeMonthSums(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
                BillFilterMode.DAY -> repo.observeDaySums(
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH) + 1,
                    cal.get(Calendar.DAY_OF_MONTH)
                )
            }
        }
    }.flatMapLatest { it }

    /**
     * 账单列表：Paging 3 分页加载（排序下推 SQL），
     * 筛选/排序变化时 flatMapLatest 重建 Pager，cachedIn 保证配置更改后状态不丢。
     */
    val pagedBills = combine(filterMode, currentDate, customRange, sortRule) { mode, cal, range, rule ->
        PagingQuery(
            year = cal.get(Calendar.YEAR),
            month = if (mode == BillFilterMode.YEAR) 0 else cal.get(Calendar.MONTH) + 1,
            day = if (mode == BillFilterMode.DAY) cal.get(Calendar.DAY_OF_MONTH) else 0,
            range = range,
            sortRule = rule
        )
    }.flatMapLatest { q ->
        Pager(PagingConfig(pageSize = 30, initialLoadSize = 60, enablePlaceholders = false)) {
            repo.billPagingSource(q.year, q.month, q.day, q.range, q.sortRule)
        }.flow.map { data -> data.map { it.toDomain() } }
    }.cachedIn(viewModelScope)

    /** 全量账单（趋势模块使用，不受筛选影响，与藏书表隔离） */
    val allBills: StateFlow<List<Bill>> =
        repo.observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** OCR 快捷记账草稿（识别字段预填充，消费后置空） */
    val ocrDraft = MutableStateFlow<OcrDraft?>(null)

    /** 快照识别完成信号（携带保存好的图片路径，UI 订阅后跳转表单） */
    private val _snapshotProcessed = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val snapshotProcessed: SharedFlow<String> = _snapshotProcessed

    /**
     * 处理付款截图：落盘 → OCR 识别 → 预填草稿。
     * 跑在 viewModelScope，识别中退出页面/旋转屏幕也不会丢结果（旧实现用 rememberCoroutineScope，随组合取消）。
     * ML Kit 在部分 ROM 上会抛 Error 级异常（原生库加载失败），用 Throwable 兜底：
     * 失败时降级为提示 + 空草稿，而不是闪退。
     */
    fun processSnapshot(context: Context, uri: Uri) {
        viewModelScope.launch {
            val path = withContext(Dispatchers.IO) {
                try {
                    ImageStorage.saveImage(context, uri, "snap")
                } catch (e: Throwable) {
                    null
                }
            }
            val ocr = withContext(Dispatchers.IO) {
                try {
                    val bitmap = OcrHelper.decode(context, uri)
                    val result = bitmap?.let { OcrHelper.recognize(it) }
                    bitmap?.recycle()
                    result
                } catch (e: Throwable) {
                    null
                }
            }
            ocrDraft.value = OcrDraft(
                amount = ocr?.amount,
                merchant = ocr?.merchant,
                location = ocr?.location,
                paymentMethod = ocr?.paymentMethod,
                dateMs = ocr?.dateMs,
                snapshotPath = path
            )
            if (path != null) {
                _snapshotProcessed.tryEmit(path)
            } else {
                writeError.value = "截图处理失败，请重试或手动记账"
            }
        }
    }

    /** 收支统计（SQL 聚合，订阅时才查询） */
    val stats: StateFlow<ExpenseStats> =
        sumsSource.map { sums ->
            ExpenseStats(
                totalExpense = sums.expense,
                totalIncome = sums.income,
                net = sums.expense - sums.income
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ExpenseStats())

    /** 顶部标题文案（StateFlow，切月/切日/自定义区间实时刷新） */
    val headerText: StateFlow<String> =
        combine(filterMode, currentDate, customRange, customRangeTitle) { mode, cal, range, rangeTitle ->
            if (range != null) {
                rangeTitle ?: "自定义区间"
            } else {
                when (mode) {
                    BillFilterMode.YEAR -> "${cal.get(Calendar.YEAR)}年"
                    BillFilterMode.MONTH ->
                        "${cal.get(Calendar.YEAR)}年${String.format(Locale.CHINA, "%02d", cal.get(Calendar.MONTH) + 1)}月"
                    BillFilterMode.DAY ->
                        "${cal.get(Calendar.YEAR)}年${String.format(Locale.CHINA, "%02d", cal.get(Calendar.MONTH) + 1)}月" +
                            "${String.format(Locale.CHINA, "%02d", cal.get(Calendar.DAY_OF_MONTH))}日"
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    fun setFilterMode(mode: BillFilterMode) {
        filterMode.value = mode
        // 切换年/月/日时清除自定义区间
        customRange.value = null
        customRangeTitle.value = null
    }

    fun setSortRule(rule: BillSortRule) { sortRule.value = rule }

    /** 设置自定义时间段；null 恢复年/月/日模式 */
    fun setCustomRange(range: Pair<Long, Long>?, title: String?) {
        customRange.value = range
        customRangeTitle.value = title
    }

    /** 上一段时间 */
    fun goPrevious() = shiftDate(-1)

    /** 下一段时间 */
    fun goNext() = shiftDate(1)

    private fun shiftDate(amount: Int) {
        val cal = currentDate.value.clone() as Calendar
        when (filterMode.value) {
            BillFilterMode.YEAR -> cal.add(Calendar.YEAR, amount)
            BillFilterMode.MONTH -> cal.add(Calendar.MONTH, amount)
            BillFilterMode.DAY -> cal.add(Calendar.DAY_OF_MONTH, amount)
        }
        currentDate.value = cal
    }

    /** 写操作错误提示（一次性，UI 消费后清空） */
    val writeError = MutableStateFlow<String?>(null)

    fun consumeWriteError() {
        writeError.value = null
    }

    private fun launchWrite(block: suspend () -> Unit) = viewModelScope.launch {
        try {
            block()
        } catch (e: Exception) {
            android.util.Log.e("ExpenseViewModel", "写操作失败", e)
            writeError.value = "操作失败，请重试"
        }
    }

    fun upsert(bill: Bill) = launchWrite { repo.upsert(bill) }

    /** 按 id 加载单个账单（编辑模式用） */
    suspend fun getById(id: String): Bill? = repo.getById(id)

    fun delete(bill: Bill) = launchWrite { repo.delete(bill) }
}

/** 账单分页查询条件（月=0 表示整年，日=0 表示整月，range 优先） */
private data class PagingQuery(
    val year: Int,
    val month: Int,
    val day: Int,
    val range: Pair<Long, Long>?,
    val sortRule: BillSortRule
)

data class ExpenseStats(
    val totalExpense: Double = 0.0,
    val totalIncome: Double = 0.0,
    val net: Double = 0.0
)

/**
 * OCR 快捷记账识别结果草稿（用于预填充新增账单表单）
 */
data class OcrDraft(
    val amount: Double? = null,
    val merchant: String? = null,
    val location: String? = null,
    val paymentMethod: String? = null,
    val dateMs: Long? = null,
    val snapshotPath: String? = null
)

/** 账单时间展示格式 */
fun formatBillTime(ms: Long): String =
    SimpleDateFormat("MM/dd HH:mm", Locale.CHINA).format(ms)

fun formatBillDate(ms: Long): String =
    SimpleDateFormat("yyyy年MM月dd日 HH:mm", Locale.CHINA).format(ms)
