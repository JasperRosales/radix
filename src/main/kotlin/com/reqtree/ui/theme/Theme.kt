package com.reqtree.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.reqtree.domain.engine.NodeStatus

/*
 * "Security paper": the mint-grey of PSA paper, navy official ink, the teal of guilloche
 * print, manila-folder kraft for the applicant's folders, and violet rubber-stamp ink for
 * anything that still needs checking.
 */
@Immutable
data class Palette(
    val dark: Boolean,
    val paper: Color,      // window background
    val sheet: Color,      // cards and panels
    val tint: Color,       // subtle fills, hovered rows
    val line: Color,       // dividers and outlines
    val ink: Color,        // main text
    val muted: Color,      // secondary text
    val faint: Color,      // tertiary text, disabled
    val guilloche: Color,  // brand teal, focus and links
    val kraft: Color,      // folders
    val kraftWash: Color,
    val rail: Color,       // sidebar
    val railInk: Color,
    val railMuted: Color,
    val action: Color,     // primary buttons
    val onAction: Color,
    val done: Color, val doneWash: Color,
    val verify: Color, val verifyWash: Color,
    val pending: Color, val pendingWash: Color,
    val blocked: Color, val blockedWash: Color,
    val slate: Color, val slateWash: Color,
    val swap: Color, val swapWash: Color,
    val scrim: Color,
)

val PaperPalette = Palette(
    dark = false,
    paper = Color(0xFFEDF2EF), sheet = Color(0xFFFBFCFA), tint = Color(0xFFE3EBE7), line = Color(0xFFCAD6D0),
    ink = Color(0xFF13233A), muted = Color(0xFF4F5F73), faint = Color(0xFF8593A3),
    guilloche = Color(0xFF1E6F68), kraft = Color(0xFFB98544), kraftWash = Color(0xFFF2E4CC),
    rail = Color(0xFF13233A), railInk = Color(0xFFEDF2EF), railMuted = Color(0xFF9FB0C2),
    action = Color(0xFF13233A), onAction = Color(0xFFF6F8F7),
    // Status colours: validated with the dataviz palette checker (every pair >= 15 dE for normal
    // vision). Red/green CVD pairs are carried by labels and icons, never colour alone.
    done = Color(0xFF2E8550), doneWash = Color(0xFFDDEFE2),
    verify = Color(0xFF8A3FA8), verifyWash = Color(0xFFF1E4F5),
    pending = Color(0xFFA87600), pendingWash = Color(0xFFF6EBCF),
    blocked = Color(0xFFC8323F), blockedWash = Color(0xFFF9DEE0),
    slate = Color(0xFF718093), slateWash = Color(0xFFE4E9EE),
    swap = Color(0xFF2F6CB0), swapWash = Color(0xFFDFE9F6),
    scrim = Color(0x8013233A),
)

val NightPalette = Palette(
    dark = true,
    paper = Color(0xFF0D1821), sheet = Color(0xFF14222D), tint = Color(0xFF1B2C39), line = Color(0xFF29404F),
    ink = Color(0xFFE5EEE9), muted = Color(0xFFA2B3C0), faint = Color(0xFF6F8494),
    guilloche = Color(0xFF5BBFB2), kraft = Color(0xFFD9AE72), kraftWash = Color(0xFF35291A),
    rail = Color(0xFF09121A), railInk = Color(0xFFE5EEE9), railMuted = Color(0xFF8397A8),
    action = Color(0xFFE5EEE9), onAction = Color(0xFF0D1821),
    done = Color(0xFF40AE66), doneWash = Color(0xFF163524),
    verify = Color(0xFFB87BE0), verifyWash = Color(0xFF2E2446),
    pending = Color(0xFFC68A14), pendingWash = Color(0xFF3A2D12),
    blocked = Color(0xFFF65E86), blockedWash = Color(0xFF43202B),
    slate = Color(0xFF8E9DAE), slateWash = Color(0xFF223140),
    swap = Color(0xFF2FA6D9), swapWash = Color(0xFF12324A),
    scrim = Color(0xB3050A0F),
)

val LocalPalette = staticCompositionLocalOf { PaperPalette }

/** Shorthand used across the UI: `P.ink`, `P.done` … */
val P: Palette @Composable get() = LocalPalette.current

data class StatusLook(val color: Color, val wash: Color)

@Composable
fun NodeStatus.look(): StatusLook = when (this) {
    NodeStatus.COMPLETED -> StatusLook(P.done, P.doneWash)
    NodeStatus.NEEDS_VERIFICATION -> StatusLook(P.verify, P.verifyWash)
    NodeStatus.PENDING -> StatusLook(P.pending, P.pendingWash)
    NodeStatus.BLOCKED, NodeStatus.UNAVAILABLE -> StatusLook(P.blocked, P.blockedWash)
    NodeStatus.NOT_APPLICABLE -> StatusLook(P.slate, P.slateWash)
    NodeStatus.SUBSTITUTED -> StatusLook(P.swap, P.swapWash)
}

@Composable
fun RequirementTreeTheme(dark: Boolean = false, content: @Composable () -> Unit) {
    val palette = if (dark) NightPalette else PaperPalette
    val scheme = if (dark) darkColorScheme(
        primary = palette.guilloche, background = palette.paper, surface = palette.sheet,
        onSurface = palette.ink, onBackground = palette.ink, outline = palette.line,
    ) else lightColorScheme(
        primary = palette.guilloche, background = palette.paper, surface = palette.sheet,
        onSurface = palette.ink, onBackground = palette.ink, outline = palette.line,
    )
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(colorScheme = scheme, typography = Type.material, content = content)
    }
}
