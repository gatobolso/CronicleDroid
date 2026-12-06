package com.gatobolso.cronicledroid

import com.gatobolso.cronicledroid.ui.AppDestination
import com.gatobolso.cronicledroid.ui.NavigationHistoryState
import com.gatobolso.cronicledroid.ui.screens.AdminSubTab
import com.gatobolso.cronicledroid.ui.screens.HistorySubTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationHistoryTest {

    @Test
    fun visitAndPop_preservesVisitedScreensAcrossTabsAndSubtabs() {
        var state = NavigationHistoryState()
        assertFalse(state.canGoBack)
        assertEquals(AppDestination.Home, state.current)

        state = state
            .visit(AppDestination.Schedule, 1000L)
            .visit(AppDestination.Schedule, 1500L) // duplicate ignored
            .visit(AppDestination.History(HistorySubTab.QUERY_ERRORS, errorOnly = true), 2000L)
            .visit(AppDestination.Admin(AdminSubTab.ACTIVITY), 3000L)
            .visit(AppDestination.Admin(AdminSubTab.USERS), 4000L)
            .visit(AppDestination.JobDetails("j1"), 5000L)
            .visit(AppDestination.EventEditor("e1"), 6000L)

        assertTrue(state.canGoBack)
        assertEquals(7, state.backStack.size)
        assertEquals(7, state.visitedHistory.size)
        assertEquals(AppDestination.EventEditor("e1"), state.current)

        state = state.pop()
        assertEquals(AppDestination.JobDetails("j1"), state.current)
        state = state.pop()
        assertEquals(AppDestination.Admin(AdminSubTab.USERS), state.current)
        state = state.pop()
        assertEquals(AppDestination.Admin(AdminSubTab.ACTIVITY), state.current)
        state = state.pop()
        assertEquals(AppDestination.History(HistorySubTab.QUERY_ERRORS, errorOnly = true), state.current)
        state = state.pop()
        assertEquals(AppDestination.Schedule, state.current)
        state = state.pop()
        assertEquals(AppDestination.Home, state.current)
        assertFalse(state.canGoBack)

        // Popping at root is a safe no-op
        state = state.pop()
        assertEquals(AppDestination.Home, state.current)
        assertFalse(state.canGoBack)
    }

    @Test
    fun clearHistoryKeepCurrent_retainsOnlyCurrentDestination() {
        var state = NavigationHistoryState()
            .visit(AppDestination.Schedule, 1000L)
            .visit(AppDestination.MyAccount, 2000L)

        state = state.clearHistoryKeepCurrent(3000L)
        assertFalse(state.canGoBack)
        assertEquals(AppDestination.MyAccount, state.current)
        assertEquals(1, state.visitedHistory.size)

        state = state.reset(4000L)
        assertEquals(AppDestination.Home, state.current)
        assertFalse(state.canGoBack)
    }
}
