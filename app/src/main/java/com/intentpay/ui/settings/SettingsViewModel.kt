package com.intentpay.ui.settings

import com.intentpay.data.repository.MerchantRuleRepository
import com.intentpay.data.repository.CategoryRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.intentpay.data.local.BudgetEntity
import com.intentpay.data.repository.TransactionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val repository: TransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val merchantRuleRepository: MerchantRuleRepository
) : ViewModel() {

    /** How many merchant rules the app has learned, shown next to the Merchant rules row. */
    val merchantRuleCount: StateFlow<Int> = merchantRuleRepository.rules
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    /** How many custom categories exist, shown next to the Categories row. */
    val customCategoryCount: StateFlow<Int> = categoryRepository.customCategories
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    
    private val _budget = MutableStateFlow<BudgetEntity?>(null)
    val budget: StateFlow<BudgetEntity?> = _budget

    init {
        viewModelScope.launch {
            repository.budgetDetails.collect { 
                _budget.value = it 
            }
        }
    }

    /**
     * Saves the editable settings in one read-modify-write. Reading the stored row (not the possibly
     * stale screen state) and copying it keeps every field this screen does not edit, such as the
     * reminder time.
     */
    fun saveSettings(monthly: Double, daily: Double, reflection: Double, spreadsheetId: String) {
        viewModelScope.launch {
            val current = repository.getBudgetSync()
                ?: BudgetEntity(id = 1, monthlyBudget = monthly, dailyLimit = daily, reflectionThreshold = reflection)
            repository.setBudgetConfig(
                current.copy(
                    monthlyBudget = monthly,
                    dailyLimit = daily,
                    reflectionThreshold = reflection,
                    googleDriveFolderId = spreadsheetId.trim().ifEmpty { null }
                )
            )
        }
    }

    fun setBudgetAlerts(enabled: Boolean) {
        viewModelScope.launch {
            val current = repository.getBudgetSync() ?: return@launch
            repository.setBudgetConfig(current.copy(budgetAlertsEnabled = enabled))
        }
    }

    fun updateReminderTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            val current = repository.getBudgetSync() ?: return@launch
            repository.setBudgetConfig(current.copy(endOfDayReminderHour = hour, endOfDayReminderMinute = minute))
        }
    }

    suspend fun generateExportData(format: String): String {
        val txs = repository.allTransactions.first()
        val catalog = categoryRepository.catalog.first()
        return if (format.lowercase() == "json") {
            com.intentpay.utils.ExportManager.generateJson(txs, catalog)
        } else {
            com.intentpay.utils.ExportManager.generateCsv(txs, catalog)
        }
    }
}

class SettingsViewModelFactory(
    private val repository: TransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val merchantRuleRepository: MerchantRuleRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SettingsViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return SettingsViewModel(repository, categoryRepository, merchantRuleRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
