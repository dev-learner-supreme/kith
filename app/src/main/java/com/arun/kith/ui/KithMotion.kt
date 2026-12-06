package com.arun.kith.ui

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring

/**
 * One set of motion constants for the whole app.
 *
 * Material 3 "expressive" motion uses a low-stiffness spring for spatial
 * changes (position, size, expansion) and a stiff, non-bouncy spring for
 * effect changes (colour, alpha). Keeping both here means the camera chrome,
 * the caption box and the bottom bar all settle with the same rhythm instead
 * of each screen inventing its own curve.
 */
object KithMotion {
    private const val SPATIAL_DAMPING = 0.82f
    private const val SPATIAL_STIFFNESS = Spring.StiffnessMediumLow

    private const val EFFECT_DAMPING = Spring.DampingRatioNoBouncy
    private const val EFFECT_STIFFNESS = 900f

    /** Position and size changes: a light spring with a small, soft settle. */
    fun <T> spatial(): FiniteAnimationSpec<T> = spring(
        dampingRatio = SPATIAL_DAMPING,
        stiffness = SPATIAL_STIFFNESS
    )

    /**
     * Full-screen pages: the same spring feel with no overshoot, so a page that
     * is touched mid-animation settles instead of wobbling.
     */
    fun <T> page(): FiniteAnimationSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    /** Colour and alpha changes: firm and non-bouncy so they do not shimmer. */
    fun <T> effects(): FiniteAnimationSpec<T> = spring(
        dampingRatio = EFFECT_DAMPING,
        stiffness = EFFECT_STIFFNESS
    )
}
