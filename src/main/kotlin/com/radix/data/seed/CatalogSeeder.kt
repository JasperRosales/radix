package com.radix.data.seed

import com.radix.data.db.Database
import com.radix.domain.model.Category
import com.radix.domain.model.Channel
import com.radix.domain.model.ConditionRule
import com.radix.domain.model.Fact
import com.radix.domain.model.Validity

/**
 * A small builder for the starter catalog. Entries refer to each other by short keys,
 * which become database ids as they are inserted.
 */
class CatalogSeeder(private val db: Database, private val now: Long) {
    private val agencies = HashMap<String, Long>()
    private val requirements = HashMap<String, Long>()
    private val services = HashMap<String, Long>()
    private val producedBy = HashMap<String, String>()

    fun agency(code: String, name: String, description: String, website: String, color: Long) {
        agencies[code] = db.insert(
            "INSERT INTO agencies(code, name, description, website, color) VALUES(?,?,?,?,?)",
            code, name, description, website, color,
        )
    }

    fun requirement(
        key: String, name: String, category: Category, description: String,
        issuer: String? = null, howToGet: String? = null, validity: String? = null, from: String? = null,
    ) {
        requirements[key] = db.insert(
            "INSERT INTO requirements(name, description, category, issuer, how_to_get, validity_note) VALUES(?,?,?,?,?,?)",
            name, description, category, issuer, howToGet, validity,
        )
        if (from != null) producedBy[key] = from
    }

    fun prerequisite(of: String, needs: String, note: String) {
        db.update(
            "INSERT INTO dependencies(requirement_id, prerequisite_id, note) VALUES(?,?,?)",
            requirements.getValue(of), requirements.getValue(needs), note,
        )
    }

    fun alternative(original: String, substitute: String, condition: String, agency: String? = null) {
        db.update(
            "INSERT INTO alternative_requirements(requirement_id, alternative_id, condition_text, verified, agency_id) VALUES(?,?,?,?,?)",
            requirements.getValue(original), requirements.getValue(substitute), condition, false, agency?.let { agencies.getValue(it) },
        )
    }

    fun service(
        key: String, agency: String, name: String, summary: String, description: String,
        channel: Channel, url: String, build: ServiceBuilder.() -> Unit,
    ) {
        val id = db.insert(
            """INSERT INTO government_services(agency_id, name, summary, description, channel, official_url, validity, created_at, updated_at)
               VALUES(?,?,?,?,?,?,?,?,?)""",
            agencies.getValue(agency), name, summary, description, channel, url, Validity.UNVERIFIED, now, now,
        )
        services[key] = id
        ServiceBuilder().apply(build).let { b ->
            b.links.forEachIndexed { i, link ->
                db.update(
                    """INSERT INTO service_requirements(service_id, requirement_id, mandatory, condition_text, sort_order, condition_fact, condition_values)
                       VALUES(?,?,?,?,?,?,?)""",
                    id, requirements.getValue(link.key), link.condition == null, link.condition, i, link.rule?.fact, link.rule?.encodeValues(),
                )
            }
            b.steps.forEachIndexed { i, s ->
                db.update(
                    "INSERT INTO application_steps(service_id, step_no, title, body, channel) VALUES(?,?,?,?,?)",
                    id, i + 1, s.first, s.second, s.third,
                )
            }
            b.sources.forEach { (title, link) ->
                db.update("INSERT INTO source_verifications(service_id, title, url) VALUES(?,?,?)", id, title, link)
            }
        }
    }

    /** Links documents to the directory service that produces them. Call after every service exists. */
    fun finish() {
        producedBy.forEach { (reqKey, serviceKey) ->
            db.update("UPDATE requirements SET source_service_id = ? WHERE id = ?", services.getValue(serviceKey), requirements.getValue(reqKey))
        }
    }

    data class Link(val key: String, val condition: String?, val rule: ConditionRule?)

    class ServiceBuilder {
        val links = mutableListOf<Link>()
        val steps = mutableListOf<Triple<String, String, Channel>>()
        val sources = mutableListOf<Pair<String, String>>()

        fun needs(vararg keys: String) { keys.forEach { links += Link(it, null, null) } }
        /** A conditional requirement, decided by the applicant's answer to [fact] when it is one of [values]. */
        fun onlyIf(key: String, condition: String, fact: Fact? = null, vararg values: String) {
            links += Link(key, condition, fact?.let { ConditionRule(it, values.toSet()) })
        }
        fun step(title: String, body: String, channel: Channel = Channel.OFFICE) { steps += Triple(title, body, channel) }
        fun source(title: String, url: String) { sources += title to url }
    }
}

object Seed {
    /** Fills an empty database with the starter catalog. */
    fun ifEmpty(db: Database, now: Long) {
        if (db.count("SELECT COUNT(*) n FROM agencies") > 0) return
        db.transaction {
            CatalogSeeder(db, now).apply {
                seedRequirements()
                seedPsaAndNbi()
                seedSssPhilHealthPagIbig()
                finish()
            }
        }
    }
}
