package com.intentpay.data.detection

/**
 * Decides, from the text a UPI app shows, whether a payment actually went through.
 *
 * The accessibility service feeds it every short text it sees while a UPI app is in front and asks
 * for a [Capture] when the person leaves the app. A capture is only returned when a success message
 * was seen and no later failure or cancel message cancelled it, so backing out of a payment, or
 * opening the app only to check a balance, no longer raises the "payment detected" dialog.
 *
 * Pure Kotlin so it can be unit tested without Android.
 */
class PaymentScreenTracker {

    data class Capture(val amount: String, val payee: String?)

    private var amount: String? = null
    private var payee: String? = null
    private var succeeded = false

    fun onText(raw: String) {
        val text = raw.trim()
        if (text.isEmpty()) return
        val lower = text.lowercase()

        // Failure wording first: "unsuccessful" contains "successful".
        if (FAILURE_WORDS.any { lower.contains(it) }) {
            succeeded = false
            return
        }
        if (SUCCESS_WORDS.any { lower.contains(it) }) {
            succeeded = true
        }

        if (text.contains('₹') && text.length < MAX_AMOUNT_TEXT) {
            val digits = text.filter { it.isDigit() || it == '.' }
            // Once success is shown, keep the amount already captured: later rupee text on the
            // result screen is usually a cashback or reward banner, not the payment.
            if (digits.isNotBlank() && digits != "." && (!succeeded || amount == null)) {
                amount = digits
            }
        }

        // The payee is read the same way before and after success.
        if (lower.startsWith("paying ")) {
            payee = text.substring("paying ".length).trim()
        } else if (lower.startsWith("to ")) {
            payee = text.substring("to ".length).trim()
        } else if (lower.startsWith("paid to ")) {
            payee = text.substring("paid to ".length).trim()
        }
    }

    /** Called when the person leaves the UPI app. Returns the payment only if it succeeded. */
    fun onLeftApp(): Capture? {
        val capture = amount?.takeIf { succeeded }?.let { Capture(it, payee?.takeIf { p -> p.isNotBlank() }) }
        reset()
        return capture
    }

    fun reset() {
        amount = null
        payee = null
        succeeded = false
    }

    private companion object {
        const val MAX_AMOUNT_TEXT = 15

        val SUCCESS_WORDS = listOf(
            "payment successful", "paid successfully", "payment done", "payment completed",
            "transaction successful", "transaction completed", "money sent", "sent successfully",
            "payment success"
        )

        val FAILURE_WORDS = listOf(
            "unsuccessful", "payment failed", "transaction failed", "failed", "declined",
            "cancelled", "canceled", "payment cancelled", "timed out", "could not complete"
        )
    }
}
