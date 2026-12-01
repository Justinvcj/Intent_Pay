package com.intentpay.domain.models

/**
 * A category a payment can be filed under: either one of the built-ins in [Category] or one the
 * person created. Payments and merchant rules store the [key], so renaming a custom category only
 * changes how it is shown.
 */
data class CategoryItem(
    val key: String,
    val displayName: String,
    val colorHex: Long,
    val builtIn: Boolean
)

fun Category.toItem() = CategoryItem(key = name, displayName = displayName, colorHex = colorHex, builtIn = true)

object CategoryKeys {
    const val CUSTOM_PREFIX = "CUSTOM_"

    val UNCATEGORIZED: String = Category.UNCATEGORIZED.name

    fun custom(id: Long): String = "$CUSTOM_PREFIX$id"

    fun isCustom(key: String): Boolean = key.startsWith(CUSTOM_PREFIX)

    /** True for any key this app can interpret: a built-in name or a custom-category key. */
    fun isKnownShape(key: String): Boolean = isCustom(key) || Category.values().any { it.name == key }
}

/** Everything needed to turn a stored category key into a label or a colour, and to list the choices. */
class CategoryCatalog(val customItems: List<CategoryItem>) {

    private val byKey: Map<String, CategoryItem> =
        (Category.values().map { it.toItem() } + customItems).associateBy { it.key }

    /** What a person can pick: the built-ins (without Uncategorized), then their own. */
    val selectable: List<CategoryItem> =
        Category.values().filter { it != Category.UNCATEGORIZED }.map { it.toItem() } + customItems

    fun find(key: String): CategoryItem? = byKey[key]

    fun label(key: String): String = byKey[key]?.displayName ?: fallbackLabel(key)

    fun color(key: String): Long = byKey[key]?.colorHex ?: Category.OTHER.colorHex

    private fun fallbackLabel(key: String): String =
        if (CategoryKeys.isCustom(key)) "Other" else key.lowercase().replaceFirstChar { it.uppercase() }

    companion object {
        val BuiltInOnly = CategoryCatalog(emptyList())
    }
}

/** Validation for custom category names. Pure, so it can be unit tested. */
object CategoryNameRules {
    const val MAX_LENGTH = 24

    /** Trims and collapses runs of spaces. */
    fun clean(raw: String): String = raw.trim().split(' ').filter { it.isNotEmpty() }.joinToString(" ")

    /**
     * Returns an error message for the person, or null when [raw] is acceptable.
     * [takenNames] are the other custom names (the one being edited excluded); built-in names are
     * always taken.
     */
    fun validate(raw: String, takenNames: List<String>): String? {
        val name = clean(raw)
        if (name.isEmpty()) return "Enter a name"
        if (name.length > MAX_LENGTH) return "Use $MAX_LENGTH characters or fewer"
        val builtInNames = Category.values().map { it.displayName }
        if ((builtInNames + takenNames).any { it.equals(name, ignoreCase = true) }) return "That name is already used"
        return null
    }
}

/** Muted swatches for custom categories; they sit alongside the built-in category colours. */
object CategoryColors {
    val swatches: List<Long> = listOf(
        0xFFD08C60, 0xFFCDB35E, 0xFF8FB07A, 0xFF5FA8A0, 0xFF6F9BC7,
        0xFF8B86C9, 0xFFB98BC0, 0xFFC4788F, 0xFFA3896F, 0xFF8A9199
    )
}
