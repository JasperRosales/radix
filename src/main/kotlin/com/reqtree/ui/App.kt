package com.reqtree.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.reqtree.ui.account.AccountScreen
import com.reqtree.ui.account.ForcePasswordChange
import com.reqtree.ui.admin.ActivityScreen
import com.reqtree.ui.admin.DashboardScreen
import com.reqtree.ui.admin.ReportsScreen
import com.reqtree.ui.admin.RequirementsScreen
import com.reqtree.ui.admin.ServiceEditorScreen
import com.reqtree.ui.admin.ServicesAdminScreen
import com.reqtree.ui.admin.UsersScreen
import com.reqtree.ui.admin.VerificationScreen
import com.reqtree.ui.applicant.DirectoryScreen
import com.reqtree.ui.applicant.FolderScreen
import com.reqtree.ui.applicant.FoldersScreen
import com.reqtree.ui.applicant.HomeScreen
import com.reqtree.ui.applicant.NotificationsScreen
import com.reqtree.ui.applicant.ServiceInfoScreen
import com.reqtree.ui.auth.AuthScreen
import com.reqtree.ui.components.ToastHost
import com.reqtree.ui.core.AppState
import com.reqtree.ui.core.Route
import com.reqtree.ui.shell.Sidebar
import com.reqtree.ui.theme.Motion
import com.reqtree.ui.theme.P
import com.reqtree.ui.theme.RequirementTreeTheme

@Composable
fun App(app: AppState) {
    RequirementTreeTheme(app.dark) {
        Box(Modifier.fillMaxSize().background(P.paper)) {
            AnimatedContent(
                targetState = app.user == null,
                transitionSpec = {
                    fadeIn(Motion.glide(Motion.GRAND, 120)) togetherWith
                        (fadeOut(Motion.glide(420, easing = Motion.Silk)) + scaleOut(Motion.glide(700), targetScale = 1.03f))
                },
            ) { signedOut -> if (signedOut) AuthScreen(app) else Shell(app) }
            ToastHost(app.toasts, Modifier.align(Alignment.BottomEnd))
        }
    }
}

@Composable
private fun Shell(app: AppState) {
    val user = app.user ?: return
    // Arrival after sign-in: the rail slides in from the left edge, then the page settles beside it.
    val arrive = remember { Animatable(0f) }
    LaunchedEffect(Unit) { arrive.animateTo(1f, Motion.glide(1000)) }
    Row(Modifier.fillMaxSize()) {
        Sidebar(app, Modifier.fillMaxHeight().graphicsLayer {
            translationX = -(1f - arrive.value) * 90.dp.toPx()
            alpha = 0.3f + 0.7f * arrive.value
        })
        Box(Modifier.weight(1f).fillMaxHeight()) {
            if (user.mustChangePassword) {
                ForcePasswordChange(app)
            } else {
                AnimatedContent(
                    targetState = app.nav.current,
                    contentKey = { it.contentKey() },
                    transitionSpec = {
                        // Pages rise softly into place (or drop back when going back) while the old one dissolves.
                        val dir = if (app.nav.forward) 1 else -1
                        (fadeIn(Motion.glide(560, 90)) + slideInVertically(Motion.glide(760, 60)) { dir * it / 36 } +
                            scaleIn(Motion.glide(760, 60), initialScale = 0.988f)) togetherWith
                            (fadeOut(Motion.exit(180)) + scaleOut(Motion.exit(220), targetScale = 0.996f))
                    },
                ) { route -> Screen(route, app) }
            }
        }
    }
}

/** Tabs inside a folder change in place; everything else animates as a new page. */
private fun Route.contentKey(): Any = when (this) {
    is Route.Folder -> "folder-$id"
    else -> this
}

@Composable
private fun Screen(route: Route, app: AppState) = when (route) {
    Route.Home -> HomeScreen(app)
    Route.Directory -> DirectoryScreen(app)
    is Route.ServiceInfo -> ServiceInfoScreen(app, route.id)
    Route.Folders -> FoldersScreen(app)
    is Route.Folder -> FolderScreen(app, route.id)
    Route.Notifications -> NotificationsScreen(app)
    Route.Account -> AccountScreen(app)
    Route.Dashboard -> DashboardScreen(app)
    Route.Services -> ServicesAdminScreen(app)
    is Route.EditService -> ServiceEditorScreen(app, route.id)
    is Route.Requirements -> RequirementsScreen(app, route.focus)
    Route.Verification -> VerificationScreen(app)
    Route.Users -> UsersScreen(app)
    Route.Activity -> ActivityScreen(app)
    Route.Reports -> ReportsScreen(app)
}
