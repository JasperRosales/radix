package com.radix.ui.applicant

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.radix.domain.model.Fact
import com.radix.domain.model.GovService
import com.radix.domain.model.ItemState
import com.radix.domain.model.PreparationStatus
import com.radix.service.FolderView
import com.radix.ui.core.AppState
import com.radix.ui.core.Route
import com.radix.ui.core.ViewModel

class FolderViewModel(app: AppState, private val id: Long) : ViewModel(app) {
    var view by mutableStateOf<FolderView?>(null); private set
    var producers by mutableStateOf<Map<Long, GovService>>(emptyMap()); private set
    var selected by mutableStateOf<Long?>(null)
    var exporting by mutableStateOf(false); private set
    /** Set when the folder just became ready, to play the stamp. */
    var celebrate by mutableStateOf(false)
    var confirmDelete by mutableStateOf(false)
    var editingNote by mutableStateOf(false)
    var note by mutableStateOf("")

    init { load() }

    fun load() {
        val user = app.user ?: return
        launch({ app.container.preparations.open(user, id) to app.container.catalog.producers() }) { (v, p) ->
            view = v; producers = p; note = v.preparation.note.orEmpty()
        }
    }

    fun setState(requirementId: Long, state: ItemState) {
        val user = app.user ?: return
        val wasReady = view?.preparation?.status == PreparationStatus.COMPLETED
        launch({ app.container.preparations.setState(user, id, requirementId, state) }) { v ->
            view = v
            if (!wasReady && v.preparation.status == PreparationStatus.COMPLETED) celebrate = true
            if (v.alsoUpdated.isNotEmpty()) app.toasts.show("Also updated in your ${v.alsoUpdated.joinToString(" and ")} folder${if (v.alsoUpdated.size > 1) "s" else ""}.")
            app.changed()
        }
    }

    /** Saves an answer about the applicant's situation; conditional requirements follow it. */
    fun setFact(fact: Fact, value: String?) {
        val user = app.user ?: return
        launch({ app.container.preparations.setFact(user, id, fact, value) }) { app.changed(); load() }
    }

    fun exportPdf() {
        val user = app.user ?: return
        exporting = true
        launch({ app.container.reports.folderReport(user, id) }, onError = { exporting = false; app.toasts.error(it.message ?: "Couldn't save the PDF.") }) { file ->
            exporting = false
            app.toasts.success("Saved ${file.name}", file)
        }
    }

    fun archive() {
        val user = app.user ?: return
        launch({ app.container.preparations.archive(user, id) }) { app.toasts.show("Folder archived. Find it under My folders."); app.changed(); load() }
    }

    fun reopen() {
        val user = app.user ?: return
        launch({ app.container.preparations.reopen(user, id) }) { app.changed(); load() }
    }

    fun delete() {
        val user = app.user ?: return
        launch({ app.container.preparations.delete(user, id) }) { app.toasts.show("Folder deleted."); app.changed(); app.nav.root(Route.Folders) }
    }

    fun saveNote() {
        val user = app.user ?: return
        launch({ app.container.preparations.setNote(user, id, note) }) { editingNote = false; load() }
    }
}
