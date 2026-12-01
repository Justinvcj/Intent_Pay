package com.intentpay.data.alerts

/** What has already been announced, so each threshold fires once per month and the daily limit once per day. */
data class AlertState(
    /** Month the monthly level belongs to, e.g. "2026-12"; null until the first evaluation. */
    val month: String? = null,
    /** Highest monthly threshold (0, 50, 80 or 100) already announced for [month]. */
    val monthLevel: Int = 0,
    /** Day the daily flag belongs to, e.g. "2026-12-01". */
    val day: String? = null,
    val dailyAlerted: Boolean = false
)

sealed interface BudgetAlert {
    /** [percent] is the threshold crossed: 50, 80 or 100. */
    data class Monthly(val percent: Int, val spent: Double, val budget: Double) : BudgetAlert

    data class Daily(val spent: Double, val limit: Double) : BudgetAlert
}

data class AlertDecision(val alerts: List<BudgetAlert>, val newState: AlertState)

/**
 * Decides which budget alerts to show. Pure, so every rule below is unit tested.
 *
 * - Monthly thresholds are 50, 80 and 100 percent of the monthly budget. Each fires once a month,
 *   and when several are crossed at once only the highest is announced.
 * - The daily alert fires once a day when spending today reaches the daily limit.
 * - The very first evaluation only records where things stand, so installing this version on top of
 *   existing spending does not produce a burst of alerts.
 */
object BudgetAlerts {

    val THRESHOLDS = listOf(50, 80, 100)

    fun evaluate(
        monthSpent: Double,
        todaySpent: Double,
        monthlyBudget: Double,
        dailyLimit: Double,
        monthKey: String,
        dayKey: String,
        state: AlertState
    ): AlertDecision {
        val firstEvaluation = state.month == null

        var current = state
        if (current.month != monthKey) current = current.copy(month = monthKey, monthLevel = 0)
        if (current.day != dayKey) current = current.copy(day = dayKey, dailyAlerted = false)

        val alerts = mutableListOf<BudgetAlert>()

        if (monthlyBudget > 0) {
            val level = THRESHOLDS.filter { monthSpent * 100 >= monthlyBudget * it }.maxOrNull() ?: 0
            if (level > current.monthLevel) {
                if (!firstEvaluation) alerts += BudgetAlert.Monthly(level, monthSpent, monthlyBudget)
                current = current.copy(monthLevel = level)
            }
        }

        if (dailyLimit > 0 && todaySpent >= dailyLimit && !current.dailyAlerted) {
            if (!firstEvaluation) alerts += BudgetAlert.Daily(todaySpent, dailyLimit)
            current = current.copy(dailyAlerted = true)
        }

        return AlertDecision(alerts, current)
    }
}
