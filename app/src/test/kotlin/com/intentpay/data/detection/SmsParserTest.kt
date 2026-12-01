package com.intentpay.data.detection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsParserTest {

    @Test
    fun debitMessageParsesAmountMerchantAndDirection() {
        val r = SmsParser.parseUpiMessage("Rs.1000 debited from A/c XX1234 to ZOMATO via UPI")!!
        assertEquals(1000.0, r.amount, 0.001)
        assertEquals("ZOMATO", r.merchant)
        assertFalse(r.isIncome)
    }

    @Test
    fun vpaMerchantFollowedByParenthesisIsCaptured() {
        val r = SmsParser.parseUpiMessage(
            "Rs.18500.00 debited from A/c XX1234 on 29-11-26 to VPA croma@ybl (UPI Ref 123456789012)"
        )!!
        assertEquals("croma@ybl", r.merchant)
        assertEquals("123456789012", r.upiRef)
    }

    @Test
    fun creditNamesTheSenderAfterBy() {
        val r = SmsParser.parseUpiMessage("Rs.5000.00 credited to your A/c XX1234 by SALARY ACME CORP")!!
        assertTrue(r.isIncome)
        assertEquals("SALARY ACME CORP", r.merchant)
    }

    @Test
    fun creditNamesTheSenderAfterFrom() {
        val r = SmsParser.parseUpiMessage("Rs.750 received in your account from RAHUL KUMAR on 01-12-26")!!
        assertTrue(r.isIncome)
        assertEquals("RAHUL KUMAR", r.merchant)
    }

    @Test
    fun hdfcSentFormat() {
        val r = SmsParser.parseUpiMessage("Sent Rs.450.00 From HDFC Bank A/C *1234 To ZOMATO On 01/12/26 Ref 123456789012 Not You?")!!
        assertEquals(450.0, r.amount, 0.001)
        assertEquals("ZOMATO", r.merchant)
        assertEquals("123456789012", r.upiRef)
        assertFalse(r.isIncome)
    }

    @Test
    fun sbiFormatWithoutCurrencyMarker() {
        val r = SmsParser.parseUpiMessage("Dear UPI user A/C X1234 debited by 450.0 on date 01Dec26 trf to ZOMATO Refno 123456789012. If not u? call 1800111109")!!
        assertEquals(450.0, r.amount, 0.001)
        assertEquals("ZOMATO", r.merchant)
        assertEquals("123456789012", r.upiRef)
    }

    @Test
    fun iciciFormatNamesTheMerchantBeforeCredited() {
        val r = SmsParser.parseUpiMessage("ICICI Bank Acct XX123 debited for Rs 450.00 on 01-Dec-26; ZOMATO credited. UPI:123456789012. Call 18002662 for dispute.")!!
        assertEquals(450.0, r.amount, 0.001)
        assertEquals("ZOMATO", r.merchant)
        assertEquals("123456789012", r.upiRef)
        assertFalse(r.isIncome)
    }

    @Test
    fun elevenOrThirteenDigitNumbersAreNotReferences() {
        val r = SmsParser.parseUpiMessage("Rs.99 debited from A/c XX1 to SHOP Ref 1234567890123")!!
        assertNull(r.upiRef)
    }

    @Test
    fun creditMessageIsIncome() {
        val r = SmsParser.parseUpiMessage("Rs.250 credited to your A/c XX1234")!!
        assertEquals(250.0, r.amount, 0.001)
        assertTrue(r.isIncome)
    }

    @Test
    fun amountWithRsPrefixAndCommas() {
        val r = SmsParser.parseUpiMessage("Rs.1,234.56 debited from A/c to SHOP")!!
        assertEquals(1234.56, r.amount, 0.001)
    }

    @Test
    fun amountWithInrPrefix() {
        val r = SmsParser.parseUpiMessage("INR 2,500 debited from A/c to SHOP")!!
        assertEquals(2500.0, r.amount, 0.001)
    }

    @Test
    fun amountWithRupeeSymbol() {
        val r = SmsParser.parseUpiMessage("₹99 debited from A/c to SHOP")!!
        assertEquals(99.0, r.amount, 0.001)
    }

    @Test
    fun upiRefIsCaptured() {
        val r = SmsParser.parseUpiMessage("Rs.100 debited from A/c to SHOP. UPI Ref No 123456789012")!!
        assertEquals("123456789012", r.upiRef)
    }

    @Test
    fun noUpiRefYieldsNull() {
        val r = SmsParser.parseUpiMessage("Rs.100 debited from A/c to SHOP")!!
        assertNull(r.upiRef)
    }

    // depends on C3 merchant-regex widening (currently only the first word is captured)
    @Test
    fun multiWordMerchantIsNotTruncated() {
        val r = SmsParser.parseUpiMessage("Rs.500 debited from A/c XX1234 to DOMINOS PIZZA on 01-01")!!
        assertEquals("DOMINOS PIZZA", r.merchant)
    }

    @Test
    fun otpMessageReturnsNull() {
        assertNull(SmsParser.parseUpiMessage("Your OTP is 482913. Do not share it with anyone."))
    }

    @Test
    fun promoMessageReturnsNull() {
        assertNull(SmsParser.parseUpiMessage("Get 50% off on your next order. Use code SAVE50"))
    }

    @Test
    fun emptyBodyReturnsNull() {
        assertNull(SmsParser.parseUpiMessage(""))
        assertNull(SmsParser.parseUpiMessage("   "))
    }

    @Test
    fun upperCaseBodyMatchesLowerCaseBody() {
        val body = "Rs.750 debited from A/c to Swiggy. UPI Ref No 123456789012"
        val lower = SmsParser.parseUpiMessage(body.lowercase())
        val upper = SmsParser.parseUpiMessage(body.uppercase())
        assertNotNull(lower)
        assertNotNull(upper)
        assertEquals(lower!!.amount, upper!!.amount, 0.001)
        assertEquals(lower.isIncome, upper.isIncome)
        assertEquals(lower.upiRef, upper.upiRef)
        assertEquals(lower.merchant, upper.merchant!!.lowercase())
    }
}
