package com.gatobolso.cronicledroid.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gatobolso.cronicledroid.data.AppSessionState
import com.gatobolso.cronicledroid.data.CronicleRepository

enum class AdminSubTab(val label: String) {
    ACTIVITY("Activity Log"),
    CONFIGS("Configs"),
    SECRETS("Secrets"),
    API_KEYS("API Keys"),
    CATEGORIES("Categories"),
    PLUGINS("Plugins"),
    SERVERS("Servers"),
    USERS("Users")
}

@Composable
fun AdminScreen(
    repository: CronicleRepository,
    session: AppSessionState,
    contentPadding: PaddingValues,
    activeTab: AdminSubTab = AdminSubTab.ACTIVITY,
    targetId: String? = null,
    onSelectTab: (AdminSubTab) -> Unit = {},
    onNavigateAdmin: (AdminSubTab, String?) -> Unit = { tab, _ -> onSelectTab(tab) },
    onOpenJobDetails: (String) -> Unit,
    onEditEvent: (String) -> Unit
) {
    val isAdmin = session.user?.isAdmin == true
    if (!isAdmin) {
        if (session.isApiKeyMode) {
            ApiKeyAccountView(
                repository = repository,
                session = session,
                contentPadding = contentPadding,
                headerMessage = "Administrator privileges are required to view the Admin panel. The current API Key does not have administrator privileges on the server. Sign in with an administrator Cronicle user account below (or connect using an Admin API key)."
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("Administrator privileges required.", style = MaterialTheme.typography.bodyMedium)
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = contentPadding.calculateTopPadding())
    ) {
        PrimaryScrollableTabRow(
            selectedTabIndex = activeTab.ordinal,
            edgePadding = 8.dp
        ) {
            AdminSubTab.entries.forEach { tab ->
                Tab(
                    selected = activeTab == tab,
                    onClick = { onSelectTab(tab) },
                    text = { Text(tab.label) }
                )
            }
        }

        val innerBottom = contentPadding.calculateBottomPadding()
        when (activeTab) {
            AdminSubTab.ACTIVITY -> AdminActivityTab(
                repository = repository,
                session = session,
                bottomPadding = innerBottom,
                onOpenJobDetails = onOpenJobDetails,
                onEditEvent = onEditEvent,
                onOpenApiKey = { keyId -> onNavigateAdmin(AdminSubTab.API_KEYS, keyId) },
                onOpenConfKey = { confId -> onNavigateAdmin(AdminSubTab.CONFIGS, confId) },
                onOpenUser = { username -> onNavigateAdmin(AdminSubTab.USERS, username) }
            )
            AdminSubTab.CONFIGS -> AdminConfigsTab(
                repository = repository,
                bottomPadding = innerBottom,
                initialEditId = targetId
            )
            AdminSubTab.SECRETS -> AdminSecretsTab(
                repository = repository,
                session = session,
                bottomPadding = innerBottom,
                initialScopeId = targetId
            )
            AdminSubTab.API_KEYS -> AdminApiKeysTab(
                repository = repository,
                session = session,
                bottomPadding = innerBottom,
                initialEditId = targetId
            )
            AdminSubTab.CATEGORIES -> AdminCategoriesTab(
                repository = repository,
                session = session,
                bottomPadding = innerBottom,
                onOpenSecrets = { catId -> onNavigateAdmin(AdminSubTab.SECRETS, catId) }
            )
            AdminSubTab.PLUGINS -> AdminPluginsTab(
                repository = repository,
                session = session,
                bottomPadding = innerBottom,
                onOpenSecrets = { pluginId -> onNavigateAdmin(AdminSubTab.SECRETS, pluginId) }
            )
            AdminSubTab.SERVERS -> AdminServersTab(
                repository = repository,
                session = session,
                bottomPadding = innerBottom
            )
            AdminSubTab.USERS -> AdminUsersTab(
                repository = repository,
                session = session,
                bottomPadding = innerBottom,
                initialUsername = targetId
            )
        }
    }
}
