package com.reqtree.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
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
                transitionSpec = { fadeIn(Motion.enter(Motion.LONG)) togetherWith fadeOut(Motion.exit()) },
            ) { signedOut -> if (signedOut) AuthScreen(app) else Shell(app) }
            ToastHost(app.toasts, Modifier.align(Alignment.BottomEnd))
        }
    }
}

@Composable
private fun Shell(app: AppState) {
    val user = app.user ?: return
    Row(Modifier.fillMaxSize()) {
        Sidebar(app, Modifier.fillMaxHeight())
        Box(Modifier.weight(1f).fillMaxHeight()) {
            if (user.mustChangePassword) {
                ForcePasswordChange(app)
            } else {
                AnimatedContent(
                    targetState = app.nav.current,
                    contentKey = { it.contentKey() },
                    transitionSpec = {
                        val dir = if (app.nav.forward) 1 else -1
                        (fadeIn(Motion.enter()) + slideInHorizontally(Motion.enter()) { dir * it / 14 }) togetherWith
                            (fadeOut(Motion.exit()) + slideOutHorizontally(Motion.exit()) { -dir * it / 20 })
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
