package com.tohavpn.tschetnik

import java.util.Calendar
import java.util.Locale

/** Типы напоминаний. */
enum class ReminderType {
    /** «Запишите показания» — в день записи. */
    READING,

    /** «Пора оплатить» — в первый день периода оплаты. */
    PAY_START,

    /** «Последний день оплаты» — в последний день периода, если не отмечено «оплачено». */
    PAY_LAST
}

/**
 * Чистая логика дат, периодов и расчёта расхода.
 * Без зависимостей от Android — проверяется юнит-тестами.
 */
object Logic {

    /** Напоминания приходят в этот час (по времени устройства). */
    const val REMINDER_HOUR = 19

    /** Ключ периода: "yyyy-MM". */
    fun periodKey(millis: Long): String {
        val c = Calendar.getInstance()
        c.timeInMillis = millis
        return String.format(Locale.US, "%04d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1)
    }

    fun daysInMonth(year: Int, month0: Int): Int {
        val c = Calendar.getInstance()
        c.clear()
        c.set(year, month0, 1)
        return c.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    /** Попадает ли число месяца в период оплаты. Поддерживает «переход» через месяц: с 28 по 5. */
    fun inPayWindow(day: Int, from: Int, to: Int): Boolean =
        if (from <= to) day in from..to else day >= from || day <= to

    fun readingsInPeriod(service: Service, period: String): List<Reading> =
        service.readings.filter { periodKey(it.date) == period }

    /** Внесены ли показания в текущем периоде. */
    fun isRecorded(service: Service, now: Long): Boolean =
        service.hasMeter && readingsInPeriod(service, periodKey(now)).isNotEmpty()

    fun isPaid(service: Service, now: Long): Boolean =
        service.paid.contains(periodKey(now))

    fun isHanded(service: Service, now: Long): Boolean =
        service.handed.contains(periodKey(now))

    fun sortedDesc(service: Service): List<Reading> =
        service.readings.sortedByDescending { it.date }

    fun latest(service: Service): Reading? =
        service.readings.maxByOrNull { it.date }

    /** Расход между двумя последними показаниями. */
    data class Usage(val d1: Int?, val d2: Int?, val valid: Boolean)

    fun usage(service: Service): Usage {
        if (!service.hasMeter) return Usage(null, null, false)
        val sorted = service.readings.sortedBy { it.date }
        if (sorted.size < 2) return Usage(null, null, false)
        val prev = sorted[sorted.size - 2]
        val last = sorted[sorted.size - 1]
        val d1 = last.v1 - prev.v1
        val d2 = if (service.counters > 1) last.v2 - prev.v2 else null
        return Usage(d1, d2, d1 >= 0 && (d2 == null || d2 >= 0))
    }

    /** Какие напоминания включены у услуги. */
    fun reminderTypes(service: Service): List<ReminderType> {
        if (!service.enabled) return emptyList()
        val list = mutableListOf<ReminderType>()
        if (service.hasMeter) list.add(ReminderType.READING)
        list.add(ReminderType.PAY_START)
        list.add(ReminderType.PAY_LAST)
        return list
    }

    /** Нужно ли показывать уведомление в момент времени [at]. */
    fun shouldNotify(service: Service, type: ReminderType, at: Long): Boolean {
        if (!service.enabled) return false
        return when (type) {
            ReminderType.READING -> service.hasMeter && !isRecorded(service, at)
            ReminderType.PAY_START -> !isPaid(service, at)
            ReminderType.PAY_LAST -> !isPaid(service, at)
        }
    }

    /**
     * Ближайшее время срабатывания напоминания после [now] (или null, если не нужно).
     * Дни 29–31 пропускаются в месяцах, где таких чисел нет.
     */
    fun nextFire(service: Service, type: ReminderType, now: Long): Long? {
        if (!service.enabled) return null
        val day = when (type) {
            ReminderType.READING -> {
                if (!service.hasMeter) return null
                service.readingDay
            }
            ReminderType.PAY_START -> service.payFrom
            ReminderType.PAY_LAST -> service.payTo
        }
        val cur = Calendar.getInstance()
        cur.timeInMillis = now
        var year = cur.get(Calendar.YEAR)
        var month = cur.get(Calendar.MONTH)
        for (attempt in 0 until 14) {
            if (day in 1..daysInMonth(year, month)) {
                val cand = Calendar.getInstance()
                cand.clear()
                cand.set(year, month, day, REMINDER_HOUR, 0, 0)
                val time = cand.timeInMillis
                if (time > now && shouldNotify(service, type, time)) {
                    return time
                }
            }
            month++
            if (month > 11) {
                month = 0
                year++
            }
        }
        return null
    }
}
