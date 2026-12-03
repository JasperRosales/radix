package com.reqtree.data.seed

import com.reqtree.data.db.Database
import com.reqtree.domain.model.Category
import com.reqtree.domain.model.Channel
import com.reqtree.domain.model.Validity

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
            b.links.forEachIndexed { i, (reqKey, condition) ->
                db.update(
                    "INSERT INTO service_requirements(service_id, requirement_id, mandatory, condition_text, sort_order) VALUES(?,?,?,?,?)",
                    id, requirements.getValue(reqKey), condition == null, condition, i,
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

    class ServiceBuilder {
        val links = mutableListOf<Pair<String, String?>>()
        val steps = mutableListOf<Triple<String, String, Channel>>()
        val sources = mutableListOf<Pair<String, String>>()

        fun needs(vararg keys: String) { keys.forEach { links += it to null } }
        fun onlyIf(key: String, condition: String) { links += key to condition }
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
