package com.intentpay.ui.rules

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.intentpay.data.repository.MerchantRuleRepository
import com.intentpay.data.repository.RuleSaveResult
import com.intentpay.data.rules.MerchantRuleItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MerchantRulesViewModel(private val repository: MerchantRuleRepository) : ViewModel() {

    /** Null until the first load finishes, so the screen can tell "loading" from "no rules". */
    val rules: StateFlow<List<MerchantRuleItem>?> = repository.rules
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    suspend fun change(pattern: String, categoryKey: String, applyToPast: Boolean): RuleSaveResult =
        repository.changeCategory(pattern, categoryKey, applyToPast)

    suspend fun add(name: String, categoryKey: String, applyToPast: Boolean): RuleSaveResult =
        repository.add(name, categoryKey, applyToPast)

    fun delete(pattern: String) {
        viewModelScope.launch { repository.delete(pattern) }
    }
}

class MerchantRulesViewModelFactory(
    private val repository: MerchantRuleRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MerchantRulesViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MerchantRulesViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
