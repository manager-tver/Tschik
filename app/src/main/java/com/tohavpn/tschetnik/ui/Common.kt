package com.tohavpn.tschetnik.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tohavpn.tschetnik.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val GrayText = Color(0xFF6B7280)

/** Большая кнопка во всю ширину. */
@Composable
fun BigButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().height(48.dp)
    ) {
        Text(text, fontSize = 17.sp)
    }
}

/** Большая контурная кнопка во всю ширину. */
@Composable
fun BigOutlinedButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().height(48.dp)
    ) {
        Text(text, fontSize = 17.sp)
    }
}

/** Цветной «пилюльный» статус: записано/не записано, оплачено/не оплачено. */
@Composable
fun StatusChip(text: String, ok: Boolean) {
    val bg = if (ok) Color(0xFFDFF5E8) else Color(0xFFFFE7E7)
    val fg = if (ok) Color(0xFF1B7A43) else Color(0xFFC62828)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(text, color = fg, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    }
}

/** Шапка экрана с кнопкой «Назад». */
@Composable
fun ScreenHeader(title: String, onBack: (() -> Unit)? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        if (onBack != null) {
            TextButton(onClick = onBack) {
                Text("← Назад", fontSize = 18.sp)
            }
            Spacer(Modifier.width(4.dp))
        }
        Text(
            title,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            modifier = Modifier.weight(1f)
        )
    }
}

/** Блок TohaVpn: прикреплённый круглый логотип и подпись. */
@Composable
fun TohaVpnBlock() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp)
    ) {
        Image(
            painter = painterResource(R.drawable.tohavpn_logo),
            contentDescription = "TohaVpn",
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "TohaVpn создаёт сайты и приложения",
            fontSize = 17.sp,
            textAlign = TextAlign.Center,
            color = GrayText
        )
    }
}

/** Выбор из двух вариантов (например, 1 или 2 счётчика). */
@Composable
fun RowScope.SelectChip(text: String, selected: Boolean, onClick: () -> Unit) {
    if (selected) {
        Button(onClick = onClick, modifier = Modifier.weight(1f).height(48.dp)) {
            Text(text, fontSize = 17.sp)
        }
    } else {
        OutlinedButton(onClick = onClick, modifier = Modifier.weight(1f).height(48.dp)) {
            Text(text, fontSize = 17.sp)
        }
    }
}

fun fmtDate(millis: Long): String =
    SimpleDateFormat("dd.MM.yyyy", Locale("ru")).format(Date(millis))

fun fmtMonth(millis: Long): String {
    val raw = SimpleDateFormat("LLLL yyyy", Locale("ru")).format(Date(millis))
    return raw.replaceFirstChar { ch ->
        if (ch.isLowerCase()) ch.titlecase(Locale("ru")) else ch.toString()
    }
}

/** Середина текущего дня — дата показания по умолчанию. */
fun todayNoon(): Long {
    val c = Calendar.getInstance()
    c.set(Calendar.HOUR_OF_DAY, 12)
    c.set(Calendar.MINUTE, 0)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}

/** Открыть системные настройки уведомлений приложения. */
fun openNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= 26) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        )
    }
    try {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    } catch (e: Exception) {
        // Настройки не открылись — ничего страшного.
    }
}

internal val MutedText = GrayText
