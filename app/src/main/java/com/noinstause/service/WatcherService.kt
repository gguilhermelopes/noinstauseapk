package com.noinstause.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import com.noinstause.R
import com.noinstause.ui.MainActivity

/**
 * Serviço em primeiro plano que acompanha, pelas estatísticas de uso, qual app está na frente.
 * Quando o Instagram vem para a frente, liga o serviço de acessibilidade; o próprio
 * [InstaGuardService] se desliga quando o Instagram sai. Assim, um app de banco aberto depois
 * não encontra serviço de acessibilidade ligado.
 */
class WatcherService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var usage: UsageStatsManager
    private var lastQueryAt = 0L
    private var foreground: String? = null

    private val tick = object : Runnable {
        override fun run() {
            poll()
            handler.postDelayed(this, POLL_MS)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        usage = getSystemService(UsageStatsManager::class.java)
        // Começa olhando um pouco para trás, para saber o que já está na frente
        lastQueryAt = System.currentTimeMillis() - LOOKBACK_MS
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!AccessibilityToggle.autoModeReady(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        startInForeground()
        handler.removeCallbacks(tick)
        handler.post(tick)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        super.onDestroy()
    }

    private fun poll() {
        val now = System.currentTimeMillis()
        val events = usage.queryEvents(lastQueryAt, now)
        lastQueryAt = now
        val event = UsageEvents.Event()
        var resumed: String? = null
        while (events.getNextEvent(event)) {
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) resumed = event.packageName
        }
        if (resumed == null) return
        val previous = foreground
        foreground = resumed
        // Liga só na chegada ao Instagram (borda), nunca por estado: se o serviço acabou de se
        // desligar por causa de outro app, um evento atrasado não pode religá-lo por cima dele
        if (resumed == INSTAGRAM && previous != INSTAGRAM) {
            AccessibilityToggle.enable(this)
        } else if (resumed != INSTAGRAM && resumed !in KEEP_ON) {
            // Rede de segurança, caso o serviço não tenha se desligado sozinho
            AccessibilityToggle.disable(this)
        }
    }

    private fun startInForeground() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Proteção do Instagram", NotificationManager.IMPORTANCE_MIN).apply {
                description = "Mostra que o NoInstaUse está acompanhando a abertura do Instagram"
                setShowBadge(false)
            },
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Protegendo o Instagram")
            .setContentText("A acessibilidade só liga com o Instagram aberto")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val INSTAGRAM = "com.instagram.android"
        // Janelas que aparecem por cima do Instagram sem tirá-lo da frente
        private val KEEP_ON = setOf("com.android.systemui")
        private const val POLL_MS = 300L
        private const val LOOKBACK_MS = 10_000L
        private const val CHANNEL = "watcher"
        private const val NOTIFICATION_ID = 1

        fun start(context: Context) {
            if (!AccessibilityToggle.autoModeReady(context)) return
            context.startForegroundService(Intent(context, WatcherService::class.java))
        }
    }
}
