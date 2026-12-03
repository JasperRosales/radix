package com.radix.domain.model

/** How a requirement is grouped on screen and in reports. */
enum class Category(val label: String, val plural: String, val rank: Int) {
    QUALIFICATION("Qualification", "Qualifications", 0),
    PRIMARY("Primary document", "Primary documents", 1),
    SUPPORTING("Supporting document", "Supporting documents", 2),
    FORM("Application form", "Application forms", 3),
}

/** What the applicant says about one requirement in one folder. */
enum class ItemState(val label: String) {
    PENDING("Not yet"),
    COMPLETED("Done"),
    NEEDS_VERIFICATION("Have it, need to check"),
    NOT_APPLICABLE("Doesn't apply to me"),
    UNAVAILABLE("Can't get it"),
}

/**
 * A reusable requirement. One record is shared by every service that asks for it, so
 * a PSA birth certificate is entered once and linked many times.
 *
 * Subclasses decide which answers make sense for them (polymorphism): a form is either
 * filled out or not, a qualification is met or not, a document can also be unavailable
 * or waiting for a validity check.
 */
sealed class Requirement(
    val id: Long,
    val name: String,
    val description: String,
    val category: Category,
    val issuer: String?,
    val howToGet: String?,
    val validityNote: String?,
    /** The service in the directory that produces this document, when there is one. */
    val sourceServiceId: Long?,
) {
    abstract val allowedStates: List<ItemState>
    /** The words on the "done" choice for this kind of requirement. */
    abstract val doneLabel: String
    abstract val actionVerb: String

    fun accepts(state: ItemState) = state in allowedStates

    override fun equals(other: Any?) = other is Requirement && other.id == id
    override fun hashCode() = id.hashCode()
    override fun toString() = "Requirement($id, $name)"
}

class DocumentRequirement(
    id: Long, name: String, description: String, category: Category, issuer: String?,
    howToGet: String?, validityNote: String?, sourceServiceId: Long?,
) : Requirement(id, name, description, category, issuer, howToGet, validityNote, sourceServiceId) {
    override val allowedStates = listOf(ItemState.PENDING, ItemState.COMPLETED, ItemState.NEEDS_VERIFICATION, ItemState.UNAVAILABLE)
    override val doneLabel = "I have it"
    override val actionVerb = "Secure"
}

class FormRequirement(
    id: Long, name: String, description: String, issuer: String?, howToGet: String?,
    validityNote: String?, sourceServiceId: Long?,
) : Requirement(id, name, description, Category.FORM, issuer, howToGet, validityNote, sourceServiceId) {
    override val allowedStates = listOf(ItemState.PENDING, ItemState.COMPLETED)
    override val doneLabel = "Filled out"
    override val actionVerb = "Fill out"
}

class QualificationRequirement(
    id: Long, name: String, description: String, howToGet: String?, validityNote: String?,
) : Requirement(id, name, description, Category.QUALIFICATION, null, howToGet, validityNote, null) {
    override val allowedStates = listOf(ItemState.PENDING, ItemState.COMPLETED, ItemState.UNAVAILABLE)
    override val doneLabel = "I meet this"
    override val actionVerb = "Meet"
}

fun requirementOf(
    id: Long, name: String, description: String, category: Category, issuer: String?,
    howToGet: String?, validityNote: String?, sourceServiceId: Long?,
): Requirement = when (category) {
    Category.FORM -> FormRequirement(id, name, description, issuer, howToGet, validityNote, sourceServiceId)
    Category.QUALIFICATION -> QualificationRequirement(id, name, description, howToGet, validityNote)
    Category.PRIMARY, Category.SUPPORTING ->
        DocumentRequirement(id, name, description, category, issuer, howToGet, validityNote, sourceServiceId)
}

/** Whether a linked requirement applies to every applicant or only in some situations. */
sealed interface Applicability {
    /** How this requirement is decided for an applicant with these answers; null when it always applies. */
    fun outcome(state: ItemState?, facts: Map<Fact, String>): ConditionOutcome?

    data object Always : Applicability {
        override fun outcome(state: ItemState?, facts: Map<Fact, String>): ConditionOutcome? = null
    }

    /**
     * Applies only in some cases. With a [rule], the applicant's answer decides; without one (or before
     * they answer) it stays on the list until they mark it "doesn't apply to me".
     */
    data class OnlyIf(val condition: String, val rule: ConditionRule? = null) : Applicability {
        override fun outcome(state: ItemState?, facts: Map<Fact, String>): ConditionOutcome {
            if (state == ItemState.NOT_APPLICABLE) return ConditionOutcome.MARKED_BY_APPLICANT
            val answer = rule?.let { facts[it.fact] } ?: return ConditionOutcome.UNANSWERED
            return if (rule.matches(answer)) ConditionOutcome.APPLIES else ConditionOutcome.DOES_NOT_APPLY
        }
    }

    fun appliesGiven(state: ItemState?, facts: Map<Fact, String> = emptyMap()): Boolean =
        outcome(state, facts).let { it != ConditionOutcome.DOES_NOT_APPLY && it != ConditionOutcome.MARKED_BY_APPLICANT }
}

/** A requirement as one service asks for it. */
data class ServiceRequirement(
    val serviceId: Long,
    val requirement: Requirement,
    val applicability: Applicability,
    val note: String?,
    val order: Int,
) {
    val mandatory get() = applicability is Applicability.Always
    val conditionText get() = (applicability as? Applicability.OnlyIf)?.condition
    val rule get() = (applicability as? Applicability.OnlyIf)?.rule

    /** What the applicant may answer here: conditional links also allow "doesn't apply". */
    val allowedStates: List<ItemState>
        get() = requirement.allowedStates + if (mandatory) emptyList() else listOf(ItemState.NOT_APPLICABLE)
}

/** requirementId cannot be prepared until prerequisiteId is ready. */
data class Dependency(val requirementId: Long, val prerequisiteId: Long, val note: String?)

/** An officially accepted substitute: alternativeId may be used in place of requirementId. */
data class Alternative(
    val id: Long,
    val requirementId: Long,
    val alternativeId: Long,
    val condition: String?,
    val sourceUrl: String?,
    val verified: Boolean,
    /** Limits the substitute to one agency's services; null means accepted everywhere. */
    val agencyId: Long?,
)
