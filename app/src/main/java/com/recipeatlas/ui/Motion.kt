package com.recipeatlas.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut

/**
 * Screen motion in one place: the old screen fades out first, then the new one fades in while sliding a short way.
 * The two are never drawn over each other at full strength, which keeps the work per frame low on weak phones.
 * The system "remove animations" setting switches all of this off.
 */
object Motion {
    const val TOTAL_MS = 300
    private const val OUT_MS = 90
    private const val IN_MS = TOTAL_MS - OUT_MS

    /** The slide covers one twelfth of the screen width. */
    private const val SLIDE_PART = 12

    val Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** Between tabs: fade only. */
    fun fadeEnter(): EnterTransition = fadeIn(tween(IN_MS, OUT_MS, LinearEasing))
    fun fadeExit(): ExitTransition = fadeOut(tween(OUT_MS, easing = LinearEasing))

    /** Going deeper slides towards [SlideDirection.Start], going back towards End; both follow the reading direction. */
    fun slideEnter(scope: AnimatedContentTransitionScope<*>, to: SlideDirection): EnterTransition =
        fadeEnter() + scope.slideIntoContainer(to, tween(TOTAL_MS, easing = Easing)) { it / SLIDE_PART }

    fun slideExit(scope: AnimatedContentTransitionScope<*>, to: SlideDirection): ExitTransition =
        fadeExit() + scope.slideOutOfContainer(to, tween(TOTAL_MS, easing = Easing)) { it / SLIDE_PART }
}
