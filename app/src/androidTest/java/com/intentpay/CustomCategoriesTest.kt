package com.intentpay

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.intentpay.data.alerts.AlertState
import com.intentpay.data.local.DataStoreManager
import com.intentpay.data.local.IntentPayDatabase
import com.intentpay.data.local.MerchantRuleEntity
import com.intentpay.data.local.TransactionEntity
import com.intentpay.data.repository.CategoryRepository
import com.intentpay.data.repository.CategorySaveResult
import com.intentpay.domain.models.CategoryKeys
import com.intentpay.ui.categories.CategoriesScreen
import com.intentpay.ui.categories.CategoriesViewModel
import com.intentpay.ui.theme.IntentPayTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Custom categories against a real (in-memory) Room database, plus the screen that manages them. */
@RunWith(AndroidJUnit4::class)
class CustomCategoriesTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var db: IntentPayDatabase
    private lateinit var repo: CategoryRepository
    private var rulesChanged = 0

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, IntentPayDatabase::class.java).allowMainThreadQueries().build()
        repo = CategoryRepository(db.customCategoryDao(), db.transactionDao(), db.merchantRuleDao()) { rulesChanged++ }
    }

    @After
    fun tearDown() = db.close()

    private fun tx(category: String, income: Boolean = false, review: Boolean = false) = TransactionEntity(
        amount = 100.0, merchant = "Shop", dateMillis = System.currentTimeMillis(), purpose = null,
        categoryName = category, upiRefId = null, autoDetected = true, isIncome = income, needsReview = review
    )

    @Test
    fun addListRenameAndRejectDuplicates() = runBlocking {
        val saved = repo.add("  Pet   care ", 0xFF8FB07A) as CategorySaveResult.Saved
        assertEquals(listOf("Pet care"), repo.customCategories.first().map { it.name })

        assertTrue(repo.add("pet CARE", 0xFF5FA8A0) is CategorySaveResult.Invalid)
        assertTrue(repo.add("Food", 0xFF5FA8A0) is CategorySaveResult.Invalid)
        assertTrue(repo.add("", 0xFF5FA8A0) is CategorySaveResult.Invalid)

        // Keeping its own name while changing the colour is fine; stealing another's name is not.
        assertTrue(repo.update(saved.id, "Pet care", 0xFF6F9BC7) is CategorySaveResult.Saved)
        repo.add("Gifts", 0xFFB98BC0)
        assertTrue(repo.update(saved.id, "gifts", 0xFF6F9BC7) is CategorySaveResult.Invalid)

        val catalog = repo.catalog.first()
        assertEquals("Pet care", catalog.label(CategoryKeys.custom(saved.id)))
        assertTrue(catalog.selectable.map { it.displayName }.containsAll(listOf("Pet care", "Gifts")))
    }

    @Test
    fun deletingMovesPaymentsBackAndForgetsMerchants() = runBlocking {
        val id = (repo.add("Pets", 0xFF8FB07A) as CategorySaveResult.Saved).id
        val key = CategoryKeys.custom(id)
        val txDao = db.transactionDao()
        val expenseId = txDao.insertTransaction(tx(key))
        val incomeId = txDao.insertTransaction(tx(key, income = true))
        val otherId = txDao.insertTransaction(tx("FOOD"))
        db.merchantRuleDao().insertOrUpdate(
            MerchantRuleEntity(merchantPattern = "petshop", categoryName = key, lastUsedMillis = 0L, createdByUser = true)
        )
        db.merchantRuleDao().insertOrUpdate(
            MerchantRuleEntity(merchantPattern = "zomato", categoryName = "FOOD", lastUsedMillis = 0L, createdByUser = true)
        )
        assertEquals(2, repo.paymentCount(id))

        repo.delete(id)

        val expense = txDao.getTransactionById(expenseId)!!
        assertEquals("UNCATEGORIZED", expense.categoryName)
        assertTrue("expense returns to Pending review", expense.needsReview)
        val income = txDao.getTransactionById(incomeId)!!
        assertEquals("UNCATEGORIZED", income.categoryName)
        assertEquals("income is never flagged", false, income.needsReview)
        assertEquals("FOOD", txDao.getTransactionById(otherId)!!.categoryName)

        assertNull(db.merchantRuleDao().findRule("petshop"))
        assertEquals("FOOD", db.merchantRuleDao().findRule("zomato")?.categoryName)
        assertTrue(repo.customCategories.first().isEmpty())
        assertEquals(1, rulesChanged)
    }

    @Test
    fun alertStateSurvivesAWriteAndRead() = runBlocking {
        val store = DataStoreManager(ApplicationProvider.getApplicationContext())
        val state = AlertState(month = "2026-12", monthLevel = 80, day = "2026-12-01", dailyAlerted = true)
        store.setAlertState(state)
        assertEquals(state, store.getAlertState())
        store.setAlertState(AlertState())
        assertEquals(AlertState(), store.getAlertState())
    }

    @Test
    fun screenAddsACategoryAndShowsAnErrorForADuplicate() {
        compose.setContent {
            IntentPayTheme { CategoriesScreen(viewModel = CategoriesViewModel(repo), onBack = {}) }
        }

        compose.onNodeWithText("No custom categories yet.").assertIsDisplayed()

        compose.onNodeWithText("Add category").performClick()
        compose.onNodeWithText("New category").assertIsDisplayed()
        compose.onNodeWithText("Name").performTextInput("Pets")
        compose.onNodeWithText("Save").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Pets").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Pets").assertIsDisplayed()

        compose.onNodeWithText("Add category").performClick()
        compose.onNodeWithText("Name").performTextInput("food")
        compose.onNodeWithText("Save").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("That name is already used").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("That name is already used").assertIsDisplayed()
    }
}
