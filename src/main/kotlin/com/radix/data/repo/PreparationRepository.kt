package com.radix.data.repo

import com.radix.data.db.Database
import com.radix.data.db.Row
import com.radix.domain.model.ItemState
import com.radix.domain.model.Preparation
import com.radix.domain.model.PreparationStatus
import com.radix.domain.model.ProgressEntry
import com.radix.domain.model.ProgressEvent

interface PreparationRepository {
    fun create(userId: Long, serviceId: Long, at: Long): Long
    fun byId(id: Long): Preparation?
    fun forUser(userId: Long): List<Preparation>
    fun active(): List<Preparation>
    fun all(): List<Preparation>
    fun activeForServices(serviceIds: Collection<Long>): List<Preparation>
    fun entries(preparationId: Long): List<ProgressEntry>
    fun states(preparationId: Long): Map<Long, ItemState>
    /** Saves a new state and records the change in the folder's history. Returns false if nothing changed. */
    fun setState(preparationId: Long, requirementId: Long, state: ItemState, at: Long, note: String? = null): Boolean
    /** Every answer the user has given in any folder, oldest first: (folder, entry). */
    fun userEntries(userId: Long): List<ProgressEntry>
    fun events(preparationId: Long, limit: Int = 200): List<ProgressEvent>
    fun recentEvents(since: Long): List<ProgressEvent>
    fun setStatus(id: Long, status: PreparationStatus, at: Long)
    fun setNote(id: Long, note: String?, at: Long)
    fun markReminded(id: Long, at: Long)
    fun delete(id: Long)
}

class SqlitePreparationRepository(private val db: Database) : PreparationRepository {
    private fun map(r: Row) = Preparation(
        r.long("id"), r.long("user_id"), r.long("service_id"), r.enum("status"), r.stringOrNull("note"),
        r.long("created_at"), r.long("updated_at"), r.longOrNull("completed_at"), r.longOrNull("last_reminded_at"),
    )

    private fun event(r: Row) = ProgressEvent(
        r.long("id"), r.long("application_id"), r.long("requirement_id"), r.string("requirement_name"),
        r.stringOrNull("from_state")?.let { ItemState.valueOf(it) }, ItemState.valueOf(r.string("to_state")), r.long("at"),
        r.stringOrNull("note"),
    )

    override fun create(userId: Long, serviceId: Long, at: Long) = db.insert(
        "INSERT INTO applicant_applications(user_id, service_id, status, created_at, updated_at) VALUES(?,?,?,?,?)",
        userId, serviceId, PreparationStatus.ACTIVE, at, at,
    )

    override fun byId(id: Long) = db.single("SELECT * FROM applicant_applications WHERE id = ?", id, map = ::map)

    override fun forUser(userId: Long) =
        db.query("SELECT * FROM applicant_applications WHERE user_id = ? ORDER BY updated_at DESC", userId, map = ::map)

    override fun active() = db.query("SELECT * FROM applicant_applications WHERE status = ?", PreparationStatus.ACTIVE, map = ::map)

    override fun all() = db.query("SELECT * FROM applicant_applications ORDER BY created_at", map = ::map)

    override fun activeForServices(serviceIds: Collection<Long>): List<Preparation> {
        if (serviceIds.isEmpty()) return emptyList()
        val marks = serviceIds.joinToString(",") { "?" }
        return db.query(
            "SELECT * FROM applicant_applications WHERE status = 'ACTIVE' AND service_id IN ($marks)",
            *serviceIds.toTypedArray(), map = ::map,
        )
    }

    override fun entries(preparationId: Long) = db.query(
        "SELECT * FROM requirement_progress WHERE application_id = ?", preparationId,
    ) { ProgressEntry(it.long("application_id"), it.long("requirement_id"), it.enum("state"), it.stringOrNull("note"), it.long("updated_at")) }

    override fun states(preparationId: Long) = entries(preparationId).associate { it.requirementId to it.state }

    override fun setState(preparationId: Long, requirementId: Long, state: ItemState, at: Long, note: String?) = db.transaction {
        val previous = db.single(
            "SELECT state FROM requirement_progress WHERE application_id = ? AND requirement_id = ?", preparationId, requirementId,
        ) { ItemState.valueOf(it.string("state")) }
        if (previous == state || (previous == null && state == ItemState.PENDING)) return@transaction false
        db.update(
            """INSERT INTO requirement_progress(application_id, requirement_id, state, updated_at) VALUES(?,?,?,?)
               ON CONFLICT(application_id, requirement_id) DO UPDATE SET state = excluded.state, updated_at = excluded.updated_at""",
            preparationId, requirementId, state, at,
        )
        db.update(
            "INSERT INTO progress_events(application_id, requirement_id, from_state, to_state, at, note) VALUES(?,?,?,?,?,?)",
            preparationId, requirementId, previous, state, at, note,
        )
        db.update("UPDATE applicant_applications SET updated_at = ? WHERE id = ?", at, preparationId)
        true
    }

    override fun userEntries(userId: Long) = db.query(
        """SELECT p.* FROM requirement_progress p JOIN applicant_applications a ON a.id = p.application_id
           WHERE a.user_id = ? ORDER BY p.updated_at, p.application_id""", userId,
    ) { ProgressEntry(it.long("application_id"), it.long("requirement_id"), it.enum("state"), it.stringOrNull("note"), it.long("updated_at")) }

    override fun events(preparationId: Long, limit: Int) = db.query(
        """SELECT e.*, r.name AS requirement_name FROM progress_events e JOIN requirements r ON r.id = e.requirement_id
           WHERE e.application_id = ? ORDER BY e.at DESC, e.id DESC LIMIT ?""", preparationId, limit, map = ::event,
    )

    override fun recentEvents(since: Long) = db.query(
        """SELECT e.*, r.name AS requirement_name FROM progress_events e JOIN requirements r ON r.id = e.requirement_id
           WHERE e.at >= ? ORDER BY e.at""", since, map = ::event,
    )

    override fun setStatus(id: Long, status: PreparationStatus, at: Long) {
        db.update(
            "UPDATE applicant_applications SET status = ?, updated_at = ?, completed_at = ? WHERE id = ?",
            status, at, if (status == PreparationStatus.COMPLETED) at else null, id,
        )
    }

    override fun setNote(id: Long, note: String?, at: Long) {
        db.update("UPDATE applicant_applications SET note = ?, updated_at = ? WHERE id = ?", note?.ifBlank { null }, at, id)
    }

    override fun markReminded(id: Long, at: Long) {
        db.update("UPDATE applicant_applications SET last_reminded_at = ? WHERE id = ?", at, id)
    }

    override fun delete(id: Long) {
        db.update("DELETE FROM applicant_applications WHERE id = ?", id)
    }
}
