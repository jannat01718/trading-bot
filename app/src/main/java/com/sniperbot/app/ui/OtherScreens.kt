package com.sniperbot.app.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun TokenScreen() = Page("Token") {
    Pending("Address পেস্ট/QR ও টোকেন কার্ড", "৬", "Manual কেনাবেচা।")
    Pending("Limit order", "৬", "দাম ছুঁলে কেনা বা বেচা।")
}

@Composable
fun MoreScreen(open: (Screen) -> Unit) = Page("আরও") {
    listOf(Screen.STRATEGIES, Screen.FILTERS, Screen.WALLET).forEach { screen ->
        Button(onClick = { open(screen) }, modifier = Modifier.fillMaxWidth()) { Text(screen.title) }
    }
}

@Composable
fun StrategiesScreen() = Page("Strategies") {
    Pending("Migration Sniper", "৩", "ডিফল্ট কৌশল।")
    Pending("New Pair", "৭", "ডিফল্টে বন্ধ থাকবে।")
    Pending("Copy trading", "৮", "সর্বোচ্চ ৫টি ওয়ালেট, ডিফল্টে বন্ধ।")
}

@Composable
fun FiltersScreen(open: (Screen) -> Unit) = Page("Filters") {
    OutlinedButton(onClick = { open(Screen.API) }, modifier = Modifier.fillMaxWidth()) {
        Text("API key ও প্ল্যান")
    }
    Pending("স্কোর, ফিল্টার, exit ও ঝুঁকির সেটিং", "৩", "সব সংখ্যা এখান থেকে বদলানো যাবে।")
}

@Composable
fun WalletScreen() = Page("Wallet") {
    Section("মোড") {
        Text("Paper (চালু)")
        Text("Real: তালাবদ্ধ")
    }
    Pending("ওয়ালেট import ও backup", "৫", "এখন কোথাও seed phrase বা private key দেবেন না।")
}
