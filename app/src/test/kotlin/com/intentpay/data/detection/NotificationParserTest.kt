package com.intentpay.data.detection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationParserTest {

    @Test
    fun amountInTitlePlusText() {
        val r = NotificationParser.parseBody("Payment successful Paid ₹1,250.50 to Swiggy")!!
        assertEquals(1250.50, r.amount, 0.001)
        assertFalse(r.isIncome)
    }

    @Test
    fun debitVsCreditDiscriminator() {
        val debit = NotificationParser.parseBody("You paid Rs. 40 to Chai Point")!!
        val credit = NotificationParser.parseBody("You received Rs. 40 from Rahul")!!
        assertFalse(debit.isIncome)
        assertTrue(credit.isIncome)
    }

    @Test
    fun sourceAppIsPassedThrough() {
        val r = NotificationParser.parseBody("Paid INR 10 to shop", sourceApp = "GPay")!!
        assertEquals("GPay", r.sourceApp)
    }

    @Test
    fun nonUpiNotificationReturnsNull() {
        assertNull(NotificationParser.parseBody("Your order has shipped. Track it now"))
    }

    @Test
    fun paymentWordWithoutAmountReturnsNull() {
        assertNull(NotificationParser.parseBody("Payment sent successfully"))
    }

    @Test
    fun amountOnlyInBigText() {
        val r = NotificationParser.parseWithExtraText(
            title = "Payment successful",
            text = "Tap to view details",
            packageName = "com.google.android.apps.nbu.paisa.user",
            bigText = "You paid ₹320 to Chai Point",
            summaryText = null,
            textLines = null
        )!!
        assertEquals(320.0, r.amount, 0.001)
        assertEquals("GPay", r.sourceApp)
    }

    @Test
    fun amountOnlyInSummaryText() {
        val r = NotificationParser.parseWithExtraText(
            title = "PhonePe",
            text = "You sent money",
            packageName = "com.phonepe.app",
            bigText = null,
            summaryText = "Paid Rs. 75 to Corner Cafe",
            textLines = null
        )!!
        assertEquals(75.0, r.amount, 0.001)
    }

    @Test
    fun amountOnlyInTextLines() {
        val r = NotificationParser.parseWithExtraText(
            title = "Paytm",
            text = "2 new updates",
            packageName = "net.one97.paytm",
            bigText = null,
            summaryText = null,
            textLines = listOf("Welcome", "Paid INR 15 to Metro Card")
        )!!
        assertEquals(15.0, r.amount, 0.001)
    }

    @Test
    fun noExtraTextAndNoAmountReturnsNull() {
        assertNull(
            NotificationParser.parseWithExtraText("Payment sent", "Done", "com.phonepe.app", null, null, null)
        )
    }
}
