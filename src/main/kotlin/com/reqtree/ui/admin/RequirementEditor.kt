package com.reqtree.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.reqtree.domain.model.Agency
import com.reqtree.domain.model.Category
import com.reqtree.domain.model.GovService
import com.reqtree.domain.model.Requirement
import com.reqtree.ui.components.AppButton
import com.reqtree.ui.components.ButtonKind
import com.reqtree.ui.components.Chip
import com.reqtree.ui.components.Hairline
import com.reqtree.ui.components.IconAction
import com.reqtree.ui.components.LinkText
import com.reqtree.ui.components.Panel
import com.reqtree.ui.components.SectionTitle
import com.reqtree.ui.components.Select
import com.reqtree.ui.components.TextInput
import com.reqtree.ui.core.Format
import com.reqtree.ui.theme.P
import com.reqtree.ui.theme.Type
import com.reqtree.ui.tree.Callout

@Composable
fun RequirementEditor(vm: RequirementsViewModel, d: RequirementsViewModel.Data) {
    val archived = vm.selected in d.archived
    Panel(Modifier.fillMaxWidth()) {
        SectionTitle(if (vm.creating) "New requirement" else "Details") {
            if (!vm.creating) {
                if (archived) AppButton("Restore", { vm.setArchived(false) }, kind = ButtonKind.SECONDARY, icon = Icons.Outlined.Unarchive, compact = true)
                else AppButton("Archive", { vm.setArchived(true) }, kind = ButtonKind.GHOST, icon = Icons.Outlined.Archive, compact = true)
            }
            AppButton(if (vm.creating) "Add requirement" else "Save", vm::save, icon = Icons.Rounded.Save, compact = true)
        }
        Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            vm.problem?.let { Callout(Icons.Rounded.ErrorOutline, P.blocked, P.blockedWash, it) }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                TextInput(vm.name, { vm.name = it }, "Name", Modifier.weight(1f))
                Select("Kind", Category.entries, vm.cat, { vm.cat = it }, { it.label }, Modifier.width(240.dp))
            }
            TextInput(vm.description, { vm.description = it }, "What it is", singleLine = false, minLines = 2)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                TextInput(vm.issuer, { vm.issuer = it }, "Issued by", Modifier.weight(1f))
                Select<GovService?>("Get it through (service)", listOf<GovService?>(null) + d.services, vm.producedBy, { vm.producedBy = it },
                    { it?.name ?: "Not a service in the directory" }, Modifier.weight(1f))
            }
            TextInput(vm.howToGet, { vm.howToGet = it }, "How to get it")
            TextInput(vm.validity, { vm.validity = it }, "Validity note", placeholder = "Must not be expired")
        }
    }
}

/** Prerequisites, dependents, alternatives and impact for the selected requirement. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RequirementLinks(vm: RequirementsViewModel, d: RequirementsViewModel.Data) {
    val id = vm.selected ?: return
    val prereqs = d.deps.filter { it.requirementId == id }
    val dependents = d.deps.filter { it.prerequisiteId == id }
    val alts = d.alts.filter { it.requirementId == id }
    val candidates = d.all.values.filter { it.id != id && prereqs.none { p -> p.prerequisiteId == it.id } && it.id !in d.archived }.sortedBy { it.name }
    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Panel(Modifier.weight(1f)) {
            SectionTitle("Needs first")
            Text("Applicants can't prepare this until these are ready. Links that would form a loop are refused.",
                Modifier.padding(top = 4.dp, bottom = 12.dp), style = Type.Small, color = P.muted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                prereqs.forEach { dep ->
                    Chip(d.all[dep.prerequisiteId]?.name ?: "?", true, { vm.removePrerequisite(dep.prerequisiteId) },
                        leading = { androidx.compose.material3.Icon(Icons.Rounded.Close, "Remove", Modifier.width(14.dp), tint = P.paper) })
                }
                if (prereqs.isEmpty()) Text("Nothing. It can be prepared right away.", style = Type.Small, color = P.faint)
            }
            Select<Requirement?>("Add a prerequisite", listOf<Requirement?>(null) + candidates, null, { it?.let(vm::addPrerequisite) },
                { it?.name ?: "Choose a requirement" }, Modifier.padding(top = 14.dp).fillMaxWidth())
            Hairline(Modifier.padding(vertical = 16.dp))
            Text("Needed by", style = Type.SmallStrong, color = P.muted)
            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                dependents.forEach { dep -> Chip(d.all[dep.requirementId]?.name ?: "?", false, { vm.select(dep.requirementId) }) }
                if (dependents.isEmpty()) Text("No other requirement waits on this one.", style = Type.Small, color = P.faint)
            }
            vm.impact?.let { imp ->
                Hairline(Modifier.padding(vertical = 16.dp))
                Text("If you change it", style = Type.SmallStrong, color = P.muted)
                Text(
                    "Reaches ${Format.plural(imp.services.size, "service")}" +
                        (if (imp.dependents.isNotEmpty()) " through ${Format.plural(imp.dependents.size, "dependent requirement")}" else "") +
                        " and ${Format.plural(imp.activeFolders, "folder")} in progress. Those applicants get a notice.",
                    Modifier.padding(top = 6.dp), style = Type.Small, color = P.ink,
                )
                Text(imp.services.joinToString(", ") { it.name }, Modifier.padding(top = 4.dp), style = Type.Tiny, color = P.muted)
            }
        }
        Panel(Modifier.weight(1f)) {
            SectionTitle("Accepted instead")
            Text("Officially accepted substitutes. Applicants who can't get this one are routed through an alternative.",
                Modifier.padding(top = 4.dp, bottom = 12.dp), style = Type.Small, color = P.muted)
            alts.forEach { alt ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        LinkText(d.all[alt.alternativeId]?.name ?: "?", { vm.select(alt.alternativeId) })
                        Text((alt.condition ?: "") + (alt.agencyId?.let { a -> " · only for ${d.agencies.firstOrNull { it.id == a }?.code}" } ?: ""),
                            style = Type.Tiny, color = P.muted)
                    }
                    Chip(if (alt.verified) "Verified" else "Mark verified", alt.verified, { vm.toggleVerified(alt) },
                        leading = if (alt.verified) ({ androidx.compose.material3.Icon(Icons.Rounded.Verified, null, Modifier.width(14.dp), tint = P.paper) }) else null)
                    IconAction(Icons.Rounded.Close, "Remove alternative", { vm.removeAlternative(alt) }, size = 30, tint = P.blocked)
                }
            }
            Hairline(Modifier.padding(vertical = 12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TextInput(vm.altCondition, { vm.altCondition = it }, "When it's accepted", placeholder = "Accepted when a PSA birth certificate isn't available")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Select<Agency?>("Accepted by", listOf<Agency?>(null) + d.agencies, vm.altAgency, { vm.altAgency = it },
                        { it?.code ?: "Every agency" }, Modifier.width(170.dp))
                    TextInput(vm.altSource, { vm.altSource = it }, "Source link (optional)", Modifier.weight(1f), placeholder = "https://")
                }
                val options = d.all.values.filter { it.id != id && alts.none { a -> a.alternativeId == it.id } && it.id !in d.archived }.sortedBy { it.name }
                Select<Requirement?>("Add an alternative", listOf<Requirement?>(null) + options, null, { it?.let(vm::addAlternative) },
                    { it?.name ?: "Choose a requirement" }, Modifier.fillMaxWidth())
            }
        }
    }
}
