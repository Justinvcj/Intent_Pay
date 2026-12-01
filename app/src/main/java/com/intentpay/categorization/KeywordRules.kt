package com.intentpay.categorization

import com.intentpay.domain.models.Category

/**
 * Built-in hints for the first guess at a merchant's category.
 *
 * Two kinds of keyword, because short common words match inside unrelated names:
 * - [substring] keywords are distinctive enough to match anywhere in the merchant ("zomato" in
 *   "zomatoltd" or "zomato@ybl").
 * - [wholeWord] keywords must be a complete word of the merchant ("vi" matches "Vi Postpaid" but not
 *   "Vivek Traders", "rent" matches "Rent" but not "Rentsetu", "gas" matches "Indane Gas" but not "Seagas").
 */
object KeywordRules {

    private class Rule(
        val category: Category,
        val substring: List<String>,
        val wholeWord: List<String> = emptyList()
    )

    private val RULES = listOf(
        Rule(
            Category.FOOD,
            substring = listOf(
                "zomato", "swiggy", "dominos", "pizza", "burger", "food", "restaurant", "bakery",
                "kitchen", "biryani", "mcdonalds", "kfc", "starbucks", "chai", "cafe"
            )
        ),
        Rule(
            Category.TRAVEL,
            substring = listOf(
                "uber", "olacabs", "rapido", "irctc", "redbus", "petrol", "diesel", "fuel", "parking",
                "makemytrip", "goibibo", "cleartrip"
            ),
            wholeWord = listOf("ola", "metro", "toll")
        ),
        Rule(
            Category.BILLS,
            substring = listOf(
                "jio", "airtel", "bsnl", "broadband", "electricity", "insurance"
            ),
            wholeWord = listOf("vi", "wifi", "water", "gas", "rent", "emi", "loan")
        ),
        Rule(
            Category.SHOPPING,
            substring = listOf("amazon", "flipkart", "myntra", "ajio", "nykaa", "meesho", "shopping"),
            wholeWord = listOf("mall")
        ),
        Rule(
            Category.ENTERTAINMENT,
            substring = listOf("netflix", "hotstar", "spotify", "youtube", "movie", "cinema", "pvr", "inox"),
            wholeWord = listOf("prime", "game")
        ),
        Rule(
            Category.HEALTH,
            substring = listOf(
                "apollo", "pharmeasy", "1mg", "netmeds", "hospital", "doctor", "clinic", "medical",
                "diagnostic"
            ),
            wholeWord = listOf("lab")
        ),
        Rule(
            Category.STUDY,
            substring = listOf("udemy", "coursera", "library", "tuition", "college", "school", "coaching"),
            wholeWord = listOf("book", "exam")
        ),
        Rule(
            Category.LUXURY,
            substring = listOf("salon", "parlour", "grooming", "luxury", "jewel", "perfume"),
            wholeWord = listOf("gym", "spa", "watch")
        )
    )

    /** [merchant] may be raw ("Vi Postpaid", "zomato@ybl") or already normalised ("uberindia"). */
    fun match(merchant: String): Category? {
        val tokens = merchant.lowercase().split(NON_ALNUM).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return null
        val joined = tokens.joinToString("")
        for (rule in RULES) {
            if (rule.substring.any { joined.contains(it) }) return rule.category
            if (rule.wholeWord.any { it in tokens }) return rule.category
        }
        return null
    }

    private val NON_ALNUM = Regex("[^a-z0-9]+")
}
