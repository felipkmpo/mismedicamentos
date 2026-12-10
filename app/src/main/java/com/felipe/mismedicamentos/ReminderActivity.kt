package com.felipe.mismedicamentos

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.felipe.mismedicamentos.alarm.AlarmScheduler
import com.felipe.mismedicamentos.alarm.DoseActions
import com.felipe.mismedicamentos.alarm.formatNumber
import com.felipe.mismedicamentos.data.DoseStatus
import com.felipe.mismedicamentos.data.Medication
import com.felipe.mismedicamentos.data.Repo
import com.felipe.mismedicamentos.ui.AppTheme
import com.felipe.mismedicamentos.ui.medColor

/** Una toma pendiente que la ventana emergente debe mostrar. */
private data class PendingDose(val medId: String, val date: String, val time: String)

/**
 * Ventana emergente que aparece a la hora de la toma (también con el celular bloqueado)
 * para marcarla como tomada, posponerla u omitirla.
 */
class ReminderActivity : ComponentActivity() {
    private val doses = mutableStateListOf<PendingDose>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Repo.init(this)
        showOverLockScreen()
        addFromIntent(intent)
        setContent {
            AppTheme {
                ReminderContent(
                    doses = doses,
                    onTake = { act(it) { d -> DoseActions.take(this, d.medId, d.date, d.time) } },
                    onSnooze = { act(it) { d -> DoseActions.snooze(this, d.medId, d.date, d.time) } },
                    onSkip = { act(it) { d -> DoseActions.skip(this, d.medId, d.date, d.time) } },
                    onClose = { finish() },
                    onEmpty = { finish() },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        addFromIntent(intent)
    }

    private fun addFromIntent(intent: Intent?) {
        val medId = intent?.getStringExtra(AlarmScheduler.EXTRA_MED_ID) ?: return
        val date = intent.getStringExtra(AlarmScheduler.EXTRA_DATE) ?: return
        val time = intent.getStringExtra(AlarmScheduler.EXTRA_TIME) ?: return
        val d = PendingDose(medId, date, time)
        if (!doses.contains(d)) doses.add(d)
    }

    private fun act(d: PendingDose, action: (PendingDose) -> Unit) {
        action(d)
        doses.remove(d)
        if (doses.isEmpty()) finish()
    }

    @Suppress("DEPRECATION")
    private fun showOverLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}

@Composable
private fun ReminderContent(
    doses: List<PendingDose>,
    onTake: (PendingDose) -> Unit,
    onSnooze: (PendingDose) -> Unit,
    onSkip: (PendingDose) -> Unit,
    onClose: () -> Unit,
    onEmpty: () -> Unit,
) {
    val version by Repo.version.collectAsState()
    // Solo las tomas que siguen pendientes (pudieron marcarse desde la notificación o la app).
    val visible = doses.mapNotNull { d ->
        val med = Repo.getMed(d.medId) ?: return@mapNotNull null
        if (Repo.statusOf(d.medId, d.date, d.time) != DoseStatus.PENDING) return@mapNotNull null
        d to med
    }
    LaunchedEffect(version, visible.size) {
        if (visible.isEmpty()) onEmpty()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth()
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    if (visible.size > 1) "Hora de tus medicamentos" else "Hora de tu medicamento",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                visible.forEachIndexed { i, (d, med) ->
                    if (i > 0) HorizontalDivider(Modifier.padding(vertical = 16.dp))
                    else Spacer(Modifier.height(16.dp))
                    DoseBlock(d, med, onTake, onSnooze, onSkip)
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onClose) { Text("Cerrar (te seguiré recordando)") }
            }
        }
    }
}

@Composable
private fun DoseBlock(
    d: PendingDose,
    med: Medication,
    onTake: (PendingDose) -> Unit,
    onSnooze: (PendingDose) -> Unit,
    onSkip: (PendingDose) -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Box(
            Modifier.size(64.dp).background(medColor(med.colorIndex), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painterResource(R.drawable.ic_pill), null,
                tint = Color.White, modifier = Modifier.size(34.dp)
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            med.name,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        val sub = listOf(med.dose, med.form).filter { it.isNotBlank() }.joinToString(" · ")
        if (sub.isNotBlank()) {
            Text(sub, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        }
        Text(
            "Programada a las ${d.time}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (med.instructions.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                med.instructions,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        med.stock?.let {
            Text(
                "Quedan ${formatNumber(it)}",
                style = MaterialTheme.typography.bodySmall,
                color = if (med.isLowStock) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { onTake(d) },
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) { Text("✓  Tomado", style = MaterialTheme.typography.titleMedium) }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { onSnooze(d) }, modifier = Modifier.weight(1f)) {
                Text("Posponer ${AlarmScheduler.SNOOZE_MINUTES} min")
            }
            OutlinedButton(onClick = { onSkip(d) }, modifier = Modifier.weight(1f)) {
                Text("Omitir")
            }
        }
    }
}
