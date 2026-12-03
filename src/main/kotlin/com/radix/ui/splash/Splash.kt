package com.radix.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.radix.ui.components.GuillocheRosette
import com.radix.ui.components.LogoGeometry
import com.radix.ui.components.guillocheWaves
import com.radix.ui.theme.Motion
import com.radix.ui.theme.Type
import kotlinx.coroutines.flow.first

/*
 * The opening moment. One clock drives everything, in milliseconds:
 *   0    navy desk and faint wave lines
 *   150  a guilloche rosette inks itself in behind the mark, slowly turning
 *   350  the tree draws itself from the root up; each node blooms with a halo as its branch arrives
 *   1250 the name settles from wide tracking to its normal spacing
 *   1650 the line beneath it fades in
 *   2700 hand over to the app (sooner on a click, once the database is open)
 */
private const val HOLD = 2700f
private const val TOTAL = 3600f
private val Teal = Color(0xFF5BBFB2)
private val Kraft = Color(0xFFD9AE72)
private val Navy = Color(0xFF13233A)
private val Paper = Color(0xFFEDF2EF)
private val Mist = Color(0xFF9FB0C2)

/** Local progress of a phase that starts at [start] and lasts [length], shaped by [easing]. */
private fun phase(t: Float, start: Float, length: Float, easing: Easing = Motion.Glide): Float =
    easing.transform(((t - start) / length).coerceIn(0f, 1f))

/** When each part of the mark appears: edges from the root outward, nodes as their branch lands. */
private val edgeStart = mapOf(0 to 350f, 1 to 430f, 2 to 760f, 3 to 830f, 4 to 900f, 5 to 970f)
private val nodeStart = listOf(300f, 680f, 760f, 1060f, 1130f, 1200f, 1270f)

@Composable
fun Splash(ready: Boolean, onFinished: () -> Unit) {
    val clock = remember { Animatable(0f) }
    val finish by rememberUpdatedState(onFinished)
    LaunchedEffect(Unit) { clock.animateTo(TOTAL, tween(TOTAL.toInt(), easing = LinearEasing)) }
    LaunchedEffect(ready) {
        if (ready) {
            snapshotFlow { clock.value >= HOLD }.first { it }
            finish()
        }
    }
    val waiting by remember { derivedStateOf { clock.value >= TOTAL - 1f } }
    val t = { clock.value }

    Box(
        Modifier.fillMaxSize().background(Navy)
            .clickable(remember { MutableInteractionSource() }, null) { if (ready) finish() },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = phase(t(), 0f, 900f) * 0.55f }
            .guillocheWaves(Mist.copy(alpha = 0.18f), lines = 70, amplitude = 12f, wavelength = 320f, spacing = 11f))
        Canvas(Modifier.fillMaxSize()) {
            val glow = phase(t(), 200f, 1400f)
            drawRect(Brush.radialGradient(listOf(Teal.copy(alpha = 0.16f * glow), Color.Transparent), center, size.minDimension * 0.55f))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(0.dp)) {
            Box(Modifier.size(420.dp), contentAlignment = Alignment.Center) {
                GuillocheRosette(
                    Teal.copy(alpha = 0.55f),
                    Modifier.fillMaxSize().graphicsLayer {
                        alpha = phase(t(), 150f, 600f)
                        rotationZ = t() / 90f
                        val s = 0.9f + 0.1f * phase(t(), 150f, 1800f)
                        scaleX = s; scaleY = s
                    },
                    progress = { phase(t(), 150f, 1900f, Motion.Silk) },
                )
                Medallion(t, Modifier.size(214.dp))
                GrowingMark(t, Modifier.size(150.dp))
            }
            Wordmark(t)
        }
        Column(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 56.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Canvas(Modifier.width(180.dp).height(2.dp)) {
                val p = if (ready) phase(t(), 300f, HOLD - 300f, Motion.Silk) else phase(t(), 300f, TOTAL * 1.6f, Motion.Silk) * 0.85f
                drawLine(Mist.copy(alpha = 0.18f), Offset.Zero, Offset(size.width, 0f), size.height, StrokeCap.Round)
                drawLine(Kraft, Offset.Zero, Offset(size.width * p, 0f), size.height, StrokeCap.Round)
            }
            Text(
                if (waiting && !ready) "Opening your records…" else " ",
                Modifier.padding(top = 14.dp), style = Type.Small, color = Mist,
            )
        }
    }
}

/** The logo tree drawing itself: branches stroke out from the root and each node blooms with a halo. */
@Composable
private fun GrowingMark(t: () -> Float, modifier: Modifier) {
    val measure = remember { PathMeasure() }
    val piece = remember { Path() }
    Canvas(modifier) {
        val s = size.minDimension
        val now = t()
        LogoGeometry.edges.forEachIndexed { i, (child, parent) ->
            val p = phase(now, edgeStart.getValue(i), 520f, Motion.Silk)
            if (p <= 0f) return@forEachIndexed
            // Drawn from the parent (closer to the root) toward the child.
            measure.setPath(LogoGeometry.edgePath(LogoGeometry.nodes[parent], LogoGeometry.nodes[child], s), false)
            piece.reset()
            measure.getSegment(0f, measure.length * p, piece, true)
            drawPath(piece, LogoGeometry.stemBrush(child, parent, s), style = LogoGeometry.stemStroke(parent, s))
        }
        LogoGeometry.nodes.forEachIndexed { i, node ->
            val start = nodeStart[i]
            val bloom = phase(now, start, 620f, Motion.Bloom)
            if (bloom <= 0f) return@forEachIndexed
            val c = Offset(node.x * s, node.y * s)
            val halo = phase(now, start, 900f)
            drawCircle(LogoGeometry.color(node.role).copy(alpha = 0.35f * (1f - halo)), node.r * s * (1f + 1.6f * halo), c, style = Stroke(s * 0.012f))
            with(LogoGeometry) { drawNode(node, s, cutColor = Navy, grow = bloom) }
        }
        // The kraft seal closes around the root once the tree has grown.
        val seal = phase(now, nodeStart.last() + 120f, 600f)
        if (seal > 0f) with(LogoGeometry) { drawRootSeal(s, alpha = seal) }
    }
}

/** A navy disc with a fine kraft rim: the seal the mark sits on, clear of the rosette's dense centre. */
@Composable
private fun Medallion(t: () -> Float, modifier: Modifier) {
    Canvas(modifier) {
        val p = phase(t(), 180f, 800f, Motion.Bloom)
        if (p <= 0f) return@Canvas
        val r = size.minDimension / 2 * p
        drawCircle(Navy, r)
        drawCircle(Kraft.copy(alpha = 0.55f * phase(t(), 300f, 700f)), r - 4f, style = Stroke(1.2f))
        drawCircle(Kraft.copy(alpha = 0.25f * phase(t(), 400f, 700f)), r - 9f, style = Stroke(0.8f))
    }
}

@Composable
private fun Wordmark(t: () -> Float) {
    val settle by remember { derivedStateOf { phase(t(), 1250f, 1100f) } }
    Text(
        "Radix",
        Modifier.graphicsLayer { alpha = phase(t(), 1250f, 700f) },
        style = Type.Display.copy(fontSize = 54.sp, letterSpacing = (0.32f * (1f - settle)).em),
        color = Paper,
    )
    Text(
        "Philippine government requirements, traced to the root.",
        Modifier.padding(top = 12.dp).graphicsLayer {
            alpha = phase(t(), 1650f, 800f)
            translationY = (1f - phase(t(), 1650f, 900f)) * 10f
        },
        style = Type.Body.copy(fontSize = 16.sp), color = Mist,
    )
}
