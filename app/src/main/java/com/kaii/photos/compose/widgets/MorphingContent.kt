package com.kaii.photos.compose.widgets

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.util.fastForEach
import androidx.compose.ui.util.fastMap
import androidx.compose.ui.util.fastMaxOfOrNull
import androidx.compose.ui.util.lerp
import com.kaii.photos.helpers.AnimationConstants

/** turns [first] into [second] and back: the size goes straight from one to the other, while they fade into each other.
 * each of them needs to have a single root */
@Composable
fun MorphingContent(
    showSecond: Boolean,
    modifier: Modifier = Modifier,
    first: @Composable () -> Unit,
    second: @Composable () -> Unit
) {
    val progress = animateFloatAsState(
        targetValue = if (showSecond) 1f else 0f,
        animationSpec = tween(durationMillis = AnimationConstants.DURATION)
    )
    val firstVisible by remember { derivedStateOf { progress.value < 1f } }
    val secondVisible by remember { derivedStateOf { progress.value > 0f } }

    Layout(
        contents = listOf(
            { if (firstVisible || !showSecond) first() },
            { if (secondVisible || showSecond) second() }
        ),
        modifier = modifier
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val (firsts, seconds) = measurables.fastMap { list: List<Measurable> ->
            list.fastMap { it.measure(loose) }
        }

        val fraction = when {
            firsts.isEmpty() -> 1f
            seconds.isEmpty() -> 0f
            else -> progress.value
        }

        val width = constraints.constrainWidth(
            lerp(
                start = firsts.fastMaxOfOrNull { it.width } ?: 0,
                stop = seconds.fastMaxOfOrNull { it.width } ?: 0,
                fraction = fraction
            )
        )
        val height = constraints.constrainHeight(
            lerp(
                start = firsts.fastMaxOfOrNull { it.height } ?: 0,
                stop = seconds.fastMaxOfOrNull { it.height } ?: 0,
                fraction = fraction
            )
        )

        layout(width = width, height = height) {
            listOf(firsts to 1f - fraction, seconds to fraction).fastForEach { (placeables, visibility) ->
                placeables.fastForEach { placeable ->
                    placeable.placeWithLayer(
                        x = (width - placeable.width) / 2,
                        y = (height - placeable.height) / 2,
                        zIndex = visibility // the one that stays gets the touches
                    ) {
                        // the wider one shrinks with the available space, so nothing is cut off
                        val scale = (width.toFloat() / placeable.width.coerceAtLeast(1)).coerceAtMost(1f)
                        scaleX = scale
                        scaleY = scale

                        // the leaving one is gone a bit earlier, so they don't cover each other for long
                        alpha = ((visibility - 0.3f) / 0.7f).coerceIn(0f, 1f)
                    }
                }
            }
        }
    }
}
