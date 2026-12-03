package com.radix.service

import com.radix.data.repo.HistoryRepository
import com.radix.data.repo.PreparationRepository
import com.radix.data.repo.RequirementRepository
import com.radix.data.repo.ServiceRepository
import com.radix.domain.engine.Analysis
import com.radix.domain.engine.AnalysisInput
import com.radix.domain.engine.RequirementAnalyzer
import com.radix.domain.model.Agency
import com.radix.domain.model.ChangeRecord
import com.radix.domain.model.Fact
import com.radix.domain.model.GovService
import com.radix.domain.model.ItemState
import com.radix.domain.model.Requirement
import com.radix.domain.model.ServiceDetail
import com.radix.domain.model.ServiceSummary

/** What the directory covers: selected services from selected agencies, not all of government. */
data class Coverage(val agencies: List<Agency>, val services: Int, val byAgency: Map<Long, Int>) {
    val agencyCodes: String get() = agencies.joinToString(", ") { it.code }.let { list ->
        val i = list.lastIndexOf(", ")
        if (i < 0) list else list.substring(0, i) + " and " + list.substring(i + 2)
    }
}

/** Read access to the directory, shared by applicants and administrators. */
class CatalogService(
    private val services: ServiceRepository,
    private val requirements: RequirementRepository,
    private val preparations: PreparationRepository,
    private val history: HistoryRepository,
    private val analyzer: RequirementAnalyzer,
) {
    fun coverage(): Coverage {
        val all = services.all()
        val counts = all.groupingBy { it.agencyId }.eachCount()
        return Coverage(services.agencies().filter { (counts[it.id] ?: 0) > 0 }, all.size, counts)
    }

    /** Changes to the service and to the requirements it uses, newest first. */
    fun history(serviceId: Long): List<ChangeRecord> =
        history.forService(serviceId, services.linkRows(serviceId).map { it.requirementId })

    fun agencies(): List<Agency> = services.agencies()

    fun directory(includeArchived: Boolean = false): List<ServiceSummary> {
        val agencies = services.agencies().associateBy { it.id }
        val counts = services.linkCounts()
        val folders = preparations.all().groupingBy { it.serviceId }.eachCount()
        return services.all(includeArchived).mapNotNull { s ->
            val agency = agencies[s.agencyId] ?: return@mapNotNull null
            ServiceSummary(s, agency, counts[s.id] ?: 0, folders[s.id] ?: 0)
        }
    }

    fun service(id: Long): GovService? = services.byId(id)

    fun detail(serviceId: Long): ServiceDetail? {
        val service = services.byId(serviceId) ?: return null
        val agency = services.agency(service.agencyId) ?: return null
        return ServiceDetail(
            service, agency, services.links(serviceId, requirements.all()),
            services.steps(serviceId), services.sources(serviceId),
        )
    }

    fun requirements(): Map<Long, Requirement> = requirements.all()

    /** The service that produces each requirement, for "get it through" links. */
    fun producers(): Map<Long, GovService> {
        val byId = services.all().associateBy { it.id }
        return requirements.all().values.mapNotNull { r -> r.sourceServiceId?.let { byId[it] }?.let { r.id to it } }.toMap()
    }

    fun analyze(detail: ServiceDetail, states: Map<Long, ItemState> = emptyMap(), facts: Map<Fact, String> = emptyMap()): Analysis = analyzer.analyze(
        AnalysisInput(
            serviceId = detail.service.id,
            agencyId = detail.agency.id,
            links = detail.requirements,
            requirements = requirements.all(),
            dependencies = requirements.dependencies(),
            alternatives = requirements.alternatives(),
            states = states,
            facts = facts,
        ),
    )

    /** Services that ask for anything containing [query] in their name, summary or requirements. */
    fun search(query: String, agencyId: Long?, all: List<ServiceSummary>): List<ServiceSummary> {
        val q = query.trim().lowercase()
        val reqs = if (q.isEmpty()) emptyMap() else requirements.all()
        val links = if (q.isEmpty()) emptyMap() else all.associate { it.service.id to services.linkRows(it.service.id).map { l -> l.requirementId } }
        return all.filter { s ->
            (agencyId == null || s.agency.id == agencyId) && (q.isEmpty() ||
                s.service.name.lowercase().contains(q) || s.service.summary.lowercase().contains(q) ||
                s.agency.code.lowercase().contains(q) || s.agency.name.lowercase().contains(q) ||
                links[s.service.id].orEmpty().any { reqs[it]?.name?.lowercase()?.contains(q) == true })
        }
    }
}
