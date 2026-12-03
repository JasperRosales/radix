package com.reqtree.ui.applicant

import androidx.compose.foundation.lazy.grid.itemsIndexed
import com.reqtree.ui.core.reveal
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.reqtree.domain.model.PreparationStatus
import com.reqtree.service.FolderSummary
import com.reqtree.ui.components.AppButton
import com.reqtree.ui.components.ChoiceRow
import com.reqtree.ui.components.EmptyState
import com.reqtree.ui.components.PageHeader
import com.reqtree.ui.core.AppState
import com.reqtree.ui.core.Route
import com.reqtree.ui.core.ViewModel
import com.reqtree.ui.core.rememberViewModel

class FoldersViewModel(app: AppState) : ViewModel(app) {
    var folders by mutableStateOf<List<FolderSummary>?>(null); private set
    var filter by mutableStateOf(PreparationStatus.ACTIVE)
    fun load() { val u = app.user ?: return; launch({ app.container.preparations.folders(u) }) { folders = it } }
}

/** Every folder, current and past: the applicant's preparation history. */
@Composable
fun FoldersScreen(app: AppState) {
    val vm = rememberViewModel { FoldersViewModel(app) }
    LaunchedEffect(app.revision) { vm.load() }
    val all = vm.folders ?: return
    val shown = all.filter { it.preparation.status == vm.filter }
    LazyVerticalGrid(
        GridCells.Adaptive(360.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(40.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                PageHeader("My folders", "One folder per service you're preparing for. Finished and archived ones stay here as your history.") {
                    AppButton("Start a new folder", { app.nav.root(Route.Directory) }, icon = Icons.Rounded.Search)
                }
                ChoiceRow(PreparationStatus.entries, vm.filter, { vm.filter = it }, { s -> "${s.label} (${all.count { it.preparation.status == s }})" })
            }
        }
        if (shown.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                EmptyState(Icons.Outlined.FolderOpen, when (vm.filter) {
                    PreparationStatus.ACTIVE -> "Nothing in progress"
                    PreparationStatus.COMPLETED -> "No folders are ready yet"
                    PreparationStatus.ARCHIVED -> "No archived folders"
                }, "Folders move here on their own as you mark requirements done.")
            }
        }
        itemsIndexed(shown, key = { _, f -> f.preparation.id }) { i, f ->
            FolderCard(f, { app.nav.go(Route.Folder(f.preparation.id)) }, Modifier.animateItem().reveal(2 + i))
        }
    }
}
