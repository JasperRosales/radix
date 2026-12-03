package com.radix.ui.admin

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
import androidx.compose.material.icons.automirrored.outlined.ManageSearch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.radix.domain.model.ActivityEntry
import com.radix.domain.model.LogIntegrity
import com.radix.ui.tree.Callout
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.VerifiedUser
import com.radix.ui.components.Avatar
import com.radix.ui.components.EmptyState
import com.radix.ui.components.Hairline
import com.radix.ui.components.PageHeader
import com.radix.ui.components.Panel
import com.radix.ui.components.Select
import com.radix.ui.components.TextInput
import com.radix.ui.core.AppState
import com.radix.ui.core.Format
import com.radix.ui.core.ViewModel
import com.radix.ui.core.rememberViewModel
import com.radix.ui.theme.P
import com.radix.ui.theme.Type

class ActivityViewModel(app: AppState) : ViewModel(app) {
    var entries by mutableStateOf<List<ActivityEntry>?>(null); private set
    var actions by mutableStateOf<List<String>>(emptyList()); private set
    var action by mutableStateOf<String?>(null)
    var query by mutableStateOf("")
    var integrity by mutableStateOf<LogIntegrity?>(null); private set

    fun load() = launch({ Triple(app.container.activity.actions(), app.container.activity.recent(500, action, query), app.container.activity.verify()) }) {
        (a, e, i) -> actions = a; entries = e; integrity = i
    }
}

/** Who did what, newest first: sign-ins, edits, verifications and progress updates. */
@Composable
fun ActivityScreen(app: AppState) {
    val vm = rememberViewModel { ActivityViewModel(app) }
    LaunchedEffect(app.revision, vm.action, vm.query) { vm.load() }
    val entries = vm.entries ?: return
    Column(Modifier.fillMaxSize().padding(40.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        PageHeader("Activity log", "Every sign-in, change and verification, newest first. Kept for accountability; nothing here can be edited.")
        vm.integrity?.let { i ->
            if (i.intact) Callout(Icons.Rounded.VerifiedUser, P.done, P.doneWash,
                "Hash chain intact: all ${Format.plural(i.entries, "entry")} still match. Each entry's SHA-256 hash covers the one before it, " +
                    "so editing or deleting an old entry outside Radix would break every hash after it. Latest: #${i.headId} ${i.head?.take(12)}.")
            else Callout(Icons.Rounded.GppBad, P.blocked, P.blockedWash,
                "The hash chain is broken at entry #${i.firstBrokenId}: entries from there on were changed or removed outside Radix.")
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextInput(vm.query, { vm.query = it }, null, Modifier.width(320.dp), placeholder = "Search details or usernames", leading = Icons.Rounded.Search)
            Select<String?>(null, listOf<String?>(null) + vm.actions, vm.action, { vm.action = it }, { it?.let(::actionLabel) ?: "Every kind of action" }, Modifier.width(260.dp))
            Text("Showing ${Format.plural(entries.size, "entry")}", style = Type.Small, color = P.muted, modifier = Modifier.padding(bottom = 12.dp))
        }
        Panel(Modifier.fillMaxWidth().weight(1f), padding = PaddingValues(8.dp)) {
            if (entries.isEmpty()) EmptyState(Icons.AutoMirrored.Outlined.ManageSearch, "No matching activity", "Try a different search or action.")
            LazyColumn {
                items(entries, key = { it.id }) { e ->
                    Row(Modifier.animateItem().fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Avatar((e.username ?: "?").take(2).uppercase(), 32, bg = P.tint, fg = P.muted)
                        Column(Modifier.width(220.dp)) {
                            Text(actionLabel(e.action), style = Type.SmallStrong, color = P.ink)
                            Text(e.username?.let { "@$it" } ?: "System", style = Type.Tiny, color = P.muted)
                        }
                        Text(e.details, Modifier.weight(1f), style = Type.Small, color = P.ink, maxLines = 2)
                        Column(horizontalAlignment = Alignment.End) {
                            Text(Format.dateTime(e.at), style = Type.Tiny, color = P.muted)
                            Text("#${e.id} ${e.hash?.take(8) ?: ""}", style = Type.Tiny, color = P.faint)
                        }
                    }
                    Hairline(Modifier.padding(horizontal = 14.dp))
                }
            }
        }
    }
}
