package com.reqtree.data.repo

import com.reqtree.data.db.Database
import com.reqtree.domain.model.ActivityEntry

interface ActivityRepository {
    fun log(userId: Long?, username: String?, action: String, details: String, at: Long)
    fun recent(limit: Int = 300, action: String? = null, query: String? = null): List<ActivityEntry>
    fun forUser(userId: Long, limit: Int = 50): List<ActivityEntry>
    fun actions(): List<String>
}

class SqliteActivityRepository(private val db: Database) : ActivityRepository {
    private val map = { r: com.reqtree.data.db.Row ->
        ActivityEntry(r.long("id"), r.longOrNull("user_id"), r.stringOrNull("username"), r.string("action"), r.string("details"), r.long("at"))
    }

    override fun log(userId: Long?, username: String?, action: String, details: String, at: Long) {
        db.update("INSERT INTO activity_logs(user_id, username, action, details, at) VALUES(?,?,?,?,?)", userId, username, action, details, at)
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
}
