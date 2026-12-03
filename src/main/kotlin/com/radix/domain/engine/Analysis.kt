package com.radix.domain.engine

import com.radix.domain.model.Alternative
import com.radix.domain.model.ConditionOutcome
import com.radix.domain.model.Fact
import com.radix.domain.model.Dependency
import com.radix.domain.model.ItemState
import com.radix.domain.model.Requirement
import com.radix.domain.model.ServiceRequirement

/** Everything the analyzer needs for one service and one applicant's answers. */
data class AnalysisInput(
    val serviceId: Long,
    val agencyId: Long,
    val links: List<ServiceRequirement>,
    val requirements: Map<Long, Requirement>,
    val dependencies: List<Dependency>,
    val alternatives: List<Alternative>,
    /** The applicant's answers; empty when someone is only browsing. */
    val states: Map<Long, ItemState> = emptyMap(),
    /** The applicant's situation (civil status and so on), used to decide conditional requirements. */
    val facts: Map<Fact, String> = emptyMap(),
)

/** What the engine concludes about a requirement, as shown in the tree and checklist. */
enum class NodeStatus(val label: String) {
    COMPLETED("Completed"),
    NEEDS_VERIFICATION("Needs verification"),
    PENDING("Ready to start"),
    BLOCKED("Blocked"),
    NOT_APPLICABLE("Not applicable"),
    UNAVAILABLE("Unavailable"),
    SUBSTITUTED("Using an alternative"),
}

enum class NodeRole { TARGET, PREREQUISITE, ALTERNATIVE }

data class PlanNode(
    val requirement: Requirement,
    val status: NodeStatus,
    val role: NodeRole,
    /** True when this node is part of the applicant's resolved path. */
    val inPlan: Boolean,
    /** Set when the service asks for this requirement directly. */
    val link: ServiceRequirement?,
    val prerequisites: List<Long>,
    /** Prerequisites that are not satisfied yet. */
    val missing: List<Long>,
    val alternatives: List<Alternative>,
    /** The alternative standing in for this requirement. */
    val substitute: Long?,
    /** The requirement this one stands in for. */
    val substituteFor: Long?,
    /** 1-based stage in the preparation sequence; null when not in the plan. */
    val stage: Int?,
    /** For a conditional requirement: how it was decided for this applicant. */
    val condition: ConditionOutcome? = null,
) {
    val id get() = requirement.id
    val allowedStates: List<ItemState> get() = link?.allowedStates ?: requirement.allowedStates
}

enum class EdgeKind { PREREQUISITE, ALTERNATIVE }

/** PREREQUISITE: [from] must be ready before [to]. ALTERNATIVE: [from] may replace [to]. */
data class PlanEdge(val from: Long, val to: Long, val kind: EdgeKind, val active: Boolean)

data class Progress(
    val total: Int,
    val completed: Int,
    val needsVerification: Int,
    val pending: Int,
    val blocked: Int,
    val deadEnds: Int,
    val notApplicable: Int,
) {
    /** Share of the plan that is fully done. */
    val percent: Int get() = if (total == 0) 0 else completed * 100 / total
    /** Share that is done or waiting only for a validity check. */
    val preparedPercent: Int get() = if (total == 0) 0 else (completed + needsVerification) * 100 / total
    val remaining get() = total - completed - needsVerification
    val isReady get() = total > 0 && remaining == 0 && deadEnds == 0

    companion object { val EMPTY = Progress(0, 0, 0, 0, 0, 0, 0) }
}

data class Analysis(
    val nodes: Map<Long, PlanNode>,
    val edges: List<PlanEdge>,
    /** The service's own requirements, in the service's order. */
    val targets: List<Long>,
    /** The preparation sequence: everything in a stage can be done in parallel. */
    val stages: List<List<Long>>,
    val progress: Progress,
    /** A circular dependency in the data, as a closed path, when one exists. */
    val cycle: List<Long>?,
    /** Requirements marked unavailable that have no usable alternative. */
    val deadEnds: List<Long>,
    /** The steps the analyzer took, for explaining the order. */
    val trace: Trace = Trace.EMPTY,
) {
    val sequence: List<Long> get() = stages.flatten()

    /** Things the applicant can work on right now, in sequence order. */
    val nextUp: List<PlanNode> get() = sequence.mapNotNull { nodes[it] }.filter { it.status == NodeStatus.PENDING }

    val blocked: List<PlanNode> get() = sequence.mapNotNull { nodes[it] }.filter { it.status == NodeStatus.BLOCKED }

    fun node(id: Long) = nodes[id]
}
