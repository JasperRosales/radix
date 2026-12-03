package com.reqtree.ui.auth

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.reqtree.domain.model.User
import com.reqtree.ui.core.AppState
import com.reqtree.ui.core.ViewModel
import com.reqtree.ui.core.userMessage

enum class AuthMode { SIGN_IN, REGISTER, RECOVER, SETUP }

/** A recovery code to show once, and who to sign in after it's acknowledged. */
data class IssuedCode(val code: String, val signIn: User?, val title: String)

class AuthViewModel(app: AppState) : ViewModel(app) {
    var mode by mutableStateOf(if (app.needsSetup) AuthMode.SETUP else AuthMode.SIGN_IN)
        private set
    var fullName by mutableStateOf("")
    var username by mutableStateOf("")
    var email by mutableStateOf("")
    var password by mutableStateOf("")
    var confirm by mutableStateOf("")
    var code by mutableStateOf("")
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var issued by mutableStateOf<IssuedCode?>(null)
        private set

    private val auth get() = app.container.auth

    fun switch(to: AuthMode) {
        mode = to
        error = null
        password = ""; confirm = ""; code = ""
    }

    fun submit() {
        if (busy) return
        busy = true
        error = null
        val m = mode
        launch(
            work = {
                when (m) {
                    AuthMode.SIGN_IN -> Result.SignedIn(auth.login(username, password))
                    AuthMode.REGISTER -> auth.register(fullName, username, email, password, confirm)
                        .let { Result.Issued(IssuedCode(it.recoveryCode, it.user, "Welcome, ${it.user.firstName}")) }
                    AuthMode.SETUP -> auth.createFirstAdministrator(fullName, username, password, confirm)
                        .let { Result.Issued(IssuedCode(it.recoveryCode, it.user, "Your administrator account is ready")) }
                    AuthMode.RECOVER -> auth.recover(username, code, password, confirm)
                        .let { Result.Issued(IssuedCode(it, null, "Password changed")) }
                }
            },
            onError = { busy = false; error = it.userMessage() },
        ) { result ->
            busy = false
            when (result) {
                is Result.SignedIn -> app.signIn(result.user)
                is Result.Issued -> issued = result.code
            }
        }
    }

    /** After the person has saved their code: sign in, or go back to the sign-in form. */
    fun acknowledge() {
        val done = issued ?: return
        issued = null
        if (done.signIn != null) app.signIn(done.signIn)
        else { switch(AuthMode.SIGN_IN); app.toasts.success("Sign in with your new password.") }
    }

    private sealed interface Result {
        data class SignedIn(val user: User) : Result
        data class Issued(val code: IssuedCode) : Result
    }
}
