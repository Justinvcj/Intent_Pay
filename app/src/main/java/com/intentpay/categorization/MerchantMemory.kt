package com.intentpay.categorization

import com.intentpay.data.local.MerchantRuleDao
import com.intentpay.data.local.MerchantRuleEntity
import com.intentpay.domain.models.CategoryKeys

/**
 * Learned map from merchant to category. Categories are handled as stored keys (a built-in name such
 * as FOOD, or CUSTOM_<id> for a category the person created) so custom categories work everywhere
 * the built-ins do.
 */
class MerchantMemory(
    private val merchantRuleDao: MerchantRuleDao
) {
    // In-memory cache for fast lookups
    private val cache = mutableMapOf<String, String>()

    /** Returns the category key for a merchant, or the Uncategorized key when nothing matches. */
    suspend fun resolve(rawMerchant: String?): String {
        if (rawMerchant.isNullOrBlank()) return CategoryKeys.UNCATEGORIZED

        val normalized = normalize(rawMerchant)

        // 1. Check cache
        cache[normalized]?.let { return it }

        // 2. Check database
        val rule = merchantRuleDao.findRule(normalized)
        if (rule != null) {
            val key = if (CategoryKeys.isKnownShape(rule.categoryName)) rule.categoryName else CategoryKeys.UNCATEGORIZED
            cache[normalized] = key
            merchantRuleDao.incrementUsage(normalized, System.currentTimeMillis())
            return key
        }

        // 3. Check keyword rules (built-in heuristics)
        val keywordMatch = KeywordRules.match(rawMerchant)
        if (keywordMatch != null) {
            // Auto-save this as a rule
            learn(rawMerchant, keywordMatch.name, createdByUser = false)
            return keywordMatch.name
        }

        return CategoryKeys.UNCATEGORIZED
    }

    suspend fun learn(rawMerchant: String?, categoryKey: String, createdByUser: Boolean) {
        if (rawMerchant.isNullOrBlank()) return
        if (categoryKey == CategoryKeys.UNCATEGORIZED) return // nothing worth remembering

        val normalized = normalize(rawMerchant)
        if (normalized.isEmpty()) return

        val rule = MerchantRuleEntity(
            merchantPattern = normalized,
            categoryName = categoryKey,
            timesUsed = 1,
            lastUsedMillis = System.currentTimeMillis(),
            createdByUser = createdByUser
        )
        merchantRuleDao.insertOrUpdate(rule)
        cache[normalized] = categoryKey
    }

    /** Drops cached answers, e.g. after rules were deleted because a custom category was removed. */
    fun clearCache() = cache.clear()

    private fun normalize(merchant: String): String = normalizeMerchantKey(merchant)
}

private val NON_ALNUM = Regex("[^a-z0-9]")

/** Canonical merchant key used for both lookups and storage (also used by the DB migration). */
fun normalizeMerchantKey(merchant: String): String =
    merchant.trim().lowercase().replace(NON_ALNUM, "")
