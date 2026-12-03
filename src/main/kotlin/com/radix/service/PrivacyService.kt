package com.radix.service

import com.radix.data.repo.ActivityRepository
import com.radix.data.repo.NotificationRepository
import com.radix.data.repo.UserRepository
import com.radix.domain.model.User
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * The applicant's right to see what Radix keeps about them (Data Privacy Act of 2012, RA 10173):
 * a readable JSON copy of their account, answers, folders, notifications and activity.
 */
class PrivacyService(
    private val users: UserRepository,
    private val preparations: PreparationService,
    private val notifications: NotificationRepository,
    private val activity: ActivityRepository,
    private val clock: Clock,
    private val folder: () -> File,
) {
    private val iso = DateTimeFormatter.ISO_OFFSET_DATE_TIME.withZone(ZoneId.systemDefault())
    private val stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm").withZone(ZoneId.systemDefault())

    fun exportMyData(user: User): File {
        val account = users.byId(user.id) ?: fail("Your account no longer exists.")
        fun time(ms: Long?) = ms?.let { Json.Str(iso.format(Instant.ofEpochMilli(it))) } ?: Json.Null
        val folders = preparations.folders(account).map { f ->
            val view = preparations.open(account, f.preparation.id)
            Json.Obj(
                "service" to Json.Str(f.detail.service.name),
                "agency" to Json.Str(f.detail.agency.name),
                "status" to Json.Str(f.preparation.status.label),
                "started" to time(f.preparation.createdAt),
                "note" to (f.preparation.note?.let { Json.Str(it) } ?: Json.Null),
                "answers" to Json.Obj(view.facts.map { (fact, v) -> fact.question to Json.Str(fact.label(v) ?: v) }),
                "requirements" to Json.Arr(view.states.mapNotNull { (rid, state) ->
                    view.analysis.node(rid)?.let { Json.Obj("requirement" to Json.Str(it.requirement.name), "your answer" to Json.Str(state.label)) }
                }),
            )
        }
        val doc = Json.Obj(
            "exported" to time(clock.now()),
            "account" to Json.Obj(
                "username" to Json.Str(account.username), "full name" to Json.Str(account.fullName),
                "email" to (account.email?.let { Json.Str(it) } ?: Json.Null), "role" to Json.Str(account.role.label),
                "created" to time(account.createdAt), "last sign-in" to time(account.lastLoginAt),
                "accepted privacy notice" to time(users.privacyAcceptedAt(account.id)),
                "password" to Json.Str("Stored only as a BCrypt hash; it can't be read back."),
            ),
            "situation" to Json.Obj(preparations.profileFacts(account).map { (fact, v) -> fact.question to Json.Str(fact.label(v) ?: v) }),
            "folders" to Json.Arr(folders),
            "notifications" to Json.Arr(notifications.forUser(account.id, 500).map {
                Json.Obj("title" to Json.Str(it.title), "message" to Json.Str(it.body), "sent" to time(it.createdAt), "read" to time(it.readAt))
            }),
            "activity" to Json.Arr(activity.forUser(account.id, 1000).map {
                Json.Obj("action" to Json.Str(it.action), "details" to Json.Str(it.details), "at" to time(it.at))
            }),
        )
        val file = File(folder(), "radix-my-data-${account.username}-${stamp.format(Instant.ofEpochMilli(clock.now()))}.json")
        file.parentFile.mkdirs()
        file.writeText(doc.render(0) + "\n")
        activity.log(account.id, account.username, "DATA_EXPORTED", "Saved a copy of their personal data", clock.now())
        return file
    }
}

/** Just enough JSON to write a readable export, without a library. */
sealed interface Json {
    fun render(indent: Int): String

    data class Str(val value: String) : Json {
        override fun render(indent: Int) = buildString {
            append('"')
            value.forEach { c ->
                when {
                    c == '"' -> append("\\\"")
                    c == '\\' -> append("\\\\")
                    c == '\n' -> append("\\n")
                    c == '\r' -> append("\\r")
                    c == '\t' -> append("\\t")
                    c < ' ' -> append("\\u%04x".format(c.code))
                    else -> append(c)
                }
            }
            append('"')
        }
    }

    data object Null : Json { override fun render(indent: Int) = "null" }

    class Arr(private val items: List<Json>) : Json {
        override fun render(indent: Int): String = if (items.isEmpty()) "[]" else
            items.joinToString(",\n", "[\n", "\n" + " ".repeat(indent) + "]") { " ".repeat(indent + 2) + it.render(indent + 2) }
    }

    class Obj(private val fields: List<Pair<String, Json>>) : Json {
        constructor(vararg fields: Pair<String, Json>) : this(fields.toList())

        override fun render(indent: Int): String = if (fields.isEmpty()) "{}" else
            fields.joinToString(",\n", "{\n", "\n" + " ".repeat(indent) + "}") { (k, v) -> " ".repeat(indent + 2) + Str(k).render(0) + ": " + v.render(indent + 2) }
    }
}
