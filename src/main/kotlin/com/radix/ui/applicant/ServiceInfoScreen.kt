package com.radix.ui.applicant

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.radix.domain.engine.Analysis
import com.radix.domain.model.ChangeRecord
import com.radix.domain.model.Permission
import com.radix.domain.model.GovService
import com.radix.domain.model.PreparationStatus
import com.radix.domain.model.ServiceDetail
import com.radix.ui.components.AgencySeal
import com.radix.ui.components.AppButton
import com.radix.ui.components.ButtonKind
import com.radix.ui.components.PageHeader
import com.radix.ui.components.Panel
import com.radix.ui.components.Tabs
import com.radix.ui.components.ValidityStamp
import com.radix.ui.core.AppState
import com.radix.ui.core.Route
import com.radix.ui.core.ViewModel
import com.radix.ui.core.rememberViewModel
import com.radix.ui.theme.Motion
import com.radix.ui.theme.P
import com.radix.ui.theme.Type
import com.radix.ui.tree.Callout
import com.radix.ui.tree.TreeWorkspace

enum class InfoTab(val label: String) {
    REQUIREMENTS("Requirements"), TREE("Requirement tree"), WHY("Why this order"), GUIDE("How to apply"), SOURCES("Official sources"), HISTORY("Update history"),
}

class ServiceInfoViewModel(app: AppState, private val id: Long) : ViewModel(app) {
    var detail by mutableStateOf<ServiceDetail?>(null); private set
    var analysis by mutableStateOf<Analysis?>(null); private set
    var producers by mutableStateOf<Map<Long, GovService>>(emptyMap()); private set
    var folderId by mutableStateOf<Long?>(null); private set
    var history by mutableStateOf<List<ChangeRecord>>(emptyList()); private set
    var tab by mutableStateOf(InfoTab.REQUIREMENTS)
    var selected by mutableStateOf<Long?>(null)

    init {
        val user = app.user
        launch({
            val c = app.container
            val d = c.catalog.detail(id) ?: error("That service is no longer in the directory.")
            val folder = if (user == null || !user.can(Permission.TRACK_PROGRESS)) null
            else c.preparations.folders(user).firstOrNull { it.preparation.serviceId == id && it.preparation.status != PreparationStatus.ARCHIVED }
            Triple(d, c.catalog.analyze(d), c.catalog.producers()) to (folder?.preparation?.id to c.catalog.history(id))
        }) { (t, f) -> detail = t.first; analysis = t.second; producers = t.third; folderId = f.first; history = f.second }
    }

    fun start() {
        val user = app.user ?: return
        launch({ app.container.preparations.start(user, id) }) { fid ->
            app.toasts.success("Folder started. Here's your preparation order.")
            app.changed()
            app.nav.go(Route.Folder(fid))
        }
    }
}

@Composable
fun ServiceInfoScreen(app: AppState, id: Long, startTab: InfoTab? = null) {
    val vm = rememberViewModel(id) { ServiceInfoViewModel(app, id).also { v -> startTab?.let { v.tab = it } } }
    val d = vm.detail ?: return
    val a = vm.analysis ?: return
    val now = System.currentTimeMillis()
    val canEdit = app.user?.can(Permission.MANAGE_SERVICES) == true
    val canPrepare = app.user?.can(Permission.TRACK_PROGRESS) == true
    Column(Modifier.fillMaxSize().padding(start = 40.dp, end = 40.dp, top = 32.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        PageHeader(d.service.name, d.service.summary, onBack = if (app.nav.canGoBack) app.nav::back else null) {
            ValidityStamp(d.service.effectiveValidity(now), d.service.lastVerifiedAt)
            when {
                canEdit -> AppButton("Edit service", { app.nav.go(Route.EditService(id)) }, icon = Icons.Rounded.Edit)
                vm.folderId != null -> AppButton("Open your folder", { app.nav.go(Route.Folder(vm.folderId!!)) }, icon = Icons.Rounded.Folder)
                canPrepare && !d.service.archived -> AppButton("Start a folder", vm::start, icon = Icons.Rounded.CreateNewFolder)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AgencySeal(d.agency, 30)
            Text("${d.agency.name} · ${d.service.channel.label}", style = Type.Small, color = P.muted)
            Text("·", style = Type.Small, color = P.faint)
            Text(d.service.accountability(now), style = Type.Small, color = P.muted)
        }
        Tabs(InfoTab.entries, vm.tab, { vm.tab = it }, { it.label })
        AnimatedContent(vm.tab, Modifier.weight(1f), transitionSpec = { fadeIn(Motion.enter()) togetherWith fadeOut(Motion.exit()) }) { tab ->
            when (tab) {
                InfoTab.REQUIREMENTS -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (d.service.description.isNotBlank()) Text(d.service.description, style = Type.Body, color = P.ink)
                    RequirementGroups(a, d, onPick = { vm.selected = it; vm.tab = InfoTab.TREE })
                    Callout(Icons.Rounded.Info, P.guilloche, P.swapWash,
                        "Start a folder to see the order that fits your situation: what you already have, what doesn't apply, and what you can use instead.")
                }
                InfoTab.TREE -> TreeWorkspace(
                    a, d.service.name, d.agency, vm.producers, vm.selected, { vm.selected = it }, null, null,
                    { app.nav.go(Route.ServiceInfo(it)) }, Modifier.fillMaxSize(),
                )
                InfoTab.WHY -> WhyThisOrder(a, { vm.selected = it; vm.tab = InfoTab.TREE }, browsing = true)
                InfoTab.HISTORY -> Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    Panel(Modifier.fillMaxWidth()) {
                        Text("Every change to this service and to the requirements it uses: who made it and when. Only staff can make changes.",
                            Modifier.padding(bottom = 16.dp), style = Type.Small, color = P.muted)
                        UpdateHistoryList(vm.history)
                    }
                }
                InfoTab.GUIDE -> Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    Panel(Modifier.fillMaxWidth()) {
                        d.service.processingInfo?.let { Text(it, Modifier.padding(bottom = 16.dp), style = Type.Body, color = P.ink) }
                        StepsGuide(d.steps)
                    }
                }
                InfoTab.SOURCES -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Panel(Modifier.fillMaxWidth()) { SourcesList(d.sources) }
                    d.service.officialUrl?.let { url -> AppButton("Open the agency website", { openLink(url) }, kind = ButtonKind.SECONDARY, icon = Icons.AutoMirrored.Rounded.OpenInNew) }
                }
            }
        }
    }
}
