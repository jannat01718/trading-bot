package com.sniperbot.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sniperbot.app.App
import com.sniperbot.app.data.db.Migration
import com.sniperbot.app.data.db.Status
import com.sniperbot.app.service.BotState
import com.sniperbot.app.service.DevWatch
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ScannerScreen() {
    val app = LocalContext.current.applicationContext as App
    val flow = remember { app.database.migrations().latest() }
    val rows by flow.collectAsStateWithLifecycle(emptyList())
    val running by BotState.running.collectAsStateWithLifecycle()
    val stream by BotState.stream.collectAsStateWithLifecycle()
    val unknown by BotState.lastUnknownMessage.collectAsStateWithLifecycle()

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Scanner", style = MaterialTheme.typography.headlineSmall)
            Text(
                when {
                    !running -> "বট বন্ধ। Home থেকে Start দিন।"
                    stream -> "migration-এর অপেক্ষায়"
                    else -> "stream যুক্ত হচ্ছে..."
                },
            )
            unknown?.let { Text("stream-এর শেষ অন্য বার্তা: $it", style = MaterialTheme.typography.bodySmall) }
        }
        items(rows, key = { it.signature }) { MigrationCard(it) }
        item { Pending("Verify ও সোশ্যাল যাচাই", "৩", "'যাচাই হয়েছে' মানে নিরাপদ নয়।") }
    }
}

@Composable
private fun MigrationCard(row: Migration) {
    val context = LocalContext.current
    val time = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(row.receivedAt))
    val title = when (row.status) {
        Status.VERIFIED -> "Pool যাচাই হয়েছে"
        Status.REJECTED -> "বাতিল"
        Status.ERROR -> "সমস্যা"
        else -> "যাচাই চলছে"
    }
    Section("$time · $title") {
        Text(row.mint, style = MaterialTheme.typography.bodySmall)
        row.reason?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (row.status == Status.VERIFIED) {
            Text("দাম: ${short(row.priceSol)} SOL")
            Text("Liquidity: ${liquidity(row.liquiditySol)} SOL")
            Text("ডেভ: ${row.developer ?: "অজানা"}", style = MaterialTheme.typography.bodySmall)
            Text("Token program: " + if (row.tokenProgram?.startsWith("Tokenz") == true) "Token-2022" else "SPL Token")
            if (row.mintAuthorityActive == true) Text("Mint authority চালু!", color = MaterialTheme.colorScheme.error)
            if (row.freezeAuthorityActive == true) Text("Freeze authority চালু!", color = MaterialTheme.colorScheme.error)
        }
        row.developer?.let { developer ->
            val watch = remember { DevWatch(context) }
            var blocked by remember(developer) { mutableStateOf(watch.isBlacklisted(developer)) }
            TextButton(onClick = {
                watch.setBlacklisted(developer, !blocked)
                blocked = !blocked
            }) { Text(if (blocked) "Blacklist থেকে সরান" else "ডেভকে blacklist করুন") }
        }
        Row {
            TextButton(onClick = { copy(context, row.mint) }) { Text("Mint কপি") }
            row.poolDataBase64?.let { data ->
                TextButton(onClick = {
                    copy(context, "signature=${row.signature}\nmint=${row.mint}\npool=${row.pool}\ndata=$data")
                }) { Text("পরীক্ষার ডেটা কপি") }
            }
        }
    }
}

/** শুধু public on-chain তথ্য কপি হয়। */
private fun copy(context: Context, text: String) {
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("sniper", text))
}

private fun short(value: String?): String =
    value?.let { BigDecimal(it).round(MathContext(4)).toPlainString() } ?: "অজানা"

private fun liquidity(value: String?): String =
    value?.let { BigDecimal(it).setScale(2, RoundingMode.DOWN).toPlainString() } ?: "অজানা"
