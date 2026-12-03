package com.radix.data.repo

import com.radix.data.db.Database
import com.radix.data.db.Row
import com.radix.domain.model.Alternative
import com.radix.domain.model.Category
import com.radix.domain.model.Dependency
import com.radix.domain.model.Requirement
import com.radix.domain.model.requirementOf

/** Editable fields of a requirement, as the admin forms send them. */
data class RequirementDraft(
    val id: Long = 0,
    val name: String,
    val description: String,
    val category: Category,
    val issuer: String? = null,
    val howToGet: String? = null,
    val validityNote: String? = null,
    val sourceServiceId: Long? = null,
)

interface RequirementRepository {
    fun all(includeArchived: Boolean = false): Map<Long, Requirement>
    fun archivedIds(): Set<Long>
    fun byId(id: Long): Requirement?
    fun save(draft: RequirementDraft, by: Long? = null, at: Long? = null): Long
    fun setArchived(id: Long, archived: Boolean)
    fun usage(): Map<Long, Int>
    fun dependencies(): List<Dependency>
    fun addDependency(requirementId: Long, prerequisiteId: Long, note: String?)
    fun removeDependency(requirementId: Long, prerequisiteId: Long)
    fun alternatives(): List<Alternative>
    fun saveAlternative(alt: Alternative): Long
    fun removeAlternative(id: Long)
}

class SqliteRequirementRepository(private val db: Database) : RequirementRepository {
    private fun map(r: Row): Requirement = requirementOf(
        r.long("id"), r.string("name"), r.string("description"), r.enum<Category>("category"), r.stringOrNull("issuer"),
        r.stringOrNull("how_to_get"), r.stringOrNull("validity_note"), r.longOrNull("source_service_id"),
    )

    override fun all(includeArchived: Boolean): Map<Long, Requirement> = db.query(
        "SELECT * FROM requirements ${if (includeArchived) "" else "WHERE archived = 0"} ORDER BY name COLLATE NOCASE", map = ::map,
    ).associateBy { it.id }

    override fun archivedIds() = db.query("SELECT id FROM requirements WHERE archived = 1") { it.long("id") }.toSet()

    override fun byId(id: Long) = db.single("SELECT * FROM requirements WHERE id = ?", id, map = ::map)

    override fun save(draft: RequirementDraft, by: Long?, at: Long?): Long = if (draft.id == 0L) {
        db.insert(
            """INSERT INTO requirements(name, description, category, issuer, how_to_get, validity_note, source_service_id, updated_at, updated_by)
               VALUES(?,?,?,?,?,?,?,?,?)""",
            draft.name.trim(), draft.description.trim(), draft.category, draft.issuer?.ifBlank { null },
            draft.howToGet?.ifBlank { null }, draft.validityNote?.ifBlank { null }, draft.sourceServiceId, at, by,
        )
    } else {
        db.update(
            """UPDATE requirements SET name = ?, description = ?, category = ?, issuer = ?, how_to_get = ?,
               validity_note = ?, source_service_id = ?, updated_at = COALESCE(?, updated_at), updated_by = COALESCE(?, updated_by) WHERE id = ?""",
            draft.name.trim(), draft.description.trim(), draft.category, draft.issuer?.ifBlank { null },
            draft.howToGet?.ifBlank { null }, draft.validityNote?.ifBlank { null }, draft.sourceServiceId, at, by, draft.id,
        )
        draft.id
    }

    override fun setArchived(id: Long, archived: Boolean) {
        db.update("UPDATE requirements SET archived = ? WHERE id = ?", archived, id)
    }

    override fun usage(): Map<Long, Int> = db.query(
        "SELECT requirement_id, COUNT(*) n FROM service_requirements GROUP BY requirement_id",
    ) { it.long("requirement_id") to it.int("n") }.toMap()

    override fun dependencies() = db.query("SELECT * FROM dependencies") {
        Dependency(it.long("requirement_id"), it.long("prerequisite_id"), it.stringOrNull("note"))
    }

    override fun addDependency(requirementId: Long, prerequisiteId: Long, note: String?) {
        db.update(
            "INSERT OR REPLACE INTO dependencies(requirement_id, prerequisite_id, note) VALUES(?,?,?)",
            requirementId, prerequisiteId, note?.ifBlank { null },
        )
    }

    override fun removeDependency(requirementId: Long, prerequisiteId: Long) {
        db.update("DELETE FROM dependencies WHERE requirement_id = ? AND prerequisite_id = ?", requirementId, prerequisiteId)
    }

    override fun alternatives() = db.query("SELECT * FROM alternative_requirements ORDER BY id") {
        Alternative(
            it.long("id"), it.long("requirement_id"), it.long("alternative_id"), it.stringOrNull("condition_text"),
            it.stringOrNull("source_url"), it.bool("verified"), it.longOrNull("agency_id"),
        )
    }

    override fun saveAlternative(alt: Alternative): Long = if (alt.id == 0L) {
        db.insert(
            "INSERT INTO alternative_requirements(requirement_id, alternative_id, condition_text, source_url, verified, agency_id) VALUES(?,?,?,?,?,?)",
            alt.requirementId, alt.alternativeId, alt.condition?.ifBlank { null }, alt.sourceUrl?.ifBlank { null }, alt.verified, alt.agencyId,
        )
    } else {
        db.update(
            "UPDATE alternative_requirements SET alternative_id = ?, condition_text = ?, source_url = ?, verified = ?, agency_id = ? WHERE id = ?",
            alt.alternativeId, alt.condition?.ifBlank { null }, alt.sourceUrl?.ifBlank { null }, alt.verified, alt.agencyId, alt.id,
        )
        alt.id
    }

    override fun removeAlternative(id: Long) {
        db.update("DELETE FROM alternative_requirements WHERE id = ?", id)
    }
}
