package com.tohavpn.tschetnik

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import org.json.JSONArray
import org.json.JSONObject

/**
 * Хранилище услуг: обычный SharedPreferences (MODE_PRIVATE) с JSON внутри.
 * Без серверов, без шифрования, без аккаунтов — данные только на телефоне.
 */
object Repo {
    private const val PREFS = "tschetnik_data"
    private const val KEY_SERVICES = "services"

    private val state = mutableStateOf<List<Service>?>(null)

    fun all(): List<Service> = state.value ?: emptyList()

    fun get(id: String): Service? = state.value?.find { it.id == id }

    fun init(context: Context) {
        if (state.value != null) return
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = sp.getString(KEY_SERVICES, null)
        val list = if (raw == null) {
            Defaults.services()
        } else {
            try {
                parse(raw)
            } catch (e: Exception) {
                Defaults.services()
            }
        }
        state.value = list
        if (raw == null) persist(context)
    }

    fun update(context: Context, transform: (List<Service>) -> List<Service>) {
        val current = state.value ?: emptyList()
        state.value = transform(current)
        persist(context)
    }

    private fun persist(context: Context) {
        val arr = JSONArray()
        for (service in state.value ?: emptyList()) {
            arr.put(toJson(service))
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SERVICES, arr.toString())
            .apply()
    }

    private fun toJson(service: Service): JSONObject = JSONObject().apply {
        put("id", service.id)
        put("name", service.name)
        put("hasMeter", service.hasMeter)
        put("counters", service.counters)
        put("readingDay", service.readingDay)
        put("payFrom", service.payFrom)
        put("payTo", service.payTo)
        put("enabled", service.enabled)
        val readings = JSONArray()
        for (r in service.readings) {
            readings.put(
                JSONObject().apply {
                    put("date", r.date)
                    put("v1", r.v1)
                    put("v2", r.v2)
                }
            )
        }
        put("readings", readings)
        put("paid", JSONArray(service.paid.toList()))
        put("handed", JSONArray(service.handed.toList()))
    }

    private fun parse(raw: String): List<Service> {
        val arr = JSONArray(raw)
        val out = ArrayList<Service>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val readings = ArrayList<Reading>()
            val rd = o.optJSONArray("readings")
            if (rd != null) {
                for (j in 0 until rd.length()) {
                    val r = rd.getJSONObject(j)
                    readings.add(Reading(r.getLong("date"), r.getInt("v1"), r.optInt("v2", 0)))
                }
            }
            out.add(
                Service(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    hasMeter = o.optBoolean("hasMeter", true),
                    counters = o.optInt("counters", 1).coerceIn(0, 2),
                    readingDay = o.optInt("readingDay", 15).coerceIn(1, 31),
                    payFrom = o.optInt("payFrom", 12).coerceIn(1, 31),
                    payTo = o.optInt("payTo", 15).coerceIn(1, 31),
                    enabled = o.optBoolean("enabled", true),
                    readings = readings,
                    paid = toStringSet(o.optJSONArray("paid")),
                    handed = toStringSet(o.optJSONArray("handed"))
                )
            )
        }
        return out
    }

    private fun toStringSet(arr: JSONArray?): Set<String> {
        if (arr == null) return emptySet()
        val out = LinkedHashSet<String>()
        for (i in 0 until arr.length()) {
            out.add(arr.getString(i))
        }
        return out
    }
}
