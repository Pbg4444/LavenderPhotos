package com.kaii.photos.compose.videoplayer

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kaii.photos.helpers.AnimationConstants
import kotlinx.coroutines.flow.collectLatest

/** In Seconds, normal playback never moves further than this at once, not even at 4x speed */
private const val MAX_PLAYBACK_STEP = 2f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoPlayerSeekbar(
    currentPosition: () -> Float,
    duration: () -> Float,
    modifier: Modifier = Modifier,
    onValueChangeFinished: () -> Unit = {},
    onValueChange: (Float) -> Unit
) {
    val localInteractionSource = remember { MutableInteractionSource() }
    val isDraggingSlider by localInteractionSource.collectIsDraggedAsState()

    val latestPosition by rememberUpdatedState(currentPosition)
    val animatedPosition = remember { Animatable(currentPosition()) }

    LaunchedEffect(Unit) {
        snapshotFlow { latestPosition() }.collectLatest { position ->
            // only smooth out playback, skipping and starting over should show right away
            if (isDraggingSlider || position - animatedPosition.value !in 0f..MAX_PLAYBACK_STEP) {
                animatedPosition.snapTo(position)
            } else {
                animatedPosition.animateTo(
                    targetValue = position,
                    animationSpec = tween(
                        durationMillis = AnimationConstants.DURATION,
                        easing = LinearEasing
                    )
                )
            }
        }
    }

    val colors = SliderDefaults.colors()

    Slider(
        value = animatedPosition.value,
        valueRange = 0f..duration().coerceAtLeast(0f),
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        thumb = {
            Spacer(
                modifier = Modifier
                    .size(width = 3.dp, height = 20.dp)
                    .background(colors.activeTrackColor, CircleShape)
            )
        },
        track = { sliderState ->
            // one bar that changes color at the thumb, without a gap around it
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .drawBehind {
                        val end = sliderState.valueRange.endInclusive
                        val playedWidth =
                            if (end > 0f) size.width * (sliderState.value / end).coerceIn(0f, 1f)
                            else 0f

                        drawRect(color = colors.inactiveTrackColor)
                        drawRect(
                            color = colors.activeTrackColor,
                            topLeft = Offset(
                                x = if (layoutDirection == LayoutDirection.Rtl) size.width - playedWidth else 0f,
                                y = 0f
                            ),
                            size = Size(playedWidth, size.height)
                        )
                    }
            )
        },
        interactionSource = localInteractionSource,
        modifier = modifier
            .height(32.dp)
    )
}
