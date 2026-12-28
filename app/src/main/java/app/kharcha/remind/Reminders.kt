package app.kharcha.remind

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import app.kharcha.MainActivity
import app.kharcha.R
import app.kharcha.core.LoanMath
import app.kharcha.data.Store
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Loan reminders. Once a day, at the hour set in More, the app checks every loan and posts a
 * notification for those due in the chosen number of days, due today, or overdue (day 1, 3, 7, then weekly).
 * Everything happens on the phone; nothing is sent to anyone.
 */
object Reminders {
    private const val CHANNEL = "loans"
    private const val REQUEST = 4201

    fun allowed(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 || ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun channel(ctx: Context): NotificationManager {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Loan reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Due dates for money you lent or borrowed"
            })
        }
        return nm
    }

    /** Sets one alarm for the next reminder hour. Safe to call often: it replaces the previous alarm. */
    fun schedule(ctx: Context) {
        Store.init(ctx)
        val hour = Store.data.value.settings.reminderHour.coerceIn(0, 23)
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(hour, 0)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val at = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(ctx, REQUEST, Intent(ctx, ReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        // Inexact but allowed while the phone is idle; no special alarm permission needed.
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    private fun openApp(ctx: Context): PendingIntent =
        PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE)

    private fun post(ctx: Context, id: Int, title: String, text: String) {
        if (!allowed(ctx)) return
        val n = android.app.Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(android.app.Notification.BigTextStyle().bigText(text))
            .setContentIntent(openApp(ctx))
            .setAutoCancel(true)
            .build()
        channel(ctx).notify(id, n)
    }

    /** Runs the daily check now. */
    fun check(ctx: Context) {
        Store.init(ctx)
        val d = Store.data.value
        val today = LocalDate.now()
        d.lendings.forEach { l ->
            val text = LoanMath.reminderFor(l, today, d.settings.remindDaysBefore) ?: return@forEach
            post(ctx, l.id.hashCode(), "Loan reminder", text)
        }
    }

    fun test(ctx: Context) = post(ctx, 1, "Kharcha reminders are on", "You'll get loan reminders at about ${Store.data.value.settings.reminderHour}:00.")
}

/** Fired by the daily alarm: checks loans, then sets tomorrow's alarm. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        try { Reminders.check(context) } finally { Reminders.schedule(context) }
    }
}

/** Alarms are cleared when the phone restarts or the app updates, so set the next one again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) Reminders.schedule(context)
    }
}
