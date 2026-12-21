package com.tohavpn.tschetnik

/** Одна запись показаний. date — день внесения (миллисекунды), v1/v2 — счётчики (день/ночь). */
data class Reading(val date: Long, val v1: Int, val v2: Int)

/**
 * Услуга (газ, вода, свет, интернет, телефон…).
 * hasMeter=false — только оплата (интернет, телефон).
 * counters — количество счётчиков: 1 или 2 (день/ночь).
 * paid/handed — периоды "yyyy-MM", в которых отмечены «оплачено» / «передано».
 */
data class Service(
    val id: String,
    val name: String,
    val hasMeter: Boolean,
    val counters: Int,
    val readingDay: Int,
    val payFrom: Int,
    val payTo: Int,
    val enabled: Boolean,
    val readings: List<Reading>,
    val paid: Set<String>,
    val handed: Set<String>
)

/** Услуги по умолчанию при первом запуске. Всё можно переименовать, выключить и настроить. */
object Defaults {
    fun services(): List<Service> = listOf(
        service(
            id = "gas", name = "Газ",
            hasMeter = true, counters = 1, readingDay = 30,
            payFrom = 12, payTo = 15
        ),
        service(
            id = "water_cold", name = "Вода (холодная)",
            hasMeter = true, counters = 1, readingDay = 25,
            payFrom = 12, payTo = 15
        ),
        service(
            id = "water_hot", name = "Вода (горячая)",
            hasMeter = true, counters = 1, readingDay = 25,
            payFrom = 12, payTo = 15
        ),
        // Обычный (одноставочный) счётчик по умолчанию. Двухтарифный — «2 — день/ночь»
        // выбирается в настройках услуги.
        service(
            id = "light", name = "Свет",
            hasMeter = true, counters = 1, readingDay = 20,
            payFrom = 12, payTo = 15
        ),
        service(
            id = "internet", name = "Интернет",
            hasMeter = false, counters = 0, readingDay = 15,
            payFrom = 12, payTo = 15
        ),
        service(
            id = "phone", name = "Телефон",
            hasMeter = false, counters = 0, readingDay = 15,
            payFrom = 12, payTo = 15
        )
    )

    fun newService(): Service = service(
        id = "s" + System.currentTimeMillis(),
        name = "Новая услуга",
        hasMeter = true,
        counters = 1,
        readingDay = 15,
        payFrom = 12,
        payTo = 15
    )

    private fun service(
        id: String,
        name: String,
        hasMeter: Boolean,
        counters: Int,
        readingDay: Int,
        payFrom: Int,
        payTo: Int
    ): Service = Service(
        id = id,
        name = name,
        hasMeter = hasMeter,
        counters = counters,
        readingDay = readingDay,
        payFrom = payFrom,
        payTo = payTo,
        enabled = true,
        readings = emptyList(),
        paid = emptySet(),
        handed = emptySet()
    )
}
