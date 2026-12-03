package com.reqtree.ui.components

import androidx.compose.ui.draw.shadow
import com.reqtree.ui.core.reveal
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.reqtree.ui.theme.Motion
import com.reqtree.ui.theme.P
import com.reqtree.ui.theme.Type

/** A sheet of paper on the desk: the standard container for content. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(20.dp),
    color: Color = P.sheet,
    content: @Composable ColumnScope.() -> Unit,
) {
    // Paper on a desk: a whisper of shadow and a soft edge rather than a hard outline.
    val shape = RoundedCornerShape(18.dp)
    val shadow = if (P.dark) Color.Black.copy(alpha = 0.6f) else P.ink.copy(alpha = 0.16f)
    Column(
        modifier
            .shadow(4.dp, shape, clip = false, ambientColor = shadow, spotColor = Color.Transparent)
            .clip(shape).background(color).border(1.dp, P.line.copy(alpha = if (P.dark) 0.8f else 0.55f), shape)
            .padding(padding),
        content = content,
    )
}

/** A clickable panel row that tints on hover. */
@Composable
fun HoverRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    selected: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val bg by animateColorAsState(
        when { selected -> P.tint; hovered -> P.tint.copy(alpha = 0.6f); else -> Color.Transparent }, Motion.enter(Motion.SHORT),
    )
    Row(
        modifier.clip(RoundedCornerShape(12.dp)).background(bg)
            .clickable(source, indication = null, onClick = onClick).pointerHoverIcon(PointerIcon.Hand).padding(padding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

/**
 * The outline of a manila folder: a rounded body with a tab on the top-left.
 * Used for applicants' saved preparations.
 */
class FolderShape(private val tabWidth: Dp = 120.dp, private val tabHeight: Dp = 14.dp, private val radius: Dp = 14.dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val tw = with(density) { tabWidth.toPx() }.coerceAtMost(size.width * 0.6f)
        val th = with(density) { tabHeight.toPx() }
        val r = with(density) { radius.toPx() }
        val path = Path().apply {
            moveTo(0f, r + th)
            quadraticTo(0f, th, r, th)
            // the tab
            lineTo(0f + r * 0.2f, th)
            lineTo(r * 0.6f, r * 0.5f)
            quadraticTo(r * 0.8f, 0f, r * 1.6f, 0f)
            lineTo(tw - r * 0.6f, 0f)
            quadraticTo(tw, 0f, tw + r * 0.4f, th * 0.6f)
            quadraticTo(tw + r * 0.7f, th, tw + r * 1.4f, th)
            lineTo(size.width - r, th)
            quadraticTo(size.width, th, size.width, th + r)
            lineTo(size.width, size.height - r)
            quadraticTo(size.width, size.height, size.width - r, size.height)
            lineTo(r, size.height)
            quadraticTo(0f, size.height, 0f, size.height - r)
            close()
        }
        return Outline.Generic(path)
    }
}

/** Page title block with an optional back link and actions on the right. */
@Composable
fun PageHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    backLabel: String = "Back",
    actions: @Composable RowScope.() -> Unit = {},
) {
    Column(modifier.fillMaxWidth()) {
        if (onBack != null) {
            Row(
                Modifier.reveal(0, 8.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onBack).pointerHoverIcon(PointerIcon.Hand)
                    .padding(vertical = 4.dp, horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                androidx.compose.material3.Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, Modifier.padding(0.dp), tint = P.muted)
                Text(backLabel, style = Type.SmallStrong, color = P.muted)
            }
            Box(Modifier.height(8.dp))
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f).reveal(0, 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = Type.H1, color = P.ink)
                subtitle?.let { Text(it, style = Type.Body, color = P.muted) }
            }
            Row(Modifier.reveal(2, 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, content = actions)
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), style = Type.H3, color = P.ink)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = trailing)
    }
}

@Composable
fun Hairline(modifier: Modifier = Modifier, color: Color = P.line) {
    Box(modifier.fillMaxWidth().height(1.dp).background(color))
}

/** Dotted connector, like the perforation on a form. */
fun androidx.compose.ui.graphics.drawscope.DrawScope.dottedLine(from: Offset, to: Offset, color: Color, gap: Float = 6f, radius: Float = 1.2f) {
    val dx = to.x - from.x
    val dy = to.y - from.y
    val length = kotlin.math.sqrt(dx * dx + dy * dy)
    var d = 0f
    while (d <= length) {
        drawCircle(color, radius, Offset(from.x + dx * d / length, from.y + dy * d / length))
        d += gap
    }
}
