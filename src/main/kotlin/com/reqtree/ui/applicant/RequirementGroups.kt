package com.reqtree.ui.applicant

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.reqtree.domain.engine.Analysis
import com.reqtree.domain.model.ServiceDetail
import com.reqtree.ui.components.HoverRow
import androidx.compose.foundation.layout.padding
import com.reqtree.ui.components.Panel
import com.reqtree.ui.theme.P
import com.reqtree.ui.theme.Type

/** A service's own requirements, grouped by kind, with what each needs first and what can replace it. */
@Composable
fun RequirementGroups(analysis: Analysis, detail: ServiceDetail, onPick: (Long) -> Unit) {
    fun name(id: Long) = analysis.node(id)?.requirement?.name ?: "?"
    detail.requirements.groupBy { it.requirement.category }.toSortedMap(compareBy { it.rank }).forEach { (category, links) ->
        Panel(Modifier.fillMaxWidth(), padding = PaddingValues(8.dp)) {
            Text(category.plural, Modifier.fillMaxWidth().padding(start = 14.dp, top = 10.dp, bottom = 2.dp), style = Type.SmallStrong, color = P.muted)
            links.forEach { link ->
                val node = analysis.node(link.requirement.id)
                HoverRow({ onPick(link.requirement.id) }) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(link.requirement.name, style = Type.BodyStrong, color = P.ink)
                        Text(link.requirement.description, style = Type.Small, color = P.muted)
                        link.conditionText?.let { Text("Only $it".replace("Only If", "Only if"), style = Type.Small, color = P.muted) }
                        node?.prerequisites?.takeIf { it.isNotEmpty() }?.let { pre ->
                            Text("Needs first: " + pre.joinToString(", ") { name(it) }, style = Type.Small, color = P.ink)
                        }
                        node?.alternatives?.takeIf { it.isNotEmpty() }?.let { alts ->
                            Text("Or instead: " + alts.joinToString(", ") { name(it.alternativeId) }, style = Type.Small, color = P.ink)
                        }
                    }
                }
            }
        }
    }
}
