package com.radix.ui.tree

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.radix.domain.engine.Analysis
import com.radix.domain.model.Agency
import com.radix.domain.model.GovService
import com.radix.domain.model.ItemState
import com.radix.ui.theme.Motion
import com.radix.ui.theme.P

/** The tree with its legend, zoom controls and a detail panel that slides in for the chosen node. */
@Composable
fun TreeWorkspace(
    analysis: Analysis,
    serviceName: String,
    agency: Agency,
    producers: Map<Long, GovService>,
    selected: Long?,
    onSelect: (Long?) -> Unit,
    states: Map<Long, ItemState>?,
    onSetState: ((Long, ItemState) -> Unit)?,
    onOpenService: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewport = remember(analysis.targets) { TreeViewport() }
    Row(modifier.clip(RoundedCornerShape(18.dp)).border(1.dp, P.line, RoundedCornerShape(18.dp))) {
        Box(Modifier.weight(1f).fillMaxHeight()) {
            RequirementTreeCanvas(analysis, serviceName, agency, selected, onSelect, viewport, Modifier.fillMaxSize())
            analysis.cycle?.let { loop ->
                Callout(
                    Icons.Rounded.WarningAmber, P.blocked, P.blockedWash,
                    "These requirements wait on each other in a loop: " + loop.joinToString(" → ") { analysis.node(it)?.requirement?.name ?: "?" } +
                        ". An administrator needs to fix this.",
                    Modifier.align(Alignment.TopCenter).padding(16.dp),
                )
            }
            TreeLegend(Modifier.align(Alignment.BottomStart).padding(16.dp))
            ZoomControls(viewport, Modifier.align(Alignment.BottomEnd).padding(16.dp))
        }
        val node = selected?.let { analysis.node(it) }
        AnimatedVisibility(
            node != null,
            enter = slideInHorizontally(Motion.enter()) { it } + fadeIn(),
            exit = slideOutHorizontally(Motion.exit()) { it } + fadeOut(),
        ) {
            val shown = node ?: return@AnimatedVisibility
            NodeDetail(
                node = shown,
                analysis = analysis,
                current = states?.let { it[shown.id] ?: ItemState.PENDING },
                producers = producers,
                onSetState = onSetState?.let { set -> { s: ItemState -> set(shown.id, s) } },
                onUseAlternative = onSetState?.let { set -> { alt: Long -> set(alt, ItemState.COMPLETED) } },
                onOpenService = onOpenService,
                onSelect = { onSelect(it) },
                onClose = { onSelect(null) },
                modifier = Modifier.width(360.dp).fillMaxHeight().background(P.sheet).verticalScroll(rememberScrollState()).padding(22.dp),
            )
        }
    }
}
