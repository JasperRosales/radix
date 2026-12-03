package com.reqtree.ui.applicant

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Store
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.reqtree.domain.model.Channel
import com.reqtree.domain.model.ProgressEvent
import com.reqtree.domain.model.Source
import com.reqtree.domain.model.Step
import com.reqtree.ui.components.Hairline
import com.reqtree.ui.components.LinkText
import com.reqtree.ui.core.Format
import com.reqtree.ui.theme.P
import com.reqtree.ui.theme.Type
import java.awt.Desktop
import java.net.URI

fun openLink(url: String) {
    runCatching { if (Desktop.isDesktopSupported()) Desktop.getDesktop().browse(URI(url)) }
}

private fun Channel.icon() = when (this) {
    Channel.ONLINE -> Icons.Rounded.Computer
    Channel.OFFICE -> Icons.Rounded.Store
    Channel.BOTH -> Icons.Rounded.SyncAlt
}

/** The numbered process guide. These really are steps in order, so they're numbered. */
@Composable
fun StepsGuide(steps: List<Step>, modifier: Modifier = Modifier) {
    Column(modifier) {
        steps.forEachIndexed { i, step ->
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(32.dp).clip(CircleShape).background(P.ink), contentAlignment = Alignment.Center) {
                        Text("${step.number}", style = Type.Label, color = P.paper)
                    }
                    if (i < steps.lastIndex) Box(Modifier.width(2.dp).size(2.dp, 56.dp).background(P.line))
                }
                Column(Modifier.padding(top = 4.dp, bottom = 18.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(step.title, style = Type.Title, color = P.ink)
                        Icon(step.channel.icon(), null, Modifier.size(15.dp), tint = P.muted)
                        Text(step.channel.label, style = Type.Tiny, color = P.muted)
                    }
                    Text(step.body, style = Type.Body, color = P.muted)
                }
            }
        }
    }
}

@Composable
fun SourcesList(sources: List<Source>, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(0.dp)) {
        sources.forEachIndexed { i, s ->
            if (i > 0) Hairline()
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(18.dp), tint = P.guilloche)
                Column(Modifier.weight(1f)) {
                    LinkText(s.title, { openLink(s.url) })
                    Text(s.url, style = Type.Tiny, color = P.muted)
                }
                Text(
                    s.verifiedAt?.let { "Checked ${Format.date(it)}" + (s.verifiedBy?.let { by -> " by $by" } ?: "") } ?: "Not yet checked",
                    style = Type.Small, color = if (s.verifiedAt != null) P.done else P.verify,
                )
            }
        }
    }
}

@Composable
fun HistoryTimeline(events: List<ProgressEvent>, modifier: Modifier = Modifier) {
    Column(modifier) {
        events.forEachIndexed { i, e ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(P.guilloche))
                    if (i < events.lastIndex) Box(Modifier.size(2.dp, 40.dp).background(P.line))
                }
                Column(Modifier.padding(bottom = 12.dp).offsetUp()) {
                    Text(e.requirementName, style = Type.BodyStrong, color = P.ink)
                    Text("${e.from?.label ?: "Not yet"} → ${e.to.label} · ${Format.relative(e.at)}", style = Type.Small, color = P.muted)
                }
            }
        }
    }
}

private fun Modifier.offsetUp() = graphicsLayer { translationY = -6.dp.toPx() }

/** A rubber stamp that lands with a thump when a folder becomes ready. */
@Composable
fun ReadyStamp(modifier: Modifier = Modifier, big: Boolean = false) {
    val drop = remember { Animatable(if (big) 1.8f else 1f) }
    LaunchedEffect(Unit) { drop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow)) }
    val c = P.done
    Column(
        modifier.scale(drop.value).rotate(-7f)
            .border(2.dp, c, RoundedCornerShape(8.dp)).padding(3.dp)
            .border(1.dp, c.copy(alpha = 0.6f), RoundedCornerShape(5.dp))
            .padding(horizontal = if (big) 18.dp else 8.dp, vertical = if (big) 8.dp else 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Ready to apply", style = (if (big) Type.Title else Type.Tiny).copy(fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp), color = c)
    }
}
