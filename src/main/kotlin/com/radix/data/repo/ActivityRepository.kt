package com.radix.data.repo

import com.radix.data.db.Database
import com.radix.data.db.Row
import com.radix.domain.model.ActivityEntry
import com.radix.domain.model.LogIntegrity
import java.security.MessageDigest

interface ActivityRepository {
    fun log(userId: Long?, username: String?, action: String, details: String, at: Long)
    fun recent(limit: Int = 300, action: String? = null, query: String? = null): List<ActivityEntry>
    fun forUser(userId: Long, limit: Int = 50): List<ActivityEntry>
    fun actions(): List<String>
    /** Hashes entries written before the chain existed (databases from Requirement Tree). */
    fun seal(): Int
    /** Recomputes the chain from the first entry and reports the first one that no longer matches. */
    fun verify(): LogIntegrity
}

/**
 * The activity log is a hash chain: each entry stores SHA-256(previous hash + its own content), so
 * changing or deleting an old entry outside the app breaks every hash after it. The app itself never
 * edits or deletes entries. The account id is left out of the hash because deleting an account
 * clears it (the username stays).
 */
class SqliteActivityRepository(private val db: Database) : ActivityRepository {
    private val map = { r: Row ->
        ActivityEntry(r.long("id"), r.longOrNull("user_id"), r.stringOrNull("username"), r.string("action"), r.string("details"), r.long("at"),
            r.stringOrNull("chain_hash"))
    }

    override fun log(userId: Long?, username: String?, action: String, details: String, at: Long) = db.transaction {
        val previous = db.single("SELECT chain_hash FROM activity_logs ORDER BY id DESC LIMIT 1") { it.stringOrNull("chain_hash") } ?: GENESIS
        db.update(
            "INSERT INTO activity_logs(user_id, username, action, details, at, chain_hash) VALUES(?,?,?,?,?,?)",
            userId, username, action, details, at, hash(previous, username, action, details, at),
        )
        Unit
    }

    override fun recent(limit: Int, action: String?, query: String?): List<ActivityEntry> {
        val like = query?.trim()?.takeIf { it.isNotEmpty() }?.let { "%$it%" }
        return db.query(
            """SELECT * FROM activity_logs WHERE (? IS NULL OR action = ?)
               AND (? IS NULL OR details LIKE ? OR username LIKE ?) ORDER BY at DESC, id DESC LIMIT ?""",
            action, action, like, like, like, limit, map = map,
        )
    }

    override fun forUser(userId: Long, limit: Int) =
        db.query("SELECT * FROM activity_logs WHERE user_id = ? ORDER BY at DESC, id DESC LIMIT ?", userId, limit, map = map)

    override fun actions() = db.query("SELECT DISTINCT action FROM activity_logs ORDER BY action") { it.string("action") }

    override fun seal(): Int = db.transaction {
        if (db.count("SELECT COUNT(*) n FROM activity_logs WHERE chain_hash IS NULL") == 0) return@transaction 0
        var previous = GENESIS
        var sealed = 0
        rows().forEach { row ->
            val stored = row.hash
            if (stored == null) {
                val h = hash(previous, row.username, row.action, row.details, row.at)
                db.update("UPDATE activity_logs SET chain_hash = ? WHERE id = ?", h, row.id)
                previous = h; sealed++
            } else previous = stored
        }
        sealed
    }

    override fun verify(): LogIntegrity {
        var previous = GENESIS
        var count = 0
        var lastId: Long? = null
        for (row in rows()) {
            count++
            val expected = hash(previous, row.username, row.action, row.details, row.at)
            if (row.hash != expected) return LogIntegrity(count, row.id, null)
            previous = expected
            lastId = row.id
        }
        return LogIntegrity(count, null, previous.takeIf { count > 0 }, lastId)
    }

    private class ChainRow(val id: Long, val username: String?, val action: String, val details: String, val at: Long, val hash: String?)

    private fun rows() = db.query("SELECT id, username, action, details, at, chain_hash FROM activity_logs ORDER BY id") {
        ChainRow(it.long("id"), it.stringOrNull("username"), it.string("action"), it.string("details"), it.long("at"), it.stringOrNull("chain_hash"))
    }

    companion object {
        private const val GENESIS = "radix-activity-log"

        fun hash(previous: String, username: String?, action: String, details: String, at: Long): String {
            val digest = MessageDigest.getInstance("SHA-256")
            listOf(previous, username ?: "", action, details, at.toString()).forEach {
                digest.update(it.toByteArray(Charsets.UTF_8)); digest.update(0)
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
