package com.gatobolso.cronicledroid.ui.screens

import androidx.core.net.toUri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.gatobolso.cronicledroid.data.AppSessionState
import com.gatobolso.cronicledroid.data.CronicleRepository
import com.gatobolso.cronicledroid.model.boolOrInt
import com.gatobolso.cronicledroid.ui.components.CroniclePullToRefreshBox
import com.gatobolso.cronicledroid.ui.theme.CronicleBlue
import com.gatobolso.cronicledroid.ui.theme.StatusError
import com.gatobolso.cronicledroid.ui.theme.StatusSuccess
import com.gatobolso.cronicledroid.ui.theme.StatusWarning
import com.gatobolso.cronicledroid.util.CronTimingUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MyAccountScreen(
    repository: CronicleRepository,
    session: AppSessionState,
    contentPadding: PaddingValues
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val user = session.user

    if (session.isApiKeyMode) {
        ApiKeyAccountView(
            repository = repository,
            session = session,
            contentPadding = contentPadding
        )
        return
    }

    val externalUsers = session.serverConfig?.config?.externalUsers == true
    val extAuth = user?.extAuth == true
    val formReadOnly = externalUsers

    var fullName by remember(user?.username) { mutableStateOf(user?.fullName.orEmpty()) }
    var email by remember(user?.username) { mutableStateOf(user?.email.orEmpty()) }
    var oldPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var showOldPassword by remember { mutableStateOf(false) }
    var showNewPassword by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmWeakPassword by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    val avatarUrl = remember(user?.avatarUrl, email) {
        user?.avatarUrl?.takeIf { it.isNotBlank() } ?: CronTimingUtils.gravatarUrl(email, 128)
    }
    val strength = remember(newPassword) { estimatePasswordStrength(newPassword) }

    fun submitSave(forceWeak: Boolean = false) {
        if (user == null) return
        if (externalUsers || extAuth) {
            repository.showError("Users are managed by an external system, so you cannot make changes here.")
            return
        }
        if (oldPassword.isBlank()) {
            repository.showError("Please enter your current account password to make changes.")
            return
        }
        if (newPassword.isNotBlank() && !forceWeak && strength < 3) {
            confirmWeakPassword = true
            return
        }
        busy = true
        scope.launch {
            runCatching {
                repository.api.updateMyAccount(
                    username = user.username,
                    fullName = fullName.trim(),
                    email = email.trim(),
                    oldPassword = oldPassword,
                    newPassword = newPassword
                )
            }.onSuccess { resp ->
                resp.user?.let { repository.updateCurrentUser(it) }
                oldPassword = ""
                newPassword = ""
                repository.showMessage("Your account settings were updated successfully.")
            }.onFailure {
                repository.showError(it.message ?: "Update failed")
            }
            busy = false
        }
    }

    fun openGravatar() {
        runCatching {
            CustomTabsIntent.Builder().build()
                .launchUrl(context, "https://en.gravatar.com/connect/".toUri())
        }
    }

    CroniclePullToRefreshBox(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = contentPadding.calculateTopPadding()),
        onRefresh = { repository.refreshAll() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = contentPadding.calculateBottomPadding())
                .consumeWindowInsets(contentPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        if (externalUsers || extAuth) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = StatusWarning.copy(alpha = 0.14f))
            ) {
                Text(
                    text = if (externalUsers) {
                        "Users are managed by an external system, so you cannot make changes here."
                    } else {
                        "This account uses external authentication. Passwords are managed externally."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        // Profile Picture Card (1:1 with web right-side Profile Picture box)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                AsyncImage(
                    model = avatarUrl,
                    contentDescription = user?.username ?: "Profile Picture",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .clickable(enabled = !externalUsers) { openGravatar() }
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Profile Picture",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (!externalUsers) {
                        OutlinedButton(onClick = { openGravatar() }) {
                            Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Edit Image...")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Image services provided by",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Gravatar.com.",
                                style = MaterialTheme.typography.labelSmall.copy(textDecoration = TextDecoration.Underline),
                                color = CronicleBlue,
                                modifier = Modifier.clickable { openGravatar() }
                            )
                        }
                    } else {
                        Text(
                            text = "@${user?.username.orEmpty()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Main Form Card (1:1 with MyAccount.class.js)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Username (read-only)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Username:",
                            style = MaterialTheme.typography.labelLarge,
                            color = CronicleBlue,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = (user?.username.orEmpty()) + if (extAuth) " [External]" else "",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (user?.isAdmin == true) {
                            Surface(
                                color = CronicleBlue.copy(alpha = 0.14f),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = "Admin",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CronicleBlue,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "Your username cannot be changed.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider()

                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Full Name") },
                    supportingText = { Text("Your first and last names, used for display purposes only.") },
                    enabled = !formReadOnly,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email Address") },
                    supportingText = {
                        Text("This is used to generate your profile pic, and to recover your password if you forget it.")
                    },
                    enabled = !formReadOnly,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (!extAuth) {
                    OutlinedTextField(
                        value = oldPassword,
                        onValueChange = { oldPassword = it },
                        label = { Text("Current Password") },
                        supportingText = { Text("Enter your current account password to make changes.") },
                        enabled = !formReadOnly,
                        singleLine = true,
                        visualTransformation = if (showOldPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            TextButton(onClick = { showOldPassword = !showOldPassword }) {
                                Text(if (showOldPassword) "Hide" else "Show", style = MaterialTheme.typography.labelSmall)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = { newPassword = it },
                        label = { Text("New Password") },
                        supportingText = { Text("If you need to change your password, enter the new one here.") },
                        enabled = !formReadOnly,
                        singleLine = true,
                        visualTransformation = if (showNewPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            TextButton(onClick = { showNewPassword = !showNewPassword }) {
                                Text(if (showNewPassword) "Hide" else "Show", style = MaterialTheme.typography.labelSmall)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (newPassword.isNotEmpty()) {
                        LinearProgressIndicator(
                            progress = { strength / 4f },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = when (strength) {
                                0, 1 -> "Weak password ($strength/4)"
                                2 -> "Fair password ($strength/4)"
                                3 -> "Good password ($strength/4)"
                                else -> "Strong password ($strength/4)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (!externalUsers) {
                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (!extAuth && oldPassword.isBlank()) {
                                    repository.showError("Please enter your current account password.")
                                } else {
                                    confirmDelete = true
                                }
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Delete Account...")
                        }

                        Button(
                            enabled = !busy && user != null && !extAuth,
                            onClick = { submitSave(forceWeak = false) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Changes")
                        }
                    }
                }
            }
        }
        }
    }

    if (confirmWeakPassword) {
        AlertDialog(
            onDismissRequest = { confirmWeakPassword = false },
            title = { Text("Insecure Password Warning", color = StatusError) },
            text = {
                Text("The new password you entered is relatively weak. Are you sure you want to proceed with this password?")
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmWeakPassword = false
                    submitSave(forceWeak = true)
                }) {
                    Text("Proceed", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmWeakPassword = false }) { Text("Cancel") }
            }
        )
    }

    if (confirmDelete && user != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete My Account") },
            text = {
                Text("Are you sure you want to permanently delete your user account '@${user.username}'? There is no way to undo this action, and no way to recover the data.")
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        runCatching { repository.api.deleteMyAccount(user.username, oldPassword) }
                            .onSuccess { repository.logout() }
                            .onFailure { repository.showError(it.message ?: "Delete failed") }
                    }
                }) {
                    Text("Delete", color = StatusError, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ApiKeyAccountView(
    repository: CronicleRepository,
    session: AppSessionState,
    contentPadding: PaddingValues,
    headerMessage: String? = null
) {
    val scope = rememberCoroutineScope()
    val user = session.user
    val profile = session.activeProfile
    var username by remember(profile?.id) { mutableStateOf(profile?.savedUsername.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    val grantedPrivs = remember(user?.privileges) {
        val obj = user?.privileges
        if (obj == null) emptyList()
        else obj.keys.filter { obj.boolOrInt(it) }.sorted()
    }

    CroniclePullToRefreshBox(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = contentPadding.calculateTopPadding()),
        onRefresh = { repository.refreshAll() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = contentPadding.calculateBottomPadding())
                .consumeWindowInsets(contentPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.Key, contentDescription = null, tint = CronicleBlue, modifier = Modifier.size(28.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = user?.fullName?.ifBlank { "API Key Session" } ?: "API Key Session",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (user?.isAdmin == true) "Admin API Key" else "Non-Admin API Key",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (user?.isAdmin == true) StatusSuccess else StatusWarning,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Text(
                    text = headerMessage ?: "You are connected using an API Key. User profile settings (Full Name, Email, Password, Gravatar) are only available when signed in with a Cronicle user account.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (grantedPrivs.isNotEmpty()) {
                    Text("Active Key Privileges:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        grantedPrivs.forEach { priv ->
                            AssistChip(onClick = {}, label = { Text(priv, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Sign In with User Account",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Switch this connection (${profile?.baseUrl.orEmpty()}) to username & password to access My Account and Administrator tools.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { showPassword = !showPassword }) {
                            Text(if (showPassword) "Hide" else "Show", style = MaterialTheme.typography.labelSmall)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    enabled = !session.isConnecting && username.isNotBlank() && password.isNotBlank(),
                    onClick = {
                        scope.launch { repository.login(username, password) }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (session.isConnecting) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        Icon(Icons.AutoMirrored.Outlined.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text("Sign In as User")
                }
            }
        }
        }
    }
}
