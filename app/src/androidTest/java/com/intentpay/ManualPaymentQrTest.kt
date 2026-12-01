package com.intentpay

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.intentpay.ui.manualpayment.ManualPaymentScreen
import com.intentpay.ui.manualpayment.ManualPaymentViewModel
import com.intentpay.ui.theme.IntentPayTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The emulator cannot decode a real QR image, so these feed the scanner's result string straight
 * into the Add payment screen, which is exactly what the scanner screen does after a successful scan.
 */
@RunWith(AndroidJUnit4::class)
class ManualPaymentQrTest {

    @get:Rule
    val compose = createComposeRule()

    private val app = ApplicationProvider.getApplicationContext<IntentPayApplication>()

    private fun show(qr: String?) {
        var result by mutableStateOf(qr)
        compose.setContent {
            IntentPayTheme {
                ManualPaymentScreen(
                    viewModel = ManualPaymentViewModel(app.transactionRepository),
                    qrResult = result,
                    onClearQrResult = { result = null },
                    onNavigateToScanner = {},
                    onBack = {}
                )
            }
        }
    }

    @Test
    fun upiQrFillsTheForm() {
        show("upi://pay?pa=chaipoint@ybl&pn=Chai%20Point&am=40.00&cu=INR")
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTextCount("chaipoint@ybl") > 0
        }
        compose.onNodeWithText("Chai Point").assertIsDisplayed()
        compose.onNodeWithText("40.00").assertIsDisplayed()
    }

    @Test
    fun nonUpiQrIsRejectedWithAMessage() {
        show("https://example.com/not-a-payment")
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTextCount("That is not a UPI QR code") > 0
        }
        compose.onNodeWithText("That is not a UPI QR code").assertIsDisplayed()
    }

    @Test
    fun upiQrWithoutAPayeeIsRejected() {
        show("upi://pay?am=10")
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTextCount("That is not a UPI QR code") > 0
        }
    }

    @Test
    fun typingIntoTheFormWorks() {
        show(null)
        compose.onNodeWithText("Merchant").performTextInput("Corner Cafe")
        compose.onNodeWithText("Corner Cafe").assertIsDisplayed()
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTextCount(text: String): Int =
        onAllNodesWithText(text).fetchSemanticsNodes().size
}
