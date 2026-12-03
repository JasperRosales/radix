package com.radix.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.radix.domain.model.Criterion
import com.radix.domain.model.EvaluationResults
import com.radix.domain.model.Notification
import com.radix.ui.core.Route
import com.radix.ui.components.AppButton
import com.radix.ui.components.Hairline
import com.radix.ui.components.PageHeader
import com.radix.ui.components.Panel
import com.radix.ui.components.SectionTitle
import com.radix.ui.components.TextInput
import com.radix.ui.core.AppState
import com.radix.ui.core.Format
import com.radix.ui.core.ToastKind
import com.radix.ui.core.ViewModel
import com.radix.ui.core.rememberViewModel
import com.radix.ui.theme.P
import com.radix.ui.theme.Type

class ReportsViewModel(app: AppState) : ViewModel(app) {
    var announcements by mutableStateOf<List<Notification>>(emptyList()); private set
    var criteria by mutableStateOf<List<Criterion>>(emptyList()); private set
    var results by mutableStateOf<EvaluationResults?>(null); private set
    var exporting by mutableStateOf(false); private set
    var title by mutableStateOf("")
    var body by mutableStateOf("")
    private val admin get() = app.user!!

    fun load() = launch({
        Triple(app.container.notifications.announcements(), app.container.evaluation.criteria(admin), app.container.evaluation.results(admin))
    }) { (a, c, r) -> announcements = a; criteria = c; results = r }

    fun export() {
        exporting = true
        launch({ app.container.reports.adminReport(admin) }, onError = { exporting = false; app.toasts.error(it.message ?: "Couldn't write the report.") }) { f ->
            exporting = false
            app.toasts.show("Summary saved to ${f.parentFile.name}.", ToastKind.SUCCESS, f)
        }
    }

    fun announce() = launch({ app.container.notifications.announce(admin, title, body) }) { n ->
        title = ""; body = ""; app.toasts.success("Announcement sent to ${Format.plural(n, "applicant")}."); load()
    }
}

@Composable
fun ReportsScreen(app: AppState) {
    val vm = rememberViewModel { ReportsViewModel(app) }
    LaunchedEffect(app.revision) { vm.load() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(40.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        PageHeader("Reports and evaluation", "How well Radix is working, a summary to export for your office, and announcements to every applicant.")
        if (vm.criteria.isNotEmpty()) CriteriaPanel(vm.criteria, Modifier.fillMaxWidth())
        vm.results?.let { QuestionnairePanel(it, { app.nav.go(Route.Evaluate) }, Modifier.fillMaxWidth()) }
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Panel(Modifier.weight(1f)) {
                SectionTitle("System summary (PDF)")
                Text("Directory size, information status, who is responsible for each service, the acceptance criteria and evaluation results, " +
                    "bottlenecks and recent activity, with the activity log's latest hash.", Modifier.padding(top = 6.dp, bottom = 16.dp), style = Type.Body, color = P.ink)
                AppButton("Export summary", vm::export, icon = Icons.Rounded.PictureAsPdf, busy = vm.exporting)
            }
            Panel(Modifier.weight(1f)) {
                SectionTitle("New announcement")
                Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextInput(vm.title, { vm.title = it }, "Title", placeholder = "Offices closed on 30 December")
                    TextInput(vm.body, { vm.body = it }, "Message", singleLine = false, minLines = 3)
                    AppButton("Send to all applicants", vm::announce, icon = Icons.Rounded.Campaign, enabled = vm.title.isNotBlank() && vm.body.isNotBlank())
                }
            }
        }
        Panel(Modifier.fillMaxWidth()) {
            SectionTitle("Sent announcements")
            Column(Modifier.padding(top = 8.dp)) {
                if (vm.announcements.isEmpty()) Text("None sent yet.", Modifier.padding(vertical = 8.dp), style = Type.Small, color = P.muted)
                vm.announcements.forEachIndexed { i, n ->
                    if (i > 0) Hairline()
                    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row {
                            Text(n.title, Modifier.weight(1f), style = Type.BodyStrong, color = P.ink)
                            Text(Format.dateTime(n.createdAt), style = Type.Small, color = P.muted)
                        }
                        Text(n.body, style = Type.Body, color = P.ink)
                    }
                }
            }
        }
    }
}
