package com.radix.domain.model

/** What a signed-in person may do. Each role grants its own set. */
enum class Permission(val label: String) {
    BROWSE_SERVICES("Browse services and requirements"),
    TRACK_PROGRESS("Keep folders and track progress"),
    RECEIVE_REMINDERS("Get folder reminders"),
    MANAGE_SERVICES("Add and edit services"),
    MANAGE_REQUIREMENTS("Add and edit requirements, prerequisites and alternatives"),
    VERIFY_SOURCES("Verify services against official sources"),
    MANAGE_USERS("Create, reset and deactivate accounts"),
    VIEW_ACTIVITY("Read the activity log"),
    SEND_ANNOUNCEMENTS("Send announcements"),
    VIEW_REPORTS("See the dashboard, reports and evaluation results"),
}

/**
 * Who someone is in the system. An editor maintains content but can't approve it: only an
 * administrator verifies a service, manages accounts or reads the activity log.
 */
enum class Role(val label: String, val summary: String, val grants: Set<Permission>) {
    APPLICANT(
        "Applicant", "Prepares their own documents. Sees only their own folders.",
        setOf(Permission.BROWSE_SERVICES, Permission.TRACK_PROGRESS, Permission.RECEIVE_REMINDERS),
    ),
    EDITOR(
        "Editor", "Keeps services and requirements up to date. Edits drop a verified service back to \"due for review\".",
        setOf(Permission.BROWSE_SERVICES, Permission.MANAGE_SERVICES, Permission.MANAGE_REQUIREMENTS),
    ),
    ADMINISTRATOR(
        "Administrator", "Verifies information, is responsible for services, manages accounts and reads the log.",
        Permission.entries.toSet() - Permission.TRACK_PROGRESS - Permission.RECEIVE_REMINDERS,
    ),
}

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
    protected open val permissions: Set<Permission> get() = role.grants

    fun can(permission: Permission): Boolean = permission in permissions

    /** Anyone who maintains the directory rather than preparing their own documents. */
    val isStaff: Boolean get() = role != Role.APPLICANT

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
}

class Editor(
    id: Long, username: String, fullName: String, email: String?, active: Boolean,
    mustChangePassword: Boolean, createdAt: Long, lastLoginAt: Long?,
) : User(id, username, fullName, email, active, mustChangePassword, createdAt, lastLoginAt) {
    override val role = Role.EDITOR
}

class Administrator(
    id: Long, username: String, fullName: String, email: String?, active: Boolean,
    mustChangePassword: Boolean, createdAt: Long, lastLoginAt: Long?,
) : User(id, username, fullName, email, active, mustChangePassword, createdAt, lastLoginAt) {
    override val role = Role.ADMINISTRATOR
}

/** Builds the right subclass for a stored role. */
fun userOf(
    role: Role, id: Long, username: String, fullName: String, email: String?, active: Boolean,
    mustChangePassword: Boolean, createdAt: Long, lastLoginAt: Long?,
): User = when (role) {
    Role.APPLICANT -> Applicant(id, username, fullName, email, active, mustChangePassword, createdAt, lastLoginAt)
    Role.EDITOR -> Editor(id, username, fullName, email, active, mustChangePassword, createdAt, lastLoginAt)
    Role.ADMINISTRATOR -> Administrator(id, username, fullName, email, active, mustChangePassword, createdAt, lastLoginAt)
}
