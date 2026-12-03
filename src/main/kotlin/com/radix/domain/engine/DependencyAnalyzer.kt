package com.radix.domain.engine

import com.radix.domain.model.Alternative
import com.radix.domain.model.ConditionOutcome
import com.radix.domain.model.ItemState

/** Common operation for anything that can turn a service and answers into a plan. */
interface RequirementAnalyzer {
    fun analyze(input: AnalysisInput): Analysis
}

/**
 * The dynamic dependency analysis engine.
 *
 * 1. Collects every requirement the service touches (BFS through prerequisites and alternatives).
 * 2. Checks the prerequisite graph for cycles (DFS).
 * 3. Decides conditional requirements from the applicant's answers (civil status and so on).
 * 4. Resolves the applicant's path top-down: a requirement they already have ends its branch,
 *    any one accepted alternative they have covers it (alternatives are OR conditions), and an
 *    unavailable one is swapped for its cheapest usable alternative.
 * 5. Orders the resolved path into stages (Kahn's topological sort) and derives each status.
 * Every decision is recorded in a [Trace] so the screen can show how the order was reached.
 */
class DependencyAnalyzer : RequirementAnalyzer {

    override fun analyze(input: AnalysisInput): Analysis = Run(input).execute()

    private class Run(private val input: AnalysisInput) {
        private val alts: Map<Long, List<Alternative>> = input.alternatives
            .filter { (it.agencyId == null || it.agencyId == input.agencyId) && it.alternativeId in input.requirements }
            .groupBy { it.requirementId }
        private val prereqs: Map<Long, List<Long>> = input.dependencies
            .filter { it.prerequisiteId in input.requirements }
            .groupBy({ it.requirementId }, { it.prerequisiteId })
        private val links = input.links.sortedBy { it.order }.associateBy { it.requirement.id }
        private val targets = input.links.sortedBy { it.order }.map { it.requirement.id }

        private val closure: Set<Long> = GraphAlgorithms.bfs(targets) { n ->
            prereqs[n].orEmpty() + alts[n].orEmpty().map { it.alternativeId }
        }.filter { it in input.requirements }.toCollection(LinkedHashSet())

        private val graph = DirectedGraph().also { g ->
            closure.forEach { g.addNode(it) }
            closure.forEach { n -> prereqs[n].orEmpty().filter { it in closure }.forEach { p -> g.addEdge(p, n) } }
        }

        private val satisfiedMemo = HashMap<Long, Boolean>()
        private val satisfying = HashSet<Long>()
        private val inPlan = LinkedHashSet<Long>()
        private val substituteOf = HashMap<Long, Long>()
        private val resolved = HashMap<Long, Long>()
        private val resolving = HashSet<Long>()
        private val deadEnds = mutableListOf<Long>()
        private val decisions = mutableListOf<Decision>()

        private fun state(n: Long) = input.states[n] ?: ItemState.PENDING
        private fun has(n: Long) = state(n) == ItemState.COMPLETED || state(n) == ItemState.NEEDS_VERIFICATION
        private fun skipped(n: Long) = state(n) == ItemState.NOT_APPLICABLE

        /** Done, not needed, or covered by an alternative that is itself satisfied. */
        fun satisfied(n: Long): Boolean {
            satisfiedMemo[n]?.let { return it }
            if (!satisfying.add(n)) return false
            val result = has(n) || skipped(n) || alts[n].orEmpty().any { satisfied(it.alternativeId) }
            satisfying.remove(n)
            satisfiedMemo[n] = result
            return result
        }

        /** How much work an alternative would take: its unmet prerequisite closure. */
        private fun cost(n: Long): Int {
            if (satisfied(n)) return 0
            if (state(n) == ItemState.UNAVAILABLE) return Int.MAX_VALUE / 2
            return 1 + GraphAlgorithms.bfs(listOf(n)) { x -> prereqs[x].orEmpty().filter { !satisfied(it) } }.size
        }

        /** Puts [n] (or whatever replaces it) into the plan and returns the node that stands in the plan. */
        private fun resolve(n: Long): Long {
            resolved[n]?.let { return it }
            if (!resolving.add(n)) return n // cycle: stop here, reported separately
            val result = when {
                skipped(n) -> n
                has(n) -> { inPlan += n; decisions += Decision.AlreadyHave(n, prereqs[n].orEmpty().filter { it in closure }); n }
                else -> {
                    val options = alts[n].orEmpty().map { it.alternativeId }
                    val covering = options.firstOrNull { satisfied(it) }
                    when {
                        covering != null -> { substituteOf[n] = covering; decisions += Decision.CoveredBy(n, covering); resolve(covering) }
                        state(n) == ItemState.UNAVAILABLE -> {
                            val usable = options.filter { state(it) != ItemState.UNAVAILABLE || alts[it] != null }
                            val choice = usable.minByOrNull { cost(it) }
                            if (choice == null) { deadEnds += n; inPlan += n; decisions += Decision.DeadEnd(n); n }
                            else {
                                substituteOf[n] = choice
                                decisions += Decision.SwitchedTo(n, choice, usable.map { it to cost(it) })
                                resolve(choice)
                            }
                        }
                        else -> {
                            inPlan += n
                            val needs = prereqs[n].orEmpty().filter { it in closure }
                            if (needs.isNotEmpty()) decisions += Decision.Expanded(n, needs)
                            needs.forEach { resolve(it) }
                            n
                        }
                    }
                }
            }
            resolving.remove(n)
            resolved[n] = result
            return result
        }

        private fun effective(n: Long): Long = resolved[n] ?: n

        fun execute(): Analysis {
            val cycle = GraphAlgorithms.findCycle(graph)
            val outcomes = targets.associateWith { t -> links.getValue(t).applicability.outcome(input.states[t], input.facts) }
            val notApplicable = targets.filter { t -> !links.getValue(t).applicability.appliesGiven(input.states[t], input.facts) }
            targets.forEach { t ->
                val outcome = outcomes[t] ?: return@forEach
                val rule = links.getValue(t).rule
                val answer = rule?.let { input.facts[it.fact] }
                decisions += if (t in notApplicable) Decision.LeftOut(t, outcome, rule, answer) else Decision.KeptConditional(t, outcome, rule, answer)
            }
            targets.filter { it !in notApplicable }.forEach { resolve(it) }

            val stages = planStages()
            val stageOf = HashMap<Long, Int>()
            stages.forEachIndexed { i, layer -> layer.forEach { stageOf[it] = i + 1 } }

            val substituteFor = substituteOf.entries.associate { (orig, alt) -> alt to orig }
            val nodes = closure.associateWith { n ->
                val missing = prereqs[n].orEmpty().filter { it in closure && !satisfied(it) }
                PlanNode(
                    requirement = input.requirements.getValue(n),
                    status = statusOf(n, missing, notApplicable),
                    role = when {
                        n in links -> NodeRole.TARGET
                        closure.any { c -> prereqs[c].orEmpty().contains(n) } -> NodeRole.PREREQUISITE
                        else -> NodeRole.ALTERNATIVE
                    },
                    inPlan = n in inPlan,
                    link = links[n],
                    prerequisites = prereqs[n].orEmpty().filter { it in closure },
                    missing = missing,
                    alternatives = alts[n].orEmpty(),
                    substitute = substituteOf[n],
                    substituteFor = substituteFor[n],
                    stage = stageOf[n],
                    condition = outcomes[n],
                )
            }
            val edges = buildList {
                closure.forEach { n ->
                    prereqs[n].orEmpty().filter { it in closure }.forEach { p ->
                        add(PlanEdge(p, n, EdgeKind.PREREQUISITE, active = n in inPlan && effective(p) in inPlan))
                    }
                    alts[n].orEmpty().forEach { a ->
                        add(PlanEdge(a.alternativeId, n, EdgeKind.ALTERNATIVE, active = substituteOf[n] == a.alternativeId))
                    }
                }
            }
            val planNodes = inPlan.mapNotNull { nodes[it] }
            val progress = Progress(
                total = planNodes.size,
                completed = planNodes.count { it.status == NodeStatus.COMPLETED },
                needsVerification = planNodes.count { it.status == NodeStatus.NEEDS_VERIFICATION },
                pending = planNodes.count { it.status == NodeStatus.PENDING },
                blocked = planNodes.count { it.status == NodeStatus.BLOCKED },
                deadEnds = deadEnds.size,
                notApplicable = notApplicable.size,
            )
            val trace = Trace(
                asked = targets.size,
                collected = closure.size,
                prerequisitesFound = closure.count { n -> n !in links && closure.any { c -> prereqs[c].orEmpty().contains(n) } },
                alternativesFound = closure.count { n -> n !in links && closure.none { c -> prereqs[c].orEmpty().contains(n) } },
                links = graph.edgeCount,
                decisions = decisions.toList(),
                waitsFor = inPlan.associateWith { n -> planPrerequisites(n) },
            )
            return Analysis(nodes, edges, targets, stages, progress, cycle, deadEnds.toList(), trace)
        }

        /** The planned requirements [n] really waits for, after alternatives have been swapped in. */
        private fun planPrerequisites(n: Long): List<Long> =
            prereqs[n].orEmpty().filter { it in closure }.map { effective(it) }.filter { it in inPlan && it != n }.distinct()

        private fun statusOf(n: Long, missing: List<Long>, notApplicable: List<Long>): NodeStatus = when {
            skipped(n) || n in notApplicable -> NodeStatus.NOT_APPLICABLE
            state(n) == ItemState.COMPLETED -> NodeStatus.COMPLETED
            state(n) == ItemState.NEEDS_VERIFICATION -> NodeStatus.NEEDS_VERIFICATION
            n in substituteOf || (alts[n].orEmpty().any { satisfied(it.alternativeId) }) -> NodeStatus.SUBSTITUTED
            state(n) == ItemState.UNAVAILABLE -> NodeStatus.UNAVAILABLE
            missing.isNotEmpty() -> NodeStatus.BLOCKED
            else -> NodeStatus.PENDING
        }

        /** Orders the resolved plan; a stage only starts once everything it waits for is in an earlier stage. */
        private fun planStages(): List<List<Long>> {
            val plan = DirectedGraph()
            inPlan.forEach { plan.addNode(it) }
            inPlan.forEach { n -> planPrerequisites(n).forEach { p -> plan.addEdge(p, n) } }
            val order = compareBy<Long>({ input.requirements.getValue(it).category.rank }, { input.requirements.getValue(it).name })
            val layering = GraphAlgorithms.layers(plan, order)
            return if (layering.hasCycle) layering.layers + listOf(layering.leftover.sortedWith(order)) else layering.layers
        }
    }
}
