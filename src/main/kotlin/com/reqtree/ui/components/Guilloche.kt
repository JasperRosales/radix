package com.reqtree.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Guilloche: the fine interwoven line patterns printed on PSA and NBI security paper.
 * Each ring is a circle whose radius waves [lobes] times; drawing many phase-shifted
 * copies weaves them into the familiar rosette.
 */
object Guilloche {
    data class Ring(val radius: Float, val amplitude: Float, val lobes: Int, val copies: Int)

    val rosetteRings = listOf(
        Ring(0.86f, 0.08f, 24, 14),
        Ring(0.62f, 0.14f, 14, 16),
        Ring(0.36f, 0.12f, 9, 12),
    )

    fun rosette(center: Offset, radius: Float, rings: List<Ring> = rosetteRings, steps: Int = 720): List<Path> =
        rings.flatMap { ring ->
            (0 until ring.copies).map { c ->
                val phase = 2 * PI * c / ring.copies
                Path().apply {
                    for (i in 0..steps) {
                        val t = 2 * PI * i / steps
                        val r = radius * (ring.radius + ring.amplitude * sin(ring.lobes * t + phase))
                        val x = center.x + (r * cos(t)).toFloat()
                        val y = center.y + (r * sin(t)).toFloat()
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
            }
        }

    /** Horizontal woven bands, for headers and the tree canvas background. */
    fun waves(size: Size, lines: Int, amplitude: Float, wavelength: Float, top: Float = 0f, spacing: Float = 3.2f): List<Path> =
        (0 until lines).map { i ->
            Path().apply {
                val y0 = top + i * spacing
                val phase = i * 0.42
                var x = 0f
                moveTo(0f, y0 + (amplitude * sin(phase)).toFloat())
                while (x <= size.width) {
                    x += 6f
                    lineTo(x, y0 + (amplitude * sin(2 * PI * x / wavelength + phase)).toFloat())
                }
            }
        }
}

/** A guilloche rosette that draws itself on as [progress] goes from 0 to 1. */
@Composable
fun GuillocheRosette(color: Color, modifier: Modifier = Modifier, progress: Float = 1f, rotation: Float = 0f) =
    GuillocheRosette(color, modifier, { progress }, rotation)

/** Lambda form: reading [progress] only redraws, so an animation driving it costs no recomposition. */
@Composable
fun GuillocheRosette(color: Color, modifier: Modifier = Modifier, progress: () -> Float, rotation: Float = 0f) {
    val measure = remember { PathMeasure() }
    val segment = remember { Path() }
    Spacer(
        modifier.drawWithCache {
            // Thousands of points: build them once per size, not every frame.
            val paths = Guilloche.rosette(Offset(size.width / 2, size.height / 2), size.minDimension / 2)
            val stroke = Stroke(width = 0.7f)
            onDrawBehind {
                val p = progress()
                rotateAround(rotation) {
                    paths.forEachIndexed { i, path ->
                        val alpha = if (i % 3 == 0) 0.55f else 0.32f
                        if (p >= 1f) {
                            drawPath(path, color.copy(alpha = alpha), style = stroke)
                        } else if (p > 0f) {
                            measure.setPath(path, false)
                            segment.reset()
                            measure.getSegment(0f, measure.length * p, segment, true)
                            drawPath(segment, color.copy(alpha = alpha), style = stroke)
                        }
                    }
                }
            }
        },
    )
}

private fun DrawScope.rotateAround(degrees: Float, block: DrawScope.() -> Unit) {
    if (degrees == 0f) block() else rotate(degrees, center) { block() }
}

/** Fills the background with faint woven bands, like security paper. */
fun Modifier.guillocheWaves(
    color: Color, lines: Int = 26, amplitude: Float = 7f, wavelength: Float = 180f, top: Float = 0f, spacing: Float = 3.2f,
): Modifier =
    drawWithCache {
        val paths = Guilloche.waves(size, lines, amplitude, wavelength, top, spacing)
        val stroke = Stroke(0.6f)
        onDrawBehind { paths.forEach { drawPath(it, color, style = stroke) } }
    }
