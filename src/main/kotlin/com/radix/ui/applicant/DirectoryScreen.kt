package com.radix.ui.applicant

import androidx.compose.material.icons.rounded.Info
import com.radix.service.Coverage
import com.radix.ui.tree.Callout

import androidx.compose.foundation.lazy.grid.itemsIndexed
import com.radix.ui.components.ValidityTag
import com.radix.ui.core.hoverLift
import com.radix.ui.core.reveal
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.radix.domain.model.Agency
import com.radix.domain.model.ServiceSummary
import com.radix.ui.components.AgencySeal
import com.radix.ui.components.Chip
import com.radix.ui.components.EmptyState
import com.radix.ui.components.HoverRow
import com.radix.ui.components.PageHeader
import com.radix.ui.components.Panel
import com.radix.ui.components.TextInput
import com.radix.ui.components.ValidityStamp
import com.radix.ui.core.AppState
import com.radix.ui.core.Format
import com.radix.ui.core.Route
import com.radix.ui.core.ViewModel
import com.radix.ui.core.rememberViewModel
import com.radix.ui.theme.P
import com.radix.ui.theme.Type

class DirectoryViewModel(app: AppState) : ViewModel(app) {
    var all by mutableStateOf<List<ServiceSummary>>(emptyList())
        private set
    var agencies by mutableStateOf<List<Agency>>(emptyList())
        private set
    var query by mutableStateOf("")
        private set
    var agency by mutableStateOf<Agency?>(null)
        private set
    var shown by mutableStateOf<List<ServiceSummary>?>(null)
        private set
    var coverage by mutableStateOf<Coverage?>(null)
        private set

    fun load() = launch({ Triple(app.container.catalog.directory(), app.container.catalog.agencies(), app.container.catalog.coverage()) }) { (d, a, c) ->
        all = d; agencies = a; coverage = c; filter()
    }

    fun search(q: String) { query = q; filter() }
    fun pick(a: Agency?) { agency = a; filter() }

    private fun filter() {
        val q = query; val a = agency?.id; val list = all
        launch({ app.container.catalog.search(q, a, list) }) { shown = it }
    }
}

@Composable
fun DirectoryScreen(app: AppState) {
    val vm = rememberViewModel { DirectoryViewModel(app) }
    LaunchedEffect(app.revision) { vm.load() }
    val shown = vm.shown ?: return
    val now = System.currentTimeMillis()
    LazyVerticalGrid(
        GridCells.Adaptive(400.dp),
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(40.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                PageHeader("Services", "${Format.plural(vm.all.size, "service")} from ${Format.plural(vm.agencies.size, "agency", "agencies")}. Search by service or by a document you have.")
                vm.coverage?.let { c ->
                    Callout(Icons.Rounded.Info, P.guilloche, P.swapWash,
                        "Radix covers ${Format.plural(c.services, "selected service")} from the ${c.agencyCodes}. It isn't a complete list of " +
                            "Philippine government services: if yours isn't here, check the agency's official website.")
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    TextInput(vm.query, vm::search, null, Modifier.width(380.dp), placeholder = "Try \"birth certificate\" or \"NBI\"", leading = Icons.Rounded.Search)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip("All agencies", vm.agency == null, { vm.pick(null) })
                        vm.agencies.forEach { a -> Chip(a.code, vm.agency == a, { vm.pick(if (vm.agency == a) null else a) }) }
                    }
                }
            }
        }
        if (shown.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    EmptyState(Icons.Outlined.SearchOff, "No services match", "Try a shorter word, or clear the agency filter.")
                }
            }
        }
        itemsIndexed(shown, key = { _, s -> s.service.id }) { i, s ->
            Panel(Modifier.animateItem().reveal(2 + i).hoverLift(), padding = PaddingValues(6.dp)) {
                HoverRow({ app.nav.go(Route.ServiceInfo(s.service.id)) }, padding = PaddingValues(14.dp)) {
                    AgencySeal(s.agency, 48)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(s.service.name, style = Type.Title, color = P.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(s.service.summary, style = Type.Small, color = P.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("${Format.plural(s.requirementCount, "requirement")} · ${s.service.channel.label} · ${s.agency.name}",
                            style = Type.Tiny, color = P.faint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    ValidityTag(s.service.effectiveValidity(now), Modifier.padding(end = 4.dp))
                }
            }
        }
    }
}
