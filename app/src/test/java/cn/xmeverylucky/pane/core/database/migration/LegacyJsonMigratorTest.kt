package cn.xmeverylucky.pane.core.database.migration

import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.domain.HabitType
import cn.xmeverylucky.pane.domain.ReminderStyle
import cn.xmeverylucky.pane.domain.ScheduleMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class LegacyJsonMigratorTest {

    @Test
    fun parseLegacyAlarms_preservesAllFieldsFromV1Json() {
        val raw = """
            [
              {
                "id": 42,
                "label": "早起时段",
                "enabled": true,
                "zoneId": "Asia/Shanghai",
                "mode": "REPEAT_IN_WINDOW",
                "windowStart": "07:00",
                "windowEnd": "07:30",
                "intervalMinutes": 10,
                "scheduleMode": "CN_WORKDAY",
                "weekdays": 31,
                "oneShotDate": "2026-12-25",
                "oneShotDateExplicit": true,
                "skipDates": ["2026-12-22", "2026-12-23"],
                "includeDates": ["2026-12-27"],
                "ringtoneUri": "file:///data/user_de/0/cn.xmeverylucky.pane/files/ringtones/1_bell.ogg",
                "vibrate": false,
                "snoozeMinutes": 8,
                "dismissedUntil": 1797800000000,
                "snoozeAt": 1797800300000,
                "reminderStyle": "GENTLE",
                "habitType": "WATER",
                "autoDeleteAfterDismiss": true
              }
            ]
        """.trimIndent()

        val entities = LegacyJsonMigrator.parseLegacyAlarms(raw)
        assertEquals(1, entities.size)
        val alarm = entities.single().toDomain()

        assertEquals(42L, alarm.id)
        assertEquals("早起时段", alarm.label)
        assertTrue(alarm.enabled)
        assertEquals("Asia/Shanghai", alarm.zoneId)
        assertEquals(AlarmMode.REPEAT_IN_WINDOW, alarm.mode)
        assertEquals(LocalTime.of(7, 0), alarm.windowStart)
        assertEquals(LocalTime.of(7, 30), alarm.windowEnd)
        assertEquals(10, alarm.intervalMinutes)
        assertEquals(ScheduleMode.CN_WORKDAY, alarm.scheduleMode)
        assertEquals(31, alarm.weekdays)
        assertEquals(LocalDate.of(2026, 12, 25), alarm.oneShotDate)
        assertTrue(alarm.oneShotDateExplicit)
        assertEquals(setOf(LocalDate.of(2026, 12, 22), LocalDate.of(2026, 12, 23)), alarm.skipDates)
        assertEquals(setOf(LocalDate.of(2026, 12, 27)), alarm.includeDates)
        assertFalse(alarm.vibrate)
        assertEquals(8, alarm.snoozeMinutes)
        assertEquals(1797800000000L, alarm.dismissedUntil)
        assertEquals(1797800300000L, alarm.snoozeAt)
        assertEquals(ReminderStyle.GENTLE, alarm.reminderStyle)
        assertEquals(HabitType.WATER, alarm.habitType)
        assertTrue(alarm.autoDeleteAfterDismiss)

        val roundTrip = LegacyJsonMigrator.decodeAlarmDraft(LegacyJsonMigrator.encodeAlarmDraft(alarm))
        assertNotNull(roundTrip)
        assertEquals(alarm, roundTrip)
    }

    @Test
    fun parseLegacyHabits_filtersEmptyAndInvalidDates() {
        val raw = """
            {
              "2026-12-19": {"water": 5, "stand": 2},
              "2026-12-20": {"water": 0, "stand": 0},
              "invalid-key": {"water": 3, "stand": 1}
            }
        """.trimIndent()

        val records = LegacyJsonMigrator.parseLegacyHabits(raw)
        assertEquals(1, records.size)
        assertEquals("2026-12-19", records.single().dateIso)
        assertEquals(5, records.single().waterCount)
        assertEquals(2, records.single().standCount)
    }
}
