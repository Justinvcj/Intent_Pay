package com.intentpay.categorization

import com.intentpay.data.local.MerchantRuleDao
import com.intentpay.data.local.MerchantRuleEntity
import com.intentpay.domain.models.Category
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MerchantMemoryTest {

    private class FakeDao : MerchantRuleDao {
        val rows = mutableMapOf<String, MerchantRuleEntity>()
        override suspend fun findRule(pattern: String) = rows[pattern]
        override suspend fun insertOrUpdate(rule: MerchantRuleEntity): Long {
            rows[rule.merchantPattern] = rule
            return 1L
        }
        override suspend fun incrementUsage(pattern: String, now: Long): Int {
            val r = rows[pattern] ?: return 0
            rows[pattern] = r.copy(timesUsed = r.timesUsed + 1, lastUsedMillis = now)
            return 1
        }
        override suspend fun setCategory(pattern: String, categoryName: String, now: Long): Int {
            val r = rows[pattern] ?: return 0
            rows[pattern] = r.copy(categoryName = categoryName, createdByUser = true, lastUsedMillis = now)
            return 1
        }
        override suspend fun deleteByPattern(pattern: String): Int = if (rows.remove(pattern) != null) 1 else 0
        override suspend fun deleteByCategory(categoryName: String): Int {
            val keys = rows.filterValues { it.categoryName == categoryName }.keys.toList()
            keys.forEach { rows.remove(it) }
            return keys.size
        }
        override fun getAllRules(): Flow<List<MerchantRuleEntity>> = flowOf(rows.values.toList())
    }

    @Test
    fun learnRawThenResolveDifferentFormattingMatches() = runBlocking {
        val dao = FakeDao()
        MerchantMemory(dao).learn("Zomato Ltd.", Category.FOOD.name, createdByUser = true)

        assertEquals(setOf("zomatoltd"), dao.rows.keys)
        // Fresh instance so the in-memory cache cannot mask a DB key mismatch.
        assertEquals(Category.FOOD.name, MerchantMemory(dao).resolve("zomato-ltd"))
    }

    @Test
    fun blankOrNullLearnIsNoOp() = runBlocking {
        val dao = FakeDao()
        val memory = MerchantMemory(dao)
        memory.learn(null, Category.FOOD.name, true)
        memory.learn("   ", Category.FOOD.name, true)
        memory.learn("---", Category.FOOD.name, true)
        assertTrue(dao.rows.isEmpty())
    }

    @Test
    fun customCategoryKeysAreLearnedAndResolved() = runBlocking {
        val dao = FakeDao()
        MerchantMemory(dao).learn("Moonlight Diner", "CUSTOM_7", createdByUser = true)
        assertEquals("CUSTOM_7", MerchantMemory(dao).resolve("moonlight-diner"))
    }

    @Test
    fun uncategorizedIsNeverLearned() = runBlocking {
        val dao = FakeDao()
        MerchantMemory(dao).learn("Some Shop", "UNCATEGORIZED", createdByUser = true)
        assertTrue(dao.rows.isEmpty())
    }

    @Test
    fun aRuleWithAnUnreadableKeyFallsBackToUncategorized() = runBlocking {
        val dao = FakeDao()
        dao.rows["someshop"] = MerchantRuleEntity(
            merchantPattern = "someshop", categoryName = "garbage", lastUsedMillis = 0L, createdByUser = true
        )
        assertEquals("UNCATEGORIZED", MerchantMemory(dao).resolve("Some Shop"))
    }

    @Test
    fun clearCacheForgetsDeletedRules() = runBlocking {
        val dao = FakeDao()
        val memory = MerchantMemory(dao)
        memory.learn("Moonlight Diner", "CUSTOM_7", createdByUser = true)
        dao.rows.clear() // the category was deleted and its rules removed
        assertEquals("CUSTOM_7", memory.resolve("Moonlight Diner")) // stale cache
        memory.clearCache()
        assertEquals("UNCATEGORIZED", memory.resolve("Moonlight Diner"))
    }
}
