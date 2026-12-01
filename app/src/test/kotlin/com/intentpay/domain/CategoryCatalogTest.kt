package com.intentpay.domain

import com.intentpay.domain.models.Category
import com.intentpay.domain.models.CategoryCatalog
import com.intentpay.domain.models.CategoryItem
import com.intentpay.domain.models.CategoryKeys
import com.intentpay.domain.models.CategoryNameRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryCatalogTest {

    private val pets = CategoryItem(CategoryKeys.custom(3), "Pets", 0xFF8FB07A, builtIn = false)
    private val catalog = CategoryCatalog(listOf(pets))

    @Test
    fun builtInsAreLabelledByDisplayName() {
        assertEquals("Food", catalog.label("FOOD"))
        assertEquals("Uncategorized", catalog.label("UNCATEGORIZED"))
    }

    @Test
    fun customCategoriesAreLabelledByTheirName() {
        assertEquals("Pets", catalog.label("CUSTOM_3"))
        assertEquals(0xFF8FB07A, catalog.color("CUSTOM_3"))
    }

    @Test
    fun aMissingCustomCategoryFallsBackWithoutCrashing() {
        assertEquals("Other", catalog.label("CUSTOM_99"))
        assertEquals(Category.OTHER.colorHex, catalog.color("CUSTOM_99"))
    }

    @Test
    fun selectableListsBuiltInsThenCustomAndNeverUncategorized() {
        val keys = catalog.selectable.map { it.key }
        assertFalse("UNCATEGORIZED" in keys)
        assertEquals("CUSTOM_3", keys.last())
        assertEquals(Category.values().size, keys.size) // every built-in except Uncategorized, plus one custom
    }

    @Test
    fun keyShapesAreRecognised() {
        assertTrue(CategoryKeys.isKnownShape("FOOD"))
        assertTrue(CategoryKeys.isKnownShape("CUSTOM_12"))
        assertFalse(CategoryKeys.isKnownShape("garbage"))
    }

    @Test
    fun namesAreCleanedAndValidated() {
        assertEquals("Pet care", CategoryNameRules.clean("  Pet    care "))
        assertNull(CategoryNameRules.validate("Pet care", emptyList()))
        assertEquals("Enter a name", CategoryNameRules.validate("   ", emptyList()))
        assertEquals("Use 24 characters or fewer", CategoryNameRules.validate("x".repeat(25), emptyList()))
    }

    @Test
    fun duplicatesOfBuiltInOrExistingNamesAreRejectedIgnoringCase() {
        assertEquals("That name is already used", CategoryNameRules.validate("food", emptyList()))
        assertEquals("That name is already used", CategoryNameRules.validate("Uncategorized", emptyList()))
        assertEquals("That name is already used", CategoryNameRules.validate("PETS", listOf("Pets")))
        assertNull(CategoryNameRules.validate("Pets", emptyList()))
    }
}
