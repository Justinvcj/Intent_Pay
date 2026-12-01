package com.intentpay.data.local

/**
 * The few columns of a payment needed to link it to a merchant rule. A light projection, so listing
 * rules does not have to load every payment's full row.
 */
data class MerchantProbe(
    val id: Long,
    val merchant: String?,
    val normalizedMerchant: String?,
    val isIncome: Boolean,
    val dateMillis: Long
)
