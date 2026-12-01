package com.intentpay.ui.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.intentpay.data.local.CustomCategoryEntity
import com.intentpay.data.repository.CategoryRepository
import com.intentpay.data.repository.CategorySaveResult
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CategoriesViewModel(private val repository: CategoryRepository) : ViewModel() {

    val custom: StateFlow<List<CustomCategoryEntity>> = repository.customCategories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Creates ([id] null) or updates a category. Returns a message to show, or null when saved. */
    suspend fun save(id: Long?, name: String, colorHex: Long): String? {
        val result = if (id == null) repository.add(name, colorHex) else repository.update(id, name, colorHex)
        return (result as? CategorySaveResult.Invalid)?.message
    }

    suspend fun paymentCount(id: Long): Int = repository.paymentCount(id)

    fun delete(id: Long) {
        viewModelScope.launch { repository.delete(id) }
    }
}

class CategoriesViewModelFactory(
    private val repository: CategoryRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(CategoriesViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return CategoriesViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
