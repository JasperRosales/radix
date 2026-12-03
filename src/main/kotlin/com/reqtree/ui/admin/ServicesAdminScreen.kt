package com.reqtree.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import com.reqtree.domain.model.ServiceSummary
import com.reqtree.ui.components.AgencySeal
import com.reqtree.ui.components.AppButton
import com.reqtree.ui.components.Chip
import com.reqtree.ui.components.HoverRow
import com.reqtree.ui.components.IconAction
import com.reqtree.ui.components.PageHeader
import com.reqtree.ui.components.Panel
import com.reqtree.ui.components.TextInput
import com.reqtree.ui.components.Toggle
import com.reqtree.ui.components.ValidityStamp
import com.reqtree.ui.components.ValidityTag
import com.reqtree.ui.core.AppState
import com.reqtree.ui.core.Format
import com.reqtree.ui.core.Route
import com.reqtree.ui.core.ViewModel
import com.reqtree.ui.core.rememberViewModel
import com.reqtree.ui.theme.P
import com.reqtree.ui.theme.Type

class ServicesAdminViewModel(app: AppState) : ViewModel(app) {
    var all by mutableStateOf<List<ServiceSummary>?>(null); private set
    var query by mutableStateOf("")
    var agency by mutableStateOf<String?>(null)
    var showArchived by mutableStateOf(false)

    fun load() = launch({ app.container.catalog.directory(includeArchived = true) }) { all = it }

    fun setArchived(s: ServiceSummary, archived: Boolean) {
        val admin = app.user ?: return
        launch({ app.container.serviceAdmin.setArchived(admin, s.service.id, archived) }) {
            app.toasts.success(if (archived) "${s.service.name} archived." else "${s.service.name} is back in the directory.")
            app.changed()
        }
    }

    fun shown(): List<ServiceSummary> = all.orEmpty().filter {
        (showArchived || !it.service.archived) && (agency == null || it.agency.code == agency) &&
            (query.isBlank() || it.service.name.contains(query, true) || it.agency.name.contains(query, true))
    }
}

@Composable
fun ServicesAdminScreen(app: AppState) {
    val vm = rememberViewModel { ServicesAdminViewModel(app) }
    LaunchedEffect(app.revision) { vm.load() }
    val all = vm.all ?: return
    val now = System.currentTimeMillis()
    Column(Modifier.fillMaxSize().padding(40.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        PageHeader("Services", "Add services, change what they ask for, or archive the ones that no longer apply.") {
            AppButton("Add service", { app.nav.go(Route.EditService(null)) }, icon = Icons.Rounded.Add)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            TextInput(vm.query, { vm.query = it }, null, Modifier.width(300.dp), placeholder = "Search services", leading = Icons.Rounded.Search)
            Chip("All", vm.agency == null, { vm.agency = null })
            all.map { it.agency.code }.distinct().forEach { code -> Chip(code, vm.agency == code, { vm.agency = if (vm.agency == code) null else code }) }
            Row(Modifier.weight(1f)) {}
            Toggle(vm.showArchived, { vm.showArchived = it }, "Show archived")
        }
        Panel(Modifier.fillMaxWidth().weight(1f), padding = PaddingValues(8.dp)) {
            LazyColumn {
                items(vm.shown(), key = { it.service.id }) { s ->
                    HoverRow({ app.nav.go(Route.EditService(s.service.id)) }, Modifier.animateItem().alpha(if (s.service.archived) 0.55f else 1f)) {
                        AgencySeal(s.agency, 38)
                        Column(Modifier.weight(1f)) {
                            Text(s.service.name + if (s.service.archived) " (archived)" else "", style = Type.BodyStrong, color = P.ink)
                            Text("${s.agency.code} · ${Format.plural(s.requirementCount, "requirement")} · ${Format.plural(s.folderCount, "folder")} · updated ${Format.relative(s.service.updatedAt)}",
                                style = Type.Small, color = P.muted)
                        }
                        ValidityTag(s.service.effectiveValidity(now))
                        Row {
                            IconAction(Icons.Outlined.Visibility, "See it as applicants do", { app.nav.go(Route.ServiceInfo(s.service.id)) })
                            IconAction(Icons.Outlined.Edit, "Edit", { app.nav.go(Route.EditService(s.service.id)) })
                            if (s.service.archived) IconAction(Icons.Outlined.Unarchive, "Restore", { vm.setArchived(s, false) })
                            else IconAction(Icons.Outlined.Archive, "Archive", { vm.setArchived(s, true) })
                        }
                    }
                }
            }
        }
    }
}
