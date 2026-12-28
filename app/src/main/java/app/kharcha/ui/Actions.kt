package app.kharcha.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import app.kharcha.remind.Reminders

/** Things that hand off to other apps. The user sends every message themselves; Kharcha never sends anything. */
object Actions {
    private var app: Context? = null

    fun init(context: Context) { app = context.applicationContext }

    /** Set by the activity: shows Android's "allow notifications" prompt (Android 13 and newer). */
    var askNotifications: () -> Unit = {}

    private fun start(ctx: Context, intent: Intent, fallback: String) {
        try { ctx.startActivity(intent) } catch (e: ActivityNotFoundException) {
            Toast.makeText(ctx, fallback, Toast.LENGTH_LONG).show()
        }
    }

    fun whatsApp(ctx: Context, phone: String, text: String) =
        start(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$phone?text=" + Uri.encode(text))), "WhatsApp isn't installed")

    fun sms(ctx: Context, phone: String, text: String) =
        start(ctx, Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:+$phone")).putExtra("sms_body", text), "No SMS app found")

    fun dial(ctx: Context, phone: String) =
        start(ctx, Intent(Intent.ACTION_DIAL, Uri.parse("tel:+$phone")), "No phone app found")

    fun share(ctx: Context, text: String) =
        start(ctx, Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Send reminder"), "No app to share with")

    /** Re-plans the daily reminder check after loans or reminder settings change. */
    fun reschedule() { app?.let { Reminders.schedule(it) } }

    fun testReminder() { app?.let { Reminders.test(it) } }

    fun notificationsAllowed(): Boolean = app?.let { Reminders.allowed(it) } ?: true
}
