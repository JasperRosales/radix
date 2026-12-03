package com.reqtree.ui.admin

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.reqtree.data.repo.RequirementDraft
import com.reqtree.domain.model.Agency
import com.reqtree.domain.model.Alternative
import com.reqtree.domain.model.Category
import com.reqtree.domain.model.Dependency
import com.reqtree.domain.model.GovService
import com.reqtree.domain.model.Requirement
import com.reqtree.service.GraphHealth
import com.reqtree.service.Impact
import com.reqtree.ui.core.AppState
import com.reqtree.ui.core.ViewModel

class RequirementsViewModel(app: AppState, focus: Long?) : ViewModel(app) {
    data class Data(
        val all: Map<Long, Requirement>, val archived: Set<Long>, val usage: Map<Long, Int>,
        val deps: List<Dependency>, val alts: List<Alternative>, val agencies: List<Agency>,
        val services: List<GovService>, val health: GraphHealth,
    )

    var data by mutableStateOf<Data?>(null); private set
    var selected by mutableStateOf(focus); private set
    var impact by mutableStateOf<Impact?>(null); private set
    var query by mutableStateOf("")
    var category by mutableStateOf<Category?>(null)
    var problem by mutableStateOf<String?>(null)

    // The editor's fields
    var name by mutableStateOf("")
    var description by mutableStateOf("")
    var cat by mutableStateOf(Category.PRIMARY)
    var issuer by mutableStateOf("")
    var howToGet by mutableStateOf("")
    var validity by mutableStateOf("")
    var producedBy by mutableStateOf<GovService?>(null)
    var creating by mutableStateOf(false)

    // New alternative form
    var altCondition by mutableStateOf("")
    var altAgency by mutableStateOf<Agency?>(null)
    var altSource by mutableStateOf("")

    private val admin get() = app.user!!
    private val svc get() = app.container.requirementAdmin

    init { load() }

    fun load() = launch({
        val c = app.container
        Data(svc.all(true), svc.archivedIds(), svc.usage(), svc.dependencies(), svc.alternatives(), c.catalog.agencies(),
            c.catalog.directory(includeArchived = true).map { it.service }, svc.health())
    }) { d -> data = d; selected?.let { if (!creating) fill(it) } }

    fun select(id: Long) { creating = false; problem = null; selected = id; fill(id) }

    private fun fill(id: Long) {
        val d = data ?: return
        val r = d.all[id] ?: return
        name = r.name; description = r.description; cat = r.category; issuer = r.issuer.orEmpty()
        howToGet = r.howToGet.orEmpty(); validity = r.validityNote.orEmpty()
        producedBy = d.services.firstOrNull { it.id == r.sourceServiceId }
        launch({ svc.impact(id) }) { impact = it }
    }

    fun startNew() {
        creating = true; selected = null; impact = null; problem = null
        name = ""; description = ""; cat = Category.PRIMARY; issuer = ""; howToGet = ""; validity = ""; producedBy = null
    }

    fun save() {
        val draft = RequirementDraft(selected ?: 0, name, description, cat, issuer, howToGet, validity, producedBy?.id)
        launch({ svc.save(admin, draft) }, onError = { problem = it.message }) { id ->
            app.toasts.success(if (creating) "Requirement added." else "Requirement saved.")
            creating = false; selected = id; problem = null; app.changed(); load()
        }
    }

    fun setArchived(archived: Boolean) {
        val id = selected ?: return
        launch({ svc.setArchived(admin, id, archived) }) { app.toasts.success(if (archived) "Archived." else "Restored."); app.changed(); load() }
    }

    fun addPrerequisite(prerequisite: Requirement) {
        val id = selected ?: return
        launch({ svc.addDependency(admin, id, prerequisite.id, null) }, onError = { problem = it.message }) {
            problem = null; app.toasts.success("${prerequisite.name} is now needed first."); app.changed(); load()
        }
    }

    fun removePrerequisite(prerequisiteId: Long) {
        val id = selected ?: return
        launch({ svc.removeDependency(admin, id, prerequisiteId) }) { app.changed(); load() }
    }

    fun addAlternative(alt: Requirement) {
        val id = selected ?: return
        val draft = Alternative(0, id, alt.id, altCondition, altSource, false, altAgency?.id)
        launch({ svc.saveAlternative(admin, draft) }, onError = { problem = it.message }) {
            problem = null; altCondition = ""; altSource = ""; altAgency = null
            app.toasts.success("${alt.name} added as an accepted alternative."); app.changed(); load()
        }
    }

    fun toggleVerified(alt: Alternative) = launch({ svc.saveAlternative(admin, alt.copy(verified = !alt.verified)) }) { app.changed(); load() }

    fun removeAlternative(alt: Alternative) = launch({ svc.removeAlternative(admin, alt) }) { app.changed(); load() }

    fun filtered(): List<Requirement> = data?.all?.values.orEmpty().filter {
        (category == null || it.category == category) && (query.isBlank() || it.name.contains(query, true))
    }.sortedBy { it.name.lowercase() }
}
