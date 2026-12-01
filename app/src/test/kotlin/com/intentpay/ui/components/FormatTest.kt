package com.intentpay.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {
    @Test fun capitalsBecomeTitleCase() = assertEquals("Big Basket", displayMerchant("BIG BASKET"))
    @Test fun upiHandleShowsItsNamePart() = assertEquals("Zomato", displayMerchant("zomato@ybl"))
    @Test fun lowercaseNotificationNamesBecomeTitleCase() = assertEquals("Chai Point", displayMerchant("chai point"))
    @Test fun mixedCaseIsLeftAlone() = assertEquals("iPhone Store", displayMerchant("iPhone Store"))
    @Test fun blankIsUnknown() = assertEquals("Unknown", displayMerchant("  "))
    @Test fun nullIsUnknown() = assertEquals("Unknown", displayMerchant(null))
    @Test fun inrUsesIndianGrouping() = assertEquals("₹1,24,860.40", formatInr(124860.40))
    @Test fun inrSmallAmounts() {
        assertEquals("₹0.00", formatInr(0.0))
        assertEquals("₹349.00", formatInr(349.0))
        assertEquals("₹1,250.50", formatInr(1250.5))
        assertEquals("₹18,500.00", formatInr(18500.0))
    }
    @Test fun inrCroresAndNegatives() {
        assertEquals("₹1,00,00,000.00", formatInr(10000000.0))
        assertEquals("-₹2,500.00", formatInr(-2500.0))
    }
}
