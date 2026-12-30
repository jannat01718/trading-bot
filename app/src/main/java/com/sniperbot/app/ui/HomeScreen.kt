package com.sniperbot.app.ui

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sniperbot.app.App
import com.sniperbot.app.data.ApiService
import com.sniperbot.app.service.BotService
import com.sniperbot.app.service.BotState

@SuppressLint("BatteryLife")
@Composable
fun HomeScreen() {
    val context = LocalContext.current
    val app = context.applicationContext as App
    val running by BotState.running.collectAsStateWithLifecycle()
    val online by BotState.online.collectAsStateWithLifecycle()
    val stream by BotState.stream.collectAsStateWithLifecycle()
    val used by app.credits.used.collectAsStateWithLifecycle()
    val power = remember { context.getSystemService(PowerManager::class.java) }
    var unrestricted by remember { mutableStateOf(power.isIgnoringBatteryOptimizations(context.packageName)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        unrestricted = power.isIgnoringBatteryOptimizations(context.packageName)
    }

    Page("Home") {
        Section("বট") {
            Text(if (running) "অবস্থা: চালু" else "অবস্থা: বন্ধ")
            Text(
                "নেটওয়ার্ক: " + when (online) {
                    true -> "আছে"
                    false -> "নেই"
                    null -> "বট চালু হলে দেখাবে"
                },
            )
            if (running) Text("PumpPortal stream: " + if (stream) "যুক্ত" else "যুক্ত হচ্ছে...")
            if (running) {
                OutlinedButton(onClick = { BotService.send(context, BotService.ACTION_STOP) }) { Text("Stop") }
            } else {
                Button(onClick = { BotService.send(context, BotService.ACTION_START) }) { Text("Start") }
            }
            Text("Start দিলে migration হওয়া টোকেন দেখা ও যাচাই শুরু হয় (Scanner)। কোনো ট্রেড হয় না।")
        }
        Section("API key") {
            ApiService.entries.forEach {
                Text("${it.title}: " + if (app.secrets.has(it)) "সেভ আছে" else "নেই")
            }
            Text("যোগ করুন: আরও → Filters → API")
        }
        Section("Battery") {
            if (unrestricted) {
                Text("Battery optimization বন্ধ আছে।")
            } else {
                Text("পেছনে চলতে Battery optimization বন্ধ করুন।")
                Button(onClick = {
                    try {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                Uri.parse("package:${context.packageName}"),
                            ),
                        )
                    } catch (e: ActivityNotFoundException) {
                        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    }
                }) { Text("অনুমতি দিন") }
            }
            Text("Xiaomi, Oppo, Vivo, Realme ফোনে Autostart চালু করুন এবং অ্যাপের battery সীমা \"No restrictions\" দিন।")
        }
        Pending("PnL চার্ট ও win rate", "৩-৪", "Paper ট্রেড শুরু হলে আসল ডেটা থেকে দেখাবে।")
        Section("Helius credit (আনুমানিক)") {
            val limit = app.settings.monthlyCredits(ApiService.HELIUS)
            Text(if (limit > 0) "এই মাসে: $used / $limit" else "এই মাসে: $used (সীমা দেওয়া নেই)")
            Text("শুধু এই অ্যাপের call গোনা হয়। সঠিক হিসাব Helius dashboard-এ।")
        }
        Section("মনে রাখুন") {
            Text("Stop-loss ইত্যাদি ফোনে চলে, on-chain order নয়। ফোন বন্ধ বা অফলাইন থাকলে কাজ করবে না।")
        }
    }
}
