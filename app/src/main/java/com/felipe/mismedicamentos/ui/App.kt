@file:OptIn(ExperimentalMaterial3Api::class)

package com.felipe.mismedicamentos.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.felipe.mismedicamentos.alarm.AlarmScheduler
import com.felipe.mismedicamentos.alarm.Notifications
import com.felipe.mismedicamentos.alarm.formatNumber
import com.felipe.mismedicamentos.data.Dose
import com.felipe.mismedicamentos.data.DoseStatus
import com.felipe.mismedicamentos.data.Medication
import com.felipe.mismedicamentos.data.Repo
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

val Spanish: Locale = Locale.forLanguageTag("es-CO")
private val dayHeaderFmt = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Spanish)
private val hourFmt = DateTimeFormatter.ofPattern("HH:mm")

fun prettyDate(date: LocalDate): String {
    val today = LocalDate.now()
    val base = dayHeaderFmt.format(date).replaceFirstChar { it.uppercase() }
    return when (date) {
        today -> "Hoy · $base"
        today.minusDays(1) -> "Ayer · $base"
        today.plusDays(1) -> "Mañana · $base"
        else -> base
    }
}

fun hourOf(millis: Long): String =
    hourFmt.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))

@Composable
fun App() {
    val context = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }

    // Permiso de notificaciones (Android 13+)
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { Repo.bump() }
    LaunchedEffect(Unit) {
        if (!Notifications.hasPermission(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    if (creating || editingId != null) {
        val existing = editingId?.let { Repo.getMed(it) }
        BackHandler { creating = false; editingId = null }
        EditMedicationScreen(
            initial = existing,
            onClose = { creating = false; editingId = null },
            onSave = { med ->
                Repo.upsertMed(med)
                AlarmScheduler.rescheduleAll(context)
                creating = false; editingId = null
            },
            onDelete = { id ->
                Repo.deleteMed(id)
                AlarmScheduler.rescheduleAll(context)
                creating = false; editingId = null
            },
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(title = {
                Text(
                    when (tab) {
                        0 -> "Mis tomas"
                        1 -> "Medicamentos"
                        else -> "Historial"
                    },
                    fontWeight = FontWeight.SemiBold
                )
            })
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0, onClick = { tab = 0 },
                    icon = { Icon(Icons.Filled.Home, null) }, label = { Text("Hoy") }
                )
                NavigationBarItem(
                    selected = tab == 1, onClick = { tab = 1 },
                    icon = { Icon(Icons.AutoMirrored.Filled.List, null) }, label = { Text("Medicamentos") }
                )
                NavigationBarItem(
                    selected = tab == 2, onClick = { tab = 2 },
                    icon = { Icon(Icons.Filled.DateRange, null) }, label = { Text("Historial") }
                )
            }
        },
        floatingActionButton = {
            if (tab == 1) {
                ExtendedFloatingActionButton(
                    onClick = { creating = true },
                    icon = { Icon(Icons.Filled.Add, null) },
                    text = { Text("Agregar") }
                )
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (tab) {
                0 -> TodayScreen(
                    onRequestPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onAddFirst = { creating = true },
                )
                1 -> MedicationsScreen(onEdit = { editingId = it }, onAddFirst = { creating = true })
                else -> HistoryScreen()
            }
        }
    }
}

// ------------------------------------------------------------------
// HOY
// ------------------------------------------------------------------

@Composable
fun TodayScreen(onRequestPermission: () -> Unit, onAddFirst: () -> Unit) {
    val context = LocalContext.current
    val version by Repo.version.collectAsState()
    var date by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    val day = LocalDate.parse(date)

    val doses = remember(version, date) { Repo.dosesFor(day) }
    val lowStock = remember(version) { Repo.medications().filter { it.active && it.isLowStock } }
    val hasMeds = remember(version) { Repo.medications().isNotEmpty() }
    val notifOk = remember(version) { Notifications.hasPermission(context) }
    val exactOk = remember(version) { AlarmScheduler.canScheduleExact(context) }
    val fullScreenOk = remember(version) { Notifications.canUseFullScreen(context) }
    val overAppsOk = remember(version) { Notifications.canShowOverApps(context) }

    val taken = doses.count { it.status == DoseStatus.TAKEN }
    val now = LocalDateTime.now()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { date = day.minusDays(1).toString() }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Día anterior")
                }
                Text(
                    prettyDate(day),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { date = day.plusDays(1).toString() }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Día siguiente")
                }
            }
            if (day != LocalDate.now()) {
                TextButton(
                    onClick = { date = LocalDate.now().toString() },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Volver a hoy") }
            }
        }

        if (!notifOk) {
            item {
                WarningCard(
                    "Las notificaciones están desactivadas",
                    "Sin ellas no podrás recibir los recordatorios.",
                    "Activar"
                ) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        onRequestPermission()
                    }
                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(intent) }
                }
            }
        }
        if (!exactOk && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            item {
                WarningCard(
                    "Permite alarmas exactas",
                    "Así los recordatorios suenan justo a la hora indicada.",
                    "Permitir"
                ) {
                    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                        .setData(Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(intent) }
                }
            }
        }

        if (!fullScreenOk && Build.VERSION.SDK_INT >= 34) {
            item {
                WarningCard(
                    "Permite la ventana en pantalla bloqueada",
                    "Para que el recordatorio aparezca a pantalla completa aunque el celular esté bloqueado.",
                    "Permitir"
                ) {
                    val intent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                        .setData(Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(intent) }
                }
            }
        }
        if (!overAppsOk && hasMeds) {
            item {
                WarningCard(
                    "Ventana emergente mientras usas el celular",
                    "Activa \"Mostrar sobre otras apps\" para que la ventana de la toma aparezca aunque estés usando otra app.",
                    "Activar"
                ) {
                    val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
                        .setData(Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(intent) }
                }
            }
        }

        if (lowStock.isNotEmpty()) {
            item {
                WarningCard(
                    "Inventario bajo",
                    lowStock.joinToString("\n") { "${it.name}: quedan ${formatNumber(it.stock ?: 0.0)}" },
                    null, null
                )
            }
        }

        if (doses.isNotEmpty()) {
            item {
                Column {
                    Text(
                        "$taken de ${doses.size} tomas completadas",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { if (doses.isEmpty()) 0f else taken.toFloat() / doses.size },
                        modifier = Modifier.fillMaxWidth().height(8.dp)
                    )
                }
            }
            items(doses, key = { it.key }) { dose ->
                DoseCard(
                    dose = dose,
                    overdue = dose.status == DoseStatus.PENDING &&
                        LocalDateTime.of(dose.date, dose.localTime).isBefore(now),
                    onSet = { status ->
                        if (status != DoseStatus.PENDING) {
                            AlarmScheduler.cancelFollowUp(context, dose.med.id, dose.date.toString(), dose.time)
                        }
                        val med = Repo.setStatus(dose.med.id, dose.date.toString(), dose.time, status)
                        Notifications.cancel(
                            context,
                            Notifications.doseNotificationId(dose.med.id, dose.date.toString(), dose.time)
                        )
                        if (status == DoseStatus.TAKEN && med != null && med.isLowStock) {
                            Notifications.showLowStock(context, med)
                        }
                    }
                )
            }
        } else {
            item {
                EmptyState(
                    if (hasMeds) "No hay tomas programadas para este día." else
                        "Aún no tienes medicamentos. Agrega el primero para empezar a recibir recordatorios.",
                    if (hasMeds) null else "Agregar medicamento",
                    onAddFirst
                )
            }
        }
    }
}

@Composable
fun DoseCard(dose: Dose, overdue: Boolean, onSet: (DoseStatus) -> Unit) {
    val color = medColor(dose.med.colorIndex)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(56.dp)) {
                Text(dose.time, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Box(Modifier.size(12.dp).background(color, CircleShape))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(dose.med.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                val sub = listOf(dose.med.dose, dose.med.form).filter { it.isNotBlank() }.joinToString(" · ")
                if (sub.isNotBlank()) {
                    Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (dose.med.instructions.isNotBlank()) {
                    Text(dose.med.instructions, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(8.dp))
                when (dose.status) {
                    DoseStatus.PENDING -> {
                        if (overdue) {
                            Text("Atrasada", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.height(4.dp))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onSet(DoseStatus.TAKEN) }) { Text("Tomar") }
                            OutlinedButton(onClick = { onSet(DoseStatus.SKIPPED) }) { Text("Omitir") }
                        }
                    }
                    DoseStatus.TAKEN -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "✓ Tomada" + (dose.recordedAt?.let { " a las ${hourOf(it)}" } ?: ""),
                            color = Color(0xFF15803D),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { onSet(DoseStatus.PENDING) }) { Text("Deshacer") }
                    }
                    DoseStatus.SKIPPED -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Omitida",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { onSet(DoseStatus.PENDING) }) { Text("Deshacer") }
                    }
                }
            }
        }
    }
}

@Composable
fun WarningCard(title: String, body: String, action: String?, onAction: (() -> Unit)?) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Warning, null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onTertiaryContainer)
                Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
            }
            if (action != null && onAction != null) {
                TextButton(onClick = onAction) { Text(action) }
            }
        }
    }
}

@Composable
fun EmptyState(text: String, action: String?, onAction: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            Button(onClick = onAction) { Text(action) }
        }
    }
}

// ------------------------------------------------------------------
// MEDICAMENTOS
// ------------------------------------------------------------------

private val dayLetters = listOf("L", "M", "X", "J", "V", "S", "D")

fun daysText(days: Set<Int>): String =
    if (days.isEmpty() || days.size == 7) "Todos los días"
    else days.sorted().joinToString(" ") { dayLetters[it - 1] }

@Composable
fun MedicationsScreen(onEdit: (String) -> Unit, onAddFirst: () -> Unit) {
    val version by Repo.version.collectAsState()
    val meds = remember(version) { Repo.medications() }
    var refillFor by remember { mutableStateOf<Medication?>(null) }

    if (meds.isEmpty()) {
        EmptyState("Aún no tienes medicamentos registrados.", "Agregar medicamento", onAddFirst)
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(meds, key = { it.id }) { med ->
            MedicationCard(med, onEdit = { onEdit(med.id) }, onRefill = { refillFor = med })
        }
    }

    refillFor?.let { med ->
        RefillDialog(
            med = med,
            onDismiss = { refillFor = null },
            onConfirm = { amount ->
                Repo.refill(med.id, amount)
                refillFor = null
            }
        )
    }
}

@Composable
fun MedicationCard(med: Medication, onEdit: () -> Unit, onRefill: () -> Unit) {
    Card(
        onClick = onEdit,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(14.dp).background(medColor(med.colorIndex), CircleShape))
                Spacer(Modifier.width(10.dp))
                Text(
                    med.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (!med.active) {
                    Text("Pausado", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(4.dp))
            val sub = listOf(med.dose, med.form).filter { it.isNotBlank() }.joinToString(" · ")
            if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodyMedium)
            Text(
                "${med.times.joinToString(", ")} · ${daysText(med.days)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            med.endDate?.let {
                Text(
                    "Hasta el ${dayHeaderFmt.format(LocalDate.parse(it))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (med.stock != null) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val days = med.daysOfSupply()
                    Text(
                        "Quedan ${formatNumber(med.stock)}" + (days?.let { " (≈ $it días)" } ?: ""),
                        color = if (med.isLowStock) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (med.isLowStock) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = onRefill) { Text("Reabastecer") }
                }
            }
        }
    }
}

@Composable
fun RefillDialog(med: Medication, onDismiss: () -> Unit, onConfirm: (Double) -> Unit) {
    var text by remember { mutableStateOf("") }
    val amount = text.replace(',', '.').toDoubleOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reabastecer ${med.name}") },
        text = {
            Column {
                Text("Quedan ${formatNumber(med.stock ?: 0.0)}. ¿Cuántas unidades agregas?")
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Cantidad comprada") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
            }
        },
        confirmButton = {
            TextButton(enabled = amount != null && amount > 0, onClick = { amount?.let(onConfirm) }) {
                Text("Agregar")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

// ------------------------------------------------------------------
// HISTORIAL
// ------------------------------------------------------------------

@Composable
fun HistoryScreen() {
    val version by Repo.version.collectAsState()
    val today = LocalDate.now()
    val days = remember(version) {
        (0L until 30L).map { today.minusDays(it) }
            .map { it to Repo.dosesFor(it) }
            .filter { it.second.isNotEmpty() }
    }
    val last7 = days.filter { !it.first.isBefore(today.minusDays(6)) }.flatMap { it.second }
    val last7Past = last7.filter { !it.date.isAfter(today) }
    val adherence = if (last7Past.isEmpty()) null
    else (100 * last7Past.count { it.status == DoseStatus.TAKEN } / last7Past.size)

    if (days.isEmpty()) {
        EmptyState("Aquí verás el registro de tus tomas.", null) {}
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (adherence != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Cumplimiento últimos 7 días", color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(
                            "$adherence%",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
        items(days, key = { it.first.toString() }) { (date, doses) ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp)) {
                    val taken = doses.count { it.status == DoseStatus.TAKEN }
                    Row {
                        Text(prettyDate(date), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("$taken/${doses.size}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(8.dp))
                    doses.forEach { d ->
                        Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).background(medColor(d.med.colorIndex), CircleShape))
                            Spacer(Modifier.width(8.dp))
                            Text("${d.time}  ${d.med.name}", modifier = Modifier.weight(1f))
                            val (label, col) = when (d.status) {
                                DoseStatus.TAKEN -> ("Tomada" + (d.recordedAt?.let { " ${hourOf(it)}" } ?: "")) to Color(0xFF15803D)
                                DoseStatus.SKIPPED -> "Omitida" to MaterialTheme.colorScheme.onSurfaceVariant
                                DoseStatus.PENDING ->
                                    if (LocalDateTime.of(d.date, d.localTime).isBefore(LocalDateTime.now()))
                                        "Sin registrar" to MaterialTheme.colorScheme.error
                                    else "Pendiente" to MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Text(label, color = col, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
