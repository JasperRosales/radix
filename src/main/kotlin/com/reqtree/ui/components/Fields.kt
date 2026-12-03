package com.reqtree.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.reqtree.ui.theme.Motion
import com.reqtree.ui.theme.P
import com.reqtree.ui.theme.Type

/** A labelled text input. The outline turns guilloche teal on focus and red with an error. */
@Composable
fun TextInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String?,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    password: Boolean = false,
    error: String? = null,
    help: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    leading: ImageVector? = null,
    onSubmit: (() -> Unit)? = null,
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    var reveal by remember { mutableStateOf(false) }
    val outline by animateColorAsState(
        when { error != null -> P.blocked; focused -> P.guilloche; else -> P.line }, Motion.enter(Motion.SHORT),
    )
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        label?.let { Text(it, style = Type.SmallStrong, color = P.ink) }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            minLines = minLines,
            interactionSource = source,
            textStyle = Type.Body.copy(color = P.ink),
            cursorBrush = SolidColor(P.guilloche),
            visualTransformation = if (password && !reveal) PasswordVisualTransformation() else VisualTransformation.None,
            modifier = Modifier.fillMaxWidth().onPreviewKeyEvent { e ->
                if (onSubmit != null && e.type == KeyEventType.KeyDown && e.key == Key.Enter && (singleLine || !e.isShiftPressed)) {
                    onSubmit(); true
                } else false
            },
            decorationBox = { inner ->
                Row(
                    Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(P.sheet)
                        .border(if (focused) 1.6.dp else 1.dp, outline, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = if (singleLine) 10.dp else 12.dp),
                    verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
                ) {
                    leading?.let { Icon(it, null, Modifier.size(18.dp), tint = P.faint); Box(Modifier.width(10.dp)) }
                    Box(Modifier.weight(1f).heightIn(min = 20.dp)) {
                        if (value.isEmpty() && placeholder != null) Text(placeholder, style = Type.Body, color = P.faint)
                        inner()
                    }
                    if (password) {
                        Icon(
                            if (reveal) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            if (reveal) "Hide password" else "Show password",
                            Modifier.size(18.dp).clickable { reveal = !reveal }.pointerHoverIcon(PointerIcon.Hand),
                            tint = P.faint,
                        )
                    }
                }
            },
        )
        AnimatedVisibility(error != null || help != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            Text(error ?: help.orEmpty(), style = Type.Small, color = if (error != null) P.blocked else P.muted)
        }
    }
}

/** A drop-down picker that shows the current choice like an input. */
@Composable
fun <T> Select(
    label: String?,
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    display: (T) -> String,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        label?.let { Text(it, style = Type.SmallStrong, color = P.ink) }
        Box {
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(P.sheet)
                    .border(1.dp, if (open) P.guilloche else P.line, RoundedCornerShape(10.dp))
                    .clickable { open = true }
                    .pointerHoverIcon(PointerIcon.Hand)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(display(selected), Modifier.weight(1f), style = Type.Body, color = P.ink, maxLines = 1)
                Icon(Icons.Rounded.ExpandMore, null, Modifier.size(18.dp), tint = P.muted)
            }
            DropdownMenu(open, onDismissRequest = { open = false }, modifier = Modifier.background(P.sheet)) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(display(option), style = Type.Body, color = if (option == selected) P.guilloche else P.ink) },
                        onClick = { onSelect(option); open = false },
                    )
                }
            }
        }
    }
}

/** A row of pill-shaped choices; the selected one fills in. */
@Composable
fun <T> ChoiceRow(options: List<T>, selected: T?, onSelect: (T) -> Unit, label: (T) -> String, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option -> Chip(label(option), option == selected, { onSelect(option) }) }
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, leading: (@Composable () -> Unit)? = null) {
    val bg by animateColorAsState(if (selected) P.ink else P.sheet, Motion.enter(Motion.SHORT))
    val fg by animateColorAsState(if (selected) P.paper else P.ink, Motion.enter(Motion.SHORT))
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, if (selected) bg else P.line, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        leading?.invoke()
        Text(text, style = Type.SmallStrong, color = fg)
    }
}

@Composable
fun Toggle(checked: Boolean, onChange: (Boolean) -> Unit, label: String, modifier: Modifier = Modifier, help: String? = null) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Switch(
            checked, onChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = P.guilloche, checkedThumbColor = P.sheet,
                uncheckedTrackColor = P.tint, uncheckedThumbColor = P.faint, uncheckedBorderColor = P.line,
            ),
        )
        Column {
            Text(label, style = Type.BodyStrong, color = P.ink)
            help?.let { Text(it, style = Type.Small, color = P.muted) }
        }
    }
}
