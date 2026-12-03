package com.radix.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.radix.domain.model.Channel
import com.radix.domain.model.GovService
import com.radix.domain.model.User
import com.radix.ui.components.AppButton
import com.radix.ui.components.ButtonKind
import com.radix.ui.components.PageHeader
import com.radix.ui.components.Panel
import com.radix.ui.components.SectionTitle
import com.radix.ui.components.Select
import com.radix.ui.components.TextInput
import com.radix.ui.core.AppState
import com.radix.ui.core.rememberViewModel
import com.radix.ui.theme.P
import com.radix.ui.theme.Type
import com.radix.ui.tree.Callout

@Composable
fun ServiceEditorScreen(app: AppState, id: Long?) {
    val vm = rememberViewModel(id) { ServiceEditorViewModel(app, id) }
    if (!vm.loaded) return
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(40.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        PageHeader(
            if (vm.isNew) "Add a service" else "Edit ${vm.name}",
            "Every change is recorded in the service's update history with your name. Changes to a verified service mark it as due for review, " +
                "and applicants with folders for it are notified.",
            onBack = app.nav::back,
        ) {
            AppButton("Cancel", app.nav::back, kind = ButtonKind.GHOST)
            AppButton("Save service", vm::save, icon = Icons.Rounded.Save, busy = vm.saving)
        }
        vm.error?.let { Callout(Icons.Rounded.ErrorOutline, P.blocked, P.blockedWash, it) }
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Panel(Modifier.weight(1f)) {
                SectionTitle("About the service")
                Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    vm.agency?.let { a -> Select("Agency", vm.agencies, a, { vm.agency = it }, { "${it.code}: ${it.name}" }) }
                    TextInput(vm.name, { vm.name = it }, "Service name", placeholder = "Birth certificate copy request")
                    TextInput(vm.summary, { vm.summary = it }, "One-line summary", placeholder = "What the applicant gets")
                    TextInput(vm.description, { vm.description = it }, "Description", singleLine = false, minLines = 3)
                    Select("Where it's done", Channel.entries, vm.channel, { vm.channel = it }, { it.label })
                    TextInput(vm.processing, { vm.processing = it }, "Processing information (optional)", singleLine = false, minLines = 2,
                        help = "Only add fees or processing times you've confirmed with the agency.")
                    TextInput(vm.url, { vm.url = it }, "Official website", placeholder = "https://")
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Select("Check against sources every", (GovService.REVIEW_CHOICES + vm.reviewDays).distinct().sorted(), vm.reviewDays,
                            { vm.reviewDays = it }, { "$it days" }, Modifier.weight(1f))
                        if (vm.canAssign) Select<User?>("Responsible administrator", listOf<User?>(null) + vm.administrators, vm.responsible,
                            { vm.responsible = it }, { it?.fullName ?: "Nobody yet" }, Modifier.weight(1f))
                        else Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Responsible administrator", style = Type.SmallStrong, color = P.ink)
                            Text(vm.responsible?.fullName ?: "Nobody yet. An administrator assigns this.", style = Type.Body, color = P.muted)
                        }
                    }
                }
            }
            Panel(Modifier.weight(1f)) {
                SectionTitle("Official sources")
                Text("Where the requirements come from. Verification records the date you last checked them.",
                    Modifier.padding(top = 4.dp, bottom = 12.dp), style = Type.Small, color = P.muted)
                SourcesEditor(vm)
            }
        }
        Panel(Modifier.fillMaxWidth()) {
            SectionTitle("Requirements")
            Text("Pick from the shared requirement list so one document isn't entered twice. Prerequisites and alternatives are set on the Requirements page.",
                Modifier.padding(top = 4.dp, bottom = 12.dp), style = Type.Small, color = P.muted)
            LinksEditor(vm)
        }
        Panel(Modifier.fillMaxWidth()) {
            SectionTitle("Steps to apply")
            Column(Modifier.padding(top = 12.dp)) { StepsEditor(vm) }
        }
    }
}
