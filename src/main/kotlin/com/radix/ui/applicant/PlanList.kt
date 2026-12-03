package com.radix.ui.applicant

import androidx.compose.foundation.lazy.itemsIndexed
import com.radix.ui.core.reveal
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.QuestionMark
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.unit.dp
import com.radix.domain.engine.Analysis
import com.radix.domain.engine.NodeStatus
import com.radix.domain.engine.PlanNode
import com.radix.domain.model.ConditionOutcome
import com.radix.domain.model.ItemState
import com.radix.ui.components.LinkText
import com.radix.ui.components.InkCheck
import com.radix.ui.components.CategoryTag
import com.radix.ui.components.IconAction
import com.radix.ui.components.StatusPill
import com.radix.ui.theme.Motion
import com.radix.ui.theme.P
import com.radix.ui.theme.Type
import com.radix.ui.theme.look

private sealed interface PlanRow {
    val key: Any
    data class Stage(val number: Int, val size: Int) : PlanRow { override val key = "stage-$number" }
    data class Item(val node: PlanNode) : PlanRow { override val key = node.id }
    data object Skipped : PlanRow { override val key = "skipped" }
}

/**
 * The preparation sequence as a checklist. Rows keep their identity, so when an answer
 * changes the plan (say, an unavailable document is swapped for its alternative) rows glide
 * to their new stage instead of jumping.
 */
@Composable
fun PlanList(
    analysis: Analysis,
    onToggle: (PlanNode) -> Unit,
    onDetails: (PlanNode) -> Unit,
    modifier: Modifier = Modifier,
    /** Marks an accepted alternative as had; null when the folder can't change. */
    onUseAlternative: ((Long) -> Unit)? = null,
) {
    val skipped = analysis.nodes.values.filter { it.link != null && !it.inPlan }
    val rows = buildList {
        analysis.stages.forEachIndexed { i, stage ->
            val nodes = stage.mapNotNull { analysis.node(it) }
            add(PlanRow.Stage(i + 1, nodes.size))
            nodes.forEach { add(PlanRow.Item(it)) }
        }
        if (skipped.isNotEmpty()) { add(PlanRow.Skipped); skipped.forEach { add(PlanRow.Item(it)) } }
    }
    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        itemsIndexed(rows, key = { _, r -> r.key }) { i, row ->
            // The first screenful arrives in sequence; rows keep their place when the plan changes.
            Box(Modifier.animateItem().then(if (i < 14) Modifier.reveal(i, 12.dp) else Modifier)) {
                when (row) {
                    is PlanRow.Stage -> Row(Modifier.padding(top = if (row.number == 1) 0.dp else 14.dp, bottom = 2.dp), verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(if (row.number == 1) "Stage 1: start here" else "Stage ${row.number}", style = Type.H3, color = P.ink)
                        Text(if (row.size > 1) "in any order" else "", style = Type.Small, color = P.muted)
                    }
                    PlanRow.Skipped -> Column(Modifier.padding(top = 18.dp)) {
                        Text("Not needed in your case", style = Type.H3, color = P.ink)
                        Text("Covered by an alternative, or marked as not applying to you.", style = Type.Small, color = P.muted)
                    }
                    is PlanRow.Item -> PlanItem(row.node, analysis, onToggle, onDetails, onUseAlternative)
                }
            }
        }
    }
}

@Composable
private fun PlanItem(node: PlanNode, analysis: Analysis, onToggle: (PlanNode) -> Unit, onDetails: (PlanNode) -> Unit, onUseAlternative: ((Long) -> Unit)?) {
    val look = node.status.look()
    val wash by animateColorAsState(if (node.status == NodeStatus.COMPLETED) look.wash.copy(alpha = 0.55f) else P.sheet, Motion.enter(Motion.LONG))
    val edge by animateColorAsState(if (node.status == NodeStatus.PENDING && node.inPlan) look.color.copy(alpha = 0.6f) else P.line, Motion.enter())
    fun name(id: Long) = analysis.node(id)?.requirement?.name ?: "?"
    val unlocks = analysis.nodes.values.filter { node.id in it.missing }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(wash).border(1.dp, edge, RoundedCornerShape(14.dp))
            .clickable { onDetails(node) }.pointerHoverIcon(PointerIcon.Hand).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        CheckButton(node, onToggle)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(node.requirement.name, style = Type.BodyStrong, color = P.ink)
                CategoryTag(node.requirement.category)
            }
            when {
                node.substitute != null -> Text("Using ${name(node.substitute)} instead", style = Type.Small, color = P.swap)
                node.substituteFor != null -> Text("Stands in for ${name(node.substituteFor)}", style = Type.Small, color = P.swap)
                node.missing.isNotEmpty() -> Text("Waiting for " + node.missing.joinToString(", ") { name(it) }, style = Type.Small, color = P.blocked)
                node.status == NodeStatus.UNAVAILABLE -> Text("No accepted alternative. Ask the agency what else they accept.", style = Type.Small, color = P.blocked)
                unlocks.isNotEmpty() && node.status == NodeStatus.PENDING ->
                    Text("Unlocks " + unlocks.joinToString(", ") { it.requirement.name }, style = Type.Small, color = P.muted)
                node.link?.conditionText != null -> Text(
                    node.link.conditionText!! + when (node.condition) {
                        ConditionOutcome.APPLIES -> " · applies to you"
                        ConditionOutcome.DOES_NOT_APPLY -> " · doesn't apply to you"
                        ConditionOutcome.UNANSWERED -> if (node.link.rule != null) " · answer \"Your situation\" to settle it" else ""
                        else -> ""
                    },
                    style = Type.Small, color = P.muted,
                )
            }
            // Alternatives are OR conditions: having any one of them covers this requirement.
            val options = node.alternatives.map { it.alternativeId }
            if (options.isNotEmpty() && node.substitute == null && node.inPlan && node.status != NodeStatus.COMPLETED && node.status != NodeStatus.NEEDS_VERIFICATION) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Or any one of:", style = Type.Small, color = P.swap)
                    options.forEach { alt ->
                        val label = name(alt)
                        if (onUseAlternative != null) LinkText("I have $label", { onUseAlternative(alt) }, color = P.swap)
                        else Text(label, style = Type.Small, color = P.swap)
                    }
                }
            }
        }
        StatusPill(node.status)
        IconAction(Icons.Rounded.MoreHoriz, "More answers and details", { onDetails(node) }, size = 32)
    }
}

/** One click marks it done; another click undoes it. */
@Composable
private fun CheckButton(node: PlanNode, onToggle: (PlanNode) -> Unit) {
    val look = node.status.look()
    val filled = node.status in setOf(NodeStatus.COMPLETED, NodeStatus.NEEDS_VERIFICATION, NodeStatus.SUBSTITUTED)
    val icon = when (node.status) {
        NodeStatus.NEEDS_VERIFICATION -> Icons.Rounded.QuestionMark
        NodeStatus.SUBSTITUTED -> Icons.Rounded.SwapHoriz
        NodeStatus.BLOCKED -> Icons.Rounded.Lock
        NodeStatus.NOT_APPLICABLE -> Icons.Rounded.Remove
        else -> null
    }
    val canToggle = ItemState.COMPLETED in node.allowedStates && node.status != NodeStatus.NOT_APPLICABLE && node.status != NodeStatus.SUBSTITUTED
    InkCheck(filled, node.status == NodeStatus.COMPLETED, look.color, icon, canToggle, { onToggle(node) })
}
