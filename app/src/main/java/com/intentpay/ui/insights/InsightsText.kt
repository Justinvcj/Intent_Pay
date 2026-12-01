package com.intentpay.ui.insights

import kotlin.math.abs
import kotlin.math.roundToInt

/** A short sentence comparing two figures, with which way it moved so the screen can colour it. */
data class Comparison(val text: String, val direction: Int) // +1 more, -1 less, 0 about the same

object InsightsText {

    /**
     * "12% more than the 7 days before". [against] completes the sentence. Returns null when there is
     * nothing to compare against ([percent] is null).
     */
    fun comparison(percent: Double?, against: String): Comparison? {
        if (percent == null) return null
        val rounded = abs(percent).roundToInt()
        return when {
            rounded < 1 -> Comparison("About the same as $against", 0)
            percent > 0 -> Comparison("$rounded% more than $against", 1)
            else -> Comparison("$rounded% less than $against", -1)
        }
    }

    /** "7 of 10". The row's subtitle says what is being counted. */
    fun ratio(part: Int, total: Int): String = "$part of $total"

    fun paymentCount(count: Int): String = "$count ${if (count == 1) "payment" else "payments"}"

    /** "+₹1,200.00" / "−₹600.00" given an already formatted absolute amount. */
    fun signed(delta: Double, formattedAbsolute: String): String = when {
        delta > 0 -> "+$formattedAbsolute"
        delta < 0 -> "−$formattedAbsolute"
        else -> formattedAbsolute
    }
}
