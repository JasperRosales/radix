package com.reqtree.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.reqtree.domain.engine.Progress
import com.reqtree.ui.core.animateFromZero
import com.reqtree.ui.theme.Motion
import com.reqtree.ui.theme.P
import com.reqtree.ui.theme.Type

/** Done (green) and waiting-for-a-check (violet) arcs, with the percentage counting up in the middle. */
@Composable
fun ProgressRing(progress: Progress, modifier: Modifier = Modifier, size: Dp = 132.dp, stroke: Dp = 11.dp, caption: String = "done") {
    val total = progress.total.coerceAtLeast(1).toFloat()
    // Both arcs sweep in from the top when the ring appears; the number counts up with them.
    val done = animateFromZero(progress.completed / total, 1300, 150)
    val verify = animateFromZero(progress.needsVerification / total, 1300, 350)
    val shown = animateFromZero(progress.percent.toFloat(), 1300, 150).toInt()
    val track = P.tint
    val doneColor = P.done
    val verifyColor = P.verify
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = stroke.toPx()
            val inset = w / 2
            val arcSize = Size(this.size.width - w, this.size.height - w)
            val topLeft = Offset(inset, inset)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(w))
            if (verify > 0.001f) drawArc(verifyColor, -90f + done * 360f, verify * 360f, false, topLeft, arcSize, style = Stroke(w, cap = StrokeCap.Round))
            if (done > 0.001f) drawArc(doneColor, -90f, done * 360f, false, topLeft, arcSize, style = Stroke(w, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val big = size.value * 0.27f
            Text("$shown%", style = Type.Figure.copy(fontSize = big.sp, lineHeight = (big * 1.05f).sp), color = P.ink)
            Text(caption, style = Type.Tiny, color = P.muted)
        }
    }
}

/** A thin bar split into done, to-verify, ready and blocked shares. */
@Composable
fun StackedBar(progress: Progress, modifier: Modifier = Modifier, height: Dp = 8.dp) {
    val total = progress.total.coerceAtLeast(1).toFloat()
    val parts = listOf(
        progress.completed to P.done,
        progress.needsVerification to P.verify,
        progress.pending to P.pending,
        progress.blocked + progress.deadEnds to P.blocked,
    )
    val animated = parts.mapIndexed { i, (n, _) -> animateFromZero(n / total, 1000, 120 + i * 90) }
    val track = P.tint
    Canvas(modifier.fillMaxWidth().height(height)) {
        val r = CornerRadius(this.size.height / 2)
        drawRoundRect(track, cornerRadius = r)
        var x = 0f
        animated.forEachIndexed { i, f ->
            val w = f * this.size.width
            if (w > 0.5f) {
                drawRoundRect(parts[i].second, Offset(x, 0f), Size(w, this.size.height), r)
                x += w
            }
        }
    }
}

@Composable
fun BigFigure(value: Int, label: String, modifier: Modifier = Modifier, style: TextStyle = Type.Figure) {
    val shown = animateFromZero(value.toFloat(), 1400, 100).toInt()
    Column(modifier) {
        Text(shown.toString(), style = style, color = P.ink)
        Text(label, style = Type.Small, color = P.muted)
    }
}
