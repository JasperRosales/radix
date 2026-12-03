package com.radix.ui.applicant

import com.radix.ui.core.reveal
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.radix.domain.engine.PlanNode
import com.radix.domain.model.ItemState
import com.radix.domain.model.Notification
import com.radix.domain.model.NotificationKind
import com.radix.domain.model.PreparationStatus
import com.radix.domain.model.ServiceSummary
import com.radix.service.FolderSummary
import com.radix.ui.components.AgencySeal
import com.radix.ui.components.AppButton
import com.radix.ui.components.ButtonKind
import com.radix.ui.components.EmptyState
import com.radix.ui.components.HoverRow
import com.radix.ui.components.LinkText
import com.radix.ui.components.PageHeader
import com.radix.ui.components.Panel
import com.radix.ui.components.SectionTitle
import com.radix.ui.components.guillocheWaves
import com.radix.ui.core.AppState
import com.radix.ui.core.Format
import com.radix.ui.core.Route
import com.radix.ui.core.ViewModel
import com.radix.ui.core.rememberViewModel
import com.radix.ui.theme.Fonts
import com.radix.ui.theme.P
import com.radix.ui.theme.Type

class HomeViewModel(app: AppState) : ViewModel(app) {
    var folders by mutableStateOf<List<FolderSummary>?>(null)
        private set
    var notes by mutableStateOf<List<Notification>>(emptyList())
        private set
    var popular by mutableStateOf<List<ServiceSummary>>(emptyList())
        private set

    fun load() {
        val user = app.user ?: return
        val c = app.container
        launch({
            Triple(
                c.preparations.folders(user),
                c.notifications.forUser(user).take(4),
                c.catalog.directory().sortedWith(compareByDescending<ServiceSummary> { it.folderCount }.thenBy { it.service.name }).take(5),
            )
        }) { (f, n, p) -> folders = f; notes = n; popular = p }
    }

    fun markDone(folder: FolderSummary, node: PlanNode) {
        val user = app.user ?: return
        launch({ app.container.preparations.setState(user, folder.preparation.id, node.id, ItemState.COMPLETED) }) {
            app.toasts.success("${node.requirement.name} marked as done.")
            app.changed()
            load()
        }
    }
}

@Composable
fun HomeScreen(app: AppState) {
    val vm = rememberViewModel { HomeViewModel(app) }
    LaunchedEffect(app.revision) { vm.load() }
    val user = app.user ?: return
    val folders = vm.folders ?: return
    val active = folders.filter { it.preparation.status == PreparationStatus.ACTIVE }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(40.dp), verticalArrangement = Arrangement.spacedBy(28.dp)) {
        val summary = if (active.isEmpty()) "Pick a service to see exactly what it asks for."
        else "${Format.plural(active.size, "folder")} in progress · ${active.sumOf { it.progress.remaining }} things left to prepare"
        PageHeader("${Format.greeting()}, ${user.firstName}", summary) {
            AppButton("Find a service", { app.nav.root(Route.Directory) }, icon = Icons.Rounded.Search)
        }
        val spotlight = active.firstOrNull { it.nextUp.isNotEmpty() }
        if (spotlight != null) Box(Modifier.reveal(1)) {
            Spotlight(spotlight, onDone = { vm.markDone(spotlight, it) }, onOpen = { app.nav.go(Route.Folder(spotlight.preparation.id)) })
        }

        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            Column(Modifier.weight(1.9f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SectionTitle("Your folders") { if (folders.isNotEmpty()) LinkText("See all", { app.nav.root(Route.Folders) }) }
                if (folders.isEmpty()) {
                    Panel(Modifier.fillMaxWidth()) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            EmptyState(
                                Icons.Outlined.FolderOpen, "No folders yet",
                                "A folder keeps the requirements for one service, in the order to get them. Start one from the services list.",
                            ) { AppButton("Browse services", { app.nav.root(Route.Directory) }) }
                        }
                    }
                } else {
                    folders.filter { it.preparation.status != PreparationStatus.ARCHIVED }.take(6).chunked(2).forEachIndexed { r, pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            pair.forEachIndexed { c, f ->
                                FolderCard(f, { app.nav.go(Route.Folder(f.preparation.id)) }, Modifier.weight(1f).reveal(3 + r * 2 + c))
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            Column(Modifier.weight(1f).reveal(4), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SectionTitle("Start something new")
                Panel(padding = androidx.compose.foundation.layout.PaddingValues(8.dp)) {
                    vm.popular.forEach { s ->
                        HoverRow({ app.nav.go(Route.ServiceInfo(s.service.id)) }) {
                            AgencySeal(s.agency, 34)
                            Column(Modifier.weight(1f)) {
                                Text(s.service.name, style = Type.SmallStrong, color = P.ink, maxLines = 1)
                                Text("${Format.plural(s.requirementCount, "requirement")} · ${s.agency.code}", style = Type.Tiny, color = P.muted)
                            }
                        }
                    }
                }
                if (vm.notes.isNotEmpty()) {
                    SectionTitle("Latest") { LinkText("All notifications", { app.nav.root(Route.Notifications) }) }
                    Panel(padding = androidx.compose.foundation.layout.PaddingValues(8.dp)) {
                        vm.notes.forEach { n -> NotificationRow(n, compact = true) { openNotification(app, n) } }
                    }
                }
            }
        }
    }
}

/** The single most useful thing to do next, with what it unlocks. */
@Composable
private fun Spotlight(folder: FolderSummary, onDone: (PlanNode) -> Unit, onOpen: () -> Unit) {
    val next = folder.nextUp.first()
    val unlocks = folder.unlockedBy(next.id)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(P.rail)
            .guillocheWaves(Color.White.copy(alpha = 0.05f), lines = 30, spacing = 4f, amplitude = 9f, wavelength = 220f, top = 20f)
            .padding(28.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Next up for ${folder.detail.service.name}", style = Type.Small, color = P.railMuted)
            Text(next.requirement.name, style = Type.H2.copy(fontFamily = Fonts.Serif), color = P.railInk)
            Text(
                when {
                    unlocks.isEmpty() -> "Nothing else is waiting on it. It can be done any time."
                    unlocks.size == 1 -> "Unlocks ${unlocks.first().requirement.name}."
                    else -> "Unlocks ${unlocks.first().requirement.name} and ${Format.plural(unlocks.size - 1, "more requirement")}."
                },
                style = Type.Body, color = P.railMuted,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppButton(next.requirement.doneLabel, { onDone(next) }, kind = ButtonKind.ACCENT, icon = Icons.Rounded.Check)
            AppButton("Open folder", onOpen, kind = ButtonKind.SECONDARY)
        }
        Spacer(Modifier.width(4.dp))
    }
}

fun openNotification(app: AppState, n: Notification) {
    runCatching { app.container.notifications.markRead(n.id) }
    app.refreshUnread()
    when {
        n.kind == NotificationKind.REVIEW -> app.nav.root(Route.Verification)
        n.preparationId != null -> app.nav.go(Route.Folder(n.preparationId))
        n.serviceId != null -> app.nav.go(Route.ServiceInfo(n.serviceId))
    }
}
