package com.sniperbot.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.sniperbot.app.App

/** ফোন রিস্টার্ট (আনলকের পর) বা অ্যাপ আপডেটের পর বট চালু থাকার কথা হলে আবার চালায়। */
class RestartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        if (!(context.applicationContext as App).settings.botWanted) return
        try {
            BotService.send(context, BotService.ACTION_RESUME)
        } catch (e: IllegalStateException) {
            Notifications.alert(context, "বট চালু হয়নি", "অ্যাপ খুলে Start চাপুন।")
        }
    }
}
