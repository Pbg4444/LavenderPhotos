package com.kaii.photos.compose.single_photo

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastForEach
import androidx.compose.ui.util.lerp
import com.kaii.photos.helpers.AnimationConstants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import me.saket.telephoto.zoomable.ZoomableState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.withSign

/** how far two fingers have to turn before the content turns with them, in degrees */
private const val ROTATION_THRESHOLD = 10f

/** if the fingers moved apart or together by about this much first, it's a zoom and not a rotation */
private const val ZOOM_THRESHOLD = 0.2f

private fun Float.toRadians() = this * PI.toFloat() / 180f

@Stable
class RotationState(initialQuarterTurns: Int = 0) {
    /** how many times the content was turned clockwise by 90 degrees */
    var quarterTurns by mutableIntStateOf(initialQuarterTurns)
        private set

    /** how far the content is turned on top of [quarterTurns] while it follows the fingers or settles */
    var degrees by mutableFloatStateOf(0f)
        private set

    /** how much the fingers scale the content while turning it */
    var scale by mutableFloatStateOf(1f)
        private set

    /** how much larger the content fits once it's turned by another 90 degrees */
    private var turnedScale by mutableFloatStateOf(1f)

    /** [scale], and growing or shrinking to the size the content is going to have once it's turned */
    val totalScale: Float
        get() = scale * lerp(1f, turnedScale, sin(degrees.toRadians()).pow(2))

    val isSideways: Boolean
        get() = quarterTurns % 2 != 0

    private var settling: Job? = null

    fun start(turnedScale: Float) {
        settling?.cancel()

        this.turnedScale = turnedScale
    }

    fun turnBy(degrees: Float, zoom: Float) {
        this.degrees += degrees
        this.scale = (this.scale * zoom).coerceIn(0.5f, 2f)
    }

    /** animates to the closest multiple of 90 degrees */
    fun settle(
        scope: CoroutineScope,
        zoomableState: ZoomableState,
        keepZoom: Boolean
    ) {
        settling?.cancel()
        settling = scope.launch {
            val turns = (degrees / 90f).roundToInt()
            val startDegrees = degrees
            val startScale = scale

            coroutineScope {
                // the content is laid out differently afterwards, so the old zoom wouldn't make sense anymore
                if (turns != 0 || !keepZoom) launch {
                    withFrameNanos {} // the zoomable starts its own animation when the fingers are lifted, replace that one
                    zoomableState.resetZoom(
                        animationSpec = tween(durationMillis = AnimationConstants.DURATION_SHORT)
                    )
                }

                Animatable(0f).animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = AnimationConstants.DURATION_SHORT)
                ) {
                    degrees = lerp(startDegrees, turns * 90f, value)
                    scale = lerp(startScale, 1f, value)
                }
            }

            quarterTurns = (quarterTurns + turns).mod(4)
            degrees = 0f
            scale = 1f
        }
    }

    fun reset() {
        settling?.cancel()

        quarterTurns = 0
        degrees = 0f
        scale = 1f
    }

    companion object {
        val Saver: Saver<RotationState, Int> = Saver(
            save = { it.quarterTurns },
            restore = { RotationState(it) }
        )
    }
}

@Composable
fun rememberRotationState(): RotationState = rememberSaveable(saver = RotationState.Saver) { RotationState() }

/** lets the user turn [content] in 90 degree steps by moving two fingers in a circle */
@Composable
fun RotatableBox(
    state: RotationState,
    zoomableState: ZoomableState,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .pointerInput(state, zoomableState) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)

                    val wasZoomed = (zoomableState.zoomFraction ?: 0f) > 0.01f
                    var degrees = 0f
                    var zoom = 1f
                    var isZooming = false
                    var isTurning = false

                    try {
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)

                            if (isTurning) {
                                state.turnBy(
                                    degrees = event.calculateRotation(),
                                    zoom = event.calculateZoom()
                                )
                            } else if (!isZooming) {
                                degrees += event.calculateRotation()
                                zoom *= event.calculateZoom()

                                val zoomed = abs(ln(zoom))
                                isZooming = zoomed > ZOOM_THRESHOLD

                                if (!isZooming && abs(degrees) > ROTATION_THRESHOLD && abs(degrees).toRadians() > zoomed) {
                                    isTurning = true

                                    state.start(
                                        turnedScale = turnedScale(
                                            viewport = if (state.isSideways) Size(size.height.toFloat(), size.width.toFloat()) else size.toSize(),
                                            content = zoomableState.contentSize()
                                        )
                                    )
                                    state.turnBy(
                                        degrees = degrees - ROTATION_THRESHOLD.withSign(degrees),
                                        zoom = 1f
                                    )
                                }
                            }

                            // don't zoom or swipe to another photo at the same time
                            if (isTurning) event.changes.fastForEach { it.consume() }
                        } while (event.changes.fastAny { it.pressed })
                    } finally {
                        if (isTurning) {
                            state.settle(
                                scope = coroutineScope,
                                zoomableState = zoomableState,
                                keepZoom = wasZoomed
                            )
                        }
                    }
                }
            }
    ) {
        Box(
            modifier = Modifier
                .layout { measurable, constraints ->
                    val width = constraints.maxWidth
                    val height = constraints.maxHeight

                    val placeable = measurable.measure(
                        if (state.isSideways) Constraints.fixed(width = height, height = width)
                        else Constraints.fixed(width = width, height = height)
                    )

                    layout(width, height) {
                        placeable.place(
                            x = (width - placeable.width) / 2,
                            y = (height - placeable.height) / 2
                        )
                    }
                }
                .graphicsLayer {
                    rotationZ = state.quarterTurns * 90f + state.degrees
                    scaleX = state.totalScale
                    scaleY = state.totalScale
                }
        ) {
            content()
        }
    }
}

@Suppress("DEPRECATION") // the replacement is experimental
private fun ZoomableState.contentSize() = contentTransformation.contentSize

/** how much larger [content] fits into a [viewport] that's turned by 90 degrees */
private fun turnedScale(viewport: Size, content: Size): Float {
    if (!content.isSpecified || content.isEmpty() || viewport.isEmpty()) return 1f

    val aspectRatio = content.width / content.height

    return min(viewport.height, viewport.width * aspectRatio) / min(viewport.width, viewport.height * aspectRatio)
}
