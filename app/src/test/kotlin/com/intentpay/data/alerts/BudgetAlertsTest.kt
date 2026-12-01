package com.intentpay.data.alerts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BudgetAlertsTest {

    private val month = "2026-12"
    private val day = "2026-12-01"
    private val seeded = AlertState(month = month, monthLevel = 0, day = day, dailyAlerted = false)

    private fun eval(
        spent: Double,
        today: Double = 0.0,
        budget: Double = 10_000.0,
        daily: Double = 0.0,
        state: AlertState = seeded,
        monthKey: String = month,
        dayKey: String = day
    ) = BudgetAlerts.evaluate(spent, today, budget, daily, monthKey, dayKey, state)

    private fun AlertDecision.monthly() = alerts.filterIsInstance<BudgetAlert.Monthly>()

    @Test
    fun belowFiftyPercentNothingFires() {
        val d = eval(spent = 4_999.0)
        assertTrue(d.alerts.isEmpty())
        assertEquals(0, d.newState.monthLevel)
    }

    @Test
    fun crossingFiftyEightyAndOneHundredFiresEachOnce() {
        var state = seeded
        val levels = mutableListOf<Int>()
        listOf(5_000.0, 5_100.0, 8_000.0, 8_500.0, 10_000.0, 12_000.0).forEach { spent ->
            val d = eval(spent = spent, state = state)
            d.monthly().forEach { levels += it.percent }
            state = d.newState
        }
        assertEquals(listOf(50, 80, 100), levels)
    }

    @Test
    fun jumpingPastSeveralThresholdsAnnouncesOnlyTheHighest() {
        val d = eval(spent = 9_000.0)
        assertEquals(1, d.monthly().size)
        assertEquals(80, d.monthly().single().percent)
        assertEquals(80, d.newState.monthLevel)
    }

    @Test
    fun exactlyOnTheThresholdCounts() {
        assertEquals(50, eval(spent = 5_000.0).monthly().single().percent)
        assertEquals(100, eval(spent = 10_000.0, state = seeded.copy(monthLevel = 80)).monthly().single().percent)
    }

    @Test
    fun theAlertCarriesTheAmounts() {
        val a = eval(spent = 8_120.0).alerts.single() as BudgetAlert.Monthly
        assertEquals(8_120.0, a.spent, 0.001)
        assertEquals(10_000.0, a.budget, 0.001)
    }

    @Test
    fun aNewMonthStartsOver() {
        val d = eval(spent = 5_500.0, state = seeded.copy(monthLevel = 100), monthKey = "2027-01")
        assertEquals(50, d.monthly().single().percent)
        assertEquals("2027-01", d.newState.month)
    }

    @Test
    fun raisingTheBudgetDoesNotReannounceLowerLevels() {
        val d = eval(spent = 9_000.0, budget = 20_000.0, state = seeded.copy(monthLevel = 80))
        assertTrue(d.alerts.isEmpty())
        assertEquals(80, d.newState.monthLevel)
    }

    @Test
    fun noBudgetMeansNoMonthlyAlerts() {
        assertTrue(eval(spent = 999_999.0, budget = 0.0).alerts.isEmpty())
    }

    @Test
    fun dailyLimitFiresOncePerDayAndResetsTomorrow() {
        val first = eval(spent = 100.0, today = 600.0, daily = 500.0)
        assertTrue(first.alerts.single() is BudgetAlert.Daily)
        val again = eval(spent = 100.0, today = 700.0, daily = 500.0, state = first.newState)
        assertTrue(again.alerts.isEmpty())
        val tomorrow = eval(spent = 100.0, today = 600.0, daily = 500.0, state = again.newState, dayKey = "2026-12-02")
        assertTrue(tomorrow.alerts.single() is BudgetAlert.Daily)
    }

    @Test
    fun dailyAlertWaitsUntilTheLimitIsReached() {
        assertTrue(eval(spent = 0.0, today = 499.0, daily = 500.0).alerts.isEmpty())
        assertTrue(eval(spent = 0.0, today = 500.0, daily = 500.0).alerts.single() is BudgetAlert.Daily)
    }

    @Test
    fun monthlyAndDailyCanFireTogether() {
        val d = eval(spent = 6_000.0, today = 600.0, daily = 500.0)
        assertEquals(2, d.alerts.size)
    }

    @Test
    fun theFirstEvaluationOnlyRecordsWhereThingsStand() {
        val d = eval(spent = 9_500.0, today = 800.0, daily = 500.0, state = AlertState())
        assertTrue("no burst of alerts on first run", d.alerts.isEmpty())
        assertEquals(80, d.newState.monthLevel)
        assertTrue(d.newState.dailyAlerted)
        assertEquals(month, d.newState.month)
        // ...and the next crossing after that does fire.
        val next = eval(spent = 10_100.0, state = d.newState)
        assertEquals(100, next.monthly().single().percent)
    }
}
