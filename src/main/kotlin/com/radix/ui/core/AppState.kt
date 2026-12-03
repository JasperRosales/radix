package com.radix.ui.core

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.radix.app.AppContainer
import com.radix.domain.model.Permission
import com.radix.domain.model.User
import java.io.File

enum class ToastKind { INFO, SUCCESS, ERROR }

data class Toast(val id: Long, val message: String, val kind: ToastKind, val file: File? = null)

/** Short messages that slide in at the bottom of the window. */
class Toaster {
    val items = mutableStateListOf<Toast>()
    private var next = 0L

    fun show(message: String, kind: ToastKind = ToastKind.INFO, file: File? = null) {
        items += Toast(next++, message, kind, file)
        while (items.size > 3) items.removeAt(0)
    }

    fun success(message: String, file: File? = null) = show(message, ToastKind.SUCCESS, file)
    fun error(message: String) = show(message, ToastKind.ERROR)
    fun dismiss(toast: Toast) { items.remove(toast) }
}

/** App-wide state: who is signed in, where they are, and the light or dark look. */
class AppState(val container: AppContainer) {
    var user by mutableStateOf<User?>(null)
        private set
    var dark by mutableStateOf(false)
    var unread by mutableStateOf(0)
        private set
    /** Bumped after changes that other screens should pick up (new notifications, edits). */
    var revision by mutableStateOf(0)
        private set
    val nav = Navigator(Route.Home)
    val toasts = Toaster()

    /** When the person last moved the mouse or pressed a key, for signing out an unattended computer. */
    var lastActivity = System.currentTimeMillis()
        private set

    fun touch() { lastActivity = System.currentTimeMillis() }

    fun signIn(signedIn: User) {
        user = signedIn
        touch()
        nav.root(homeOf(signedIn))
        runCatching {
            container.notifications.sweep(signedIn)
            container.notifications.sweepReviews(signedIn)
        }
        refreshUnread()
    }

    /** Signs out after [IDLE_MINUTES] without input, so a shared office computer isn't left signed in. */
    fun signOutIfIdle(now: Long = System.currentTimeMillis()): Boolean {
        if (user == null || now - lastActivity < IDLE_MINUTES * 60_000) return false
        signOut()
        toasts.show("You were signed out after $IDLE_MINUTES minutes without activity.")
        return true
    }

    fun updateUser(updated: User) { user = updated }

    fun signOut() {
        user?.let { container.auth.logout(it) }
        user = null
        unread = 0
        toasts.items.clear()
        nav.root(Route.Home)
    }

    fun refreshUnread() {
        unread = user?.let { runCatching { container.notifications.unreadCount(it) }.getOrDefault(0) } ?: 0
    }

    fun changed() {
        revision++
        refreshUnread()
    }

    fun homeOf(user: User): Route = when {
        user.can(Permission.VIEW_REPORTS) -> Route.Dashboard
        user.can(Permission.MANAGE_SERVICES) -> Route.Services
        else -> Route.Home
    }

    companion object { const val IDLE_MINUTES = 15L }
}
