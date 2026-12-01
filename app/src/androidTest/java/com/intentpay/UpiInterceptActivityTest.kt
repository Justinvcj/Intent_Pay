package com.intentpay

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.intentpay.ui.intercept.UpiInterceptActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The payment-detected dialog is not exported, so it can only be exercised from inside the app's
 * own process. These tests launch it the way the accessibility service does and check both what
 * is drawn and what ends up in the database.
 */
@RunWith(AndroidJUnit4::class)
class UpiInterceptActivityTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val app = context as IntentPayApplication

    private fun launch(amount: String, payee: String): ActivityScenario<UpiInterceptActivity> {
        val intent = Intent(context, UpiInterceptActivity::class.java)
            .putExtra("AMOUNT", amount)
            .putExtra("PAYEE", payee)
        return ActivityScenario.launch(intent)
    }

    private fun saved(payee: String) = runBlocking {
        // The write happens on an IO coroutine after the dialog closes; poll briefly.
        repeat(40) {
            val hit = app.transactionRepository.allTransactions.first().firstOrNull { it.merchant == payee }
            if (hit != null) return@runBlocking hit
            kotlinx.coroutines.delay(100)
        }
        null
    }

    @Test
    fun showsAmountAndPayee() {
        launch("349.00", "Chai Point Test").use {
            compose.onNodeWithText("Payment detected").assertIsDisplayed()
            compose.onNodeWithText("₹349.00").assertIsDisplayed()
            compose.onNodeWithText("to Chai Point Test").assertIsDisplayed()
        }
    }

    @Test
    fun saveStoresTheTransactionWithThePurpose() {
        val payee = "Intercept Save Test"
        launch("120.50", payee).use {
            compose.onNodeWithText("What was this for").performTextInput("Tea and snacks")
            compose.onNodeWithText("Save").performClick()
        }
        val tx = saved(payee)
        assertNotNull("transaction was not saved", tx)
        assertEquals(120.50, tx!!.amount, 0.001)
        assertEquals("Tea and snacks", tx.purpose)
        assertTrue(tx.autoDetected)
        assertEquals("UPI_INTERCEPT", tx.source)
    }

    @Test
    fun laterFlagsTheTransactionForReview() {
        val payee = "Intercept Later Test"
        launch("75.00", payee).use {
            compose.onNodeWithText("Later").performClick()
        }
        val tx = saved(payee)
        assertNotNull("transaction was not saved", tx)
        assertTrue(tx!!.needsReview)
    }
}
