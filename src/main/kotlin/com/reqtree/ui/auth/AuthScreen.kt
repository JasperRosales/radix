package com.reqtree.ui.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import com.reqtree.ui.components.AppButton
import com.reqtree.ui.components.ButtonKind
import com.reqtree.ui.components.GuillocheRosette
import com.reqtree.ui.components.LogoMark
import com.reqtree.ui.components.Modal
import com.reqtree.ui.core.AppState
import com.reqtree.ui.core.rememberViewModel
import com.reqtree.ui.theme.Fonts
import com.reqtree.ui.theme.Motion
import com.reqtree.ui.theme.P
import com.reqtree.ui.theme.Type

@Composable
fun AuthScreen(app: AppState) {
    val vm = rememberViewModel { AuthViewModel(app) }
    Box(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxSize()) {
            Hero(Modifier.weight(0.54f).fillMaxHeight())
            Box(Modifier.weight(0.46f).fillMaxHeight().verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
                Column(Modifier.padding(48.dp).widthIn(max = 400.dp).fillMaxWidth()) {
                    AnimatedContent(vm.mode, transitionSpec = { fadeIn(Motion.enter()) togetherWith fadeOut(Motion.exit()) }) { mode ->
                        AuthForm(vm, mode)
                    }
                }
            }
        }
        IssuedCodeDialog(vm)
    }
}

/** The navy cover with a security-paper rosette drawing itself in. */
@Composable
private fun Hero(modifier: Modifier) {
    val draw = remember { Animatable(0f) }
    LaunchedEffect(Unit) { draw.animateTo(1f, tween(2600, easing = FastOutSlowInEasing)) }
    Box(modifier.background(P.rail)) {
        GuillocheRosette(
            Color(0xFF5BBFB2), Modifier.size(640.dp).align(Alignment.BottomEnd).offset(x = 200.dp, y = 180.dp),
            progress = draw.value,
        )
        GuillocheRosette(Color(0xFFD9AE72), Modifier.size(220.dp).align(Alignment.TopEnd).offset(x = 60.dp, y = (-50).dp), progress = draw.value)
        Column(Modifier.padding(56.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            LogoMark(52)
            Spacer(Modifier.height(24.dp))
            Text("Requirement Tree", style = Type.Display, color = P.railInk)
            Text(
                "Philippine government requirements, untangled. See which documents a service asks for, " +
                    "what to get first, and what you can use instead.",
                Modifier.widthIn(max = 470.dp), style = Type.Body.copy(fontSize = 16.sp, lineHeight = 25.sp), color = P.railMuted,
            )
            Spacer(Modifier.height(10.dp))
            SamplePath()
            Spacer(Modifier.weight(1f))
            Text(
                "For preparing your documents only. It doesn't submit applications. Always confirm requirements with the agency.",
                Modifier.widthIn(max = 420.dp), style = Type.Small, color = P.railMuted.copy(alpha = 0.8f),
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
                Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.08f)).padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(color))
                Text(label, style = Type.SmallStrong, color = P.railInk)
            }
            if (i < steps.lastIndex) Text("  then  ", style = Type.Tiny, color = P.railMuted)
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
