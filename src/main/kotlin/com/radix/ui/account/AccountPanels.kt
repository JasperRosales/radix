package com.radix.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.radix.domain.model.Fact
import com.radix.domain.model.FactScope
import com.radix.domain.model.Permission
import com.radix.domain.model.User
import com.radix.ui.applicant.FactQuestion
import com.radix.ui.components.AppButton
import com.radix.ui.components.ButtonKind
import com.radix.ui.components.Modal
import com.radix.ui.components.Panel
import com.radix.ui.components.SectionTitle
import com.radix.ui.components.TextInput
import com.radix.ui.core.AppState
import com.radix.ui.core.Format
import com.radix.ui.core.Route
import com.radix.ui.core.ViewModel
import com.radix.ui.theme.P
import com.radix.ui.theme.Type

/** Situation answers, data rights and evaluation: the parts of Account added for the panel's questions. */
class AccountExtrasViewModel(app: AppState) : ViewModel(app) {
    private val user get() = app.user!!
    var facts by mutableStateOf<Map<Fact, String>>(emptyMap()); private set
    var acceptedAt by mutableStateOf<Long?>(null); private set
    var exporting by mutableStateOf(false); private set
    var showNotice by mutableStateOf(false)
    var deleting by mutableStateOf(false)
    var deletePassword by mutableStateOf("")

    init {
        launch({
            val f = if (user.can(Permission.TRACK_PROGRESS)) app.container.preparations.profileFacts(user) else emptyMap()
            f to app.container.auth.privacyAcceptedAt(user)
        }) { (f, at) -> facts = f; acceptedAt = at }
    }

    fun setFact(fact: Fact, value: String?) = launch({ app.container.preparations.setFact(user, null, fact, value); app.container.preparations.profileFacts(user) }) {
        facts = it; app.changed()
    }

    fun export() {
        exporting = true
        launch({ app.container.privacy.exportMyData(user) }, onError = { exporting = false; app.toasts.error(it.message ?: "Couldn't export.") }) { f ->
            exporting = false
            app.toasts.success("Your data was saved as ${f.name}.", f)
        }
    }

    fun delete() = launch({ app.container.auth.deleteOwnAccount(user, deletePassword) }) {
        deleting = false; deletePassword = ""
        app.signOut()
        app.toasts.show("Your account, folders and answers were deleted.")
    }
}

/** Answers that apply to every folder (civil status, work, age group). Folder-only questions are asked inside each folder. */
@Composable
fun SituationAnswers(vm: AccountExtrasViewModel) {
    Panel {
        SectionTitle("Your situation")
        Text("Optional. Radix uses these to leave out requirements that don't apply to you, and shows why in each folder.",
            Modifier.padding(top = 6.dp, bottom = 14.dp), style = Type.Small, color = P.muted)
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Fact.entries.filter { it.scope == FactScope.PROFILE }.forEach { f -> FactQuestion(f, vm.facts[f]) { vm.setFact(f, it) } }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrivacyPanel(vm: AccountExtrasViewModel, user: User) {
    Panel {
        SectionTitle("Your data and privacy")
        Text(
            (vm.acceptedAt?.let { "You accepted the privacy notice on ${Format.date(it)}. " } ?: "") +
                "Everything Radix keeps stays on this computer. You can download a copy or, for applicant accounts, delete it all.",
            Modifier.padding(top = 6.dp, bottom = 14.dp), style = Type.Small, color = P.muted,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppButton("Download my data", vm::export, kind = ButtonKind.SECONDARY, icon = Icons.Outlined.Download, busy = vm.exporting)
            AppButton("Privacy notice", { vm.showNotice = true }, kind = ButtonKind.GHOST, icon = Icons.Outlined.Policy)
            if (user.can(Permission.TRACK_PROGRESS)) AppButton("Delete account", { vm.deleting = true }, kind = ButtonKind.GHOST, icon = Icons.Outlined.DeleteForever)
        }
    }
}

@Composable
fun EvaluatePanel(app: AppState) {
    Panel {
        SectionTitle("Evaluate Radix")
        Text("A short questionnaire (about 3 minutes) on how useful, easy and trustworthy Radix is. Your answers help improve it.",
            Modifier.padding(top = 6.dp, bottom = 14.dp), style = Type.Small, color = P.muted)
        AppButton("Answer the questionnaire", { app.nav.go(Route.Evaluate) }, kind = ButtonKind.SECONDARY, icon = Icons.Rounded.RateReview)
    }
}

@Composable
fun AccountDialogs(vm: AccountExtrasViewModel) {
    PrivacyNoticeDialog(vm.showNotice) { vm.showNotice = false }
    Modal(vm.deleting, { vm.deleting = false; vm.deletePassword = "" }) {
        Text("Delete your account?", style = Type.H3, color = P.ink)
        Text("This removes your account, folders, checklist answers, notes, situation answers, notifications and evaluation answers. " +
            "It can't be undone. The activity log keeps your username next to past actions, so the record stays complete.",
            style = Type.Body, color = P.muted)
        TextInput(vm.deletePassword, { vm.deletePassword = it }, "Your password", password = true, onSubmit = vm::delete)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
            AppButton("Cancel", { vm.deleting = false; vm.deletePassword = "" }, kind = ButtonKind.GHOST)
            AppButton("Delete everything", vm::delete, kind = ButtonKind.DANGER)
        }
    }
}
