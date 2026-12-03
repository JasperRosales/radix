package com.reqtree.service

import com.reqtree.data.repo.ActivityRepository
import com.reqtree.data.repo.NotificationRepository
import com.reqtree.data.repo.PreparationRepository
import com.reqtree.domain.engine.Analysis
import com.reqtree.domain.engine.PlanNode
import com.reqtree.domain.engine.Progress
import com.reqtree.domain.model.ItemState
import com.reqtree.domain.model.NotificationKind
import com.reqtree.domain.model.Permission
import com.reqtree.domain.model.Preparation
import com.reqtree.domain.model.PreparationStatus
import com.reqtree.domain.model.ProgressEvent
import com.reqtree.domain.model.ServiceDetail
import com.reqtree.domain.model.User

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
)

/** Applicants' saved preparations ("folders") and their progress. */
class PreparationService(
    private val preparations: PreparationRepository,
    private val notifications: NotificationRepository,
    private val activity: ActivityRepository,
    private val catalog: CatalogService,
    private val clock: Clock,
) {
    /** Opens a folder for the service, reusing the one already in progress. */
    fun start(user: User, serviceId: Long): Long {
        user.require(Permission.TRACK_PROGRESS)
        val detail = catalog.detail(serviceId) ?: fail("That service is no longer in the directory.")
        if (detail.service.archived) fail("This service was archived and can't be started.")
        preparations.forUser(user.id).firstOrNull { it.serviceId == serviceId && it.status != PreparationStatus.ARCHIVED }?.let { return it.id }
        val id = preparations.create(user.id, serviceId, clock.now())
        activity.log(user.id, user.username, "FOLDER_STARTED", detail.service.name, clock.now())
        return id
    }

    fun folders(user: User): List<FolderSummary> = preparations.forUser(user.id).mapNotNull { p ->
        val detail = catalog.detail(p.serviceId) ?: return@mapNotNull null
        FolderSummary(p, detail, catalog.analyze(detail, preparations.states(p.id)))
    }

    fun open(user: User, id: Long): FolderView {
        val p = owned(user, id)
        val detail = catalog.detail(p.serviceId) ?: fail("That service is no longer in the directory.")
        val states = preparations.states(id)
        return FolderView(p, detail, catalog.analyze(detail, states), states, preparations.events(id))
    }

    /** Records an answer, re-runs the analysis and updates the folder's status to match. */
    fun setState(user: User, id: Long, requirementId: Long, state: ItemState): FolderView {
        val before = open(user, id)
        val node = before.analysis.node(requirementId) ?: fail("That requirement isn't part of this service.")
        if (state !in node.allowedStates) fail("\"${state.label}\" isn't an option for ${node.requirement.name}.")
        if (before.preparation.status == PreparationStatus.ARCHIVED) fail("Reopen this folder before changing it.")
        preparations.setState(id, requirementId, state, clock.now())
        val after = open(user, id)
        val ready = after.analysis.progress.isReady
        when {
            ready && after.preparation.status == PreparationStatus.ACTIVE -> {
                preparations.setStatus(id, PreparationStatus.COMPLETED, clock.now())
                notifications.add(
                    user.id, NotificationKind.REMINDER, "Ready to apply: ${after.detail.service.name}",
                    "Everything on your list is prepared. Check the process guide before you go.", id, after.detail.service.id, clock.now(),
                )
                activity.log(user.id, user.username, "FOLDER_READY", after.detail.service.name, clock.now())
            }
            !ready && after.preparation.status == PreparationStatus.COMPLETED ->
                preparations.setStatus(id, PreparationStatus.ACTIVE, clock.now())
        }
        return open(user, id)
    }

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

    private fun owned(user: User, id: Long): Preparation {
        user.require(Permission.TRACK_PROGRESS)
        val p = preparations.byId(id) ?: fail("That folder no longer exists.")
        if (p.userId != user.id) fail("That folder belongs to another account.")
        return p
    }
}
