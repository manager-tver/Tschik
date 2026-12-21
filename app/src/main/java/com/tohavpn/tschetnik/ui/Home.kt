package com.tohavpn.tschetnik.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tohavpn.tschetnik.Actions
import com.tohavpn.tschetnik.Logic
import com.tohavpn.tschetnik.Notifications
import com.tohavpn.tschetnik.Repo
import com.tohavpn.tschetnik.Service

/**
 * Главный экран: список услуг, последние цифры, расход,
 * записано/не записано, оплачено/не оплачено, крупные кнопки.
 */
@Composable
fun HomeScreen(
    onOpenService: (String) -> Unit,
    onOpenSettings: (String?) -> Unit,
    onOpenAbout: () -> Unit,
    requestNotifications: () -> Unit
) {
    val context = LocalContext.current
    val services = Repo.all()
    val now = System.currentTimeMillis()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF1B2140))
                .padding(horizontal = 20.dp, vertical = 22.dp)
        ) {
            Text("TСчетчик", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(fmtMonth(now), color = Color(0xFFB9C0E0), fontSize = 18.sp)
        }

        if (!Notifications.granted(context)) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "Напоминания не приходят: уведомления выключены.",
                        fontSize = 18.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    BigButton(
                        if (Build.VERSION.SDK_INT >= 33) "Разрешить уведомления"
                        else "Открыть настройки уведомлений"
                    ) {
                        if (Build.VERSION.SDK_INT >= 33) requestNotifications()
                        else openNotificationSettings(context)
                    }
                }
            }
        }

        if (services.isEmpty()) {
            Text(
                "Пока нет услуг. Добавьте первую кнопкой внизу.",
                fontSize = 19.sp,
                color = MutedText,
                modifier = Modifier.padding(24.dp)
            )
        }

        for (service in services) {
            ServiceCard(
                service = service,
                now = now,
                onOpen = { onOpenService(service.id) },
                onTogglePaid = { Actions.togglePaid(context, service.id, now) }
            )
        }

        Spacer(Modifier.height(28.dp))
        TohaVpnBlock()
        Spacer(Modifier.height(16.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            BigOutlinedButton("О приложении", onClick = onOpenAbout)
            Spacer(Modifier.height(10.dp))
            BigButton("Добавить услугу") { onOpenSettings(null) }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ServiceCard(
    service: Service,
    now: Long,
    onOpen: () -> Unit,
    onTogglePaid: () -> Unit
) {
    val recorded = Logic.isRecorded(service, now)
    val paid = Logic.isPaid(service, now)
    val handed = Logic.isHanded(service, now)
    val usage = Logic.usage(service)
    val latest = Logic.latest(service)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clickable(onClick = onOpen)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    service.name,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    modifier = Modifier.weight(1f)
                )
                if (!service.enabled) {
                    StatusChip("выключена", ok = false)
                }
            }
            Spacer(Modifier.height(8.dp))

            if (service.hasMeter) {
                if (latest == null) {
                    Text("Показаний пока нет", fontSize = 19.sp, color = MutedText)
                } else {
                    val numbers =
                        if (service.counters > 1) "День ${latest.v1} · Ночь ${latest.v2}"
                        else "${latest.v1}"
                    Text(
                        "Показания: $numbers",
                        fontSize = 25.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text("от ${fmtDate(latest.date)}", fontSize = 15.sp, color = MutedText)
                    Spacer(Modifier.height(6.dp))
                    val usageText = when {
                        usage.d1 == null -> "Расход: после следующей записи"
                        !usage.valid -> "Расход: —"
                        service.counters > 1 -> "Расход: день ${usage.d1} · ночь ${usage.d2}"
                        else -> "Расход: ${usage.d1}"
                    }
                    Text(usageText, fontSize = 19.sp)
                }
            } else {
                Text(
                    "Оплата: с ${service.payFrom} по ${service.payTo} число",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                if (service.hasMeter) {
                    StatusChip(if (recorded) "записано" else "не записано", recorded)
                    StatusChip(if (handed) "передано" else "не передано", handed)
                }
                StatusChip(if (paid) "оплачено" else "не оплачено", paid)
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onOpen,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text(
                        if (service.hasMeter) "Показания" else "Открыть",
                        fontSize = 16.sp
                    )
                }
                Button(
                    onClick = onTogglePaid,
                    modifier = Modifier.weight(1f).height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (paid) Color(0xFF43A047)
                        else MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text(
                        if (paid) "Оплачено ✓" else "Оплатил",
                        fontSize = 16.sp
                    )
                }
            }
        }
    }
}
