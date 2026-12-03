package com.reqtree.domain.model

/** What a signed-in person may do. Each role grants its own set. */
enum class Permission {
    BROWSE_SERVICES, TRACK_PROGRESS, RECEIVE_REMINDERS,
    MANAGE_SERVICES, MANAGE_REQUIREMENTS, VERIFY_SOURCES,
    MANAGE_USERS, VIEW_ACTIVITY, SEND_ANNOUNCEMENTS, VIEW_REPORTS,
}

enum class Role(val label: String) { APPLICANT("Applicant"), ADMINISTRATOR("Administrator") }

/**
 * Common account data. The password hash never leaves the data layer, so it is not
 * part of the domain object (encapsulation); roles differ by the permissions they grant.
 */
sealed class User(
    val id: Long,
    val username: String,
    val fullName: String,
    val email: String?,
    val active: Boolean,
    val mustChangePassword: Boolean,
    val createdAt: Long,
    val lastLoginAt: Long?,
) {
    abstract val role: Role
    protected abstract val permissions: Set<Permission>

    fun can(permission: Permission): Boolean = permission in permissions

    val firstName: String get() = fullName.trim().substringBefore(' ').ifBlank { username }

    val initials: String
        get() = fullName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            .let { parts -> (parts.firstOrNull()?.take(1).orEmpty() + parts.drop(1).lastOrNull()?.take(1).orEmpty()) }
            .uppercase().ifBlank { username.take(2).uppercase() }
}

class Applicant(
    id: Long, username: String, fullName: String, email: String?, active: Boolean,
    mustChangePassword: Boolean, createdAt: Long, lastLoginAt: Long?,
) : User(id, username, fullName, email, active, mustChangePassword, createdAt, lastLoginAt) {
    override val role = Role.APPLICANT
    override val permissions = setOf(Permission.BROWSE_SERVICES, Permission.TRACK_PROGRESS, Permission.RECEIVE_REMINDERS)
}

class Administrator(
    id: Long, username: String, fullName: String, email: String?, active: Boolean,
    mustChangePassword: Boolean, createdAt: Long, lastLoginAt: Long?,
) : User(id, username, fullName, email, active, mustChangePassword, createdAt, lastLoginAt) {
    override val role = Role.ADMINISTRATOR
    override val permissions = Permission.entries.toSet() - Permission.TRACK_PROGRESS - Permission.RECEIVE_REMINDERS
}

/** Builds the right subclass for a stored role. */
fun userOf(
    role: Role, id: Long, username: String, fullName: String, email: String?, active: Boolean,
    mustChangePassword: Boolean, createdAt: Long, lastLoginAt: Long?,
): User = when (role) {
    Role.APPLICANT -> Applicant(id, username, fullName, email, active, mustChangePassword, createdAt, lastLoginAt)
    Role.ADMINISTRATOR -> Administrator(id, username, fullName, email, active, mustChangePassword, createdAt, lastLoginAt)
}
