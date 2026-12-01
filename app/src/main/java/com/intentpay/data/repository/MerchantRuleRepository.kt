package com.intentpay.data.repository

import com.intentpay.categorization.MerchantMemory
import com.intentpay.categorization.normalizeMerchantKey
import com.intentpay.data.local.MerchantRuleDao
import com.intentpay.data.local.TransactionDao
import com.intentpay.data.rules.MerchantRuleItem
import com.intentpay.data.rules.MerchantRuleLogic
import com.intentpay.domain.models.CategoryKeys
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

sealed interface RuleSaveResult {
    /** [updatedPayments] is how many past payments were re-filed along with the rule. */
    data class Saved(val updatedPayments: Int) : RuleSaveResult

    data class Invalid(val message: String) : RuleSaveResult
}

/** Review and edit what the app has learned about merchants. */
class MerchantRuleRepository(
    private val ruleDao: MerchantRuleDao,
    private val transactionDao: TransactionDao,
    private val memory: MerchantMemory
) {
    val rules: Flow<List<MerchantRuleItem>> =
        combine(ruleDao.getAllRules(), transactionDao.getMerchantProbes()) { rules, payments ->
            MerchantRuleLogic.items(rules, payments)
        }

    /**
     * Points a rule at another category and marks it as taught by the person. With [applyToPast],
     * every past expense from that merchant is filed under it too and leaves Pending review.
     */
    suspend fun changeCategory(pattern: String, categoryKey: String, applyToPast: Boolean): RuleSaveResult {
        if (categoryKey == CategoryKeys.UNCATEGORIZED) return RuleSaveResult.Invalid("Choose a category")
        ruleDao.setCategory(pattern, categoryKey, System.currentTimeMillis())
        memory.clearCache()
        return RuleSaveResult.Saved(if (applyToPast) refile(pattern, categoryKey) else 0)
    }

    /**
     * Teaches the app a merchant by hand. If a rule for that merchant already exists it is changed
     * instead of replaced, so its usage history is kept.
     */
    suspend fun add(rawName: String, categoryKey: String, applyToPast: Boolean): RuleSaveResult {
        val pattern = normalizeMerchantKey(rawName)
        if (pattern.isEmpty()) return RuleSaveResult.Invalid("Enter a merchant name")
        if (categoryKey == CategoryKeys.UNCATEGORIZED) return RuleSaveResult.Invalid("Choose a category")

        if (ruleDao.findRule(pattern) != null) {
            ruleDao.setCategory(pattern, categoryKey, System.currentTimeMillis())
        } else {
            memory.learn(rawName, categoryKey, createdByUser = true)
        }
        memory.clearCache()
        return RuleSaveResult.Saved(if (applyToPast) refile(pattern, categoryKey) else 0)
    }

    /** Forgets a rule. Past payments keep their category. */
    suspend fun delete(pattern: String) {
        ruleDao.deleteByPattern(pattern)
        memory.clearCache()
    }

    private suspend fun refile(pattern: String, categoryKey: String): Int {
        val ids = MerchantRuleLogic.expenseIdsFor(pattern, transactionDao.getMerchantProbesSync())
        // SQLite limits the number of bound parameters, so update in batches.
        ids.chunked(500).forEach { transactionDao.recategorize(it, categoryKey) }
        return ids.size
    }
}
