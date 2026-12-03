package com.radix.ui.tree

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.radix.domain.engine.Analysis
import com.radix.domain.engine.PlanNode
import com.radix.domain.model.Category
import com.radix.domain.model.ConditionOutcome
import com.radix.domain.model.GovService
import com.radix.domain.model.ItemState
import com.radix.domain.model.Requirement
import com.radix.ui.components.CategoryTag
import com.radix.ui.components.Chip
import com.radix.ui.components.Hairline
import com.radix.ui.components.IconAction
import com.radix.ui.components.LinkText
import com.radix.ui.components.StatusPill
import com.radix.ui.theme.P
import com.radix.ui.theme.Type

/** The words for each answer, worded for the kind of requirement. */
fun ItemState.labelFor(requirement: Requirement): String = when (this) {
    ItemState.COMPLETED -> requirement.doneLabel
    ItemState.PENDING -> "Not yet"
    ItemState.NEEDS_VERIFICATION -> "Have it, need to check"
    ItemState.NOT_APPLICABLE -> "Doesn't apply to me"
    ItemState.UNAVAILABLE -> if (requirement.category == Category.QUALIFICATION) "I don't meet this" else "Can't get it"
}

/** The applicant's answer for one requirement, as a row of choices. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StateChooser(node: PlanNode, current: ItemState, onSet: (ItemState) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        node.allowedStates.forEach { s -> Chip(s.labelFor(node.requirement), s == current, { onSet(s) }) }
    }
}

/** Everything about one requirement, beside the tree. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NodeDetail(
    node: PlanNode,
    analysis: Analysis,
    current: ItemState?,
    producers: Map<Long, GovService>,
    onSetState: ((ItemState) -> Unit)?,
    onOpenService: (Long) -> Unit,
    onSelect: (Long) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    /** Marks an accepted alternative as had, which covers this requirement (alternatives are OR). */
    onUseAlternative: ((Long) -> Unit)? = null,
) {
    val r = node.requirement
    fun name(id: Long) = analysis.node(id)?.requirement?.name ?: "another requirement"
    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryTag(r.category)
            Row(Modifier.weight(1f)) {}
            IconAction(Icons.Rounded.Close, "Close details", onClose, size = 32)
        }
        Text(r.name, style = Type.H3, color = P.ink)
        StatusPill(node.status)

        node.substitute?.let { alt ->
            Callout(Icons.Rounded.SwapHoriz, P.swap, P.swapWash, "You're using ${name(alt)} instead.") { LinkText("View it", { onSelect(alt) }) }
        }
        node.substituteFor?.let { orig ->
            Callout(Icons.Rounded.SwapHoriz, P.swap, P.swapWash, "This stands in for ${name(orig)}.") { LinkText("View it", { onSelect(orig) }) }
        }
        if (node.missing.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Get these first", style = Type.SmallStrong, color = P.blocked)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    node.missing.forEach { m -> Chip(name(m), false, { onSelect(m) }) }
                }
            }
        }
        if (onSetState != null && current != null) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Your status", style = Type.SmallStrong, color = P.ink)
                StateChooser(node, current, onSetState)
            }
        }
        Hairline()
        Text(r.description, style = Type.Body, color = P.ink)
        node.link?.conditionText?.let { Fact("When it applies", it + (node.link.rule?.let { rule -> " (decided by your answer: ${rule.describe()})" } ?: "")) }
        node.condition?.let { outcome -> Fact("For you", conditionWords(outcome)) }
        node.link?.note?.let { Fact("Note", it) }
        r.issuer?.let { Fact("Issued by", it) }
        r.howToGet?.let { Fact("How to get it", it) }
        producers[r.id]?.let { s ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Get it through", style = Type.SmallStrong, color = P.muted)
                LinkText(s.name, { onOpenService(s.id) })
            }
        }
        r.validityNote?.let { Callout(Icons.Rounded.WarningAmber, P.pending, P.pendingWash, it) }
        if (node.prerequisites.isNotEmpty()) {
            Fact("Needs first", node.prerequisites.joinToString(", ") { name(it) })
        }
        if (node.alternatives.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Accepted instead (any one is enough)", style = Type.SmallStrong, color = P.muted)
                node.alternatives.forEach { alt ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(P.tint).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        LinkText(name(alt.alternativeId), { onSelect(alt.alternativeId) })
                        alt.condition?.let { Text(it, style = Type.Small, color = P.ink) }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (alt.verified) Icon(Icons.Rounded.Verified, null, Modifier.size(14.dp), tint = P.done)
                            Text(if (alt.verified) "Verified by an administrator" else "Not yet verified", Modifier.weight(1f), style = Type.Tiny,
                                color = if (alt.verified) P.done else P.verify)
                            val had = node.substitute == alt.alternativeId && analysis.node(alt.alternativeId)?.status == com.radix.domain.engine.NodeStatus.COMPLETED
                            if (onUseAlternative != null && !had) LinkText("I have this instead", { onUseAlternative(alt.alternativeId) })
                        }
                    }
                }
            }
        }
    }
}

private fun conditionWords(outcome: ConditionOutcome) = when (outcome) {
    ConditionOutcome.APPLIES -> "Applies, from your answer."
    ConditionOutcome.DOES_NOT_APPLY -> "Doesn't apply, from your answer. Change the answer under \"Your situation\" if that's wrong."
    ConditionOutcome.UNANSWERED -> "Kept on your list until you answer the question or mark it \"doesn't apply to me\"."
    ConditionOutcome.MARKED_BY_APPLICANT -> "You marked it as not applying to you."
}

@Composable
private fun Fact(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = Type.SmallStrong, color = P.muted)
        Text(value, style = Type.Body, color = P.ink)
    }
}

@Composable
fun Callout(
    icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, wash: Color, text: String,
    modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(wash).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(18.dp), tint = color)
        Text(text, Modifier.weight(1f), style = Type.Small, color = P.ink)
        action?.invoke()
    }
}
