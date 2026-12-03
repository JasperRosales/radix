package com.radix.ui.auth

import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import com.radix.ui.core.reveal
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.radix.ui.account.PrivacyNoticeDialog
import com.radix.ui.components.AppButton
import com.radix.ui.components.ButtonKind
import com.radix.ui.components.GuillocheRosette
import com.radix.ui.components.LogoMark
import com.radix.ui.components.Modal
import com.radix.ui.core.AppState
import com.radix.ui.core.rememberViewModel
import com.radix.ui.theme.Fonts
import com.radix.ui.theme.Motion
import com.radix.ui.theme.P
import com.radix.ui.theme.Type

@Composable
fun AuthScreen(app: AppState) {
    val vm = rememberViewModel { AuthViewModel(app) }
    Box(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxSize()) {
            Hero(vm.coverage, Modifier.weight(0.54f).fillMaxHeight())
            Box(Modifier.weight(0.46f).fillMaxHeight().verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
                Column(Modifier.padding(48.dp).widthIn(max = 400.dp).fillMaxWidth().reveal(3, 20.dp, 900)) {
                    AnimatedContent(vm.mode, transitionSpec = { fadeIn(Motion.enter()) togetherWith fadeOut(Motion.exit()) }) { mode ->
                        AuthForm(vm, mode)
                    }
                }
            }
        }
        IssuedCodeDialog(vm)
        PrivacyNoticeDialog(vm.showPrivacy) { vm.showPrivacy = false }
    }
}

/**
 * The navy cover. Two security-paper rosettes ink themselves in and then turn very slowly; the words
 * arrive one after another, ending with a real chain of requirements linking up.
 */
@Composable
private fun Hero(coverage: String?, modifier: Modifier) {
    val draw = remember { Animatable(0f) }
    LaunchedEffect(Unit) { draw.animateTo(1f, tween(2800, easing = Motion.Silk)) }
    val turn = rememberInfiniteTransition()
    val spin by turn.animateFloat(0f, 360f, infiniteRepeatable(tween(240_000, easing = LinearEasing)))
    Box(modifier.background(P.rail).clipToBounds()) {
        GuillocheRosette(
            Color(0xFF5BBFB2), Modifier.size(620.dp).align(Alignment.BottomEnd).offset(x = 250.dp, y = 210.dp).graphicsLayer { rotationZ = spin },
            progress = { draw.value },
        )
        GuillocheRosette(
            Color(0xFFD9AE72), Modifier.size(230.dp).align(Alignment.TopEnd).offset(x = 90.dp, y = (-80).dp).graphicsLayer { rotationZ = -spin * 1.5f },
            progress = { draw.value },
        )
        Column(Modifier.padding(56.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            LogoMark(52, Modifier.reveal(0, 10.dp))
            Spacer(Modifier.height(24.dp))
            Text("Radix", Modifier.reveal(1, 18.dp, 1000), style = Type.Display, color = P.railInk)
            Text(
                "Philippine government requirements, traced to the root. See which documents a service asks for, " +
                    "what to get first, and what you can use instead.",
                Modifier.widthIn(max = 470.dp).reveal(2, 14.dp, 1000), style = Type.Body.copy(fontSize = 16.sp, lineHeight = 25.sp), color = P.railMuted,
            )
            Spacer(Modifier.height(10.dp))
            SamplePath()
            Spacer(Modifier.weight(1f))
            Text(
                (coverage?.let { "$it " } ?: "") +
                    "For preparing your documents only: it doesn't submit applications. Always confirm requirements with the agency.",
                Modifier.widthIn(max = 420.dp).reveal(9, 6.dp), style = Type.Small, color = P.railMuted.copy(alpha = 0.8f),
            )
        }
    }
}

/** A real chain from the catalog, to show the idea at a glance. */
@Composable
private fun SamplePath() {
    val steps = listOf("PSA birth certificate" to Color(0xFF5CC283), "SS number" to Color(0xFFD9AE72), "UMID card" to Color(0xFFEDF2EF))
    Row(verticalAlignment = Alignment.CenterVertically) {
        steps.forEachIndexed { i, (label, color) ->
            Row(
                Modifier.reveal(4 + i * 2, 8.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.08f))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(color))
                Text(label, style = Type.SmallStrong, color = P.railInk)
            }
            if (i < steps.lastIndex) Text("  then  ", Modifier.reveal(5 + i * 2, 0.dp), style = Type.Tiny, color = P.railMuted)
        }
    }
}

@Composable
private fun IssuedCodeDialog(vm: AuthViewModel) {
    val issued = vm.issued
    val clipboard = LocalClipboardManager.current
    Modal(issued != null, onDismiss = {}, width = 460.dp) {
        if (issued == null) return@Modal
        Text(issued.title, style = Type.H2, color = P.ink)
        Text(
            "Here is your recovery code. If you forget your password, it lets you choose a new one. " +
                "It's shown only this once, so write it down or keep it somewhere safe.",
            style = Type.Body, color = P.muted,
        )
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(P.verifyWash).padding(vertical = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(issued.code, style = Type.H1.copy(fontFamily = Fonts.Serif, fontWeight = FontWeight.Bold, letterSpacing = 3.sp), color = P.verify)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
            AppButton("Copy code", { clipboard.setText(AnnotatedString(issued.code)) }, kind = ButtonKind.SECONDARY)
            AppButton("I've saved it", vm::acknowledge)
        }
    }
}
