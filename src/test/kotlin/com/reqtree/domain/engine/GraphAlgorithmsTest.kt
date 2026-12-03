package com.reqtree.domain.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GraphAlgorithmsTest {
    // The proposal's example: B needs A, C needs B, D stands alone.
    private val a = 1L; private val b = 2L; private val c = 3L; private val d = 4L
    private fun example() = DirectedGraph().addEdge(a, b).addEdge(b, c).addNode(d)

    @Test fun `layers put independent documents first`() {
        val layering = GraphAlgorithms.layers(example())
        assertEquals(listOf(listOf(a, d), listOf(b), listOf(c)), layering.layers)
        assertTrue(layering.leftover.isEmpty())
    }

    @Test fun `topological order respects every edge`() {
        val g = example().addEdge(a, c).addEdge(d, c)
        val order = assertNotNull(GraphAlgorithms.topologicalOrder(g))
        listOf(a to b, b to c, a to c, d to c).forEach { (x, y) -> assertTrue(order.indexOf(x) < order.indexOf(y)) }
    }

    @Test fun `acyclic graph has no cycle`() = assertNull(GraphAlgorithms.findCycle(example()))

    @Test fun `dfs finds a cycle as a closed path`() {
        val g = example().addEdge(c, a)
        val cycle = assertNotNull(GraphAlgorithms.findCycle(g))
        assertEquals(cycle.first(), cycle.last())
        assertEquals(setOf(a, b, c), cycle.toSet())
        assertNull(GraphAlgorithms.topologicalOrder(g))
        assertEquals(setOf(a, b, c), GraphAlgorithms.layers(g).leftover.toSet())
    }

    @Test fun `adding an edge that closes a loop is detected before it happens`() {
        val g = example()
        assertEquals(listOf(a, b, c, a), GraphAlgorithms.wouldCreateCycle(g, prerequisite = c, requirement = a))
        assertNull(GraphAlgorithms.wouldCreateCycle(g, prerequisite = d, requirement = c))
        assertNotNull(GraphAlgorithms.wouldCreateCycle(g, prerequisite = a, requirement = a))
    }

    @Test fun `bfs explores connected requirements`() {
        val g = example()
        assertEquals(setOf(b, c), GraphAlgorithms.dependentsOf(g, a))
        assertEquals(setOf(a, b), GraphAlgorithms.prerequisitesOf(g, c))
        assertEquals(emptySet(), GraphAlgorithms.dependentsOf(g, d))
    }

    @Test fun `shortest path follows edge direction`() {
        val g = example().addEdge(a, c)
        assertEquals(listOf(a, c), GraphAlgorithms.path(g, a, c))
        assertNull(GraphAlgorithms.path(g, c, a))
    }
}
