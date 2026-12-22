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
    // Atividades abertas e ainda não pausadas, da mais antiga para a mais recente. O app da frente é
    // o da última. Não basta o último "aberto": no gesto de apps recentes desfeito, o launcher abre e
    // pausa por cima do Instagram, que nunca chega a pausar nem a abrir de novo.
    private val resumed = LinkedHashMap<String, String>()
    // Desde quando o Instagram está na frente com a acessibilidade desligada (0: não está)
    private var offSince = 0L
    // Desde quando o launcher está na frente (0: não está)
    private var launcherSince = 0L
    private lateinit var homes: Set<String>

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
        homes = AccessibilityToggle.homePackages(this)
        // Começa olhando para trás, para saber o que já está na frente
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
        var changed = false
        while (events.getNextEvent(event)) {
            val key = "${event.packageName}/${event.className}"
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    resumed.remove(key)
                    resumed[key] = event.packageName
                    changed = true
                }
                UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> {
                    changed = resumed.remove(key) != null || changed
                }
            }
        }
        if (changed) {
            val previous = foreground
            val current = resumed.values.lastOrNull()
            foreground = current
            launcherSince = 0L
            if (current == INSTAGRAM && previous != INSTAGRAM) {
                AccessibilityToggle.enable(this)
            } else if (current != null && current in homes) {
                // Tela inicial ou carrossel de apps recentes: desligar agora reconfigura a entrada
                // do sistema no meio do gesto e o carrossel trava. Espera; se o próximo app for o
                // banco, o desligamento acontece quando ele abrir
                launcherSince = now
            } else if (current != null && current != INSTAGRAM && current !in KEEP_ON) {
                // Rede de segurança, caso o serviço não tenha se desligado sozinho
                AccessibilityToggle.disable(this)
            }
        }
        if (launcherSince != 0L && now - launcherSince >= LAUNCHER_GRACE_MS) {
            launcherSince = 0L
            AccessibilityToggle.disable(this)
        }
        reenableIfStillInstagram(now)
    }

    // Uma janela passageira por cima do Instagram (painel lateral, assistente…) pode fazer o serviço
    // se desligar sem que o Instagram saia da frente, e aí não vem evento de chegada para religar.
    // Religa se o Instagram segue na frente e a acessibilidade está desligada há um tempo. A espera
    // cobre o atraso entre o serviço se desligar por outro app e o evento desse app chegar aqui.
    private fun reenableIfStillInstagram(now: Long) {
        if (foreground != INSTAGRAM || AccessibilityToggle.isEnabled(this)) {
            offSince = 0L
            return
        }
        if (offSince == 0L) offSince = now
        if (now - offSince >= REENABLE_AFTER_MS) {
            offSince = 0L
            AccessibilityToggle.enable(this)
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
        private const val POLL_MS = 100L
        private const val LOOKBACK_MS = 30 * 60_000L
        private const val REENABLE_AFTER_MS = 1_000L
        private const val LAUNCHER_GRACE_MS = 5_000L
        private const val CHANNEL = "watcher"
        private const val NOTIFICATION_ID = 1

        fun start(context: Context) {
            if (!AccessibilityToggle.autoModeReady(context)) return
            context.startForegroundService(Intent(context, WatcherService::class.java))
        }
    }
}
