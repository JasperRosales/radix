package com.reqtree.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.reqtree.ui.theme.Motion
import com.reqtree.ui.theme.P
import com.reqtree.ui.theme.Type

/** Text tabs with an underline that slides to the chosen one. */
@Composable
fun <T> Tabs(tabs: List<T>, selected: T, onSelect: (T) -> Unit, label: (T) -> String, modifier: Modifier = Modifier, count: (T) -> Int? = { null }) {
    val density = LocalDensity.current
    val bounds = remember { mutableStateMapOf<Int, Pair<Dp, Dp>>() }
    val index = tabs.indexOf(selected).coerceAtLeast(0)
    val target = bounds[index]
    val x by animateDpAsState(target?.first ?: 0.dp, Motion.settle())
    val w by animateDpAsState(target?.second ?: 0.dp, Motion.settle())
    Column(modifier) {
        Box {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                tabs.forEachIndexed { i, tab ->
                    val color by animateColorAsState(if (i == index) P.ink else P.muted, Motion.enter(Motion.SHORT))
                    Row(
                        Modifier
                            .onGloballyPositioned { c -> bounds[i] = with(density) { c.positionInParent().x.toDp() to c.size.width.toDp() } }
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelect(tab) }
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(label(tab), style = Type.Label, color = color)
                        count(tab)?.let { Text("$it", style = Type.Tiny, color = P.faint) }
                    }
                }
            }
        }
        Box(Modifier.height(3.dp)) {
            Hairline(Modifier.offset(y = 1.dp))
            if (target != null) Box(Modifier.offset(x = x).width(w).height(3.dp).clip(RoundedCornerShape(2.dp)).background(P.guilloche))
        }
    }
}
