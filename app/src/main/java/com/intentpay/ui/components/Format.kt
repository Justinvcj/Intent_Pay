package com.intentpay.ui.components

import java.util.Locale
import kotlin.math.abs

/**
 * The single money format used across the app, e.g. ₹1,24,860.40.
 * Indian digit grouping (last three digits, then pairs) is done here instead of
 * through NumberFormat so it is identical on every device and in unit tests.
 */
fun formatInr(value: Double): String {
    val fixed = String.format(Locale.US, "%.2f", abs(value))
    val whole = fixed.substringBefore('.')
    val fraction = fixed.substringAfter('.')
    val grouped = if (whole.length <= 3) {
        whole
    } else {
        val head = whole.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
        "$head,${whole.takeLast(3)}"
    }
    val sign = if (value < 0 && fixed != "0.00") "-" else ""
    return "$sign₹$grouped.$fraction"
}

/**
 * Merchants come from SMS as capitals (BIGBASKET), from notifications in lower case (swiggy)
 * or as raw UPI handles (zomato@ybl). Show handles by their name part and title-case anything
 * that is all capitals or all lower case; names that already carry mixed case are left as stored.
 */
fun displayMerchant(raw: String?): String {
    val name = raw?.trim().orEmpty()
    if (name.isEmpty()) return "Unknown"
    val handleName = if ('@' in name) name.substringBefore('@').takeIf { it.isNotBlank() } else null
    val base = handleName ?: name
    val needsCase = base == base.uppercase() || base == base.lowercase()
    if (!needsCase) return base
    return base.lowercase().split(' ').joinToString(" ") { word ->
        word.replaceFirstChar { it.uppercase() }
    }
}
