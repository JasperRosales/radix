package com.reqtree.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.reqtree.data.db.AppPaths
import com.reqtree.ui.core.AppState
import com.reqtree.ui.splash.Splash
import com.reqtree.ui.theme.Motion
import com.reqtree.ui.theme.P
import com.reqtree.ui.theme.RequirementTreeTheme
import com.reqtree.ui.theme.Type

private enum class Stage { SPLASH, APP, ERROR }

/**
 * The window's content: the splash until it has played and the database is open, then the app.
 * The splash lifts away (fading and growing slightly) while the app settles in underneath.
 */
@Composable
fun Root(app: AppState?, failure: Throwable?) {
    var splashDone by remember { mutableStateOf(false) }
    val stage = when {
        !splashDone -> Stage.SPLASH
        failure != null || app == null -> Stage.ERROR
        else -> Stage.APP
    }
    AnimatedContent(
        stage,
        transitionSpec = {
            (fadeIn(Motion.glide(900, 150)) + scaleIn(Motion.glide(1200, 100), initialScale = 0.975f)) togetherWith
                (fadeOut(Motion.glide(650, easing = Motion.Silk)) + scaleOut(Motion.glide(900), targetScale = 1.08f))
        },
    ) { s ->
        when (s) {
            Stage.SPLASH -> Splash(ready = app != null || failure != null) { splashDone = true }
            Stage.APP -> app?.let { App(it) }
            Stage.ERROR -> StartupError(failure)
        }
    }
}

@Composable
private fun StartupError(error: Throwable?) {
    RequirementTreeTheme {
        Column(Modifier.fillMaxSize().background(P.paper).padding(48.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Requirement Tree couldn't open its database", style = Type.H1, color = P.ink)
            Text("It keeps its data in ${AppPaths.database.absolutePath}. Check that this folder can be written to, then reopen the app.",
                style = Type.Body, color = P.muted)
            Text(error?.message ?: "Unknown error", style = Type.Small, color = P.blocked)
        }
    }
}
