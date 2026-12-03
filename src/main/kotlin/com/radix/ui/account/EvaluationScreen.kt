package com.radix.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.radix.domain.model.Characteristic
import com.radix.domain.model.Questionnaire
import com.radix.ui.components.AppButton
import com.radix.ui.components.Chip
import com.radix.ui.components.Hairline
import com.radix.ui.components.PageHeader
import com.radix.ui.components.Panel
import com.radix.ui.components.SectionTitle
import com.radix.ui.components.TextInput
import com.radix.ui.core.AppState
import com.radix.ui.core.ViewModel
import com.radix.ui.core.rememberViewModel
import com.radix.ui.theme.P
import com.radix.ui.theme.Type

class EvaluationViewModel(app: AppState) : ViewModel(app) {
    val scores = mutableStateMapOf<String, Int>()
    var comment by mutableStateOf("")
    var answeredBefore by mutableStateOf(false); private set
    var sending by mutableStateOf(false); private set

    init {
        val user = app.user
        if (user != null) launch({ app.container.evaluation.mine(user) }) { previous -> scores.putAll(previous); answeredBefore = previous.isNotEmpty() }
    }

    fun submit() {
        val user = app.user ?: return
        sending = true
        launch({ app.container.evaluation.submit(user, scores.toMap(), comment) }, onError = { sending = false; app.toasts.error(it.message ?: "Couldn't save.") }) {
            sending = false
            app.toasts.success("Thank you. Your answers were saved" + if (answeredBefore) ", replacing your earlier ones." else ".")
            app.nav.back()
        }
    }
}

/** The ISO/IEC 25010 questionnaire: each statement on a five-point scale, grouped by quality characteristic. */
@Composable
fun EvaluationScreen(app: AppState) {
    val vm = rememberViewModel { EvaluationViewModel(app) }
    val user = app.user ?: return
    val items = Questionnaire.itemsFor(user)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(40.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        PageHeader(
            "Evaluate Radix",
            "Rate each statement from 1 (strongly disagree) to 5 (strongly agree). Your answers are combined with everyone else's; " +
                "answering again replaces your earlier answers.",
            onBack = if (app.nav.canGoBack) app.nav::back else null,
        ) {
            AppButton("Submit", vm::submit, icon = Icons.Rounded.Send, busy = vm.sending, enabled = items.all { it.key in vm.scores })
        }
        Characteristic.entries.forEach { c ->
            val group = items.filter { it.characteristic == c }
            if (group.isEmpty()) return@forEach
            Panel(Modifier.fillMaxWidth()) {
                SectionTitle(c.label)
                Column(Modifier.padding(top = 6.dp)) {
                    group.forEachIndexed { i, item ->
                        if (i > 0) Hairline()
                        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Text(item.statement, Modifier.weight(1f).widthIn(max = 640.dp), style = Type.Body, color = P.ink)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Questionnaire.scale.forEach { (score, label) ->
                                    Chip("$score", vm.scores[item.key] == score, { vm.scores[item.key] = score })
                                }
                            }
                        }
                    }
                }
            }
        }
        Panel(Modifier.fillMaxWidth()) {
            SectionTitle("Anything else? (optional)")
            Text("Suggestions, problems you ran into, or services you'd like to see.", Modifier.padding(top = 4.dp, bottom = 10.dp), style = Type.Small, color = P.muted)
            TextInput(vm.comment, { vm.comment = it }, null, singleLine = false, minLines = 3)
        }
        Text("Scale: " + Questionnaire.scale.joinToString(" · ") { (n, l) -> "$n $l" }, style = Type.Small, color = P.muted)
    }
}
