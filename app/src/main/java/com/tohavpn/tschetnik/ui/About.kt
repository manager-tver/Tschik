package com.tohavpn.tschetnik.ui

import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tohavpn.tschetnik.Notifications

/** Экран «О приложении». */
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    requestNotifications: () -> Unit
) {
    val context = LocalContext.current
    val granted = Notifications.granted(context)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        ScreenHeader("О приложении", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Text("TСчетчик", fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text("Версия 1.0", fontSize = 17.sp, color = MutedText)

            Spacer(Modifier.height(18.dp))
            Text(
                "Простая тетрадка для коммуналки: показания и напоминания. " +
                    "Газ, вода, свет, интернет, телефон — у каждой услуги свои даты " +
                    "записи показаний и оплаты.",
                fontSize = 19.sp
            )

            Spacer(Modifier.height(14.dp))
            Text(
                "Всё хранится только на этом телефоне, в обычных SharedPreferences " +
                    "приложения. Без аккаунтов, серверов, аналитики и шифрования. " +
                    "Интернет приложению не нужен.",
                fontSize = 19.sp
            )

            Spacer(Modifier.height(14.dp))
            Text(
                "Напоминания: в выбранный день — «запишите показания», в начале периода — " +
                    "«пора оплатить», в последний день — повтор, если не отмечено «оплачено».",
                fontSize = 19.sp
            )

            Spacer(Modifier.height(18.dp))
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "Xiaomi, Redmi и другие китайские телефоны",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Разрешите автозапуск приложения и уведомления в настройках батареи — " +
                            "иначе Android может не показать напоминания.",
                        fontSize = 18.sp
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            if (granted) {
                Text(
                    "Уведомления разрешены — напоминания приходят.",
                    fontSize = 18.sp,
                    color = Color(0xFF1B7A43)
                )
            } else {
                Text(
                    "Уведомления выключены — напоминания приходить не будут.",
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.error
                )
                Spacer(Modifier.height(10.dp))
                BigButton(
                    if (Build.VERSION.SDK_INT >= 33) "Разрешить уведомления"
                    else "Открыть настройки уведомлений"
                ) {
                    if (Build.VERSION.SDK_INT >= 33) requestNotifications()
                    else openNotificationSettings(context)
                }
            }

            Spacer(Modifier.height(30.dp))
            TohaVpnBlock()
            Spacer(Modifier.height(28.dp))
        }
    }
}
