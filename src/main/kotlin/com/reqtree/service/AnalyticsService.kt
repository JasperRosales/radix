package com.reqtree.service

import com.reqtree.data.repo.ActivityRepository
import com.reqtree.data.repo.PreparationRepository
import com.reqtree.data.repo.UserRepository
import com.reqtree.domain.model.ActivityEntry
import com.reqtree.domain.model.Agency
import com.reqtree.domain.model.PreparationStatus
import com.reqtree.domain.model.Requirement
import com.reqtree.domain.model.Role
import com.reqtree.domain.model.ServiceSummary
import com.reqtree.domain.model.Validity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

data class DayCount(val day: LocalDate, val started: Int, val updates: Int)

data class AdminStats(
    val services: Int,
    val requirements: Int,
    val applicants: Int,
    val activeFolders: Int,
    val readyFolders: Int,
    val averageProgress: Int,
    val validityMix: Map<Validity, Int>,
    val foldersByService: List<Pair<ServiceSummary, Int>>,
    val foldersByAgency: List<Pair<Agency, Int>>,
    val days: List<DayCount>,
    /** Prerequisites that most often hold applicants back right now. */
    val bottlenecks: List<Pair<Requirement, Int>>,
    val recent: List<ActivityEntry>,
) {
    val needsAttention get() = validityMix.filterKeys { it != Validity.VERIFIED }.values.sum()
}

/** Figures for the administrator dashboard and reports. */
class AnalyticsService(
    private val catalog: CatalogService,
    private val preparations: PreparationRepository,
    private val users: UserRepository,
    private val activity: ActivityRepository,
    private val clock: Clock,
) {
    fun adminStats(days: Int = 14): AdminStats {
        val now = clock.now()
        val directory = catalog.directory()
        val all = preparations.all()
        val active = all.filter { it.status == PreparationStatus.ACTIVE }
        val details = directory.associate { it.service.id to catalog.detail(it.service.id) }
        val analyses = active.mapNotNull { p -> details[p.serviceId]?.let { catalog.analyze(it, preparations.states(p.id)) } }

        val blockers = HashMap<Long, Int>()
        analyses.forEach { a -> a.blocked.flatMap { it.missing }.toSet().forEach { blockers.merge(it, 1, Int::plus) } }
        val reqs = catalog.requirements()

        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val since = now - TimeUnit.DAYS.toMillis(days.toLong())
        val events = preparations.recentEvents(since)
        fun dayOf(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
        val starts = all.filter { it.createdAt >= since }.groupingBy { dayOf(it.createdAt) }.eachCount()
        val updates = events.groupingBy { dayOf(it.at) }.eachCount()

        return AdminStats(
            services = directory.size,
            requirements = reqs.size,
            applicants = users.count(Role.APPLICANT),
            activeFolders = active.size,
            readyFolders = all.count { it.status == PreparationStatus.COMPLETED },
            averageProgress = if (analyses.isEmpty()) 0 else analyses.sumOf { it.progress.percent } / analyses.size,
            validityMix = directory.groupingBy { it.service.effectiveValidity(now) }.eachCount(),
            foldersByService = directory.map { it to it.folderCount }.filter { it.second > 0 }.sortedByDescending { it.second },
            foldersByAgency = directory.groupBy { it.agency }.map { (agency, list) -> agency to list.sumOf { it.folderCount } }
                .sortedByDescending { it.second },
            days = (days - 1 downTo 0).map { back -> today.minusDays(back.toLong()).let { DayCount(it, starts[it] ?: 0, updates[it] ?: 0) } },
            bottlenecks = blockers.entries.mapNotNull { (id, n) -> reqs[id]?.let { it to n } }.sortedByDescending { it.second }.take(5),
            recent = activity.recent(limit = 12),
        )
    }
}
