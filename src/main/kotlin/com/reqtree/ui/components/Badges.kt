package com.reqtree.ui.components

import androidx.compose.material3.Icon
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.Icons
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.reqtree.domain.engine.NodeStatus
import com.reqtree.domain.model.Agency
import com.reqtree.domain.model.Category
import com.reqtree.domain.model.Validity
import com.reqtree.ui.core.Format
import com.reqtree.ui.theme.Fonts
import com.reqtree.ui.theme.Motion
import com.reqtree.ui.theme.P
import com.reqtree.ui.theme.Type
import com.reqtree.ui.theme.look
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun StatusPill(status: NodeStatus, modifier: Modifier = Modifier, label: String = status.label) {
    val look = status.look()
    val bg by animateColorAsState(look.wash, Motion.enter())
    val fg by animateColorAsState(look.color, Motion.enter())
    Row(
        modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(fg))
        Text(label, style = Type.Tiny, color = fg, maxLines = 1)
    }
}

fun Agency.monogram(): String = when {
    code.length <= 4 -> code.uppercase()
    code.contains('-') -> code.substringBefore('-').uppercase().take(3)
    else -> code.filter { it.isUpperCase() }.take(3).ifBlank { code.take(3).uppercase() }
}

/** The agency's seal: a monogram inside a ring of guilloche dots (not the agency's real logo). */
@Composable
fun AgencySeal(agency: Agency, size: Int = 44, modifier: Modifier = Modifier) {
    val color = Color(agency.color.toInt())
    val dark = P.dark
    Box(modifier.size(size.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2
            drawCircle(color.copy(alpha = if (dark) 0.22f else 0.12f), r)
            drawCircle(color.copy(alpha = 0.55f), r - 1.5f, style = Stroke(1.2f))
            val dots = 28
            for (i in 0 until dots) {
                val a = 2 * PI * i / dots
                drawCircle(color.copy(alpha = 0.5f), 0.9f, center + Offset((cos(a) * (r - 4.5f)).toFloat(), (sin(a) * (r - 4.5f)).toFloat()))
            }
        }
        val mono = agency.monogram()
        Text(
            mono, color = color,
            style = Type.Label.copy(fontFamily = Fonts.Serif, fontWeight = FontWeight.Bold, fontSize = (size * if (mono.length > 2) 0.27f else 0.34f).sp),
        )
    }
}

/**
 * A rubber stamp showing how trustworthy a service's information is:
 * green when verified, violet ink while it still needs checking, red when outdated.
 */
@Composable
fun ValidityStamp(validity: Validity, verifiedAt: Long?, modifier: Modifier = Modifier, tilt: Float = -3f) {
    val color = when (validity) {
        Validity.VERIFIED -> P.done
        Validity.OUTDATED -> P.blocked
        Validity.NEEDS_REVIEW, Validity.UNVERIFIED -> P.verify
    }
    Column(
        modifier.rotate(tilt)
            .border(1.5.dp, color.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
            .padding(2.dp)
            .border(0.8.dp, color.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(validity.label, style = Type.Tiny.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp), color = color)
        if (verifiedAt != null) Text(Format.date(verifiedAt), style = Type.Tiny.copy(fontSize = 10.sp), color = color.copy(alpha = 0.8f))
    }
}

/**
 * The quiet form of the information status, for lists: an icon in the status colour and the word in ink.
 * The tilted [ValidityStamp] is kept for a service's own page, where it's the only one on screen.
 */
@Composable
fun ValidityTag(validity: Validity, modifier: Modifier = Modifier) {
    val (icon, color) = when (validity) {
        Validity.VERIFIED -> Icons.Rounded.Verified to P.done
        Validity.NEEDS_REVIEW -> Icons.Rounded.Schedule to P.pending
        Validity.OUTDATED -> Icons.Rounded.ReportProblem to P.blocked
        Validity.UNVERIFIED -> Icons.AutoMirrored.Rounded.HelpOutline to P.verify
    }
    Row(
        modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.09f)).padding(start = 8.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(icon, null, Modifier.size(13.dp), tint = color)
        Text(validity.label, style = Type.Tiny, color = P.ink.copy(alpha = 0.82f), maxLines = 1)
    }
}

@Composable
fun CategoryTag(category: Category, modifier: Modifier = Modifier) {
    Text(
        category.label, modifier.clip(RoundedCornerShape(6.dp)).background(P.tint).padding(horizontal = 8.dp, vertical = 3.dp),
        style = Type.Tiny, color = P.muted,
    )
}

/** A small round count, e.g. unread notifications. */
@Composable
fun CountBadge(count: Int, modifier: Modifier = Modifier, color: Color = P.blocked) {
    Box(
        modifier.clip(RoundedCornerShape(50)).background(color).padding(horizontal = 6.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center,
    ) { Text(if (count > 99) "99+" else count.toString(), style = Type.Tiny.copy(fontWeight = FontWeight.Bold), color = Color.White) }
}

@Composable
fun Avatar(initials: String, size: Int = 36, modifier: Modifier = Modifier, bg: Color = P.kraftWash, fg: Color = P.kraft) {
    Box(modifier.size(size.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        Text(initials, style = Type.Label.copy(fontSize = (size * 0.36f).sp), color = fg)
    }
}
