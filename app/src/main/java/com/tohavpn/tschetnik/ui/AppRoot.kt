package com.tohavpn.tschetnik.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/**
 * Навигация по четырём экранам: Главная → Услуга → Настройки услуги, плюс «О приложении».
 * Состояние хранится в строке, чтобы пережить поворот/пересоздание Activity.
 */
@Composable
fun AppRoot(requestNotifications: () -> Unit) {
    var nav by rememberSaveable { mutableStateOf("home") }

    fun back() {
        nav = when {
            nav == "about" -> "home"
            nav.startsWith("svc:") -> "home"
            nav.startsWith("set:") -> {
                val id = nav.substringAfter("set:")
                if (id.isEmpty()) "home" else "svc:$id"
            }
            else -> "home"
        }
    }

    BackHandler(enabled = nav != "home") { back() }

    AppTheme {
        when {
            nav == "home" -> HomeScreen(
                onOpenService = { nav = "svc:$it" },
                onOpenSettings = { id ->
                    nav = if (id == null) "set:" else "set:$id"
                },
                onOpenAbout = { nav = "about" },
                requestNotifications = requestNotifications
            )

            nav == "about" -> AboutScreen(
                onBack = { nav = "home" },
                requestNotifications = requestNotifications
            )

            nav.startsWith("svc:") -> ServiceScreen(
                serviceId = nav.substringAfter("svc:"),
                onBack = { nav = "home" },
                onOpenSettings = { nav = "set:${nav.substringAfter("svc:")}" }
            )

            nav.startsWith("set:") -> SettingsScreen(
                serviceId = nav.substringAfter("set:").ifEmpty { null },
                onDone = { back() },
                onCancel = { back() }
            )

            else -> HomeScreen(
                onOpenService = { nav = "svc:$it" },
                onOpenSettings = { id ->
                    nav = if (id == null) "set:" else "set:$id"
                },
                onOpenAbout = { nav = "about" },
                requestNotifications = requestNotifications
            )
        }
    }
}
