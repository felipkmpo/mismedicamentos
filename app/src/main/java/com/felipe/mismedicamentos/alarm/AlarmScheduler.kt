package com.felipe.mismedicamentos.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.felipe.mismedicamentos.data.Medication
import com.felipe.mismedicamentos.data.Repo
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Programa una alarma exacta por cada (medicamento, hora) para su próxima ocurrencia.
 * Cuando la alarma suena, AlarmReceiver muestra la notificación y programa la siguiente.
 */
object AlarmScheduler {
    const val ACTION_DOSE = "com.felipe.mismedicamentos.DOSE"
    const val EXTRA_MED_ID = "medId"
    const val EXTRA_DATE = "date"
    const val EXTRA_TIME = "time"
    const val EXTRA_SNOOZE = "snooze"
    const val EXTRA_REPEAT = "repeat"

    private const val PREFS = "alarm_state"
    private const val KEY_SCHEDULED = "scheduled"
    const val SNOOZE_MINUTES = 10L

    /** Cada cuánto se repite el aviso si no se marca la toma. */
    const val REPEAT_MINUTES = 5L
    /** Máximo de repeticiones después del aviso inicial (12 × 5 min = 1 hora). */
    const val MAX_REPEATS = 12

    private fun alarmManager(context: Context) =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun canScheduleExact(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager(context).canScheduleExactAlarms()

    /** Cancela todo y vuelve a programar según los medicamentos actuales. */
    fun rescheduleAll(context: Context) {
        Repo.init(context)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val previous = prefs.getStringSet(KEY_SCHEDULED, emptySet()) ?: emptySet()
        previous.forEach { slot ->
            val parts = slot.split("|")
            if (parts.size == 2) cancel(context, parts[0], parts[1])
        }
        val now = LocalDateTime.now()
        val current = mutableSetOf<String>()
        Repo.medications().forEach { med ->
            med.times.forEach { time ->
                if (scheduleNext(context, med, time, now)) current.add("${med.id}|$time")
            }
        }
        prefs.edit().putStringSet(KEY_SCHEDULED, current).apply()
    }

    /** Programa la próxima toma de (med, hora) posterior a [after]. Devuelve false si no hay más. */
    fun scheduleNext(context: Context, med: Medication, time: String, after: LocalDateTime): Boolean {
        val t = runCatching { LocalTime.parse(time) }.getOrNull() ?: return false
        var date: LocalDate = after.toLocalDate()
        repeat(400) {
            val at = LocalDateTime.of(date, t)
            if (at.isAfter(after) && Repo.isScheduledOn(med, date)) {
                val intent = Intent(context, AlarmReceiver::class.java).apply {
                    action = ACTION_DOSE
                    data = Uri.parse("dose://${med.id}/$time")
                    putExtra(EXTRA_MED_ID, med.id)
                    putExtra(EXTRA_DATE, date.toString())
                    putExtra(EXTRA_TIME, time)
                }
                setExact(context, at, pending(context, intent))
                return true
            }
            date = date.plusDays(1)
        }
        return false
    }

    /**
     * Aviso de seguimiento de una toma (repetición automática o "Posponer").
     * Usa la misma dirección para ambos casos, así cada toma tiene como máximo
     * un seguimiento pendiente y uno reemplaza al otro.
     */
    private fun followUpIntent(context: Context, medId: String, date: String, time: String) =
        Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_DOSE
            data = Uri.parse("followup://$medId/$date/$time")
        }

    private fun scheduleFollowUp(
        context: Context, medId: String, date: String, time: String,
        repeatCount: Int, minutes: Long, isSnooze: Boolean
    ) {
        val intent = followUpIntent(context, medId, date, time).apply {
            putExtra(EXTRA_MED_ID, medId)
            putExtra(EXTRA_DATE, date)
            putExtra(EXTRA_TIME, time)
            putExtra(EXTRA_SNOOZE, isSnooze)
            putExtra(EXTRA_REPEAT, repeatCount)
        }
        setExact(context, LocalDateTime.now().plusMinutes(minutes), pending(context, intent))
    }

    /** Programa la siguiente repetición del aviso (número [repeatCount]). */
    fun scheduleRepeat(context: Context, medId: String, date: String, time: String, repeatCount: Int) =
        scheduleFollowUp(context, medId, date, time, repeatCount, REPEAT_MINUTES, false)

    /** "Posponer": vuelve a avisar en 10 min y reinicia el conteo de repeticiones. */
    fun snooze(context: Context, medId: String, date: String, time: String) =
        scheduleFollowUp(context, medId, date, time, 0, SNOOZE_MINUTES, true)

    /** Cancela repeticiones/posposición pendientes de una toma (al marcarla tomada u omitida). */
    fun cancelFollowUp(context: Context, medId: String, date: String, time: String) {
        val pi = PendingIntent.getBroadcast(
            context, 0, followUpIntent(context, medId, date, time),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager(context).cancel(pi)
            pi.cancel()
        }
    }

    private fun cancel(context: Context, medId: String, time: String) {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_DOSE
            data = Uri.parse("dose://$medId/$time")
        }
        val pi = PendingIntent.getBroadcast(
            context, 0, intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager(context).cancel(pi)
            pi.cancel()
        }
    }

    private fun pending(context: Context, intent: Intent): PendingIntent =
        PendingIntent.getBroadcast(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun setExact(context: Context, at: LocalDateTime, pi: PendingIntent) {
        val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val am = alarmManager(context)
        try {
            if (canScheduleExact(context)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
        }
    }
}
