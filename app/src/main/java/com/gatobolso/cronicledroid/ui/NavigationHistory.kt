package com.gatobolso.cronicledroid.ui

import com.gatobolso.cronicledroid.data.AppSessionState
import com.gatobolso.cronicledroid.ui.screens.AdminSubTab
import com.gatobolso.cronicledroid.ui.screens.HistorySubTab

sealed interface AppDestination {
    data object Home : AppDestination
    data object Schedule : AppDestination
    data class EventEditor(val eventId: String? = null) : AppDestination
    data class History(
        val subTab: HistorySubTab = HistorySubTab.COMPLETED,
        val eventId: String? = null,
        val errorOnly: Boolean = false,
        val maxFailed: Int? = null
    ) : AppDestination
    data class JobDetails(val jobId: String) : AppDestination
    data object MyAccount : AppDestination
    data class Admin(
        val subTab: AdminSubTab = AdminSubTab.ACTIVITY,
        val targetId: String? = null
    ) : AppDestination
}

data class VisitedScreenEntry(
    val destination: AppDestination,
    val visitedAtMillis: Long = System.currentTimeMillis()
)

data class NavigationHistoryState(
    val backStack: List<AppDestination> = listOf(AppDestination.Home),
    val visitedHistory: List<VisitedScreenEntry> = listOf(VisitedScreenEntry(AppDestination.Home)),
    val maxEntries: Int = 50
) {
    val current: AppDestination
        get() = backStack.lastOrNull() ?: AppDestination.Home

    val canGoBack: Boolean
        get() = backStack.size > 1

    fun visit(dest: AppDestination, nowMillis: Long = System.currentTimeMillis()): NavigationHistoryState {
        if (current == dest) return this
        val nextStack = (backStack + dest).takeLast(maxEntries)
        val nextLog = if (visitedHistory.lastOrNull()?.destination == dest) {
            visitedHistory
        } else {
            (visitedHistory + VisitedScreenEntry(dest, nowMillis)).takeLast(maxEntries)
        }
        return copy(backStack = nextStack, visitedHistory = nextLog)
    }

    fun pop(): NavigationHistoryState {
        if (backStack.size <= 1) return this
        return copy(backStack = backStack.dropLast(1))
    }

    fun clearHistoryKeepCurrent(nowMillis: Long = System.currentTimeMillis()): NavigationHistoryState {
        val cur = current
        return copy(
            backStack = listOf(cur),
            visitedHistory = listOf(VisitedScreenEntry(cur, nowMillis))
        )
    }

    fun reset(nowMillis: Long = System.currentTimeMillis()): NavigationHistoryState =
        NavigationHistoryState(
            backStack = listOf(AppDestination.Home),
            visitedHistory = listOf(VisitedScreenEntry(AppDestination.Home, nowMillis)),
            maxEntries = maxEntries
        )
}

fun describeDestination(dest: AppDestination, session: AppSessionState): Pair<String, String> = when (dest) {
    is AppDestination.Home -> "Home" to "Dashboard & upcoming runs"
    is AppDestination.Schedule -> "Schedule" to "${session.schedule.size} event(s)"
    is AppDestination.EventEditor -> {
        if (dest.eventId == null) {
            "New Event" to "Create scheduled event"
        } else {
            val evTitle = session.schedule.firstOrNull { it.id == dest.eventId }?.title ?: dest.eventId
            "Edit Event" to evTitle
        }
    }
    is AppDestination.History -> {
        val sub = when (dest.subTab) {
            HistorySubTab.COMPLETED -> "All Completed"
            HistorySubTab.QUERY_ERRORS -> if (dest.errorOnly) "Errors Only" else "Query / Errors"
            HistorySubTab.EVENT_HISTORY -> {
                val evTitle = dest.eventId?.let { id -> session.schedule.firstOrNull { it.id == id }?.title ?: id }
                evTitle ?: "Event & Stats"
            }
        }
        "Completed Jobs" to sub
    }
    is AppDestination.JobDetails -> {
        val activeTitle = session.activeJobs[dest.jobId]?.eventTitle
        "Job #${dest.jobId}" to (activeTitle ?: "Job log & metrics")
    }
    is AppDestination.MyAccount -> "My Account" to if (session.isApiKeyMode) "API Key: ${session.user?.fullName.orEmpty()}" else "@${session.user?.username ?: "user"}"
    is AppDestination.Admin -> "Admin" to (dest.subTab.label + (dest.targetId?.let { " ($it)" } ?: ""))
}
