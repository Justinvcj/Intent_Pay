package com.intentpay.data.insights

import com.intentpay.categorization.normalizeMerchantKey
import com.intentpay.data.local.TransactionEntity
import com.intentpay.domain.models.CategoryKeys
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

/** A merchant's share of this month's spending. [name] is the raw stored name; the UI tidies it for display. */
data class MerchantInsight(val name: String, val amount: Double, val count: Int)

/** How a category compares with the same point last month. */
data class CategoryChange(val categoryKey: String, val thisMonth: Double, val lastMonth: Double) {
    val delta: Double get() = thisMonth - lastMonth
}

data class BiggestPayment(val merchant: String, val amount: Double, val dateMillis: Long)

/**
 * Everything the Insights screen shows, computed locally from the payment list.
 * Amounts are expenses only unless noted; "this month" is the calendar month containing "now".
 */
data class Insights(
    /** First day of the month the figures belong to. */
    val monthStart: LocalDate,
    val daysInMonth: Int,
    val dayOfMonth: Int,
    val monthlyBudget: Double,

    val monthSpent: Double,
    val income: Double,
    /** Expected month total at the current pace; null until the third day of the month. */
    val projected: Double?,
    /** What can be spent per day, from today on, to stay inside the budget; null if over or no budget. */
    val safeDailySpend: Double?,

    /** Spending in the same span of days last month, and the change from it (null if that was zero). */
    val sameDaysLastMonth: Double,
    val monthChangePercent: Double?,

    val last7Days: Double,
    val previous7Days: Double,
    val weekChangePercent: Double?,

    /** Spending per weekday over the last 8 weeks, index 0 = Monday. */
    val weekdayTotals: List<Double>,
    val busiestWeekday: DayOfWeek?,

    val topMerchants: List<MerchantInsight>,
    val categoryChanges: List<CategoryChange>,
    val biggest: BiggestPayment?,

    val expenseCount: Int,
    /** Expenses this month where the person wrote what it was for. */
    val withReason: Int,
    /** Expenses this month the app caught on its own. */
    val autoDetected: Int,

    /** False when there is nothing recent enough to say anything useful. */
    val hasData: Boolean
) {
    val daysRemainingIncludingToday: Int get() = daysInMonth - dayOfMonth + 1
}

object InsightsCalculator {

    const val TOP_MERCHANTS = 5
    const val CATEGORY_CHANGES = 3
    const val WEEKDAY_WINDOW_DAYS = 56
    const val MIN_DAYS_FOR_PROJECTION = 3

    fun compute(
        transactions: List<TransactionEntity>,
        monthlyBudget: Double,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): Insights {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val monthStart = today.withDayOfMonth(1)
        val daysInMonth = today.lengthOfMonth()
        val lastMonthStart = monthStart.minusMonths(1)
        val sameDayLastMonth = lastMonthStart.withDayOfMonth(minOf(today.dayOfMonth, lastMonthStart.lengthOfMonth()))

        fun dateOf(t: TransactionEntity): LocalDate = Instant.ofEpochMilli(t.dateMillis).atZone(zone).toLocalDate()

        val dated = transactions.map { it to dateOf(it) }
        val expenses = dated.filter { !it.first.isIncome }

        val thisMonth = expenses.filter { !it.second.isBefore(monthStart) && !it.second.isAfter(today) }
        val lastMonthToDate = expenses.filter { !it.second.isBefore(lastMonthStart) && !it.second.isAfter(sameDayLastMonth) }

        val monthSpent = thisMonth.sumOf { it.first.amount }
        val income = dated
            .filter { it.first.isIncome && !it.second.isBefore(monthStart) && !it.second.isAfter(today) }
            .sumOf { it.first.amount }
        val sameDaysLastMonthTotal = lastMonthToDate.sumOf { it.first.amount }

        val projected = if (today.dayOfMonth >= MIN_DAYS_FOR_PROJECTION && monthSpent > 0) {
            monthSpent / today.dayOfMonth * daysInMonth
        } else {
            null
        }

        val daysRemaining = daysInMonth - today.dayOfMonth + 1
        val safeDaily = if (monthlyBudget > 0 && monthSpent < monthlyBudget) {
            (monthlyBudget - monthSpent) / daysRemaining
        } else {
            null
        }

        fun sumBetween(from: LocalDate, to: LocalDate) = expenses
            .filter { !it.second.isBefore(from) && !it.second.isAfter(to) }
            .sumOf { it.first.amount }

        val last7 = sumBetween(today.minusDays(6), today)
        val previous7 = sumBetween(today.minusDays(13), today.minusDays(7))

        val windowStart = today.minusDays((WEEKDAY_WINDOW_DAYS - 1).toLong())
        val weekdayTotals = MutableList(7) { 0.0 }
        expenses.filter { !it.second.isBefore(windowStart) && !it.second.isAfter(today) }.forEach { (t, d) ->
            weekdayTotals[d.dayOfWeek.value - 1] += t.amount
        }
        val busiest = weekdayTotals.withIndex().maxByOrNull { it.value }
            ?.takeIf { it.value > 0 }
            ?.let { DayOfWeek.of(it.index + 1) }

        val topMerchants = thisMonth
            .mapNotNull { (t, _) -> merchantKey(t)?.let { key -> key to t } }
            .groupBy({ it.first }, { it.second })
            .map { (_, list) ->
                MerchantInsight(
                    name = list.maxByOrNull { it.amount }?.merchant ?: list.first().merchant.orEmpty(),
                    amount = list.sumOf { it.amount },
                    count = list.size
                )
            }
            .sortedByDescending { it.amount }
            .take(TOP_MERCHANTS)

        val thisByCategory = thisMonth.groupBy({ it.first.categoryName }, { it.first.amount }).mapValues { it.value.sum() }
        val lastByCategory = lastMonthToDate.groupBy({ it.first.categoryName }, { it.first.amount }).mapValues { it.value.sum() }
        val categoryChanges = (thisByCategory.keys + lastByCategory.keys)
            .filter { it != CategoryKeys.UNCATEGORIZED }
            .map { CategoryChange(it, thisByCategory[it] ?: 0.0, lastByCategory[it] ?: 0.0) }
            .filter { abs(it.delta) >= 1.0 }
            .sortedByDescending { abs(it.delta) }
            .take(CATEGORY_CHANGES)

        val biggest = thisMonth.maxByOrNull { it.first.amount }?.first?.let {
            BiggestPayment(it.merchant?.takeIf { m -> m.isNotBlank() } ?: "Unknown", it.amount, it.dateMillis)
        }

        val hasData = expenses.any { !it.second.isBefore(minOf(windowStart, lastMonthStart)) && !it.second.isAfter(today) }

        return Insights(
            monthStart = monthStart,
            daysInMonth = daysInMonth,
            dayOfMonth = today.dayOfMonth,
            monthlyBudget = monthlyBudget,
            monthSpent = monthSpent,
            income = income,
            projected = projected,
            safeDailySpend = safeDaily,
            sameDaysLastMonth = sameDaysLastMonthTotal,
            monthChangePercent = percentChange(monthSpent, sameDaysLastMonthTotal),
            last7Days = last7,
            previous7Days = previous7,
            weekChangePercent = percentChange(last7, previous7),
            weekdayTotals = weekdayTotals,
            busiestWeekday = busiest,
            topMerchants = topMerchants,
            categoryChanges = categoryChanges,
            biggest = biggest,
            expenseCount = thisMonth.size,
            withReason = thisMonth.count { !it.first.purpose.isNullOrBlank() },
            autoDetected = thisMonth.count { it.first.autoDetected },
            hasData = hasData
        )
    }

    /** Percent change from [base] to [current]; null when there is nothing to compare against. */
    fun percentChange(current: Double, base: Double): Double? =
        if (base > 0) (current - base) / base * 100.0 else null

    private fun merchantKey(t: TransactionEntity): String? {
        val key = t.normalizedMerchant?.takeIf { it.isNotBlank() }
            ?: t.merchant?.let(::normalizeMerchantKey)?.takeIf { it.isNotEmpty() }
        return key
    }
}
