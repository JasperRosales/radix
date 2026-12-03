package com.radix.service

import com.radix.domain.engine.Analysis
import com.radix.domain.engine.NodeStatus
import com.radix.domain.engine.Decision
import com.radix.domain.model.ConditionOutcome
import com.radix.domain.model.Fact

enum class LineKind { INFO, HAVE, LEFT_OUT, KEPT, COVERED, SWITCHED, DEAD_END, EXPANDED, STAGE, WARNING }

data class ExplainLine(val text: String, val kind: LineKind, val requirementId: Long? = null)

/** One step of the algorithm, in words: what it did and what it found. */
data class ExplainStep(val title: String, val algorithm: String, val summary: String, val lines: List<ExplainLine>)

/**
 * Turns the analyzer's trace into the explanation shown under "Why this order" and printed in reports.
 * It reads only the analysis, so what it says is exactly what the engine did.
 */
object PlanExplainer {
    fun explain(a: Analysis): List<ExplainStep> {
        val t = a.trace
        fun name(id: Long) = a.node(id)?.requirement?.name ?: "requirement #$id"
        fun list(ids: List<Long>) = ids.map(::name).let { n -> if (n.size <= 1) n.joinToString() else n.dropLast(1).joinToString(", ") + " and " + n.last() }

        val collect = ExplainStep(
            "Collect everything involved", "Breadth-first search",
            "The service asks for ${t.asked} requirement${s(t.asked)}. Following what each one needs first, and what is accepted instead, " +
                "reached ${t.collected} in total: the ${t.asked} asked for, ${t.prerequisitesFound} more needed only as ${if (t.prerequisitesFound == 1) "a prerequisite" else "prerequisites"}, " +
                "and ${t.alternativesFound} accepted alternative${s(t.alternativesFound)}.",
            emptyList(),
        )
        val loops = ExplainStep(
            "Check for loops", "Depth-first search",
            if (a.cycle == null) "Checked ${t.links} prerequisite link${s(t.links)}. Nothing waits on itself through a chain of others, so a valid order exists."
            else "Found a loop, so part of the order can't be worked out until an administrator removes one link.",
            a.cycle?.let { listOf(ExplainLine(it.joinToString(" → ") { id -> name(id) }, LineKind.WARNING)) }.orEmpty(),
        )
        val conditional = t.decisions.filter { it is Decision.LeftOut || it is Decision.KeptConditional }.map { d ->
            when (d) {
                is Decision.LeftOut -> ExplainLine(
                    if (d.outcome == ConditionOutcome.MARKED_BY_APPLICANT) "${name(d.id)}: left out because you marked it \"doesn't apply to me\"."
                    else "${name(d.id)}: left out. It applies only when ${d.rule?.describe()}, and you answered ${answer(d.rule?.fact, d.answer)}.",
                    LineKind.LEFT_OUT, d.id,
                )
                is Decision.KeptConditional -> ExplainLine(
                    if (d.outcome == ConditionOutcome.APPLIES) "${name(d.id)}: kept. It applies when ${d.rule?.describe()}, and you answered ${answer(d.rule?.fact, d.answer)}."
                    else "${name(d.id)}: kept for now. " + (d.rule?.let { "Answer \"${it.fact.question}\" to settle it." } ?: "Mark it \"doesn't apply to me\" if it doesn't."),
                    LineKind.KEPT, d.id,
                )
                else -> error("unreachable")
            }
        }
        val situation = ExplainStep(
            "Apply your situation", "Conditional requirements",
            if (conditional.isEmpty()) "Every requirement of this service applies to everyone." else "Some requirements apply only in certain situations.",
            conditional,
        )
        val resolved = t.decisions.mapNotNull { d ->
            when (d) {
                is Decision.AlreadyHave -> {
                    val pruned = d.pruned.filter { a.node(it)?.inPlan == false }
                    val checking = a.node(d.id)?.status == NodeStatus.NEEDS_VERIFICATION
                    ExplainLine("You have ${name(d.id)}" + (if (checking) " (marked to double-check)" else "") +
                        if (pruned.isEmpty()) "." else ", so ${list(pruned)} ${if (pruned.size == 1) "isn't" else "aren't"} needed.",
                        LineKind.HAVE, d.id)
                }
                is Decision.CoveredBy -> ExplainLine(
                    "${name(d.id)} is covered: you have ${name(d.by)}, which is accepted instead. Any one accepted document is enough.", LineKind.COVERED, d.id,
                )
                is Decision.SwitchedTo -> {
                    val cost = d.options.firstOrNull { it.first == d.to }?.second ?: 0
                    val others = d.options.filter { it.first != d.to }
                    ExplainLine(
                        "You can't get ${name(d.id)}, so Radix uses ${name(d.to)} instead ($cost thing${s(cost)} to prepare)" +
                            if (others.isEmpty()) "." else ", the least work of ${d.options.size} accepted alternatives.",
                        LineKind.SWITCHED, d.id,
                    )
                }
                is Decision.DeadEnd -> ExplainLine("You can't get ${name(d.id)}, and nothing else is accepted for it. Ask the agency what they accept.", LineKind.DEAD_END, d.id)
                is Decision.Expanded -> ExplainLine("${name(d.id)} needs ${list(d.prerequisites)} first.", LineKind.EXPANDED, d.id)
                else -> null
            }
        }
        val path = ExplainStep(
            "Work out your path", "Top-down resolution",
            "Starting from each requirement, Radix ends a branch at anything you already have, takes the first accepted alternative you have, " +
                "and follows prerequisites only for what you still need.",
            resolved.ifEmpty { listOf(ExplainLine("Nothing to resolve: no prerequisites, alternatives or answers yet.", LineKind.INFO)) },
        )
        val stageLines = a.stages.mapIndexed { i, ids ->
            val waits = ids.mapNotNull { id ->
                t.waitsFor[id]?.takeIf { it.isNotEmpty() }?.let { w -> "${name(id)} waits for " + w.joinToString(", ") { p -> "${name(p)} (stage ${a.node(p)?.stage})" } }
            }
            ExplainLine("Stage ${i + 1}: ${list(ids)}. " + if (i == 0) "Nothing to wait for." else waits.joinToString("; ") + ".", LineKind.STAGE)
        }
        val order = ExplainStep(
            "Order into stages", "Kahn's topological sort",
            "Requirements with nothing left to wait for form stage 1. Removing them frees the ones that waited only for them, which form stage 2, and so on. " +
                "${a.progress.total} thing${s(a.progress.total)} to prepare in ${a.stages.size} stage${s(a.stages.size)}; anything in the same stage can be done in any order.",
            stageLines,
        )
        return listOf(collect, loops, situation, path, order)
    }

    private fun answer(fact: Fact?, value: String?) = "\"" + (fact?.label(value) ?: value ?: "nothing") + "\""

    private fun s(n: Int) = if (n == 1) "" else "s"
}
