package com.kaii.photos.helpers

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos

@Composable
fun rememberTabPagerState(tabCount: () -> Int): TabPagerState {
    val pagerState = rememberPagerState(pageCount = tabCount)
    val state = remember(pagerState) { TabPagerState(pagerState) }

    LaunchedEffect(state) {
        snapshotFlow { pagerState.isScrollInProgress }.collect { state.restoreOrder() }
    }

    return state
}

/** A pager that swipes straight to any tab, without scrolling through the ones in between.
 *
 * When the tabs aren't next to each other, the current one trades places with the
 * neighbour of the new one until the swipe is over. */
@Stable
class TabPagerState(
    val pagerState: PagerState
) {
    private var swappedPages by mutableStateOf<Pair<Int, Int>?>(null)

    val currentTab: Int
        get() = tabAt(pagerState.currentPage)

    val settledTab: Int
        get() = tabAt(pagerState.settledPage)

    /** The tab being swiped to, known as soon as the swipe starts. */
    val targetTab: Int
        get() = tabAt(pagerState.targetPage)

    /** The index of the tab that [page] shows. */
    fun tabAt(page: Int): Int {
        val (first, second) = swappedPages ?: return page

        return when (page) {
            first -> second
            second -> first
            else -> page
        }
    }

    suspend fun animateToTab(tab: Int) {
        if (pagerState.isScrollInProgress) pagerState.stopScroll()

        val target = tab.coerceIn(0, pagerState.pageCount - 1)
        val current = currentTab
        val neighbour = current.coerceIn(target - 1, target + 1)

        showCurrentTabAt(
            page = neighbour,
            swap = if (neighbour != current) Pair(neighbour, current) else null
        )

        pagerState.scroll {
            with(pagerState) { updateTargetPage(target) }

            // load the new tab first, otherwise the start of the swipe gets skipped
            withFrameNanos {}

            val pages = target - pagerState.currentPage - pagerState.currentPageOffsetFraction
            var scrolled = 0f

            animate(
                initialValue = 0f,
                targetValue = pages * pagerState.layoutInfo.pageSize,
                animationSpec = AnimationConstants.defaultSpring()
            ) { value, _ ->
                scrolled += scrollBy(value - scrolled)
            }
        }
    }

    internal fun restoreOrder() {
        if (swappedPages != null && !pagerState.isScrollInProgress) {
            showCurrentTabAt(page = currentTab, swap = null)
        }
    }

    private fun showCurrentTabAt(page: Int, swap: Pair<Int, Int>?) {
        swappedPages = swap

        if (page != pagerState.currentPage) {
            pagerState.requestScrollToPage(
                page = page,
                pageOffsetFraction = pagerState.currentPageOffsetFraction
            )
        }
    }
}
