package com.radix.domain.engine

import com.radix.domain.model.ConditionOutcome
import com.radix.domain.model.ConditionRule

/** One decision the analyzer made while resolving the applicant's path, in the order it made them. */
sealed interface Decision {
    val id: Long

    /** The applicant has it, so its own prerequisites ([pruned]) are no longer needed. */
    data class AlreadyHave(override val id: Long, val pruned: List<Long>) : Decision

    /** A conditional requirement left out because of the applicant's answer or their own choice. */
    data class LeftOut(override val id: Long, val outcome: ConditionOutcome, val rule: ConditionRule?, val answer: String?) : Decision

    /** A conditional requirement kept because the answer says it applies, or the question is still open. */
    data class KeptConditional(override val id: Long, val outcome: ConditionOutcome, val rule: ConditionRule?, val answer: String?) : Decision

    /** Accepted alternatives are OR conditions: the applicant already has [by], so [id] is covered. */
    data class CoveredBy(override val id: Long, val by: Long) : Decision

    /** [id] can't be obtained; [to] was the accepted alternative with the least remaining work, out of [options] (id to cost). */
    data class SwitchedTo(override val id: Long, val to: Long, val options: List<Pair<Long, Int>>) : Decision

    /** Can't be obtained and has no usable alternative. */
    data class DeadEnd(override val id: Long) : Decision

    /** Still needed, so the analyzer follows its prerequisites. */
    data class Expanded(override val id: Long, val prerequisites: List<Long>) : Decision
}

/** How the analyzer got from the service's list to the staged plan, for showing the algorithm at work. */
data class Trace(
    /** Requirements the service asks for directly. */
    val asked: Int,
    /** Everything reached by breadth-first search through prerequisites and alternatives. */
    val collected: Int,
    val prerequisitesFound: Int,
    val alternativesFound: Int,
    /** Prerequisite links among the collected requirements, searched for loops. */
    val links: Int,
    val decisions: List<Decision>,
    /** For each requirement in the plan, the planned requirements it waits for (Kahn's in-edges). */
    val waitsFor: Map<Long, List<Long>>,
) {
    companion object { val EMPTY = Trace(0, 0, 0, 0, 0, emptyList(), emptyMap()) }
}
