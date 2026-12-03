package com.reqtree.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.reqtree.domain.model.GovService
import com.reqtree.domain.model.ServiceDetail
import com.reqtree.domain.model.Validity
import com.reqtree.ui.applicant.SourcesList
import com.reqtree.ui.components.AgencySeal
import com.reqtree.ui.components.AppButton
import com.reqtree.ui.components.ButtonKind
import com.reqtree.ui.components.EmptyState
import com.reqtree.ui.components.HoverRow
import com.reqtree.ui.components.PageHeader
import com.reqtree.ui.components.Panel
import com.reqtree.ui.components.SectionTitle
import com.reqtree.ui.components.TextInput
import com.reqtree.ui.components.ValidityStamp
import com.reqtree.ui.components.ValidityTag
import com.reqtree.ui.core.AppState
import com.reqtree.ui.core.Format
import com.reqtree.ui.core.Route
import com.reqtree.ui.core.ViewModel
import com.reqtree.ui.core.rememberViewModel
import com.reqtree.ui.theme.P
import com.reqtree.ui.theme.Type
import com.reqtree.ui.tree.Callout

class VerificationViewModel(app: AppState) : ViewModel(app) {
    var queue by mutableStateOf<List<GovService>?>(null); private set
    var detail by mutableStateOf<ServiceDetail?>(null); private set
    var note by mutableStateOf("")
    var working by mutableStateOf(false); private set

    fun load() = launch({ app.container.serviceAdmin.verificationQueue().filter { !it.archived } }) { q ->
        queue = q
        val keep = detail?.service?.id?.takeIf { id -> q.any { it.id == id } } ?: q.firstOrNull()?.id
        keep?.let(::select)
    }

    fun select(id: Long) = launch({ app.container.catalog.detail(id) }) { detail = it; note = "" }

    fun verify(outdated: Boolean) {
        val admin = app.user ?: return
        val id = detail?.service?.id ?: return
        working = true
        launch({
            if (outdated) app.container.serviceAdmin.markOutdated(admin, id, note) else app.container.serviceAdmin.verify(admin, id, note)
        }, onError = { working = false; app.toasts.error(it.message ?: "Couldn't save.") }) {
            working = false
            app.toasts.success(if (outdated) "Marked outdated. Applicants with folders were told." else "Marked verified as of today.")
            app.changed(); load()
        }
    }
}

@Composable
fun VerificationScreen(app: AppState) {
    val vm = rememberViewModel { VerificationViewModel(app) }
    LaunchedEffect(app.revision) { vm.load() }
    val queue = vm.queue ?: return
    val now = System.currentTimeMillis()
    Column(Modifier.fillMaxSize().padding(40.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        PageHeader("Source verification", "Check each service against its official sources. Verified information is due for review again after 180 days.")
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Panel(Modifier.width(400.dp).fillMaxHeight(), padding = PaddingValues(6.dp)) {
                LazyColumn {
                    items(queue, key = { it.id }) { s ->
                        HoverRow({ vm.select(s.id) }, Modifier.animateItem(), selected = vm.detail?.service?.id == s.id,
                            padding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(s.name, style = Type.SmallStrong, color = P.ink, maxLines = 2)
                                Text(s.lastVerifiedAt?.let { "Checked ${Format.relative(it)}" } ?: "Never checked", style = Type.Tiny, color = P.muted)
                            }
                            ValidityTag(s.effectiveValidity(now))
                        }
                    }
                }
            }
            val d = vm.detail
            Box(Modifier.weight(1f).fillMaxHeight()) {
                if (d == null) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyState(Icons.AutoMirrored.Outlined.FactCheck, "Nothing to check", "Add a service first.")
                } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    Panel(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            AgencySeal(d.agency, 46)
                            Column(Modifier.weight(1f)) {
                                Text(d.service.name, style = Type.H2, color = P.ink)
                                Text("${d.agency.name} · ${Format.plural(d.requirements.size, "requirement")} · ${Format.plural(d.steps.size, "step")}", style = Type.Small, color = P.muted)
                            }
                            ValidityStamp(d.service.effectiveValidity(now), d.service.lastVerifiedAt)
                        }
                        Text("Open each source, compare it with the requirements and steps on record, then record what you found. " +
                            "If something changed, edit the service first.", Modifier.padding(top = 16.dp), style = Type.Body, color = P.ink)
                        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AppButton("Edit service", { app.nav.go(Route.EditService(d.service.id)) }, kind = ButtonKind.SECONDARY, icon = Icons.Outlined.Edit, compact = true)
                            AppButton("See it as applicants do", { app.nav.go(Route.ServiceInfo(d.service.id)) }, kind = ButtonKind.GHOST, compact = true)
                        }
                    }
                    Panel(Modifier.fillMaxWidth()) {
                        SectionTitle("Sources on record")
                        Box(Modifier.padding(top = 12.dp)) {
                            if (d.sources.isEmpty()) Callout(Icons.Rounded.ReportProblem, P.pending, P.pendingWash,
                                "No sources yet. Add the agency's official page in the service editor before verifying.")
                            else SourcesList(d.sources)
                        }
                    }
                    Panel(Modifier.fillMaxWidth()) {
                        SectionTitle("Record your check")
                        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            TextInput(vm.note, { vm.note = it }, "Note (optional)", singleLine = false, minLines = 2,
                                placeholder = "Matched the requirements list on the agency site")
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AppButton("Mark verified", { vm.verify(false) }, icon = Icons.Rounded.Verified, busy = vm.working, enabled = d.sources.isNotEmpty())
                                if (d.service.validity != Validity.OUTDATED) AppButton("Mark outdated", { vm.verify(true) }, kind = ButtonKind.DANGER, icon = Icons.Rounded.ReportProblem)
                            }
                        }
                    }
                }
            }
        }
    }
}
