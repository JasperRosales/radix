package com.reqtree.ui.core

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.hoverable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.reqtree.ui.theme.Motion

/**
 * Animates from 0 to [target] when first shown, then follows later changes.
 * (`animateFloatAsState` starts at its target, so figures and bars would never fill on arrival.)
 */
@Composable
fun animateFromZero(target: Float, durationMillis: Int = 1100, delayMillis: Int = 0): Float {
    val value = remember { Animatable(0f) }
    LaunchedEffect(target) { value.animateTo(target, Motion.glide(durationMillis, delayMillis)) }
    return value.value
}

/**
 * Fades in and rises a little the first time it appears. [index] staggers siblings.
 * The animation runs in the draw layer, so it costs no recomposition.
 */
fun Modifier.reveal(index: Int = 0, distance: Dp = 16.dp, durationMillis: Int = 700): Modifier = composed {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, Motion.glide(durationMillis, Motion.stagger(index))) }
    val px = with(LocalDensity.current) { distance.toPx() }
    graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * px
    }
}

/** Cards lift a couple of pixels and gain a soft shadow while hovered. */
fun Modifier.hoverLift(lift: Dp = 3.dp, shadow: Dp = 18.dp, corner: Dp = 16.dp): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val t by animateFloatAsState(if (hovered) 1f else 0f, Motion.glide(Motion.LONG))
    val density = LocalDensity.current
    this.hoverable(source).graphicsLayer {
        translationY = -t * with(density) { lift.toPx() }
        shadowElevation = t * with(density) { shadow.toPx() }
        shape = androidx.compose.foundation.shape.RoundedCornerShape(corner)
        clip = false
        ambientShadowColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.35f)
        spotShadowColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.35f)
    }
}
