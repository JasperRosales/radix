package com.radix.service

import com.radix.data.repo.ActivityRepository
import com.radix.data.repo.FactRepository
import com.radix.data.repo.NotificationRepository
import com.radix.data.repo.PreparationRepository
import com.radix.domain.engine.Analysis
import com.radix.domain.engine.PlanNode
import com.radix.domain.engine.Progress
import com.radix.domain.model.Category
import com.radix.domain.model.Fact
import com.radix.domain.model.FactScope
import com.radix.domain.model.ItemState
import com.radix.domain.model.NotificationKind
import com.radix.domain.model.Permission
import com.radix.domain.model.Preparation
import com.radix.domain.model.PreparationStatus
import com.radix.domain.model.ProgressEvent
import com.radix.domain.model.Requirement
import com.radix.domain.model.ServiceDetail
import com.radix.domain.model.User

/** A folder as listed on the dashboard. */
data class FolderSummary(
    val preparation: Preparation,
    val detail: ServiceDetail,
    val analysis: Analysis,
) {
    val progress: Progress get() = analysis.progress
    val nextUp: List<PlanNode> get() = analysis.nextUp
    val blocked: List<PlanNode> get() = analysis.blocked

    /** Requirements in this folder that are waiting on [requirementId]. */
    fun unlockedBy(requirementId: Long): List<PlanNode> = analysis.nodes.values.filter { requirementId in it.missing }
}

/** A folder opened in full. */
data class FolderView(
    val preparation: Preparation,
    val detail: ServiceDetail,
    val analysis: Analysis,
    val states: Map<Long, ItemState>,
    val events: List<ProgressEvent>,
    /** The applicant's answers that apply to this folder (profile answers plus this folder's own). */
    val facts: Map<Fact, String> = emptyMap(),
    /** Other folders that picked up the last change because they need the same document. */
    val alsoUpdated: List<String> = emptyList(),
)

/** Applicants' saved preparations ("folders") and their progress. */
class PreparationService(
    private val preparations: PreparationRepository,
    private val notifications: NotificationRepository,
    private val facts: FactRepository,
    private val activity: ActivityRepository,
    private val catalog: CatalogService,
    private val clock: Clock,
) {
    /**
     * Opens a folder for the service, reusing the one already in progress. A new folder starts with what
     * the applicant already said about shared documents in their other folders.
     */
    fun start(user: User, serviceId: Long): Long {
        user.require(Permission.TRACK_PROGRESS)
        val detail = catalog.detail(serviceId) ?: fail("That service is no longer in the directory.")
        if (detail.service.archived) fail("This service was archived and can't be started.")
        preparations.forUser(user.id).firstOrNull { it.serviceId == serviceId && it.status != PreparationStatus.ARCHIVED }?.let { return it.id }
        val id = preparations.create(user.id, serviceId, clock.now())
        val known = knownDocuments(user)
        val closure = catalog.analyze(detail).nodes
        var reused = 0
        closure.values.forEach { node ->
            val (state, from) = known[node.id] ?: return@forEach
            if (state in node.allowedStates && preparations.setState(id, node.id, state, clock.now(), "From your $from folder")) reused++
        }
        refreshStatus(user, id)
        activity.log(user.id, user.username, "FOLDER_STARTED", detail.service.name + if (reused > 0) " ($reused reused from other folders)" else "", clock.now())
        return id
    }

    fun folders(user: User): List<FolderSummary> {
        val profile = facts.profile(user.id)
        return preparations.forUser(user.id).mapNotNull { p ->
            val detail = catalog.detail(p.serviceId) ?: return@mapNotNull null
            FolderSummary(p, detail, catalog.analyze(detail, preparations.states(p.id), profile + facts.folder(p.id)))
        }
    }

    fun open(user: User, id: Long): FolderView {
        val p = owned(user, id)
        val detail = catalog.detail(p.serviceId) ?: fail("That service is no longer in the directory.")
        val states = preparations.states(id)
        val situation = facts.profile(user.id) + facts.folder(id)
        return FolderView(p, detail, catalog.analyze(detail, states, situation), states, preparations.events(id), situation)
    }

    /**
     * Records an answer, re-runs the analysis and updates the folder's status to match. A document belongs
     * to the person, not the folder, so the same answer is copied to every other open folder that needs
     * that document (forms, qualifications and "doesn't apply" stay per folder).
     */
    fun setState(user: User, id: Long, requirementId: Long, state: ItemState): FolderView {
        val before = open(user, id)
        val node = before.analysis.node(requirementId) ?: fail("That requirement isn't part of this service.")
        if (state !in node.allowedStates) fail("\"${state.label}\" isn't an option for ${node.requirement.name}.")
        if (before.preparation.status == PreparationStatus.ARCHIVED) fail("Reopen this folder before changing it.")
        preparations.setState(id, requirementId, state, clock.now())
        refreshStatus(user, id)
        val updated = if (sharedAcrossFolders(node.requirement, state)) syncOtherFolders(user, id, before.detail.service.name, requirementId, state) else emptyList()
        return open(user, id).copy(alsoUpdated = updated)
    }

    /** Saves an answer about the applicant's situation and re-checks the folders it affects. */
    fun setFact(user: User, id: Long?, fact: Fact, value: String?) {
        user.require(Permission.TRACK_PROGRESS)
        if (value != null && fact.options.none { it.key == value }) fail("That isn't one of the answers for \"${fact.question}\".")
        when (fact.scope) {
            FactScope.PROFILE -> facts.setProfile(user.id, fact, value, clock.now())
            FactScope.FOLDER -> facts.setFolder(owned(user, id ?: fail("Answer this inside a folder.")).id, fact, value, clock.now())
        }
        val affected = if (fact.scope == FactScope.PROFILE) preparations.forUser(user.id).map { it.id } else listOf(id!!)
        affected.forEach { refreshStatus(user, it) }
        // The log names the question, never the answer: administrators read this log.
        activity.log(user.id, user.username, "SITUATION_ANSWERED", "Situation question answered: ${fact.subject}", clock.now())
    }

    fun profileFacts(user: User): Map<Fact, String> = facts.profile(user.id)

    fun setNote(user: User, id: Long, note: String?) {
        owned(user, id)
        preparations.setNote(id, note?.take(2000), clock.now())
    }

    fun archive(user: User, id: Long) {
        val p = owned(user, id)
        preparations.setStatus(id, PreparationStatus.ARCHIVED, clock.now())
        activity.log(user.id, user.username, "FOLDER_ARCHIVED", "Folder #${p.id}", clock.now())
    }

    fun reopen(user: User, id: Long) {
        owned(user, id)
        val view = open(user, id)
        preparations.setStatus(id, if (view.analysis.progress.isReady) PreparationStatus.COMPLETED else PreparationStatus.ACTIVE, clock.now())
    }

    fun delete(user: User, id: Long) {
        val p = owned(user, id)
        preparations.delete(id)
        activity.log(user.id, user.username, "FOLDER_DELETED", "Folder #${p.id}", clock.now())
    }

    /** A document is the person's, whichever folder they tick it in; forms and qualifications are per application. */
    private fun sharedAcrossFolders(r: Requirement, state: ItemState) =
        (r.category == Category.PRIMARY || r.category == Category.SUPPORTING) && state != ItemState.NOT_APPLICABLE

    /** The latest answer the user gave for each shared requirement, and the folder (service) it came from. */
    private fun knownDocuments(user: User): Map<Long, Pair<ItemState, String>> {
        val names = preparations.forUser(user.id).associate { it.id to (catalog.service(it.serviceId)?.name ?: "other") }
        val reqs = catalog.requirements()
        return preparations.userEntries(user.id)
            .filter { e -> reqs[e.requirementId]?.let { sharedAcrossFolders(it, e.state) } == true && e.state != ItemState.PENDING }
            .associate { it.requirementId to (it.state to names[it.preparationId].orEmpty()) }
    }

    private fun syncOtherFolders(user: User, fromId: Long, fromName: String, requirementId: Long, state: ItemState): List<String> =
        preparations.forUser(user.id).filter { it.id != fromId && it.status != PreparationStatus.ARCHIVED }.mapNotNull { p ->
            val view = open(user, p.id)
            val node = view.analysis.node(requirementId) ?: return@mapNotNull null
            if (state !in node.allowedStates || view.states[requirementId] == state) return@mapNotNull null
            if (!preparations.setState(p.id, requirementId, state, clock.now(), "From your $fromName folder")) return@mapNotNull null
            refreshStatus(user, p.id)
            view.detail.service.name
        }

    /** Moves a folder between "in progress" and "ready to apply" to match its analysis. */
    private fun refreshStatus(user: User, id: Long) {
        val view = open(user, id)
        val ready = view.analysis.progress.isReady
        when {
            ready && view.preparation.status == PreparationStatus.ACTIVE -> {
                preparations.setStatus(id, PreparationStatus.COMPLETED, clock.now())
                notifications.add(
                    user.id, NotificationKind.REMINDER, "Ready to apply: ${view.detail.service.name}",
                    "Everything on your list is prepared. Check the process guide before you go.", id, view.detail.service.id, clock.now(),
                )
                activity.log(user.id, user.username, "FOLDER_READY", view.detail.service.name, clock.now())
            }
            !ready && view.preparation.status == PreparationStatus.COMPLETED -> preparations.setStatus(id, PreparationStatus.ACTIVE, clock.now())
        }
    }

    private fun owned(user: User, id: Long): Preparation {
        user.require(Permission.TRACK_PROGRESS)
        val p = preparations.byId(id) ?: fail("That folder no longer exists.")
        if (p.userId != user.id) fail("That folder belongs to another account.")
        return p
    }
}
