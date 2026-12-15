package com.tinyoffice.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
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
            delay(1200) // let the walk-out animation finish
            AppScanner.terminate(ctx, w.pkg)
            dismissed[w.pkg] = System.currentTimeMillis()
            workers = workers.filter { it.pkg != w.pkg }
            leaving.remove(w.pkg)
            delay(600) // give Android a moment to reclaim the memory
            ram = AppScanner.ram(ctx)
        }
    }

    // Scan right away on resume, then every 10 s, and stop entirely while the app is
    // in the background (a plain LaunchedEffect loop would keep polling there).
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                refresh()
                delay(10_000)
            }
        }
    }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { clock.floatValue = (it - start) / 1_000_000_000f }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(GameColors.Bg)
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        Hud(ram, workers.size, Modifier.padding(8.dp))

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
                .border(4.dp, GameColors.Steel)
        ) {
            when {
                !hasAccess -> Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
                    PixelPanel {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            GameText("PRESS START", GameColors.Orange, 22)
                            GameText(
                                "YOUR STAFF NEEDS A BADGE.\nGRANT USAGE ACCESS SO TINY OFFICE CAN SEE WHICH APPS YOU USED RECENTLY.\nNOTHING LEAVES YOUR PHONE.",
                                GameColors.Text, 12,
                                Modifier,
                            )
                            PixelButton("GRANT ACCESS") {
                                ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                            }
                        }
                    }
                }

                workers.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
                    PixelPanel {
                        GameText(
                            "THE OFFICE IS EMPTY.\nOPEN A FEW APPS, THEN COME BACK TO MEET YOUR STAFF.",
                            GameColors.Text, 12,
                        )
                    }
                }

                else -> BoxWithConstraints(Modifier.fillMaxSize()) {
                    // Capture before entering Column: ColumnScope and BoxWithConstraintsScope are both
                    // @LayoutScopeMarker, so the outer scope's maxHeight isn't reachable implicitly.
                    val visibleHeight = this.maxHeight
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        OfficeCanvas(workers, leaving, clock, minHeight = visibleHeight) { selected = it }
                    }
                }
            }
        }
    }

    selected?.let { w ->
        Dialog(onDismissRequest = { selected = null }) {
            PixelPanel(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    GameText(w.label.uppercase(), GameColors.Orange, 18)
                    GameText(
                        "SEND THIS WORKER HOME?\nANDROID WILL END ITS BACKGROUND PROCESS AND FREE ITS RAM.",
                        GameColors.Text, 12,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PixelButton("SEND HOME", Modifier.weight(1f)) {
                            selected = null
                            sendHome(w)
                        }
                        PixelButton(
                            "CANCEL", Modifier.weight(1f),
                            color = GameColors.Steel, shadow = GameColors.EmptyBlock,
                        ) { selected = null }
                    }
                    GameText(
                        "OPEN APP INFO (FORCE STOP)",
                        GameColors.Muted, 11,
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                ctx.startActivity(
                                    Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.parse("package:${w.pkg}"),
                                    )
                                )
                                selected = null
                            }
                            .padding(vertical = 6.dp),
                    )
                }
            }
        }
    }
}
