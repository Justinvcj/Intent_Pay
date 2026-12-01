package com.intentpay.categorization

import com.intentpay.domain.models.Category
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KeywordRulesTest {

    @Test
    fun distinctiveBrandsMatchAnywhereInTheName() {
        assertEquals(Category.FOOD, KeywordRules.match("zomato@ybl"))
        assertEquals(Category.FOOD, KeywordRules.match("ZOMATO LTD"))
        assertEquals(Category.TRAVEL, KeywordRules.match("Uber India Systems Pvt Ltd"))
        assertEquals(Category.SHOPPING, KeywordRules.match("amazonpay"))
        assertEquals(Category.HEALTH, KeywordRules.match("Apollo Pharmacy"))
        assertEquals(Category.ENTERTAINMENT, KeywordRules.match("NETFLIX"))
    }

    @Test
    fun shortWordsMatchOnlyAsWholeWords() {
        assertEquals(Category.BILLS, KeywordRules.match("Vi Postpaid"))
        assertEquals(Category.BILLS, KeywordRules.match("Rent"))
        assertEquals(Category.BILLS, KeywordRules.match("Indane Gas"))
        assertEquals(Category.TRAVEL, KeywordRules.match("Ola Cabs"))
        assertEquals(Category.HEALTH, KeywordRules.match("City Lab"))
        assertEquals(Category.LUXURY, KeywordRules.match("Anytime Gym"))
    }

    @Test
    fun shortWordsInsideOtherWordsDoNotMatch() {
        assertNull(KeywordRules.match("Vivek Traders"))
        assertNull(KeywordRules.match("Savita Stores"))
        assertNull(KeywordRules.match("Rentsetu"))
        assertNull(KeywordRules.match("Seagas"))
        assertNull(KeywordRules.match("Motola"))
        assertNull(KeywordRules.match("Smallcase"))
        assertNull(KeywordRules.match("Gymkhana Club"))
    }

    @Test
    fun blankAndSymbolsOnlyReturnNull() {
        assertNull(KeywordRules.match(""))
        assertNull(KeywordRules.match("  --  "))
    }
}
