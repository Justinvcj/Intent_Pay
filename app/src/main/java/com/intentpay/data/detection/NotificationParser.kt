package com.intentpay.data.detection

import android.os.Bundle
import android.util.Log
import com.intentpay.BuildConfig

object NotificationParser {
    data class ParsedNotification(
        val amount: Double,
        val merchant: String?,
        val isIncome: Boolean,
        val sourceApp: String // e.g., "GPay", "PhonePe", "Paytm"
    )

    private const val TAG = "NotificationParser"

    /** Reads the expanded-style extras too, used only when title + text carry no amount. */
    fun parse(title: String, text: String, packageName: String, extras: Bundle?): ParsedNotification? {
        val primary = parse(title, text, packageName)
        if (primary != null || extras == null) return primary
        return parseWithExtraText(
            title = title,
            text = text,
            packageName = packageName,
            bigText = extras.getCharSequence("android.bigText")?.toString(),
            summaryText = extras.getCharSequence("android.summaryText")?.toString(),
            textLines = extras.getCharSequenceArray("android.textLines")?.map { it.toString() }
        )
    }

    /** Retries with the expanded notification text when the collapsed title and text had no amount. */
    internal fun parseWithExtraText(
        title: String,
        text: String,
        packageName: String,
        bigText: String?,
        summaryText: String?,
        textLines: List<String>?
    ): ParsedNotification? {
        val sourceApp = sourceAppFor(packageName)
        val primary = parseBody("$title $text", sourceApp)
        if (primary != null) return primary
        val extra = listOfNotNull(bigText, summaryText, textLines?.joinToString(" ")).joinToString(" ")
        if (extra.isBlank()) return null
        return parseBody("$title $text $extra", sourceApp)
    }

    private fun sourceAppFor(packageName: String): String = when (packageName) {
        "com.google.android.apps.nbu.paisa.user" -> "GPay"
        "com.phonepe.app" -> "PhonePe"
        "net.one97.paytm" -> "Paytm"
        "in.org.npci.upiapp" -> "BHIM"
        else -> "Unknown UPI"
    }

    fun parse(title: String, text: String, packageName: String): ParsedNotification? {
        val combinedText = "$title $text".lowercase()
        if (BuildConfig.DEBUG) Log.d(TAG, "Parsing notification from $packageName: $combinedText")

        val sourceApp = sourceAppFor(packageName)

        val parsed = parseBody(combinedText, sourceApp)
        if (parsed == null && BuildConfig.DEBUG) Log.d(TAG, "Notification is not a parseable debit/credit.")
        return parsed
    }

    /** Pure parsing of an already-combined notification body; no Android dependencies. */
    internal fun parseBody(body: String, sourceApp: String = "Unknown UPI"): ParsedNotification? {
        val combinedText = body.lowercase()
        val isDebit = combinedText.contains("paid") || combinedText.contains("sent") || combinedText.contains("debited")
        val isCredit = combinedText.contains("received") || combinedText.contains("credited")

        if (!isDebit && !isCredit) return null

        val isIncome = isCredit && !isDebit

        // Regex for amount: ₹50.00, Rs. 50, INR 50
        val amountRegex = Regex("(?i)(?:₹|rs\\.?|inr)\\s*([\\d,]+\\.?\\d*)")
        val amountMatch = amountRegex.find(combinedText)
        val amountStr = amountMatch?.groupValues?.get(1)?.replace(",", "") ?: return null
        val amount = amountStr.toDoubleOrNull() ?: return null

        // Extrapolate merchant
        var merchant: String? = null
        val toMatch = Regex("(?i)(?:to|from)\\s+([a-zA-Z0-9@.-]+(?:\\s+[a-zA-Z0-9@.-]+){0,2})").find(combinedText)
        if (toMatch != null) {
            merchant = toMatch.groupValues[1]
        } else {
            val paidMatch = Regex("(?i)paid to\\s+([^\\n\\.,]+)").find(combinedText)
            if (paidMatch != null) {
                merchant = paidMatch.groupValues[1]
            }
        }

        // Clean up merchant name slightly
        merchant = merchant?.trim()?.removeSuffix("successful")?.removeSuffix("successfully")?.trim()

        return ParsedNotification(amount, merchant, isIncome, sourceApp)
    }
}
