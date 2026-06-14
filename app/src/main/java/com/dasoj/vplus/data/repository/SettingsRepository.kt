package com.dasoj.vplus.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore("vplus_settings")

data class AppSettings(
    val notificationsEnabled: Boolean = true,
    val paymentNotifications: Boolean = true,
    val riskNotifications: Boolean = true,
    val planningNotifications: Boolean = true,
    val reportNotifications: Boolean = true,
    val eveningReminderHour: Int = 19,
    val expectedIncomeAllowed: Boolean = false,
    val onboardingCompleted: Boolean = false,
)

class SettingsRepository(private val context: Context) {
    private val notifications = booleanPreferencesKey("notifications_enabled")
    private val paymentNotifications = booleanPreferencesKey("payment_notifications")
    private val riskNotifications = booleanPreferencesKey("risk_notifications")
    private val planningNotifications = booleanPreferencesKey("planning_notifications")
    private val reportNotifications = booleanPreferencesKey("report_notifications")
    private val eveningHour = intPreferencesKey("evening_reminder_hour")
    private val expectedIncome = booleanPreferencesKey("expected_income_allowed")
    private val onboarding = booleanPreferencesKey("onboarding_completed")
    val settings = context.settingsDataStore.data.map {
        AppSettings(
            it[notifications] ?: true, it[paymentNotifications] ?: true, it[riskNotifications] ?: true,
            it[planningNotifications] ?: true, it[reportNotifications] ?: true, it[eveningHour] ?: 19,
            it[expectedIncome] ?: false,
            it[onboarding] ?: false,
        )
    }
    suspend fun setNotificationsEnabled(enabled: Boolean) = context.settingsDataStore.edit { it[notifications] = enabled }
    suspend fun setEveningReminderHour(hour: Int) = context.settingsDataStore.edit { it[eveningHour] = hour.coerceIn(0, 23) }
    suspend fun setPaymentNotifications(enabled: Boolean) = context.settingsDataStore.edit { it[paymentNotifications] = enabled }
    suspend fun setRiskNotifications(enabled: Boolean) = context.settingsDataStore.edit { it[riskNotifications] = enabled }
    suspend fun setPlanningNotifications(enabled: Boolean) = context.settingsDataStore.edit { it[planningNotifications] = enabled }
    suspend fun setReportNotifications(enabled: Boolean) = context.settingsDataStore.edit { it[reportNotifications] = enabled }
    suspend fun setExpectedIncomeAllowed(enabled: Boolean) = context.settingsDataStore.edit { it[expectedIncome] = enabled }
    suspend fun setOnboardingCompleted(completed: Boolean) = context.settingsDataStore.edit { it[onboarding] = completed }
}
