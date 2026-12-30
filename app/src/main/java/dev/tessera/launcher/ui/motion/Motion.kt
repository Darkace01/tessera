package dev.tessera.launcher.ui.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import dev.tessera.launcher.data.Motion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

val LocalMotion = staticCompositionLocalOf { Motion.Lively }
val LocalPaneActive = compositionLocalOf { true }

@Composable
fun <T> lively(bounce: Float = Spring.DampingRatioLowBouncy, speed: Float = Spring.StiffnessMediumLow, threshold: T? = null): FiniteAnimationSpec<T> = when (LocalMotion.current) {
    Motion.Lively -> spring(bounce, speed, threshold)
    Motion.Gentle -> spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMedium, threshold)
    Motion.Off -> snap()
}

@Composable
fun Modifier.pressable(source: InteractionSource, depth: Float = 0.92f): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && LocalMotion.current != Motion.Off) depth else 1f, lively(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "press")
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun Modifier.appear(wait: Int, enabled: Boolean = true): Modifier {
    val play = enabled && LocalMotion.current != Motion.Off
    val shown = remember { Animatable(if (play) 0f else 1f) }
    val spec = lively<Float>()
    LaunchedEffect(Unit) {
        if (shown.value == 1f) return@LaunchedEffect
        delay(wait.toLong())
        shown.animateTo(1f, spec)
    }
    return graphicsLayer {
        alpha = shown.value.coerceIn(0f, 1f)
        scaleX = 0.7f + 0.3f * shown.value
        scaleY = scaleX
        translationY = (1 - shown.value) * 14.dp.toPx()
    }
}

@Composable
fun Modifier.smoothSize(): Modifier =
    if (LocalMotion.current == Motion.Off) this else animateContentSize(lively(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow, IntSize.VisibilityThreshold))

@Composable
fun Modifier.glide(enabled: Boolean = true): Modifier {
    if (LocalMotion.current == Motion.Off) return this
    val scope = rememberCoroutineScope()
    val spec = lively<IntOffset>(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow, IntOffset.VisibilityThreshold)
    var target by remember { mutableStateOf<IntOffset?>(null) }
    val holder = remember { arrayOfNulls<Animatable<IntOffset, AnimationVector2D>>(1) }
    return onPlaced { target = it.positionInParent().round() }.offset {
        val goal = target ?: return@offset IntOffset.Zero
        val current = holder[0] ?: Animatable(goal, IntOffset.VectorConverter).also { holder[0] = it }
        if (!enabled) {
            if (current.value != goal) scope.launch { current.snapTo(goal) }
            return@offset IntOffset.Zero
        }
        if (current.targetValue != goal) scope.launch { current.animateTo(goal, spec) }
        current.value - goal
    }
}

@Composable
fun LazyGridItemScope.moving(): Modifier = if (LocalMotion.current == Motion.Off) Modifier else Modifier.animateItem(placementSpec = lively(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow, IntOffset.VisibilityThreshold))

@Composable
fun LazyItemScope.moving(): Modifier = if (LocalMotion.current == Motion.Off) Modifier else Modifier.animateItem(placementSpec = lively(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow, IntOffset.VisibilityThreshold))

@Composable
fun popIn(): EnterTransition = if (LocalMotion.current == Motion.Off) EnterTransition.None else fadeIn() + scaleIn(lively(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), 0.4f)

@Composable
fun popOut(): ExitTransition = if (LocalMotion.current == Motion.Off) ExitTransition.None else fadeOut() + scaleOut(targetScale = 0.4f)

@Composable
fun <T> Swap(target: T, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    val enter = popIn()
    val exit = popOut()
    AnimatedContent(target, modifier, transitionSpec = { enter togetherWith exit using SizeTransform(clip = false) }, label = "swap") { content(it) }
}

@Composable
fun RollingText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    if (LocalMotion.current == Motion.Off) {
        Text(text, modifier, color = color, style = style, maxLines = 1)
        return
    }
    val spec = lively<IntOffset>(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow, IntOffset.VisibilityThreshold)
    Row(modifier) {
        text.forEachIndexed { index, character ->
            key(index - text.length) {
                AnimatedContent(
                    character,
                    transitionSpec = { (slideInVertically(spec) { it / 2 } + fadeIn()) togetherWith (slideOutVertically(spec) { -it / 2 } + fadeOut()) using SizeTransform(clip = false) },
                    label = "digit",
                ) { Text(it.toString(), color = color, style = style, maxLines = 1) }
            }
        }
    }
}

@Composable
fun Pop(visible: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    AnimatedVisibility(visible, modifier, popIn(), popOut(), "pop") { content() }
}

@Composable
fun Unfold(visible: Boolean, content: @Composable () -> Unit) {
    val still = LocalMotion.current == Motion.Off
    AnimatedVisibility(visible, enter = if (still) EnterTransition.None else fadeIn() + expandVertically(), exit = if (still) ExitTransition.None else fadeOut() + shrinkVertically(), label = "unfold") { content() }
}

@Composable
fun rise(target: Float): State<Float> {
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { ready = true }
    return animateFloatAsState(if (ready || LocalMotion.current == Motion.Off) target else 0f, lively(Spring.DampingRatioNoBouncy, Spring.StiffnessLow), label = "rise")
}

@Composable
fun Modifier.wiggle(on: Boolean, index: Int): Modifier {
    if (!on || LocalMotion.current != Motion.Lively) return this
    val turn = rememberInfiniteTransition(label = "wiggle").animateFloat(
        -1.6f, 1.6f, infiniteRepeatable(tween(150 + index % 3 * 14), RepeatMode.Reverse, StartOffset(index % 4 * 45)), "wiggle",
    )
    return graphicsLayer { rotationZ = turn.value }
}
