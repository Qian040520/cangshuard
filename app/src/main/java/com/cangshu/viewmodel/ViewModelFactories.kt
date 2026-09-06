package com.cangshu.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.cangshu.ai.AssistantBrain
import com.cangshu.data.config.AiConfigStore
import com.cangshu.data.config.AssetConfigStore
import com.cangshu.data.config.DailyBudgetConfigStore
import com.cangshu.data.repository.AssetRepository
import com.cangshu.data.repository.BillRepository

/**
 * 简单 ViewModel Factory（手动 DI，不引入 Hilt）
 */
class AssetViewModelFactory(
    private val repo: AssetRepository,
    private val config: AssetConfigStore
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AssetViewModel::class.java)) {
            return AssetViewModel(repo, config) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

class ExpenseViewModelFactory(
    private val repo: BillRepository,
    private val budgetStore: DailyBudgetConfigStore
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ExpenseViewModel::class.java)) {
            return ExpenseViewModel(repo, budgetStore) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

class AiAssistantViewModelFactory(
    private val assetRepo: AssetRepository,
    private val billRepo: BillRepository,
    private val config: AiConfigStore,
    private val brain: AssistantBrain
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AiAssistantViewModel::class.java)) {
            return AiAssistantViewModel(assetRepo, billRepo, config, brain) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
