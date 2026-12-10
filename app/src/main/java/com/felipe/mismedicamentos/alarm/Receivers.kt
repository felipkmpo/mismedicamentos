package com.felipe.mismedicamentos.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.felipe.mismedicamentos.data.DoseStatus
import com.felipe.mismedicamentos.data.Repo
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Suena la alarma de una toma (aviso inicial, repetición o posposición):
 * muestra la notificación, programa la siguiente ocurrencia y, si la toma
 * sigue sin marcarse, programa la próxima repetición.
 */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Repo.init(context)
        val medId = intent.getStringExtra(AlarmScheduler.EXTRA_MED_ID) ?: return
        val date = intent.getStringExtra(AlarmScheduler.EXTRA_DATE) ?: return
        val time = intent.getStringExtra(AlarmScheduler.EXTRA_TIME) ?: return
        val isSnooze = intent.getBooleanExtra(AlarmScheduler.EXTRA_SNOOZE, false)
        val repeatCount = intent.getIntExtra(AlarmScheduler.EXTRA_REPEAT, 0)
        val isFollowUp = isSnooze || repeatCount > 0
        val med = Repo.getMed(medId) ?: return

        if (!isFollowUp) {
            // Aviso principal: programar la próxima ocurrencia de esta misma hora.
            val occurrence = runCatching {
                LocalDateTime.of(LocalDate.parse(date), LocalTime.parse(time))
            }.getOrNull()
            val now = LocalDateTime.now()
            val after = if (occurrence != null && occurrence.isAfter(now)) occurrence else now
            AlarmScheduler.scheduleNext(context, med, time, after)
        }

        if (Repo.statusOf(medId, date, time) != DoseStatus.PENDING || !med.active) return

        Notifications.showDose(context, med, date, time, repeatCount)

        // Si se dio el permiso "Mostrar sobre otras apps", abrir la ventana emergente
        // también cuando el celular está desbloqueado y en uso.
        if (Notifications.canShowOverApps(context)) {
            runCatching { context.startActivity(Notifications.popupIntent(context, medId, date, time)) }
        }

        // Insistir cada 10 min hasta que se marque, con un máximo de repeticiones.
        if (med.repeatReminders && repeatCount < AlarmScheduler.MAX_REPEATS) {
            AlarmScheduler.scheduleRepeat(context, medId, date, time, repeatCount + 1)
        }
    }
}

/** Botones de la notificación: Tomado / Posponer / Omitir. */
class ActionReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_TAKE = "com.felipe.mismedicamentos.TAKE"
        const val ACTION_SNOOZE = "com.felipe.mismedicamentos.SNOOZE"
        const val ACTION_SKIP = "com.felipe.mismedicamentos.SKIP"
    }

    override fun onReceive(context: Context, intent: Intent) {
        Repo.init(context)
        val medId = intent.getStringExtra(AlarmScheduler.EXTRA_MED_ID) ?: return
        val date = intent.getStringExtra(AlarmScheduler.EXTRA_DATE) ?: return
        val time = intent.getStringExtra(AlarmScheduler.EXTRA_TIME) ?: return
        when (intent.action) {
            ACTION_TAKE -> DoseActions.take(context, medId, date, time)
            ACTION_SKIP -> DoseActions.skip(context, medId, date, time)
            ACTION_SNOOZE -> DoseActions.snooze(context, medId, date, time)
        }
    }
}

/** Reprograma todo al reiniciar el teléfono, actualizar la app o cambiar la hora. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AlarmScheduler.rescheduleAll(context)
    }
}
