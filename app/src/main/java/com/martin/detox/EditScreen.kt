@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.martin.detox

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private fun parseNumber(s: String): Double? = s.trim().replace(',', '.').replace(" ", "").takeIf { it.isNotEmpty() }?.toDoubleOrNull()

private fun plain(v: Double) = if (v == kotlin.math.floor(v)) v.toLong().toString() else v.toString()

@Composable
fun EditScreen(dao: DetoxDao, id: Long?, back: () -> Unit, onCreated: (Long) -> Unit) {
    val existing by remember(id) { if (id == null) kotlinx.coroutines.flow.flowOf(null) else dao.habit(id) }.collectAsState(initial = null)
    if (id != null && existing == null) return
    // Keyed on the loaded habit so fields start from its values once it arrives.
    key(existing?.id) { EditForm(dao, existing, back, onCreated) }
}

@Composable
private fun EditForm(dao: DetoxDao, existing: Habit?, back: () -> Unit, onCreated: (Long) -> Unit) {
    val zone = ZoneId.systemDefault()
    var kind by remember { mutableStateOf(existing?.kind ?: Kind.POUCHES) }
    var name by remember { mutableStateOf(existing?.name ?: kind.label) }
    var unit by remember { mutableStateOf(existing?.unit ?: kind.unit) }
    var perDay by remember { mutableStateOf(existing?.perDay?.let(::plain) ?: plain(kind.perDayHint)) }
    var cost by remember { mutableStateOf(existing?.costPerDay?.let(::plain) ?: "") }
    var reason by remember { mutableStateOf(existing?.reason ?: "") }
    var start by remember { mutableStateOf(Instant.ofEpochMilli(existing?.startedAt ?: System.currentTimeMillis()).atZone(zone).toLocalDateTime().withSecond(0).withNano(0)) }
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val perDayValue = parseNumber(perDay)
    val costValue = if (cost.isBlank()) 0.0 else parseNumber(cost)
    val startMs = start.atZone(zone).toInstant().toEpochMilli()
    val inFuture = startMs > System.currentTimeMillis()
    val valid = name.isNotBlank() && perDayValue != null && perDayValue >= 0 && costValue != null && costValue >= 0 && !inFuture

    Scaffold(
        containerColor = Bg,
        topBar = {
            TopAppBar(
                title = { Text(if (existing == null) "New detox" else "Edit", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Bg),
            )
        },
        bottomBar = {
            Button(
                onClick = {
                    val h = Habit(existing?.id ?: 0, kind, name.trim(), startMs, perDayValue!!, unit.trim().ifEmpty { kind.unit }, costValue!!, reason.trim())
                    scope.launch {
                        val newId = dao.upsertHabit(h)
                        if (existing == null) onCreated(newId) else back()
                    }
                },
                enabled = valid,
                colors = ButtonDefaults.buttonColors(containerColor = Good, contentColor = Color(0xFF052E1F)),
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).height(54.dp),
            ) { Text(if (existing == null) "Start detox" else "Save", fontWeight = FontWeight.Bold) }
        },
    ) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("What are you quitting?", color = Muted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Kind.entries.forEach { k ->
                    val selected = k == kind
                    Row(
                        Modifier.clip(MaterialTheme.shapes.small)
                            .then(if (selected) Modifier.background(k.brush()) else Modifier.background(CardBg).border(1.dp, CardBorder, MaterialTheme.shapes.small))
                            .clickable {
                                // Defaults follow the kind until the user types their own.
                                if (name == kind.label) name = k.label
                                if (unit == kind.unit) unit = k.unit
                                if (perDay == plain(kind.perDayHint)) perDay = plain(k.perDayHint)
                                kind = k
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(k.emoji, fontSize = 18.sp)
                        Text("  ${k.label}", color = Color.White, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true)
            Text("Last time you used it", color = Muted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pickDate = true }, Modifier.weight(1f)) { Text(start.format(DateTimeFormatter.ofPattern("d. M. yyyy"))) }
                OutlinedButton(onClick = { pickTime = true }, Modifier.weight(1f)) { Text(start.format(DateTimeFormatter.ofPattern("HH:mm"))) }
            }
            if (inFuture) Text("The quit time can't be in the future.", color = Bad, style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(perDay, { perDay = it }, Modifier.weight(1f), label = { Text("Per day before") }, singleLine = true,
                    isError = perDayValue == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(unit, { unit = it }, Modifier.weight(1f), label = { Text("Unit") }, singleLine = true)
            }
            OutlinedTextField(cost, { cost = it }, Modifier.fillMaxWidth(), label = { Text("Money spent per day (Kč)") }, singleLine = true,
                isError = costValue == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                supportingText = { Text("e.g. a can of 20 pouches for 150 Kč, half a can a day = 75") })
            OutlinedTextField(reason, { reason = it }, Modifier.fillMaxWidth(), label = { Text("Why are you quitting?") }, minLines = 3,
                supportingText = { Text("Shown when a craving hits.") })
            Spacer(Modifier.height(8.dp))
        }
    }

    if (pickDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = start.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { start = LocalDateTime.of(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate(), start.toLocalTime()) }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
    if (pickTime) {
        val state = rememberTimePickerState(start.hour, start.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            confirmButton = { TextButton(onClick = { start = start.withHour(state.hour).withMinute(state.minute); pickTime = false }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text("Cancel") } },
            text = { TimePicker(state) },
        )
    }
}
