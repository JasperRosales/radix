package com.reqtree.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.reqtree.ui.components.AppButton
import com.reqtree.ui.components.LinkText
import com.reqtree.ui.components.TextInput
import com.reqtree.ui.theme.P
import com.reqtree.ui.theme.Type
import com.reqtree.ui.tree.Callout

@Composable
fun AuthForm(vm: AuthViewModel, mode: AuthMode) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        val (title, lead) = when (mode) {
            AuthMode.SIGN_IN -> "Sign in" to "Pick up where you left off."
            AuthMode.REGISTER -> "Create your account" to "Save folders, track what you've prepared and get reminders."
            AuthMode.RECOVER -> "Reset your password" to "Use the recovery code you saved when you signed up."
            AuthMode.SETUP -> "Set up Requirement Tree" to "This is the first launch. Create the administrator account that manages the service directory."
        }
        Text(title, style = Type.H1, color = P.ink)
        Text(lead, style = Type.Body, color = P.muted)
        vm.error?.let { Callout(Icons.Outlined.Lock, P.blocked, P.blockedWash, it) }

        if (mode == AuthMode.REGISTER || mode == AuthMode.SETUP) {
            TextInput(vm.fullName, { vm.fullName = it }, "Full name", placeholder = "Juan Dela Cruz", leading = Icons.Outlined.Badge)
        }
        TextInput(vm.username, { vm.username = it }, "Username", placeholder = "juandc", leading = Icons.Outlined.Person,
            onSubmit = vm::submit)
        if (mode == AuthMode.REGISTER) {
            TextInput(vm.email, { vm.email = it }, "Email (optional)", placeholder = "you@example.com", leading = Icons.Outlined.Email)
        }
        if (mode == AuthMode.RECOVER) {
            TextInput(vm.code, { vm.code = it }, "Recovery code", placeholder = "7KQ2-MW9D-XR4P", leading = Icons.Outlined.Key)
        }
        TextInput(
            vm.password, { vm.password = it }, if (mode == AuthMode.RECOVER) "New password" else "Password",
            password = true, leading = Icons.Outlined.Lock, onSubmit = vm::submit,
            help = if (mode == AuthMode.SIGN_IN) null else "At least 8 characters, with letters and numbers.",
        )
        if (mode != AuthMode.SIGN_IN) {
            TextInput(vm.confirm, { vm.confirm = it }, "Type it again", password = true, leading = Icons.Outlined.Lock, onSubmit = vm::submit)
        }
        AppButton(
            when (mode) {
                AuthMode.SIGN_IN -> "Sign in"
                AuthMode.REGISTER -> "Create account"
                AuthMode.RECOVER -> "Set new password"
                AuthMode.SETUP -> "Create administrator"
            },
            vm::submit, Modifier.fillMaxWidth(), busy = vm.busy,
        )
        when (mode) {
            AuthMode.SIGN_IN -> {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("New here? ", style = Type.Small, color = P.muted)
                    LinkText("Create an account", { vm.switch(AuthMode.REGISTER) })
                    Row(Modifier.weight(1f)) {}
                    LinkText("Forgot password?", { vm.switch(AuthMode.RECOVER) })
                }
            }
            AuthMode.REGISTER, AuthMode.RECOVER -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (mode == AuthMode.REGISTER) "Already registered? " else "Remembered it? ", style = Type.Small, color = P.muted)
                LinkText("Sign in", { vm.switch(AuthMode.SIGN_IN) })
            }
            AuthMode.SETUP -> Text(
                "Applicants create their own accounts from the sign-in screen. Lost recovery codes can only be replaced by an administrator.",
                style = Type.Small, color = P.muted,
            )
        }
    }
}
