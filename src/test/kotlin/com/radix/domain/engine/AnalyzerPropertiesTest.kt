package com.radix.domain.engine

import com.radix.domain.model.Alternative
import com.radix.domain.model.Applicability
import com.radix.domain.model.Category
import com.radix.domain.model.ConditionOutcome
import com.radix.domain.model.ConditionRule
import com.radix.domain.model.Dependency
import com.radix.domain.model.Fact
import com.radix.domain.model.ItemState
import com.radix.domain.model.Requirement
import com.radix.domain.model.ServiceRequirement
import com.radix.domain.model.requirementOf
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The panel's questions about the engine, answered by tests: alternatives are OR, the applicant's
 * situation decides conditional requirements, the order is right on any graph, and it is fast.
 */
class AnalyzerPropertiesTest {
    private val analyzer = DependencyAnalyzer()
    private fun reqs(n: Int) = (1L..n).associateWith { requirementOf(it, "Doc $it", "", Category.PRIMARY, null, null, null, null) }
    private fun link(r: Requirement, order: Int, applicability: Applicability = Applicability.Always) = ServiceRequirement(1, r, applicability, null, order)
    private fun alt(id: Long, of: Long, instead: Long) = Alternative(id, of, instead, null, null, true, null)

    // ---- Alternatives are OR conditions --------------------------------------------------------------------

    private val small = reqs(8)
    // The service asks for 2 and 3. 2 needs 1 first; 2 may be replaced by 5 or by 7.
    private fun orInput(states: Map<Long, ItemState>) = AnalysisInput(
        1, 1, listOf(link(small.getValue(2), 0), link(small.getValue(3), 1)), small,
        listOf(Dependency(2, 1, null)), listOf(alt(1, 2, 5), alt(2, 2, 7)), states,
    )

    @Test fun `any one accepted alternative covers a requirement`() {
        val a = analyzer.analyze(orInput(mapOf(7L to ItemState.COMPLETED)))
        assertEquals(7L, a.node(2)?.substitute, "the second alternative is enough on its own")
        assertTrue(a.trace.decisions.any { it is Decision.CoveredBy && it.id == 2L && it.by == 7L })
        assertTrue(a.node(1)?.inPlan != true, "nothing under a covered requirement is needed")
        assertTrue(a.node(5)?.inPlan != true, "the other alternative isn't needed either")
    }

    @Test fun `with no alternative in hand the original stays on the list`() {
        val a = analyzer.analyze(orInput(emptyMap()))
        assertNull(a.node(2)?.substitute)
        assertTrue(a.node(2)?.inPlan == true)
        assertEquals(listOf(5L, 7L), a.node(2)?.alternatives?.map { it.alternativeId })
    }

    @Test fun `having the original never needs an alternative`() {
        val a = analyzer.analyze(orInput(mapOf(2L to ItemState.COMPLETED, 5L to ItemState.COMPLETED)))
        assertNull(a.node(2)?.substitute)
        assertEquals(NodeStatus.COMPLETED, a.node(2)?.status)
    }

    // ---- Conditional requirements follow the applicant's situation ----------------------------------------

    private val married = Applicability.OnlyIf("If you are married", ConditionRule(Fact.CIVIL_STATUS, setOf("MARRIED")))
    private fun conditional(facts: Map<Fact, String>, states: Map<Long, ItemState> = emptyMap()) = analyzer.analyze(
        AnalysisInput(1, 1, listOf(link(small.getValue(1), 0), link(small.getValue(4), 1, married)), small, emptyList(), emptyList(), states, facts),
    )

    @Test fun `an answer that doesn't match leaves the requirement out`() {
        val a = conditional(mapOf(Fact.CIVIL_STATUS to "SINGLE"))
        assertEquals(NodeStatus.NOT_APPLICABLE, a.node(4)?.status)
        assertEquals(ConditionOutcome.DOES_NOT_APPLY, a.node(4)?.condition)
        assertEquals(1, a.progress.total, "left-out requirements don't count toward progress")
        assertTrue(a.trace.decisions.any { it is Decision.LeftOut && it.id == 4L })
    }

    @Test fun `a matching answer keeps it, and no answer keeps it until the applicant decides`() {
        assertEquals(ConditionOutcome.APPLIES, conditional(mapOf(Fact.CIVIL_STATUS to "MARRIED")).node(4)?.condition)
        assertEquals(NodeStatus.PENDING, conditional(mapOf(Fact.CIVIL_STATUS to "MARRIED")).node(4)?.status)
        val unanswered = conditional(emptyMap())
        assertEquals(ConditionOutcome.UNANSWERED, unanswered.node(4)?.condition)
        assertEquals(2, unanswered.progress.total)
        val marked = conditional(emptyMap(), mapOf(4L to ItemState.NOT_APPLICABLE))
        assertEquals(ConditionOutcome.MARKED_BY_APPLICANT, marked.node(4)?.condition)
        assertEquals(NodeStatus.NOT_APPLICABLE, marked.node(4)?.status)
    }

    // ---- The order is right on any graph -----------------------------------------------------------------

    /** Edges only point from a higher id to a lower one, so the graph never has a loop. */
    private fun randomDag(rnd: Random, n: Int, density: Double) = buildList {
        for (a in 2..n) for (b in 1 until a) if (rnd.nextDouble() < density) add(Dependency(a.toLong(), b.toLong(), null))
    }

    @Test fun `every prerequisite comes in an earlier stage, on 200 random graphs`() {
        val rnd = Random(2026)
        repeat(200) { trial ->
            val n = rnd.nextInt(3, 40)
            val reqs = reqs(n)
            val deps = randomDag(rnd, n, rnd.nextDouble(0.02, 0.3))
            val asked = reqs.keys.shuffled(rnd).take(rnd.nextInt(1, n + 1))
            val states = reqs.keys.filter { rnd.nextDouble() < 0.2 }.associateWith { ItemState.COMPLETED }
            val a = analyzer.analyze(AnalysisInput(1, 1, asked.mapIndexed { i, id -> link(reqs.getValue(id), i) }, reqs, deps, emptyList(), states))

            assertNull(a.cycle, "trial $trial: no loop in an acyclic graph")
            val stageOf = a.stages.flatMapIndexed { i, s -> s.map { it to i } }.toMap()
            assertEquals(a.stages.sumOf { it.size }, stageOf.size, "trial $trial: each requirement appears in one stage")
            asked.forEach { assertTrue(it in stageOf, "trial $trial: asked-for $it is in the plan") }
            for ((id, stage) in stageOf) {
                if (states[id] == ItemState.COMPLETED) continue // having it means its prerequisites aren't needed
                deps.filter { it.requirementId == id }.forEach { d ->
                    val before = stageOf[d.prerequisiteId]
                    assertTrue(before != null && before < stage, "trial $trial: ${d.prerequisiteId} must come before $id")
                }
            }
        }
    }

    @Test fun `a loop is found and reported, never an endless wait`() {
        val reqs = reqs(4)
        val loop = listOf(Dependency(1, 2, null), Dependency(2, 3, null), Dependency(3, 1, null))
        val a = analyzer.analyze(AnalysisInput(1, 1, listOf(link(reqs.getValue(1), 0), link(reqs.getValue(4), 1)), reqs, loop, emptyList()))
        assertEquals(setOf(1L, 2L, 3L), a.cycle?.toSet())
    }

    // ---- And fast -------------------------------------------------------------------------------------------

    @Test fun `a 1000-requirement graph is planned well within the 200 ms target`() {
        val rnd = Random(7)
        val n = 1000
        val reqs = reqs(n)
        // About three prerequisites each, drawn from the requirements just before it: deep chains, wide stages.
        val deps = (2..n).flatMap { a -> List(minOf(3, a - 1)) { a - 1 - rnd.nextInt(minOf(a - 1, 25)) }.distinct().map { Dependency(a.toLong(), it.toLong(), null) } }
        val input = AnalysisInput(1, 1, reqs.values.mapIndexed { i, r -> link(r, i) }, reqs, deps, emptyList())
        repeat(3) { analyzer.analyze(input) } // warm up the JIT
        val runs = List(5) { val t = System.nanoTime(); val a = analyzer.analyze(input); (System.nanoTime() - t) / 1_000_000.0 to a }
        val best = runs.minOf { it.first }
        assertEquals(n, runs.first().second.stages.sumOf { it.size })
        assertTrue(best < 200.0, "planned $n requirements and ${deps.size} links in $best ms")
        println("1000-node plan: best ${"%.1f".format(best)} ms over 5 runs, ${deps.size} links, ${runs.first().second.stages.size} stages")
    }
}
