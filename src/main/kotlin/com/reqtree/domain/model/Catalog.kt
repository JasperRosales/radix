package com.reqtree.domain.model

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
) {
    /** Verified information turns "due for review" after this many days. */
    fun effectiveValidity(now: Long): Validity = when {
        validity != Validity.VERIFIED -> validity
        lastVerifiedAt == null -> Validity.UNVERIFIED
        now - lastVerifiedAt > TimeUnit.DAYS.toMillis(REVIEW_AFTER_DAYS) -> Validity.NEEDS_REVIEW
        else -> Validity.VERIFIED
    }

    companion object { const val REVIEW_AFTER_DAYS = 180L }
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
