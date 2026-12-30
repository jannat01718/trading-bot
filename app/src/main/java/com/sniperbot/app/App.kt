package com.sniperbot.app

import android.app.Application
import com.sniperbot.app.chain.MigrationVerifier
import com.sniperbot.app.chain.RpcClient
import com.sniperbot.app.data.ApiKeyTester
import com.sniperbot.app.data.ApiService
import com.sniperbot.app.data.AppSettings
import com.sniperbot.app.data.CreditMeter
import com.sniperbot.app.data.SecretStore
import com.sniperbot.app.data.db.BotDatabase
import com.sniperbot.app.service.Notifications

class App : Application() {
    val settings by lazy { AppSettings(this) }
    val secrets by lazy { SecretStore(this) }
    val tester by lazy { ApiKeyTester() }
    val database by lazy { BotDatabase.open(this) }

    val credits by lazy {
        CreditMeter(this, limit = { settings.monthlyCredits(ApiService.HELIUS) }) { level ->
            val text = when (level) {
                100 -> "সীমা শেষ। নতুন টোকেন যাচাই বন্ধ।"
                90 -> "নতুন স্বয়ংক্রিয় কেনা বন্ধ থাকবে।"
                else -> "ব্যবহার দেখে নিন।"
            }
            Notifications.alert(this, "Helius credit $level%", text)
        }
    }

    val rpc by lazy {
        RpcClient(
            apiKey = { secrets.read(ApiService.HELIUS) },
            requestsPerSecond = { settings.requestsPerSecond(ApiService.HELIUS) },
            spendCredit = { credits.spend() },
        )
    }

    val verifier by lazy { MigrationVerifier(rpc) }

    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
    }
}
