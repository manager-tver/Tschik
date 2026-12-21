package com.tohavpn.tschetnik

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import com.tohavpn.tschetnik.ui.AppRoot

/**
 * Единственная Activity. Сразу показывает главный экран — без сплэшей,
 * без аккаунтов, без сети.
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Repo.init(this)
        Reminders.syncAll(this)

        val activity = this
        setContent {
            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { }

            LaunchedEffect(Unit) {
                if (Notifications.autoAskNeeded(activity)) {
                    Notifications.markAsked(activity)
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }

            AppRoot(
                requestNotifications = {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            )
        }
    }
}
