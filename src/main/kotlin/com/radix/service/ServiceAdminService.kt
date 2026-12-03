package com.radix.service

import com.radix.data.repo.ActivityRepository
import com.radix.data.repo.HistoryRepository
import com.radix.data.repo.LinkRow
import com.radix.data.repo.RequirementRepository
import com.radix.data.repo.ServiceRepository
import com.radix.data.repo.UserRepository
import com.radix.domain.model.ChangeEntity
import com.radix.domain.model.Channel
import com.radix.domain.model.GovService
import com.radix.domain.model.Permission
import com.radix.domain.model.Role
import com.radix.domain.model.ServiceDetail
import com.radix.domain.model.Source
import com.radix.domain.model.Step
import com.radix.domain.model.User
import com.radix.domain.model.Validity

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
    val reviewEveryDays: Int = GovService.REVIEW_AFTER_DAYS.toInt(),
    /** The administrator accountable for the service; null keeps the current one (or the saver, for a new service). */
    val responsibleId: Long? = null,
) {
    companion object {
        /** A draft holding exactly what is stored now, to change a field or two from. */
        fun of(d: ServiceDetail) = ServiceDraft(
            d.service.id, d.service.agencyId, d.service.name, d.service.summary, d.service.description, d.service.channel,
            d.service.processingInfo, d.service.officialUrl,
            d.requirements.map { LinkRow(it.requirement.id, it.mandatory, it.conditionText, it.note, it.order, it.rule) },
            d.steps, d.sources, d.service.reviewEveryDays, d.service.responsibleId,
        )
    }
}

/** Administrator changes to services, their procedures and their official sources. Every change is recorded. */
class ServiceAdminService(
    private val services: ServiceRepository,
    private val requirements: RequirementRepository,
    private val users: UserRepository,
    private val history: HistoryRepository,
    private val activity: ActivityRepository,
    private val notifications: NotificationService,
    private val clock: Clock,
) {
    /** Administrators who can be made responsible for a service. */
    fun administrators(): List<User> = users.active(Role.ADMINISTRATOR)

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
        if (draft.reviewEveryDays !in 30..730) fail("Choose a review cycle between 30 days and two years.")
        val url = Validation.url(draft.officialUrl)
        val existing = if (draft.id != 0L) services.byId(draft.id) ?: fail("That service no longer exists.") else null
        val responsible = draft.responsibleId ?: existing?.responsibleId ?: admin.id.takeIf { admin.can(Permission.VERIFY_SOURCES) }
        if (responsible != existing?.responsibleId) {
            if (existing != null && !admin.can(Permission.VERIFY_SOURCES)) fail("Only an administrator can change who is responsible for a service.")
            if (responsible != null && administrators().none { it.id == responsible }) fail("The responsible person must be an active administrator.")
        }
        val before = existing?.let { snapshot(it.id) }
        val now = clock.now()
        val service = GovService(
            draft.id, draft.agencyId, draft.name.trim(), draft.summary.trim(), draft.description.trim(), draft.channel,
            draft.processingInfo?.trim()?.ifBlank { null }, url, existing?.validity ?: Validity.UNVERIFIED,
            existing?.lastVerifiedAt, existing?.archived ?: false, now, draft.reviewEveryDays, responsible,
        )
        val id = services.save(service, now, admin.id)
        services.replaceLinks(id, draft.links)
        services.replaceSteps(id, draft.steps.map { it.copy(serviceId = id) })
        services.replaceSources(id, draft.sources.map { it.copy(serviceId = id) })
        val changes = ServiceDiff(requirementNames(), services.agencies().associate { it.id to it.code }, users.all().associate { it.id to it.fullName })
            .between(before, snapshot(id))
        if (existing == null) {
            history.add(ChangeEntity.SERVICE, id, service.name, admin.id, admin.username, "Added the service", changes, now)
        } else if (changes.isNotEmpty()) {
            history.add(ChangeEntity.SERVICE, id, service.name, admin.id, admin.username, ServiceDiff.summary(changes), changes, now)
            // Edited information needs a fresh check against the official source.
            if (existing.validity == Validity.VERIFIED) services.setValidity(id, Validity.NEEDS_REVIEW, null, now)
            notifications.notifyServiceChanged(listOf(id), "An administrator changed the requirements or steps. Your folder has been re-checked.")
        }
        activity.log(admin.id, admin.username, if (existing == null) "SERVICE_CREATED" else "SERVICE_UPDATED",
            service.name + if (existing != null && changes.isNotEmpty()) ": ${ServiceDiff.summary(changes)}" else "", now)
        return id
    }

    fun setArchived(admin: User, id: Long, archived: Boolean) {
        admin.require(Permission.MANAGE_SERVICES)
        val s = services.byId(id) ?: fail("That service no longer exists.")
        services.setArchived(id, archived, clock.now())
        if (archived) notifications.notifyServiceChanged(listOf(id), "This service was archived. Your folder stays available as a record.")
        history.add(ChangeEntity.SERVICE, id, s.name, admin.id, admin.username, if (archived) "Archived the service" else "Restored the service", emptyList(), clock.now())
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
        // Whoever verifies an unassigned service becomes responsible for it.
        if (s.responsibleId == null) services.setResponsible(id, admin.id, now)
        val details = listOfNotNull(
            note?.takeIf { it.isNotBlank() }?.let { "Note: $it" },
            "Next review due in ${s.reviewEveryDays} days",
            if (s.responsibleId == null) "${admin.fullName} is now responsible for this service" else null,
        )
        history.add(ChangeEntity.SERVICE, id, s.name, admin.id, admin.username, "Verified against official sources", details, now)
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
        history.add(ChangeEntity.SERVICE, id, s.name, admin.id, admin.username, "Marked outdated",
            listOfNotNull(note?.takeIf { it.isNotBlank() }?.let { "Note: $it" }), clock.now())
        activity.log(admin.id, admin.username, "SERVICE_OUTDATED", s.name, clock.now())
    }

    /** Makes [userId] (an active administrator) accountable for the service. */
    fun assignResponsible(admin: User, id: Long, userId: Long) {
        admin.require(Permission.VERIFY_SOURCES)
        val s = services.byId(id) ?: fail("That service no longer exists.")
        val target = administrators().firstOrNull { it.id == userId } ?: fail("The responsible person must be an active administrator.")
        if (s.responsibleId == userId) return
        services.setResponsible(id, userId, clock.now())
        history.add(ChangeEntity.SERVICE, id, s.name, admin.id, admin.username, "Made ${target.fullName} responsible",
            listOfNotNull(s.responsibleName?.let { "Previously: $it" }), clock.now())
        activity.log(admin.id, admin.username, "SERVICE_ASSIGNED", "${s.name} to ${target.username}", clock.now())
    }

    /** Services ordered by how urgently they need checking: outdated, never checked, overdue, due soon, then the rest. */
    fun verificationQueue(): List<GovService> {
        val now = clock.now()
        fun rank(s: GovService) = when (s.effectiveValidity(now)) {
            Validity.OUTDATED -> 0
            Validity.UNVERIFIED -> 1
            Validity.NEEDS_REVIEW -> 2
            Validity.VERIFIED -> if (s.reviewSoon(now)) 3 else 4
        }
        return services.all().sortedWith(compareBy({ rank(it) }, { it.reviewDueAt ?: 0 }, { it.name }))
    }

    private fun requirementNames() = requirements.all(true).mapValues { it.value.name }

    private fun snapshot(id: Long) = ServiceDiff.Snapshot(
        services.byId(id)!!, services.linkRows(id), services.steps(id), services.sources(id),
    )
}
