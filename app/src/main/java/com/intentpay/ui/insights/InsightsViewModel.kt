package com.intentpay.ui.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.intentpay.data.insights.Insights
import com.intentpay.data.insights.InsightsCalculator
import com.intentpay.data.repository.TransactionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

class InsightsViewModel(repository: TransactionRepository) : ViewModel() {

    /** Null until the first calculation finishes. Recomputed whenever payments or the budget change. */
    val insights: StateFlow<Insights?> = combine(repository.allTransactions, repository.budgetDetails) { transactions, budget ->
        InsightsCalculator.compute(
            transactions = transactions,
            monthlyBudget = budget?.monthlyBudget ?: 0.0,
            nowMillis = System.currentTimeMillis()
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
}

class InsightsViewModelFactory(
    private val repository: TransactionRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(InsightsViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return InsightsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
