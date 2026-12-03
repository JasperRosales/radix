package com.reqtree.ui.tree

import com.reqtree.domain.engine.Analysis
import com.reqtree.domain.engine.EdgeKind
import com.reqtree.domain.engine.GraphAlgorithms

/** Where each node sits, in dp. The application itself has id [TreeLayout.APP]. */
data class TreeLayoutResult(
    val positions: Map<Long, Pair<Float, Float>>,
    val width: Float,
    val height: Float,
    val visible: Set<Long>,
    /** How many nodes each collapsed node is hiding. */
    val hidden: Map<Long, Int>,
    val columns: Int,
    val columnOf: Map<Long, Int>,
)

/**
 * A layered (Sugiyama-style) layout that reads left to right: the first documents to secure
 * on the left, the application on the far right. Columns come from longest-path layering;
 * rows are ordered with the barycenter heuristic to keep lines from crossing.
 */
object TreeLayout {
    const val APP = -1L
    const val NODE_W = 230f
    const val NODE_H = 100f
    const val APP_W = 250f
    const val APP_H = 120f
    const val GAP_X = 96f
    const val GAP_Y = 26f
    const val PAD = 48f

    /** Upstream neighbours: what feeds into [n] (prerequisites and alternatives). */
    fun upstream(analysis: Analysis, n: Long): List<Long> =
        if (n == APP) analysis.targets.filter { it in analysis.nodes }
        else analysis.edges.filter { it.to == n }.map { it.from }.distinct()

    fun layout(analysis: Analysis, collapsed: Set<Long>): TreeLayoutResult {
        // 1. What is visible: walk upstream from the application, stopping at collapsed nodes.
        val visible = GraphAlgorithms.bfs(listOf(APP)) { n -> if (n in collapsed) emptyList() else upstream(analysis, n) }.toSet()
        val everything = GraphAlgorithms.bfs(listOf(APP)) { upstream(analysis, it) }.toSet()
        val hidden = collapsed.filter { it in visible }.associateWith { c ->
            val behind = GraphAlgorithms.bfs(listOf(c)) { upstream(analysis, it) }.toSet() - c
            behind.count { it !in visible }
        }.filterValues { it > 0 }

        // 2. Downstream edges among visible nodes (from -> to means "feeds into").
        val down = HashMap<Long, MutableList<Long>>()
        val up = HashMap<Long, MutableList<Long>>()
        fun link(from: Long, to: Long) {
            if (from !in visible || to !in visible) return
            if (down[from]?.contains(to) == true) return
            down.getOrPut(from) { mutableListOf() } += to
            up.getOrPut(to) { mutableListOf() } += from
        }
        analysis.edges.forEach { e -> if (e.to !in collapsed) link(e.from, e.to) }
        analysis.targets.forEach { link(it, APP) }

        // 3. Column = longest path to the application, counted backwards, so the app is last.
        val distance = HashMap<Long, Int>()
        val visiting = HashSet<Long>()
        fun dist(n: Long): Int {
            distance[n]?.let { return it }
            if (n == APP) return 0
            if (!visiting.add(n)) return 1 // cycle guard
            val d = (down[n].orEmpty().maxOfOrNull { dist(it) } ?: 0) + 1
            visiting.remove(n)
            distance[n] = d
            return d
        }
        visible.forEach { dist(it) }
        val maxDist = distance.values.maxOrNull() ?: 0
        val columnOf = visible.associateWith { maxDist - (distance[it] ?: 0) }
        val columns = (0..maxDist).map { c -> visible.filter { columnOf[it] == c }.toMutableList() }

        // 4. Order rows: start from the engine's sequence, then barycenter sweeps.
        val seq = analysis.sequence.withIndex().associate { it.value to it.index }
        columns.forEach { col -> col.sortWith(compareBy({ seq[it] ?: Int.MAX_VALUE }, { it })) }
        repeat(3) {
            for (c in columns.size - 2 downTo 0) reorder(columns[c], columns[c + 1], down)
            for (c in 1 until columns.size) reorder(columns[c], columns[c - 1], up)
        }

        // 5. Coordinates. Each column is centred vertically against the tallest one.
        val heights = columns.map { col -> col.sumOf { (h(it) + GAP_Y).toDouble() }.toFloat() - GAP_Y }
        val tallest = heights.maxOrNull() ?: 0f
        val positions = HashMap<Long, Pair<Float, Float>>()
        var x = PAD
        columns.forEachIndexed { c, col ->
            var y = PAD + (tallest - heights[c]) / 2
            col.forEach { n ->
                positions[n] = x to y
                y += h(n) + GAP_Y
            }
            x += (col.maxOfOrNull { w(it) } ?: NODE_W) + GAP_X
        }
        val width = x - GAP_X + PAD
        return TreeLayoutResult(positions, width, tallest + PAD * 2, visible, hidden, columns.size, columnOf)
    }

    private fun reorder(column: MutableList<Long>, neighbours: List<Long>, edges: Map<Long, List<Long>>) {
        val index = neighbours.withIndex().associate { it.value to it.index }
        val original = column.withIndex().associate { it.value to it.index }
        column.sortWith(compareBy { n ->
            val linked = edges[n].orEmpty().mapNotNull { index[it] }
            if (linked.isEmpty()) original.getValue(n).toDouble() else linked.average()
        })
    }

    fun w(n: Long) = if (n == APP) APP_W else NODE_W
    fun h(n: Long) = if (n == APP) APP_H else NODE_H

    /** True when an edge of this kind exists between the two nodes. */
    fun isAlternative(analysis: Analysis, from: Long, to: Long) =
        analysis.edges.any { it.from == from && it.to == to && it.kind == EdgeKind.ALTERNATIVE }
}
