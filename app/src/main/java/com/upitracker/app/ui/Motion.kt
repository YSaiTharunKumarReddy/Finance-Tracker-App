package com.upitracker.app.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.roundToLong

/*
 * Small motion toolkit used across the app. Everything here is short (under ~0.8 s), runs on the
 * GPU layer where possible, and never hides a number: values count up to their real figure and
 * entrance fades finish within a fraction of a second.
 */

/** Springy press: shrinks while held, overshoots a little on release. */
private val pressSpring = spring<Float>(dampingRatio = 0.45f, stiffness = 600f)

/** A light tick of vibration, like a physical button. */
@Composable
fun rememberHaptic(): () -> Unit {
    val view = LocalView.current
    return remember(view) { { view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) } }
}

/** Shrinks (and optionally tilts back) the element while [source] is pressed. */
fun Modifier.pressScale(source: InteractionSource, scaleDown: Float = 0.94f, tilt: Boolean = false): Modifier = composed {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) scaleDown else 1f, pressSpring, label = "press-scale")
    val rotation by animateFloatAsState(if (pressed && tilt) 8f else 0f, pressSpring, label = "press-tilt")
    graphicsLayer {
        scaleX = scale
        scaleY = scale
        rotationX = rotation
        cameraDistance = 12 * density
    }
}

/** Clickable with ripple, a squeeze-and-spring on press, and a haptic tick. */
fun Modifier.bounceClick(
    scaleDown: Float = 0.95f,
    tilt: Boolean = false,
    shape: Shape? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val haptic = rememberHaptic()
    this
        .pressScale(source, scaleDown, tilt)
        .then(if (shape != null) Modifier.clip(shape) else Modifier)
        .clickable(interactionSource = source, indication = LocalIndication.current) {
            haptic()
            onClick()
        }
}

@Composable
fun BouncyButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val haptic = rememberHaptic()
    Button(
        onClick = { haptic(); onClick() },
        modifier = modifier.pressScale(source),
        enabled = enabled,
        interactionSource = source,
        content = content,
    )
}

@Composable
fun BouncyOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val haptic = rememberHaptic()
    OutlinedButton(
        onClick = { haptic(); onClick() },
        modifier = modifier.pressScale(source),
        enabled = enabled,
        interactionSource = source,
        content = content,
    )
}

@Composable
fun BouncyTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val haptic = rememberHaptic()
    TextButton(
        onClick = { haptic(); onClick() },
        modifier = modifier.pressScale(source),
        enabled = enabled,
        interactionSource = source,
        content = content,
    )
}

private fun lerp(from: Long, to: Long, f: Float): Long =
    if (f >= 1f) to else from + ((to - from) * f.toDouble()).roundToLong()

/**
 * An amount that counts up to [target] when first shown, and rolls from the old to the new value
 * when it changes. Always lands exactly on [target].
 */
@Composable
fun animatedPaise(target: Long, durationMs: Int = 750): Long {
    val progress = remember { Animatable(0f) }
    val from = remember { mutableLongStateOf(0L) }
    val to = remember { mutableLongStateOf(target) }
    LaunchedEffect(target) {
        from.longValue = lerp(from.longValue, to.longValue, progress.value)
        to.longValue = target
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMs, easing = FastOutSlowInEasing))
    }
    return lerp(from.longValue, to.longValue, progress.value)
}

/** 0 → 1 once when shown and again whenever [key] changes; used to draw charts in. */
@Composable
fun rememberDrawIn(key: Any?, durationMs: Int = 800, delayMs: Long = 0): Float {
    val a = remember(key) { Animatable(0f) }
    LaunchedEffect(key) {
        if (delayMs > 0) delay(delayMs)
        a.animateTo(1f, tween(durationMs, easing = FastOutSlowInEasing))
    }
    return a.value
}

/** Remembers which list items already played their entrance, so scrolling back doesn't replay it. */
class AppearTracker {
    internal val seen = HashSet<Any>()
}

@Composable
fun rememberAppearTracker(): AppearTracker = remember { AppearTracker() }

/**
 * Slides the element up and fades it in the first time it appears. Items near the top are
 * staggered by [index] so a screen builds itself in a quick cascade.
 */
fun Modifier.appear(tracker: AppearTracker? = null, key: Any = Unit, index: Int = 0): Modifier = composed {
    val first = remember { tracker?.seen?.add(key) ?: true }
    val a = remember { Animatable(if (first) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (a.value < 1f) {
            if (index in 0..9) delay(index * 45L)
            a.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow))
        }
    }
    graphicsLayer {
        val v = a.value
        alpha = v.coerceIn(0f, 1f)
        translationY = (1f - v) * 36.dp.toPx()
        val s = 0.96f + 0.04f * v
        scaleX = s
        scaleY = s
    }
}
