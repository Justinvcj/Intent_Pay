package com.intentpay.utils

import com.intentpay.data.local.TransactionEntity
import com.intentpay.domain.models.CategoryCatalog
import com.intentpay.domain.models.CategoryItem
import com.intentpay.domain.models.CategoryKeys
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportManagerTest {

    private val catalog = CategoryCatalog(listOf(CategoryItem(CategoryKeys.custom(3), "Pet, food", 0xFF8FB07A, false)))

    private fun tx(category: String) = TransactionEntity(
        id = 1, amount = 120.0, merchant = "Shop", dateMillis = 0L, purpose = null,
        categoryName = category, upiRefId = null, autoDetected = false
    )

    @Test
    fun csvUsesTheNameThePersonSees() {
        val csv = ExportManager.generateCsv(listOf(tx("FOOD"), tx("CUSTOM_3")), catalog)
        assertTrue(csv.contains(",Food,"))
        assertTrue("custom names with commas are quoted", csv.contains("\"Pet, food\""))
        assertTrue("no raw custom key leaks", !csv.contains("CUSTOM_3"))
    }

    @Test
    fun jsonUsesTheNameThePersonSees() {
        val json = ExportManager.generateJson(listOf(tx("CUSTOM_3")), catalog)
        assertTrue(json.contains("Pet, food"))
        assertTrue(!json.contains("CUSTOM_3"))
    }
}
