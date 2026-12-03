package com.radix.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.radix.domain.model.Criterion
import com.radix.domain.model.EvaluationResults
import com.radix.domain.model.Questionnaire
import com.radix.domain.model.Score
import com.radix.ui.components.AppButton
import com.radix.ui.components.ButtonKind
import com.radix.ui.components.Hairline
import com.radix.ui.components.Panel
import com.radix.ui.components.SectionTitle
import com.radix.ui.core.Format
import com.radix.ui.core.animateFromZero
import com.radix.ui.theme.P
import com.radix.ui.theme.Type
import java.util.Locale

/** Measurable acceptance criteria, each checked against the live data when the page opens. */
@Composable
fun CriteriaPanel(criteria: List<Criterion>, modifier: Modifier = Modifier) {
    Panel(modifier) {
        SectionTitle("Acceptance criteria, measured now")
        Text("What the system can prove about itself. Targets are the team's; see docs/evaluation.md for how each is measured.",
            Modifier.padding(top = 4.dp, bottom = 10.dp), style = Type.Small, color = P.muted)
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            Text("Criterion", Modifier.weight(1.3f), style = Type.SmallStrong, color = P.muted)
            Text("Measured", Modifier.weight(1.2f), style = Type.SmallStrong, color = P.muted)
            Text("Target", Modifier.weight(0.7f), style = Type.SmallStrong, color = P.muted)
            Box(Modifier.width(28.dp))
        }
        criteria.forEachIndexed { i, c ->
            if (i > 0) Hairline()
            Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1.3f).padding(end = 12.dp)) {
                    Text(c.name, style = Type.SmallStrong, color = P.ink)
                    Text(c.how, style = Type.Tiny, color = P.muted)
                }
                Text(c.measured, Modifier.weight(1.2f).padding(end = 12.dp), style = Type.Small, color = P.ink)
                Text(c.target, Modifier.weight(0.7f), style = Type.Small, color = P.muted)
                val (icon, tint, word) = when (c.met) {
                    true -> Triple(Icons.Rounded.CheckCircle, P.done, "Met")
                    false -> Triple(Icons.Rounded.Cancel, P.blocked, "Not met")
                    null -> Triple(Icons.Rounded.RadioButtonUnchecked, P.faint, "Tracked")
                }
                Icon(icon, word, Modifier.size(20.dp), tint = tint)
            }
        }
    }
}

/** The questionnaire results: weighted means per ISO/IEC 25010 characteristic, with the usual interpretation. */
@Composable
fun QuestionnairePanel(results: EvaluationResults, onAnswer: () -> Unit, modifier: Modifier = Modifier) {
    Panel(modifier) {
        SectionTitle("User evaluation (ISO/IEC 25010)") { AppButton("Answer it yourself", onAnswer, kind = ButtonKind.GHOST, compact = true) }
        if (results.overall == null) {
            Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.Insights, null, Modifier.size(20.dp), tint = P.faint)
                Text("No responses yet. Applicants answer it from Account → Evaluate Radix; staff can answer here.", style = Type.Small, color = P.muted)
            }
            return@Panel
        }
        Text("${Format.plural(results.respondents, "respondent")}: ${results.applicants} applicants, ${results.staff} staff. " +
            "1 = strongly disagree, 5 = strongly agree.", Modifier.padding(top = 4.dp, bottom = 14.dp), style = Type.Small, color = P.muted)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            (results.byCharacteristic + results.overall).forEach { MeanRow(it, strong = it === results.overall) }
        }
        if (results.comments.isNotEmpty()) {
            Text("Comments", Modifier.padding(top = 18.dp, bottom = 6.dp), style = Type.SmallStrong, color = P.muted)
            results.comments.take(5).forEach { (at, text) -> Text("\u201C$text\u201D · ${Format.date(at)}", Modifier.padding(vertical = 3.dp), style = Type.Small, color = P.ink) }
        }
    }
}

@Composable
private fun MeanRow(score: Score, strong: Boolean) {
    val fill = animateFromZero(((score.mean - 1) / 4).toFloat().coerceIn(0f, 1f))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(score.label, Modifier.width(200.dp), style = if (strong) Type.SmallStrong else Type.Small, color = P.ink)
        Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(P.tint)) {
            Box(Modifier.fillMaxWidth(fill).fillMaxHeight().clip(RoundedCornerShape(5.dp)).background(if (strong) P.ink else P.guilloche))
        }
        Text(String.format(Locale.US, "%.2f", score.mean), Modifier.width(44.dp), style = Type.SmallStrong, color = P.ink)
        Text(Questionnaire.interpret(score.mean), Modifier.width(120.dp), style = Type.Small, color = P.muted)
    }
}
