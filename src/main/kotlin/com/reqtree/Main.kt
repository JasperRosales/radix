package com.reqtree

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.reqtree.app.AppContainer
import com.reqtree.app.SelfTest
import com.reqtree.data.db.AppPaths
import com.reqtree.ui.App
import com.reqtree.ui.core.AppState
import com.reqtree.ui.theme.P
import com.reqtree.ui.theme.RequirementTreeTheme
import com.reqtree.ui.theme.Type
import java.awt.Dimension
import java.io.File
import kotlin.system.exitProcess

fun main(args: Array<String>) {
    if ("--self-test" in args) {
        val out = args.getOrNull(args.indexOf("--self-test") + 1)?.takeIf { !it.startsWith("--") }?.let(::File)
        exitProcess(if (SelfTest.run(out)) 0 else 1)
    }
    val opened = runCatching { AppContainer.open() }
    val state = opened.getOrNull()?.let(::AppState)
    application {
        val window = rememberWindowState(size = DpSize(1380.dp, 880.dp))
        Window(
            onCloseRequest = { opened.getOrNull()?.close(); exitApplication() },
            title = "Requirement Tree",
            icon = painterResource("requirement-tree.png"),
            state = window,
            onPreviewKeyEvent = { e ->
                when {
                    e.type != KeyEventType.KeyDown -> false
                    e.key == Key.F11 -> {
                        window.placement = if (window.placement == WindowPlacement.Fullscreen) WindowPlacement.Floating else WindowPlacement.Fullscreen
                        true
                    }
                    e.isAltPressed && e.key == Key.DirectionLeft -> { state?.nav?.back(); true }
                    else -> false
                }
            },
        ) {
            this.window.minimumSize = Dimension(1120, 720)
            if (state == null) StartupError(opened.exceptionOrNull()) else App(state)
        }
    }
}

@androidx.compose.runtime.Composable
private fun StartupError(error: Throwable?) {
    RequirementTreeTheme {
        Column(Modifier.fillMaxSize().padding(48.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Requirement Tree couldn't open its database", style = Type.H1, color = P.ink)
            Text("It keeps its data in ${AppPaths.database.absolutePath}. Check that this folder can be written to, then reopen the app.",
                style = Type.Body, color = P.muted)
            Text(error?.message ?: "Unknown error", style = Type.Small, color = P.blocked)
        }
    }
}
