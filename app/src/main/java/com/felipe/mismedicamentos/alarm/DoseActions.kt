package com.felipe.mismedicamentos.alarm

import android.content.Context
import com.felipe.mismedicamentos.data.DoseStatus
import com.felipe.mismedicamentos.data.Repo

/** Acciones sobre una toma, usadas por la notificación y por la ventana emergente. */
object DoseActions {
    fun take(context: Context, medId: String, date: String, time: String) {
        Repo.init(context)
        AlarmScheduler.cancelFollowUp(context, medId, date, time)
        Notifications.cancel(context, Notifications.doseNotificationId(medId, date, time))
        val med = Repo.setStatus(medId, date, time, DoseStatus.TAKEN)
        if (med != null && med.isLowStock) Notifications.showLowStock(context, med)
    }

    fun skip(context: Context, medId: String, date: String, time: String) {
        Repo.init(context)
        AlarmScheduler.cancelFollowUp(context, medId, date, time)
        Notifications.cancel(context, Notifications.doseNotificationId(medId, date, time))
        Repo.setStatus(medId, date, time, DoseStatus.SKIPPED)
    }

    /** Reemplaza la repetición pendiente por un aviso en 10 min. */
    fun snooze(context: Context, medId: String, date: String, time: String) {
        Repo.init(context)
        Notifications.cancel(context, Notifications.doseNotificationId(medId, date, time))
        AlarmScheduler.snooze(context, medId, date, time)
    }
}
