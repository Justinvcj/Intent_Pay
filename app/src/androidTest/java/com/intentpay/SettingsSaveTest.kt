package com.intentpay

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.intentpay.data.local.BudgetEntity
import com.intentpay.data.local.IntentPayDatabase
import com.intentpay.data.repository.TransactionRepository
import com.intentpay.ui.settings.SettingsViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Saving Settings used to rebuild the budget row from scratch (resetting the reminder time) and ran
 * two racing writes, so the second could undo the first. Both are covered here against a real
 * (in-memory) Room database.
 */
@RunWith(AndroidJUnit4::class)
class SettingsSaveTest {

    private lateinit var db: IntentPayDatabase
    private lateinit var repo: TransactionRepository
    private lateinit var vm: SettingsViewModel

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, IntentPayDatabase::class.java).allowMainThreadQueries().build()
        repo = TransactionRepository(db.transactionDao(), db.budgetDao())
        runBlocking {
            repo.setBudgetConfig(
                BudgetEntity(
                    id = 1, monthlyBudget = 10000.0, dailyLimit = 500.0, reflectionThreshold = 200.0,
                    endOfDayReminderHour = 20, endOfDayReminderMinute = 30,
                    enableThreeDayReminder = false, enableWeeklyReport = false, weeklyReportDay = 3
                )
            )
        }
        vm = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().let {
            var created: SettingsViewModel? = null
            it.runOnMainSync {
                created = SettingsViewModel(
                    repo,
                    com.intentpay.data.repository.CategoryRepository(db.customCategoryDao(), db.transactionDao(), db.merchantRuleDao()),
                    com.intentpay.data.repository.MerchantRuleRepository(
                        db.merchantRuleDao(), db.transactionDao(), com.intentpay.categorization.MerchantMemory(db.merchantRuleDao())
                    )
                )
            }
            created!!
        }
    }

    @After
    fun tearDown() = db.close()

    private fun awaitBudget(check: (BudgetEntity) -> Boolean): BudgetEntity = runBlocking {
        repeat(50) {
            val b = repo.getBudgetSync()
            if (b != null && check(b)) return@runBlocking b
            delay(100)
        }
        repo.getBudgetSync()!!
    }

    @Test
    fun savingKeepsTheReminderTimeAndOtherFlags() {
        vm.saveSettings(monthly = 12000.0, daily = 600.0, reflection = 300.0, spreadsheetId = "sheet-123")
        val b = awaitBudget { it.monthlyBudget == 12000.0 }
        assertEquals(12000.0, b.monthlyBudget, 0.001)
        assertEquals(600.0, b.dailyLimit, 0.001)
        assertEquals(300.0, b.reflectionThreshold, 0.001)
        assertEquals("sheet-123", b.googleDriveFolderId)
        assertEquals(20, b.endOfDayReminderHour)
        assertEquals(30, b.endOfDayReminderMinute)
        assertEquals(false, b.enableThreeDayReminder)
        assertEquals(3, b.weeklyReportDay)
    }

    @Test
    fun aBlankSpreadsheetIdIsStoredAsNull() {
        vm.saveSettings(10000.0, 500.0, 200.0, "sheet-abc")
        awaitBudget { it.googleDriveFolderId == "sheet-abc" }
        vm.saveSettings(10000.0, 500.0, 200.0, "   ")
        assertNull(awaitBudget { it.googleDriveFolderId == null }.googleDriveFolderId)
    }

    @Test
    fun changingTheReminderTimeKeepsTheBudget() {
        vm.saveSettings(15000.0, 500.0, 200.0, "")
        awaitBudget { it.monthlyBudget == 15000.0 }
        vm.updateReminderTime(7, 15)
        val b = awaitBudget { it.endOfDayReminderHour == 7 }
        assertEquals(7, b.endOfDayReminderHour)
        assertEquals(15, b.endOfDayReminderMinute)
        assertEquals(15000.0, b.monthlyBudget, 0.001)
    }
}
