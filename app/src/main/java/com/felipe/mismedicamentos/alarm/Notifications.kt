package com.felipe.mismedicamentos.alarm

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.felipe.mismedicamentos.MainActivity
import com.felipe.mismedicamentos.R
import com.felipe.mismedicamentos.ReminderActivity
import com.felipe.mismedicamentos.data.Medication
import com.felipe.mismedicamentos.data.Repo

object Notifications {
    /**
     * El sonido de un canal no se puede cambiar después de creado, por eso el canal
     * con el tono de pastillero tiene un nombre nuevo y el anterior ("dosis") se elimina.
     */
    const val CHANNEL_DOSES = "dosis_pastillero"
    private const val OLD_CHANNEL_DOSES = "dosis"
    const val CHANNEL_STOCK = "inventario"

    fun soundUri(context: Context): Uri =
        Uri.parse("${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/${R.raw.pastillero}")

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.deleteNotificationChannel(OLD_CHANNEL_DOSES)

        val audio = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val doses = NotificationChannel(
            CHANNEL_DOSES, "Recordatorios de tomas", NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Avisos a la hora de tomar cada medicamento (tono de pastillero)"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 400, 200, 400)
            setSound(soundUri(context), audio)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        val stock = NotificationChannel(
            CHANNEL_STOCK, "Inventario bajo", NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Avisos cuando quedan pocas unidades de un medicamento"
        }
        nm.createNotificationChannel(doses)
        nm.createNotificationChannel(stock)
    }

    fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

    /** Permiso para mostrar la ventana sobre la pantalla bloqueada (Android 14+ lo puede negar). */
    fun canUseFullScreen(context: Context): Boolean =
        Build.VERSION.SDK_INT < 34 ||
            context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

    /** Permiso "Mostrar sobre otras apps": permite abrir la ventana aunque estés usando el celular. */
    fun canShowOverApps(context: Context): Boolean = Settings.canDrawOverlays(context)

    private fun openAppIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** Intent que abre la ventana emergente de una toma. */
    fun popupIntent(context: Context, medId: String, date: String, time: String): Intent =
        Intent(context, ReminderActivity::class.java).apply {
            data = Uri.parse("popup://$medId/$date/$time")
            putExtra(AlarmScheduler.EXTRA_MED_ID, medId)
            putExtra(AlarmScheduler.EXTRA_DATE, date)
            putExtra(AlarmScheduler.EXTRA_TIME, time)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    private fun popupPending(context: Context, medId: String, date: String, time: String): PendingIntent =
        PendingIntent.getActivity(
            context, 0, popupIntent(context, medId, date, time),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun actionIntent(
        context: Context, action: String, medId: String, date: String, time: String
    ): PendingIntent {
        val intent = Intent(context, ActionReceiver::class.java).apply {
            this.action = action
            data = Uri.parse("action://$action/$medId/$date/$time")
            putExtra(AlarmScheduler.EXTRA_MED_ID, medId)
            putExtra(AlarmScheduler.EXTRA_DATE, date)
            putExtra(AlarmScheduler.EXTRA_TIME, time)
        }
        return PendingIntent.getBroadcast(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun doseNotificationId(medId: String, date: String, time: String): Int =
        Repo.key(medId, date, time).hashCode()

    fun showDose(context: Context, med: Medication, date: String, time: String, repeatCount: Int = 0) {
        if (!hasPermission(context)) return
        // Tras actualizar la app el canal nuevo puede no existir aún (MainActivity no se ha abierto).
        createChannels(context)
        val details = buildList {
            if (med.dose.isNotBlank()) add(med.dose)
            add(med.form)
            add("a las $time")
        }.joinToString(" · ")
        val text = if (med.instructions.isNotBlank()) "$details\n${med.instructions}" else details
        val popup = popupPending(context, med.id, date, time)

        val n = NotificationCompat.Builder(context, CHANNEL_DOSES)
            .setSmallIcon(R.drawable.ic_pill)
            .setContentTitle(
                if (repeatCount == 0) "Hora de tomar ${med.name}"
                else "Recordatorio: aún no registras ${med.name}"
            )
            .setOnlyAlertOnce(false)
            .setContentText(details)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setSound(soundUri(context)) // para versiones sin canales (no aplica con minSdk 26, pero no estorba)
            // Al tocar la notificación se abre la ventana para gestionar la toma.
            .setContentIntent(popup)
            // Con el celular bloqueado, la ventana se abre sola a pantalla completa.
            .setFullScreenIntent(popup, true)
            .setAutoCancel(true)
            .addAction(0, "Tomado", actionIntent(context, ActionReceiver.ACTION_TAKE, med.id, date, time))
            .addAction(0, "Posponer ${AlarmScheduler.SNOOZE_MINUTES} min", actionIntent(context, ActionReceiver.ACTION_SNOOZE, med.id, date, time))
            .addAction(0, "Omitir", actionIntent(context, ActionReceiver.ACTION_SKIP, med.id, date, time))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(doseNotificationId(med.id, date, time), n)
        } catch (e: SecurityException) {
        }
    }

    fun showLowStock(context: Context, med: Medication) {
        if (!hasPermission(context)) return
        createChannels(context)
        val left = med.stock ?: return
        val n = NotificationCompat.Builder(context, CHANNEL_STOCK)
            .setSmallIcon(R.drawable.ic_pill)
            .setContentTitle("Quedan pocas unidades de ${med.name}")
            .setContentText("Te quedan ${formatNumber(left)}. Es buen momento para comprar más.")
            .setContentIntent(openAppIntent(context))
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(("stock" + med.id).hashCode(), n)
        } catch (e: SecurityException) {
        }
    }

    fun cancel(context: Context, id: Int) {
        NotificationManagerCompat.from(context).cancel(id)
    }
}

fun formatNumber(d: Double): String =
    if (d == Math.floor(d)) d.toLong().toString() else String.format(java.util.Locale.US, "%.1f", d)
