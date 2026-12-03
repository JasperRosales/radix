package com.radix.data.repo

import com.radix.data.db.Database
import com.radix.domain.model.Fact

/**
 * An applicant's answers about their situation: profile answers (civil status) are shared by every
 * folder, folder answers ("getting this for someone else?") belong to one application.
 */
interface FactRepository {
    fun profile(userId: Long): Map<Fact, String>
    fun folder(preparationId: Long): Map<Fact, String>
    fun setProfile(userId: Long, fact: Fact, value: String?, at: Long)
    fun setFolder(preparationId: Long, fact: Fact, value: String?, at: Long)
}

class SqliteFactRepository(private val db: Database) : FactRepository {
    private fun read(sql: String, id: Long) = db.query(sql, id) { Fact.of(it.string("fact")) to it.string("value") }
        .mapNotNull { (f, v) -> f?.let { it to v } }.filter { (f, v) -> f.options.any { it.key == v } }.toMap()

    override fun profile(userId: Long) = read("SELECT fact, value FROM applicant_facts WHERE user_id = ?", userId)

    override fun folder(preparationId: Long) = read("SELECT fact, value FROM folder_facts WHERE application_id = ?", preparationId)

    override fun setProfile(userId: Long, fact: Fact, value: String?, at: Long) {
        if (value == null) db.update("DELETE FROM applicant_facts WHERE user_id = ? AND fact = ?", userId, fact)
        else db.update(
            """INSERT INTO applicant_facts(user_id, fact, value, updated_at) VALUES(?,?,?,?)
               ON CONFLICT(user_id, fact) DO UPDATE SET value = excluded.value, updated_at = excluded.updated_at""",
            userId, fact, value, at,
        )
    }

    override fun setFolder(preparationId: Long, fact: Fact, value: String?, at: Long) {
        if (value == null) db.update("DELETE FROM folder_facts WHERE application_id = ? AND fact = ?", preparationId, fact)
        else db.update(
            """INSERT INTO folder_facts(application_id, fact, value, updated_at) VALUES(?,?,?,?)
               ON CONFLICT(application_id, fact) DO UPDATE SET value = excluded.value, updated_at = excluded.updated_at""",
            preparationId, fact, value, at,
        )
    }
}
