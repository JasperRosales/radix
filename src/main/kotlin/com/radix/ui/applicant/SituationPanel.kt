package com.radix.ui.applicant

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.radix.domain.model.Fact
import com.radix.domain.model.FactScope
import com.radix.domain.model.PreparationStatus
import com.radix.service.FolderView
import com.radix.ui.components.Chip
import com.radix.ui.components.Panel
import com.radix.ui.theme.P
import com.radix.ui.theme.Type

/**
 * The questions this service's conditional requirements depend on. Answering one leaves out
 * (or keeps) those requirements, and the reason shows in "Why this order".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SituationPanel(view: FolderView, vm: FolderViewModel) {
    val facts = view.detail.requirements.mapNotNull { it.rule?.fact }.distinct()
    if (facts.isEmpty()) return
    val locked = view.preparation.status == PreparationStatus.ARCHIVED
    Panel(Modifier.fillMaxWidth()) {
        Text("Your situation", style = Type.SmallStrong, color = P.muted)
        Text("Some requirements depend on these. Answer them so the list fits you.", Modifier.padding(top = 2.dp, bottom = 8.dp), style = Type.Small, color = P.muted)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            facts.forEach { fact -> FactQuestion(fact, view.facts[fact], enabled = !locked) { vm.setFact(fact, it) } }
        }
    }
}

/** One question as a row of answer chips; picking the current answer again clears it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FactQuestion(fact: Fact, current: String?, enabled: Boolean = true, onAnswer: (String?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(fact.question, style = Type.Small, color = P.ink)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            fact.options.forEach { o -> Chip(o.label, o.key == current, { if (enabled) onAnswer(if (o.key == current) null else o.key) }) }
        }
        if (fact.scope == FactScope.PROFILE) Text("Saved to your profile for every folder.", style = Type.Tiny, color = P.faint)
    }
}
