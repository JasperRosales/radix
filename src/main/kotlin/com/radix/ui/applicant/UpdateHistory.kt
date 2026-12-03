package com.radix.ui.applicant

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.radix.domain.model.ChangeEntity
import com.radix.domain.model.ChangeRecord
import com.radix.domain.model.GovService
import com.radix.ui.core.Format
import com.radix.ui.theme.P
import com.radix.ui.theme.Type

/** Who changed what and when, newest first. Requirement changes show which requirement they were about. */
@Composable
fun UpdateHistoryList(records: List<ChangeRecord>, modifier: Modifier = Modifier, limit: Int = Int.MAX_VALUE) {
    if (records.isEmpty()) {
        Text("No changes recorded yet. Starter information that hasn't been edited since installation has no history.",
            modifier, style = Type.Small, color = P.muted)
        return
    }
    Column(modifier) {
        val shown = records.take(limit)
        shown.forEachIndexed { i, r ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.fillMaxHeight().padding(top = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(if (r.entity == ChangeEntity.SERVICE) P.guilloche else P.verify))
                    if (i < shown.lastIndex) Box(Modifier.width(2.dp).weight(1f).background(P.line))
                }
                Column(Modifier.weight(1f).padding(bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text((if (r.entity == ChangeEntity.REQUIREMENT) "${r.entityName}: " else "") + r.summary, style = Type.BodyStrong, color = P.ink)
                    Text("${r.byName ?: r.username?.let { "@$it" } ?: "System"} · ${Format.dateTime(r.at)}", style = Type.Small, color = P.muted)
                    r.details.filter { it != r.summary }.take(6).forEach { Text("• $it", style = Type.Small, color = P.ink) }
                    if (r.details.size > 6) Text("and ${r.details.size - 6} more", style = Type.Tiny, color = P.faint)
                }
            }
        }
    }
}

/** "Maintained by Ana Reyes · verified Dec 3, 2026 · next review by Jun 1, 2027" */
fun GovService.accountability(now: Long): String = listOfNotNull(
    "Maintained by ${responsibleName ?: "nobody yet"}",
    lastVerifiedAt?.let { "verified ${Format.date(it)}" } ?: "not yet verified",
    reviewDueAt?.let { due -> if (due < now) "review overdue since ${Format.date(due)}" else "next review by ${Format.date(due)}" },
).joinToString(" · ")
