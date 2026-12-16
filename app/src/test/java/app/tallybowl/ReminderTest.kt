package app.tallybowl

import app.tallybowl.data.nextReminder
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

class ReminderTest {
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
