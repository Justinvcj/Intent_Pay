package com.intentpay.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.intentpay.categorization.normalizeMerchantKey

@Database(entities = [TransactionEntity::class, BudgetEntity::class, MerchantRuleEntity::class, CustomCategoryEntity::class], version = 5, exportSchema = false)
abstract class IntentPayDatabase : RoomDatabase() {

    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun merchantRuleDao(): MerchantRuleDao
    abstract fun customCategoryDao(): CustomCategoryDao

    companion object {
        /**
         * Normalizes merchant_rules.merchantPattern and collapses rows that share a normalized key:
         * the row with the highest timesUsed survives and absorbs the others' usage. Idempotent.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                data class Row(
                    val id: Long, val key: String, val timesUsed: Int,
                    val lastUsed: Long, val byUser: Boolean
                )

                val rows = mutableListOf<Row>()
                db.query("SELECT id, merchantPattern, timesUsed, lastUsedMillis, createdByUser FROM merchant_rules").use { c ->
                    while (c.moveToNext()) {
                        rows += Row(
                            c.getLong(0), normalizeMerchantKey(c.getString(1) ?: ""),
                            c.getInt(2), c.getLong(3), c.getInt(4) != 0
                        )
                    }
                }

                db.beginTransaction()
                try {
                    rows.groupBy { it.key }.forEach { (key, group) ->
                        if (key.isEmpty()) {
                            group.forEach { db.execSQL("DELETE FROM merchant_rules WHERE id = ?", arrayOf<Any>(it.id)) }
                            return@forEach
                        }
                        val winner = group.maxWith(compareBy<Row> { it.timesUsed }.thenBy { it.lastUsed })
                        // Delete losers first so the unique index on merchantPattern is never violated.
                        group.filter { it.id != winner.id }.forEach {
                            db.execSQL("DELETE FROM merchant_rules WHERE id = ?", arrayOf<Any>(it.id))
                        }
                        db.execSQL(
                            "UPDATE merchant_rules SET merchantPattern = ?, timesUsed = ?, lastUsedMillis = ?, createdByUser = ? WHERE id = ?",
                            arrayOf<Any>(
                                key, group.sumOf { it.timesUsed }, group.maxOf { it.lastUsed },
                                if (group.any { it.byUser }) 1 else 0, winner.id
                            )
                        )
                    }
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
            }
        }

        /**
         * Rules the app derived from built-in keyword hints (not taught by the user) are dropped so they
         * are re-derived with the stricter whole-word matching. Rules the user taught are kept.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DELETE FROM merchant_rules WHERE createdByUser = 0")
            }
        }

        /** Adds the budget-alerts switch (on by default) and the custom categories table. */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE budget_config ADD COLUMN budgetAlertsEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS custom_categories (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "name TEXT NOT NULL, " +
                        "colorHex INTEGER NOT NULL)"
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_custom_categories_name ON custom_categories (name)")
            }
        }

        @Volatile
        private var INSTANCE: IntentPayDatabase? = null

        fun getDatabase(context: Context): IntentPayDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    IntentPayDatabase::class.java,
                    "intentpay_database"
                )
                .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                // A missing migration must fail loudly instead of silently wiping the payment history.
                .fallbackToDestructiveMigrationFrom(true, 1) // pre-release v1 had no migration path
                .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
