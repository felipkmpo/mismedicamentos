package com.felipe.mismedicamentos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.felipe.mismedicamentos.alarm.AlarmScheduler
import com.felipe.mismedicamentos.alarm.Notifications
import com.felipe.mismedicamentos.data.Repo
import com.felipe.mismedicamentos.ui.App
import com.felipe.mismedicamentos.ui.AppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Repo.init(this)
        Notifications.createChannels(this)
        AlarmScheduler.rescheduleAll(this)
        enableEdgeToEdge()
        setContent {
            AppTheme {
                App()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Refresca la pantalla (por ejemplo si cambió el día o se marcó una toma desde la notificación).
        Repo.bump()
    }
}
