package com.radix.ui.core

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Top-level places in the sidebar. */
enum class Section { HOME, DIRECTORY, FOLDERS, NOTIFICATIONS, ACCOUNT, DASHBOARD, SERVICES, REQUIREMENTS, VERIFICATION, USERS, ACTIVITY, REPORTS }

enum class FolderTab(val label: String) { PLAN("Checklist"), TREE("Requirement tree"), WHY("Why this order"), GUIDE("How to apply"), HISTORY("History") }

sealed interface Route {
    val section: Section

    data object Home : Route { override val section = Section.HOME }
    data object Directory : Route { override val section = Section.DIRECTORY }
    data class ServiceInfo(val id: Long, val tab: com.radix.ui.applicant.InfoTab? = null) : Route { override val section = Section.DIRECTORY }
    data object Folders : Route { override val section = Section.FOLDERS }
    data class Folder(val id: Long, val tab: FolderTab = FolderTab.PLAN) : Route { override val section = Section.FOLDERS }
    data object Notifications : Route { override val section = Section.NOTIFICATIONS }
    data object Account : Route { override val section = Section.ACCOUNT }
    /** The evaluation questionnaire. */
    data object Evaluate : Route { override val section = Section.ACCOUNT }

    data object Dashboard : Route { override val section = Section.DASHBOARD }
    data object Services : Route { override val section = Section.SERVICES }
    data class EditService(val id: Long?) : Route { override val section = Section.SERVICES }
    data class Requirements(val focus: Long? = null) : Route { override val section = Section.REQUIREMENTS }
    data object Verification : Route { override val section = Section.VERIFICATION }
    data object Users : Route { override val section = Section.USERS }
    data object Activity : Route { override val section = Section.ACTIVITY }
    data object Reports : Route { override val section = Section.REPORTS }
}

/** A simple back stack. Sidebar picks reset it; links inside a screen push onto it. */
class Navigator(start: Route) {
    var stack by mutableStateOf(listOf(start))
        private set
    /** Direction of the last move, so transitions slide the right way. */
    var forward by mutableStateOf(true)
        private set

    val current: Route get() = stack.last()
    val canGoBack: Boolean get() = stack.size > 1

    fun go(route: Route) {
        if (route == current) return
        forward = true
        stack = stack + route
    }

    fun root(route: Route) {
        forward = route.section.ordinal >= current.section.ordinal
        stack = listOf(route)
    }

    /** Replaces the current page, e.g. switching tabs inside a folder. */
    fun replace(route: Route) {
        stack = stack.dropLast(1) + route
    }

    fun back() {
        if (!canGoBack) return
        forward = false
        stack = stack.dropLast(1)
    }
}
