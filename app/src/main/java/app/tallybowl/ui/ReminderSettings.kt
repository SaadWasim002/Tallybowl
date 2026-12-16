package app.tallybowl.ui

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.tallybowl.data.Reminder
import app.tallybowl.data.ReminderSchedule
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun ReminderSettings() {
    val context = LocalContext.current
    val schedule = remember(context) { ReminderSchedule(context) }
    val times = remember { mutableStateMapOf<Reminder, LocalTime>().apply {
        Reminder.entries.forEach { reminder -> schedule.time(reminder)?.let { put(reminder, it) } }
    } }
    var allowed by remember { mutableStateOf(schedule.notificationsAllowed()) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = schedule.notificationsAllowed()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { allowed = schedule.notificationsAllowed() }
    Detail("Choose when to get a private check-in. Android may deliver it a little later.")
    if (!allowed) {
        Note("Notifications are off in Android.")
        Secondary("Open notification settings", Modifier.fillMaxWidth()) {
            context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
        }
    }
    val use24Hour = DateFormat.is24HourFormat(context)
    val format = DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm a", Locale.getDefault())
    Reminder.entries.forEach { reminder ->
        val current = times[reminder]
        val time = current ?: reminder.defaultTime
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) {
                SummaryRow(reminder.label, current?.format(format) ?: "Off") {
                    TimePickerDialog(context, { _, hour, minute ->
                        val chosen = LocalTime.of(hour, minute)
                        schedule.save(reminder, chosen)
                        times[reminder] = chosen
                        if (!allowed && Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }, time.hour, time.minute, use24Hour).show()
                }
            }
            if (current != null) {
                FilterChip(false, onClick = {
                    schedule.save(reminder, null)
                    times.remove(reminder)
                }, label = { androidx.compose.material3.Text("Turn off") }, modifier = Modifier.heightIn(min = 48.dp))
            }
        }
    }
    HorizontalDivider()
    Detail("Reminder notifications never include your weight, calorie target or food history.")
}
