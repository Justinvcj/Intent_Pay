package com.intentpay.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.intentpay.data.local.BudgetEntity
import com.intentpay.data.repository.TransactionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SettingsViewModel(private val repository: TransactionRepository) : ViewModel() {
    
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

    fun updateReminderTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            val current = repository.getBudgetSync() ?: return@launch
            repository.setBudgetConfig(current.copy(endOfDayReminderHour = hour, endOfDayReminderMinute = minute))
        }
    }

    suspend fun generateExportData(format: String): String {
        val txs = repository.allTransactions.first()
        return if (format.lowercase() == "json") {
            com.intentpay.utils.ExportManager.generateJson(txs)
        } else {
            com.intentpay.utils.ExportManager.generateCsv(txs)
        }
    }
}

class SettingsViewModelFactory(
    private val repository: TransactionRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SettingsViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return SettingsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
