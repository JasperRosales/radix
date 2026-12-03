package com.radix.data.repo

import com.radix.data.db.Database
import com.radix.data.db.Row
import com.radix.domain.model.Agency
import com.radix.domain.model.Applicability
import com.radix.domain.model.Channel
import com.radix.domain.model.ConditionRule
import com.radix.domain.model.GovService
import com.radix.domain.model.Requirement
import com.radix.domain.model.ServiceRequirement
import com.radix.domain.model.Source
import com.radix.domain.model.Step
import com.radix.domain.model.Validity

/** A service's requirement link as stored, before requirements are attached. */
data class LinkRow(
    val requirementId: Long,
    val mandatory: Boolean,
    val condition: String?,
    val note: String?,
    val order: Int,
    /** The situation question that decides a conditional link, if any. */
    val rule: ConditionRule? = null,
)

interface ServiceRepository {
    fun agencies(): List<Agency>
    fun agency(id: Long): Agency?
    fun all(includeArchived: Boolean = false): List<GovService>
    fun byId(id: Long): GovService?
    fun save(service: GovService, at: Long, by: Long?): Long
    fun setResponsible(id: Long, userId: Long?, at: Long)
    fun assignUnowned(userId: Long): Int
    fun setArchived(id: Long, archived: Boolean, at: Long)
    fun setValidity(id: Long, validity: Validity, verifiedAt: Long?, at: Long)
    fun links(serviceId: Long, requirements: Map<Long, Requirement>): List<ServiceRequirement>
    fun linkRows(serviceId: Long): List<LinkRow>
    fun replaceLinks(serviceId: Long, links: List<LinkRow>)
    fun linkCounts(): Map<Long, Int>
    fun servicesLinking(requirementIds: Collection<Long>): List<Long>
    fun steps(serviceId: Long): List<Step>
    fun replaceSteps(serviceId: Long, steps: List<Step>)
    fun sources(serviceId: Long): List<Source>
    fun replaceSources(serviceId: Long, sources: List<Source>)
    fun verifySources(serviceId: Long, userId: Long, note: String?, at: Long)
}

class SqliteServiceRepository(private val db: Database) : ServiceRepository {
    private fun agency(r: Row) = Agency(
        r.long("id"), r.string("code"), r.string("name"), r.string("description"), r.stringOrNull("website"), r.long("color"),
    )

    private fun service(r: Row) = GovService(
        r.long("id"), r.long("agency_id"), r.string("name"), r.string("summary"), r.string("description"),
        r.enum<Channel>("channel"), r.stringOrNull("processing_info"), r.stringOrNull("official_url"),
        r.enum<Validity>("validity"), r.longOrNull("last_verified_at"), r.bool("archived"), r.long("updated_at"),
        r.int("review_every_days"), r.longOrNull("responsible_id"), r.stringOrNull("responsible_name"), r.stringOrNull("updated_by_name"),
    )

    /** Services with the names of their responsible administrator and last editor. */
    private val select = """SELECT s.*, r.full_name AS responsible_name, u.full_name AS updated_by_name FROM government_services s
        LEFT JOIN users r ON r.id = s.responsible_id LEFT JOIN users u ON u.id = s.updated_by"""

    override fun agencies() = db.query("SELECT * FROM agencies ORDER BY code", map = ::agency)
    override fun agency(id: Long) = db.single("SELECT * FROM agencies WHERE id = ?", id, map = ::agency)

    override fun all(includeArchived: Boolean) = db.query(
        "$select ${if (includeArchived) "" else "WHERE s.archived = 0"} ORDER BY s.agency_id, s.name COLLATE NOCASE",
        map = ::service,
    )

    override fun byId(id: Long) = db.single("$select WHERE s.id = ?", id, map = ::service)

    override fun save(service: GovService, at: Long, by: Long?): Long = if (service.id == 0L) {
        db.insert(
            """INSERT INTO government_services(agency_id, name, summary, description, channel, processing_info, official_url,
               validity, last_verified_at, archived, created_at, updated_at, review_every_days, responsible_id, updated_by)
               VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)""",
            service.agencyId, service.name, service.summary, service.description, service.channel, service.processingInfo,
            service.officialUrl, service.validity, service.lastVerifiedAt, service.archived, at, at,
            service.reviewEveryDays, service.responsibleId, by,
        )
    } else {
        db.update(
            """UPDATE government_services SET agency_id = ?, name = ?, summary = ?, description = ?, channel = ?,
               processing_info = ?, official_url = ?, review_every_days = ?, responsible_id = ?, updated_at = ?, updated_by = ?
               WHERE id = ?""",
            service.agencyId, service.name, service.summary, service.description, service.channel,
            service.processingInfo, service.officialUrl, service.reviewEveryDays, service.responsibleId, at, by, service.id,
        )
        service.id
    }

    override fun setResponsible(id: Long, userId: Long?, at: Long) {
        db.update("UPDATE government_services SET responsible_id = ?, updated_at = ? WHERE id = ?", userId, at, id)
    }

    override fun assignUnowned(userId: Long) = db.update("UPDATE government_services SET responsible_id = ? WHERE responsible_id IS NULL", userId)

    override fun setArchived(id: Long, archived: Boolean, at: Long) {
        db.update("UPDATE government_services SET archived = ?, updated_at = ? WHERE id = ?", archived, at, id)
    }

    override fun setValidity(id: Long, validity: Validity, verifiedAt: Long?, at: Long) {
        db.update(
            "UPDATE government_services SET validity = ?, last_verified_at = COALESCE(?, last_verified_at), updated_at = ? WHERE id = ?",
            validity, verifiedAt, at, id,
        )
    }

    override fun linkRows(serviceId: Long) = db.query(
        "SELECT * FROM service_requirements WHERE service_id = ? ORDER BY sort_order", serviceId,
    ) {
        LinkRow(
            it.long("requirement_id"), it.bool("mandatory"), it.stringOrNull("condition_text"), it.stringOrNull("note"), it.int("sort_order"),
            ConditionRule.decode(it.stringOrNull("condition_fact"), it.stringOrNull("condition_values")),
        )
    }

    override fun links(serviceId: Long, requirements: Map<Long, Requirement>) = linkRows(serviceId).mapNotNull { row ->
        val req = requirements[row.requirementId] ?: return@mapNotNull null
        val applicability = if (row.mandatory) Applicability.Always else Applicability.OnlyIf(row.condition ?: "Only in some cases", row.rule)
        ServiceRequirement(serviceId, req, applicability, row.note, row.order)
    }

    override fun replaceLinks(serviceId: Long, links: List<LinkRow>) = db.transaction {
        db.update("DELETE FROM service_requirements WHERE service_id = ?", serviceId)
        links.forEachIndexed { i, l ->
            val rule = l.rule.takeIf { !l.mandatory }
            db.update(
                """INSERT INTO service_requirements(service_id, requirement_id, mandatory, condition_text, note, sort_order, condition_fact, condition_values)
                   VALUES(?,?,?,?,?,?,?,?)""",
                serviceId, l.requirementId, l.mandatory, l.condition?.ifBlank { null }, l.note?.ifBlank { null }, i, rule?.fact, rule?.encodeValues(),
            )
        }
    }

    override fun linkCounts(): Map<Long, Int> =
        db.query("SELECT service_id, COUNT(*) n FROM service_requirements GROUP BY service_id") { it.long("service_id") to it.int("n") }.toMap()

    override fun servicesLinking(requirementIds: Collection<Long>): List<Long> {
        if (requirementIds.isEmpty()) return emptyList()
        val marks = requirementIds.joinToString(",") { "?" }
        return db.query("SELECT DISTINCT service_id FROM service_requirements WHERE requirement_id IN ($marks)", *requirementIds.toTypedArray()) {
            it.long("service_id")
        }
    }

    override fun steps(serviceId: Long) = db.query(
        "SELECT * FROM application_steps WHERE service_id = ? ORDER BY step_no", serviceId,
    ) { Step(it.long("id"), it.long("service_id"), it.int("step_no"), it.string("title"), it.string("body"), it.enum("channel")) }

    override fun replaceSteps(serviceId: Long, steps: List<Step>) = db.transaction {
        db.update("DELETE FROM application_steps WHERE service_id = ?", serviceId)
        steps.forEachIndexed { i, s ->
            db.update(
                "INSERT INTO application_steps(service_id, step_no, title, body, channel) VALUES(?,?,?,?,?)",
                serviceId, i + 1, s.title, s.body, s.channel,
            )
        }
    }

    override fun sources(serviceId: Long) = db.query(
        """SELECT s.*, u.full_name AS verifier FROM source_verifications s LEFT JOIN users u ON u.id = s.verified_by
           WHERE s.service_id = ? ORDER BY s.id""", serviceId,
    ) {
        Source(it.long("id"), it.long("service_id"), it.string("title"), it.string("url"), it.stringOrNull("verifier"),
            it.longOrNull("verified_at"), it.stringOrNull("note"))
    }

    override fun replaceSources(serviceId: Long, sources: List<Source>) = db.transaction {
        val keep = sources.filter { it.id != 0L }.map { it.id }.toSet()
        sources(serviceId).filter { it.id !in keep }.forEach { db.update("DELETE FROM source_verifications WHERE id = ?", it.id) }
        sources.forEach { s ->
            if (s.id == 0L) db.update("INSERT INTO source_verifications(service_id, title, url, note) VALUES(?,?,?,?)", serviceId, s.title, s.url, s.note)
            else db.update("UPDATE source_verifications SET title = ?, url = ?, note = ? WHERE id = ?", s.title, s.url, s.note, s.id)
        }
    }

    override fun verifySources(serviceId: Long, userId: Long, note: String?, at: Long) {
        db.update(
            "UPDATE source_verifications SET verified_by = ?, verified_at = ?, note = COALESCE(?, note) WHERE service_id = ?",
            userId, at, note?.ifBlank { null }, serviceId,
        )
    }
}
