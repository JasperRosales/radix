package com.radix.ui.applicant

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.radix.domain.engine.NodeStatus
import com.radix.domain.model.ItemState
import com.radix.domain.model.PreparationStatus
import com.radix.service.FolderView
import com.radix.ui.components.AppButton
import com.radix.ui.components.ButtonKind
import com.radix.ui.components.ConfirmDialog
import com.radix.ui.components.EmptyState
import com.radix.ui.components.IconAction
import com.radix.ui.components.LinkText
import com.radix.ui.components.PageHeader
import com.radix.ui.components.Panel
import com.radix.ui.components.ProgressRing
import com.radix.ui.components.SideSheet
import com.radix.ui.components.StackedBar
import com.radix.ui.components.Tabs
import com.radix.ui.components.TextInput
import com.radix.ui.core.AppState
import com.radix.ui.core.FolderTab
import com.radix.ui.core.Format
import com.radix.ui.core.Route
import com.radix.ui.core.rememberViewModel
import com.radix.ui.theme.Motion
import com.radix.ui.theme.P
import com.radix.ui.theme.Type
import com.radix.ui.tree.Callout
import com.radix.ui.tree.NodeDetail
import com.radix.ui.tree.TreeWorkspace

@Composable
fun FolderScreen(app: AppState, id: Long) {
    val vm = rememberViewModel(id) { FolderViewModel(app, id) }
    LaunchedEffect(app.revision) { if (vm.view != null) vm.load() }
    val view = vm.view ?: return
    val tab = (app.nav.current as? Route.Folder)?.tab ?: FolderTab.PLAN
    val archived = view.preparation.status == PreparationStatus.ARCHIVED
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(start = 40.dp, end = 40.dp, top = 32.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PageHeader(
                view.detail.service.name,
                "${view.detail.agency.name} · started ${Format.date(view.preparation.createdAt)}" + if (archived) " · archived" else "",
                onBack = { if (app.nav.canGoBack) app.nav.back() else app.nav.root(Route.Folders) },
                backLabel = "My folders",
            ) {
                if (view.preparation.status == PreparationStatus.COMPLETED) ReadyStamp(big = vm.celebrate)
                AppButton("Export PDF", vm::exportPdf, kind = ButtonKind.SECONDARY, icon = Icons.Rounded.PictureAsPdf, busy = vm.exporting)
                if (archived) IconAction(Icons.Rounded.Unarchive, "Reopen folder", vm::reopen)
                else IconAction(Icons.Outlined.Archive, "Archive folder", vm::archive)
                IconAction(Icons.Outlined.DeleteOutline, "Delete folder", { vm.confirmDelete = true })
            }
            Tabs(FolderTab.entries, tab, { app.nav.replace(Route.Folder(id, it)) }, { it.label },
                count = { t -> if (t == FolderTab.HISTORY) view.events.size.takeIf { it > 0 } else null })
            AnimatedContent(tab, Modifier.weight(1f), transitionSpec = { fadeIn(Motion.enter()) togetherWith fadeOut(Motion.exit()) }) { t ->
                when (t) {
                    FolderTab.PLAN -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        PlanList(
                            view.analysis,
                            onToggle = { n -> if (!archived) vm.setState(n.id, if (n.status == NodeStatus.COMPLETED) ItemState.PENDING else ItemState.COMPLETED) },
                            onDetails = { vm.selected = it.id },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            onUseAlternative = if (archived) null else { alt -> vm.setState(alt, ItemState.COMPLETED) },
                        )
                        Summary(view, vm, Modifier.width(300.dp))
                    }
                    FolderTab.TREE -> TreeWorkspace(
                        view.analysis, view.detail.service.name, view.detail.agency, vm.producers, vm.selected, { vm.selected = it },
                        view.states, if (archived) null else vm::setState, { app.nav.go(Route.ServiceInfo(it)) }, Modifier.fillMaxSize(),
                    )
                    FolderTab.WHY -> WhyThisOrder(view.analysis, { vm.selected = it; app.nav.replace(Route.Folder(id, FolderTab.TREE)) })
                    FolderTab.GUIDE -> Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        Panel(Modifier.fillMaxWidth()) { StepsGuide(view.detail.steps) }
                    }
                    FolderTab.HISTORY -> Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        if (view.events.isEmpty()) EmptyState(Icons.Outlined.History, "Nothing recorded yet", "Each time you change a status it's kept here, with the date.")
                        else Panel(Modifier.fillMaxWidth()) { HistoryTimeline(view.events) }
                    }
                }
            }
        }
        // Checklist details open in a sheet; the tree shows them beside the canvas instead.
        val node = vm.selected?.takeIf { tab == FolderTab.PLAN }?.let { view.analysis.node(it) }
        SideSheet(node != null, { vm.selected = null }, width = 440.dp) {
            node?.let {
                NodeDetail(
                    it, view.analysis, view.states[it.id] ?: ItemState.PENDING, vm.producers,
                    if (archived) null else { s -> vm.setState(it.id, s) },
                    { sid -> vm.selected = null; app.nav.go(Route.ServiceInfo(sid)) }, { other -> vm.selected = other }, { vm.selected = null },
                    onUseAlternative = if (archived) null else { alt -> vm.setState(alt, ItemState.COMPLETED) },
                )
            }
        }
        ConfirmDialog(vm.confirmDelete, "Delete this folder?", "Its checklist and history will be removed for good. Archive it instead to keep a record.",
            "Delete folder", vm::delete, { vm.confirmDelete = false }, danger = true)
    }
}

@Composable
private fun Summary(view: FolderView, vm: FolderViewModel, modifier: Modifier) {
    val a = view.analysis
    val p = a.progress
    Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Panel(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { ProgressRing(p, size = 150.dp, caption = if (p.isReady) "ready to apply" else "done") }
            Column(Modifier.padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StackedBar(p)
                Count(P.done, "Done", p.completed)
                Count(P.verify, "Have it, need to check", p.needsVerification)
                Count(P.pending, "Ready to start", p.pending)
                Count(P.blocked, "Waiting on something", p.blocked + p.deadEnds)
                if (p.notApplicable > 0) Count(P.slate, "Doesn't apply", p.notApplicable)
            }
        }
        SituationPanel(view, vm)
        a.cycle?.let { Callout(Icons.Rounded.WarningAmber, P.blocked, P.blockedWash, "Some requirements wait on each other in a loop. An administrator has to fix this.") }
        if (a.deadEnds.isNotEmpty()) {
            Callout(Icons.Rounded.WarningAmber, P.blocked, P.blockedWash,
                "No accepted alternative for: " + a.deadEnds.joinToString(", ") { a.node(it)?.requirement?.name ?: "?" } + ". Ask the agency what else they accept.")
        }
        Panel(Modifier.fillMaxWidth()) {
            Text("Notes", style = Type.SmallStrong, color = P.muted)
            AnimatedVisibility(!vm.editingNote) {
                Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(view.preparation.note ?: "Jot down office hours, reference numbers or what to bring.", style = Type.Small,
                        color = if (view.preparation.note == null) P.faint else P.ink)
                    LinkText(if (view.preparation.note == null) "Add a note" else "Edit note", { vm.editingNote = true })
                }
            }
            AnimatedVisibility(vm.editingNote) {
                Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextInput(vm.note, { vm.note = it }, null, singleLine = false, minLines = 3)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppButton("Save", vm::saveNote, compact = true)
                        AppButton("Cancel", { vm.editingNote = false }, kind = ButtonKind.GHOST, compact = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun Count(color: Color, label: String, n: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, Modifier.weight(1f), style = Type.Small, color = P.ink)
        Text("$n", style = Type.SmallStrong, color = P.ink)
    }
}
