package com.sniperbot.app.ui

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sniperbot.app.service.BotService

enum class Screen(val title: String, val glyph: String?, val parent: String? = null) {
    HOME("Home", "⌂"),
    SCANNER("Scanner", "◎"),
    TRADES("Trades", "⇅"),
    TOKEN("Token", "◈"),
    MORE("আরও", "☰"),
    STRATEGIES("Strategies", null, "MORE"),
    FILTERS("Filters", null, "MORE"),
    WALLET("Wallet", null, "MORE"),
    API("API", null, "FILTERS"),
}

private val Colors = darkColorScheme(
    primary = Color(0xFF35D07F),
    onPrimary = Color(0xFF00210F),
    background = Color(0xFF0E1116),
    surface = Color(0xFF0E1116),
    error = Color(0xFFFF6B6B),
)

class MainActivity : ComponentActivity() {
    private val askNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 && savedInstanceState == null) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            MaterialTheme(colorScheme = Colors) {
                Surface(Modifier.fillMaxSize()) { MainScaffold() }
            }
        }
    }
}

@Composable
private fun MainScaffold() {
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    val parent = screen.parent?.let { Screen.valueOf(it) }
    BackHandler(enabled = screen != Screen.HOME) { screen = parent ?: Screen.HOME }

    // কোন নিচের ট্যাব বাছা দেখাবে
    var tab = screen
    while (tab.parent != null) tab = Screen.valueOf(tab.parent!!)

    Scaffold(
        topBar = { Header() },
        bottomBar = {
            NavigationBar {
                Screen.entries.filter { it.glyph != null }.forEach { item ->
                    NavigationBarItem(
                        selected = tab == item,
                        onClick = { screen = item },
                        icon = { Text(item.glyph!!, style = MaterialTheme.typography.titleLarge) },
                        label = { Text(item.title) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).imePadding()) {
            val open: (Screen) -> Unit = { screen = it }
            when (screen) {
                Screen.HOME -> HomeScreen()
                Screen.SCANNER -> ScannerScreen()
                Screen.TRADES -> TradesScreen()
                Screen.TOKEN -> TokenScreen()
                Screen.MORE -> MoreScreen(open)
                Screen.STRATEGIES -> StrategiesScreen()
                Screen.FILTERS -> FiltersScreen(open)
                Screen.WALLET -> WalletScreen()
                Screen.API -> ApiScreen()
            }
        }
    }
}

@Composable
private fun Header() {
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text("PAPER", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
            Text("ব্যালেন্স: বাকি (ভাগ ৩)", style = MaterialTheme.typography.bodySmall)
        }
        Button(
            onClick = { BotService.send(context, BotService.ACTION_KILL) },
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = Color.Black,
            ),
        ) { Text("KILL") }
    }
}
