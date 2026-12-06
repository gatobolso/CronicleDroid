package com.gatobolso.cronicledroid.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.gatobolso.cronicledroid.data.CronicleRepository
import com.gatobolso.cronicledroid.ui.components.CronicleHeaderBar
import com.gatobolso.cronicledroid.ui.screens.AdminScreen
import com.gatobolso.cronicledroid.ui.screens.EventEditorScreen
import com.gatobolso.cronicledroid.ui.screens.HistoryScreen
import com.gatobolso.cronicledroid.ui.screens.HistorySubTab
import com.gatobolso.cronicledroid.ui.screens.HomeScreen
import com.gatobolso.cronicledroid.ui.screens.JobDetailsScreen
import com.gatobolso.cronicledroid.ui.screens.LoginScreen
import com.gatobolso.cronicledroid.ui.screens.MyAccountScreen
import com.gatobolso.cronicledroid.ui.screens.ScheduleScreen
import com.gatobolso.cronicledroid.ui.theme.CronicleDroidTheme
import com.gatobolso.cronicledroid.ui.theme.ThemeMode
import kotlinx.coroutines.launch

@Composable
fun CronicleApp(repository: CronicleRepository) {
    val session by repository.session.collectAsState()
    val themeMode by repository.themeModeFlow.collectAsState(initial = ThemeMode.SYSTEM)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var navState by remember { mutableStateOf(NavigationHistoryState()) }
    val currentDest = navState.current

    fun visitDest(dest: AppDestination) {
        navState = navState.visit(dest)
    }

    fun popDest() {
        navState = navState.pop()
    }

    LaunchedEffect(session.isLoggedIn) {
        if (!session.isLoggedIn) {
            navState = navState.reset()
        }
    }

    LaunchedEffect(session.errorBanner, session.statusBanner) {
        val msg = session.errorBanner ?: session.statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            repository.clearBanners()
        }
    }

    CronicleDroidTheme(themeMode = themeMode) {
        if (!session.isInitialized) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@CronicleDroidTheme
        }

        if (!session.isLoggedIn) {
            LoginScreen(repository = repository, session = session)
            return@CronicleDroidTheme
        }

        BackHandler(enabled = navState.canGoBack) {
            popDest()
        }

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                CronicleHeaderBar(
                    session = session,
                    themeMode = themeMode,
                    onToggleScheduler = { enabled ->
                        scope.launch { repository.toggleScheduler(enabled) }
                    },
                    onCycleTheme = {
                        val next = when (themeMode) {
                            ThemeMode.SYSTEM -> ThemeMode.LIGHT
                            ThemeMode.LIGHT -> ThemeMode.DARK
                            ThemeMode.DARK -> ThemeMode.SYSTEM
                        }
                        scope.launch { repository.setThemeMode(next) }
                    },
                    onOpenAccount = { visitDest(AppDestination.MyAccount) },
                    onOpenAdmin = { visitDest(AppDestination.Admin()) },
                    onLogout = { scope.launch { repository.logout() } },
                    onSwitchServer = { scope.launch { repository.logout() } },
                    onActiveJobsClick = {
                        val firstActive = session.activeJobs.values.firstOrNull()
                        if (firstActive != null) {
                            visitDest(AppDestination.JobDetails(firstActive.id))
                        } else {
                            visitDest(AppDestination.Home)
                        }
                    }
                )
            },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentDest is AppDestination.Home,
                        onClick = { visitDest(AppDestination.Home) },
                        icon = { Icon(Icons.Outlined.Home, contentDescription = "Home") },
                        label = { Text("Home", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                    NavigationBarItem(
                        selected = currentDest is AppDestination.Schedule || currentDest is AppDestination.EventEditor,
                        onClick = { visitDest(AppDestination.Schedule) },
                        icon = { Icon(Icons.AutoMirrored.Outlined.EventNote, contentDescription = "Schedule") },
                        label = { Text("Schedule", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                    NavigationBarItem(
                        selected = currentDest is AppDestination.History || currentDest is AppDestination.JobDetails,
                        onClick = { visitDest(AppDestination.History()) },
                        icon = { Icon(Icons.Outlined.History, contentDescription = "Completed") },
                        label = { Text("Completed", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }
        ) { innerPadding ->
            Column(modifier = Modifier.fillMaxSize()) {
                when (val dest = currentDest) {
                    is AppDestination.Home -> HomeScreen(
                        repository = repository,
                        session = session,
                        contentPadding = innerPadding,
                        onOpenJobDetails = { visitDest(AppDestination.JobDetails(it)) },
                        onEditEvent = { visitDest(AppDestination.EventEditor(it)) },
                        onOpenErrorHistory = { maxFailed ->
                            visitDest(
                                AppDestination.History(
                                    subTab = HistorySubTab.QUERY_ERRORS,
                                    errorOnly = true,
                                    maxFailed = maxFailed
                                )
                            )
                        }
                    )
                    is AppDestination.Schedule -> ScheduleScreen(
                        repository = repository,
                        session = session,
                        contentPadding = innerPadding,
                        onCreateEvent = { visitDest(AppDestination.EventEditor(null)) },
                        onEditEvent = { visitDest(AppDestination.EventEditor(it)) },
                        onOpenEventHistory = { eventId ->
                            visitDest(AppDestination.History(HistorySubTab.EVENT_HISTORY, eventId = eventId))
                        },
                        onOpenJobDetails = { visitDest(AppDestination.JobDetails(it)) }
                    )
                    is AppDestination.EventEditor -> EventEditorScreen(
                        eventId = dest.eventId,
                        repository = repository,
                        session = session,
                        contentPadding = innerPadding,
                        onBack = { popDest() },
                        onSaved = { popDest() },
                        onOpenJobDetails = { visitDest(AppDestination.JobDetails(it)) },
                        onOpenEventHistory = { eventId ->
                            visitDest(AppDestination.History(HistorySubTab.EVENT_HISTORY, eventId = eventId))
                        }
                    )
                    is AppDestination.History -> HistoryScreen(
                        repository = repository,
                        session = session,
                        contentPadding = innerPadding,
                        initialSubTab = dest.subTab,
                        initialEventId = dest.eventId,
                        initialErrorOnly = dest.errorOnly,
                        initialMaxFailed = dest.maxFailed,
                        onSubTabChanged = { subTab, evId, errOnly ->
                            visitDest(
                                AppDestination.History(
                                    subTab = subTab,
                                    eventId = evId,
                                    errorOnly = errOnly,
                                    maxFailed = if (subTab == HistorySubTab.QUERY_ERRORS) dest.maxFailed else null
                                )
                            )
                        },
                        onOpenJobDetails = { visitDest(AppDestination.JobDetails(it)) }
                    )
                    is AppDestination.JobDetails -> JobDetailsScreen(
                        jobId = dest.jobId,
                        repository = repository,
                        session = session,
                        contentPadding = innerPadding,
                        onBack = { popDest() },
                        onOpenJobDetails = { visitDest(AppDestination.JobDetails(it)) },
                        onEditEvent = { visitDest(AppDestination.EventEditor(it)) },
                        onOpenEventHistory = { eventId ->
                            visitDest(AppDestination.History(HistorySubTab.EVENT_HISTORY, eventId = eventId))
                        }
                    )
                    is AppDestination.MyAccount -> MyAccountScreen(
                        repository = repository,
                        session = session,
                        contentPadding = innerPadding
                    )
                    is AppDestination.Admin -> {
                        AdminScreen(
                            repository = repository,
                            session = session,
                            contentPadding = innerPadding,
                            activeTab = dest.subTab,
                            targetId = dest.targetId,
                            onSelectTab = { tab -> visitDest(AppDestination.Admin(subTab = tab)) },
                            onNavigateAdmin = { subTab, targetId ->
                                visitDest(AppDestination.Admin(subTab = subTab, targetId = targetId))
                            },
                            onOpenJobDetails = { visitDest(AppDestination.JobDetails(it)) },
                            onEditEvent = { visitDest(AppDestination.EventEditor(it)) }
                        )
                    }
                }
            }
        }
    }
}
