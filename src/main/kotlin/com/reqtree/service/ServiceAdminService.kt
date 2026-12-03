package com.reqtree.service

import com.reqtree.data.repo.ActivityRepository
import com.reqtree.data.repo.LinkRow
import com.reqtree.data.repo.ServiceRepository
import com.reqtree.domain.model.Channel
import com.reqtree.domain.model.GovService
import com.reqtree.domain.model.Permission
import com.reqtree.domain.model.Source
import com.reqtree.domain.model.Step
import com.reqtree.domain.model.User
import com.reqtree.domain.model.Validity

/** Everything the service editor saves in one go. */
data class ServiceDraft(
    val id: Long = 0,
    val agencyId: Long,
    val name: String,
    val summary: String,
    val description: String,
    val channel: Channel,
    val processingInfo: String?,
    val officialUrl: String?,
    val links: List<LinkRow>,
    val steps: List<Step>,
    val sources: List<Source>,
)

/** Administrator changes to services, their procedures and their official sources. */
class ServiceAdminService(
    private val services: ServiceRepository,
    private val activity: ActivityRepository,
    private val notifications: NotificationService,
    private val clock: Clock,
) {
    fun save(admin: User, draft: ServiceDraft): Long {
        admin.require(Permission.MANAGE_SERVICES)
        if (draft.name.isBlank()) fail("Give the service a name.")
        if (draft.summary.isBlank()) fail("Write a one-line summary so applicants know what this is.")
        if (draft.links.isEmpty()) fail("Add at least one requirement.")
        if (draft.links.map { it.requirementId }.toSet().size != draft.links.size) fail("A requirement is listed twice.")
        draft.links.filter { !it.mandatory && it.condition.isNullOrBlank() }.firstOrNull()?.let {
            fail("Conditional requirements need a condition, like \"If you are married\".")
        }
        draft.steps.forEach { if (it.title.isBlank()) fail("Every step needs a title.") }
        draft.sources.forEach { if (it.title.isBlank()) fail("Every source needs a title."); Validation.url(it.url) ?: fail("Every source needs a link.") }
        val url = Validation.url(draft.officialUrl)
        val existing = if (draft.id != 0L) services.byId(draft.id) ?: fail("That service no longer exists.") else null
        val now = clock.now()
        val service = GovService(
            draft.id, draft.agencyId, draft.name.trim(), draft.summary.trim(), draft.description.trim(), draft.channel,
            draft.processingInfo?.trim()?.ifBlank { null }, url, existing?.validity ?: Validity.UNVERIFIED,
            existing?.lastVerifiedAt, existing?.archived ?: false, now,
        )
        val id = services.save(service, now)
        services.replaceLinks(id, draft.links)
        services.replaceSteps(id, draft.steps.map { it.copy(serviceId = id) })
        services.replaceSources(id, draft.sources.map { it.copy(serviceId = id) })
        if (existing != null) {
            // Edited information needs a fresh check against the official source.
            if (existing.validity == Validity.VERIFIED) services.setValidity(id, Validity.NEEDS_REVIEW, null, now)
            notifications.notifyServiceChanged(listOf(id), "An administrator changed the requirements or steps. Your folder has been re-checked.")
        }
        activity.log(admin.id, admin.username, if (existing == null) "SERVICE_CREATED" else "SERVICE_UPDATED", service.name, now)
        return id
    }

    fun setArchived(admin: User, id: Long, archived: Boolean) {
        admin.require(Permission.MANAGE_SERVICES)
        val s = services.byId(id) ?: fail("That service no longer exists.")
        services.setArchived(id, archived, clock.now())
        if (archived) notifications.notifyServiceChanged(listOf(id), "This service was archived. Your folder stays available as a record.")
        activity.log(admin.id, admin.username, if (archived) "SERVICE_ARCHIVED" else "SERVICE_RESTORED", s.name, clock.now())
    }

    /** Records that an administrator checked the service against its official sources today. */
    fun verify(admin: User, id: Long, note: String?) {
        admin.require(Permission.VERIFY_SOURCES)
        val s = services.byId(id) ?: fail("That service no longer exists.")
        if (services.sources(id).isEmpty()) fail("Add at least one official source before verifying.")
        val now = clock.now()
        services.setValidity(id, Validity.VERIFIED, now, now)
        services.verifySources(id, admin.id, note, now)
        activity.log(admin.id, admin.username, "SERVICE_VERIFIED", s.name + (note?.takeIf { it.isNotBlank() }?.let { ": $it" } ?: ""), now)
    }

    fun markOutdated(admin: User, id: Long, note: String?) {
        admin.require(Permission.VERIFY_SOURCES)
        val s = services.byId(id) ?: fail("That service no longer exists.")
        services.setValidity(id, Validity.OUTDATED, null, clock.now())
        notifications.notifyServiceChanged(
            listOf(id), "The information may be out of date. Check the agency's official website before you apply." +
                (note?.takeIf { it.isNotBlank() }?.let { " Note: $it" } ?: ""),
        )
        activity.log(admin.id, admin.username, "SERVICE_OUTDATED", s.name, clock.now())
    }

    /** Services ordered by how urgently they need checking. */
    fun verificationQueue(): List<GovService> {
        val now = clock.now()
        val rank = mapOf(Validity.OUTDATED to 0, Validity.UNVERIFIED to 1, Validity.NEEDS_REVIEW to 2, Validity.VERIFIED to 3)
        return services.all().sortedWith(compareBy({ rank.getValue(it.effectiveValidity(now)) }, { it.lastVerifiedAt ?: 0 }, { it.name }))
    }
}
