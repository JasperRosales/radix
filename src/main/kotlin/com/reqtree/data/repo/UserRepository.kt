package com.reqtree.data.repo

import com.reqtree.data.db.Database
import com.reqtree.data.db.Row
import com.reqtree.domain.model.Role
import com.reqtree.domain.model.User
import com.reqtree.domain.model.userOf

/** A user with the secrets only the authentication service may see. */
class StoredUser(val user: User, val passwordHash: String, val recoveryHash: String?)

interface UserRepository {
    fun byId(id: Long): User?
    fun byUsername(username: String): StoredUser?
    fun storedById(id: Long): StoredUser?
    fun all(): List<User>
    fun count(role: Role): Int
    fun create(username: String, fullName: String, email: String?, role: Role, passwordHash: String, recoveryHash: String?, mustChange: Boolean, at: Long): Long
    fun updatePassword(id: Long, passwordHash: String, mustChange: Boolean)
    fun updateRecovery(id: Long, recoveryHash: String)
    fun updateProfile(id: Long, fullName: String, email: String?)
    fun setActive(id: Long, active: Boolean)
    fun touchLogin(id: Long, at: Long)
    fun activeApplicantIds(): List<Long>
}

class SqliteUserRepository(private val db: Database) : UserRepository {
    private val columns = "id, username, full_name, email, role, password_hash, recovery_hash, active, must_change, created_at, last_login_at"

    private fun map(r: Row): User = userOf(
        r.enum<Role>("role"), r.long("id"), r.string("username"), r.string("full_name"), r.stringOrNull("email"),
        r.bool("active"), r.bool("must_change"), r.long("created_at"), r.longOrNull("last_login_at"),
    )

    private fun mapStored(r: Row) = StoredUser(map(r), r.string("password_hash"), r.stringOrNull("recovery_hash"))

    override fun byId(id: Long) = db.single("SELECT $columns FROM users WHERE id = ?", id, map = ::map)

    override fun byUsername(username: String) =
        db.single("SELECT $columns FROM users WHERE username = ?", username.trim(), map = ::mapStored)

    override fun storedById(id: Long) = db.single("SELECT $columns FROM users WHERE id = ?", id, map = ::mapStored)

    override fun all() = db.query("SELECT $columns FROM users ORDER BY role DESC, full_name COLLATE NOCASE", map = ::map)

    override fun count(role: Role) = db.count("SELECT COUNT(*) n FROM users WHERE role = ?", role)

    override fun create(username: String, fullName: String, email: String?, role: Role, passwordHash: String, recoveryHash: String?, mustChange: Boolean, at: Long) =
        db.insert(
            "INSERT INTO users(username, full_name, email, role, password_hash, recovery_hash, must_change, created_at) VALUES(?,?,?,?,?,?,?,?)",
            username.trim(), fullName.trim(), email?.trim()?.ifBlank { null }, role, passwordHash, recoveryHash, mustChange, at,
        )

    override fun updatePassword(id: Long, passwordHash: String, mustChange: Boolean) {
        db.update("UPDATE users SET password_hash = ?, must_change = ? WHERE id = ?", passwordHash, mustChange, id)
    }

    override fun updateRecovery(id: Long, recoveryHash: String) {
        db.update("UPDATE users SET recovery_hash = ? WHERE id = ?", recoveryHash, id)
    }

    override fun updateProfile(id: Long, fullName: String, email: String?) {
        db.update("UPDATE users SET full_name = ?, email = ? WHERE id = ?", fullName.trim(), email?.trim()?.ifBlank { null }, id)
    }

    override fun setActive(id: Long, active: Boolean) {
        db.update("UPDATE users SET active = ? WHERE id = ?", active, id)
    }

    override fun touchLogin(id: Long, at: Long) {
        db.update("UPDATE users SET last_login_at = ? WHERE id = ?", at, id)
    }

    override fun activeApplicantIds() =
        db.query("SELECT id FROM users WHERE role = ? AND active = 1", Role.APPLICANT) { it.long("id") }
}
