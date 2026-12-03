package com.reqtree.ui.admin

import com.reqtree.ui.core.reveal
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.reqtree.domain.model.Validity
import com.reqtree.service.AdminStats
import com.reqtree.ui.components.AppButton
import com.reqtree.ui.components.BarList
import com.reqtree.ui.components.BigFigure
import com.reqtree.ui.components.ButtonKind
import com.reqtree.ui.components.DayColumns
import com.reqtree.ui.components.Hairline
import com.reqtree.ui.components.LinkText
import com.reqtree.ui.components.MixBar
import com.reqtree.ui.components.MixPart
import com.reqtree.ui.components.Modal
import com.reqtree.ui.components.PageHeader
import com.reqtree.ui.components.Panel
import com.reqtree.ui.components.SectionTitle
import com.reqtree.ui.components.TextInput
import com.reqtree.ui.core.AppState
import com.reqtree.ui.core.Format
import com.reqtree.ui.core.Route
import com.reqtree.ui.core.ViewModel
import com.reqtree.ui.core.rememberViewModel
import com.reqtree.ui.theme.P
import com.reqtree.ui.theme.Type

class DashboardViewModel(app: AppState) : ViewModel(app) {
    var stats by mutableStateOf<AdminStats?>(null); private set
    var announcing by mutableStateOf(false)
    var title by mutableStateOf("")
    var body by mutableStateOf("")

    fun load() = launch({ app.container.analytics.adminStats() }) { stats = it }

    fun announce() {
        val admin = app.user ?: return
        launch({ app.container.notifications.announce(admin, title, body) }) { n ->
            announcing = false; title = ""; body = ""
            app.toasts.success("Announcement sent to ${Format.plural(n, "applicant")}.")
            load()
        }
    }
}

@Composable
fun DashboardScreen(app: AppState) {
    val vm = rememberViewModel { DashboardViewModel(app) }
    LaunchedEffect(app.revision) { vm.load() }
    val s = vm.stats ?: return
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(40.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            PageHeader("${Format.greeting()}, ${app.user?.firstName}", "How applicants are doing, and what in the directory needs your attention.") {
                AppButton("Send announcement", { vm.announcing = true }, kind = ButtonKind.SECONDARY, icon = Icons.Rounded.Campaign)
                AppButton("Review sources", { app.nav.root(Route.Verification) })
            }
            Panel(Modifier.reveal(1).fillMaxWidth().height(IntrinsicSize.Min), padding = PaddingValues(horizontal = 28.dp, vertical = 22.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    listOf(
                        s.services to "services in the directory",
                        s.applicants to "registered applicants",
                        s.activeFolders to "folders in progress",
                        s.readyFolders to "folders ready to apply",
                    ).forEachIndexed { i, (n, label) ->
                        if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(P.line))
                        BigFigure(n, label, Modifier.weight(1f).padding(start = if (i == 0) 0.dp else 28.dp))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Panel(Modifier.weight(1.5f).reveal(2)) {
                    SectionTitle("Checklist updates, last 14 days")
                    Text("Each bar is one day of applicants marking requirements. Average folder progress: ${s.averageProgress}%.",
                        Modifier.padding(top = 4.dp, bottom = 16.dp), style = Type.Small, color = P.muted)
                    DayColumns(s.days, { it.updates }, "update")
                }
                Panel(Modifier.weight(1f).reveal(3)) {
                    SectionTitle("Information status") { LinkText("Open queue", { app.nav.root(Route.Verification) }) }
                    Text(if (s.needsAttention == 0) "Every service was checked recently." else "${Format.plural(s.needsAttention, "service")} to check against official sources.",
                        Modifier.padding(top = 4.dp, bottom = 16.dp), style = Type.Small, color = P.muted)
                    MixBar(
                        listOf(
                            MixPart(Validity.VERIFIED.label, s.validityMix[Validity.VERIFIED] ?: 0, P.done, Icons.Rounded.CheckCircle),
                            MixPart(Validity.NEEDS_REVIEW.label, s.validityMix[Validity.NEEDS_REVIEW] ?: 0, P.pending, Icons.Rounded.Schedule),
                            MixPart(Validity.UNVERIFIED.label, s.validityMix[Validity.UNVERIFIED] ?: 0, P.verify, Icons.AutoMirrored.Rounded.HelpOutline),
                            MixPart(Validity.OUTDATED.label, s.validityMix[Validity.OUTDATED] ?: 0, P.blocked, Icons.Rounded.ReportProblem),
                        ),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Panel(Modifier.weight(1.2f).reveal(4)) {
                    SectionTitle("Folders by service")
                    Box(Modifier.padding(top = 16.dp)) {
                        if (s.foldersByService.isEmpty()) Text("No folders yet. They appear here as applicants start preparing.", style = Type.Small, color = P.muted)
                        else BarList(s.foldersByService.take(8).map { it.first.service.name to it.second }, "folder") { i ->
                            app.nav.go(Route.ServiceInfo(s.foldersByService[i].first.service.id))
                        }
                    }
                }
                Column(Modifier.weight(1f).reveal(5), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    Panel(Modifier.fillMaxWidth()) {
                        SectionTitle("Common bottlenecks")
                        Text("Prerequisites that are holding applicants back right now.", Modifier.padding(top = 4.dp, bottom = 10.dp), style = Type.Small, color = P.muted)
                        if (s.bottlenecks.isEmpty()) Text("Nothing is blocking anyone at the moment.", style = Type.Small, color = P.muted)
                        s.bottlenecks.forEach { (r, n) ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                LinkText(r.name, { app.nav.root(Route.Requirements(r.id)) }, Modifier.weight(1f))
                                Text(Format.plural(n, "folder"), style = Type.SmallStrong, color = P.ink)
                            }
                        }
                    }
                    Panel(Modifier.fillMaxWidth()) {
                        SectionTitle("Recent activity") { LinkText("Full log", { app.nav.root(Route.Activity) }) }
                        Column(Modifier.padding(top = 8.dp)) {
                            s.recent.take(6).forEachIndexed { i, e ->
                                if (i > 0) Hairline()
                                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("${e.username ?: "system"}: ${actionLabel(e.action)}", Modifier.weight(1f), style = Type.Small, color = P.ink, maxLines = 1)
                                    Text(Format.relative(e.at), style = Type.Tiny, color = P.muted)
                                }
                            }
                        }
                    }
                }
            }
        }
        Modal(vm.announcing, { vm.announcing = false }, width = 520.dp) {
            Text("Send an announcement", style = Type.H2, color = P.ink)
            Text("Every active applicant gets it in their notifications.", style = Type.Body, color = P.muted)
            TextInput(vm.title, { vm.title = it }, "Title", placeholder = "PSA outlets closed on Monday")
            TextInput(vm.body, { vm.body = it }, "Message", singleLine = false, minLines = 4)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                AppButton("Cancel", { vm.announcing = false }, kind = ButtonKind.GHOST)
                AppButton("Send", vm::announce, icon = Icons.Rounded.Campaign)
            }
        }
    }
}

/** Plain words for logged actions. */
fun actionLabel(action: String): String = action.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }
