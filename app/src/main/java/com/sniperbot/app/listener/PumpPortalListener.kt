package com.sniperbot.app.listener

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

/** একটিই সংযোগ; ফ্রি subscribeMigration, key লাগে না। বিচ্ছিন্ন হলে ক্রমশ বেশি বিরতিতে ফেরে। */
class PumpPortalListener(
    private val scope: CoroutineScope,
    private val onText: (String) -> Unit,
    private val onConnected: (Boolean) -> Unit,
) {
    private val client = OkHttpClient.Builder().pingInterval(30, TimeUnit.SECONDS).build()
    private var socket: WebSocket? = null
    private var retry: Job? = null
    private var delaySeconds = 1L
    private var generation = 0
    private var stopped = false

    @Synchronized
    fun connect() {
        if (stopped) return
        retry?.cancel()
        socket?.cancel()
        val mine = ++generation
        val request = Request.Builder().url("wss://pumpportal.fun/api/data").build()
        socket = client.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    if (!isCurrent(mine)) return
                    webSocket.send("""{"method":"subscribeMigration"}""")
                    onConnected(true)
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    if (!isCurrent(mine)) return
                    delaySeconds = 1
                    onText(text)
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(1000, null)
                    lost(mine)
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = lost(mine)
            },
        )
    }

    @Synchronized
    private fun isCurrent(mine: Int) = !stopped && mine == generation

    @Synchronized
    private fun lost(mine: Int) {
        if (!isCurrent(mine)) return
        onConnected(false)
        val wait = delaySeconds
        delaySeconds = (delaySeconds * 2).coerceAtMost(60)
        retry?.cancel()
        retry = scope.launch {
            delay(wait * 1000)
            connect()
        }
    }

    @Synchronized
    fun stop() {
        stopped = true
        retry?.cancel()
        socket?.cancel()
        socket = null
        onConnected(false)
    }
}
