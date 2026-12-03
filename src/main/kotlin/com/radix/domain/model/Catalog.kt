package com.radix.domain.model

import java.util.concurrent.TimeUnit

data class Agency(
    val id: Long,
    val code: String,
    val name: String,
    val description: String,
    val website: String?,
    /** ARGB colour for the agency's monogram seal. */
    val color: Long,
)

enum class Channel(val label: String) { ONLINE("Online"), OFFICE("At an office"), BOTH("Online or at an office") }

/** How trustworthy the stored information is right now. */
enum class Validity(val label: String) {
    VERIFIED("Verified"),
    NEEDS_REVIEW("Due for review"),
    OUTDATED("Marked outdated"),
    UNVERIFIED("Not yet verified"),
}

data class GovService(
    val id: Long,
    val agencyId: Long,
    val name: String,
    val summary: String,
    val description: String,
    val channel: Channel,
    val processingInfo: String?,
    val officialUrl: String?,
    val validity: Validity,
    val lastVerifiedAt: Long?,
    val archived: Boolean,
    val updatedAt: Long,
    /** How often an administrator must re-check this service against its sources. */
    val reviewEveryDays: Int = REVIEW_AFTER_DAYS.toInt(),
    /** The administrator accountable for keeping this service accurate. */
    val responsibleId: Long? = null,
    val responsibleName: String? = null,
    /** Who made the last change, for "last changed by". */
    val updatedByName: String? = null,
) {
    /** When the next check against the official sources is due; null until it has been verified once. */
    val reviewDueAt: Long? get() = lastVerifiedAt?.plus(TimeUnit.DAYS.toMillis(reviewEveryDays.toLong()))

    /** Verified information turns "due for review" once its review date passes. */
    fun effectiveValidity(now: Long): Validity = when {
        validity != Validity.VERIFIED -> validity
        lastVerifiedAt == null -> Validity.UNVERIFIED
        now > reviewDueAt!! -> Validity.NEEDS_REVIEW
        else -> Validity.VERIFIED
    }

    /** Whole days until the review is due (negative once overdue); null if never verified. */
    fun daysUntilReview(now: Long): Long? = reviewDueAt?.let { Math.floorDiv(it - now, TimeUnit.DAYS.toMillis(1)) }

    /** Verified but due within [REVIEW_WARNING_DAYS], or already overdue. */
    fun reviewSoon(now: Long): Boolean = daysUntilReview(now)?.let { it <= REVIEW_WARNING_DAYS } ?: false

    companion object {
        const val REVIEW_AFTER_DAYS = 180L
        const val REVIEW_WARNING_DAYS = 14L
        val REVIEW_CHOICES = listOf(30, 60, 90, 180, 365)
    }
}

data class Step(
    val id: Long,
    val serviceId: Long,
    val number: Int,
    val title: String,
    val body: String,
    val channel: Channel,
)

/** An official reference for a service and when an administrator last checked it. */
data class Source(
    val id: Long,
    val serviceId: Long,
    val title: String,
    val url: String,
    val verifiedBy: String?,
    val verifiedAt: Long?,
    val note: String?,
)

/** A service with everything it is composed of. */
data class ServiceDetail(
    val service: GovService,
    val agency: Agency,
    val requirements: List<ServiceRequirement>,
    val steps: List<Step>,
    val sources: List<Source>,
)

/** One row in the directory. */
data class ServiceSummary(
    val service: GovService,
    val agency: Agency,
    val requirementCount: Int,
    val folderCount: Int,
)

/** What a recorded change was about. */
enum class ChangeEntity { SERVICE, REQUIREMENT }

/** One entry in a service's or requirement's update history: who changed what, and when. */
data class ChangeRecord(
    val id: Long,
    val entity: ChangeEntity,
    val entityId: Long,
    val entityName: String,
    val userId: Long?,
    val username: String?,
    /** The person's full name, when the account still exists. */
    val byName: String?,
    val summary: String,
    val details: List<String>,
    val at: Long,
)
