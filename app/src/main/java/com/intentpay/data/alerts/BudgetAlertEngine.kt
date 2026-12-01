package com.intentpay.data.alerts

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.intentpay.R
import com.intentpay.data.local.BudgetEntity
import com.intentpay.data.local.DataStoreManager
import com.intentpay.data.local.TransactionEntity
import com.intentpay.ui.MainActivity
import com.intentpay.ui.components.formatInr
import java.util.Calendar
import java.util.Locale

/**
 * Watches the payment list and posts a budget alert when a threshold is crossed. It runs for every
 * source of payments (SMS, notifications, manual entry, the payment-detected dialog) because it
 * observes the database rather than any one channel.
 */
class BudgetAlertEngine(
    private val context: Context,
    private val dataStore: DataStoreManager
) {

    /** Call whenever the payments or the budget change. */
    suspend fun onChange(transactions: List<TransactionEntity>, budget: BudgetEntity?, nowMillis: Long = System.currentTimeMillis()) {
        if (budget == null || !budget.budgetAlertsEnabled) return

        val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val monthStart = (now.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1); startOfDay()
        }.timeInMillis
        val dayStart = (now.clone() as Calendar).apply { startOfDay() }.timeInMillis

        val expenses = transactions.filter { !it.isIncome }
        val monthSpent = expenses.filter { it.dateMillis >= monthStart }.sumOf { it.amount }
        val todaySpent = expenses.filter { it.dateMillis >= dayStart }.sumOf { it.amount }

        val decision = BudgetAlerts.evaluate(
            monthSpent = monthSpent,
            todaySpent = todaySpent,
            monthlyBudget = budget.monthlyBudget,
            dailyLimit = budget.dailyLimit,
            monthKey = String.format(Locale.US, "%04d-%02d", now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1),
            dayKey = String.format(
                Locale.US, "%04d-%02d-%02d",
                now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH)
            ),
            state = dataStore.getAlertState()
        )

        // If notifications are off, leave the state alone so the alert is not silently used up.
        if (decision.alerts.isNotEmpty() && !NotificationManagerCompat.from(context).areNotificationsEnabled()) return

        if (decision.newState != dataStore.getAlertState()) dataStore.setAlertState(decision.newState)
        decision.alerts.forEach { post(it, now) }
    }

    private fun Calendar.startOfDay() {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }

    private fun post(alert: BudgetAlert, now: Calendar) {
        val (id, title, text) = when (alert) {
            is BudgetAlert.Monthly -> Triple(
                NOTIFICATION_MONTHLY,
                when (alert.percent) {
                    50 -> "Halfway through your budget"
                    80 -> "80% of your budget is spent"
                    else -> "Over budget"
                },
                if (alert.percent >= 100) {
                    "${formatInr(alert.spent)} spent against a ${formatInr(alert.budget)} budget this month."
                } else {
                    "${formatInr(alert.spent)} of ${formatInr(alert.budget)} spent this month."
                }
            )
            is BudgetAlert.Daily -> Triple(
                NOTIFICATION_DAILY,
                "Daily limit reached",
                "${formatInr(alert.spent)} spent today against a ${formatInr(alert.limit)} limit."
            )
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Budget alerts", NotificationManager.IMPORTANCE_DEFAULT)
        )

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pending = PendingIntent.getActivity(context, id, intent, PendingIntent.FLAG_IMMUTABLE)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_mark)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (e: SecurityException) {
            // Notification permission was revoked between the check and the post; nothing to do.
        }
    }

    private companion object {
        const val CHANNEL_ID = "intentpay_budget_alerts"
        const val NOTIFICATION_MONTHLY = 2
        const val NOTIFICATION_DAILY = 3
    }
}
