package com.radix.data.repo

import com.radix.data.db.Database
import com.radix.domain.model.ChangeEntity
import com.radix.domain.model.ChangeRecord

/** The update history of services and requirements. Rows are only ever added. */
interface HistoryRepository {
    fun add(entity: ChangeEntity, entityId: Long, entityName: String, userId: Long?, username: String?, summary: String, details: List<String>, at: Long)
    /** Changes to one service, and to any of [requirementIds] (the requirements it uses), newest first. */
    fun forService(serviceId: Long, requirementIds: Collection<Long>, limit: Int = 100): List<ChangeRecord>
    fun forRequirement(requirementId: Long, limit: Int = 50): List<ChangeRecord>
    fun recent(limit: Int = 50): List<ChangeRecord>
}

class SqliteHistoryRepository(private val db: Database) : HistoryRepository {
    private val select = "SELECT h.*, u.full_name AS by_name FROM change_history h LEFT JOIN users u ON u.id = h.user_id"

    private fun map(r: com.radix.data.db.Row) = ChangeRecord(
        r.long("id"), r.enum("entity"), r.long("entity_id"), r.string("entity_name"), r.longOrNull("user_id"),
        r.stringOrNull("username"), r.stringOrNull("by_name"), r.string("summary"),
        r.string("details").split('\n').filter { it.isNotBlank() }, r.long("at"),
    )

    override fun add(entity: ChangeEntity, entityId: Long, entityName: String, userId: Long?, username: String?, summary: String, details: List<String>, at: Long) {
        db.update(
            "INSERT INTO change_history(entity, entity_id, entity_name, user_id, username, summary, details, at) VALUES(?,?,?,?,?,?,?,?)",
            entity, entityId, entityName, userId, username, summary, details.joinToString("\n") { it.replace('\n', ' ') }, at,
        )
    }

    override fun forService(serviceId: Long, requirementIds: Collection<Long>, limit: Int): List<ChangeRecord> {
        val ids = requirementIds.toList()
        val marks = if (ids.isEmpty()) "NULL" else ids.joinToString(",") { "?" }
        return db.query(
            """$select WHERE (h.entity = 'SERVICE' AND h.entity_id = ?) OR (h.entity = 'REQUIREMENT' AND h.entity_id IN ($marks))
               ORDER BY h.at DESC, h.id DESC LIMIT ?""",
            serviceId, *ids.toTypedArray(), limit, map = ::map,
        )
    }

    override fun forRequirement(requirementId: Long, limit: Int) = db.query(
        "$select WHERE h.entity = 'REQUIREMENT' AND h.entity_id = ? ORDER BY h.at DESC, h.id DESC LIMIT ?", requirementId, limit, map = ::map,
    )

    override fun recent(limit: Int) = db.query("$select ORDER BY h.at DESC, h.id DESC LIMIT ?", limit, map = ::map)
}
