package com.kaii.photos.compose.editing_view

import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import com.kaii.photos.helpers.Screens

/** the editors slide over the screen that opened them, so that screen shouldn't move */
fun NavBackStackEntry.isEditor() =
    destination.hasRoute<Screens.ImageEditor>() || destination.hasRoute<Screens.VideoEditor>()
