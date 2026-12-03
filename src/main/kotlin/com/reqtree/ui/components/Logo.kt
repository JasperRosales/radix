package com.reqtree.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * The mark: a dependency tree that grows upward from the application (root) through
 * prerequisites to the first documents to secure (leaves). Shared with the icon generator.
 */
object LogoGeometry {
    enum class Role { ROOT, BRANCH, LEAF, BUD }
    data class Node(val x: Float, val y: Float, val r: Float, val role: Role)

    val nodes = listOf(
        Node(0.50f, 0.79f, 0.085f, Role.ROOT),
        Node(0.30f, 0.52f, 0.064f, Role.BRANCH),
        Node(0.70f, 0.52f, 0.064f, Role.BRANCH),
        Node(0.17f, 0.25f, 0.054f, Role.LEAF),
        Node(0.42f, 0.22f, 0.054f, Role.LEAF),
        Node(0.80f, 0.25f, 0.054f, Role.BUD),
    )
    /** child -> parent (prerequisite -> what it unlocks) */
    val edges = listOf(1 to 0, 2 to 0, 3 to 1, 4 to 1, 5 to 2)
    const val CORNER = 0.24f
    const val EDGE_WIDTH = 0.034f

    val tile = Color(0xFF13233A)
    val stem = Color(0xFFEDF2EF)
    fun color(role: Role): Color = when (role) {
        Role.ROOT -> Color(0xFFEDF2EF)
        Role.BRANCH -> Color(0xFF5BBFB2)
        Role.LEAF -> Color(0xFF5CC283)
        Role.BUD -> Color(0xFFD9AE72)
    }

    /** The curve from a child node to its parent, in unit coordinates scaled by [s]. */
    fun edgePath(child: Node, parent: Node, s: Float, ox: Float = 0f, oy: Float = 0f): Path = Path().apply {
        val sx = ox + child.x * s; val sy = oy + child.y * s
        val ex = ox + parent.x * s; val ey = oy + parent.y * s
        moveTo(sx, sy)
        val midY = (sy + ey) / 2
        cubicTo(sx, midY, ex, midY, ex, ey)
    }
}

@Composable
fun LogoMark(size: Int, modifier: Modifier = Modifier, withTile: Boolean = true) {
    Canvas(modifier.size(size.dp)) {
        val s = this.size.minDimension
        if (withTile) drawRoundRect(LogoGeometry.tile, cornerRadius = CornerRadius(s * LogoGeometry.CORNER))
        val stroke = Stroke(width = s * LogoGeometry.EDGE_WIDTH, cap = StrokeCap.Round)
        LogoGeometry.edges.forEach { (c, p) ->
            drawPath(LogoGeometry.edgePath(LogoGeometry.nodes[c], LogoGeometry.nodes[p], s), LogoGeometry.stem.copy(alpha = 0.7f), style = stroke)
        }
        LogoGeometry.nodes.forEach { n ->
            drawCircle(LogoGeometry.color(n.role), n.r * s, Offset(n.x * s, n.y * s))
        }
    }
}
