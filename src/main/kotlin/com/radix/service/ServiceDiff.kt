package com.radix.service

import com.radix.data.repo.LinkRow
import com.radix.domain.model.GovService
import com.radix.domain.model.Source
import com.radix.domain.model.Step

/**
 * Describes what changed between two versions of a service in plain sentences, for the update history:
 * "Added requirement: PSA birth certificate", "Review cycle: 180 → 90 days".
 */
class ServiceDiff(
    private val requirementNames: Map<Long, String>,
    private val agencyCodes: Map<Long, String>,
    private val userNames: Map<Long, String>,
) {
    data class Snapshot(val service: GovService, val links: List<LinkRow>, val steps: List<Step>, val sources: List<Source>)

    fun between(before: Snapshot?, after: Snapshot): List<String> = buildList {
        if (before == null) {
            add("${after.links.size} requirements, ${after.steps.size} steps, ${after.sources.size} official sources")
            after.service.responsibleName?.let { add("Responsible: $it") }
            return@buildList
        }
        val a = before.service
        val b = after.service
        if (a.name != b.name) add("Renamed from \"${a.name}\"")
        if (a.agencyId != b.agencyId) add("Agency: ${agencyCodes[a.agencyId]} → ${agencyCodes[b.agencyId]}")
        if (a.summary != b.summary) add("Summary rewritten")
        if (a.description != b.description) add("Description rewritten")
        if (a.channel != b.channel) add("Where it's done: ${a.channel.label} → ${b.channel.label}")
        if (a.processingInfo != b.processingInfo) add("Processing information " + if (b.processingInfo == null) "removed" else "now reads: \"${b.processingInfo}\"")
        if (a.officialUrl != b.officialUrl) add("Official website: ${b.officialUrl ?: "removed"}")
        if (a.reviewEveryDays != b.reviewEveryDays) add("Review cycle: ${a.reviewEveryDays} → ${b.reviewEveryDays} days")
        if (a.responsibleId != b.responsibleId) add("Responsible: ${a.responsibleId?.let(userNames::get) ?: "nobody"} → ${b.responsibleId?.let(userNames::get) ?: "nobody"}")
        addAll(links(before.links, after.links))
        addAll(steps(before.steps, after.steps))
        addAll(sources(before.sources, after.sources))
    }

    private fun name(id: Long) = requirementNames[id] ?: "requirement #$id"

    private fun condition(l: LinkRow) = if (l.mandatory) "everyone" else
        "only ${l.condition?.replaceFirstChar { it.lowercase() } ?: "in some cases"}" + (l.rule?.let { " (decided by ${it.describe()})" } ?: "")

    private fun links(old: List<LinkRow>, new: List<LinkRow>) = buildList {
        val before = old.associateBy { it.requirementId }
        val after = new.associateBy { it.requirementId }
        new.filter { it.requirementId !in before }.forEach { add("Added requirement: ${name(it.requirementId)} (${condition(it)})") }
        old.filter { it.requirementId !in after }.forEach { add("Removed requirement: ${name(it.requirementId)}") }
        new.forEach { n ->
            val o = before[n.requirementId] ?: return@forEach
            val oldRule = o.rule.takeIf { !o.mandatory }
            val newRule = n.rule.takeIf { !n.mandatory }
            if (o.mandatory != n.mandatory || (!n.mandatory && (o.condition != n.condition || oldRule != newRule))) {
                add("${name(n.requirementId)}: now applies to ${condition(n)}")
            }
            if ((o.note ?: "") != (n.note ?: "")) add("${name(n.requirementId)}: note changed")
        }
        val kept = new.map { it.requirementId }.filter { it in before }
        if (kept != old.map { it.requirementId }.filter { it in after }) add("Requirements reordered")
    }

    private fun steps(old: List<Step>, new: List<Step>) = buildList {
        val oldTitles = old.map { it.title }
        val newTitles = new.map { it.title }
        new.filter { it.title !in oldTitles }.forEach { add("Added step: ${it.title}") }
        old.filter { it.title !in newTitles }.forEach { add("Removed step: ${it.title}") }
        new.forEach { n ->
            val o = old.firstOrNull { it.title == n.title } ?: return@forEach
            if (o.body != n.body || o.channel != n.channel) add("Step \"${n.title}\" rewritten")
        }
        if (isEmpty() && oldTitles != newTitles) add("Steps reordered")
    }

    private fun sources(old: List<Source>, new: List<Source>) = buildList {
        val oldUrls = old.associateBy { it.url }
        val newUrls = new.map { it.url }.toSet()
        new.filter { it.url !in oldUrls }.forEach { add("Added source: ${it.title} (${it.url})") }
        old.filter { it.url !in newUrls }.forEach { add("Removed source: ${it.title}") }
        new.forEach { n -> oldUrls[n.url]?.let { o -> if (o.title != n.title) add("Source renamed: ${n.title}") } }
    }

    companion object {
        /** A one-line headline for a list of changes. */
        fun summary(changes: List<String>): String = when (changes.size) {
            0 -> "No changes"
            1 -> changes.single()
            else -> "${changes.first()} and ${changes.size - 1} more change${if (changes.size > 2) "s" else ""}"
        }
    }
}
