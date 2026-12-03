package com.reqtree.service

import com.reqtree.data.repo.ActivityRepository
import com.reqtree.data.repo.PreparationRepository
import com.reqtree.data.repo.RequirementDraft
import com.reqtree.data.repo.RequirementRepository
import com.reqtree.data.repo.ServiceRepository
import com.reqtree.domain.engine.DirectedGraph
import com.reqtree.domain.engine.GraphAlgorithms
import com.reqtree.domain.model.Alternative
import com.reqtree.domain.model.GovService
import com.reqtree.domain.model.Permission
import com.reqtree.domain.model.Requirement
import com.reqtree.domain.model.User

/** Who is affected when a requirement changes. */
data class Impact(val dependents: List<Requirement>, val services: List<GovService>, val activeFolders: Int)

/** The state of the whole dependency graph. */
data class GraphHealth(val requirements: Int, val dependencies: Int, val alternatives: Int, val cycle: List<String>?, val unused: List<Requirement>)

/** Administrator changes to requirements, their prerequisites and their accepted alternatives. */
class RequirementAdminService(
    private val requirements: RequirementRepository,
    private val services: ServiceRepository,
    private val preparations: PreparationRepository,
    private val activity: ActivityRepository,
    private val notifications: NotificationService,
    private val clock: Clock,
) {
    fun all(includeArchived: Boolean = true): Map<Long, Requirement> = requirements.all(includeArchived)
    fun archivedIds() = requirements.archivedIds()
    fun usage() = requirements.usage()
    fun dependencies() = requirements.dependencies()
    fun alternatives() = requirements.alternatives()

    fun save(admin: User, draft: RequirementDraft): Long {
        admin.require(Permission.MANAGE_REQUIREMENTS)
        if (draft.name.isBlank()) fail("Give the requirement a name.")
        val clash = requirements.all(true).values.firstOrNull { it.name.equals(draft.name.trim(), true) && it.id != draft.id }
        if (clash != null) fail("\"${clash.name}\" already exists. Reuse it instead of adding a copy.")
        val id = requirements.save(draft)
        if (draft.id != 0L) notifyImpact(id, "The details of \"${draft.name.trim()}\" changed.")
        activity.log(admin.id, admin.username, if (draft.id == 0L) "REQUIREMENT_CREATED" else "REQUIREMENT_UPDATED", draft.name.trim(), clock.now())
        return id
    }

    fun setArchived(admin: User, id: Long, archived: Boolean) {
        admin.require(Permission.MANAGE_REQUIREMENTS)
        val r = requirements.byId(id) ?: fail("That requirement no longer exists.")
        if (archived) notifyImpact(id, "\"${r.name}\" is no longer asked for.")
        requirements.setArchived(id, archived)
        activity.log(admin.id, admin.username, if (archived) "REQUIREMENT_ARCHIVED" else "REQUIREMENT_RESTORED", r.name, clock.now())
    }

    fun graph(): DirectedGraph = DirectedGraph.of(requirements.dependencies()).also { g -> requirements.all(true).keys.forEach { g.addNode(it) } }

    /** Adds a prerequisite, refusing any that would make a loop. */
    fun addDependency(admin: User, requirementId: Long, prerequisiteId: Long, note: String?) {
        admin.require(Permission.MANAGE_REQUIREMENTS)
        val all = requirements.all(true)
        val req = all[requirementId] ?: fail("That requirement no longer exists.")
        val pre = all[prerequisiteId] ?: fail("That prerequisite no longer exists.")
        GraphAlgorithms.wouldCreateCycle(graph(), prerequisiteId, requirementId)?.let { loop ->
            fail("That would create a loop: " + loop.joinToString(" → ") { all[it]?.name ?: "#$it" } + ". Remove one of those links first.")
        }
        requirements.addDependency(requirementId, prerequisiteId, note)
        notifyImpact(requirementId, "\"${req.name}\" now needs \"${pre.name}\" first.")
        activity.log(admin.id, admin.username, "DEPENDENCY_ADDED", "${req.name} needs ${pre.name}", clock.now())
    }

    fun removeDependency(admin: User, requirementId: Long, prerequisiteId: Long) {
        admin.require(Permission.MANAGE_REQUIREMENTS)
        val all = requirements.all(true)
        requirements.removeDependency(requirementId, prerequisiteId)
        notifyImpact(requirementId, "\"${all[requirementId]?.name}\" no longer needs \"${all[prerequisiteId]?.name}\".")
        activity.log(admin.id, admin.username, "DEPENDENCY_REMOVED", "${all[requirementId]?.name} no longer needs ${all[prerequisiteId]?.name}", clock.now())
    }

    fun saveAlternative(admin: User, alt: Alternative): Long {
        admin.require(Permission.MANAGE_REQUIREMENTS)
        if (alt.requirementId == alt.alternativeId) fail("A requirement can't be its own alternative.")
        Validation.url(alt.sourceUrl)
        val dup = requirements.alternatives().firstOrNull {
            it.id != alt.id && it.requirementId == alt.requirementId && it.alternativeId == alt.alternativeId && it.agencyId == alt.agencyId
        }
        if (dup != null) fail("That alternative is already listed.")
        val all = requirements.all(true)
        val id = requirements.saveAlternative(alt)
        notifyImpact(alt.requirementId, "\"${all[alt.alternativeId]?.name}\" is now accepted in place of \"${all[alt.requirementId]?.name}\".")
        activity.log(admin.id, admin.username, "ALTERNATIVE_SAVED", "${all[alt.alternativeId]?.name} for ${all[alt.requirementId]?.name}" +
            if (alt.verified) " (verified)" else "", clock.now())
        return id
    }

    fun removeAlternative(admin: User, alt: Alternative) {
        admin.require(Permission.MANAGE_REQUIREMENTS)
        val all = requirements.all(true)
        requirements.removeAlternative(alt.id)
        notifyImpact(alt.requirementId, "\"${all[alt.alternativeId]?.name}\" is no longer accepted in place of \"${all[alt.requirementId]?.name}\".")
        activity.log(admin.id, admin.username, "ALTERNATIVE_REMOVED", "${all[alt.alternativeId]?.name} for ${all[alt.requirementId]?.name}", clock.now())
    }

    /** BFS over dependents to find every service and folder a change would reach. */
    fun impact(requirementId: Long): Impact {
        val g = graph()
        val reached = GraphAlgorithms.dependentsOf(g, requirementId) + requirementId
        val all = requirements.all(true)
        val serviceIds = services.servicesLinking(reached)
        return Impact(
            dependents = (reached - requirementId).mapNotNull { all[it] }.sortedBy { it.name },
            services = serviceIds.mapNotNull { services.byId(it) }.sortedBy { it.name },
            activeFolders = preparations.activeForServices(serviceIds).size,
        )
    }

    fun health(): GraphHealth {
        val all = requirements.all(true)
        val usage = requirements.usage()
        val deps = requirements.dependencies()
        val usedAsPrerequisite = deps.map { it.prerequisiteId }.toSet() + requirements.alternatives().map { it.alternativeId }
        return GraphHealth(
            requirements = all.size,
            dependencies = deps.size,
            alternatives = requirements.alternatives().size,
            cycle = GraphAlgorithms.findCycle(graph())?.map { all[it]?.name ?: "#$it" },
            unused = all.values.filter { (usage[it.id] ?: 0) == 0 && it.id !in usedAsPrerequisite },
        )
    }

    private fun notifyImpact(requirementId: Long, what: String) {
        val serviceIds = impact(requirementId).services.map { it.id }
        notifications.notifyServiceChanged(serviceIds, "$what Your folder has been re-checked.")
    }
}
