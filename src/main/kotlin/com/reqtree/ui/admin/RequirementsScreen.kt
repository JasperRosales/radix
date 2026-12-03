package com.reqtree.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import com.reqtree.domain.model.Category
import com.reqtree.ui.components.AppButton
import com.reqtree.ui.components.CategoryTag
import com.reqtree.ui.components.Chip
import com.reqtree.ui.components.EmptyState
import com.reqtree.ui.components.HoverRow
import com.reqtree.ui.components.PageHeader
import com.reqtree.ui.components.Panel
import com.reqtree.ui.components.TextInput
import com.reqtree.ui.core.AppState
import com.reqtree.ui.core.Format
import com.reqtree.ui.core.rememberViewModel
import com.reqtree.ui.theme.P
import com.reqtree.ui.theme.Type
import com.reqtree.ui.tree.Callout

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RequirementsScreen(app: AppState, focus: Long?) {
    val vm = rememberViewModel(focus) { RequirementsViewModel(app, focus) }
    LaunchedEffect(app.revision) { vm.load() }
    val d = vm.data ?: return
    Column(Modifier.fillMaxSize().padding(40.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        PageHeader("Requirements", "One shared record per document, form or qualification. Prerequisites and alternatives set here apply to every service.") {
            AppButton("Add requirement", vm::startNew, icon = Icons.Rounded.Add)
        }
        val h = d.health
        if (h.cycle != null) {
            Callout(Icons.Rounded.WarningAmber, P.blocked, P.blockedWash, "Loop found: ${h.cycle.joinToString(" → ")}. Remove one of these links so applicants get a valid order.")
        } else {
            Callout(Icons.Rounded.CheckCircle, P.done, P.doneWash,
                "No loops. ${Format.plural(h.requirements, "requirement")}, ${Format.plural(h.dependencies, "prerequisite link")}, " +
                    "${Format.plural(h.alternatives, "accepted alternative")}" + if (h.unused.isNotEmpty()) ", ${h.unused.size} not used by any service." else ".")
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(Modifier.width(380.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TextInput(vm.query, { vm.query = it }, null, placeholder = "Search requirements", leading = Icons.Rounded.Search)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip("All", vm.category == null, { vm.category = null })
                    Category.entries.forEach { c -> Chip(c.plural, vm.category == c, { vm.category = if (vm.category == c) null else c }) }
                }
                Panel(Modifier.fillMaxWidth().weight(1f), padding = PaddingValues(6.dp)) {
                    LazyColumn {
                        items(vm.filtered(), key = { it.id }) { r ->
                            val archived = r.id in d.archived
                            HoverRow({ vm.select(r.id) }, Modifier.animateItem().alpha(if (archived) 0.5f else 1f), selected = vm.selected == r.id,
                                padding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(r.name, style = Type.SmallStrong, color = P.ink, maxLines = 2)
                                    val usage = d.usage[r.id] ?: 0
                                    val pre = d.deps.count { it.requirementId == r.id }
                                    val use = when {
                                        usage > 0 -> "Used by ${Format.plural(usage, "service")}"
                                        d.alts.any { it.alternativeId == r.id } -> "Accepted as an alternative"
                                        else -> "Not used by any service"
                                    }
                                    Text(
                                        (if (archived) "Archived · " else "") + use + if (pre > 0) " · needs ${Format.plural(pre, "other")}" else "",
                                        style = Type.Tiny, color = P.muted,
                                    )
                                }
                                CategoryTag(r.category)
                            }
                        }
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxHeight()) {
                if (vm.selected == null && !vm.creating) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        EmptyState(Icons.Outlined.AccountTree, "Pick a requirement", "See which services ask for it, set what it needs first, and list what's accepted instead.")
                    }
                } else {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        RequirementEditor(vm, d)
                        if (!vm.creating) RequirementLinks(vm, d)
                    }
                }
            }
        }
    }
}
