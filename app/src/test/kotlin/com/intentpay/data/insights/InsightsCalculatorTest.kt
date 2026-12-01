package com.intentpay.data.insights

import com.intentpay.data.local.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class InsightsCalculatorTest {

    private val utc: ZoneId = ZoneOffset.UTC

    /** Thursday 10 December 2026, noon. */
    private val now = millis(LocalDate.of(2026, 12, 10), 12)

    private fun millis(date: LocalDate, hour: Int = 12, zone: ZoneId = utc): Long =
        LocalDateTime.of(date, java.time.LocalTime.of(hour, 0)).atZone(zone).toInstant().toEpochMilli()

    private fun tx(
        date: LocalDate,
        amount: Double,
        merchant: String? = "Shop",
        category: String = "FOOD",
        income: Boolean = false,
        purpose: String? = null,
        auto: Boolean = false,
        normalized: String? = null,
        zone: ZoneId = utc,
        hour: Int = 12
    ) = TransactionEntity(
        amount = amount, merchant = merchant, normalizedMerchant = normalized,
        dateMillis = millis(date, hour, zone), purpose = purpose, categoryName = category,
        upiRefId = null, autoDetected = auto, isIncome = income
    )

    private fun compute(list: List<TransactionEntity>, budget: Double = 10_000.0, at: Long = now, zone: ZoneId = utc) =
        InsightsCalculator.compute(list, budget, at, zone)

    private fun d(month: Int, day: Int, year: Int = 2026) = LocalDate.of(year, month, day)

    @Test
    fun noPaymentsMeansNoData() {
        val i = compute(emptyList())
        assertFalse(i.hasData)
        assertEquals(0.0, i.monthSpent, 0.0)
        assertNull(i.projected)
        assertNull(i.busiestWeekday)
        assertTrue(i.topMerchants.isEmpty())
        assertNull(i.biggest)
        assertEquals(List(7) { 0.0 }, i.weekdayTotals)
    }

    @Test
    fun thisMonthSplitsExpensesFromIncome() {
        val i = compute(listOf(tx(d(12, 2), 400.0), tx(d(12, 5), 600.0), tx(d(12, 6), 5_000.0, income = true), tx(d(11, 30), 999.0)))
        assertEquals(1_000.0, i.monthSpent, 0.001)
        assertEquals(5_000.0, i.income, 0.001)
        assertEquals(2, i.expenseCount)
        assertTrue(i.hasData)
    }

    @Test
    fun projectionStartsOnTheThirdDayAndScalesToTheMonth() {
        val early = compute(listOf(tx(d(12, 1), 500.0)), at = millis(d(12, 2)))
        assertNull(early.projected)
        val onDayThree = compute(listOf(tx(d(12, 1), 300.0)), at = millis(d(12, 3)))
        assertEquals(300.0 / 3 * 31, onDayThree.projected!!, 0.001)
        val dayTen = compute(listOf(tx(d(12, 2), 1_000.0)))
        assertEquals(3_100.0, dayTen.projected!!, 0.001)
    }

    @Test
    fun noSpendingMeansNoProjection() {
        assertNull(compute(listOf(tx(d(11, 20), 100.0))).projected)
    }

    @Test
    fun safeDailySpendDividesWhatIsLeftOverTheRemainingDaysIncludingToday() {
        val i = compute(listOf(tx(d(12, 2), 1_000.0)))
        assertEquals(22, i.daysRemainingIncludingToday) // 10 Dec to 31 Dec
        assertEquals(9_000.0 / 22, i.safeDailySpend!!, 0.001)
    }

    @Test
    fun safeDailySpendIsAbsentWhenOverBudgetOrNoBudget() {
        assertNull(compute(listOf(tx(d(12, 2), 10_000.0))).safeDailySpend)
        assertNull(compute(listOf(tx(d(12, 2), 12_000.0))).safeDailySpend)
        assertNull(compute(listOf(tx(d(12, 2), 100.0)), budget = 0.0).safeDailySpend)
    }

    @Test
    fun monthToDateIsComparedWithTheSameDaysLastMonth() {
        val i = compute(
            listOf(
                tx(d(12, 3), 1_200.0),            // this month
                tx(d(11, 1), 400.0), tx(d(11, 10), 600.0), // last month, inside the first 10 days
                tx(d(11, 11), 5_000.0)            // last month, after day 10: must not count
            )
        )
        assertEquals(1_000.0, i.sameDaysLastMonth, 0.001)
        assertEquals(20.0, i.monthChangePercent!!, 0.001)
    }

    @Test
    fun noSpendingLastMonthMeansNoPercentage() {
        val i = compute(listOf(tx(d(12, 3), 500.0)))
        assertEquals(0.0, i.sameDaysLastMonth, 0.0)
        assertNull(i.monthChangePercent)
    }

    @Test
    fun aShorterLastMonthIsClampedToItsLastDay() {
        // 30 March: last month is February, which has 28 days in 2026.
        val i = compute(listOf(tx(d(2, 28), 200.0), tx(d(2, 1), 100.0), tx(d(3, 5), 600.0)), at = millis(d(3, 30)))
        assertEquals(300.0, i.sameDaysLastMonth, 0.001)
        assertEquals(100.0, i.monthChangePercent!!, 0.001)
    }

    @Test
    fun theLastSevenDaysAreComparedWithTheSevenBefore() {
        // Today is 10 Dec: last 7 days = 4..10 Dec, previous 7 = 27 Nov..3 Dec.
        val i = compute(
            listOf(
                tx(d(12, 4), 100.0), tx(d(12, 10), 200.0),       // last 7 (both ends included)
                tx(d(11, 27), 50.0), tx(d(12, 3), 50.0),          // previous 7 (both ends included)
                tx(d(11, 26), 9_999.0)                            // too old for either
            )
        )
        assertEquals(300.0, i.last7Days, 0.001)
        assertEquals(100.0, i.previous7Days, 0.001)
        assertEquals(200.0, i.weekChangePercent!!, 0.001)
    }

    @Test
    fun weekdayTotalsCoverEightWeeksAndStartOnMonday() {
        val monday = d(12, 7) // a Monday
        assertEquals(DayOfWeek.MONDAY, monday.dayOfWeek)
        val i = compute(
            listOf(
                tx(monday, 100.0), tx(monday.minusDays(7), 50.0),   // two Mondays
                tx(d(12, 5), 400.0),                                  // Saturday
                tx(d(10, 1), 9_999.0)                                 // older than 56 days
            )
        )
        assertEquals(150.0, i.weekdayTotals[0], 0.001)
        assertEquals(400.0, i.weekdayTotals[5], 0.001)
        assertEquals(DayOfWeek.SATURDAY, i.busiestWeekday)
    }

    @Test
    fun topMerchantsAreGroupedRankedAndLimitedToFive() {
        val list = listOf(
            tx(d(12, 2), 300.0, merchant = "ZOMATO", normalized = "zomato"),
            tx(d(12, 4), 200.0, merchant = "Zomato", normalized = "zomato"),
            tx(d(12, 5), 900.0, merchant = "Croma", normalized = "croma"),
            tx(d(12, 6), 50.0, merchant = null),
            tx(d(12, 6), 10.0, merchant = "A"), tx(d(12, 6), 20.0, merchant = "B"),
            tx(d(12, 6), 30.0, merchant = "C"), tx(d(12, 6), 40.0, merchant = "D"), tx(d(12, 6), 45.0, merchant = "E")
        )
        val top = compute(list).topMerchants
        assertEquals(5, top.size)
        assertEquals("Croma", top[0].name)
        assertEquals(900.0, top[0].amount, 0.001)
        assertEquals("ZOMATO", top[1].name) // the larger payment names the group
        assertEquals(500.0, top[1].amount, 0.001)
        assertEquals(2, top[1].count)
        assertTrue("payments without a merchant are not ranked", top.none { it.amount == 50.0 })
    }

    @Test
    fun merchantsWithoutAStoredKeyAreGroupedByTheirNormalisedName() {
        val top = compute(listOf(tx(d(12, 2), 100.0, merchant = "Chai Point"), tx(d(12, 3), 50.0, merchant = "chai-point"))).topMerchants
        assertEquals(1, top.size)
        assertEquals(2, top.single().count)
    }

    @Test
    fun categoryChangesShowTheBiggestMovesAndIgnoreUncategorized() {
        val i = compute(
            listOf(
                tx(d(12, 2), 1_500.0, category = "FOOD"), tx(d(11, 2), 300.0, category = "FOOD"),        // +1200
                tx(d(12, 3), 100.0, category = "TRAVEL"), tx(d(11, 3), 700.0, category = "TRAVEL"),      // -600
                tx(d(11, 4), 250.0, category = "BILLS"),                                                  // -250, only last month
                tx(d(12, 4), 800.0, category = "UNCATEGORIZED"),
                tx(d(12, 5), 50.0, category = "HEALTH"), tx(d(11, 5), 50.0, category = "HEALTH")         // no change
            )
        )
        val changes = i.categoryChanges
        assertEquals(listOf("FOOD", "TRAVEL", "BILLS"), changes.map { it.categoryKey })
        assertEquals(1_200.0, changes[0].delta, 0.001)
        assertEquals(-600.0, changes[1].delta, 0.001)
        assertEquals(0.0, changes[2].thisMonth, 0.001)
    }

    @Test
    fun theBiggestPaymentThisMonthIsReported() {
        val i = compute(listOf(tx(d(12, 2), 100.0, merchant = "A"), tx(d(12, 8), 18_500.0, merchant = "Croma"), tx(d(11, 8), 99_999.0)))
        assertEquals("Croma", i.biggest!!.merchant)
        assertEquals(18_500.0, i.biggest!!.amount, 0.001)
        assertEquals(millis(d(12, 8)), i.biggest!!.dateMillis)
    }

    @Test
    fun aBlankMerchantOnTheBiggestPaymentReadsUnknown() {
        assertEquals("Unknown", compute(listOf(tx(d(12, 2), 100.0, merchant = null))).biggest!!.merchant)
    }

    @Test
    fun habitCountsOnlyCoverThisMonthsExpenses() {
        val i = compute(
            listOf(
                tx(d(12, 2), 10.0, purpose = "Lunch", auto = true),
                tx(d(12, 3), 10.0, purpose = "  ", auto = true),
                tx(d(12, 4), 10.0, purpose = null, auto = false),
                tx(d(12, 5), 500.0, purpose = "Salary", auto = true, income = true),
                tx(d(11, 5), 10.0, purpose = "Old", auto = true)
            )
        )
        assertEquals(3, i.expenseCount)
        assertEquals(1, i.withReason)
        assertEquals(2, i.autoDetected)
    }

    @Test
    fun theTimeZoneDecidesWhichDayAPaymentBelongsTo() {
        val ist = ZoneId.of("Asia/Kolkata")
        // 20:00 UTC on 9 Dec is 01:30 on 10 Dec in India, so it counts as today there.
        val late = tx(d(12, 9), 700.0, zone = utc, hour = 20)
        val nowIst = millis(d(12, 10), hour = 12, zone = ist)
        val inIndia = compute(listOf(late), at = nowIst, zone = ist)
        val inUtc = compute(listOf(late), at = millis(d(12, 10)), zone = utc)
        assertEquals(700.0, inIndia.last7Days, 0.001)
        assertEquals(700.0, inUtc.last7Days, 0.001) // still inside the 7-day window in UTC, on the 9th
        assertEquals(10, inIndia.dayOfMonth)
        // And the per-weekday bucket moves from Wednesday (UTC, 9th) to Thursday (India, 10th).
        assertEquals(700.0, inUtc.weekdayTotals[2], 0.001)
        assertEquals(700.0, inIndia.weekdayTotals[3], 0.001)
    }

    @Test
    fun paymentsDatedInTheFutureAreIgnored() {
        assertEquals(0.0, compute(listOf(tx(d(12, 20), 5_000.0))).monthSpent, 0.0)
    }

    @Test
    fun oldPaymentsAloneDoNotCountAsData() {
        assertFalse(compute(listOf(tx(d(1, 5), 100.0))).hasData)
        assertTrue(compute(listOf(tx(d(11, 5), 100.0))).hasData) // last month is recent enough
    }

    @Test
    fun percentChangeHandlesTheEdges() {
        assertEquals(50.0, InsightsCalculator.percentChange(150.0, 100.0)!!, 0.001)
        assertEquals(-25.0, InsightsCalculator.percentChange(75.0, 100.0)!!, 0.001)
        assertNull(InsightsCalculator.percentChange(10.0, 0.0))
        assertNotNull(InsightsCalculator.percentChange(0.0, 10.0))
    }
}
