package com.radix.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import com.radix.domain.model.Permission
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.radix.domain.model.Role
import com.radix.domain.model.User
import com.radix.ui.components.AppButton
import com.radix.ui.components.Avatar
import com.radix.ui.components.ButtonKind
import com.radix.ui.components.Chip
import com.radix.ui.components.ChoiceRow
import com.radix.ui.components.Hairline
import com.radix.ui.components.IconAction
import com.radix.ui.components.Modal
import com.radix.ui.components.PageHeader
import com.radix.ui.components.Panel
import com.radix.ui.components.TextInput
import com.radix.ui.components.Toggle
import com.radix.ui.core.AppState
import com.radix.ui.core.Format
import com.radix.ui.core.ViewModel
import com.radix.ui.core.rememberViewModel
import com.radix.ui.theme.Fonts
import com.radix.ui.theme.P
import com.radix.ui.theme.Type

class UsersViewModel(app: AppState) : ViewModel(app) {
    var users by mutableStateOf<List<User>?>(null); private set
    var query by mutableStateOf("")
    var role by mutableStateOf<Role?>(null)
    var creating by mutableStateOf(false)
    var name by mutableStateOf("")
    var username by mutableStateOf("")
    var email by mutableStateOf("")
    var newRole by mutableStateOf(Role.APPLICANT)
    var error by mutableStateOf<String?>(null)
    /** A temporary password to hand over, with who it's for. Shown once. */
    var issued by mutableStateOf<Pair<String, String>?>(null)
    var showRoles by mutableStateOf(false)
    private val admin get() = app.user!!

    fun load() = launch({ app.container.auth.allUsers(admin) }) { users = it }

    fun create() = launch({ app.container.auth.createAccount(admin, name, username, email, newRole) }, onError = { error = it.message }) { (u, temp) ->
        creating = false; name = ""; username = ""; email = ""; error = null
        issued = u.fullName to temp; load()
    }

    fun reset(u: User) = launch({ app.container.auth.resetPassword(admin, u.id) }) { temp -> issued = u.fullName to temp }

    fun setActive(u: User, active: Boolean) = launch({ app.container.auth.setActive(admin, u.id, active) }) {
        app.toasts.success(if (active) "${u.fullName} can sign in again." else "${u.fullName} can no longer sign in."); load()
    }

    fun shown() = users.orEmpty().filter {
        (role == null || it.role == role) && (query.isBlank() || it.fullName.contains(query, true) || it.username.contains(query, true))
    }
}

@Composable
fun UsersScreen(app: AppState) {
    val vm = rememberViewModel { UsersViewModel(app) }
    LaunchedEffect(app.revision) { vm.load() }
    val all = vm.users ?: return
    val clipboard = LocalClipboardManager.current
    Column(Modifier.fillMaxSize().padding(40.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        PageHeader("Users", "Applicants register themselves. Create accounts here for editors and administrators, or for people who can't register.") {
            AppButton("Roles and permissions", { vm.showRoles = true }, kind = ButtonKind.SECONDARY, icon = Icons.Outlined.AdminPanelSettings)
            AppButton("Create account", { vm.creating = true }, icon = Icons.Rounded.PersonAdd)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextInput(vm.query, { vm.query = it }, null, Modifier.width(300.dp), placeholder = "Search by name or username", leading = Icons.Rounded.Search)
            Chip("Everyone (${all.size})", vm.role == null, { vm.role = null })
            Role.entries.forEach { r -> Chip("${r.label}s (${all.count { it.role == r }})", vm.role == r, { vm.role = if (vm.role == r) null else r }) }
        }
        Panel(Modifier.fillMaxWidth().weight(1f), padding = PaddingValues(8.dp)) {
            LazyColumn {
                items(vm.shown(), key = { it.id }) { u ->
                    val me = u.id == app.user?.id
                    Row(Modifier.animateItem().fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp).alpha(if (u.active) 1f else 0.55f),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Avatar(u.initials, 40)
                        Column(Modifier.weight(1f)) {
                            Text(u.fullName + if (me) " (you)" else "", style = Type.BodyStrong, color = P.ink)
                            Text("@${u.username} · ${u.role.label}" + (u.email?.let { " · $it" } ?: ""), style = Type.Small, color = P.muted)
                        }
                        Column(Modifier.width(200.dp)) {
                            Text(u.lastLoginAt?.let { "Last signed in ${Format.relative(it)}" } ?: "Never signed in", style = Type.Small, color = P.muted)
                            if (u.mustChangePassword) Text("Has a temporary password", style = Type.Tiny, color = P.pending)
                        }
                        IconAction(Icons.Outlined.LockReset, "Issue a temporary password", { vm.reset(u) }, enabled = !me)
                        if (me) Text("Signed in", Modifier.width(130.dp), style = Type.Small, color = P.muted)
                        else Toggle(u.active, { vm.setActive(u, it) }, if (u.active) "Active" else "Inactive", Modifier.width(130.dp))
                    }
                    Hairline(Modifier.padding(horizontal = 14.dp))
                }
            }
        }
    }
    Modal(vm.creating, { vm.creating = false }, width = 520.dp) {
        Text("Create an account", style = Type.H2, color = P.ink)
        Text("They'll get a temporary password and choose their own when they first sign in.", style = Type.Body, color = P.muted)
        TextInput(vm.name, { vm.name = it }, "Full name")
        TextInput(vm.username, { vm.username = it }, "Username")
        TextInput(vm.email, { vm.email = it }, "Email (optional)")
        ChoiceRow(Role.entries, vm.newRole, { vm.newRole = it }, { it.label })
        Text(vm.newRole.summary, style = Type.Small, color = P.muted)
        vm.error?.let { Text(it, style = Type.Small, color = P.blocked) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
            AppButton("Cancel", { vm.creating = false }, kind = ButtonKind.GHOST)
            AppButton("Create account", vm::create)
        }
    }
    RolesMatrix(vm.showRoles) { vm.showRoles = false }
    val issued = vm.issued
    Modal(issued != null, { vm.issued = null }, width = 480.dp) {
        Text("Temporary password", style = Type.H2, color = P.ink)
        Text("Give this to ${issued?.first} in person. It's shown only once, and they must change it when they sign in.", style = Type.Body, color = P.muted)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(issued?.second.orEmpty(), style = Type.H2.copy(fontFamily = Fonts.Sans), color = P.ink)
            IconAction(Icons.Rounded.ContentCopy, "Copy", { clipboard.setText(AnnotatedString(issued?.second.orEmpty())); app.toasts.success("Copied.") })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { AppButton("Done", { vm.issued = null }) }
    }
}

/** Who may do what. Every check in the services uses these same permissions, so this table is the rule. */
@Composable
private fun RolesMatrix(visible: Boolean, onDismiss: () -> Unit) {
    Modal(visible, onDismiss, width = 760.dp) {
        Text("Roles and permissions", style = Type.H2, color = P.ink)
        Text("Each role grants a fixed set of permissions. The app checks them on every action, not just by hiding buttons.", style = Type.Body, color = P.muted)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Text("Permission", Modifier.weight(1f), style = Type.SmallStrong, color = P.muted)
            Role.entries.forEach { Text(it.label, Modifier.width(110.dp), style = Type.SmallStrong, color = P.muted) }
        }
        Column {
            Permission.entries.forEachIndexed { i, perm ->
                if (i > 0) Hairline()
                Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(perm.label, Modifier.weight(1f), style = Type.Small, color = P.ink)
                    Role.entries.forEach { role ->
                        Box(Modifier.width(110.dp)) {
                            if (perm in role.grants) Icon(Icons.Rounded.Check, "Allowed", Modifier.size(18.dp), tint = P.done)
                            else Text("—", style = Type.Small, color = P.faint)
                        }
                    }
                }
            }
        }
        Role.entries.forEach { Text("${it.label}: ${it.summary}", style = Type.Small, color = P.muted) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { AppButton("Close", onDismiss) }
    }
}
