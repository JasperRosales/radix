package com.radix.ui.account

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.unit.dp
import com.radix.data.db.AppPaths
import com.radix.service.AuthService
import com.radix.ui.components.AppButton
import com.radix.ui.components.LinkText
import com.radix.ui.components.Modal
import com.radix.ui.core.AppState
import com.radix.ui.theme.P
import com.radix.ui.theme.Type

/** The privacy notice, in the order people ask about it: what, why, where, who, your rights, protection. */
val PrivacyNotice: List<Pair<String, String>> = listOf(
    "What Radix keeps" to "Your name, username and (if you give one) email; your password and recovery code, stored only as BCrypt " +
        "hashes that can't be turned back into the original; your folders: which requirements you have, notes you write and your answers " +
        "about your situation (such as civil status), all optional; notifications; your evaluation answers if you give them; and an activity " +
        "log of actions such as signing in or starting a folder.",
    "Why" to "To work out the requirements that apply to you, in the right order, and to remind you about what's left. The activity log " +
        "is kept for security and accountability.",
    "Where" to "In a database file on this computer (${AppPaths.database.path}). Radix doesn't send your information over the internet.",
    "Who can see it" to "You. Administrators manage accounts (they see names, usernames, email and last sign-in), read the activity log, " +
        "which shows actions such as starting a folder for a service or answering a situation question (the question, not your answer), " +
        "and see totals across all applicants. Radix doesn't show them your checklist answers, notes or situation answers.",
    "Your rights (Data Privacy Act of 2012, RA 10173)" to "From Account you can download a copy of everything Radix keeps about you, correct " +
        "your name and email, and delete your account with its folders and answers. Activity log entries keep your username and the action " +
        "after deletion, so that the record of what happened stays complete.",
    "How it's protected" to "Five wrong passwords in a row lock the account for ${AuthService.LOCK_MINUTES} minutes. Radix signs out after " +
        "${AppState.IDLE_MINUTES} minutes without activity. On Linux and macOS only your computer account can read the database file; on Windows " +
        "it lives in your own profile folder. The file isn't encrypted, so keep the computer's own sign-in and disk encryption turned on.",
)

@Composable
fun PrivacyNoticeDialog(visible: Boolean, onDismiss: () -> Unit) {
    Modal(visible, onDismiss, width = 620.dp) {
        Text("Privacy notice", style = Type.H2, color = P.ink)
        Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PrivacyNotice.forEach { (title, body) ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(title, style = Type.SmallStrong, color = P.ink)
                    Text(body, style = Type.Small, color = P.muted)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { AppButton("Close", onDismiss) }
    }
}

/** "I've read and accept the privacy notice", with a link that opens it. */
@Composable
fun ConsentRow(checked: Boolean, onChange: (Boolean) -> Unit, onRead: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Checkbox(checked, onChange, colors = CheckboxDefaults.colors(checkedColor = P.guilloche, uncheckedColor = P.faint, checkmarkColor = P.sheet))
        Text("I've read and accept the ", Modifier.clickable { onChange(!checked) }.pointerHoverIcon(PointerIcon.Hand), style = Type.Small, color = P.ink)
        LinkText("privacy notice", onRead)
    }
}
