package com.dasoj.vplus.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import com.dasoj.vplus.R
import com.dasoj.vplus.domain.engine.PlannedNotification
import java.time.Duration
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class NotificationScheduler(private val context: Context) {
    fun scheduleRegularChecks() {
        val request = PeriodicWorkRequestBuilder<FinancialReminderWorker>(12, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .addTag(TAG)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(TAG, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun cancelAll() = WorkManager.getInstance(context).cancelAllWorkByTag(TAG)

    fun schedule(plans: List<PlannedNotification>) {
        plans.forEach { plan ->
            val delay = Duration.between(java.time.LocalDateTime.now(), plan.date.atTime(9, 0)).toMillis().coerceAtLeast(0)
            val request = OneTimeWorkRequestBuilder<FinancialReminderWorker>()
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf("title" to plan.title, "body" to plan.body, "id" to plan.uniqueKey.hashCode()))
                .addTag(TAG)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("$TAG:${plan.uniqueKey}", ExistingWorkPolicy.REPLACE, request)
        }
    }

    companion object { const val TAG = "vplus_financial_reminders" }
}

class FinancialReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        createChannel()
        if (ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return Result.success()
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(inputData.getString("title") ?: "Плюс: короткая сверка")
            .setContentText(inputData.getString("body") ?: "Проверьте ближайшие платежи, баланс и план на вечер.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(applicationContext).notify(inputData.getInt("id", STABLE_NOTIFICATION_ID), notification)
        return Result.success()
    }

    private fun createChannel() {
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Финансовые напоминания", NotificationManager.IMPORTANCE_DEFAULT))
    }

    companion object {
        const val CHANNEL = "vplus_reminders"
        const val STABLE_NOTIFICATION_ID = 1001
    }
}
