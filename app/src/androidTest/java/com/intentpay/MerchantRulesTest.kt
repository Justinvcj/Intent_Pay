package com.intentpay

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.intentpay.categorization.MerchantMemory
import com.intentpay.data.local.IntentPayDatabase
import com.intentpay.data.local.MerchantRuleEntity
import com.intentpay.data.local.TransactionEntity
import com.intentpay.data.repository.MerchantRuleRepository
import com.intentpay.data.repository.RuleSaveResult
import com.intentpay.ui.rules.MerchantRulesScreen
import com.intentpay.ui.rules.MerchantRulesViewModel
import com.intentpay.ui.theme.IntentPayTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Merchant rules against a real (in-memory) Room database, plus the screen that edits them. */
@RunWith(AndroidJUnit4::class)
class MerchantRulesTest {

    private companion object {
        /** Generous on purpose: the first database emission can be slow on a busy emulator. */
        const val WAIT_MS = 15_000L
    }

    @get:Rule
    val compose = createComposeRule()

    private lateinit var db: IntentPayDatabase
    private lateinit var memory: MerchantMemory
    private lateinit var repo: MerchantRuleRepository

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, IntentPayDatabase::class.java).allowMainThreadQueries().build()
        memory = MerchantMemory(db.merchantRuleDao())
        repo = MerchantRuleRepository(db.merchantRuleDao(), db.transactionDao(), memory)
    }

    @After
    fun tearDown() = db.close()

    private fun payment(merchant: String, category: String = "FOOD", income: Boolean = false, review: Boolean = false) =
        TransactionEntity(
            amount = 100.0, merchant = merchant, dateMillis = System.currentTimeMillis(), purpose = null,
            categoryName = category, upiRefId = null, autoDetected = true, isIncome = income, needsReview = review
        )

    private fun rule(pattern: String, category: String = "FOOD", used: Int = 3, byUser: Boolean = false) =
        MerchantRuleEntity(merchantPattern = pattern, categoryName = category, timesUsed = used, lastUsedMillis = 0L, createdByUser = byUser)

    @Test
    fun changingARuleRefilesPastExpensesAndKeepsOthersAlone() = runBlocking {
        val dao = db.transactionDao()
        db.merchantRuleDao().insertOrUpdate(rule("zomato"))
        val a = dao.insertTransaction(payment("Zomato", "UNCATEGORIZED", review = true))
        val b = dao.insertTransaction(payment("ZOMATO"))
        val income = dao.insertTransaction(payment("Zomato", income = true))
        val other = dao.insertTransaction(payment("Swiggy"))

        val result = repo.changeCategory("zomato", "SHOPPING", applyToPast = true)

        assertEquals(RuleSaveResult.Saved(2), result)
        assertEquals("SHOPPING", dao.getTransactionById(a)!!.categoryName)
        assertFalse("leaves Pending review", dao.getTransactionById(a)!!.needsReview)
        assertEquals("SHOPPING", dao.getTransactionById(b)!!.categoryName)
        assertEquals("income is untouched", "FOOD", dao.getTransactionById(income)!!.categoryName)
        assertEquals("FOOD", dao.getTransactionById(other)!!.categoryName)

        val saved = db.merchantRuleDao().findRule("zomato")!!
        assertEquals("SHOPPING", saved.categoryName)
        assertTrue("an edited rule counts as taught by the person", saved.createdByUser)
        assertEquals("SHOPPING", memory.resolve("Zomato"))
    }

    @Test
    fun changingARuleWithoutThePastOptionLeavesPaymentsAlone() = runBlocking {
        db.merchantRuleDao().insertOrUpdate(rule("zomato"))
        val id = db.transactionDao().insertTransaction(payment("Zomato"))

        assertEquals(RuleSaveResult.Saved(0), repo.changeCategory("zomato", "TRAVEL", applyToPast = false))

        assertEquals("FOOD", db.transactionDao().getTransactionById(id)!!.categoryName)
        assertEquals("TRAVEL", db.merchantRuleDao().findRule("zomato")!!.categoryName)
    }

    @Test
    fun uncategorizedIsNotAValidTarget() = runBlocking {
        db.merchantRuleDao().insertOrUpdate(rule("zomato"))
        assertTrue(repo.changeCategory("zomato", "UNCATEGORIZED", applyToPast = true) is RuleSaveResult.Invalid)
        assertTrue(repo.add("Zomato", "UNCATEGORIZED", applyToPast = false) is RuleSaveResult.Invalid)
        assertEquals("FOOD", db.merchantRuleDao().findRule("zomato")!!.categoryName)
    }

    @Test
    fun addingARuleValidatesTheNameAndTeachesTheMemory() = runBlocking {
        assertTrue(repo.add("   ", "FOOD", applyToPast = false) is RuleSaveResult.Invalid)
        assertTrue(repo.add("---", "FOOD", applyToPast = false) is RuleSaveResult.Invalid)

        val id = db.transactionDao().insertTransaction(payment("Chai Point", "UNCATEGORIZED", review = true))
        assertEquals(RuleSaveResult.Saved(1), repo.add("Chai Point", "FOOD", applyToPast = true))

        val saved = db.merchantRuleDao().findRule("chaipoint")!!
        assertEquals("FOOD", saved.categoryName)
        assertTrue(saved.createdByUser)
        assertEquals("FOOD", db.transactionDao().getTransactionById(id)!!.categoryName)
        assertEquals("FOOD", memory.resolve("chai-point"))
    }

    @Test
    fun addingAnExistingMerchantChangesItAndKeepsItsUsageHistory() = runBlocking {
        db.merchantRuleDao().insertOrUpdate(rule("uber", "FOOD", used = 9))

        assertEquals(RuleSaveResult.Saved(0), repo.add("UBER", "TRAVEL", applyToPast = false))

        val saved = db.merchantRuleDao().findRule("uber")!!
        assertEquals("TRAVEL", saved.categoryName)
        assertEquals(9, saved.timesUsed)
        assertEquals(1, db.merchantRuleDao().getAllRules().first().size)
    }

    @Test
    fun forgettingARuleKeepsPastPaymentsAndClearsTheMemory() = runBlocking {
        db.merchantRuleDao().insertOrUpdate(rule("zomato"))
        val id = db.transactionDao().insertTransaction(payment("Zomato"))
        assertEquals("FOOD", memory.resolve("Zomato"))

        repo.delete("zomato")

        assertNull(db.merchantRuleDao().findRule("zomato"))
        assertEquals("FOOD", db.transactionDao().getTransactionById(id)!!.categoryName)
        assertTrue(repo.rules.first().isEmpty())
    }

    @Test
    fun theRulesFlowCarriesNamesAndPaymentCounts() = runBlocking {
        db.merchantRuleDao().insertOrUpdate(rule("zomato", used = 5, byUser = true))
        db.transactionDao().insertTransaction(payment("Zomato"))
        db.transactionDao().insertTransaction(payment("Zomato"))
        db.transactionDao().insertTransaction(payment("Zomato", income = true))

        val item = repo.rules.first().single()
        assertEquals("Zomato", item.displayName)
        assertEquals(2, item.paymentCount)
        assertEquals(5, item.timesUsed)
        assertTrue(item.taughtByUser)
    }

    /** Waits for text to appear; on timeout the failure carries the whole UI tree so a flake can be diagnosed. */
    private fun awaitText(text: String) {
        try {
            compose.waitUntil(WAIT_MS) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        } catch (e: androidx.compose.ui.test.ComposeTimeoutException) {
            throw AssertionError("Never saw \"$text\". UI tree:\n" + compose.onRoot().printToString(), e)
        }
    }

    private fun show() {
        compose.setContent {
            IntentPayTheme { MerchantRulesScreen(viewModel = MerchantRulesViewModel(repo), onBack = {}) }
        }
    }

    @Test
    fun theScreenExplainsAnEmptyList() {
        show()
        awaitText("No merchants learned yet")
        compose.onNodeWithText("No merchants learned yet").assertIsDisplayed()
    }

    @Test
    fun theScreenEditsARuleAndReportsHowManyPaymentsMoved() {
        runBlocking {
            db.merchantRuleDao().insertOrUpdate(rule("zomato"))
            db.transactionDao().insertTransaction(payment("Zomato"))
            db.transactionDao().insertTransaction(payment("Zomato"))
        }
        show()
        awaitText("Zomato")

        compose.onNodeWithText("Zomato").performClick()
        compose.onNodeWithText("Also update 2 past payments").assertIsDisplayed()
        compose.onNodeWithText("Travel").performClick()
        compose.onNodeWithText("Save").performClick()

        awaitText("Rule saved. 2 past payments updated")
        compose.onNodeWithText("Rule saved. 2 past payments updated").assertIsDisplayed()
        assertEquals("TRAVEL", runBlocking { db.merchantRuleDao().findRule("zomato")!!.categoryName })
    }

    @Test
    fun theScreenAddsARuleAndRequiresACategory() {
        show()
        awaitText("No merchants learned yet")

        compose.onNodeWithText("Add rule").performClick()
        compose.onNodeWithText("Merchant name").performTextInput("Chai Point")
        compose.onNodeWithText("Shopping").performClick()
        compose.onNodeWithText("Save").performClick()

        // Rules store only the normalised key, so with no payment yet the name is the tidied key.
        awaitText("Chaipoint")
        compose.onNodeWithText("Chaipoint").assertIsDisplayed()
        assertEquals("SHOPPING", runBlocking { db.merchantRuleDao().findRule("chaipoint")!!.categoryName })
    }

    @Test
    fun theScreenForgetsARuleAfterConfirming() {
        runBlocking { db.merchantRuleDao().insertOrUpdate(rule("zomato")) }
        show()
        awaitText("Zomato")

        compose.onNodeWithText("Zomato").performClick()
        compose.onNodeWithText("Forget").performClick()
        compose.onNodeWithText("Forget Zomato?").assertIsDisplayed()
        compose.onNodeWithText("Forget").performClick()

        awaitText("No merchants learned yet")
        assertNull(runBlocking { db.merchantRuleDao().findRule("zomato") })
    }
}
