package io.github.lemonade1921.centcims.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The springs of the app, so that everything bounces alike. Android's "Remove animations" setting
 * turns them all off, because Compose animations already follow it.
 */
object Springs {
    /** A clear bounce: tabs, buttons and things that pop up. */
    fun <T> bouncy(): FiniteAnimationSpec<T> = spring(0.5f, Spring.StiffnessMediumLow)

    /** A gentle bounce: sizes and colours. */
    fun <T> gentle(): FiniteAnimationSpec<T> = spring(0.7f, Spring.StiffnessMediumLow)

    /** Slow with a little bounce: progress bars. */
    fun <T> slow(): FiniteAnimationSpec<T> = spring(0.65f, Spring.StiffnessVeryLow)

    val move: FiniteAnimationSpec<IntOffset> =
        spring(0.65f, Spring.StiffnessMediumLow, IntOffset.VisibilityThreshold)
}

/**
 * Sinks a little while pressed and springs back on release. It never consumes the touch, so it goes
 * next to any clickable, and letting go by scrolling springs back too.
 */
fun Modifier.bouncy(pressed: Float = 0.94f): Modifier = composed {
    val scale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    graphicsLayer { scaleX = scale.value; scaleY = scale.value }
        .pointerInput(pressed) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
                val sink = scope.launch { scale.animateTo(pressed, spring(1f, Spring.StiffnessHigh)) }
                waitForUpOrCancellation(PointerEventPass.Final)
                scope.launch {
                    sink.join() // so that a quick tap is seen too
                    scale.animateTo(1f, spring(0.35f, Spring.StiffnessMediumLow))
                }
            }
        }
}

/** Pops in the first time it is shown. [order] makes a row of things come in one after another. */
fun Modifier.popIn(order: Int = 0): Modifier = composed {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(order * 50L)
        progress.animateTo(1f, spring(0.5f, Spring.StiffnessMediumLow))
    }
    graphicsLayer {
        val p = progress.value
        alpha = p.coerceIn(0f, 1f)
        scaleX = 0.8f + 0.2f * p
        scaleY = scaleX
        translationY = (1 - p) * 16.dp.toPx()
    }
}

/** Jumps when [key] changes to something [worthIt], but not when it is first shown. */
fun Modifier.jumpOn(key: Any, worthIt: Boolean = true): Modifier = composed {
    val scale = remember { Animatable(1f) }
    var last by remember { mutableStateOf(key) }
    LaunchedEffect(key) {
        if (key == last) return@LaunchedEffect
        last = key
        if (!worthIt) return@LaunchedEffect scale.snapTo(1f)
        scale.snapTo(0.6f)
        scale.animateTo(1f, spring(0.3f, Spring.StiffnessMedium))
    }
    graphicsLayer { scaleX = scale.value; scaleY = scale.value }
}

/** Runs from zero to [value], and from there to each new value. */
@Composable
fun animateFromZero(value: Float, spec: FiniteAnimationSpec<Float>): State<Float> {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(value) { shown.animateTo(value, spec) }
    return shown.asState()
}
