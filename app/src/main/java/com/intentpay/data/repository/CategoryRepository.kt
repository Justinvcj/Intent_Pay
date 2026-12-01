package com.intentpay.data.repository

import com.intentpay.data.local.CustomCategoryDao
import com.intentpay.data.local.CustomCategoryEntity
import com.intentpay.data.local.MerchantRuleDao
import com.intentpay.data.local.TransactionDao
import com.intentpay.domain.models.CategoryCatalog
import com.intentpay.domain.models.CategoryKeys
import com.intentpay.domain.models.CategoryNameRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Result of saving a custom category: either saved, or a message to show next to the name field. */
sealed interface CategorySaveResult {
    data class Saved(val id: Long) : CategorySaveResult
    data class Invalid(val message: String) : CategorySaveResult
}

class CategoryRepository(
    private val dao: CustomCategoryDao,
    private val transactionDao: TransactionDao,
    private val ruleDao: MerchantRuleDao,
    /** Called after rules change so the in-memory merchant cache does not serve stale answers. */
    private val onRulesChanged: () -> Unit = {}
) {
    val customCategories: Flow<List<CustomCategoryEntity>> = dao.getAll()

    val catalog: Flow<CategoryCatalog> = dao.getAll().map { list -> CategoryCatalog(list.map { it.toItem() }) }

    suspend fun add(rawName: String, colorHex: Long): CategorySaveResult {
        val existing = dao.getAllSync()
        CategoryNameRules.validate(rawName, existing.map { it.name })?.let { return CategorySaveResult.Invalid(it) }
        val id = dao.insert(CustomCategoryEntity(name = CategoryNameRules.clean(rawName), colorHex = colorHex))
        return CategorySaveResult.Saved(id)
    }

    suspend fun update(id: Long, rawName: String, colorHex: Long): CategorySaveResult {
        val others = dao.getAllSync().filter { it.id != id }
        CategoryNameRules.validate(rawName, others.map { it.name })?.let { return CategorySaveResult.Invalid(it) }
        dao.update(CustomCategoryEntity(id = id, name = CategoryNameRules.clean(rawName), colorHex = colorHex))
        return CategorySaveResult.Saved(id)
    }

    /**
     * Deletes a custom category. Its payments go back to Uncategorized (expenses are flagged for
     * review again) and the merchants taught to it are forgotten, so nothing points at a category
     * that no longer exists.
     */
    suspend fun delete(id: Long) {
        val key = CategoryKeys.custom(id)
        transactionDao.reassignCategory(from = key, to = CategoryKeys.UNCATEGORIZED)
        ruleDao.deleteByCategory(key)
        dao.deleteById(id)
        onRulesChanged()
    }

    /** How many payments use this category (shown before deleting). */
    suspend fun paymentCount(id: Long): Int = transactionDao.countInCategory(CategoryKeys.custom(id))
}
