package com.intentpay.data.rules

import com.intentpay.categorization.normalizeMerchantKey
import com.intentpay.data.local.MerchantProbe
import com.intentpay.data.local.MerchantRuleEntity

/** One learned rule, with a readable merchant name and how many past payments it covers. */
data class MerchantRuleItem(
    /** The normalised key the rule is stored under; also what payments are matched on. */
    val pattern: String,
    val displayName: String,
    val categoryKey: String,
    val timesUsed: Int,
    val lastUsedMillis: Long,
    /** True when the person taught or edited the rule; false when the app guessed it from built-in hints. */
    val taughtByUser: Boolean,
    /** Past expenses from this merchant (income is not counted). */
    val paymentCount: Int
)

enum class RuleFilter { ALL, TAUGHT, GUESSED }

/** Pure helpers behind the merchant rules editor, so the behaviour can be unit tested without a database. */
object MerchantRuleLogic {

    /** The merchant key a payment belongs to, or null when it has no usable merchant. */
    fun keyOf(payment: MerchantProbe): String? =
        payment.normalizedMerchant?.takeIf { it.isNotBlank() }
            ?: payment.merchant?.let(::normalizeMerchantKey)?.takeIf { it.isNotEmpty() }

    /**
     * Rules are stored only under their normalised key ("zomatoltd"), so the readable name comes from
     * the most recent payment with that key; with none, the key itself is tidied up.
     */
    fun items(rules: List<MerchantRuleEntity>, payments: List<MerchantProbe>): List<MerchantRuleItem> {
        val byKey = payments
            .mapNotNull { p -> keyOf(p)?.let { it to p } }
            .groupBy({ it.first }, { it.second })

        return rules
            .map { rule ->
                val matching = byKey[rule.merchantPattern].orEmpty()
                val name = matching.maxByOrNull { it.dateMillis }?.merchant?.takeIf { it.isNotBlank() }
                    ?: tidy(rule.merchantPattern)
                MerchantRuleItem(
                    pattern = rule.merchantPattern,
                    displayName = name,
                    categoryKey = rule.categoryName,
                    timesUsed = rule.timesUsed,
                    lastUsedMillis = rule.lastUsedMillis,
                    taughtByUser = rule.createdByUser,
                    paymentCount = matching.count { !it.isIncome }
                )
            }
            .sortedWith(compareByDescending<MerchantRuleItem> { it.timesUsed }.thenBy { it.displayName.lowercase() })
    }

    /** "zomatoltd" -> "Zomatoltd". Only used when no payment carries the original spelling. */
    fun tidy(pattern: String): String = pattern.replaceFirstChar { it.uppercase() }

    /** Ids of the expenses a rule applies to; income is never re-filed. */
    fun expenseIdsFor(pattern: String, payments: List<MerchantProbe>): List<Long> =
        payments.filter { !it.isIncome && keyOf(it) == pattern }.map { it.id }

    /** Search by name (or by the stored key, so "zomato ltd" finds "zomatoltd") within the chosen group. */
    fun filter(items: List<MerchantRuleItem>, query: String, filter: RuleFilter): List<MerchantRuleItem> {
        val trimmed = query.trim()
        val key = normalizeMerchantKey(trimmed)
        return items.filter { item ->
            val inGroup = when (filter) {
                RuleFilter.ALL -> true
                RuleFilter.TAUGHT -> item.taughtByUser
                RuleFilter.GUESSED -> !item.taughtByUser
            }
            val matches = trimmed.isEmpty() ||
                item.displayName.contains(trimmed, ignoreCase = true) ||
                (key.isNotEmpty() && item.pattern.contains(key))
            inGroup && matches
        }
    }
}
