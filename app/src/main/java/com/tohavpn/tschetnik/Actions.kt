package com.tohavpn.tschetnik

import android.content.Context

/** Действия с данными: изменить хранилище и перепоставить напоминания. */
object Actions {

    fun mutate(context: Context, transform: (List<Service>) -> List<Service>) {
        Repo.update(context, transform)
        Reminders.syncAll(context)
    }

    fun delete(context: Context, serviceId: String) {
        Reminders.cancelAll(context, serviceId)
        Repo.update(context) { list -> list.filterNot { it.id == serviceId } }
    }

    /** Отметить/снять «оплачено» за текущий период. */
    fun togglePaid(context: Context, serviceId: String, now: Long) {
        val period = Logic.periodKey(now)
        mutate(context) { list ->
            list.map { s ->
                if (s.id == serviceId) {
                    if (s.paid.contains(period)) s.copy(paid = s.paid - period)
                    else s.copy(paid = s.paid + period)
                } else s
            }
        }
    }

    /** Отметить/снять «передано» за текущий период. */
    fun toggleHanded(context: Context, serviceId: String, now: Long) {
        val period = Logic.periodKey(now)
        mutate(context) { list ->
            list.map { s ->
                if (s.id == serviceId) {
                    if (s.handed.contains(period)) s.copy(handed = s.handed - period)
                    else s.copy(handed = s.handed + period)
                } else s
            }
        }
    }
}
