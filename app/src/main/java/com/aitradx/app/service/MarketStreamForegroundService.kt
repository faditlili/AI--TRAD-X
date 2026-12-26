package com.aitradx.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.aitradx.app.AiTradXApplication
import com.aitradx.app.MainActivity
import com.aitradx.app.network.MarketStreamHealth
import com.aitradx.app.network.MarketStreamPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/**
 * Explicitly user-started market-data foreground service.
 *
 * Android may still stop dataSync foreground services (notably the Android 15
 * six-hour budget); this service never represents guaranteed 24/7 execution.
 */
class MarketStreamForegroundService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var streamHealthJob: kotlinx.coroutines.Job? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        mutableRunning.value = true
        mutableHealth.value = MarketStreamHealth(phase = MarketStreamPhase.CONNECTING)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf(startId)
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                startAsForeground()
                val controller = (application as AiTradXApplication).marketStreamController
                controller.start()
                streamHealthJob?.cancel()
                streamHealthJob = serviceScope.launch {
                    controller.health.collect { health ->
                        mutableHealth.value = health
                        val manager = getSystemService(NotificationManager::class.java)
                        manager.notify(NOTIFICATION_ID, buildNotification(health))
                    }
                }
            }
            else -> {
                stopSelf(startId)
                return START_NOT_STICKY
            }
        }
        return START_NOT_STICKY
    }

    private fun startAsForeground() {
        val notification = buildNotification(MarketStreamHealth(phase = MarketStreamPhase.CONNECTING))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(health: MarketStreamHealth): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this,
            2,
            Intent(this, MarketStreamForegroundService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = when (health.phase) {
            MarketStreamPhase.CONNECTED -> "Connected · closed candles synchronized"
            MarketStreamPhase.CONNECTING -> "Synchronizing and connecting to Binance"
            MarketStreamPhase.DEGRADED -> "Reconnecting · " + (health.lastError ?: "connection degraded")
            MarketStreamPhase.OFFLINE -> "Market stream stopped"
            MarketStreamPhase.UNKNOWN -> "Waiting for stream status"
        }.take(180)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_sync_noanim)
            .setContentTitle("AI-TRAD-X market feed")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openApp)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(0, "Stop feed", stop)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Market data stream",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Status of the user-started Binance market data connection"
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onTimeout(startId: Int, foregroundServiceType: Int) {
        // Android 15 can time-limit dataSync foreground services.
        stopSelf(startId)
    }

    override fun onDestroy() {
        mutableRunning.value = false
        streamHealthJob?.cancel()
        val controller = (application as AiTradXApplication).marketStreamController
        runCatching { runBlocking(Dispatchers.IO) { controller.stop() } }
        mutableHealth.value = MarketStreamHealth(phase = MarketStreamPhase.OFFLINE)
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.aitradx.app.action.START_MARKET_STREAM"
        const val ACTION_STOP = "com.aitradx.app.action.STOP_MARKET_STREAM"
        private const val CHANNEL_ID = "market_stream"
        private const val NOTIFICATION_ID = 7421

        private val mutableRunning = MutableStateFlow(false)
        private val mutableHealth = MutableStateFlow(MarketStreamHealth())
        val running: StateFlow<Boolean> = mutableRunning.asStateFlow()
        val health: StateFlow<MarketStreamHealth> = mutableHealth.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, MarketStreamForegroundService::class.java).setAction(ACTION_START)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent)
            else context.startService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, MarketStreamForegroundService::class.java))
        }
    }
}
