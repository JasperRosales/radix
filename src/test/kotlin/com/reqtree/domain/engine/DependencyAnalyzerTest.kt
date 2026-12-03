package com.reqtree.domain.engine

import com.reqtree.domain.model.Alternative
import com.reqtree.domain.model.Applicability
import com.reqtree.domain.model.Category
import com.reqtree.domain.model.Dependency
import com.reqtree.domain.model.ItemState
import com.reqtree.domain.model.ServiceRequirement
import com.reqtree.domain.model.requirementOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DependencyAnalyzerTest {
    private val analyzer = DependencyAnalyzer()
    private val reqs = (1L..8L).associateWith { requirementOf(it, "Doc $it", "", Category.PRIMARY, null, null, null, null) }
    private fun link(id: Long, order: Int, condition: String? = null) = ServiceRequirement(
        1, reqs.getValue(id), condition?.let { Applicability.OnlyIf(it) } ?: Applicability.Always, null, order,
    )

    // C (3) needs B (2) needs A (1); D (4) is independent. The service asks for C and D.
    private val deps = listOf(Dependency(2, 1, null), Dependency(3, 2, null))
    private fun input(states: Map<Long, ItemState> = emptyMap(), alts: List<Alternative> = emptyList(), extraDeps: List<Dependency> = emptyList()) =
        AnalysisInput(1, 10, listOf(link(3, 0), link(4, 1)), reqs, deps + extraDeps, alts, states)

    @Test fun `sequence follows prerequisites and keeps independent items early`() {
        val result = analyzer.analyze(input())
        assertEquals(listOf(listOf(1L, 4L), listOf(2L), listOf(3L)), result.stages)
        assertEquals(NodeStatus.PENDING, result.node(1)?.status)
        assertEquals(NodeStatus.BLOCKED, result.node(2)?.status)
        assertEquals(listOf(1L), result.node(2)?.missing)
        assertEquals(4, result.progress.total)
        assertNull(result.cycle)
    }

    @Test fun `completing a prerequisite unblocks the next one`() {
        val result = analyzer.analyze(input(mapOf(1L to ItemState.COMPLETED)))
        assertEquals(NodeStatus.COMPLETED, result.node(1)?.status)
        assertEquals(NodeStatus.PENDING, result.node(2)?.status)
        assertEquals(NodeStatus.BLOCKED, result.node(3)?.status)
        assertEquals(setOf(2L, 4L), result.nextUp.map { it.id }.toSet())
        assertEquals(25, result.progress.percent)
    }

    @Test fun `having a document makes its own prerequisites unnecessary`() {
        val result = analyzer.analyze(input(mapOf(3L to ItemState.COMPLETED)))
        assertTrue(result.node(1)?.inPlan == false)
        assertTrue(result.node(2)?.inPlan == false)
        assertEquals(2, result.progress.total)
        assertEquals(50, result.progress.percent)
    }

    @Test fun `unavailable document switches to its alternative path`() {
        // 5 may replace 2, and 5 needs 6.
        val alt = Alternative(1, requirementId = 2, alternativeId = 5, condition = null, sourceUrl = null, verified = true, agencyId = null)
        val result = analyzer.analyze(input(mapOf(2L to ItemState.UNAVAILABLE), listOf(alt), listOf(Dependency(5, 6, null))))
        assertEquals(NodeStatus.SUBSTITUTED, result.node(2)?.status)
        assertEquals(5L, result.node(2)?.substitute)
        assertTrue(result.node(5)!!.inPlan && result.node(6)!!.inPlan)
        assertTrue(result.node(1)?.inPlan == false, "A is no longer needed once B is replaced")
        val order = result.sequence
        assertTrue(order.indexOf(6) < order.indexOf(5) && order.indexOf(5) < order.indexOf(3))
        assertTrue(result.edges.any { it.kind == EdgeKind.ALTERNATIVE && it.active && it.from == 5L })
    }

    @Test fun `a satisfied alternative covers the original`() {
        val alt = Alternative(1, 2, 5, null, null, true, null)
        val result = analyzer.analyze(input(mapOf(5L to ItemState.COMPLETED), listOf(alt)))
        assertEquals(NodeStatus.SUBSTITUTED, result.node(2)?.status)
        assertEquals(NodeStatus.PENDING, result.node(3)?.status)
    }

    @Test fun `unavailable without alternatives is a dead end`() {
        val result = analyzer.analyze(input(mapOf(1L to ItemState.UNAVAILABLE)))
        assertEquals(listOf(1L), result.deadEnds)
        assertEquals(NodeStatus.UNAVAILABLE, result.node(1)?.status)
        assertTrue(!result.progress.isReady)
    }

    @Test fun `alternatives limited to another agency are ignored`() {
        val alt = Alternative(1, 2, 5, null, null, true, agencyId = 99)
        val result = analyzer.analyze(input(mapOf(2L to ItemState.UNAVAILABLE), listOf(alt)))
        assertEquals(listOf(2L), result.deadEnds)
    }

    @Test fun `conditional requirement marked not applicable leaves the plan`() {
        val links = listOf(link(3, 0), link(4, 1, condition = "If you are married"))
        val result = analyzer.analyze(AnalysisInput(1, 10, links, reqs, deps, emptyList(), mapOf(4L to ItemState.NOT_APPLICABLE)))
        assertEquals(NodeStatus.NOT_APPLICABLE, result.node(4)?.status)
        assertEquals(3, result.progress.total)
        assertEquals(1, result.progress.notApplicable)
    }

    @Test fun `everything done means ready to apply`() {
        val done = (1L..4L).associateWith { ItemState.COMPLETED }
        val result = analyzer.analyze(input(done))
        assertTrue(result.progress.isReady)
        assertEquals(100, result.progress.percent)
    }

    @Test fun `needs verification counts as prepared but not done`() {
        // Having C (even unchecked) means A and B drop out of the plan: C and D remain.
        val states = mapOf(3L to ItemState.NEEDS_VERIFICATION, 4L to ItemState.COMPLETED)
        val p = analyzer.analyze(input(states)).progress
        assertEquals(2, p.total)
        assertEquals(50, p.percent)
        assertEquals(100, p.preparedPercent)
        assertTrue(p.isReady)
    }

    @Test fun `cycles are reported without hanging`() {
        val result = analyzer.analyze(input(extraDeps = listOf(Dependency(1, 3, null))))
        val cycle = assertNotNull(result.cycle)
        assertEquals(setOf(1L, 2L, 3L), cycle.toSet())
        assertEquals(4, result.sequence.size)
    }
}
