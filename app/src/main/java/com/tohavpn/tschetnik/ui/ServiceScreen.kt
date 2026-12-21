package com.tohavpn.tschetnik.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tohavpn.tschetnik.Actions
import com.tohavpn.tschetnik.Logic
import com.tohavpn.tschetnik.Reading
import com.tohavpn.tschetnik.Repo
import com.tohavpn.tschetnik.Service
import java.util.Calendar

/**
 * Экран услуги: ввод показаний (с предупреждением, если меньше прошлого),
 * история, «передал», «оплатил», переход в настройки.
 */
@Composable
fun ServiceScreen(
    serviceId: String,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val service = Repo.get(serviceId)

    if (service == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    val now = System.currentTimeMillis()
    val latest = Logic.latest(service)
    val recorded = Logic.isRecorded(service, now)
    val paid = Logic.isPaid(service, now)
    val handed = Logic.isHanded(service, now)
    val usage = Logic.usage(service)

    var input1 by remember(serviceId) { mutableStateOf("") }
    var input2 by remember(serviceId) { mutableStateOf("") }
    var dateMs by remember(serviceId) { mutableStateOf(todayNoon()) }
    var errorText by remember(serviceId) { mutableStateOf<String?>(null) }
    var savedFlash by remember(serviceId) { mutableStateOf(false) }
    var confirmLower by remember(serviceId) { mutableStateOf<Pair<Int, Int>?>(null) }
    var showPicker by remember(serviceId) { mutableStateOf(false) }

    fun saveReading(v1: Int, v2: Int) {
        val newReading = Reading(dateMs, v1, v2)
        Actions.mutate(context) { list ->
            list.map { s ->
                if (s.id == serviceId) s.copy(readings = s.readings + newReading) else s
            }
        }
        input1 = ""
        input2 = ""
        errorText = null
        savedFlash = true
    }

    fun attemptSave() {
        savedFlash = false
        val v1 = input1.trim().toIntOrNull()
        if (v1 == null) {
            errorText = "Введите показание числом"
            return
        }
        var v2 = 0
        if (service.counters > 1) {
            val parsed = input2.trim().toIntOrNull()
            if (parsed == null) {
                errorText = "Введите оба показания числом"
                return
            }
            v2 = parsed
        }
        val prev = latest
        if (prev != null && (v1 < prev.v1 || (service.counters > 1 && v2 < prev.v2))) {
            confirmLower = v1 to v2
            return
        }
        errorText = null
        saveReading(v1, v2)
    }

    val pendingLower = confirmLower

    if (showPicker) {
        LaunchedEffect(showPicker) {
            val base = Calendar.getInstance()
            base.timeInMillis = dateMs
            val dialog = DatePickerDialog(
                context,
                { _, y, m, d ->
                    val picked = Calendar.getInstance()
                    picked.clear()
                    picked.set(y, m, d, 12, 0, 0)
                    dateMs = picked.timeInMillis
                    showPicker = false
                },
                base.get(Calendar.YEAR),
                base.get(Calendar.MONTH),
                base.get(Calendar.DAY_OF_MONTH)
            )
            dialog.setOnDismissListener { showPicker = false }
            dialog.show()
        }
    }

    if (pendingLower != null) {
        val prevText = latest?.let { "Предыдущее показание: ${it.v1}" } ?: ""
        AlertDialog(
            onDismissRequest = { confirmLower = null },
            title = { Text("Показание меньше предыдущего") },
            text = {
                Text(
                    "Новое показание ${pendingLower.first} меньше предыдущего. " +
                        "$prevText\nСохранить всё равно?"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmLower = null
                    saveReading(pendingLower.first, pendingLower.second)
                }) {
                    Text("Сохранить всё равно", fontSize = 17.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLower = null }) {
                    Text("Отмена", fontSize = 17.sp)
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        ScreenHeader(service.name, onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            if (service.hasMeter) {
                Text("Показания", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))

                if (latest == null) {
                    Text("Показаний пока нет — введите первые.", fontSize = 18.sp, color = MutedText)
                } else {
                    val numbers =
                        if (service.counters > 1) "День ${latest.v1} · Ночь ${latest.v2}"
                        else "${latest.v1}"
                    Text(numbers, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    Text("от ${fmtDate(latest.date)}", fontSize = 16.sp, color = MutedText)
                    Spacer(Modifier.height(6.dp))
                    when {
                        !usage.valid || usage.d1 == null -> Text(
                            "Расход: — (нужно два показания)",
                            fontSize = 19.sp,
                            color = MutedText
                        )

                        service.counters > 1 -> Text(
                            "Расход: день ${usage.d1} · ночь ${usage.d2}",
                            fontSize = 19.sp
                        )

                        else -> Text("Расход: ${usage.d1}", fontSize = 19.sp)
                    }
                    if (!usage.valid && usage.d1 != null) {
                        Text(
                            "Последнее показание меньше предыдущего — проверьте цифры.",
                            fontSize = 17.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                OutlinedTextField(
                    value = input1,
                    onValueChange = {
                        input1 = it
                        errorText = null
                        savedFlash = false
                    },
                    label = {
                        Text(if (service.counters > 1) "День" else "Показание", fontSize = 18.sp)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Medium),
                    modifier = Modifier.fillMaxWidth()
                )

                if (service.counters > 1) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = input2,
                        onValueChange = {
                            input2 = it
                            errorText = null
                            savedFlash = false
                        },
                        label = { Text("Ночь", fontSize = 18.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Medium),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(12.dp))
                BigOutlinedButton("Дата: ${fmtDate(dateMs)}") { showPicker = true }
                Spacer(Modifier.height(12.dp))
                BigButton("Записать показание") { attemptSave() }

                errorText?.let { msg ->
                    Spacer(Modifier.height(8.dp))
                    Text(msg, fontSize = 17.sp, color = MaterialTheme.colorScheme.error)
                }
                if (savedFlash) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Показание сохранено ✓",
                        fontSize = 18.sp,
                        color = Color(0xFF1B7A43)
                    )
                }
            } else {
                Text(
                    "У этой услуги нет счётчика — только оплата.",
                    fontSize = 19.sp,
                    color = MutedText
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Оплата: с ${service.payFrom} по ${service.payTo} число",
                    fontSize = 23.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(24.dp))
            Text("Отметки", fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (service.hasMeter) {
                    MarkButton(
                        text = if (handed) "Передано ✓" else "Передал",
                        active = handed,
                        modifier = Modifier.weight(1f)
                    ) { Actions.toggleHanded(context, serviceId, now) }
                }
                MarkButton(
                    text = if (paid) "Оплачено ✓" else "Оплатил",
                    active = paid,
                    modifier = Modifier.weight(1f)
                ) { Actions.togglePaid(context, serviceId, now) }
            }

            if (service.hasMeter) {
                Spacer(Modifier.height(24.dp))
                Text("История", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))

                val sorted = Logic.sortedDesc(service)
                if (sorted.isEmpty()) {
                    Text("Пока нет записей.", fontSize = 18.sp, color = MutedText)
                } else {
                    for ((index, reading) in sorted.withIndex()) {
                        val ascIndex = sorted.size - 1 - index
                        val prev = if (ascIndex > 0) sorted[ascIndex - 1] else null
                        HistoryRow(service, reading, prev)
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            BigOutlinedButton("Настройки услуги", onClick = onOpenSettings)
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun MarkButton(
    text: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(56.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (active) Color(0xFF43A047)
            else MaterialTheme.colorScheme.primary
        )
    ) {
        Text(text, fontSize = 17.sp)
    }
}

@Composable
private fun HistoryRow(service: Service, reading: Reading, prev: Reading?) {
    val d1 = if (prev != null) reading.v1 - prev.v1 else null
    val d2 = if (prev != null && service.counters > 1) reading.v2 - prev.v2 else null
    val valid = d1 == null || (d1 >= 0 && (d2 == null || d2 >= 0))

    Column(Modifier.fillMaxWidth()) {
        Text(fmtDate(reading.date), fontSize = 16.sp, color = MutedText)
        val numbers =
            if (service.counters > 1) "День ${reading.v1} · Ночь ${reading.v2}"
            else "${reading.v1}"
        Text(numbers, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        if (prev != null) {
            if (valid) {
                val delta =
                    if (service.counters > 1) "расход: +$d1 / +$d2"
                    else "расход: +$d1"
                Text(delta, fontSize = 17.sp, color = Color(0xFF1B7A43))
            } else {
                Text(
                    "меньше предыдущего показания",
                    fontSize = 17.sp,
                    color = MaterialTheme.colorScheme.error
                )
            }
        } else {
            Text("первое показание", fontSize = 17.sp, color = MutedText)
        }
    }
}
