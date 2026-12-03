package com.reqtree.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.reqtree.ui.theme.Motion
import com.reqtree.ui.theme.P
import kotlinx.coroutines.launch

/**
 * The round checklist control. [filled] states fill from the centre; [ticked] draws a check mark in one
 * stroke, and the moment something becomes filled a soft ring ripples outward. Other states show [icon].
 */
@Composable
fun InkCheck(
    filled: Boolean,
    ticked: Boolean,
    color: Color,
    icon: ImageVector?,
    enabled: Boolean,
    onClick: () -> Unit,
    size: Dp = 30.dp,
) {
    val fill = remember { Animatable(if (filled) 1f else 0f) }
    val tick = remember { Animatable(if (ticked) 1f else 0f) }
    val ripple = remember { Animatable(1f) }
    var wasFilled by remember { mutableStateOf(filled) }
    LaunchedEffect(filled, ticked) {
        if (filled && !wasFilled) launch { ripple.snapTo(0f); ripple.animateTo(1f, tween(760, easing = Motion.Glide)) }
        wasFilled = filled
        launch { fill.animateTo(if (filled) 1f else 0f, if (filled) Motion.glide(460) else Motion.exit(200)) }
        tick.animateTo(if (ticked) 1f else 0f, if (ticked) tween(420, 170, Motion.Silk) else Motion.exit(140))
    }
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val grow by animateFloatAsState(if (hovered && enabled) 1.08f else 1f, Motion.settle())
    val sheet = P.sheet
    val measure = remember { PathMeasure() }
    val piece = remember { Path() }
    Box(
        Modifier.size(size).scale(grow)
            .clickable(source, null, enabled = enabled, onClick = onClick)
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2
            val ring = ripple.value
            if (ring < 1f) drawCircle(color.copy(alpha = 0.45f * (1f - ring)), r * (1f + 0.85f * ring), style = Stroke(2.dp.toPx()))
            drawCircle(sheet, r)
            drawCircle(color, r * fill.value)
            drawCircle(color, r - 0.8.dp.toPx(), style = Stroke(1.6.dp.toPx()))
            if (tick.value > 0f) {
                val w = this.size.width
                val path = Path().apply {
                    moveTo(w * 0.29f, w * 0.52f); lineTo(w * 0.44f, w * 0.66f); lineTo(w * 0.72f, w * 0.37f)
                }
                measure.setPath(path, false)
                piece.reset()
                measure.getSegment(0f, measure.length * tick.value, piece, true)
                drawPath(piece, sheet, style = Stroke(2.3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        if (icon != null && !ticked) {
            Icon(icon, null, Modifier.size(size * 0.56f).graphicsLayer {
                val f = if (filled) fill.value else 1f
                alpha = f; scaleX = 0.6f + 0.4f * f; scaleY = 0.6f + 0.4f * f
            }, tint = if (filled) sheet else color)
        }
    }
}
