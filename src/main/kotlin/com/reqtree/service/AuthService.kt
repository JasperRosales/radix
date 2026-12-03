package com.reqtree.service

import com.reqtree.data.repo.ActivityRepository
import com.reqtree.data.repo.UserRepository
import com.reqtree.domain.model.Permission
import com.reqtree.domain.model.Role
import com.reqtree.domain.model.User

/** A new account and the recovery code to show once. */
data class Registration(val user: User, val recoveryCode: String)

/**
 * Sign-in, registration and password recovery. There is no email server, so recovery uses
 * a one-time recovery code given at registration, or a temporary password from an administrator.
 */
/** The administrator account every new installation starts with. Change its password from Account after signing in. */
object DefaultAdministrator {
    const val USERNAME = "Admin1101"
    const val PASSWORD = "Admin010101"
    const val EMAIL = "admin@gmail.com"
    const val FULL_NAME = "Administrator"
}

class AuthService(
    private val users: UserRepository,
    private val activity: ActivityRepository,
    private val hasher: PasswordHasher,
    private val clock: Clock,
) {
    /**
     * Creates the built-in administrator when the database has no administrator at all (a new
     * installation). Returns true if it was created. Existing administrators are never touched.
     */
    fun ensureDefaultAdministrator(): Boolean {
        if (users.count(Role.ADMINISTRATOR) > 0 || users.byUsername(DefaultAdministrator.USERNAME) != null) return false
        val a = DefaultAdministrator
        val id = users.create(a.USERNAME, a.FULL_NAME, a.EMAIL, Role.ADMINISTRATOR, hasher.hash(a.PASSWORD), null, false, clock.now())
        activity.log(id, a.USERNAME, "SETUP", "Created the built-in administrator account", clock.now())
        return true
    }

    fun register(fullName: String, username: String, email: String?, password: String, confirm: String): Registration =
        create(fullName, username, email, password, confirm, Role.APPLICANT, "REGISTER")

    private fun create(fullName: String, username: String, email: String?, password: String, confirm: String, role: Role, action: String): Registration {
        val name = Validation.fullName(fullName)
        val handle = Validation.username(username)
        val mail = Validation.email(email)
        Validation.password(password)
        if (password != confirm) fail("The two passwords don't match.")
        if (users.byUsername(handle) != null) fail("The username \"$handle\" is taken. Try another.")
        val code = Secrets.recoveryCode()
        val id = users.create(handle, name, mail, role, hasher.hash(password), hasher.hash(Secrets.normalizeCode(code)), false, clock.now())
        activity.log(id, handle, action, "Created ${role.label.lowercase()} account for $name", clock.now())
        return Registration(users.byId(id)!!, code)
    }

    fun login(username: String, password: String): User {
        if (username.isBlank() || password.isEmpty()) fail("Enter your username and password.")
        val stored = users.byUsername(username)
        if (stored == null || !hasher.matches(password, stored.passwordHash)) {
            activity.log(stored?.user?.id, username.trim(), "LOGIN_FAILED", "Wrong username or password", clock.now())
            fail("That username and password don't match. Check them and try again.")
        }
        if (!stored.user.active) {
            activity.log(stored.user.id, stored.user.username, "LOGIN_BLOCKED", "Account is deactivated", clock.now())
            fail("This account is deactivated. Ask an administrator to turn it back on.")
        }
        users.touchLogin(stored.user.id, clock.now())
        activity.log(stored.user.id, stored.user.username, "LOGIN", "Signed in as ${stored.user.role.label.lowercase()}", clock.now())
        return users.byId(stored.user.id)!!
    }

    fun logout(user: User) = activity.log(user.id, user.username, "LOGOUT", "Signed out", clock.now())

    /** Sets a new password with a recovery code, and returns a fresh code (the old one stops working). */
    fun recover(username: String, code: String, newPassword: String, confirm: String): String {
        val stored = users.byUsername(username) ?: fail("We couldn't find that username.")
        val hash = stored.recoveryHash ?: fail("This account has no recovery code. Ask an administrator to reset your password.")
        if (!hasher.matches(Secrets.normalizeCode(code), hash)) {
            activity.log(stored.user.id, stored.user.username, "RECOVERY_FAILED", "Wrong recovery code", clock.now())
            fail("That recovery code doesn't match. Codes look like 7KQ2-MW9D-XR4P.")
        }
        Validation.password(newPassword)
        if (newPassword != confirm) fail("The two passwords don't match.")
        users.updatePassword(stored.user.id, hasher.hash(newPassword), mustChange = false)
        val fresh = Secrets.recoveryCode()
        users.updateRecovery(stored.user.id, hasher.hash(Secrets.normalizeCode(fresh)))
        activity.log(stored.user.id, stored.user.username, "PASSWORD_RECOVERED", "Reset password with a recovery code", clock.now())
        return fresh
    }

    fun changePassword(user: User, current: String, newPassword: String, confirm: String): User {
        val stored = users.storedById(user.id) ?: fail("Your account no longer exists.")
        if (!hasher.matches(current, stored.passwordHash)) fail("Your current password isn't right.")
        Validation.password(newPassword)
        if (newPassword != confirm) fail("The two passwords don't match.")
        if (newPassword == current) fail("Choose a password you haven't used here.")
        users.updatePassword(user.id, hasher.hash(newPassword), mustChange = false)
        activity.log(user.id, user.username, "PASSWORD_CHANGED", "Changed password", clock.now())
        return users.byId(user.id)!!
    }

    fun newRecoveryCode(user: User, password: String): String {
        val stored = users.storedById(user.id) ?: fail("Your account no longer exists.")
        if (!hasher.matches(password, stored.passwordHash)) fail("Your password isn't right.")
        val code = Secrets.recoveryCode()
        users.updateRecovery(user.id, hasher.hash(Secrets.normalizeCode(code)))
        activity.log(user.id, user.username, "RECOVERY_CODE", "Generated a new recovery code", clock.now())
        return code
    }

    fun updateProfile(user: User, fullName: String, email: String?): User {
        users.updateProfile(user.id, Validation.fullName(fullName), Validation.email(email))
        activity.log(user.id, user.username, "PROFILE_UPDATED", "Updated name or email", clock.now())
        return users.byId(user.id)!!
    }

    // Administrator actions

    fun allUsers(admin: User): List<User> { admin.require(Permission.MANAGE_USERS); return users.all() }

    /** Creates an account with a temporary password the person must change at first sign-in. */
    fun createAccount(admin: User, fullName: String, username: String, email: String?, role: Role): Pair<User, String> {
        admin.require(Permission.MANAGE_USERS)
        val name = Validation.fullName(fullName)
        val handle = Validation.username(username)
        if (users.byUsername(handle) != null) fail("The username \"$handle\" is taken. Try another.")
        val temp = Secrets.temporaryPassword()
        val id = users.create(handle, name, Validation.email(email), role, hasher.hash(temp), null, true, clock.now())
        activity.log(admin.id, admin.username, "USER_CREATED", "Created ${role.label.lowercase()} account $handle", clock.now())
        return users.byId(id)!! to temp
    }

    fun resetPassword(admin: User, userId: Long): String {
        admin.require(Permission.MANAGE_USERS)
        val target = users.byId(userId) ?: fail("That account no longer exists.")
        val temp = Secrets.temporaryPassword()
        users.updatePassword(userId, hasher.hash(temp), mustChange = true)
        activity.log(admin.id, admin.username, "PASSWORD_RESET", "Issued a temporary password to ${target.username}", clock.now())
        return temp
    }

    fun setActive(admin: User, userId: Long, active: Boolean) {
        admin.require(Permission.MANAGE_USERS)
        if (userId == admin.id && !active) fail("You can't deactivate your own account.")
        val target = users.byId(userId) ?: fail("That account no longer exists.")
        if (!active && target.role == Role.ADMINISTRATOR && users.all().count { it.role == Role.ADMINISTRATOR && it.active } <= 1) {
            fail("Keep at least one active administrator.")
        }
        users.setActive(userId, active)
        activity.log(admin.id, admin.username, if (active) "USER_ACTIVATED" else "USER_DEACTIVATED", target.username, clock.now())
    }
}
