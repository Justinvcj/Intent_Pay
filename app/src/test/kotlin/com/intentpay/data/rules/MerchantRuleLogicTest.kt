package com.intentpay.data.rules

import com.intentpay.data.local.MerchantProbe
import com.intentpay.data.local.MerchantRuleEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MerchantRuleLogicTest {

    private fun rule(pattern: String, category: String = "FOOD", used: Int = 1, byUser: Boolean = false) =
        MerchantRuleEntity(merchantPattern = pattern, categoryName = category, timesUsed = used, lastUsedMillis = 0L, createdByUser = byUser)

    private fun pay(id: Long, merchant: String?, normalized: String? = null, income: Boolean = false, date: Long = id) =
        MerchantProbe(id = id, merchant = merchant, normalizedMerchant = normalized, isIncome = income, dateMillis = date)

    @Test
    fun aPaymentsKeyPrefersTheStoredNormalisedMerchant() {
        assertEquals("zomato", MerchantRuleLogic.keyOf(pay(1, "ZOMATO LTD", normalized = "zomato")))
    }

    @Test
    fun aPaymentWithoutAStoredKeyIsNormalisedOnTheFly() {
        assertEquals("chaipoint", MerchantRuleLogic.keyOf(pay(1, "Chai Point")))
        assertEquals("zomatoybl", MerchantRuleLogic.keyOf(pay(1, "zomato@ybl")))
    }

    @Test
    fun aPaymentWithNoUsableMerchantHasNoKey() {
        assertNull(MerchantRuleLogic.keyOf(pay(1, null)))
        assertNull(MerchantRuleLogic.keyOf(pay(1, "  ")))
        assertNull(MerchantRuleLogic.keyOf(pay(1, "---")))
    }

    @Test
    fun theNameComesFromTheMostRecentPaymentWithThatKey() {
        val items = MerchantRuleLogic.items(
            listOf(rule("zomato")),
            listOf(pay(1, "ZOMATO", normalized = "zomato", date = 100), pay(2, "Zomato", normalized = "zomato", date = 500))
        )
        assertEquals("Zomato", items.single().displayName)
    }

    @Test
    fun withoutAnyPaymentTheKeyIsTidiedUp() {
        val item = MerchantRuleLogic.items(listOf(rule("zomatoltd")), emptyList()).single()
        assertEquals("Zomatoltd", item.displayName)
        assertEquals(0, item.paymentCount)
    }

    @Test
    fun paymentCountsCoverExpensesOnly() {
        val item = MerchantRuleLogic.items(
            listOf(rule("acmecorp")),
            listOf(
                pay(1, "Acme Corp", income = false), pay(2, "Acme Corp", income = false),
                pay(3, "Acme Corp", income = true), pay(4, "Someone else")
            )
        ).single()
        assertEquals(2, item.paymentCount)
    }

    @Test
    fun theRuleFieldsAreCarriedOver() {
        val item = MerchantRuleLogic.items(listOf(rule("uber", category = "TRAVEL", used = 7, byUser = true)), emptyList()).single()
        assertEquals("TRAVEL", item.categoryKey)
        assertEquals(7, item.timesUsed)
        assertTrue(item.taughtByUser)
    }

    @Test
    fun itemsAreOrderedByUsageThenName() {
        val items = MerchantRuleLogic.items(
            listOf(rule("beta", used = 2), rule("alpha", used = 2), rule("gamma", used = 9)),
            emptyList()
        )
        assertEquals(listOf("gamma", "alpha", "beta"), items.map { it.pattern })
    }

    @Test
    fun onlyExpensesFromThatMerchantAreSelectedForRefiling() {
        val ids = MerchantRuleLogic.expenseIdsFor(
            "swiggy",
            listOf(
                pay(1, "Swiggy"), pay(2, "SWIGGY", normalized = "swiggy"), pay(3, "Swiggy", income = true),
                pay(4, "Swiggy Instamart"), pay(5, null)
            )
        )
        assertEquals(listOf(1L, 2L), ids)
    }

    private val items = listOf(
        MerchantRuleItem("zomato", "Zomato", "FOOD", 5, 0, taughtByUser = true, paymentCount = 3),
        MerchantRuleItem("chaipoint", "Chai Point", "FOOD", 2, 0, taughtByUser = false, paymentCount = 1),
        MerchantRuleItem("uberindia", "Uber India", "TRAVEL", 9, 0, taughtByUser = false, paymentCount = 4)
    )

    @Test
    fun searchMatchesNamesIgnoringCase() {
        assertEquals(listOf("zomato"), MerchantRuleLogic.filter(items, "ZOM", RuleFilter.ALL).map { it.pattern })
    }

    @Test
    fun searchAlsoMatchesTheStoredKeySoSpacingDoesNotMatter() {
        assertEquals(listOf("chaipoint"), MerchantRuleLogic.filter(items, "chai-point", RuleFilter.ALL).map { it.pattern })
        assertEquals(listOf("uberindia"), MerchantRuleLogic.filter(items, "uber  india", RuleFilter.ALL).map { it.pattern })
    }

    @Test
    fun theFiltersSplitTaughtFromGuessed() {
        assertEquals(listOf("zomato"), MerchantRuleLogic.filter(items, "", RuleFilter.TAUGHT).map { it.pattern })
        assertEquals(listOf("chaipoint", "uberindia"), MerchantRuleLogic.filter(items, "", RuleFilter.GUESSED).map { it.pattern })
        assertEquals(3, MerchantRuleLogic.filter(items, "", RuleFilter.ALL).size)
    }

    @Test
    fun searchAndFilterCombine() {
        assertTrue(MerchantRuleLogic.filter(items, "zomato", RuleFilter.GUESSED).isEmpty())
        assertFalse(MerchantRuleLogic.filter(items, "uber", RuleFilter.GUESSED).isEmpty())
    }

    @Test
    fun aBlankOrSymbolOnlyQueryShowsEverythingInTheGroup() {
        assertEquals(3, MerchantRuleLogic.filter(items, "   ", RuleFilter.ALL).size)
        assertTrue(MerchantRuleLogic.filter(items, "---", RuleFilter.ALL).isEmpty()) // "---" is a real, unmatched query
    }
}
