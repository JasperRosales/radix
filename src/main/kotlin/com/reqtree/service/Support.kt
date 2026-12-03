package com.reqtree.service

import com.reqtree.domain.model.Permission
import com.reqtree.domain.model.User
import org.mindrot.jbcrypt.BCrypt
import java.security.SecureRandom

/** A problem the person can fix; its message is shown as-is. */
class ActionError(message: String) : Exception(message)

fun fail(message: String): Nothing = throw ActionError(message)

fun User.require(permission: Permission) {
    if (!can(permission)) fail("Your account can't do that. Sign in as an administrator.")
}

/** Source of the current time, so tests and demo data can control it. */
fun interface Clock {
    fun now(): Long

    companion object {
        val system = Clock { System.currentTimeMillis() }
    }
}

class MutableClock(var time: Long) : Clock {
    override fun now() = time
}

/** Hashing for passwords and recovery codes. */
interface PasswordHasher {
    fun hash(secret: String): String
    fun matches(secret: String, hash: String): Boolean
}

class BCryptHasher(private val rounds: Int = 10) : PasswordHasher {
    override fun hash(secret: String): String = BCrypt.hashpw(secret, BCrypt.gensalt(rounds))
    override fun matches(secret: String, hash: String): Boolean = runCatching { BCrypt.checkpw(secret, hash) }.getOrDefault(false)
}

object Secrets {
    private val random = SecureRandom()
    // No 0/O, 1/I/L: easy to copy by hand.
    private const val ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"

    /** A recovery code like 7KQ2-MW9D-XR4P. */
    fun recoveryCode(): String = (0 until 3).joinToString("-") { (0 until 4).map { ALPHABET[random.nextInt(ALPHABET.length)] }.joinToString("") }

    fun normalizeCode(code: String) = code.uppercase().filter { it.isLetterOrDigit() }

    fun temporaryPassword(): String {
        val lower = "abcdefghjkmnpqrstuvwxyz"
        val body = (0 until 6).map { lower[random.nextInt(lower.length)] }.joinToString("")
        return body + (10 + random.nextInt(90)) + ALPHABET[random.nextInt(ALPHABET.length)]
    }
}

object Validation {
    private val username = Regex("^[A-Za-z0-9._-]{3,32}$")
    private val email = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

    fun fullName(value: String) = value.trim().also { if (it.length < 2) fail("Enter your full name.") }

    fun username(value: String) = value.trim().also {
        if (!username.matches(it)) fail("Usernames use 3 to 32 letters, numbers, dots, dashes or underscores.")
    }

    fun email(value: String?): String? = value?.trim()?.ifBlank { null }?.also {
        if (!email.matches(it)) fail("That email address doesn't look complete.")
    }

    fun password(value: String) {
        if (value.length < 8) fail("Use at least 8 characters for your password.")
        if (value.none { it.isLetter() } || value.none { it.isDigit() }) fail("Mix letters and numbers in your password.")
    }

    fun url(value: String?): String? = value?.trim()?.ifBlank { null }?.also {
        if (!it.startsWith("https://") && !it.startsWith("http://")) fail("Links must start with https:// or http://")
    }
}
