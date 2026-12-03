package com.reqtree.domain.engine

/** Result of Kahn's algorithm: nodes grouped into layers, plus whatever a cycle left behind. */
data class Layering(val layers: List<List<Long>>, val leftover: List<Long>) {
    val hasCycle get() = leftover.isNotEmpty()
}

object GraphAlgorithms {

    /** Breadth-first search from [starts]; returns every node reached, in visiting order. */
    fun <T> bfs(starts: Iterable<T>, next: (T) -> Iterable<T>): List<T> {
        val seen = LinkedHashSet<T>()
        val queue = ArrayDeque<T>()
        starts.forEach { if (seen.add(it)) queue.addLast(it) }
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            next(node).forEach { if (seen.add(it)) queue.addLast(it) }
        }
        return seen.toList()
    }

    /**
     * Kahn's topological sort, layer by layer. Layer 0 holds nodes with no prerequisites;
     * every later node sits one layer after its latest prerequisite. Nodes inside a cycle
     * never reach in-degree zero and are returned in [Layering.leftover].
     */
    fun layers(graph: DirectedGraph, order: Comparator<Long> = naturalOrder()): Layering {
        val inDegree = graph.nodes.associateWith { graph.predecessors(it).size }.toMutableMap()
        var current = graph.nodes.filter { inDegree.getValue(it) == 0 }.sortedWith(order)
        val result = mutableListOf<List<Long>>()
        val placed = HashSet<Long>()
        while (current.isNotEmpty()) {
            result += current
            placed += current
            val next = LinkedHashSet<Long>()
            current.forEach { node ->
                graph.successors(node).forEach { succ ->
                    val d = inDegree.getValue(succ) - 1
                    inDegree[succ] = d
                    if (d == 0) next += succ
                }
            }
            current = next.sortedWith(order)
        }
        return Layering(result, graph.nodes.filter { it !in placed })
    }

    /** A valid preparation order, or null when the graph has a cycle. */
    fun topologicalOrder(graph: DirectedGraph): List<Long>? =
        layers(graph).takeIf { !it.hasCycle }?.layers?.flatten()

    /**
     * Depth-first search with three colours. Returns one cycle as a closed path
     * (first node repeated at the end), or null when the graph is acyclic.
     */
    fun findCycle(graph: DirectedGraph): List<Long>? {
        val colour = HashMap<Long, Int>() // 0 white, 1 grey (on the stack), 2 black
        val parent = HashMap<Long, Long>()
        for (root in graph.nodes) {
            if (colour[root] != null) continue
            // Iterative DFS so deep graphs cannot overflow the stack.
            val stack = ArrayDeque<Pair<Long, Iterator<Long>>>()
            colour[root] = 1
            stack.addLast(root to graph.successors(root).iterator())
            while (stack.isNotEmpty()) {
                val (node, it) = stack.last()
                if (!it.hasNext()) { colour[node] = 2; stack.removeLast(); continue }
                val next = it.next()
                when (colour[next]) {
                    null -> { colour[next] = 1; parent[next] = node; stack.addLast(next to graph.successors(next).iterator()) }
                    1 -> return buildCycle(parent, from = node, to = next)
                    else -> Unit
                }
            }
        }
        return null
    }

    private fun buildCycle(parent: Map<Long, Long>, from: Long, to: Long): List<Long> {
        val path = mutableListOf(from)
        var cur = from
        while (cur != to) { cur = parent.getValue(cur); path += cur }
        path.reverse()
        return path + to
    }

    /** Shortest path from [from] to [to] following edges, or null. */
    fun path(graph: DirectedGraph, from: Long, to: Long): List<Long>? {
        if (from == to) return listOf(from)
        val parent = HashMap<Long, Long>()
        val queue = ArrayDeque(listOf(from))
        val seen = hashSetOf(from)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            for (next in graph.successors(node)) {
                if (!seen.add(next)) continue
                parent[next] = node
                if (next == to) {
                    val path = mutableListOf(to)
                    var cur = to
                    while (cur != from) { cur = parent.getValue(cur); path += cur }
                    return path.reversed()
                }
                queue.addLast(next)
            }
        }
        return null
    }

    /**
     * Would making [prerequisite] a prerequisite of [requirement] close a loop?
     * It would if [requirement] already leads to [prerequisite]. Returns the loop it would create.
     */
    fun wouldCreateCycle(graph: DirectedGraph, prerequisite: Long, requirement: Long): List<Long>? {
        if (prerequisite == requirement) return listOf(requirement, requirement)
        if (prerequisite !in graph || requirement !in graph) return null
        val existing = path(graph, requirement, prerequisite) ?: return null
        return existing + requirement
    }

    /** Everything that (directly or indirectly) depends on [node]. */
    fun dependentsOf(graph: DirectedGraph, node: Long): Set<Long> =
        bfs(listOf(node)) { graph.successors(it) }.drop(1).toSet()

    /** Everything [node] needs, directly or indirectly. */
    fun prerequisitesOf(graph: DirectedGraph, node: Long): Set<Long> =
        bfs(listOf(node)) { graph.predecessors(it) }.drop(1).toSet()
}
