package com.radix.service

import com.radix.data.repo.ActivityRepository
import com.radix.data.repo.EvaluationRepository
import com.radix.data.repo.EvaluationRow
import com.radix.data.repo.PreparationRepository
import com.radix.data.repo.RequirementRepository
import com.radix.domain.engine.DirectedGraph
import com.radix.domain.engine.GraphAlgorithms
import com.radix.domain.model.Characteristic
import com.radix.domain.model.Criterion
import com.radix.domain.model.EvaluationResults
import com.radix.domain.model.Permission
import com.radix.domain.model.PreparationStatus
import com.radix.domain.model.Questionnaire
import com.radix.domain.model.Role
import com.radix.domain.model.Score
import com.radix.domain.model.User
import com.radix.domain.model.Validity
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * How well Radix works, measured two ways: the questionnaire people answer in the app (ISO/IEC 25010,
 * five-point scale), and acceptance criteria the system checks against its own data and timings.
 */
class EvaluationService(
    private val evaluations: EvaluationRepository,
    private val catalog: CatalogService,
    private val preparations: PreparationRepository,
    private val requirements: RequirementRepository,
    private val activity: ActivityRepository,
    private val clock: Clock,
) {
    fun mine(user: User): Map<String, Int> = evaluations.latestFor(user.id)?.scores.orEmpty()

    fun submit(user: User, scores: Map<String, Int>, comment: String?) {
        val items = Questionnaire.itemsFor(user)
        val missing = items.filter { scores[it.key] == null }
        if (missing.isNotEmpty()) fail("Rate every statement (${missing.size} left).")
        if (scores.values.any { it !in 1..5 }) fail("Ratings go from 1 to 5.")
        evaluations.submit(user.id, user.role, scores.filterKeys { k -> items.any { it.key == k } }, comment?.take(1000), clock.now())
        activity.log(user.id, user.username, "EVALUATION_SUBMITTED", "Answered the evaluation questionnaire", clock.now())
    }

    fun results(admin: User): EvaluationResults {
        admin.require(Permission.VIEW_REPORTS)
        return summarize(evaluations.all())
    }

    /** The acceptance criteria, each measured now. */
    fun criteria(admin: User): List<Criterion> {
        admin.require(Permission.VIEW_REPORTS)
        val now = clock.now()
        val directory = catalog.directory()
        val details = directory.mapNotNull { catalog.detail(it.service.id) }

        // Order check and timing: work out every service's plan and check each prerequisite lands in an earlier stage.
        val timings = mutableListOf<Double>()
        val ordered = details.count { d ->
            catalog.analyze(d) // warm-up, so class loading isn't counted
            val start = System.nanoTime()
            val a = catalog.analyze(d)
            timings += (System.nanoTime() - start) / 1_000_000.0
            a.trace.waitsFor.all { (n, waits) -> waits.all { p -> (a.node(p)?.stage ?: 0) < (a.node(n)?.stage ?: 0) } }
        }
        val graph = DirectedGraph.of(requirements.dependencies())
        val cycle = GraphAlgorithms.findCycle(graph)
        val names = requirements.all(true)
        val services = directory.map { it.service }
        val current = services.count { it.effectiveValidity(now) == Validity.VERIFIED }
        val owned = services.count { it.responsibleId != null }
        val sourced = details.count { it.sources.isNotEmpty() }
        val folders = preparations.all().filter { it.status != PreparationStatus.ARCHIVED }
        val ready = folders.filter { it.status == PreparationStatus.COMPLETED }
        val days = ready.mapNotNull { p -> p.completedAt?.let { (it - p.createdAt).toDouble() / TimeUnit.DAYS.toMillis(1) } }.sorted()
        val median = if (days.isEmpty()) null else if (days.size % 2 == 1) days[days.size / 2] else (days[days.size / 2 - 1] + days[days.size / 2]) / 2
        val results = summarize(evaluations.all())
        val integrity = activity.verify()
        fun pct(n: Int, of: Int) = if (of == 0) "—" else "${n * 100 / of}%"

        return listOf(
            Criterion("Preparation order respects every prerequisite", "$ordered of ${details.size} services", "All services",
                ordered == details.size, "Each service's plan is worked out and every prerequisite is checked to sit in an earlier stage."),
            Criterion("No circular dependencies", cycle?.let { c -> "Loop: " + c.joinToString(" → ") { names[it]?.name ?: "#$it" } } ?: "None found",
                "None", cycle == null, "Depth-first search over all ${graph.edgeCount} prerequisite links."),
            Criterion("Time to work out a plan", if (timings.isEmpty()) "—" else "${fmt(timings.average())} ms average, ${fmt(timings.max())} ms slowest",
                "Under $PLAN_MS_TARGET ms", timings.isNotEmpty() && timings.max() < PLAN_MS_TARGET, "Measured just now on this computer, for every service."),
            Criterion("Services verified and within their review date", "$current of ${services.size} (${pct(current, services.size)})",
                "At least $VERIFIED_TARGET%", services.isNotEmpty() && current * 100 >= VERIFIED_TARGET * services.size,
                "A service counts once an administrator checks it against its sources, until its review date passes."),
            Criterion("Services with a responsible administrator", "$owned of ${services.size}", "All services", owned == services.size,
                "Set in the service editor, or by verifying an unassigned service."),
            Criterion("Services with official sources on record", "$sourced of ${details.size}", "All services", sourced == details.size,
                "A service can't be verified without at least one source."),
            Criterion("Folders that reached \"Ready to apply\"", "${ready.size} of ${folders.size} (${pct(ready.size, folders.size)})", "Tracked", null,
                "Folders that aren't archived. Shows whether applicants finish their preparation."),
            Criterion("Median days from starting a folder to ready", median?.let { fmt(it) + " days" } ?: "—", "Tracked", null,
                "From the day the folder was started to the day everything was prepared."),
            Criterion("User evaluation, overall", results.overall?.let { "${fmt2(it.mean)} (${it.interpretation}), ${results.respondents} respondents" } ?: "No responses yet",
                "At least $EVALUATION_TARGET (Agree)", results.overall?.let { it.mean >= EVALUATION_TARGET }, "Weighted mean of every rating in the questionnaire."),
            Criterion("Activity log integrity", if (integrity.intact) "Intact, ${integrity.entries} entries" else "Broken at entry #${integrity.firstBrokenId}",
                "Intact", integrity.intact, "Every entry's SHA-256 hash is recomputed from the first one."),
        )
    }

    private fun summarize(rows: List<EvaluationRow>): EvaluationResults {
        val answers = rows.flatMap { r -> r.scores.mapNotNull { (k, v) -> Questionnaire.items.firstOrNull { it.key == k }?.let { it to v } } }
        fun score(label: String, values: List<Int>) = if (values.isEmpty()) null else Score(label, values.average(), values.size)
        return EvaluationResults(
            respondents = rows.size,
            applicants = rows.count { it.role == Role.APPLICANT },
            staff = rows.count { it.role != Role.APPLICANT },
            overall = score("Overall", answers.map { it.second }),
            byCharacteristic = Characteristic.entries.mapNotNull { c -> score(c.label, answers.filter { it.first.characteristic == c }.map { it.second }) },
            byItem = Questionnaire.items.mapNotNull { item -> score(item.statement, answers.filter { it.first == item }.map { it.second })?.let { item to it } },
            comments = rows.mapNotNull { r -> r.comment?.let { r.at to it } }.sortedByDescending { it.first },
        )
    }

    private fun fmt(v: Double) = String.format(Locale.US, "%.1f", v)
    private fun fmt2(v: Double) = String.format(Locale.US, "%.2f", v)

    companion object {
        const val PLAN_MS_TARGET = 200
        const val VERIFIED_TARGET = 80
        const val EVALUATION_TARGET = 3.41
    }
}
