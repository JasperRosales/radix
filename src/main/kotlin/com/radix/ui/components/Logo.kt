package com.radix.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The mark: a dependency tree that grows upward from the application (the root, sealed in kraft)
 * through prerequisites to the first documents to secure (the leaves), over growth rings that
 * spread from the root like the guilloche on security paper. Shared with the icon generator.
 */
object LogoGeometry {
    enum class Role { ROOT, BRANCH, LEAF, BUD }
    data class Node(val x: Float, val y: Float, val r: Float, val role: Role)

    val nodes = listOf(
        Node(0.50f, 0.735f, 0.088f, Role.ROOT),
        Node(0.315f, 0.495f, 0.062f, Role.BRANCH),
        Node(0.685f, 0.495f, 0.062f, Role.BRANCH),
        Node(0.185f, 0.255f, 0.052f, Role.LEAF),
        Node(0.405f, 0.215f, 0.052f, Role.LEAF),
        Node(0.595f, 0.215f, 0.052f, Role.LEAF),
        Node(0.815f, 0.255f, 0.052f, Role.BUD),
    )
    /** child -> parent (prerequisite -> what it unlocks) */
    val edges = listOf(1 to 0, 2 to 0, 3 to 1, 4 to 1, 5 to 2, 6 to 2)
    const val CORNER = 0.235f
    const val EDGE_WIDTH = 0.034f

    val tile = Color(0xFF13233A)
    val tileTop = Color(0xFF1D3A5C)
    val tileBottom = Color(0xFF0B1626)
    val stem = Color(0xFFEDF2EF)
    val kraft = Color(0xFFD9AE72)
    private val glow = Color(0xFF5BBFB2)

    fun color(role: Role): Color = when (role) {
        Role.ROOT -> Color(0xFFF4F7F5)
        Role.BRANCH -> Color(0xFF5BBFB2)
        Role.LEAF -> Color(0xFF66CB8C)
        Role.BUD -> Color(0xFFE0B676)
    }

    /** The curve from a child node to its parent, in unit coordinates scaled by [s]. */
    fun edgePath(child: Node, parent: Node, s: Float, ox: Float = 0f, oy: Float = 0f): Path = Path().apply {
        val sx = ox + child.x * s; val sy = oy + child.y * s
        val ex = ox + parent.x * s; val ey = oy + parent.y * s
        moveTo(sx, sy)
        val midY = (sy + ey) / 2
        cubicTo(sx, midY, ex, midY, ex, ey)
    }

    /**
     * Draws the full mark in an [s]-pixel square. Below about 48 px the fine detail (rings, glows,
     * highlights) would only blur, so small sizes get a flat, bolder version that still reads.
     */
    fun DrawScope.drawLogo(s: Float, withTile: Boolean = true) {
        val detailed = s >= 48f
        if (withTile) drawTile(s, detailed, Offset(nodes[0].x * s, nodes[0].y * s))
        edges.forEach { (ci, pi) -> drawPath(edgePath(nodes[ci], nodes[pi], s), stemBrush(ci, pi, s), style = stemStroke(pi, s, detailed)) }
        nodes.forEach { n -> drawNode(n, s, detailed, cutColor = if (withTile) tile else null) }
        drawRootSeal(s, detailed)
    }

    /** Branches shade from the parent's colour into the child's. */
    fun stemBrush(child: Int, parent: Int, s: Float): Brush {
        val c = nodes[child]; val p = nodes[parent]
        return Brush.linearGradient(listOf(color(p.role).copy(alpha = 0.92f), color(c.role).copy(alpha = 0.92f)),
            Offset(p.x * s, p.y * s), Offset(c.x * s, c.y * s))
    }

    /** Thicker near the root; bolder at small sizes so the branches survive downscaling. */
    fun stemStroke(parent: Int, s: Float, detailed: Boolean = true) =
        Stroke(s * (if (nodes[parent].role == Role.ROOT) 0.046f else 0.034f) * (if (detailed) 1f else 1.45f), cap = StrokeCap.Round)

    /** One node: a soft glow, a hairline cut that lifts it off the branches, and a lit sphere. [grow] scales it in. */
    fun DrawScope.drawNode(n: Node, s: Float, detailed: Boolean = true, cutColor: Color? = tile, grow: Float = 1f) {
        val c = Offset(n.x * s, n.y * s)
        val r = n.r * s * (if (detailed) 1f else 1.12f) * grow
        if (r <= 0f) return
        val base = color(n.role)
        if (detailed) drawCircle(Brush.radialGradient(listOf(base.copy(alpha = 0.34f), Color.Transparent), c, r * 2.3f), r * 2.3f, c)
        cutColor?.let { drawCircle(it, r + s * (if (detailed) 0.009f else 0.012f), c) }
        if (detailed) {
            drawCircle(Brush.radialGradient(listOf(lerp(base, Color.White, 0.32f), base, lerp(base, Color.Black, 0.10f)),
                c + Offset(-r * 0.38f, -r * 0.42f), r * 1.55f), r, c)
        } else drawCircle(base, r, c)
    }

    /** The root is the application itself: a paper disc sealed with a double kraft rim. */
    fun DrawScope.drawRootSeal(s: Float, detailed: Boolean = true, alpha: Float = 1f) {
        val root = nodes[0]
        val at = Offset(root.x * s, root.y * s)
        val rr = root.r * s
        drawCircle(kraft.copy(alpha = alpha), rr + s * 0.03f, at, style = Stroke(s * (if (detailed) 0.012f else 0.022f)))
        if (detailed) drawCircle(kraft.copy(alpha = 0.45f * alpha), rr + s * 0.056f, at, style = Stroke(s * 0.005f))
    }

    private fun DrawScope.drawTile(s: Float, detailed: Boolean, rootAt: Offset) {
        val shape = RoundRect(0f, 0f, s, s, CornerRadius(s * CORNER))
        drawRoundRect(Brush.linearGradient(listOf(tileTop, tile, tileBottom), Offset(s * 0.2f, 0f), Offset(s * 0.8f, s)),
            cornerRadius = CornerRadius(s * CORNER))
        if (!detailed) return
        clipPath(Path().apply { addRoundRect(shape) }) {
            // Growth rings: fine wavy circles around the root, fading outward.
            for (i in 1..9) {
                val radius = s * (0.14f + i * 0.08f)
                val ring = Path()
                val steps = 360
                for (k in 0..steps) {
                    val a = (k.toFloat() / steps) * 2f * PI.toFloat()
                    val wave = s * 0.0032f * sin(a * (24 + 4 * i) + i * 0.9f)
                    val p = Offset(rootAt.x + (radius + wave) * cos(a), rootAt.y + (radius + wave) * sin(a))
                    if (k == 0) ring.moveTo(p.x, p.y) else ring.lineTo(p.x, p.y)
                }
                drawPath(ring, glow.copy(alpha = 0.13f * (1f - i / 11f)), style = Stroke(s * 0.0035f))
            }
            drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = 0.30f), Color.Transparent), Offset(s * 0.5f, s * 0.5f), s * 0.55f),
                s * 0.55f, Offset(s * 0.5f, s * 0.5f))
        }
        // A hairline highlight along the top edge, as if the tile were lit from above.
        drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.Transparent), 0f, s * 0.5f),
            topLeft = Offset(s * 0.006f, s * 0.006f), size = Size(s * 0.988f, s * 0.988f),
            cornerRadius = CornerRadius(s * CORNER * 0.98f), style = Stroke(s * 0.008f))
    }
}

@Composable
fun LogoMark(size: Int, modifier: Modifier = Modifier, withTile: Boolean = true) {
    Canvas(modifier.size(size.dp)) {
        with(LogoGeometry) { drawLogo(this@Canvas.size.minDimension, withTile) }
    }
}
