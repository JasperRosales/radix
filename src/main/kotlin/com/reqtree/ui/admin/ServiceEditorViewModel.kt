package com.reqtree.ui.admin

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.reqtree.data.repo.LinkRow
import com.reqtree.domain.model.Agency
import com.reqtree.domain.model.Channel
import com.reqtree.domain.model.Requirement
import com.reqtree.domain.model.Source
import com.reqtree.domain.model.Step
import com.reqtree.service.ServiceDraft
import com.reqtree.ui.core.AppState
import com.reqtree.ui.core.Route
import com.reqtree.ui.core.ViewModel

/** Editable copies of a service's parts. Nothing is saved until "Save service". */
class ServiceEditorViewModel(app: AppState, private val id: Long?) : ViewModel(app) {
    class LinkDraft(val requirementId: Long, mandatory: Boolean, condition: String, note: String) {
        var mandatory by mutableStateOf(mandatory)
        var condition by mutableStateOf(condition)
        var note by mutableStateOf(note)
    }
    class StepDraft(title: String, body: String, channel: Channel) {
        var title by mutableStateOf(title)
        var body by mutableStateOf(body)
        var channel by mutableStateOf(channel)
    }
    class SourceDraft(val id: Long, title: String, url: String) {
        var title by mutableStateOf(title)
        var url by mutableStateOf(url)
    }

    var loaded by mutableStateOf(false); private set
    var agencies by mutableStateOf<List<Agency>>(emptyList()); private set
    var requirements by mutableStateOf<Map<Long, Requirement>>(emptyMap()); private set
    var agency by mutableStateOf<Agency?>(null)
    var name by mutableStateOf("")
    var summary by mutableStateOf("")
    var description by mutableStateOf("")
    var channel by mutableStateOf(Channel.OFFICE)
    var processing by mutableStateOf("")
    var url by mutableStateOf("")
    val links = mutableStateListOf<LinkDraft>()
    val steps = mutableStateListOf<StepDraft>()
    val sources = mutableStateListOf<SourceDraft>()
    var saving by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set

    val isNew get() = id == null

    init {
        launch({
            val c = app.container
            Triple(c.catalog.agencies(), c.requirementAdmin.all(includeArchived = false), id?.let { c.catalog.detail(it) })
        }) { (a, r, d) ->
            agencies = a; requirements = r
            agency = d?.agency ?: a.firstOrNull()
            if (d != null) {
                name = d.service.name; summary = d.service.summary; description = d.service.description
                channel = d.service.channel; processing = d.service.processingInfo.orEmpty(); url = d.service.officialUrl.orEmpty()
                d.requirements.forEach { links += LinkDraft(it.requirement.id, it.mandatory, it.conditionText.orEmpty(), it.note.orEmpty()) }
                d.steps.forEach { steps += StepDraft(it.title, it.body, it.channel) }
                d.sources.forEach { sources += SourceDraft(it.id, it.title, it.url) }
            }
            loaded = true
        }
    }

    fun addLink(r: Requirement) { if (links.none { it.requirementId == r.id }) links += LinkDraft(r.id, true, "", "") }
    fun move(list: MutableList<*>, from: Int, by: Int) {
        val to = from + by
        if (to !in list.indices) return
        @Suppress("UNCHECKED_CAST") (list as MutableList<Any?>).add(to, list.removeAt(from))
    }

    fun save() {
        val admin = app.user ?: return
        val ag = agency ?: run { error = "Choose an agency."; return }
        val draft = ServiceDraft(
            id = id ?: 0, agencyId = ag.id, name = name, summary = summary, description = description, channel = channel,
            processingInfo = processing, officialUrl = url,
            links = links.mapIndexed { i, l -> LinkRow(l.requirementId, l.mandatory, l.condition.takeIf { !l.mandatory }, l.note, i) },
            steps = steps.mapIndexed { i, s -> Step(0, id ?: 0, i + 1, s.title.trim(), s.body.trim(), s.channel) },
            sources = sources.map { Source(it.id, id ?: 0, it.title.trim(), it.url.trim(), null, null, null) },
        )
        saving = true; error = null
        launch({ app.container.serviceAdmin.save(admin, draft) }, onError = { saving = false; error = it.message }) { savedId ->
            saving = false
            app.toasts.success(if (isNew) "Service added. Verify it against its sources when you can." else "Changes saved. Applicants with folders were notified.")
            app.changed()
            app.nav.replace(Route.ServiceInfo(savedId))
        }
    }
}
