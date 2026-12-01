package com.intentpay

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.intentpay.data.local.IntentPayDatabase
import com.intentpay.data.local.TransactionEntity
import com.intentpay.data.repository.TransactionRepository
import com.intentpay.ui.insights.InsightsScreen
import com.intentpay.ui.insights.InsightsViewModel
import com.intentpay.ui.theme.IntentPayTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** The Insights screen against a real (in-memory) database. Dates are relative to today so the test never goes stale. */
@RunWith(AndroidJUnit4::class)
class InsightsScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var db: IntentPayDatabase
    private lateinit var repo: TransactionRepository

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, IntentPayDatabase::class.java).allowMainThreadQueries().build()
        repo = TransactionRepository(db.transactionDao(), db.budgetDao())
    }

    @After
    fun tearDown() = db.close()

    private fun millisDaysAgo(days: Long): Long =
        LocalDate.now().minusDays(days).atTime(LocalTime.NOON).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun payment(daysAgo: Long, amount: Double, merchant: String, reason: String? = null, income: Boolean = false) =
        TransactionEntity(
            amount = amount, merchant = merchant, normalizedMerchant = merchant.lowercase(),
            dateMillis = millisDaysAgo(daysAgo), purpose = reason, categoryName = "FOOD",
            upiRefId = null, autoDetected = true, isIncome = income
        )

    private fun show() {
        compose.setContent { IntentPayTheme { InsightsScreen(InsightsViewModel(repo)) } }
    }

    @Test
    fun withoutPaymentsItExplainsWhatWillAppear() {
        show()
        compose.onNodeWithText("Insights").assertIsDisplayed()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Not enough yet").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Not enough yet").assertIsDisplayed()
    }

    @Test
    fun withPaymentsItShowsTheSectionsAndRealFigures() {
        runBlocking {
            repo.insertTransaction(payment(0, 450.0, "Swiggy", reason = "Dinner"))
            repo.insertTransaction(payment(2, 1_200.0, "Croma"))
            repo.insertTransaction(payment(10, 300.0, "Swiggy"))
            repo.insertTransaction(payment(40, 800.0, "Uber"))
        }
        show()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Compared with before").fetchSemanticsNodes().isNotEmpty() }

        compose.onNodeWithText("Compared with before").assertIsDisplayed()
        compose.onNodeWithText("Last 7 days").assertIsDisplayed()
        compose.onNodeWithText("By day of the week").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Top merchants this month").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Your habits").performScrollTo().assertIsDisplayed()
        // Last 7 days = 450 + 1,200, shown in the Indian format.
        compose.onNodeWithText("₹1,650.00").assertIsDisplayed()
    }

    @Test
    fun theHabitsRowsCountReasonsAndDetectedPayments() {
        runBlocking {
            repo.insertTransaction(payment(0, 100.0, "A", reason = "Lunch"))
            repo.insertTransaction(payment(0, 100.0, "B"))
            repo.insertTransaction(payment(0, 100.0, "C"))
        }
        show()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Your habits").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Reasons noted").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("1 of 3").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("3 of 3").performScrollTo().assertIsDisplayed()
    }
}
