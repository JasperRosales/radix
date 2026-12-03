package com.reqtree.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.reqtree.service.DayCount
import com.reqtree.ui.core.Format
import com.reqtree.ui.core.animateFromZero
import com.reqtree.ui.theme.Motion
import com.reqtree.ui.theme.P
import com.reqtree.ui.theme.Type

/** Bars whose rounded end is the data end; the flat end sits on the baseline. */
private fun barPath(left: Float, top: Float, width: Float, height: Float, r: Float, horizontal: Boolean): Path = Path().apply {
    val rr = minOf(r, if (horizontal) width / 2 else height / 2, if (horizontal) height / 2 else width / 2)
    if (horizontal) {
        moveTo(left, top); lineTo(left + width - rr, top)
        quadraticTo(left + width, top, left + width, top + rr)
        lineTo(left + width, top + height - rr)
        quadraticTo(left + width, top + height, left + width - rr, top + height)
        lineTo(left, top + height); close()
    } else {
        moveTo(left, top + height); lineTo(left, top + rr)
        quadraticTo(left, top, left + rr, top)
        lineTo(left + width - rr, top)
        quadraticTo(left + width, top, left + width, top + rr)
        lineTo(left + width, top + height); close()
    }
}

/** A ranked list with one bar per row. One series, so one hue and no legend; values are labelled. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun BarList(rows: List<Pair<String, Int>>, unit: String, modifier: Modifier = Modifier, color: Color = P.guilloche, onClick: ((Int) -> Unit)? = null) {
    val max = rows.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEachIndexed { i, (label, value) ->
            var hover by remember { mutableStateOf(false) }
            val f = animateFromZero(value / max.toFloat(), 1100, 120 + i * 70)
            Row(
                Modifier.fillMaxWidth().onPointerEvent(PointerEventType.Enter) { hover = true }.onPointerEvent(PointerEventType.Exit) { hover = false }
                    .then(if (onClick != null) Modifier.androidxClickable { onClick(i) } else Modifier),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(label, Modifier.width(190.dp), style = Type.Small, color = if (hover) P.ink else P.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val track = P.tint
                Canvas(Modifier.weight(1f).height(14.dp)) {
                    drawRoundRect(track.copy(alpha = if (hover) 1f else 0.5f), cornerRadius = CornerRadius(4.dp.toPx()))
                    if (f > 0f) drawPath(barPath(0f, 0f, size.width * f, size.height, 4.dp.toPx(), true), if (hover) color else color.copy(alpha = 0.85f))
                }
                Text(if (hover) Format.plural(value, unit) else value.toString(), Modifier.width(if (hover) 90.dp else 32.dp), style = Type.SmallStrong, color = P.ink)
            }
        }
    }
}

private fun Modifier.androidxClickable(onClick: () -> Unit) = this.clickable(onClick = onClick).pointerHoverIcon(androidx.compose.ui.input.pointer.PointerIcon.Hand)

/** Daily counts as thin columns. Hovering a day shows its date and value. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun DayColumns(days: List<DayCount>, value: (DayCount) -> Int, unit: String, modifier: Modifier = Modifier, color: Color = P.guilloche) {
    val measurer = rememberTextMeasurer()
    var hover by remember { mutableStateOf<Int?>(null) }
    val max = days.maxOfOrNull(value)?.coerceAtLeast(1) ?: 1
    val grow = animateFromZero(1f, 1200, 100)
    val ink = P.ink; val muted = P.muted; val line = P.line; val sheet = P.sheet
    val labelStyle = Type.Tiny.copy(color = muted)
    Canvas(
        modifier.fillMaxWidth().height(180.dp)
            .onPointerEvent(PointerEventType.Move) { e ->
                val x = e.changes.first().position.x
                val slot = size.width / days.size.coerceAtLeast(1)
                hover = (x / slot).toInt().coerceIn(0, days.lastIndex)
            }
            .onPointerEvent(PointerEventType.Exit) { hover = null },
    ) {
        val bottom = size.height - 22.dp.toPx()
        val slot = size.width / days.size.coerceAtLeast(1)
        val barW = (slot * 0.56f).coerceAtMost(26.dp.toPx())
        drawLine(line, Offset(0f, bottom), Offset(size.width, bottom), 1f)
        days.forEachIndexed { i, d ->
            val v = value(d)
            // Columns rise one after another, left to right.
            val local = (grow * 1.7f - i.toFloat() / days.size.coerceAtLeast(1) * 0.7f).coerceIn(0f, 1f)
            val h = (bottom - 18.dp.toPx()) * v / max * local
            val x = i * slot + (slot - barW) / 2
            val active = hover == null || hover == i
            if (v > 0) drawPath(barPath(x, bottom - h, barW, h, 4.dp.toPx(), false), color.copy(alpha = if (active) 0.9f else 0.35f))
            if (i % 2 == days.size % 2 || i == days.lastIndex) {
                val t = measurer.measure(Format.day(d.day), labelStyle)
                drawText(t, topLeft = Offset(i * slot + slot / 2 - t.size.width / 2, bottom + 6.dp.toPx()))
            }
        }
        hover?.let { i ->
            val d = days[i]
            val t = measurer.measure("${Format.day(d.day)}: ${Format.plural(value(d), unit)}", Type.SmallStrong.copy(color = ink))
            val pad = 8.dp.toPx()
            val w = t.size.width + pad * 2
            val left = (i * slot + slot / 2 - w / 2).coerceIn(0f, size.width - w)
            drawLine(muted.copy(alpha = 0.4f), Offset(i * slot + slot / 2, 0f), Offset(i * slot + slot / 2, bottom), 1f)
            drawRoundRect(sheet, Offset(left, 0f), Size(w, t.size.height + pad), CornerRadius(8.dp.toPx()))
            drawRoundRect(line, Offset(left, 0f), Size(w, t.size.height + pad), CornerRadius(8.dp.toPx()), style = androidx.compose.ui.graphics.drawscope.Stroke(1f))
            drawText(t, topLeft = Offset(left + pad, pad / 2))
        }
    }
}

data class MixPart(val label: String, val count: Int, val color: Color, val icon: ImageVector)

/** A share-of-total bar with a labelled legend (icon + words + count), so colour is never the only cue. */
@Composable
fun MixBar(parts: List<MixPart>, modifier: Modifier = Modifier) {
    val total = parts.sumOf { it.count }.coerceAtLeast(1)
    val sheet = P.sheet
    val shares = parts.mapIndexed { i, p -> animateFromZero(p.count / total.toFloat(), 1100, 100 + i * 80) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Canvas(Modifier.fillMaxWidth().height(16.dp)) {
            var x = 0f
            val gap = 2.dp.toPx()
            shares.forEachIndexed { i, f ->
                val w = size.width * f
                if (w > 0.5f) {
                    drawRoundRect(parts[i].color, Offset(x, 0f), Size((w - gap).coerceAtLeast(1f), size.height), CornerRadius(4.dp.toPx()))
                    x += w
                }
            }
            if (x == 0f) drawRoundRect(sheet, cornerRadius = CornerRadius(4.dp.toPx()))
        }
        parts.forEach { p ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(22.dp).clip(CircleShape).background(p.color.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                    Icon(p.icon, null, Modifier.size(13.dp), tint = p.color)
                }
                Text(p.label, Modifier.weight(1f), style = Type.Small, color = P.ink)
                Text(p.count.toString(), style = Type.SmallStrong, color = P.ink)
            }
        }
    }
}
