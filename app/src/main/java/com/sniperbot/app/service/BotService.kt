package com.sniperbot.app.service

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.sniperbot.app.App
import com.sniperbot.app.listener.MigrationPipeline

/**
 * foreground service, wake lock, নেটওয়ার্ক নজরদারি ও migration pipeline।
 * ট্রেডিং পরের ভাগে যোগ হবে।
 */
class BotService : Service() {
    private var wakeLock: PowerManager.WakeLock? = null
    private var networkRegistered = false
    private var pipeline: MigrationPipeline? = null
    private var engine: PaperEngine? = null

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = onNetwork(true)
        override fun onLost(network: Network) = onNetwork(false)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val settings = (application as App).settings
        // intent null মানে সিস্টেম service মেরে আবার চালু করেছে
        val action = intent?.action ?: if (settings.botWanted) ACTION_RESUME else ACTION_STOP

        // startForegroundService-এর পর startForeground ডাকা বাধ্যতামূলক, থামানোর আগেও
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, Notifications.STATUS_ID, Notifications.status(this, statusText()), type)

        val active = engine
        if (action == ACTION_KILL && active != null) {
            settings.botWanted = false
            pipeline?.stop()
            pipeline = null
            active.killAll { stopSelf() }
            return START_NOT_STICKY
        }
        if (action == ACTION_STOP || action == ACTION_KILL) {
            settings.botWanted = false
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        settings.botWanted = true
        acquireWakeLock()
        watchNetwork()
        BotState.running.value = true
        if (pipeline == null) {
            val app = application as App
            pipeline = MigrationPipeline(app.database.migrations(), app.verifier).also { it.start() }
        }
        if (engine == null) {
            engine = PaperEngine(application as App).also { it.start() }
        }
        if (action == ACTION_RESUME) {
            Notifications.alert(this, "বট আবার চালু হয়েছে", "service থেমে গিয়েছিল বা ফোন রিস্টার্ট হয়েছিল।")
        }
        return START_STICKY
    }

    override fun onDestroy() {
        pipeline?.stop()
        pipeline = null
        engine?.stop()
        engine = null
        if (networkRegistered) {
            getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(networkCallback)
            networkRegistered = false
        }
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
        BotState.running.value = false
        BotState.online.value = null
        super.onDestroy()
    }

    @SuppressLint("WakelockTimeout")
    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SniperBot:bot")
            .apply {
                setReferenceCounted(false)
                acquire()
            }
    }

    private fun watchNetwork() {
        if (networkRegistered) return
        val manager = getSystemService(ConnectivityManager::class.java)
        BotState.online.value = manager.activeNetwork != null
        manager.registerDefaultNetworkCallback(networkCallback)
        networkRegistered = true
    }

    private fun onNetwork(online: Boolean) {
        BotState.online.value = online
        if (online) pipeline?.reconnect()
        if (BotState.running.value) Notifications.update(this, statusText())
    }

    private fun statusText(): String =
        if (BotState.online.value == false) "নেটওয়ার্ক নেই" else "migration দেখা হচ্ছে; শুধু paper ট্রেড"

    companion object {
        const val ACTION_START = "com.sniperbot.app.START"
        const val ACTION_STOP = "com.sniperbot.app.STOP"
        const val ACTION_KILL = "com.sniperbot.app.KILL"
        const val ACTION_RESUME = "com.sniperbot.app.RESUME"

        fun intent(context: Context, action: String): Intent =
            Intent(context, BotService::class.java).setAction(action)

        fun send(context: Context, action: String) {
            // থেমে থাকা service-কে থামানোর জন্য চালু করার দরকার নেই
            if ((action == ACTION_STOP || action == ACTION_KILL) && !BotState.running.value) {
                (context.applicationContext as App).settings.botWanted = false
                return
            }
            ContextCompat.startForegroundService(context, intent(context, action))
        }
    }
}
