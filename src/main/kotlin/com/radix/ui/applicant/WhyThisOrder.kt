package com.radix.ui.applicant

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.unit.dp
import com.radix.domain.engine.Analysis
import com.radix.service.ExplainLine
import com.radix.service.LineKind
import com.radix.service.PlanExplainer
import com.radix.ui.components.Panel
import com.radix.ui.core.reveal
import com.radix.ui.theme.P
import com.radix.ui.theme.Type

/**
 * How Radix worked out this order, one algorithm step at a time, from the analyzer's own trace.
 * Built for showing the dependency analysis at work: every line names a real decision.
 */
@Composable
fun WhyThisOrder(analysis: Analysis, onPick: (Long) -> Unit, modifier: Modifier = Modifier, browsing: Boolean = false) {
    val steps = remember(analysis) { PlanExplainer.explain(analysis) }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (browsing) {
            Text("This is the general order, for someone who has nothing yet. Start a folder and Radix redoes it with what you already have and your situation.",
                Modifier.widthIn(max = 820.dp), style = Type.Body, color = P.muted)
        }
        steps.forEachIndexed { i, step ->
            Panel(Modifier.fillMaxWidth().reveal(i, 10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(Modifier.size(34.dp).clip(CircleShape).background(P.ink), contentAlignment = Alignment.Center) {
                        Text("${i + 1}", style = Type.Label, color = P.paper)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(step.title, style = Type.Title, color = P.ink)
                            Text(step.algorithm, Modifier.clip(RoundedCornerShape(50)).background(P.tint).padding(horizontal = 10.dp, vertical = 3.dp),
                                style = Type.Tiny, color = P.guilloche)
                        }
                        Text(step.summary, Modifier.widthIn(max = 860.dp), style = Type.Body, color = P.muted)
                        if (step.lines.isNotEmpty()) Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            step.lines.forEach { line -> Line(line, onPick) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Line(line: ExplainLine, onPick: (Long) -> Unit) {
    val color: Color = when (line.kind) {
        LineKind.HAVE -> P.done
        LineKind.LEFT_OUT -> P.slate
        LineKind.KEPT -> P.pending
        LineKind.COVERED, LineKind.SWITCHED -> P.swap
        LineKind.DEAD_END, LineKind.WARNING -> P.blocked
        LineKind.EXPANDED -> P.verify
        LineKind.STAGE, LineKind.INFO -> P.guilloche
    }
    val id = line.requirementId
    Row(
        Modifier.clip(RoundedCornerShape(8.dp)).then(if (id != null) Modifier.clickable { onPick(id) }.pointerHoverIcon(PointerIcon.Hand) else Modifier)
            .padding(vertical = 2.dp, horizontal = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.padding(top = 6.dp).size(8.dp).clip(CircleShape).background(color))
        Text(line.text, Modifier.widthIn(max = 860.dp), style = Type.Small, color = P.ink)
    }
}
