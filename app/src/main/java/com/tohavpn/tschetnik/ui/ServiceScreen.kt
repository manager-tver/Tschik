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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
 * история с возможностью исправить или удалить запись, «передал», «оплатил».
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

    // Исправление и удаление записи из истории
    var editing by remember(serviceId) { mutableStateOf<Reading?>(null) }
    var editV1 by remember(serviceId) { mutableStateOf("") }
    var editV2 by remember(serviceId) { mutableStateOf("") }
    var editDate by remember(serviceId) { mutableStateOf(0L) }
    var editError by remember(serviceId) { mutableStateOf<String?>(null) }
    var editWarn by remember(serviceId) { mutableStateOf(false) }
    var showEditPicker by remember(serviceId) { mutableStateOf(false) }
    var deleting by remember(serviceId) { mutableStateOf<Reading?>(null) }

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

    fun startEdit(target: Reading) {
        editing = target
        editV1 = target.v1.toString()
        editV2 = target.v2.toString()
        editDate = target.date
        editError = null
        editWarn = false
    }

    fun saveEdit(target: Reading) {
        val v1 = editV1.trim().toIntOrNull()
        if (v1 == null) {
            editError = "Введите показание числом"
            return
        }
        var v2 = 0
        if (service.counters > 1) {
            val parsed = editV2.trim().toIntOrNull()
            if (parsed == null) {
                editError = "Введите оба показания числом"
                return
            }
            v2 = parsed
        }
        if (!editWarn) {
            val asc = service.readings.sortedBy { it.date }
            val idx = asc.indexOfFirst { it === target }
            val prev = if (idx > 0) asc[idx - 1] else null
            if (prev != null && (v1 < prev.v1 || (service.counters > 1 && v2 < prev.v2))) {
                editWarn = true
                editError = null
                return
            }
        }
        val updated = Reading(editDate, v1, v2)
        Actions.mutate(context) { list ->
            list.map { s ->
                if (s.id == serviceId) {
                    s.copy(readings = s.readings.map { r -> if (r === target) updated else r })
                } else s
            }
        }
        editing = null
    }

    fun deleteReading(target: Reading) {
        Actions.mutate(context) { list ->
            list.map { s ->
                if (s.id == serviceId) {
                    s.copy(readings = s.readings.filterNot { r -> r === target })
                } else s
            }
        }
        deleting = null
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
                    Text("Сохранить всё равно", fontSize = 16.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLower = null }) {
                    Text("Отмена", fontSize = 16.sp)
                }
            }
        )
    }

    // Диалог исправления показания из истории
    val editingNow = editing
    if (editingNow != null) {
        if (showEditPicker) {
            LaunchedEffect(showEditPicker) {
                val base = Calendar.getInstance()
                base.timeInMillis = editDate
                val picker = DatePickerDialog(
                    context,
                    { _, y, m, d ->
                        val picked = Calendar.getInstance()
                        picked.clear()
                        picked.set(y, m, d, 12, 0, 0)
                        editDate = picked.timeInMillis
                        showEditPicker = false
                    },
                    base.get(Calendar.YEAR),
                    base.get(Calendar.MONTH),
                    base.get(Calendar.DAY_OF_MONTH)
                )
                picker.setOnDismissListener { showEditPicker = false }
                picker.show()
            }
        }

        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Изменить показание") },
            text = {
                Column(Modifier.fillMaxWidth()) {
                    TextButton(onClick = { showEditPicker = true }) {
                        Text("Дата: ${fmtDate(editDate)}", fontSize = 16.sp)
                    }
                    OutlinedTextField(
                        value = editV1,
                        onValueChange = {
                            editV1 = it
                            editError = null
                            editWarn = false
                        },
                        label = {
                            Text(
                                if (service.counters > 1) "День" else "Показание",
                                fontSize = 16.sp
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Medium),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (service.counters > 1) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = editV2,
                            onValueChange = {
                                editV2 = it
                                editError = null
                                editWarn = false
                            },
                            label = { Text("Ночь", fontSize = 16.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Medium),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    editError?.let { msg ->
                        Spacer(Modifier.height(8.dp))
                        Text(msg, fontSize = 15.sp, color = MaterialTheme.colorScheme.error)
                    }
                    if (editWarn) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Новое показание меньше предыдущего. " +
                                "Если цифры верны — сохраните всё равно.",
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { saveEdit(editingNow) }) {
                    Text(
                        if (editWarn) "Сохранить всё равно" else "Сохранить",
                        fontSize = 16.sp
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { editing = null }) {
                    Text("Отмена", fontSize = 16.sp)
                }
            }
        )
    }

    // Подтверждение удаления показания из истории
    val deletingNow = deleting
    if (deletingNow != null) {
        val numbers =
            if (service.counters > 1) "День ${deletingNow.v1} · Ночь ${deletingNow.v2}"
            else "${deletingNow.v1}"
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Удалить показание?") },
            text = {
                Text(
                    "Запись «$numbers» от ${fmtDate(deletingNow.date)} будет удалена. " +
                        "Расход пересчитается."
                )
            },
            confirmButton = {
                TextButton(onClick = { deleteReading(deletingNow) }) {
                    Text("Удалить", fontSize = 16.sp, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) {
                    Text("Отмена", fontSize = 16.sp)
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
                        usage.d1 == null -> Text(
                            "Расход: появится после следующей записи",
                            fontSize = 19.sp,
                            color = MutedText
                        )

                        !usage.valid -> Text(
                            "Расход: —",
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
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Два поля — только для двухтарифного счётчика (день/ночь, Т1/Т2). " +
                            "Если у вас обычный счётчик, выберите «1 счётчик» в настройках " +
                            "этой услуги — останется одно поле.",
                        fontSize = 16.sp,
                        color = MutedText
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

            Spacer(Modifier.height(22.dp))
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
                Spacer(Modifier.height(22.dp))
                Text("История", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Неверную запись можно исправить или удалить.",
                    fontSize = 16.sp,
                    color = MutedText
                )
                Spacer(Modifier.height(8.dp))

                val sorted = Logic.sortedDesc(service)
                if (sorted.isEmpty()) {
                    Text("Пока нет записей.", fontSize = 18.sp, color = MutedText)
                } else {
                    for ((index, reading) in sorted.withIndex()) {
                        val ascIndex = sorted.size - 1 - index
                        val prev = if (ascIndex > 0) sorted[ascIndex - 1] else null
                        HistoryRow(
                            service = service,
                            reading = reading,
                            prev = prev,
                            onEdit = { startEdit(it) },
                            onDelete = { deleting = it }
                        )
                        Spacer(Modifier.height(14.dp))
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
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
        modifier = modifier.height(48.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (active) Color(0xFF43A047)
            else MaterialTheme.colorScheme.primary
        )
    ) {
        Text(text, fontSize = 16.sp)
    }
}

@Composable
private fun HistoryRow(
    service: Service,
    reading: Reading,
    prev: Reading?,
    onEdit: (Reading) -> Unit,
    onDelete: (Reading) -> Unit
) {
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

        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { onEdit(reading) },
                modifier = Modifier.height(44.dp)
            ) {
                Text("Изменить", fontSize = 15.sp)
            }
            OutlinedButton(
                onClick = { onDelete(reading) },
                modifier = Modifier.height(44.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text("Удалить", fontSize = 15.sp)
            }
        }
    }
}
