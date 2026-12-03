package com.reqtree.ui.tree

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.reqtree.domain.engine.NodeRole
import com.reqtree.domain.engine.NodeStatus
import com.reqtree.domain.engine.PlanNode
import com.reqtree.domain.engine.Progress
import com.reqtree.domain.model.Agency
import com.reqtree.ui.components.AgencySeal
import com.reqtree.ui.components.ProgressRing
import com.reqtree.ui.components.StatusPill
import com.reqtree.ui.theme.Motion
import com.reqtree.ui.theme.P
import com.reqtree.ui.theme.Type
import com.reqtree.ui.theme.look

/** One requirement in the tree. Unused alternatives are drawn with a dashed outline. */
@Composable
fun TreeNodeCard(
    node: PlanNode,
    selected: Boolean,
    dimmed: Boolean,
    nextUp: Boolean,
    hiddenCount: Int?,
    canCollapse: Boolean,
    collapsed: Boolean,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    onHover: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    androidx.compose.runtime.LaunchedEffect(hovered) { onHover(hovered) }
    val look = node.status.look()
    val accent by animateColorAsState(look.color, Motion.enter(Motion.LONG))
    val lift by animateFloatAsState(if (hovered || selected) -3f else 0f, Motion.snappy())
    val alpha by animateFloatAsState(if (dimmed) 0.38f else if (!node.inPlan) 0.72f else 1f, Motion.enter())
    val pulse = rememberInfiniteTransition()
    val glow by pulse.animateFloat(0.15f, 0.55f, infiniteRepeatable(tween(1100, easing = Motion.Emphasized), RepeatMode.Reverse))
    val sheet = P.sheet
    val line = P.line
    val dashed = !node.inPlan
    Box(
        modifier
            .graphicsLayer { translationY = lift.dp.toPx(); this.alpha = alpha }
            .size(TreeLayout.NODE_W.dp, TreeLayout.NODE_H.dp)
            .drawBehind {
                val r = CornerRadius(14.dp.toPx())
                if (nextUp) {
                    val grow = 5.dp.toPx()
                    drawRoundRect(accent.copy(alpha = glow), Offset(-grow, -grow), Size(size.width + grow * 2, size.height + grow * 2),
                        CornerRadius(r.x + grow), style = Stroke(2.dp.toPx()))
                }
                drawRoundRect(sheet, cornerRadius = r)
                val border = if (selected) accent else if (node.inPlan) accent.copy(alpha = 0.55f) else line
                drawRoundRect(
                    border, cornerRadius = r,
                    style = Stroke(if (selected || hovered) 2.2.dp.toPx() else 1.2.dp.toPx(),
                        pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(8f, 6f)) else null),
                )
            }
            .clip(RoundedCornerShape(14.dp))
            .clickable(source, indication = null, onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand),
    ) {
        Row(Modifier.padding(end = 6.dp)) {
            Box(Modifier.width(5.dp).fillMaxHeight().background(accent.copy(alpha = if (node.inPlan) 1f else 0.4f)))
            Column(Modifier.weight(1f).padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(roleLine(node), style = Type.Tiny, color = P.faint, maxLines = 1)
                Text(node.requirement.name, style = Type.SmallStrong, color = P.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(node.status, label = shortLabel(node))
                    hiddenCount?.let { Text("+$it hidden", style = Type.Tiny, color = P.muted) }
                }
            }
            if (canCollapse) {
                Box(
                    Modifier.align(Alignment.CenterVertically).size(26.dp).clip(RoundedCornerShape(50))
                        .clickable(onClick = onToggle).pointerHoverIcon(PointerIcon.Hand),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(if (collapsed) Icons.Rounded.ChevronLeft else Icons.Rounded.ChevronRight,
                        if (collapsed) "Show what this needs" else "Hide what this needs", Modifier.size(18.dp), tint = P.muted)
                }
            }
        }
    }
}

private fun roleLine(node: PlanNode): String = when {
    node.substituteFor != null -> "Alternative path"
    node.role == NodeRole.ALTERNATIVE -> "Accepted alternative"
    node.link?.mandatory == false -> "Only in some cases"
    node.role == NodeRole.TARGET -> node.requirement.category.label
    else -> "Prerequisite · ${node.requirement.category.label.lowercase()}"
}

private fun shortLabel(node: PlanNode): String = when (node.status) {
    NodeStatus.PENDING -> if (node.inPlan) "Ready to start" else "Not needed now"
    NodeStatus.BLOCKED -> "Waiting on ${node.missing.size}"
    else -> node.status.label
}

/** The application itself: where every branch ends. */
@Composable
fun AppNodeCard(serviceName: String, agency: Agency, progress: Progress, modifier: Modifier = Modifier) {
    Row(
        modifier.size(TreeLayout.APP_W.dp, TreeLayout.APP_H.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(P.rail)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AgencySeal(agency, size = 30)
            Text(serviceName, style = Type.Title.copy(fontFamily = com.reqtree.ui.theme.Fonts.Serif), color = P.railInk, maxLines = 3,
                overflow = TextOverflow.Ellipsis)
        }
        com.reqtree.ui.theme.RequirementTreeTheme(dark = true) {
            ProgressRing(progress, size = 64.dp, stroke = 6.dp, caption = if (progress.isReady) "ready" else "done")
        }
    }
}

