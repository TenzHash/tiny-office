package com.tinyoffice.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { TinyOfficeApp() } }
    }
}

@Composable
private fun TinyOfficeApp() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var hasAccess by remember { mutableStateOf(AppScanner.hasUsageAccess(ctx)) }
    var workers by remember { mutableStateOf(emptyList<Worker>()) }
    var ram by remember { mutableStateOf(AppScanner.ram(ctx)) }
    var selected by remember { mutableStateOf<Worker?>(null) }

    // pkg -> time we sent it home; hidden until the app is used again.
    val dismissed = remember { mutableStateMapOf<String, Long>() }
    // pkg -> animation clock value when the walk-out started.
    val leaving = remember { mutableStateMapOf<String, Float>() }
    val clock = remember { mutableFloatStateOf(0f) }

    fun refresh() {
        scope.launch {
            val access = AppScanner.hasUsageAccess(ctx)
            hasAccess = access
            ram = AppScanner.ram(ctx)
            if (access) {
                val list = withContext(Dispatchers.Default) { AppScanner.scan(ctx) }
                workers = list.filter { (dismissed[it.pkg] ?: 0L) < it.lastUsed }
            }
        }
    }

    fun sendHome(w: Worker) {
        leaving[w.pkg] = clock.floatValue
        scope.launch {
            delay(900)
            AppScanner.terminate(ctx, w.pkg)
            dismissed[w.pkg] = System.currentTimeMillis()
            workers = workers.filter { it.pkg != w.pkg }
            leaving.remove(w.pkg)
            delay(600) // give Android a moment to reclaim the memory
            ram = AppScanner.ram(ctx)
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh() }
    LaunchedEffect(Unit) {
        while (true) {
            delay(10_000)
            refresh()
        }
    }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { clock.floatValue = (it - start) / 1_000_000_000f }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFFF5F0E3))
    ) {
        Header(ram)

        when {
            !hasAccess -> PermissionCard {
                ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
            workers.isEmpty() -> Box(Modifier.fillMaxSize().padding(32.dp), Alignment.Center) {
                Text(
                    "The office is empty.\nOpen a few apps, then come back and meet your staff.",
                    textAlign = TextAlign.Center,
                    color = Color(0xFF6B7280),
                )
            }
            else -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                OfficeCanvas(workers, leaving, clock) { selected = it }
            }
        }
    }

    selected?.let { w ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(w.label) },
            text = {
                Column {
                    Text("Send this worker home? Android will end its background process and free its RAM.")
                    TextButton(onClick = {
                        ctx.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${w.pkg}"))
                        )
                        selected = null
                    }) { Text("Open App info (Force stop)") }
                }
            },
            confirmButton = {
                TextButton(onClick = { selected = null; sendHome(w) }) { Text("Send home") }
            },
            dismissButton = { TextButton(onClick = { selected = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Header(ram: RamInfo) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Color(0xFF334155))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Tiny Office", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        LinearProgressIndicator(
            progress = { ram.usedFraction },
            modifier = Modifier.fillMaxWidth(),
            color = Color(0xFFF59E0B),
            trackColor = Color(0xFF64748B),
        )
        Text(
            "Free RAM: ${gb(ram.availBytes)} of ${gb(ram.totalBytes)}   ·   tap a worker to send them home",
            color = Color(0xFFE2E8F0),
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun PermissionCard(onGrant: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Your staff needs a badge", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(
            "Tiny Office needs Usage access to see which apps you used recently. " +
                "Nothing leaves your phone.",
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 16.dp),
        )
        Button(onClick = onGrant) { Text("Grant usage access") }
    }
}

private fun gb(bytes: Long) = "%.1f GB".format(bytes / 1_073_741_824.0)
