package com.reqtree.ui.tree

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.reqtree.domain.engine.Analysis
import com.reqtree.domain.engine.EdgeKind
import com.reqtree.domain.engine.NodeStatus

data class EdgeColors(val satisfied: Color, val waiting: Color, val unused: Color, val alternative: Color, val blocking: Color)

private val satisfiedStatuses = setOf(NodeStatus.COMPLETED, NodeStatus.NEEDS_VERIFICATION, NodeStatus.SUBSTITUTED, NodeStatus.NOT_APPLICABLE)

private val measure = PathMeasure()
private val segment = Path()

/**
 * Draws every visible link as a bezier from the right edge of the feeding node to the left
 * edge of the node it feeds. Satisfied links turn green, unused ones stay faint, accepted
 * alternatives are dashed. Links in the focused chain are drawn thicker, in red where they block.
 */
internal fun DrawScope.drawEdges(
    analysis: Analysis,
    layout: TreeLayoutResult,
    positionOf: (Long) -> Offset?,
    chain: Set<Long>,
    focusing: Boolean,
    reveal: (Long) -> Float,
    colors: EdgeColors,
    density: Float,
) {
    data class Link(val from: Long, val to: Long, val kind: EdgeKind, val active: Boolean)
    val links = buildList {
        analysis.edges.forEach { e -> if (e.from in layout.visible && e.to in layout.visible && e.to in layout.positions) add(Link(e.from, e.to, e.kind, e.active)) }
        analysis.targets.forEach { t -> if (t in layout.visible) add(Link(t, TreeLayout.APP, EdgeKind.PREREQUISITE, analysis.node(t)?.status != NodeStatus.NOT_APPLICABLE)) }
    }
    links.forEach { l ->
        if (l.to != TreeLayout.APP && l.to !in layout.visible) return@forEach
        val a = positionOf(l.from) ?: return@forEach
        val b = positionOf(l.to) ?: return@forEach
        val progress = minOf(reveal(l.from), reveal(l.to)).let { if (it <= 0f) return@forEach else it }
        val start = Offset((a.x + TreeLayout.w(l.from)) * density, (a.y + TreeLayout.h(l.from) / 2) * density)
        val end = Offset(b.x * density, (b.y + TreeLayout.h(l.to) / 2) * density)
        val dx = (end.x - start.x) * 0.5f
        val path = Path().apply { moveTo(start.x, start.y); cubicTo(start.x + dx, start.y, end.x - dx, end.y, end.x, end.y) }

        val fromStatus = analysis.node(l.from)?.status
        val satisfied = fromStatus in satisfiedStatuses
        val inChain = focusing && l.from in chain && l.to in chain
        val (color, width) = when {
            l.kind == EdgeKind.ALTERNATIVE -> colors.alternative.copy(alpha = if (l.active) 0.95f else 0.45f) to if (l.active) 2.2f else 1.4f
            inChain -> (if (satisfied) colors.satisfied else colors.blocking) to 2.8f
            satisfied && l.active -> colors.satisfied.copy(alpha = 0.85f) to 2f
            l.active -> colors.waiting.copy(alpha = 0.9f) to 1.6f
            else -> colors.unused to 1.2f
        }
        val faded = if (focusing && !inChain) color.copy(alpha = color.alpha * 0.35f) else color
        val effect = if (l.kind == EdgeKind.ALTERNATIVE) PathEffect.dashPathEffect(floatArrayOf(9f, 7f)) else null
        val stroke = Stroke(width * density, cap = StrokeCap.Round, pathEffect = effect)
        if (progress >= 1f) {
            drawPath(path, faded, style = stroke)
            drawCircle(faded, 3.2f * density, end)
        } else {
            // While the tree grows, each link draws from the node it feeds back to its source.
            val reversed = Path().apply { moveTo(end.x, end.y); cubicTo(end.x - dx, end.y, start.x + dx, start.y, start.x, start.y) }
            measure.setPath(reversed, false)
            segment.reset()
            measure.getSegment(0f, measure.length * progress, segment, true)
            drawPath(segment, faded, style = stroke)
        }
    }
}
