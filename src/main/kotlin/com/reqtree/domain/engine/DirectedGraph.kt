package com.reqtree.domain.engine

import com.reqtree.domain.model.Dependency

/**
 * A directed graph of requirement ids. An edge from A to B means
 * "A must be ready before B" (A is a prerequisite of B).
 * Insertion order is kept so results are stable from run to run.
 */
class DirectedGraph {
    private val outgoing = LinkedHashMap<Long, LinkedHashSet<Long>>()
    private val incoming = LinkedHashMap<Long, LinkedHashSet<Long>>()

    val nodes: Set<Long> get() = outgoing.keys
    val edgeCount: Int get() = outgoing.values.sumOf { it.size }

    fun addNode(node: Long): DirectedGraph {
        outgoing.getOrPut(node) { LinkedHashSet() }
        incoming.getOrPut(node) { LinkedHashSet() }
        return this
    }

    fun addEdge(from: Long, to: Long): DirectedGraph {
        addNode(from); addNode(to)
        outgoing.getValue(from).add(to)
        incoming.getValue(to).add(from)
        return this
    }

    operator fun contains(node: Long) = node in outgoing

    /** Requirements that wait for [node]. */
    fun successors(node: Long): Set<Long> = outgoing[node].orEmpty()

    /** Prerequisites of [node]. */
    fun predecessors(node: Long): Set<Long> = incoming[node].orEmpty()

    fun hasEdge(from: Long, to: Long) = outgoing[from]?.contains(to) == true

    fun copy(): DirectedGraph = DirectedGraph().also { g ->
        nodes.forEach { g.addNode(it) }
        outgoing.forEach { (from, tos) -> tos.forEach { g.addEdge(from, it) } }
    }

    /** The same graph limited to [keep]. */
    fun subgraph(keep: Set<Long>): DirectedGraph = DirectedGraph().also { g ->
        nodes.filter { it in keep }.forEach { g.addNode(it) }
        outgoing.forEach { (from, tos) -> if (from in keep) tos.filter { it in keep }.forEach { g.addEdge(from, it) } }
    }

    companion object {
        fun of(dependencies: Iterable<Dependency>): DirectedGraph = DirectedGraph().also { g ->
            dependencies.forEach { g.addEdge(it.prerequisiteId, it.requirementId) }
        }
    }
}
