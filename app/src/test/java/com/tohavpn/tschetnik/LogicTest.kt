package com.tohavpn.tschetnik

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** Простые тесты дат, периодов и расчёта расхода. */
class LogicTest {

    private fun at(year: Int, month0: Int, day: Int, hour: Int = 10): Long {
        val c = Calendar.getInstance()
        c.clear()
        c.set(year, month0, day, hour, 0, 0)
        return c.timeInMillis
    }

    private fun service(
        hasMeter: Boolean = true,
        counters: Int = 1,
        readingDay: Int = 30,
        payFrom: Int = 12,
        payTo: Int = 15,
        enabled: Boolean = true,
        readings: List<Reading> = emptyList(),
        paid: Set<String> = emptySet(),
        handed: Set<String> = emptySet()
    ) = Service(
        id = "s1",
        name = "Тест",
        hasMeter = hasMeter,
        counters = counters,
        readingDay = readingDay,
        payFrom = payFrom,
        payTo = payTo,
        enabled = enabled,
        readings = readings,
        paid = paid,
        handed = handed
    )

    // ---------- периоды ----------

    @Test
    fun periodKeyFormatsYearAndMonth() {
        assertEquals("2026-12", Logic.periodKey(at(2026, Calendar.DECEMBER, 21)))
        assertEquals("2026-01", Logic.periodKey(at(2026, Calendar.JANUARY, 5)))
        assertEquals("2027-11", Logic.periodKey(at(2027, Calendar.NOVEMBER, 30)))
    }

    @Test
    fun payWindowInside() {
        assertTrue(Logic.inPayWindow(12, 12, 15))
        assertTrue(Logic.inPayWindow(13, 12, 15))
        assertTrue(Logic.inPayWindow(15, 12, 15))
        assertFalse(Logic.inPayWindow(11, 12, 15))
        assertFalse(Logic.inPayWindow(16, 12, 15))
    }

    @Test
    fun payWindowWrapsAcrossMonths() {
        // с 28 по 5 — переход с конца месяца на начало
        assertTrue(Logic.inPayWindow(30, 28, 5))
        assertTrue(Logic.inPayWindow(5, 28, 5))
        assertFalse(Logic.inPayWindow(10, 28, 5))
        assertFalse(Logic.inPayWindow(27, 28, 5))
    }

    // ---------- записано / оплачено ----------

    @Test
    fun recordedOnlyInSamePeriod() {
        val s = service(readings = listOf(Reading(at(2026, Calendar.DECEMBER, 21), 100, 0)))
        assertTrue(Logic.isRecorded(s, at(2026, Calendar.DECEMBER, 25)))
        assertFalse(Logic.isRecorded(s, at(2027, Calendar.JANUARY, 5)))
    }

    @Test
    fun paymentOnlyServiceIsNeverRecorded() {
        val s = service(hasMeter = false, counters = 0)
        assertFalse(Logic.isRecorded(s, at(2026, Calendar.DECEMBER, 21)))
    }

    @Test
    fun paidFlagFollowsPeriod() {
        val s = service(paid = setOf("2026-12"))
        assertTrue(Logic.isPaid(s, at(2026, Calendar.DECEMBER, 21)))
        assertFalse(Logic.isPaid(s, at(2027, Calendar.JANUARY, 21)))
    }

    // ---------- расход ----------

    @Test
    fun usageIsDifferenceOfLastTwoReadings() {
        val s = service(
            readings = listOf(
                Reading(at(2026, Calendar.NOVEMBER, 30), 1000, 0),
                Reading(at(2026, Calendar.DECEMBER, 30), 1015, 0)
            )
        )
        val usage = Logic.usage(s)
        assertTrue(usage.valid)
        assertEquals(15, usage.d1)
        assertNull(usage.d2)
    }

    @Test
    fun usageForTwoCountersDayAndNight() {
        val s = service(
            counters = 2,
            readings = listOf(
                Reading(at(2026, Calendar.NOVEMBER, 20), 500, 300),
                Reading(at(2026, Calendar.DECEMBER, 20), 520, 345)
            )
        )
        val usage = Logic.usage(s)
        assertTrue(usage.valid)
        assertEquals(20, usage.d1)
        assertEquals(45, usage.d2)
    }

    @Test
    fun usageInvalidWhenNewReadingIsLower() {
        val s = service(
            readings = listOf(
                Reading(at(2026, Calendar.NOVEMBER, 30), 1000, 0),
                Reading(at(2026, Calendar.DECEMBER, 30), 990, 0)
            )
        )
        val usage = Logic.usage(s)
        assertFalse(usage.valid)
        assertEquals(-10, usage.d1)
    }

    @Test
    fun usageNeedsAtLeastTwoReadings() {
        val s = service(readings = listOf(Reading(at(2026, Calendar.DECEMBER, 30), 1000, 0)))
        val usage = Logic.usage(s)
        assertFalse(usage.valid)
        assertNull(usage.d1)
    }

    // ---------- напоминания ----------

    @Test
    fun nextReadingReminderAfterDayMovesToNextMonth() {
        val s = service(readingDay = 30)
        val fire = Logic.nextFire(s, ReminderType.READING, at(2026, Calendar.DECEMBER, 21, 10))
        assertNotNull(fire)
        assertEquals(at(2026, Calendar.DECEMBER, 30, Logic.REMINDER_HOUR), fire)
    }

    @Test
    fun nextReminderSkipsMonthsWithoutThatDay() {
        // 31-го числа нет в феврале — берём ближайший подходящий месяц
        val s = service(readingDay = 31)
        val fire = Logic.nextFire(s, ReminderType.READING, at(2026, Calendar.FEBRUARY, 1, 10))
        assertNotNull(fire)
        assertEquals(at(2026, Calendar.MARCH, 31, Logic.REMINDER_HOUR), fire)
    }

    @Test
    fun readingReminderSkipsPeriodWhenAlreadyRecorded() {
        val s = service(
            readingDay = 30,
            readings = listOf(Reading(at(2026, Calendar.DECEMBER, 5), 100, 0))
        )
        val fire = Logic.nextFire(s, ReminderType.READING, at(2026, Calendar.DECEMBER, 10, 10))
        assertNotNull(fire)
        // в декабре показания уже записаны — напоминание уйдёт в январь
        assertEquals(at(2027, Calendar.JANUARY, 30, Logic.REMINDER_HOUR), fire)
    }

    @Test
    fun payStartReminderFiresOnFirstDayOfWindow() {
        val s = service(payFrom = 12, payTo = 15)
        val fire = Logic.nextFire(s, ReminderType.PAY_START, at(2026, Calendar.DECEMBER, 1, 10))
        assertNotNull(fire)
        assertEquals(at(2026, Calendar.DECEMBER, 12, Logic.REMINDER_HOUR), fire)
    }

    @Test
    fun payLastReminderFiresOnLastDayWhenNotPaid() {
        val s = service(payFrom = 12, payTo = 15)
        val fire = Logic.nextFire(s, ReminderType.PAY_LAST, at(2026, Calendar.DECEMBER, 1, 10))
        assertNotNull(fire)
        assertEquals(at(2026, Calendar.DECEMBER, 15, Logic.REMINDER_HOUR), fire)
    }

    @Test
    fun payLastReminderSkipsAlreadyPaidPeriod() {
        val s = service(payFrom = 12, payTo = 15, paid = setOf("2026-12"))
        val fire = Logic.nextFire(s, ReminderType.PAY_LAST, at(2026, Calendar.DECEMBER, 1, 10))
        assertNotNull(fire)
        // декабрь уже оплачен — повтор уходит в январь
        assertEquals(at(2027, Calendar.JANUARY, 15, Logic.REMINDER_HOUR), fire)
    }

    @Test
    fun disabledServiceHasNoReminders() {
        val s = service(enabled = false)
        assertTrue(Logic.reminderTypes(s).isEmpty())
        assertNull(Logic.nextFire(s, ReminderType.READING, at(2026, Calendar.DECEMBER, 1)))
        assertNull(Logic.nextFire(s, ReminderType.PAY_START, at(2026, Calendar.DECEMBER, 1)))
    }

    @Test
    fun paymentOnlyServiceHasNoReadingReminder() {
        val s = service(hasMeter = false, counters = 0)
        val types = Logic.reminderTypes(s)
        assertFalse(types.contains(ReminderType.READING))
        assertTrue(types.contains(ReminderType.PAY_START))
        assertTrue(types.contains(ReminderType.PAY_LAST))
        assertNull(Logic.nextFire(s, ReminderType.READING, at(2026, Calendar.DECEMBER, 1)))
    }

    @Test
    fun shouldNotifyChecksState() {
        val now = at(2026, Calendar.DECEMBER, 30, Logic.REMINDER_HOUR)
        val notRecorded = service(readingDay = 30)
        assertTrue(Logic.shouldNotify(notRecorded, ReminderType.READING, now))

        val recorded = notRecorded.copy(readings = listOf(Reading(now, 10, 0)))
        assertFalse(Logic.shouldNotify(recorded, ReminderType.READING, now))

        val paid = notRecorded.copy(paid = setOf("2026-12"))
        assertFalse(Logic.shouldNotify(paid, ReminderType.PAY_START, now))
        assertFalse(Logic.shouldNotify(paid, ReminderType.PAY_LAST, now))
        assertTrue(Logic.shouldNotify(notRecorded, ReminderType.PAY_LAST, now))
    }
}
