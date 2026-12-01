package com.intentpay.data.local

import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import kotlinx.coroutines.flow.first
import com.intentpay.data.alerts.AlertState
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class DataStoreManager(private val context: Context) {
    
    companion object {
        val IS_ONBOARDING_COMPLETE = booleanPreferencesKey("is_onboarding_complete")
        private val ALERT_MONTH = stringPreferencesKey("alert_month")
        private val ALERT_LEVEL = intPreferencesKey("alert_level")
        private val ALERT_DAY = stringPreferencesKey("alert_day")
        private val ALERT_DAILY = booleanPreferencesKey("alert_daily")
    }

    val isOnboardingComplete: Flow<Boolean> = context.dataStore.data
        .map { preferences ->
            preferences[IS_ONBOARDING_COMPLETE] ?: false
        }

    /** What budget alerts have already been shown (see BudgetAlerts). */
    suspend fun getAlertState(): AlertState {
        val prefs = context.dataStore.data.first()
        return AlertState(
            month = prefs[ALERT_MONTH],
            monthLevel = prefs[ALERT_LEVEL] ?: 0,
            day = prefs[ALERT_DAY],
            dailyAlerted = prefs[ALERT_DAILY] ?: false
        )
    }

    suspend fun setAlertState(state: AlertState) {
        context.dataStore.edit { prefs ->
            state.month?.let { prefs[ALERT_MONTH] = it } ?: prefs.remove(ALERT_MONTH)
            prefs[ALERT_LEVEL] = state.monthLevel
            state.day?.let { prefs[ALERT_DAY] = it } ?: prefs.remove(ALERT_DAY)
            prefs[ALERT_DAILY] = state.dailyAlerted
        }
    }

    suspend fun setOnboardingComplete(complete: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[IS_ONBOARDING_COMPLETE] = complete
        }
    }
}
