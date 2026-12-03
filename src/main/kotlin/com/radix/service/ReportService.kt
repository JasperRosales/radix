package com.radix.service

import com.radix.data.db.AppPaths
import com.radix.data.repo.ActivityRepository
import com.radix.domain.engine.NodeStatus
import com.radix.domain.model.Permission
import com.radix.domain.model.User
import com.radix.domain.model.Validity
import java.awt.Color
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** PDF exports for applicants (a folder's progress) and administrators (a system summary). */
class ReportService(
    private val preparations: PreparationService,
    private val analytics: AnalyticsService,
    private val catalog: CatalogService,
    private val evaluation: EvaluationService,
    private val activity: ActivityRepository,
    private val clock: Clock,
    private val folder: () -> File = { AppPaths.exports },
) {
    private val dateTime = DateTimeFormatter.ofPattern("MMM d, yyyy h:mm a").withZone(ZoneId.systemDefault())
    private val date = DateTimeFormatter.ofPattern("MMM d, yyyy").withZone(ZoneId.systemDefault())
    private val stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm").withZone(ZoneId.systemDefault())

    fun statusColor(status: NodeStatus): Color = when (status) {
        NodeStatus.COMPLETED -> Color(0x2E, 0x85, 0x50)
        NodeStatus.NEEDS_VERIFICATION -> Color(0x8A, 0x3F, 0xA8)
        NodeStatus.PENDING -> Color(0xA8, 0x76, 0x00)
        NodeStatus.BLOCKED, NodeStatus.UNAVAILABLE -> Color(0xC8, 0x32, 0x3F)
        NodeStatus.SUBSTITUTED -> Color(0x2F, 0x6C, 0xB0)
        NodeStatus.NOT_APPLICABLE -> Color(0x7D, 0x8A, 0x99)
    }

    fun folderReport(user: User, preparationId: Long): File {
        val view = preparations.open(user, preparationId)
        val a = view.analysis
        val s = view.detail.service
        val file = File(folder(), "${slug(s.name)}-${stamp.format(Instant.ofEpochMilli(clock.now()))}.pdf")
        PdfWriter().use { pdf ->
            pdf.small("${view.detail.agency.name} · Preparation report")
            pdf.title(s.name)
            pdf.paragraph("Prepared by ${user.fullName} · generated ${dateTime.format(Instant.ofEpochMilli(clock.now()))}", pdf.muted, 9f)
            pdf.space(6f)
            val p = a.progress
            pdf.strong("${p.percent}% complete: ${p.completed} of ${p.total} done" +
                (if (p.needsVerification > 0) ", ${p.needsVerification} to verify" else "") +
                (if (p.blocked > 0) ", ${p.blocked} blocked" else ""), pdf.teal, 12f)
            if (p.isReady) pdf.paragraph("Everything on the list is prepared. Check the process guide before you go.")

            pdf.heading("Preparation sequence")
            a.stages.forEachIndexed { i, stage ->
                pdf.strong(if (i == 0) "Stage 1: start here" else "Stage ${i + 1}")
                stage.mapNotNull { a.node(it) }.forEach { n ->
                    val notes = buildList {
                        if (n.missing.isNotEmpty()) add("Waiting for: " + n.missing.mapNotNull { a.node(it)?.requirement?.name }.joinToString(", "))
                        n.substituteFor?.let { add("Used in place of: ${a.node(it)?.requirement?.name}") }
                        n.link?.conditionText?.let { add(it) }
                        n.requirement.validityNote?.let { add(it) }
                    }
                    pdf.item(n.status.label, statusColor(n.status), n.requirement.name, notes.joinToString(" · ").ifBlank { null })
                }
            }
            val skipped = a.nodes.values.filter { it.link != null && (it.status == NodeStatus.NOT_APPLICABLE || it.status == NodeStatus.SUBSTITUTED) }
            if (skipped.isNotEmpty()) {
                pdf.heading("Not needed in your case")
                skipped.forEach { n ->
                    val why = if (n.status == NodeStatus.SUBSTITUTED) "Covered by ${a.node(n.substitute ?: -1)?.requirement?.name ?: "an alternative"}"
                    else n.link?.conditionText
                    pdf.item(n.status.label, statusColor(n.status), n.requirement.name, why)
                }
            }
            pdf.heading("How this order was worked out")
            PlanExplainer.explain(a).forEachIndexed { i, step ->
                pdf.strong("${i + 1}. ${step.title}  (${step.algorithm})")
                pdf.paragraph(step.summary, size = 9f)
                step.lines.forEach { pdf.paragraph("-  ${it.text}", pdf.muted, 9f) }
            }
            if (view.detail.steps.isNotEmpty()) {
                pdf.heading("How to apply")
                view.detail.steps.forEach { st -> pdf.strong("${st.number}. ${st.title}  (${st.channel.label})"); pdf.paragraph(st.body) }
            }
            if (view.events.isNotEmpty()) {
                pdf.heading("Recent changes")
                view.events.take(15).forEach { e ->
                    pdf.paragraph("${dateTime.format(Instant.ofEpochMilli(e.at))}  ${e.requirementName}: ${e.from?.label ?: "Not yet"} -> ${e.to.label}", size = 9f)
                }
            }
            pdf.heading("Official sources")
            view.detail.sources.forEach { src ->
                pdf.paragraph("${src.title}: ${src.url}" + (src.verifiedAt?.let { " (checked ${date.format(Instant.ofEpochMilli(it))})" } ?: " (not yet verified)"), size = 9f)
            }
            pdf.space(8f)
            pdf.small("Radix helps you prepare; it does not submit applications or issue documents. " +
                "Requirements can change, so confirm them with the agency's official source before you go.")
            return pdf.save(file)
        }
    }

    fun adminReport(admin: User): File {
        admin.require(Permission.VIEW_REPORTS)
        val st = analytics.adminStats(30)
        val now = clock.now()
        val file = File(folder(), "radix-summary-${stamp.format(Instant.ofEpochMilli(now))}.pdf")
        PdfWriter().use { pdf ->
            pdf.small("Administrator report")
            pdf.title("System summary")
            pdf.paragraph("Generated by ${admin.fullName} · ${dateTime.format(Instant.ofEpochMilli(now))}", pdf.muted, 9f)
            pdf.heading("At a glance")
            pdf.table(
                listOf("Services", "Requirements", "Applicants", "Folders in progress", "Ready to apply", "Average progress"),
                listOf(listOf(st.services, st.requirements, st.applicants, st.activeFolders, st.readyFolders, "${st.averageProgress}%").map { it.toString() }),
                List(6) { 1f / 6 },
            )
            pdf.heading("Services")
            val directory = catalog.directory()
            pdf.table(
                listOf("Service", "Agency", "Requirements", "Folders", "Information", "Last checked"),
                directory.map { s ->
                    listOf(s.service.name, s.agency.code, s.requirementCount.toString(), s.folderCount.toString(),
                        s.service.effectiveValidity(now).label, s.service.lastVerifiedAt?.let { date.format(Instant.ofEpochMilli(it)) } ?: "Never")
                },
                listOf(0.34f, 0.12f, 0.12f, 0.1f, 0.16f, 0.16f),
            )
            val attention = directory.filter { it.service.effectiveValidity(now) != Validity.VERIFIED }
            if (attention.isNotEmpty()) pdf.paragraph("${attention.size} services need checking against their official sources.", pdf.muted, 9f)
            pdf.heading("Accountability")
            pdf.table(
                listOf("Service", "Responsible administrator", "Review cycle", "Next review", "Last changed by"),
                directory.map { s ->
                    listOf(s.service.name, s.service.responsibleName ?: "Unassigned", "${s.service.reviewEveryDays} days",
                        s.service.reviewDueAt?.let { date.format(Instant.ofEpochMilli(it)) } ?: "After first verification", s.service.updatedByName ?: "Starter data")
                },
                listOf(0.32f, 0.2f, 0.13f, 0.17f, 0.18f),
            )
            pdf.heading("Acceptance criteria, measured now")
            val criteria = evaluation.criteria(admin)
            pdf.table(
                listOf("Criterion", "Measured", "Target", "Met"),
                criteria.map { listOf(it.name, it.measured, it.target, when (it.met) { true -> "Yes"; false -> "No"; null -> "-" }) },
                listOf(0.36f, 0.34f, 0.2f, 0.1f),
            )
            val results = evaluation.results(admin)
            pdf.heading("User evaluation (ISO/IEC 25010)")
            if (results.overall == null) pdf.paragraph("No one has answered the questionnaire yet.", pdf.muted)
            else {
                pdf.paragraph("${results.respondents} respondents (${results.applicants} applicants, ${results.staff} staff). " +
                    "Five-point scale: 4.21-5.00 strongly agree, 3.41-4.20 agree, 2.61-3.40 neutral, 1.81-2.60 disagree, 1.00-1.80 strongly disagree.", size = 9f)
                pdf.table(
                    listOf("Characteristic", "Weighted mean", "Interpretation", "Ratings"),
                    (results.byCharacteristic + listOfNotNull(results.overall)).map { listOf(it.label, "%.2f".format(java.util.Locale.US, it.mean), it.interpretation, it.responses.toString()) },
                    listOf(0.4f, 0.2f, 0.25f, 0.15f),
                )
            }
            if (st.bottlenecks.isNotEmpty()) {
                pdf.heading("Common bottlenecks")
                st.bottlenecks.forEach { (r, n) -> pdf.paragraph("${r.name}: holding back $n folder${if (n == 1) "" else "s"}") }
            }
            pdf.heading("Recent activity")
            st.recent.forEach { e -> pdf.paragraph("${dateTime.format(Instant.ofEpochMilli(e.at))}  ${e.username ?: "system"}  ${e.action}: ${e.details}", size = 9f) }
            val integrity = activity.verify()
            pdf.space(6f)
            pdf.small(
                if (integrity.intact) "Activity log: ${integrity.entries} entries, hash chain intact. Latest entry #${integrity.headId}, hash ${integrity.head?.take(16)}. " +
                    "Keep this page: if entry #${integrity.headId} later shows a different hash in the activity log, the log was altered."
                else "Activity log: the hash chain is broken at entry #${integrity.firstBrokenId}. Entries were changed or removed outside Radix.",
            )
            return pdf.save(file)
        }
    }

    private fun slug(s: String) = s.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').take(48)
}
