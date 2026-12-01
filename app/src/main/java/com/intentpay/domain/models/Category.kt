package com.intentpay.domain.models

// Muted hues that stay distinct in the spending ring and never compete with the periwinkle accent.
enum class Category(
    val displayName: String,
    val colorHex: Long
) {
    FOOD("Food", 0xFFD19A94),
    TRAVEL("Travel", 0xFF75A6BD),
    BILLS("Bills", 0xFFC6A77B),
    STUDY("Study", 0xFF879BBB),
    SHOPPING("Shopping", 0xFF9AAAFA),
    ENTERTAINMENT("Entertainment", 0xFFB3A3CF),
    HEALTH("Health", 0xFF9CA9A5),
    LUXURY("Luxury", 0xFFC59BB2),
    TRANSFER("Transfer", 0xFF8193A2),
    OTHER("Other", 0xFFA8A9AE),
    UNCATEGORIZED("Uncategorized", 0xFF636366)
}
