package com.reqtree.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.TooltipPlacement
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.reqtree.ui.theme.Motion
import com.reqtree.ui.theme.P
import com.reqtree.ui.theme.Type

enum class ButtonKind { PRIMARY, ACCENT, SECONDARY, GHOST, DANGER }

/** The one button used everywhere: it lifts on hover and presses in on click. */
@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.PRIMARY,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    busy: Boolean = false,
    compact: Boolean = false,
) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    val (base, content, border) = when (kind) {
        ButtonKind.PRIMARY -> Triple(P.action, P.onAction, null)
        ButtonKind.ACCENT -> Triple(P.guilloche, if (P.dark) P.paper else Color.White, null)
        ButtonKind.DANGER -> Triple(P.blocked, if (P.dark) P.paper else Color.White, null)
        ButtonKind.SECONDARY -> Triple(P.sheet, P.ink, P.line)
        ButtonKind.GHOST -> Triple(Color.Transparent, P.ink, null)
    }
    val hoverOverlay = if (kind == ButtonKind.GHOST || kind == ButtonKind.SECONDARY) P.tint
    else Color.White.copy(alpha = if (P.dark) 0.0f else 0.10f).compositeOver(base)
    val bg by animateColorAsState(if (hovered && enabled) (if (kind == ButtonKind.PRIMARY && P.dark) base.copy(alpha = 0.88f) else hoverOverlay) else base, Motion.enter(Motion.SHORT))
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, Motion.snappy())
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier
            .scale(scale)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .background(bg)
            .then(if (border != null) Modifier.border(BorderStroke(1.dp, border), shape) else Modifier)
            .clickable(source, indication = null, enabled = enabled && !busy, onClick = onClick)
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
            .padding(horizontal = if (compact) 12.dp else 18.dp, vertical = if (compact) 7.dp else 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            when {
                busy -> CircularProgressIndicator(Modifier.size(16.dp), color = content, strokeWidth = 2.dp)
                icon != null -> Icon(icon, null, Modifier.size(if (compact) 16.dp else 18.dp), tint = content)
            }
            Text(text, style = if (compact) Type.SmallStrong else Type.Label, color = content, maxLines = 1)
        }
    }
}

/** A round icon button with a tooltip that names what it does. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun IconAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = P.muted,
    size: Int = 36,
    enabled: Boolean = true,
    onRail: Boolean = false,
) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val bg by animateColorAsState(
        if (hovered && enabled) (if (onRail) Color.White.copy(alpha = 0.10f) else P.tint) else Color.Transparent,
        Motion.enter(Motion.SHORT),
    )
    TooltipArea(
        tooltip = { Tooltip(label) },
        delayMillis = 450,
        tooltipPlacement = TooltipPlacement.CursorPoint(offset = DpOffset(8.dp, 16.dp)),
    ) {
        Box(
            modifier
                .size(size.dp)
                .clip(CircleShape)
                .background(bg)
                .clickable(source, indication = null, enabled = enabled, onClick = onClick)
                .pointerHoverIcon(PointerIcon.Hand)
                .alpha(if (enabled) 1f else 0.4f),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, label, Modifier.size((size * 0.52f).dp), tint = tint) }
    }
}

@Composable
fun Tooltip(text: String) {
    Box(
        Modifier.clip(RoundedCornerShape(8.dp)).background(P.ink).padding(horizontal = 10.dp, vertical = 6.dp),
    ) { Text(text, style = Type.Tiny, color = P.paper) }
}

/** Text that behaves like a link: underlines on hover. */
@Composable
fun LinkText(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = P.guilloche) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Text(
        text,
        modifier.clickable(source, indication = null, onClick = onClick).pointerHoverIcon(PointerIcon.Hand),
        style = Type.SmallStrong.copy(textDecoration = if (hovered) androidx.compose.ui.text.style.TextDecoration.Underline else null),
        color = color,
    )
}
