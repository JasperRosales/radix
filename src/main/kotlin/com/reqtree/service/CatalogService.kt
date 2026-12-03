package com.reqtree.service

import com.reqtree.data.repo.PreparationRepository
import com.reqtree.data.repo.RequirementRepository
import com.reqtree.data.repo.ServiceRepository
import com.reqtree.domain.engine.Analysis
import com.reqtree.domain.engine.AnalysisInput
import com.reqtree.domain.engine.RequirementAnalyzer
import com.reqtree.domain.model.Agency
import com.reqtree.domain.model.GovService
import com.reqtree.domain.model.ItemState
import com.reqtree.domain.model.Requirement
import com.reqtree.domain.model.ServiceDetail
import com.reqtree.domain.model.ServiceSummary

/** Read access to the directory, shared by applicants and administrators. */
class CatalogService(
    private val services: ServiceRepository,
    private val requirements: RequirementRepository,
    private val preparations: PreparationRepository,
    private val analyzer: RequirementAnalyzer,
) {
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

    fun analyze(detail: ServiceDetail, states: Map<Long, ItemState> = emptyMap()): Analysis = analyzer.analyze(
        AnalysisInput(
            serviceId = detail.service.id,
            agencyId = detail.agency.id,
            links = detail.requirements,
            requirements = requirements.all(),
            dependencies = requirements.dependencies(),
            alternatives = requirements.alternatives(),
            states = states,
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
