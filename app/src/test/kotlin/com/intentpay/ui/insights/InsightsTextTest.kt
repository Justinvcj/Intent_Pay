package com.intentpay.ui.insights

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InsightsTextTest {

    @Test
    fun moreAndLessAreRoundedToWholePercents() {
        assertEquals(Comparison("12% more than last week", 1), InsightsText.comparison(12.4, "last week"))
        assertEquals(Comparison("8% less than last week", -1), InsightsText.comparison(-7.6, "last week"))
    }

    @Test
    fun almostNoChangeReadsAsTheSame() {
        assertEquals(Comparison("About the same as last week", 0), InsightsText.comparison(0.0, "last week"))
        assertEquals(Comparison("About the same as last week", 0), InsightsText.comparison(0.4, "last week"))
        assertEquals(Comparison("About the same as last week", 0), InsightsText.comparison(-0.4, "last week"))
    }

    @Test
    fun noBaselineMeansNoSentence() {
        assertNull(InsightsText.comparison(null, "last week"))
    }

    @Test
    fun largeChangesAreNotCapped() {
        assertEquals("340% more than before", InsightsText.comparison(340.0, "before")!!.text)
    }

    @Test
    fun paymentCountsUseTheRightPlural() {
        assertEquals("1 payment", InsightsText.paymentCount(1))
        assertEquals("3 payments", InsightsText.paymentCount(3))
        assertEquals("1 of 1", InsightsText.ratio(1, 1))
        assertEquals("7 of 10", InsightsText.ratio(7, 10))
        assertEquals("0 of 2", InsightsText.ratio(0, 2))
    }

    @Test
    fun signedAmountsUseAPlusAndATypographicMinus() {
        assertEquals("+₹1,200.00", InsightsText.signed(1_200.0, "₹1,200.00"))
        assertEquals("−₹600.00", InsightsText.signed(-600.0, "₹600.00"))
        assertEquals("₹0.00", InsightsText.signed(0.0, "₹0.00"))
    }
}
