package com.reqtree.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/**
 * Shared motion so every transition feels like it belongs to the same app.
 * Things arrive on [Glide] (fast start, long soft landing), leave quickly on [Exit],
 * and orchestrated moments (the splash) move on [Silk].
 */
object Motion {
    val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    /** Arrivals: quick to start, a long gentle settle. */
    val Glide = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    /** Symmetric, for things that travel from one state to another. */
    val Silk = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)
    /** A small overshoot, for things that bloom into place. */
    val Bloom = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)
    val Exit = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
    const val SHORT = 160
    const val MEDIUM = 280
    const val LONG = 520
    const val GRAND = 900
    /** Gap between items in a staggered entrance; capped so long lists don't drag. */
    fun stagger(index: Int): Int = 55 * index.coerceIn(0, 10)

    fun <T> enter(duration: Int = MEDIUM): FiniteAnimationSpec<T> = tween(duration, easing = Emphasized)
    fun <T> glide(duration: Int = LONG, delay: Int = 0, easing: Easing = Glide): FiniteAnimationSpec<T> = tween(duration, delay, easing)
    fun <T> exit(duration: Int = SHORT): FiniteAnimationSpec<T> = tween(duration, easing = Exit)
    fun <T> settle(): FiniteAnimationSpec<T> = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
    fun <T> snappy(): FiniteAnimationSpec<T> = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
}
