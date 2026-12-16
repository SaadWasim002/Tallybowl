package app.tallybowl

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.tallybowl.data.Reminder
import app.tallybowl.data.ReminderSchedule
import app.tallybowl.data.nextReminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReminderTest {
    @Test fun remindersAreOptInAndCanBeChangedOrCancelled() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val alarms = shadowOf(context.getSystemService(AlarmManager::class.java))
        val reminders = ReminderSchedule(context)
        reminders.clear()
        assertTrue(alarms.scheduledAlarms.isEmpty())
        reminders.save(Reminder.DINNER, LocalTime.of(18, 30))
        reminders.restore()
        assertEquals(LocalTime.of(18, 30), ReminderSchedule(context).time(Reminder.DINNER))
        assertEquals(1, alarms.scheduledAlarms.size)
        reminders.save(Reminder.DINNER, LocalTime.of(19, 15))
        assertEquals(1, alarms.scheduledAlarms.size)
        reminders.save(Reminder.DINNER, null)
        assertTrue(alarms.scheduledAlarms.isEmpty())
    }

    @Test fun nextReminderUsesLocalDateAndTime() {
        val zone = ZoneId.of("Asia/Kolkata")
        val time = LocalTime.of(8, 30)
        assertEquals(Instant.parse("2026-12-16T03:00:00Z"),
            nextReminder(Instant.parse("2026-12-16T02:59:00Z"), zone, time))
        assertEquals(Instant.parse("2026-12-17T03:00:00Z"),
            nextReminder(Instant.parse("2026-12-16T03:00:00Z"), zone, time))
    }

    @Test fun clockChangesKeepNextReminderOnLocalDay() {
        val zone = ZoneId.of("America/New_York")
        assertEquals(Instant.parse("2026-03-08T07:30:00Z"),
            nextReminder(Instant.parse("2026-03-08T06:00:00Z"), zone, LocalTime.of(2, 30)))
        assertEquals(Instant.parse("2026-03-09T06:30:00Z"),
            nextReminder(Instant.parse("2026-03-08T07:30:00Z"), zone, LocalTime.of(2, 30)))
    }
}
