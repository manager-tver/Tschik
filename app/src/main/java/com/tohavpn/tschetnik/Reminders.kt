package com.tohavpn.tschetnik

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

private const val EXTRA_SERVICE = "service_id"
private const val EXTRA_TYPE = "type"

/**
 * Напоминания через обычный AlarmManager и уведомления.
 * Нет точных алермов и разрешений SCHEDULE_EXACT_ALARM — только setAndAllowWhileIdle.
 */
object Reminders {
    const val CHANNEL_ID = "reminders"

    fun requestCode(serviceId: String, type: ReminderType): Int =
        serviceId.hashCode() * 10 + type.ordinal

    private fun intent(context: Context, serviceId: String, type: ReminderType): Intent =
        Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_SERVICE, serviceId)
            putExtra(EXTRA_TYPE, type.name)
        }

    fun pendingIntent(context: Context, serviceId: String, type: ReminderType): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode(serviceId, type),
            intent(context, serviceId, type),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    /** Канал уведомлений (Android 8+). Создаётся при старте приложения. */
    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Напоминания",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Напоминания о показаниях и оплате"
            }
            nm.createNotificationChannel(channel)
        }
    }

    /** Переставить все напоминания по текущим настройкам услуг. */
    fun syncAll(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now = System.currentTimeMillis()
        for (service in Repo.all()) {
            for (type in ReminderType.entries) {
                am.cancel(pendingIntent(context, service.id, type))
            }
            for (type in Logic.reminderTypes(service)) {
                val at = Logic.nextFire(service, type, now) ?: continue
                am.setAndAllowWhileIdle(
                    AlarmManager.RTC,
                    at,
                    pendingIntent(context, service.id, type)
                )
            }
        }
    }

    fun cancelAll(context: Context, serviceId: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        for (type in ReminderType.entries) {
            am.cancel(pendingIntent(context, serviceId, type))
        }
    }
}

/** Помощь с разрешением на уведомления. Ничего не падает, если разрешение не дали. */
object Notifications {

    fun granted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /** Спросить о разрешении нужно только один раз при первом запуске. */
    fun autoAskNeeded(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 33) return false
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return !prefs(context).getBoolean("notif_asked", false)
    }

    fun markAsked(context: Context) {
        prefs(context).edit().putBoolean("notif_asked", true).apply()
    }

    /** Открыть настройки уведомлений приложения (для Android 7–12). */
    fun openSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= 26) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        } else {
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}")
            )
        }
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: Exception) {
            // Настройки не открылись — приложение продолжает работать.
        }
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences("tschetnik_data", Context.MODE_PRIVATE)
}

/** Приёмник срабатывания напоминания. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val serviceId = intent.getStringExtra(EXTRA_SERVICE) ?: return
        val typeName = intent.getStringExtra(EXTRA_TYPE) ?: return
        val type = try {
            ReminderType.valueOf(typeName)
        } catch (e: Exception) {
            return
        }
        Repo.init(context)
        val service = Repo.get(serviceId)
        if (service != null && Logic.shouldNotify(service, type, System.currentTimeMillis())) {
            showNotification(context, service, type)
        }
        Reminders.syncAll(context)
    }

    private fun showNotification(context: Context, service: Service, type: ReminderType) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return

        val (title, text) = when (type) {
            ReminderType.READING ->
                "Показания — ${service.name}" to
                    "Сегодня день записи показаний. Запишите текущие цифры."
            ReminderType.PAY_START ->
                "Пора оплатить — ${service.name}" to
                    "Оплата с ${service.payFrom} по ${service.payTo} число."
            ReminderType.PAY_LAST ->
                "Последний день оплаты — ${service.name}" to
                    "Сегодня крайний день. Отметьте «оплачено», если уже заплатили."
        }

        val contentIntent = PendingIntent.getActivity(
            context,
            Reminders.requestCode(service.id, type),
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, Reminders.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_t)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context)
            .notify(Reminders.requestCode(service.id, type), notification)
    }
}

/** Переставить напоминания после перезагрузки телефона. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        Repo.init(context)
        Reminders.syncAll(context)
    }
}
