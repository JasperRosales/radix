package com.radix.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.radix.domain.model.Channel
import com.radix.domain.model.Fact
import com.radix.ui.components.Chip
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.radix.domain.model.Requirement
import com.radix.ui.components.AppButton
import com.radix.ui.components.ButtonKind
import com.radix.ui.components.CategoryTag
import com.radix.ui.components.ChoiceRow
import com.radix.ui.components.Hairline
import com.radix.ui.components.IconAction
import com.radix.ui.components.Select
import com.radix.ui.components.TextInput
import com.radix.ui.theme.P
import com.radix.ui.theme.Type

@Composable
private fun RowTools(index: Int, size: Int, onMove: (Int) -> Unit, onRemove: () -> Unit) {
    Row {
        IconAction(Icons.Rounded.ArrowUpward, "Move up", { onMove(-1) }, enabled = index > 0, size = 32)
        IconAction(Icons.Rounded.ArrowDownward, "Move down", { onMove(1) }, enabled = index < size - 1, size = 32)
        IconAction(Icons.Rounded.DeleteOutline, "Remove", onRemove, size = 32, tint = P.blocked)
    }
}

@Composable
fun LinksEditor(vm: ServiceEditorViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        vm.links.forEachIndexed { i, link ->
            val r = vm.requirements[link.requirementId] ?: return@forEachIndexed
            if (i > 0) Hairline()
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(r.name, style = Type.BodyStrong, color = P.ink)
                        CategoryTag(r.category)
                    }
                    ChoiceRow(listOf(true, false), link.mandatory, { link.mandatory = it }, { if (it) "Everyone needs it" else "Only in some cases" })
                    if (!link.mandatory) {
                        TextInput(link.condition, { link.condition = it }, null, placeholder = "If you are married")
                        ConditionRuleEditor(link)
                    }
                }
                RowTools(i, vm.links.size, { vm.move(vm.links, i, it) }, { vm.links.removeAt(i) })
            }
        }
        val available = vm.requirements.values.filter { r -> vm.links.none { it.requirementId == r.id } }.sortedBy { it.name }
        if (available.isNotEmpty()) {
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.Bottom) {
                Select<Requirement?>("Add a requirement", listOf<Requirement?>(null) + available, null, { it?.let(vm::addLink) },
                    { it?.let { r -> "${r.name} (${r.category.label.lowercase()})" } ?: "Choose one to add" }, Modifier.width(460.dp))
            }
        }
    }
}

/** Which situation question decides a conditional requirement, and for which answers it applies. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConditionRuleEditor(link: ServiceEditorViewModel.LinkDraft) {
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Select<Fact?>("Decided by", listOf<Fact?>(null) + Fact.entries, link.fact, { link.fact = it; link.values = emptySet() },
            { it?.question ?: "The applicant marks it \"doesn't apply\" themselves" }, Modifier.width(420.dp))
    }
    link.fact?.let { fact ->
        Text("Applies when the answer is:", style = Type.Small, color = P.muted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            fact.options.forEach { o ->
                Chip(o.label, o.key in link.values, { link.values = if (o.key in link.values) link.values - o.key else link.values + o.key })
            }
        }
        if (link.values.isEmpty()) Text("Pick at least one answer, or the applicant will decide it themselves.", style = Type.Tiny, color = P.pending)
    }
}

@Composable
fun StepsEditor(vm: ServiceEditorViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        vm.steps.forEachIndexed { i, step ->
            if (i > 0) Hairline()
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("${i + 1}", Modifier.padding(top = 30.dp).width(20.dp), style = Type.H3, color = P.muted)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TextInput(step.title, { step.title = it }, "Step", Modifier.weight(1f))
                        Select("Where", Channel.entries, step.channel, { step.channel = it }, { it.label }, Modifier.width(220.dp))
                    }
                    TextInput(step.body, { step.body = it }, "What to do", singleLine = false, minLines = 2)
                }
                RowTools(i, vm.steps.size, { vm.move(vm.steps, i, it) }, { vm.steps.removeAt(i) })
            }
        }
        AppButton("Add a step", { vm.steps += ServiceEditorViewModel.StepDraft("", "", vm.channel) }, kind = ButtonKind.SECONDARY, icon = Icons.Rounded.Add, compact = true)
    }
}

@Composable
fun SourcesEditor(vm: ServiceEditorViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        vm.sources.forEachIndexed { i, src ->
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextInput(src.title, { src.title = it }, "Source title")
                    TextInput(src.url, { src.url = it }, null, placeholder = "https://")
                }
                IconAction(Icons.Rounded.DeleteOutline, "Remove source", { vm.sources.removeAt(i) }, tint = P.blocked)
            }
        }
        AppButton("Add a source", { vm.sources += ServiceEditorViewModel.SourceDraft(0, "", "https://") }, kind = ButtonKind.SECONDARY, icon = Icons.Rounded.Add, compact = true)
    }
}
