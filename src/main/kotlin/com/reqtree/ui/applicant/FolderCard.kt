package com.reqtree.ui.applicant

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.reqtree.domain.model.PreparationStatus
import com.reqtree.service.FolderSummary
import com.reqtree.ui.components.AgencySeal
import com.reqtree.ui.components.FolderShape
import com.reqtree.ui.components.StackedBar
import com.reqtree.ui.components.ValidityStamp
import com.reqtree.ui.core.Format
import com.reqtree.ui.theme.Motion
import com.reqtree.ui.theme.P
import com.reqtree.ui.theme.Type

/** A saved preparation, drawn as a manila folder with its progress and what to do next. */
@Composable
fun FolderCard(folder: FolderSummary, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val lift by animateFloatAsState(if (hovered) -4f else 0f, Motion.snappy())
    val edge by animateColorAsState(if (hovered) P.kraft else P.kraft.copy(alpha = 0.45f), Motion.enter(Motion.SHORT))
    val shape = FolderShape(tabWidth = 128.dp)
    val p = folder.progress
    val ready = folder.preparation.status == PreparationStatus.COMPLETED
    Column(
        modifier
            .graphicsLayer { translationY = lift.dp.toPx() }
            .clip(shape)
            .background(P.kraftWash)
            .border(1.2.dp, edge, shape)
            .clickable(source, indication = null, onClick = onOpen)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(folder.detail.agency.code, style = Type.Tiny, color = P.kraft, modifier = Modifier.padding(start = 2.dp))
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AgencySeal(folder.detail.agency, 38)
            Column(Modifier.weight(1f)) {
                Text(folder.detail.service.name, style = Type.Title, color = P.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("Updated ${Format.relative(folder.preparation.updatedAt)}", style = Type.Tiny, color = P.muted)
            }
        }
        StackedBar(p)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${p.completed} of ${p.total} done" + (if (p.needsVerification > 0) " · ${p.needsVerification} to check" else ""),
                Modifier.weight(1f), style = Type.SmallStrong, color = P.ink,
            )
            if (ready) ReadyStamp()
        }
        val next = folder.nextUp.firstOrNull()
        when {
            ready -> Line(Icons.Rounded.PlayArrow, P.done, "Ready to apply. Review the steps before you go.")
            next != null -> Line(Icons.Rounded.PlayArrow, P.pending, "Next: ${next.requirement.name}")
            folder.blocked.isNotEmpty() -> Line(Icons.Rounded.Block, P.blocked, "${folder.blocked.size} waiting on other documents")
        }
    }
}

@Composable
private fun Line(icon: androidx.compose.ui.graphics.vector.ImageVector, color: androidx.compose.ui.graphics.Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, null, Modifier.size(16.dp), tint = color)
        Text(text, style = Type.Small, color = P.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
