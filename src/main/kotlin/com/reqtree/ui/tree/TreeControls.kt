package com.reqtree.ui.tree

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.unit.dp
import com.reqtree.ui.components.IconAction
import com.reqtree.ui.theme.P
import com.reqtree.ui.theme.Type

@Composable
fun ZoomControls(viewport: TreeViewport, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(P.sheet).border(1.dp, P.line, RoundedCornerShape(14.dp)).padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        IconAction(Icons.Rounded.Add, "Zoom in", { viewport.zoom(1.2f, Offset(400f, 300f)) }, size = 34)
        IconAction(Icons.Rounded.Remove, "Zoom out", { viewport.zoom(1 / 1.2f, Offset(400f, 300f)) }, size = 34)
        IconAction(Icons.Rounded.CenterFocusStrong, "Fit to screen", { viewport.refit() }, size = 34)
    }
}

/** What the colours and lines mean. */
@Composable
fun TreeLegend(modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(14.dp)).background(P.sheet).border(1.dp, P.line, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Swatch(P.done, "Completed")
        Swatch(P.verify, "Needs verification")
        Swatch(P.pending, "Ready to start")
        Swatch(P.blocked, "Blocked")
        Swatch(P.slate, "Not applicable")
        Dashed(P.swap, "Accepted alternative")
        Text("Drag to move · scroll to zoom", style = Type.Tiny, color = P.faint)
    }
}

@Composable
private fun Swatch(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(color))
        Text(label, style = Type.Tiny, color = P.muted)
    }
}

@Composable
private fun Dashed(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.width(22.dp).height(8.dp)) {
            drawLine(color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f)))
        }
        Text(label, style = Type.Tiny, color = P.muted)
    }
}
