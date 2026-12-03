package com.reqtree.ui.tree

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.reqtree.domain.engine.Analysis
import com.reqtree.domain.engine.GraphAlgorithms
import com.reqtree.domain.engine.NodeStatus
import com.reqtree.domain.model.Agency
import com.reqtree.ui.components.guillocheWaves
import com.reqtree.ui.theme.Motion
import com.reqtree.ui.theme.P
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Pan and zoom for the tree; kept outside so controls can change it. */
class TreeViewport {
    var scale by mutableStateOf(1f)
    var pan by mutableStateOf(Offset.Zero)
    var fitted by mutableStateOf(false)
    /** False on first open: start at a readable size with the application in view. */
    var wholeTree by mutableStateOf(false)
    /** Asks the canvas to fit everything on screen at its next layout. */
    fun refit() { wholeTree = true; fitted = false }
    fun zoom(factor: Float, focus: Offset) {
        val next = (scale * factor).coerceIn(0.35f, 1.8f)
        pan = focus - (focus - pan) * (next / scale)
        scale = next
    }
}

/**
 * The interactive requirement tree. On first show it grows from the application outward,
 * the way the engine explores prerequisites; afterwards nodes glide to new places when
 * branches are collapsed or expanded.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun RequirementTreeCanvas(
    analysis: Analysis,
    serviceName: String,
    agency: Agency,
    selected: Long?,
    onSelect: (Long?) -> Unit,
    viewport: TreeViewport,
    modifier: Modifier = Modifier,
) {
    var collapsed by remember { mutableStateOf(setOf<Long>()) }
    var hovered by remember { mutableStateOf<Long?>(null) }
    val layout = remember(analysis, collapsed) { TreeLayout.layout(analysis, collapsed) }
    val density = LocalDensity.current.density

    // Animated positions, one per node. New nodes unfold from the node they feed into.
    val positions = remember { HashMap<Long, Animatable<Offset, AnimationVector2D>>() }
    layout.positions.forEach { (id, p) ->
        positions.getOrPut(id) {
            val from = analysis.edges.firstOrNull { it.from == id && it.to in positions }?.to?.let { positions[it]?.value }
            Animatable(from ?: Offset(p.first, p.second), Offset.VectorConverter)
        }
    }
    LaunchedEffect(layout) {
        layout.positions.forEach { (id, p) -> launch { positions[id]?.animateTo(Offset(p.first, p.second), Motion.settle()) } }
    }
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, tween(1500, easing = LinearOutSlowInEasing)) }

    // The chain behind the focused node is highlighted; everything else steps back.
    val focus = hovered ?: selected
    val chain = remember(focus, analysis) {
        focus?.let { f -> GraphAlgorithms.bfs(listOf(f)) { n -> TreeLayout.upstream(analysis, n) }.toSet() } ?: emptySet()
    }

    BoxWithConstraints(
        modifier.clipToBounds().background(P.paper).guillocheWaves(P.line.copy(alpha = 0.45f), lines = 60, spacing = 9f, amplitude = 10f, wavelength = 260f)
            .pointerInput(Unit) { detectDragGestures { change, drag -> change.consume(); viewport.pan += drag } }
            .onPointerEvent(PointerEventType.Scroll) { e ->
                val ch = e.changes.first()
                viewport.zoom(if (ch.scrollDelta.y < 0) 1.1f else 1 / 1.1f, ch.position)
            },
    ) {
        val viewW = constraints.maxWidth.toFloat()
        val viewH = constraints.maxHeight.toFloat()
        if (!viewport.fitted && viewW > 0 && viewH > 0) {
            val fit = minOf(viewW / (layout.width * density), viewH / (layout.height * density), 1.1f)
            val s = if (viewport.wholeTree) fit.coerceAtLeast(0.35f) else maxOf(fit, 0.9f).coerceAtMost(1.1f)
            val w = layout.width * density * s
            val h = layout.height * density * s
            // Too wide to show whole: keep the application (right edge) in view; drag reveals the rest.
            viewport.scale = s
            viewport.pan = Offset(if (w <= viewW) (viewW - w) / 2 else viewW - w, if (h <= viewH) (viewH - h) / 2 else 0f)
            viewport.fitted = true
        }
        val reveal: (Long) -> Float = { id ->
            val col = layout.columnOf[id] ?: 0
            val order = (layout.columns - 1 - col).toFloat() / layout.columns.coerceAtLeast(1)
            ((grow.value - order * 0.75f) / 0.25f).coerceIn(0f, 1f)
        }
        Box(
            Modifier.size((layout.width).dp, (layout.height).dp).graphicsLayer {
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = viewport.scale; scaleY = viewport.scale
                translationX = viewport.pan.x; translationY = viewport.pan.y
            },
        ) {
            val colors = EdgeColors(P.done, P.faint, P.line, P.swap, P.blocked)
            Canvas(Modifier.fillMaxSize()) {
                drawEdges(analysis, layout, { id -> positions[id]?.value }, chain, focus != null, reveal, colors, density)
            }
            layout.positions.keys.forEach { id ->
                val p = positions[id]?.value
                val node = if (id == TreeLayout.APP) null else analysis.node(id)
                if (p != null && (id == TreeLayout.APP || node != null)) key(id) {
                    val r = reveal(id)
                    val place = Modifier.offset { IntOffset((p.x * density).roundToInt(), (p.y * density).roundToInt()) }
                        .graphicsLayer { alpha = r; scaleX = 0.9f + 0.1f * r; scaleY = 0.9f + 0.1f * r }
                    if (node == null) {
                        AppNodeCard(serviceName, agency, analysis.progress, place)
                    } else {
                        TreeNodeCard(
                            node = node,
                            selected = selected == id,
                            dimmed = focus != null && id !in chain,
                            nextUp = node.inPlan && node.status == NodeStatus.PENDING && grow.value >= 1f,
                            hiddenCount = layout.hidden[id],
                            canCollapse = TreeLayout.upstream(analysis, id).isNotEmpty(),
                            collapsed = id in collapsed,
                            onToggle = { collapsed = if (id in collapsed) collapsed - id else collapsed + id },
                            onClick = { onSelect(if (selected == id) null else id) },
                            onHover = { inside -> hovered = if (inside) id else if (hovered == id) null else hovered },
                            modifier = place,
                        )
                    }
                }
            }
        }
    }
}
