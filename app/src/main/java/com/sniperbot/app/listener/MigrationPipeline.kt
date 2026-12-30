package com.sniperbot.app.listener

import android.util.Base64
import com.sniperbot.app.chain.MigrationVerifier
import com.sniperbot.app.chain.RpcException
import com.sniperbot.app.chain.Verification
import com.sniperbot.app.data.db.Migration
import com.sniperbot.app.data.db.MigrationDao
import com.sniperbot.app.data.db.Status
import com.sniperbot.app.service.BotState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/** listener → DB → on-chain যাচাই → DB। */
class MigrationPipeline(private val dao: MigrationDao, private val verifier: MigrationVerifier) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // ভিড় হলে সবচেয়ে পুরোনোটা বাদ যায়; DB-তে তা PENDING থেকে পরে মেয়াদোত্তীর্ণ হয়
    private val queue = Channel<Migration>(100, BufferOverflow.DROP_OLDEST)

    private val listener = PumpPortalListener(
        scope,
        onText = ::onText,
        onConnected = { BotState.stream.value = it },
    )

    fun start() {
        repeat(2) {
            scope.launch { for (row in queue) process(row) }
        }
        scope.launch {
            val cutoff = System.currentTimeMillis() - 10 * 60_000
            dao.expirePending(cutoff)
            dao.pendingSince(cutoff).forEach { queue.send(it) }
            dao.prune()
        }
        listener.connect()
    }

    fun reconnect() = listener.connect()

    fun stop() {
        listener.stop()
        queue.close()
        scope.cancel()
    }

    private fun onText(text: String) {
        val message = MigrationMessage.parse(text)
        if (message == null) {
            // subscribe-এর স্বীকৃতি বা অচেনা বার্তা; Scanner-এ দেখানো হয়
            BotState.lastUnknownMessage.value = text.take(300)
            return
        }
        BotState.lastEventAt.value = System.currentTimeMillis()
        scope.launch {
            val row = Migration(message.signature, message.mint, System.currentTimeMillis())
            if (dao.insert(row) != -1L) queue.send(row)
        }
    }

    private suspend fun process(row: Migration) {
        val updated = try {
            if (dao.verifiedCount(row.mint) > 0) {
                row.copy(status = Status.REJECTED, reason = "এই mint আগেই পাওয়া গেছে")
            } else {
                apply(row, verifier.verify(row.signature, row.mint))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: RpcException) {
            row.copy(status = Status.ERROR, reason = e.message)
        } catch (e: Exception) {
            row.copy(status = Status.ERROR, reason = "অপ্রত্যাশিত সমস্যা (${e.javaClass.simpleName})")
        }
        dao.update(updated)
    }

    private fun apply(row: Migration, result: Verification): Migration = when (result) {
        is Verification.Rejected -> row.copy(status = Status.REJECTED, reason = result.reason)
        is Verification.Verified -> row.copy(
            status = Status.VERIFIED,
            pool = result.poolAddress,
            slot = result.slot,
            tokenProgram = result.mint.tokenProgram,
            decimals = result.mint.decimals,
            supply = result.mint.supply.toString(),
            priceSol = result.price.solPerToken.toPlainString(),
            liquiditySol = result.price.liquiditySol.toPlainString(),
            developer = result.pool.developer(),
            mintAuthorityActive = result.mint.mintAuthorityActive,
            freezeAuthorityActive = result.mint.freezeAuthorityActive,
            poolDataBase64 = Base64.encodeToString(result.poolData, Base64.NO_WRAP),
        )
    }
}
