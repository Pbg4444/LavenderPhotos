package com.kaii.photos.compose.widgets

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.BottomSheet
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scrim
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.kaii.photos.R

/** A modal bottom sheet that is part of the current screen instead of having its own window.
 * It moves along with the screen's transitions, and is still open when navigating back to it.
 *
 * Place it after the content it should cover, in the same box. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Suppress("UnusedBoxWithConstraintsScope")
@Composable
fun OverlayBottomSheet(
    sheetState: SheetState,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = BottomSheetDefaults.ExpandedShape,
    containerColor: Color = BottomSheetDefaults.ContainerColor,
    tonalElevation: Dp = BottomSheetDefaults.Elevation,
    contentWindowInsets: @Composable () -> WindowInsets = { BottomSheetDefaults.modalWindowInsets },
    content: @Composable ColumnScope.() -> Unit
) {
    // back handlers added last come first, and lists or scaffolds only add theirs during layout.
    // composing the sheet during layout too makes sure it comes before anything it covers
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .semantics { isTraversalGroup = true }
    ) {
        val isScrimVisible by remember(sheetState) {
            derivedStateOf { sheetState.targetValue != SheetValue.Hidden }
        }
        val scrimAlpha by animateFloatAsState(
            targetValue = if (isScrimVisible) 1f else 0f,
            animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec()
        )

        Scrim(
            contentDescription = stringResource(id = R.string.close),
            onClick = onDismissRequest,
            alpha = { scrimAlpha }
        )

        BottomSheet(
            state = sheetState,
            onDismissRequest = onDismissRequest,
            shape = shape,
            containerColor = containerColor,
            tonalElevation = tonalElevation,
            contentWindowInsets = contentWindowInsets,
            content = content,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .then(modifier)
                .keepFocus()
        )

        if (sheetState.hasExpandedState) {
            LaunchedEffect(sheetState) {
                // it's already expanded when navigating back
                if (sheetState.targetValue == SheetValue.Hidden) sheetState.show()
            }
        }
    }
}

/** Stops the keyboard or a controller from focusing anything else on the screen. */
@Composable
private fun Modifier.keepFocus(): Modifier {
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val inputMode = LocalInputModeManager.current.inputMode
    var hasFocus by remember { mutableStateOf(false) }

    LaunchedEffect(inputMode) {
        // typing changes the input mode too, don't take the focus from a text field
        if (!hasFocus) {
            focusManager.clearFocus()
            focusRequester.requestFocus()
        }
    }

    return this
        .focusRequester(focusRequester)
        .onFocusChanged { hasFocus = it.hasFocus }
        .focusProperties { onExit = { cancelFocusChange() } }
        .focusGroup()
}
