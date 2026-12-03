package com.radix.ui.applicant

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.radix.domain.model.Notification
import com.radix.domain.model.NotificationKind
import com.radix.ui.components.AppButton
import com.radix.ui.components.ButtonKind
import com.radix.ui.components.EmptyState
import com.radix.ui.components.HoverRow
import com.radix.ui.components.IconAction
import com.radix.ui.components.PageHeader
import com.radix.ui.components.Panel
import com.radix.ui.core.AppState
import com.radix.ui.core.Format
import com.radix.ui.core.ViewModel
import com.radix.ui.core.rememberViewModel
import com.radix.ui.theme.P
import com.radix.ui.theme.Type

class NotificationsViewModel(app: AppState) : ViewModel(app) {
    var items by mutableStateOf<List<Notification>?>(null)
        private set

    fun load() { val u = app.user ?: return; launch({ app.container.notifications.forUser(u) }) { items = it } }

    fun markAll() {
        val u = app.user ?: return
        launch({ app.container.notifications.markAllRead(u) }) { app.refreshUnread(); load() }
    }

    fun delete(n: Notification) = launch({ app.container.notifications.delete(n.id) }) { app.refreshUnread(); load() }
}

@Composable
fun NotificationsScreen(app: AppState) {
    val vm = rememberViewModel { NotificationsViewModel(app) }
    LaunchedEffect(app.revision) { vm.load() }
    val items = vm.items ?: return
    Column(Modifier.fillMaxSize().padding(40.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        PageHeader("Notifications", if (app.user?.isStaff == true) "Review reminders for the services you're responsible for, and account notices."
            else "Reminders about your folders, changes to services you're preparing for, and announcements.") {
            if (items.any { it.unread }) AppButton("Mark all as read", vm::markAll, kind = ButtonKind.SECONDARY, icon = Icons.Rounded.DoneAll)
        }
        if (items.isEmpty()) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                EmptyState(Icons.Outlined.NotificationsNone, "You're all caught up",
                    "Reminders show up here when a folder has been waiting a while or a service you're preparing for changes.")
            }
        } else {
            Panel(Modifier.fillMaxWidth().weight(1f), padding = PaddingValues(8.dp)) {
                LazyColumn {
                    items(items, key = { it.id }) { n ->
                        Row(Modifier.animateItem(), verticalAlignment = Alignment.CenterVertically) {
                            NotificationRow(n, Modifier.weight(1f)) { openNotification(app, n) }
                            IconAction(Icons.Rounded.DeleteOutline, "Delete", { vm.delete(n) })
                        }
                    }
                }
            }
        }
    }
}

fun NotificationKind.icon() = when (this) {
    NotificationKind.REMINDER -> Icons.Rounded.Alarm
    NotificationKind.BLOCKED -> Icons.Rounded.Block
    NotificationKind.UPDATE -> Icons.Rounded.Update
    NotificationKind.ANNOUNCEMENT -> Icons.Rounded.Campaign
    NotificationKind.SYSTEM -> Icons.Rounded.Person
    NotificationKind.REVIEW -> Icons.Rounded.EventRepeat
}

@Composable
fun NotificationRow(n: Notification, modifier: Modifier = Modifier, compact: Boolean = false, onClick: () -> Unit) {
    val color = when (n.kind) {
        NotificationKind.REMINDER -> P.pending
        NotificationKind.BLOCKED -> P.blocked
        NotificationKind.UPDATE -> P.verify
        NotificationKind.ANNOUNCEMENT -> P.guilloche
        NotificationKind.SYSTEM -> P.slate
        NotificationKind.REVIEW -> P.pending
    }
    HoverRow(onClick, modifier) {
        Box(Modifier.size(if (compact) 30.dp else 38.dp).clip(CircleShape).background(color.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(n.kind.icon(), null, Modifier.size(if (compact) 16.dp else 19.dp), tint = color)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(n.title, style = if (n.unread) Type.SmallStrong else Type.Small, color = P.ink, maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            if (!compact) Text(n.body, style = Type.Small, color = P.muted)
            Text("${n.kind.label} · ${Format.relative(n.createdAt)}", style = Type.Tiny, color = P.faint)
        }
        if (n.unread) Box(Modifier.size(8.dp).clip(CircleShape).background(P.guilloche))
    }
}
