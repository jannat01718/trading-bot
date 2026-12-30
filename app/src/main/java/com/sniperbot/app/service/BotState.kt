package com.sniperbot.app.service

import kotlinx.coroutines.flow.MutableStateFlow

/** service ও UI-র মধ্যে ভাগ করা চলমান অবস্থা। */
object BotState {
    val running = MutableStateFlow(false)
    val online = MutableStateFlow<Boolean?>(null)
    val stream = MutableStateFlow(false)
    val lastEventAt = MutableStateFlow<Long?>(null)
    val lastUnknownMessage = MutableStateFlow<String?>(null)
}
