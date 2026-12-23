package com.example.utils

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.model.AppLanguage
import com.example.domain.model.BudgetAlertEvent
import com.example.domain.model.BudgetAlertLevel

object BudgetNotificationHelper {

    const val CHANNEL_ID = "my_money_budget_alerts"
    const val EXTRA_OPEN_BUDGETS = "extra_open_budgets"

    fun ensureChannel(context: Context, language: AppLanguage = AppLanguage.SYSTEM) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val localized = LocaleHelper.createLocalizedContext(context, language)
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    localized.getString(R.string.budgets_notif_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = localized.getString(R.string.budgets_notif_channel_desc)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun notificationIdFor(budgetId: Long, level: BudgetAlertLevel): Int {
        val levelOffset = when (level) {
            BudgetAlertLevel.APPROACHING -> 1
            BudgetAlertLevel.EXCEEDED -> 2
            BudgetAlertLevel.NONE -> 0
        }
        return ((budgetId * 10L) + levelOffset).toInt()
    }

    fun notifyBudgetAlerts(
        context: Context,
        events: List<BudgetAlertEvent>,
        language: AppLanguage = AppLanguage.SYSTEM
    ) {
        events.forEach { notifyBudgetAlert(context, it, language) }
    }

    fun notifyBudgetAlert(
        context: Context,
        event: BudgetAlertEvent,
        language: AppLanguage = AppLanguage.SYSTEM
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context, language)

        val localized = LocaleHelper.createLocalizedContext(context, language)
        val title = when (event.level) {
            BudgetAlertLevel.APPROACHING ->
                localized.getString(R.string.budgets_notif_approaching_title, event.categoryName)
            BudgetAlertLevel.EXCEEDED -> {
                if (event.spentMinor == event.limitMinor) {
                    localized.getString(R.string.budgets_notif_reached_100_title, event.categoryName)
                } else {
                    localized.getString(R.string.budgets_notif_exceeded_title, event.categoryName)
                }
            }
            BudgetAlertLevel.NONE -> return
        }

        val spentStr = CurrencyUtils.formatMoney(event.spentMinor, event.currencyCode)
        val limitStr = CurrencyUtils.formatMoney(event.limitMinor, event.currencyCode)
        val body = localized.getString(
            R.string.budgets_notif_body,
            spentStr,
            limitStr,
            event.percentage
        )

        val notificationId = notificationIdFor(event.budgetId, event.level)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_BUDGETS, true)
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_budget_alert)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }
}
