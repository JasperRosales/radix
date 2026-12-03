package com.radix

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.radix.app.AppContainer
import com.radix.app.SelfTest
import com.radix.data.db.AppPaths
import com.radix.ui.Root
import com.radix.ui.core.AppState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.Dimension
import java.io.File
import kotlin.system.exitProcess

fun main(args: Array<String>) {
    if ("--self-test" in args) {
        val out = args.getOrNull(args.indexOf("--self-test") + 1)?.takeIf { !it.startsWith("--") }?.let(::File)
        exitProcess(if (SelfTest.run(out)) 0 else 1)
    }
    application {
        val window = rememberWindowState(size = DpSize(1380.dp, 880.dp), position = WindowPosition(Alignment.Center))
        var app by remember { mutableStateOf<AppState?>(null) }
        var failure by remember { mutableStateOf<Throwable?>(null) }
        // The database opens (and on first run, migrates and seeds) while the splash plays.
        LaunchedEffect(Unit) {
            runCatching { withContext(Dispatchers.IO) { AppPaths.adoptLegacyDatabase(); AppContainer.open() } }
                .onSuccess { app = AppState(it) }
                .onFailure { failure = it }
        }
        Window(
            onCloseRequest = { app?.container?.close(); exitApplication() },
            title = "Radix",
            icon = painterResource("radix.png"),
            state = window,
            onPreviewKeyEvent = { e ->
                app?.touch()
                when {
                    e.type != KeyEventType.KeyDown -> false
                    e.key == Key.F11 -> {
                        window.placement = if (window.placement == WindowPlacement.Fullscreen) WindowPlacement.Floating else WindowPlacement.Fullscreen
                        true
                    }
                    e.isAltPressed && e.key == Key.DirectionLeft -> { app?.nav?.back(); true }
                    else -> false
                }
            },
        ) {
            this.window.minimumSize = Dimension(1120, 720)
            this.window.background = java.awt.Color(0x13, 0x23, 0x3A)
            Root(app, failure)
        }
    }
}
