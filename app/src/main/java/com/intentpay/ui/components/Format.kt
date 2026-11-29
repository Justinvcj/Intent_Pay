package com.intentpay.ui.components

import java.text.NumberFormat
import java.util.Locale

private val inr: NumberFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
    minimumFractionDigits = 2
    maximumFractionDigits = 2
}

/** The single money format used across the app, e.g. ₹1,24,860.40. */
fun formatInr(value: Double): String = inr.format(value)

/**
 * SMS parsers hand back merchants in capitals (BIGBASKET). Show those in title case;
 * names that already carry mixed case are left exactly as stored.
 */
fun displayMerchant(raw: String?): String {
    val name = raw?.trim().orEmpty()
    if (name.isEmpty()) return "Unknown"
    if (name != name.uppercase()) return name
    return name.lowercase().split(' ').joinToString(" ") { word ->
        word.replaceFirstChar { it.uppercase() }
    }
}
