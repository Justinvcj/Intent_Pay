package com.intentpay.data.detection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PaymentScreenTrackerTest {

    private fun tracker(vararg texts: String) = PaymentScreenTracker().also { t -> texts.forEach(t::onText) }

    @Test
    fun successfulPaymentIsCaptured() {
        val t = tracker("Paying Chai Point", "\u20B9120", "Payment successful")
        assertEquals(PaymentScreenTracker.Capture("120", "Chai Point"), t.onLeftApp())
    }

    @Test
    fun cancelledPaymentIsNotCaptured() {
        val t = tracker("Paying Chai Point", "\u20B9120")
        assertNull(t.onLeftApp())
    }

    @Test
    fun failedPaymentIsNotCaptured() {
        val t = tracker("To Chai Point", "\u20B9120", "Payment failed")
        assertNull(t.onLeftApp())
    }

    @Test
    fun unsuccessfulIsNotTreatedAsSuccess() {
        val t = tracker("To Chai Point", "\u20B9120", "Payment unsuccessful")
        assertNull(t.onLeftApp())
    }

    @Test
    fun retryAfterFailureThatSucceedsIsCaptured() {
        val t = tracker("To Chai Point", "\u20B9120", "Payment failed", "Paying Chai Point", "Payment successful")
        assertEquals("120", t.onLeftApp()?.amount)
    }

    @Test
    fun cashbackBannerAfterSuccessDoesNotReplaceTheAmount() {
        val t = tracker("To Chai Point", "\u20B9450", "Payment successful", "\u20B95")
        assertEquals("450", t.onLeftApp()?.amount)
    }

    @Test
    fun amountSeenOnlyOnTheSuccessScreenIsStillUsed() {
        val t = tracker("Payment successful", "\u20B9450", "Paid to Metro Cards")
        val c = t.onLeftApp()
        assertEquals("450", c?.amount)
        assertEquals("Metro Cards", c?.payee)
    }

    @Test
    fun balanceCheckWithoutPaymentIsNotCaptured() {
        val t = tracker("Bank balance", "\u20B912,480")
        assertNull(t.onLeftApp())
    }

    @Test
    fun stateIsClearedAfterLeavingTheApp() {
        val t = tracker("To Chai Point", "\u20B9120", "Payment successful")
        t.onLeftApp()
        assertNull(t.onLeftApp())
    }

    @Test
    fun missingPayeeStillCaptures() {
        val t = tracker("\u20B9200", "Payment successful")
        assertEquals(PaymentScreenTracker.Capture("200", null), t.onLeftApp())
    }
}
