package com.radix.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.radix.domain.model.ActivityEntry
import com.radix.domain.model.Permission
import com.radix.ui.components.AppButton
import com.radix.ui.components.Avatar
import com.radix.ui.components.ButtonKind
import com.radix.ui.components.Hairline
import com.radix.ui.components.Modal
import com.radix.ui.components.PageHeader
import com.radix.ui.components.Panel
import com.radix.ui.components.SectionTitle
import com.radix.ui.components.TextInput
import com.radix.ui.core.AppState
import com.radix.ui.core.Format
import com.radix.ui.core.ViewModel
import com.radix.ui.core.rememberViewModel
import com.radix.ui.theme.P
import com.radix.ui.theme.Type
import com.radix.ui.tree.Callout

class AccountViewModel(app: AppState) : ViewModel(app) {
    private val user get() = app.user!!
    var fullName by mutableStateOf(user.fullName)
    var email by mutableStateOf(user.email.orEmpty())
    var current by mutableStateOf("")
    var next by mutableStateOf("")
    var confirm by mutableStateOf("")
    var codePassword by mutableStateOf("")
    var newCode by mutableStateOf<String?>(null)
    var askCode by mutableStateOf(false)
    var history by mutableStateOf<List<ActivityEntry>>(emptyList())
        private set

    init { refresh() }

    private fun refresh() = launch({ app.container.activity.forUser(user.id, 12) }) { history = it }

    fun saveProfile() = launch({ app.container.auth.updateProfile(user, fullName, email) }) {
        app.updateUser(it); app.toasts.success("Profile saved."); refresh()
    }

    fun changePassword() = launch({ app.container.auth.changePassword(user, current, next, confirm) }) {
        app.updateUser(it); current = ""; next = ""; confirm = ""
        app.toasts.success("Password changed."); refresh()
    }

    fun issueCode() = launch({ app.container.auth.newRecoveryCode(user, codePassword) }) {
        newCode = it; codePassword = ""; askCode = false; refresh()
    }
}

@Composable
fun AccountScreen(app: AppState) {
    val vm = rememberViewModel { AccountViewModel(app) }
    val extras = rememberViewModel { AccountExtrasViewModel(app) }
    val user = app.user ?: return
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(40.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            PageHeader("Account", "Signed in as @${user.username} · ${user.role.label}")
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    Panel {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Avatar(user.initials, 52)
                            Column {
                                Text(user.fullName, style = Type.H3, color = P.ink)
                                Text("Member since ${Format.date(user.createdAt)}", style = Type.Small, color = P.muted)
                            }
                        }
                        Box(Modifier.padding(top = 18.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                TextInput(vm.fullName, { vm.fullName = it }, "Full name")
                                TextInput(vm.email, { vm.email = it }, "Email (optional)")
                                AppButton("Save profile", vm::saveProfile)
                            }
                        }
                    }
                    Panel {
                        SectionTitle("Recovery code")
                        Text("A recovery code lets you reset a forgotten password. Making a new one replaces the old one.",
                            Modifier.padding(vertical = 10.dp), style = Type.Body, color = P.muted)
                        AppButton("Make a new recovery code", { vm.askCode = true }, kind = ButtonKind.SECONDARY, icon = Icons.Outlined.Key)
                    }
                    if (user.can(Permission.TRACK_PROGRESS)) SituationAnswers(extras)
                    EvaluatePanel(app)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    Panel {
                        SectionTitle("Change password")
                        Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            TextInput(vm.current, { vm.current = it }, "Current password", password = true)
                            TextInput(vm.next, { vm.next = it }, "New password", password = true, help = "At least 8 characters, with letters and numbers.")
                            TextInput(vm.confirm, { vm.confirm = it }, "Type it again", password = true, onSubmit = vm::changePassword)
                            AppButton("Change password", vm::changePassword)
                        }
                    }
                    PrivacyPanel(extras, user)
                    Panel {
                        SectionTitle("Recent account activity")
                        Column(Modifier.padding(top = 8.dp)) {
                            vm.history.forEachIndexed { i, e ->
                                if (i > 0) Hairline()
                                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(e.details, Modifier.weight(1f), style = Type.Small, color = if (e.action.endsWith("FAILED")) P.blocked else P.ink)
                                    Text(Format.relative(e.at), style = Type.Small, color = P.muted)
                                }
                            }
                        }
                    }
                }
            }
        }
        AccountDialogs(extras)
        Modal(vm.askCode, { vm.askCode = false }) {
            Text("Confirm it's you", style = Type.H3, color = P.ink)
            Text("Enter your password to make a new recovery code.", style = Type.Body, color = P.muted)
            TextInput(vm.codePassword, { vm.codePassword = it }, "Password", password = true, onSubmit = vm::issueCode)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                AppButton("Cancel", { vm.askCode = false }, kind = ButtonKind.GHOST)
                AppButton("Make code", vm::issueCode)
            }
        }
        Modal(vm.newCode != null, {}) {
            Text("Your new recovery code", style = Type.H3, color = P.ink)
            Callout(Icons.Outlined.Key, P.verify, P.verifyWash, vm.newCode.orEmpty())
            Text("Write it down. Your old code no longer works.", style = Type.Body, color = P.muted)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { AppButton("Done", { vm.newCode = null }) }
        }
    }
}

/** Shown after an administrator issued a temporary password. */
@Composable
fun ForcePasswordChange(app: AppState) {
    val vm = rememberViewModel { AccountViewModel(app) }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Panel(Modifier.widthIn(max = 460.dp).padding(24.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Choose your own password", style = Type.H2, color = P.ink)
                Text("You signed in with a temporary password from an administrator. Replace it to continue.", style = Type.Body, color = P.muted)
                TextInput(vm.current, { vm.current = it }, "Temporary password", password = true)
                TextInput(vm.next, { vm.next = it }, "New password", password = true, help = "At least 8 characters, with letters and numbers.")
                TextInput(vm.confirm, { vm.confirm = it }, "Type it again", password = true, onSubmit = vm::changePassword)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppButton("Save and continue", vm::changePassword)
                    AppButton("Sign out", { app.signOut() }, kind = ButtonKind.GHOST)
                }
            }
        }
    }
}
