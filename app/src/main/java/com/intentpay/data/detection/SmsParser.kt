package com.intentpay.data.detection

/**
 * Reads UPI payment SMS from Indian banks. Covers the common shapes:
 *  - HDFC:  "Rs.450.00 debited from a/c **1234 on 01-12-26 to VPA zomato@ybl (UPI Ref No 123456789012)"
 *  - HDFC:  "Sent Rs.450.00 From HDFC Bank A/C *1234 To ZOMATO On 01/12/26 Ref 123456789012"
 *  - SBI:   "A/C X1234 debited by 450.0 on date 01Dec26 trf to ZOMATO Refno 123456789012"
 *  - ICICI: "Acct XX123 debited for Rs 450.00 on 01-Dec-26; ZOMATO credited. UPI:123456789012"
 *  - Credits: "Rs.5000.00 credited to your A/c XX1234 by SALARY ACME CORP"
 * Anything that is not clearly a payment (one-time passwords, offers) returns null.
 */
object SmsParser {
    data class ParsedSms(val amount: Double, val merchant: String?, val upiRef: String?, val isIncome: Boolean = false)

    /** Rs., Rs, INR or the rupee sign followed by a number. */
    private val CURRENCY_AMOUNT = Regex("(?i)(?:₹|rs\\.?|inr)\\s*([\\d,]+\\.?\\d*)")

    /** SBI style, no currency marker: "debited by 450.0". */
    private val BARE_AMOUNT = Regex("(?i)(?:debited|credited)\\s+(?:by|for|with)\\s+([\\d,]+\\.?\\d*)")

    /** A 12-digit reference after "UPI", "Ref", "Ref No", "Refno", "Txn" or "UTR". */
    private val REFERENCE = Regex("(?i)(?:upi|ref|refno|txn|utr)[\\s:.#/-]*(?:ref|no|id)?[\\s:.#/-]*(?<!\\d)(\\d{12})(?!\\d)")

    private const val MERCHANT_END =
        "(?=\\s+(?:on|at|for|via|through|using|ref|refno)\\b|\\s+\\(|[.,;](?:\\s|$)|\\s*$)"

    private val TO_MERCHANT = Regex("(?im)\\bto\\s+([A-Za-z0-9@.&'\\- ]{1,64}?)$MERCHANT_END")
    private val PAID_TO_MERCHANT = Regex("(?i)paid to\\s+([^\\n\\.,]+)")
    private val SENDER = Regex("(?im)\\b(?:from|by)\\s+(?:VPA\\s+)?([A-Za-z0-9@.&'\\- ]{1,64}?)$MERCHANT_END")

    /** ICICI style: "...; ZOMATO credited." */
    private val NAMED_BEFORE_CREDITED = Regex("(?i);\\s*([A-Za-z0-9@.&'\\- ]{1,64}?)\\s+credited")

    private val LEADING_VPA = Regex("(?i)^vpa\\s+")

    fun parseUpiMessage(messageBody: String): ParsedSms? {
        val lowerMsg = messageBody.lowercase()
        // Broad checks to avoid parsing irrelevant SMS
        val isDebit = lowerMsg.contains("debited") || lowerMsg.contains("sent") || lowerMsg.contains("paid")
        val isCredit = lowerMsg.contains("credited") || lowerMsg.contains("received") || lowerMsg.contains("added")

        if (!isDebit && !isCredit) return null

        val isIncome = isCredit && !isDebit

        val amountStr = (CURRENCY_AMOUNT.find(lowerMsg) ?: BARE_AMOUNT.find(lowerMsg))
            ?.groupValues?.get(1)?.replace(",", "") ?: return null
        val amount = amountStr.toDoubleOrNull() ?: return null

        val upiRef = REFERENCE.find(messageBody)?.groupValues?.get(1)

        var merchant: String? = TO_MERCHANT.find(messageBody)?.groupValues?.get(1)
            ?: PAID_TO_MERCHANT.find(messageBody)?.groupValues?.get(1)
        if (merchant == null && isIncome) {
            // Credits name the sender: "credited ... by SALARY ACME CORP", "received from RAHUL".
            merchant = SENDER.find(messageBody)?.groupValues?.get(1)
        }
        if (merchant == null && !isIncome) {
            merchant = NAMED_BEFORE_CREDITED.find(messageBody)?.groupValues?.get(1)
        }

        merchant = merchant?.trim()
            ?.replace(LEADING_VPA, "") // banks write "to VPA name@bank"
            ?.trimEnd('.', ',', '-', ';', ' ')
            ?.takeIf { it.isNotEmpty() }

        return ParsedSms(amount, merchant, upiRef, isIncome)
    }
}
