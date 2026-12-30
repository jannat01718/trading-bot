package com.sniperbot.app.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sniperbot.app.App
import com.sniperbot.app.data.db.Position
import java.math.BigDecimal
import java.math.RoundingMode

@Composable
fun TradesScreen() {
    val app = LocalContext.current.applicationContext as App
    val flow = remember { app.database.positions().latest() }
    val rows by flow.collectAsStateWithLifecycle(emptyList())
    Page("Trades") {
        Text("সবই Paper। আসল টাকা নয়।")
        if (rows.isEmpty()) Text("এখনো কোনো পজিশন নেই।")
        rows.forEach { PositionCard(it) }
        Pending("হাতে Sell ও CSV export", "৪", "পরে আসবে।")
    }
}

@Composable
private fun PositionCard(p: Position) {
    val kind = if (p.shadow) "Shadow" else "Paper"
    val state = if (p.closedAt == null) "খোলা" else "বন্ধ"
    fun sol(v: BigDecimal) = v.setScale(5, RoundingMode.HALF_UP).toPlainString()
    Section("$kind · $state") {
        Text(p.mint)
        Text("খরচ: ${sol(BigDecimal(p.costSol))} SOL")
        Text("ফেরত: ${sol(BigDecimal(p.receivedSol))} SOL")
        if (p.closedAt != null) {
            Text("লাভ/লোকসান: ${sol(BigDecimal(p.receivedSol) - BigDecimal(p.costSol))} SOL")
        }
        p.exitReason?.let { Text("শেষ বিক্রির কারণ: $it") }
    }
}
