package com.sniperbot.app.ui

import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.sniperbot.app.App
import com.sniperbot.app.data.ApiService
import com.sniperbot.app.data.KeyRules
import com.sniperbot.app.data.TestResult
import kotlinx.coroutines.launch

@Composable
fun ApiScreen() {
    // key-এর স্ক্রিনে screenshot ও recent-apps প্রিভিউ বন্ধ
    val activity = LocalActivity.current
    DisposableEffect(activity) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
    Page("API key ও প্ল্যান") {
        ApiService.entries.forEach { ServiceCard(it) }
    }
}

@Composable
private fun ServiceCard(service: ApiService) {
    val app = LocalContext.current.applicationContext as App
    val scope = rememberCoroutineScope()

    var saved by remember { mutableStateOf(app.secrets.read(service)?.let(KeyRules::mask)) }
    var input by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    Section(service.title) {
        Text(
            when {
                saved != null -> "সেভ করা: $saved"
                app.secrets.has(service) -> "সেভ করা key পড়া যাচ্ছে না, আবার দিন"
                else -> "কোনো key নেই"
            },
        )
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("নতুন key পেস্ট করুন") },
            singleLine = true,
            enabled = !busy,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val canTest = service != ApiService.PUMPPORTAL
            Button(
                enabled = !busy && input.isNotBlank(),
                onClick = {
                    val key = input.trim()
                    val problem = KeyRules.problem(service, key)
                    if (problem != null) {
                        message = problem
                        return@Button
                    }
                    busy = true
                    message = if (canTest) "পরীক্ষা হচ্ছে..." else null
                    scope.launch {
                        val result = if (canTest) app.tester.test(service, key) else TestResult.Valid
                        message = when (result) {
                            is TestResult.Rejected -> "${result.reason}। আগের key অপরিবর্তিত।"
                            TestResult.Valid ->
                                if (app.secrets.save(service, key)) {
                                    saved = KeyRules.mask(key)
                                    input = ""
                                    if (canTest) "পরীক্ষা পাস, সেভ হয়েছে" else "সেভ হয়েছে (পরীক্ষা করা হয়নি)"
                                } else {
                                    "সেভ করা যায়নি"
                                }
                        }
                        busy = false
                    }
                },
            ) { Text(if (canTest) "পরীক্ষা ও সেভ" else "সেভ") }
            OutlinedButton(
                enabled = !busy && app.secrets.has(service),
                onClick = {
                    app.secrets.delete(service)
                    saved = null
                    message = "মোছা হয়েছে"
                },
            ) { Text("মুছুন") }
        }
        message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }

        if (service.plans.isNotEmpty()) PlanSettings(service)
        if (service == ApiService.PUMPPORTAL) PaidStreamSwitch()
    }
}

@Composable
private fun PlanSettings(service: ApiService) {
    val app = LocalContext.current.applicationContext as App
    var planId by remember { mutableStateOf(app.settings.planId(service)) }
    var credits by remember { mutableStateOf(app.settings.monthlyCredits(service).toString()) }
    var rps by remember { mutableStateOf(app.settings.requestsPerSecond(service).toString()) }
    var note by remember { mutableStateOf<String?>(null) }

    Text("প্ল্যান")
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        service.plans.forEach { plan ->
            FilterChip(
                selected = planId == plan.id,
                onClick = {
                    app.settings.selectPlan(service, plan)
                    planId = plan.id
                    credits = plan.monthlyCredits.toString()
                    rps = plan.requestsPerSecond.toString()
                    note = null
                },
                label = { Text(plan.label) },
            )
        }
    }
    NumberField("মাসিক credit (0 = সীমা নেই)", credits) { credits = it }
    NumberField("request / সেকেন্ড", rps) { rps = it }
    OutlinedButton(onClick = {
        val c = credits.toLongOrNull()
        val r = rps.toIntOrNull()
        note = if (c != null && c >= 0 && r != null && r > 0) {
            app.settings.setLimits(service, c, r)
            "সীমা সেভ হয়েছে"
        } else {
            "সংখ্যা ঠিক নয়"
        }
    }) { Text("সীমা সেভ") }
    note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
}

@Composable
private fun NumberField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

@Composable
private fun PaidStreamSwitch() {
    val app = LocalContext.current.applicationContext as App
    var enabled by remember { mutableStateOf(app.settings.pumpPortalPaidStream) }
    Text("ফ্রি stream-এর জন্য key লাগে না। পেইড trade stream চালু করলে খরচ হবে; ডিফল্ট বন্ধ।")
    Text("পেইড stream চালু (ব্যবহার শুরু ভাগ ২ থেকে)")
    Switch(
        checked = enabled,
        onCheckedChange = {
            enabled = it
            app.settings.pumpPortalPaidStream = it
        },
    )
}
