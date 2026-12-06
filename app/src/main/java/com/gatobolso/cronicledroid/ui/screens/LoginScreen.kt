package com.gatobolso.cronicledroid.ui.screens

import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.gatobolso.cronicledroid.data.AppSessionState
import com.gatobolso.cronicledroid.data.CronicleRepository
import com.gatobolso.cronicledroid.model.ServerProfile
import com.gatobolso.cronicledroid.ui.components.CronicleAnalogClockLogo
import com.gatobolso.cronicledroid.ui.theme.CronicleBlue
import com.gatobolso.cronicledroid.ui.theme.StatusError
import com.gatobolso.cronicledroid.ui.theme.StatusSuccess
import kotlinx.coroutines.launch

private enum class LoginAuthMode {
    CREDENTIALS,
    API_KEY
}

@Composable
fun LoginScreen(
    repository: CronicleRepository,
    session: AppSessionState
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val activeProfile = session.activeProfile
    var selectedProfileId by remember(activeProfile?.id) { mutableStateOf(activeProfile?.id) }
    var serverName by remember(activeProfile?.id) { mutableStateOf(activeProfile?.name.orEmpty()) }
    var serverUrl by remember(activeProfile?.id) { mutableStateOf(activeProfile?.baseUrl.orEmpty()) }
    var basePath by remember(activeProfile?.id) { mutableStateOf(activeProfile?.basePath ?: "/") }

    var authMode by remember(activeProfile?.id) {
        mutableStateOf(
            if (activeProfile?.apiKey?.isNotBlank() == true) LoginAuthMode.API_KEY
            else LoginAuthMode.CREDENTIALS
        )
    }

    var username by remember(activeProfile?.id) { mutableStateOf(activeProfile?.savedUsername.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    var apiKey by remember(activeProfile?.id) { mutableStateOf(activeProfile?.apiKey.orEmpty()) }
    var showApiKey by remember { mutableStateOf(false) }

    var showAdvanced by remember(activeProfile?.id) {
        mutableStateOf((activeProfile?.basePath ?: "/") != "/")
    }
    var profileMenuExpanded by remember { mutableStateOf(false) }
    var showCreateAccountDialog by remember { mutableStateOf(false) }
    var showForgotPasswordDialog by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    val cfg = session.serverConfig?.config
    val hideLocalLogin = cfg?.oauth == true && cfg.oauthOnly

    fun applyProfileToForm(profile: ServerProfile?) {
        selectedProfileId = profile?.id
        serverName = profile?.name.orEmpty()
        serverUrl = profile?.baseUrl.orEmpty()
        basePath = profile?.basePath ?: "/"
        username = profile?.savedUsername.orEmpty()
        password = ""
        apiKey = profile?.apiKey.orEmpty()
        authMode = if (profile?.apiKey?.isNotBlank() == true) LoginAuthMode.API_KEY else LoginAuthMode.CREDENTIALS
        showAdvanced = (profile?.basePath ?: "/") != "/"
        localError = null
    }

    fun submitCredentials() {
        if (serverUrl.isBlank()) {
            localError = "Enter the Cronicle server URL (e.g. http://192.168.1.10:3012)."
            return
        }
        if (username.isBlank() || password.isBlank()) {
            localError = "Enter username and password."
            return
        }
        localError = null
        scope.launch {
            repository.loginWithServer(
                name = serverName,
                baseUrl = serverUrl,
                basePath = basePath,
                username = username,
                password = password,
                existingId = selectedProfileId
            )
        }
    }

    fun submitApiKey() {
        if (serverUrl.isBlank()) {
            localError = "Enter the Cronicle server URL (e.g. http://192.168.1.10:3012)."
            return
        }
        if (apiKey.isBlank()) {
            localError = "Enter your Cronicle API Key."
            return
        }
        localError = null
        scope.launch {
            repository.connectWithServerApiKey(
                name = serverName,
                baseUrl = serverUrl,
                basePath = basePath,
                apiKey = apiKey,
                existingId = selectedProfileId
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CronicleAnalogClockLogo(
                    epochSeconds = session.epoch,
                    tzId = session.defaultTz,
                    modifier = Modifier.size(40.dp)
                )
                Column {
                    Text(
                        text = cfg?.name?.takeIf { it.isNotBlank() } ?: "Cronicle-Edge",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = session.serverConfig?.version?.let { "Server v$it" } ?: "Android Client",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Connect & Log In",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    if (session.profiles.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                val currentSaved = session.profiles.firstOrNull { it.id == selectedProfileId }
                                OutlinedButton(
                                    onClick = { profileMenuExpanded = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        Icons.Outlined.Storage,
                                        contentDescription = null,
                                        tint = CronicleBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = currentSaved?.name ?: "New Server...",
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                DropdownMenu(
                                    expanded = profileMenuExpanded,
                                    onDismissRequest = { profileMenuExpanded = false }
                                ) {
                                    session.profiles.forEach { profile ->
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(profile.name, fontWeight = FontWeight.SemiBold)
                                                    Text(
                                                        text = profile.baseUrl +
                                                            (if (profile.apiKey.isNotBlank()) " • API Key" else if (profile.savedUsername.isNotBlank()) " • ${profile.savedUsername}" else ""),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            },
                                            onClick = {
                                                profileMenuExpanded = false
                                                applyProfileToForm(profile)
                                                scope.launch { repository.selectSavedProfile(profile) }
                                            }
                                        )
                                    }
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text("+ New Server") },
                                        onClick = {
                                            profileMenuExpanded = false
                                            applyProfileToForm(null)
                                        }
                                    )
                                }
                            }

                            IconButton(
                                onClick = { applyProfileToForm(null) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = "New Server")
                            }

                            val toDelete = selectedProfileId
                            if (toDelete != null) {
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            repository.deleteProfile(toDelete)
                                            applyProfileToForm(null)
                                        }
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Delete Saved Server")
                                }
                            }
                        }
                    }

                    val bannerErr = localError ?: session.errorBanner
                    if (!bannerErr.isNullOrBlank()) {
                        Surface(
                            color = StatusError.copy(alpha = 0.12f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = bannerErr,
                                color = StatusError,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    if (session.serverConfig != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = StatusSuccess,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Reachable (${session.serverConfig.managerHostname ?: "ready"})",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusSuccess
                            )
                        }
                    }

                    OutlinedTextField(
                        value = serverName,
                        onValueChange = { serverName = it },
                        label = { Text("Server Name (optional)") },
                        placeholder = { Text("Production Cronicle") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it; localError = null },
                        label = { Text("Server URL *") },
                        placeholder = { Text("https://cronicle.example.com or http://192.168.1.50:3012") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (!hideLocalLogin) {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = authMode == LoginAuthMode.CREDENTIALS,
                                onClick = { authMode = LoginAuthMode.CREDENTIALS; localError = null },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                icon = {
                                    SegmentedButtonDefaults.Icon(active = authMode == LoginAuthMode.CREDENTIALS) {
                                        Icon(Icons.Outlined.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                }
                            ) {
                                Text("User & Password", maxLines = 1)
                            }
                            SegmentedButton(
                                selected = authMode == LoginAuthMode.API_KEY,
                                onClick = { authMode = LoginAuthMode.API_KEY; localError = null },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                icon = {
                                    SegmentedButtonDefaults.Icon(active = authMode == LoginAuthMode.API_KEY) {
                                        Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                }
                            ) {
                                Text("API Key", maxLines = 1)
                            }
                        }

                        if (authMode == LoginAuthMode.CREDENTIALS) {
                            OutlinedTextField(
                                value = username,
                                onValueChange = { username = it; localError = null },
                                label = { Text("Username") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it; localError = null },
                                label = { Text("Password") },
                                singleLine = true,
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showPassword = !showPassword }) {
                                        Icon(
                                            imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                            contentDescription = "Toggle password"
                                        )
                                    }
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { if (!session.isConnecting) submitCredentials() }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Button(
                                onClick = { submitCredentials() },
                                enabled = !session.isConnecting,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (session.isConnecting) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text("Log In")
                            }
                        } else {
                            OutlinedTextField(
                                value = apiKey,
                                onValueChange = { apiKey = it; localError = null },
                                label = { Text("API Key") },
                                placeholder = { Text("Enter Cronicle API Key") },
                                singleLine = true,
                                visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showApiKey = !showApiKey }) {
                                        Icon(
                                            imageVector = if (showApiKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                            contentDescription = "Toggle API key"
                                        )
                                    }
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { if (!session.isConnecting) submitApiKey() }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Button(
                                onClick = { submitApiKey() },
                                enabled = !session.isConnecting,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (session.isConnecting) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                } else {
                                    Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text("Connect with API Key")
                            }
                        }
                    }

                    // Expandable Advanced Options (Base Path + Test Connection)
                    TextButton(
                        onClick = { showAdvanced = !showAdvanced },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Advanced (Base Path & Test)",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (showAdvanced) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    AnimatedVisibility(visible = showAdvanced) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = basePath,
                                onValueChange = { basePath = it },
                                label = { Text("Base Path (optional)") },
                                placeholder = { Text("/") },
                                supportingText = {
                                    Text("Only if Cronicle runs under a subpath behind a reverse proxy (e.g. /cronicle). Leave / for normal setups.")
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedButton(
                                onClick = {
                                    if (serverUrl.isBlank()) {
                                        localError = "Enter the server URL first."
                                    } else {
                                        localError = null
                                        scope.launch {
                                            repository.saveAndSelectProfile(
                                                name = serverName,
                                                baseUrl = serverUrl,
                                                basePath = basePath,
                                                apiKey = if (authMode == LoginAuthMode.API_KEY) apiKey else "",
                                                existingId = selectedProfileId
                                            )
                                        }
                                    }
                                },
                                enabled = !session.isConnecting,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Test Connection")
                            }
                        }
                    }

                    if (!hideLocalLogin && authMode == LoginAuthMode.CREDENTIALS) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            if (cfg?.freeAccounts == true) {
                                TextButton(onClick = {
                                    if (serverUrl.isNotBlank()) {
                                        repository.api.configureEndpoint(serverUrl, basePath)
                                    }
                                    showCreateAccountDialog = true
                                }) {
                                    Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Create Account")
                                }
                            } else {
                                Spacer(modifier = Modifier.width(1.dp))
                            }
                            TextButton(onClick = {
                                if (serverUrl.isBlank()) {
                                    localError = "Enter the server URL first."
                                } else {
                                    repository.api.configureEndpoint(serverUrl, basePath)
                                    showForgotPasswordDialog = true
                                }
                            }) {
                                Icon(Icons.Outlined.LockReset, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Forgot Password")
                            }
                        }
                    }

                    if (cfg?.oauth == true && serverUrl.isNotBlank()) {
                        if (!hideLocalLogin) HorizontalDivider()
                        OutlinedButton(
                            onClick = {
                                repository.api.configureEndpoint(serverUrl, basePath)
                                val apiBase = cfg.baseApiUri.trimEnd('/')
                                val oauthUrl = "${repository.api.baseUrl}$apiBase/user/oauth?orig_location=Home"
                                CustomTabsIntent.Builder().build().launchUrl(context, Uri.parse(oauthUrl))
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(cfg.oauthButtonLabel.ifBlank { "SSO Login" })
                        }
                    }
                }
            }
        }
    }

    if (showCreateAccountDialog) {
        CreateAccountDialog(
            repository = repository,
            onDismiss = { showCreateAccountDialog = false },
            onSuccess = { createdUser ->
                username = createdUser
                showCreateAccountDialog = false
                repository.showMessage("Account created. You can log in now.")
            }
        )
    }

    if (showForgotPasswordDialog) {
        ForgotPasswordDialog(
            repository = repository,
            onDismiss = { showForgotPasswordDialog = false }
        )
    }
}

@Composable
private fun CreateAccountDialog(
    repository: CronicleRepository,
    onDismiss: () -> Unit,
    onSuccess: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var username by remember { mutableStateOf("") }
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var availabilityMsg by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val strength = remember(password) { estimatePasswordStrength(password) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Account") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (errorMsg != null) {
                    Text(errorMsg!!, color = StatusError, style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it; availabilityMsg = null },
                    label = { Text("Username") },
                    singleLine = true,
                    trailingIcon = {
                        TextButton(onClick = {
                            if (username.isNotBlank()) {
                                scope.launch {
                                    runCatching { repository.api.checkUserExists(username) }
                                        .onSuccess { resp ->
                                            availabilityMsg = if (resp.userExists == true) "Username taken" else "Available"
                                        }
                                }
                            }
                        }) {
                            Text("Check", style = MaterialTheme.typography.labelSmall)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                if (availabilityMsg != null) {
                    Text(
                        text = availabilityMsg!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (availabilityMsg == "Available") StatusSuccess else StatusError
                    )
                }
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Full Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email Address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (password.isNotEmpty()) {
                    LinearProgressIndicator(
                        progress = { strength / 4f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = when (strength) {
                            0, 1 -> "Weak password"
                            2 -> "Fair password"
                            3 -> "Good password"
                            else -> "Strong password"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    if (username.isBlank() || fullName.isBlank() || !email.contains("@") || password.isBlank()) {
                        errorMsg = "Please complete all fields with a valid email."
                        return@TextButton
                    }
                    busy = true
                    errorMsg = null
                    scope.launch {
                        runCatching { repository.api.createAccount(username, email, fullName, password) }
                            .onSuccess { onSuccess(username.trim().lowercase()) }
                            .onFailure { errorMsg = it.message ?: "Failed to create account"; busy = false }
                    }
                }
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ForgotPasswordDialog(
    repository: CronicleRepository,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Password Recovery") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Enter your account email to receive password recovery instructions.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email Address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                message?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isError) StatusError else StatusSuccess
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    scope.launch {
                        runCatching { repository.api.forgotPassword(email) }
                            .onSuccess {
                                isError = false
                                message = "Recovery email sent if the address exists."
                            }
                            .onFailure {
                                isError = true
                                message = it.message ?: "Request failed"
                            }
                    }
                },
                enabled = email.contains("@")
            ) {
                Text("Send")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

fun estimatePasswordStrength(password: String): Int {
    if (password.isEmpty()) return 0
    var score = 0
    if (password.length >= 8) score++
    if (password.any { it.isUpperCase() } && password.any { it.isLowerCase() }) score++
    if (password.any { it.isDigit() }) score++
    if (password.any { !it.isLetterOrDigit() }) score++
    return score.coerceIn(1, 4)
}
