package com.reqtree.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.reqtree.ui.core.AppDispatchers
import com.reqtree.ui.core.Toast
import com.reqtree.ui.core.ToastKind
import com.reqtree.ui.core.Toaster
import com.reqtree.ui.theme.Motion
import com.reqtree.ui.theme.P
import com.reqtree.ui.theme.Type
import kotlinx.coroutines.delay
import java.awt.Desktop

private fun Modifier.swallowClicks() = clickable(MutableInteractionSource(), indication = null) {}

/** A centred dialog over a dimmed backdrop. Clicking the backdrop closes it. */
@Composable
fun Modal(visible: Boolean, onDismiss: () -> Unit, width: Dp = 480.dp, content: @Composable ColumnScope.() -> Unit) {
    AnimatedVisibility(visible, enter = fadeIn(Motion.enter()), exit = fadeOut(Motion.exit())) {
        Box(
            Modifier.fillMaxSize().background(P.scrim).clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier
                    .animateEnterExit(
                        enter = scaleIn(Motion.glide(560), initialScale = 0.94f) + slideInVertically(Motion.glide(620)) { it / 14 },
                        exit = scaleOut(Motion.exit(180), targetScale = 0.97f) + fadeOut(Motion.exit(160)),
                    )
                    .padding(24.dp)
                    .widthIn(max = width).fillMaxWidth()
                    .shadow(24.dp, RoundedCornerShape(20.dp), clip = false)
                    .clip(RoundedCornerShape(20.dp))
                    .background(P.sheet)
                    .swallowClicks()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                content = content,
            )
        }
    }
}

/** A panel that slides in from the right edge, for editing without leaving the page. */
@Composable
fun SideSheet(visible: Boolean, onDismiss: () -> Unit, width: Dp = 500.dp, content: @Composable ColumnScope.() -> Unit) {
    AnimatedVisibility(visible, enter = fadeIn(Motion.enter()), exit = fadeOut(Motion.exit())) {
        Box(
            Modifier.fillMaxSize().background(P.scrim).clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Column(
                Modifier
                    .animateEnterExit(
                        enter = slideInHorizontally(Motion.glide(640)) { it / 2 } + fadeIn(Motion.glide(400)),
                        exit = slideOutHorizontally(Motion.exit()) { it / 3 },
                    )
                    .width(width).fillMaxHeight()
                    .background(P.sheet)
                    .swallowClicks()
                    .verticalScroll(rememberScrollState())
                    .padding(28.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                content = content,
            )
        }
    }
}

@Composable
fun SheetHeader(title: String, subtitle: String? = null, onClose: () -> Unit) {
    Row(verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = Type.H2, color = P.ink)
            subtitle?.let { Text(it, style = Type.Small, color = P.muted) }
        }
        IconAction(Icons.Rounded.Close, "Close", onClose)
    }
}

@Composable
fun ConfirmDialog(
    visible: Boolean,
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    danger: Boolean = false,
) {
    Modal(visible, onDismiss, width = 440.dp) {
        Text(title, style = Type.H3, color = P.ink)
        Text(message, style = Type.Body, color = P.muted)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
            AppButton("Cancel", onDismiss, kind = ButtonKind.GHOST)
            AppButton(confirmLabel, { onConfirm(); onDismiss() }, kind = if (danger) ButtonKind.DANGER else ButtonKind.PRIMARY)
        }
    }
}

/** Toasts slide up from the bottom and leave on their own after a few seconds. */
@Composable
fun ToastHost(toaster: Toaster, modifier: Modifier = Modifier) {
    Column(modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.End) {
        toaster.items.toList().forEach { toast -> key(toast.id) { ToastCard(toast, toaster) } }
    }
}

@Composable
private fun ToastCard(toast: Toast, toaster: Toaster) {
    val state = remember { MutableTransitionState(false).apply { targetState = true } }
    val close = { state.targetState = false }
    if (!AppDispatchers.preview) {
        LaunchedEffect(toast.id) { delay(if (toast.file != null) 8000 else 4500); close() }
    }
    // Remove it only once it has finished sliding away.
    LaunchedEffect(state.currentState, state.isIdle) { if (!state.targetState && state.isIdle) toaster.dismiss(toast) }
    val (icon, color) = when (toast.kind) {
        ToastKind.SUCCESS -> Icons.Rounded.CheckCircle to P.done
        ToastKind.ERROR -> Icons.Rounded.ErrorOutline to P.blocked
        ToastKind.INFO -> Icons.Rounded.Info to P.guilloche
    }
    AnimatedVisibility(
        state,
        enter = slideInHorizontally(Motion.glide(620)) { it / 3 } + fadeIn(Motion.glide(420)) + scaleIn(Motion.glide(620), initialScale = 0.96f),
        exit = slideOutHorizontally(Motion.glide(420, easing = Motion.Silk)) { it / 2 } + fadeOut(Motion.exit(260)) +
            shrinkVertically(Motion.glide(420, 120, Motion.Silk)),
    ) {
        Row(
            Modifier.widthIn(max = 440.dp)
                .shadow(14.dp, RoundedCornerShape(14.dp), clip = false)
                .clip(RoundedCornerShape(14.dp)).background(P.ink)
                .border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, null, Modifier.size(20.dp), tint = color)
            Text(toast.message, Modifier.weight(1f, fill = false), style = Type.Small, color = P.paper)
            toast.file?.let { file ->
                LinkText("Open", {
                    runCatching { if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(file) }
                        .onFailure { toaster.error("Couldn't open the file. It's saved at ${file.absolutePath}") }
                    close()
                }, color = P.kraft)
            }
            IconAction(Icons.Rounded.Close, "Dismiss", { close() }, tint = P.faint, size = 30)
        }
    }
}
