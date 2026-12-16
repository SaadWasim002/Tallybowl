package app.tallybowl.data

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.edit
import app.tallybowl.MainActivity
import app.tallybowl.R
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

enum class Reminder(val label: String, val defaultTime: LocalTime) {
    BREAKFAST("Breakfast", LocalTime.of(8, 0)),
    LUNCH("Lunch", LocalTime.of(13, 0)),
    SNACK("Snack", LocalTime.of(16, 0)),
    DINNER("Dinner", LocalTime.of(19, 0)),
    WEIGHT("Weigh-in", LocalTime.of(8, 0))
}

private const val CHANNEL = "diary_reminders"
private const val FIRE = "app.tallybowl.REMINDER"
private const val ID = "reminder"
private const val SCHEDULED = "scheduled"
internal const val REMINDER_DESTINATION = "app.tallybowl.REMINDER_DESTINATION"

internal fun nextReminder(now: Instant, zone: ZoneId, time: LocalTime): Instant {
    val date = now.atZone(zone).toLocalDate()
    val today = date.atTime(time).atZone(zone).toInstant()
    return if (today > now) today else date.plusDays(1).atTime(time).atZone(zone).toInstant()
}

class ReminderSchedule(private val context: Context) {
    private val prefs = context.getSharedPreferences("tallybowl_reminders", Context.MODE_PRIVATE)
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)

    fun time(reminder: Reminder): LocalTime? = prefs.getInt(reminder.name, -1)
        .takeIf { it in 0..1439 }?.let { LocalTime.of(it / 60, it % 60) }

    fun notificationsAllowed() =
        (Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED) && notifications.areNotificationsEnabled() &&
            notifications.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE

    fun save(reminder: Reminder, time: LocalTime?) {
        prefs.edit {
            if (time == null) remove(reminder.name) else putInt(reminder.name, time.hour * 60 + time.minute)
        }
        if (time == null) notifications.cancel(reminder.ordinal)
        schedule(reminder)
    }

    fun restore(replace: Boolean = true) {
        Reminder.entries.forEach { schedule(it, replace) }
    }

    fun clear() {
        prefs.edit { clear() }
        restore()
        Reminder.entries.forEach { notifications.cancel(it.ordinal) }
    }

    private fun schedule(reminder: Reminder, replace: Boolean = true) {
        val next = time(reminder)?.let { nextReminder(Instant.now(), ZoneId.systemDefault(), it).toEpochMilli() }
        val intent = Intent(context, ReminderReceiver::class.java).setAction(FIRE).putExtra(ID, reminder.name)
        val existing = PendingIntent.getBroadcast(context, reminder.ordinal, intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
        if (next == null) {
            existing?.let {
                alarms.cancel(it)
                it.cancel()
            }
        } else if (replace || existing == null) {
            val pending = PendingIntent.getBroadcast(context, reminder.ordinal, intent.putExtra(SCHEDULED, next),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pending)
        }
    }

    internal fun deliver(reminder: Reminder, scheduled: Long) {
        val time = time(reminder) ?: return
        schedule(reminder)
        val zone = ZoneId.systemDefault()
        val now = Instant.now().atZone(zone)
        val due = Instant.ofEpochMilli(scheduled).atZone(zone)
        if (due.toLocalDate() != now.toLocalDate() || due.toLocalDate().atTime(time).atZone(zone) != due ||
            now.toInstant().toEpochMilli() - scheduled !in 0..3 * 60 * 60 * 1000L ||
            !notificationsAllowed()) return

        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, "Daily reminders", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val open = PendingIntent.getActivity(context, reminder.ordinal,
            Intent(context, MainActivity::class.java).putExtra(REMINDER_DESTINATION, reminder.name)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.reminder_icon)
            .setContentTitle("Tallybowl")
            .setContentText("Your daily check-in is ready.")
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        notifications.notify(reminder.ordinal, notification)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val schedule = ReminderSchedule(context)
        when (intent.action) {
            FIRE -> Reminder.entries.firstOrNull { it.name == intent.getStringExtra(ID) }
                ?.let { schedule.deliver(it, intent.getLongExtra(SCHEDULED, 0)) }
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> schedule.restore()
        }
    }
}
