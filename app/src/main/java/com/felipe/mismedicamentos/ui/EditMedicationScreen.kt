@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.felipe.mismedicamentos.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.felipe.mismedicamentos.alarm.formatNumber
import com.felipe.mismedicamentos.data.Medication
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val forms = listOf("Pastilla", "Cápsula", "Jarabe", "Gotas", "Inyección", "Inhalador", "Crema", "Parche", "Otro")
private val dayNames = listOf("L", "M", "X", "J", "V", "S", "D")
private val dateFmt = DateTimeFormatter.ofPattern("d MMM yyyy", Spanish)

private fun parseNum(s: String): Double? = s.trim().replace(',', '.').toDoubleOrNull()

@Composable
fun EditMedicationScreen(
    initial: Medication?,
    onClose: () -> Unit,
    onSave: (Medication) -> Unit,
    onDelete: (String) -> Unit,
) {
    val context = LocalContext.current
    val base = remember { initial ?: Medication() }

    var name by remember { mutableStateOf(base.name) }
    var dose by remember { mutableStateOf(base.dose) }
    var form by remember { mutableStateOf(base.form) }
    var instructions by remember { mutableStateOf(base.instructions) }
    val times = remember { mutableStateListOf<String>().apply { addAll(base.times) } }
    var everyDay by remember { mutableStateOf(base.days.isEmpty() || base.days.size == 7) }
    val days = remember { mutableStateListOf<Int>().apply { addAll(base.days) } }
    var startDate by remember { mutableStateOf(base.startDate) }
    var endDate by remember { mutableStateOf(base.endDate) }
    var trackStock by remember { mutableStateOf(base.stock != null) }
    var stockText by remember { mutableStateOf(base.stock?.let { formatNumber(it) } ?: "") }
    var unitsText by remember { mutableStateOf(formatNumber(base.unitsPerDose)) }
    var thresholdText by remember { mutableStateOf(formatNumber(base.refillThreshold)) }
    var active by remember { mutableStateOf(base.active) }
    var colorIndex by remember { mutableStateOf(base.colorIndex) }
    var repeatReminders by remember { mutableStateOf(base.repeatReminders) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showErrors by remember { mutableStateOf(false) }

    val nameError = name.isBlank()
    val timesError = times.isEmpty()
    val daysError = !everyDay && days.isEmpty()
    val stockError = trackStock && (parseNum(stockText) == null || parseNum(unitsText) == null || parseNum(thresholdText) == null)
    val valid = !nameError && !timesError && !daysError && !stockError

    fun pickTime(initialTime: String?, onPicked: (String) -> Unit) {
        val parts = (initialTime ?: "08:00").split(":")
        TimePickerDialog(
            context,
            { _, h, m -> onPicked(String.format(java.util.Locale.US, "%02d:%02d", h, m)) },
            parts[0].toInt(), parts[1].toInt(), true
        ).show()
    }

    fun pickDate(initialDate: LocalDate, onPicked: (LocalDate) -> Unit) {
        DatePickerDialog(
            context,
            { _, y, mo, d -> onPicked(LocalDate.of(y, mo + 1, d)) },
            initialDate.year, initialDate.monthValue - 1, initialDate.dayOfMonth
        ).show()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (initial == null) "Nuevo medicamento" else "Editar medicamento") },
                navigationIcon = {
                    IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") }
                },
                actions = {
                    if (initial != null) {
                        IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Eliminar") }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedTextField(
                value = name, onValueChange = { name = it },
                label = { Text("Nombre del medicamento *") },
                isError = showErrors && nameError,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = dose, onValueChange = { dose = it },
                label = { Text("Dosis (ej. 500 mg, 1 tableta, 10 ml)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            SectionTitle("Presentación")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                forms.forEach { f ->
                    FilterChip(selected = form == f, onClick = { form = f }, label = { Text(f) })
                }
            }

            OutlinedTextField(
                value = instructions, onValueChange = { instructions = it },
                label = { Text("Indicaciones (ej. con comida, en ayunas)") },
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider()
            SectionTitle("Horarios *")
            if (showErrors && timesError) {
                Text("Agrega al menos una hora.", color = MaterialTheme.colorScheme.error)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                times.sorted().forEach { t ->
                    InputChip(
                        selected = false,
                        onClick = {
                            pickTime(t) { newT ->
                                times.remove(t)
                                if (!times.contains(newT)) times.add(newT)
                            }
                        },
                        label = { Text(t, fontWeight = FontWeight.SemiBold) },
                        trailingIcon = {
                            Icon(
                                Icons.Filled.Close, "Quitar",
                                modifier = Modifier.size(18.dp).clickable { times.remove(t) }
                            )
                        }
                    )
                }
            }
            OutlinedButton(onClick = {
                pickTime(times.maxOrNull()) { t -> if (!times.contains(t)) times.add(t) }
            }) {
                Icon(Icons.Filled.Add, null)
                Spacer(Modifier.width(6.dp))
                Text("Agregar hora")
            }

            SectionTitle("Frecuencia")
            SwitchRow("Todos los días", everyDay) { everyDay = it }
            if (!everyDay) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    dayNames.forEachIndexed { i, label ->
                        val d = i + 1
                        val sel = days.contains(d)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .background(
                                    if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    CircleShape
                                )
                                .clickable { if (sel) days.remove(d) else days.add(d) }
                        ) {
                            Text(
                                label,
                                color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                if (showErrors && daysError) {
                    Text("Elige al menos un día.", color = MaterialTheme.colorScheme.error)
                }
            }

            SectionTitle("Duración del tratamiento")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Desde", modifier = Modifier.width(56.dp))
                OutlinedButton(onClick = {
                    pickDate(LocalDate.parse(startDate)) { startDate = it.toString() }
                }) { Text(dateFmt.format(LocalDate.parse(startDate))) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Hasta", modifier = Modifier.width(56.dp))
                OutlinedButton(onClick = {
                    val init = endDate?.let { LocalDate.parse(it) } ?: LocalDate.parse(startDate).plusDays(7)
                    pickDate(init) { endDate = it.toString() }
                }) { Text(endDate?.let { dateFmt.format(LocalDate.parse(it)) } ?: "Sin fecha de fin") }
                if (endDate != null) {
                    TextButton(onClick = { endDate = null }) { Text("Quitar") }
                }
            }

            HorizontalDivider()
            SectionTitle("Inventario")
            SwitchRow("Llevar control de unidades", trackStock) { trackStock = it }
            if (trackStock) {
                OutlinedTextField(
                    value = stockText, onValueChange = { stockText = it },
                    label = { Text("Unidades disponibles ahora") },
                    isError = showErrors && parseNum(stockText) == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = unitsText, onValueChange = { unitsText = it },
                    label = { Text("Unidades por toma") },
                    isError = showErrors && parseNum(unitsText) == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = thresholdText, onValueChange = { thresholdText = it },
                    label = { Text("Avisarme cuando queden") },
                    isError = showErrors && parseNum(thresholdText) == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
            }

            HorizontalDivider()
            SectionTitle("Color")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MedColors.forEachIndexed { i, c ->
                    Box(
                        Modifier
                            .size(32.dp)
                            .background(c, CircleShape)
                            .then(
                                if (i == colorIndex) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                else Modifier
                            )
                            .clickable { colorIndex = i }
                    )
                }
            }

            SwitchRow("Activo (recibir recordatorios)", active) { active = it }
            SwitchRow("Insistir cada 5 min hasta que la marque (máx. 1 hora)", repeatReminders) {
                repeatReminders = it
            }

            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    showErrors = true
                    if (!valid) return@Button
                    onSave(
                        base.copy(
                            name = name.trim(),
                            dose = dose.trim(),
                            form = form,
                            instructions = instructions.trim(),
                            times = times.toList().distinct().sorted(),
                            days = if (everyDay) emptySet() else days.toSet(),
                            startDate = startDate,
                            endDate = endDate,
                            stock = if (trackStock) parseNum(stockText) else null,
                            unitsPerDose = if (trackStock) (parseNum(unitsText) ?: 1.0) else base.unitsPerDose,
                            refillThreshold = if (trackStock) (parseNum(thresholdText) ?: 5.0) else base.refillThreshold,
                            active = active,
                            colorIndex = colorIndex,
                            repeatReminders = repeatReminders,
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text("Guardar") }
            if (showErrors && !valid) {
                Text("Revisa los campos marcados.", color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmDelete && initial != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("¿Eliminar ${initial.name}?") },
            text = { Text("Se borrarán sus recordatorios y su historial.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete(initial.id) }) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
