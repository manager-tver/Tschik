package com.tohavpn.tschetnik.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tohavpn.tschetnik.Actions
import com.tohavpn.tschetnik.Defaults
import com.tohavpn.tschetnik.Repo
import com.tohavpn.tschetnik.Service

/**
 * Настройки услуги: название, дни записи показаний и период оплаты.
 * Для новой услуги (serviceId = null) — создание.
 */
@Composable
fun SettingsScreen(
    serviceId: String?,
    onDone: () -> Unit,
    onCancel: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val original = serviceId?.let { Repo.get(it) } ?: Defaults.newService().takeIf { serviceId == null }

    var name by remember(serviceId) { mutableStateOf(original?.name ?: "Новая услуга") }
    var enabled by remember(serviceId) { mutableStateOf(original?.enabled ?: true) }
    var hasMeter by remember(serviceId) { mutableStateOf(original?.hasMeter ?: true) }
    var counters by remember(serviceId) { mutableStateOf((original?.counters ?: 1).coerceIn(1, 2)) }
    var readingDay by remember(serviceId) { mutableStateOf((original?.readingDay ?: 15).coerceIn(1, 31)) }
    var payFrom by remember(serviceId) { mutableStateOf((original?.payFrom ?: 12).coerceIn(1, 31)) }
    var payTo by remember(serviceId) { mutableStateOf((original?.payTo ?: 15).coerceIn(1, 31)) }
    var errorText by remember(serviceId) { mutableStateOf<String?>(null) }
    var confirmDelete by remember(serviceId) { mutableStateOf(false) }

    fun save() {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            errorText = "Введите название услуги"
            return
        }
        val day = readingDay.coerceIn(1, 31)
        val from = payFrom.coerceIn(1, 31)
        val to = payTo.coerceIn(1, 31)
        val meterCounters = if (hasMeter) counters.coerceIn(1, 2) else 0

        if (serviceId == null) {
            val newService = Service(
                id = "s" + System.currentTimeMillis(),
                name = trimmed,
                hasMeter = hasMeter,
                counters = meterCounters,
                readingDay = day,
                payFrom = from,
                payTo = to,
                enabled = enabled,
                readings = emptyList(),
                paid = emptySet(),
                handed = emptySet()
            )
            Actions.mutate(context) { it + newService }
        } else {
            val id = serviceId
            Actions.mutate(context) { list ->
                list.map { s ->
                    if (s.id == id) {
                        s.copy(
                            name = trimmed,
                            hasMeter = hasMeter,
                            counters = meterCounters,
                            readingDay = day,
                            payFrom = from,
                            payTo = to,
                            enabled = enabled
                        )
                    } else s
                }
            }
        }
        onDone()
    }

    if (confirmDelete && serviceId != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Удалить услугу?") },
            text = { Text("«${name.trim()}» будет удалена вместе с показаниями. Отменить нельзя.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    Actions.delete(context, serviceId)
                    onDone()
                }) {
                    Text("Удалить", fontSize = 17.sp, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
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
        ScreenHeader(
            if (serviceId == null) "Новая услуга" else "Настройки услуги",
            onBack = onCancel
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Text("Название", fontSize = 18.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    errorText = null
                },
                singleLine = true,
                textStyle = TextStyle(fontSize = 22.sp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(18.dp))
            SwitchRow("Услуга включена", enabled) { enabled = it }
            Text(
                "Выключенные услуги не показывают напоминания.",
                fontSize = 16.sp,
                color = MutedText
            )

            Spacer(Modifier.height(18.dp))
            SwitchRow("Есть счётчик (показания)", hasMeter) {
                hasMeter = it
                if (it && counters < 1) counters = 1
            }
            if (!hasMeter) {
                Text(
                    "Только оплата — например, интернет или телефон.",
                    fontSize = 16.sp,
                    color = MutedText
                )
            }

            if (hasMeter) {
                Spacer(Modifier.height(18.dp))
                Text("Счётчиков", fontSize = 18.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SelectChip("1 счётчик", counters == 1) { counters = 1 }
                    SelectChip("2 — день/ночь", counters == 2) { counters = 2 }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Обычный счётчик — одно поле для показаний. «2 — день/ночь» — только для " +
                        "двухтарифного счётчика (на табло два числа, часто Т1 и Т2). " +
                        "Если деления на день и ночь нет — оставьте один.",
                    fontSize = 16.sp,
                    color = MutedText
                )

                Spacer(Modifier.height(18.dp))
                DayStepper(
                    label = "День записи показаний",
                    value = readingDay,
                    onChange = { readingDay = it }
                )
                Text(
                    "Показания записываем ${readingDay}-го числа.",
                    fontSize = 16.sp,
                    color = MutedText
                )
            }

            Spacer(Modifier.height(18.dp))
            Text("Оплата", fontSize = 18.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(8.dp))
            DayStepper(
                label = "Начало периода оплаты",
                value = payFrom,
                onChange = { payFrom = it }
            )
            DayStepper(
                label = "Последний день оплаты",
                value = payTo,
                onChange = { payTo = it }
            )
            Text(
                "Оплата: с $payFrom по $payTo число" +
                    if (payFrom > payTo) " (с конца месяца на начало)" else "",
                fontSize = 16.sp,
                color = MutedText
            )

            errorText?.let { msg ->
                Spacer(Modifier.height(12.dp))
                Text(msg, fontSize = 17.sp, color = MaterialTheme.colorScheme.error)
            }

            Spacer(Modifier.height(24.dp))
            BigButton("Сохранить") { save() }
            Spacer(Modifier.height(10.dp))
            BigOutlinedButton("Отмена", onClick = onCancel)

            if (serviceId != null) {
                Spacer(Modifier.height(28.dp))
                TextButton(
                    onClick = { confirmDelete = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Удалить услугу",
                        fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(label, fontSize = 19.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun DayStepper(label: String, value: Int, onChange: (Int) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(label, fontSize = 18.sp, modifier = Modifier.weight(1f))
        OutlinedButton(
            onClick = { onChange(if (value <= 1) 31 else value - 1) },
            modifier = Modifier.height(48.dp)
        ) {
            Text("−", fontSize = 24.sp)
        }
        Text(
            "$value",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(56.dp)
        )
        OutlinedButton(
            onClick = { onChange(if (value >= 31) 1 else value + 1) },
            modifier = Modifier.height(48.dp)
        ) {
            Text("+", fontSize = 24.sp)
        }
    }
}
