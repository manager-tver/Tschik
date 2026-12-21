package com.tohavpn.tschetnik

import android.app.Application

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Reminders.createChannel(this)
        Repo.init(this)
        Reminders.syncAll(this)
    }
}
