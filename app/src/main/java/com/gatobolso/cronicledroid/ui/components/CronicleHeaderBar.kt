package com.gatobolso.cronicledroid.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.gatobolso.cronicledroid.data.AppSessionState
import com.gatobolso.cronicledroid.ui.theme.CronicleBlue
import com.gatobolso.cronicledroid.ui.theme.StatusSuccess
import com.gatobolso.cronicledroid.ui.theme.StatusWarning
import com.gatobolso.cronicledroid.ui.theme.ThemeMode
import com.gatobolso.cronicledroid.util.CronTimingUtils
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun CronicleAnalogClockLogo(
    epochSeconds: Double,
    tzId: String,
    modifier: Modifier = Modifier,
    accentColor: Color = CronicleBlue
) {
    val cal = remember(epochSeconds.toLong(), tzId) {
        Calendar.getInstance(TimeZone.getTimeZone(tzId.ifBlank { TimeZone.getDefault().id })).apply {
            timeInMillis = (epochSeconds * 1000.0).toLong()
        }
    }
    val hour = cal.get(Calendar.HOUR)
    val minute = cal.get(Calendar.MINUTE)
    val second = cal.get(Calendar.SECOND)

    Canvas(modifier = modifier.size(30.dp)) {
        val radius = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        val arcRadius = radius * 0.83f
        val arcStroke = (radius * 0.21f).coerceAtLeast(2.2f)

        drawArc(
            color = accentColor,
            startAngle = 50f,
            sweepAngle = 220f,
            useCenter = false,
            topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
            size = androidx.compose.ui.geometry.Size(arcRadius * 2f, arcRadius * 2f),
            style = Stroke(width = arcStroke, cap = StrokeCap.Round)
        )

        val tickInner = radius * 0.65f
        val tickOuter = radius * 0.90f
        val tickStroke = (radius * 0.095f).coerceAtLeast(1.3f)
        for (deg in listOf(-60.0, -30.0, 0.0, 30.0)) {
            val rad = Math.toRadians(deg)
            drawLine(
                color = accentColor,
                start = Offset(
                    center.x + (tickInner * cos(rad)).toFloat(),
                    center.y + (tickInner * sin(rad)).toFloat()
                ),
                end = Offset(
                    center.x + (tickOuter * cos(rad)).toFloat(),
                    center.y + (tickOuter * sin(rad)).toFloat()
                ),
                strokeWidth = tickStroke,
                cap = StrokeCap.Round
            )
        }

        val handPivot = Offset(center.x - radius * 0.03f, center.y)
        val handColor = Color(0xFF818181)
        val hourAngle = Math.toRadians(((hour + minute / 60.0) * 30.0) - 90.0)
        val minAngle = Math.toRadians(((minute + second / 60.0) * 6.0) - 90.0)
        val secAngle = Math.toRadians((second * 6.0) - 90.0)

        drawLine(
            color = handColor,
            start = handPivot,
            end = Offset(
                handPivot.x + (radius * 0.44f * cos(hourAngle)).toFloat(),
                handPivot.y + (radius * 0.44f * sin(hourAngle)).toFloat()
            ),
            strokeWidth = (radius * 0.14f).coerceAtLeast(2.0f),
            cap = StrokeCap.Round
        )
        drawLine(
            color = handColor,
            start = handPivot,
            end = Offset(
                handPivot.x + (radius * 0.62f * cos(minAngle)).toFloat(),
                handPivot.y + (radius * 0.62f * sin(minAngle)).toFloat()
            ),
            strokeWidth = (radius * 0.12f).coerceAtLeast(1.7f),
            cap = StrokeCap.Round
        )
        drawLine(
            color = handColor.copy(alpha = 0.85f),
            start = Offset(
                handPivot.x + (radius * 0.12f * cos(secAngle)).toFloat(),
                handPivot.y + (radius * 0.12f * sin(secAngle)).toFloat()
            ),
            end = Offset(
                handPivot.x + (radius * 0.66f * cos(secAngle)).toFloat(),
                handPivot.y + (radius * 0.66f * sin(secAngle)).toFloat()
            ),
            strokeWidth = (radius * 0.055f).coerceAtLeast(1.0f),
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun CronicleHeaderBar(
    session: AppSessionState,
    themeMode: ThemeMode,
    onToggleScheduler: (Boolean) -> Unit,
    onCycleTheme: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenAdmin: () -> Unit = {},
    onLogout: () -> Unit,
    onSwitchServer: () -> Unit,
    onActiveJobsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var userMenuExpanded by remember { mutableStateOf(false) }
    val appTitle = session.serverConfig?.config?.name?.takeIf { it.isNotBlank() }
        ?: session.activeProfile?.name
        ?: "Cronicle"
    val canUpdateState = session.user?.hasPrivilege("state_update") == true
    val avatarUrl = remember(session.user?.avatarUrl, session.user?.email) {
        session.user?.avatarUrl?.takeIf { it.isNotBlank() }
            ?: session.user?.email?.takeIf { it.isNotBlank() }?.let { CronTimingUtils.gravatarUrl(it, 96) }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CronicleAnalogClockLogo(
                    epochSeconds = session.epoch,
                    tzId = session.defaultTz,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = appTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val connColor = when {
                            session.socketConnected -> StatusSuccess
                            session.isApiKeyMode -> CronicleBlue
                            else -> StatusWarning
                        }
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(connColor)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = CronTimingUtils.formatTime(
                                session.epoch,
                                session.hh24,
                                session.defaultTz,
                                includeSeconds = true
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (session.activeJobs.isNotEmpty()) {
                            Surface(
                                modifier = Modifier.clickable(onClick = onActiveJobsClick),
                                shape = RoundedCornerShape(10.dp),
                                color = CronicleBlue.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "${session.activeJobs.size} active",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CronicleBlue,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }

                // Scheduler Enabled / Disabled toggle
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 4.dp)
                ) {
                    Text(
                        text = if (session.state.enabled) "ON" else "OFF",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (session.state.enabled) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Switch(
                        checked = session.state.enabled,
                        onCheckedChange = { if (canUpdateState) onToggleScheduler(it) },
                        enabled = canUpdateState,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = StatusSuccess
                        )
                    )
                }

                IconButton(onClick = onCycleTheme, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = when (themeMode) {
                            ThemeMode.LIGHT -> Icons.Outlined.LightMode
                            ThemeMode.DARK -> Icons.Outlined.DarkMode
                            ThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
                        },
                        contentDescription = "Theme",
                        modifier = Modifier.size(19.dp)
                    )
                }

                Box {
                    Surface(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            .clickable { userMenuExpanded = true },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        if (avatarUrl != null) {
                            AsyncImage(
                                model = avatarUrl,
                                contentDescription = session.user?.username ?: "User",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(32.dp)
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = (session.user?.username?.firstOrNull() ?: 'U').uppercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    DropdownMenu(
                        expanded = userMenuExpanded,
                        onDismissRequest = { userMenuExpanded = false }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Text(
                                text = session.user?.fullName?.ifBlank { session.user.username } ?: "User",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "@${session.user?.username ?: ""} • ${if (session.socketConnected) "Socket.IO" else if (session.isApiKeyMode) "API Key" else "Polling"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            session.serverConfig?.version?.let { ver ->
                                Text(
                                    text = "Cronicle v$ver",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("My Account") },
                            leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                            onClick = {
                                userMenuExpanded = false
                                onOpenAccount()
                            }
                        )
                        if (session.user?.isAdmin == true || session.isApiKeyMode) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (session.user?.isAdmin == true) "Admin" else "Admin (Requires Admin Login)"
                                    )
                                },
                                leadingIcon = { Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null) },
                                onClick = {
                                    userMenuExpanded = false
                                    onOpenAdmin()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Switch Server / Disconnect") },
                            leadingIcon = { Icon(Icons.Outlined.Storage, contentDescription = null) },
                            onClick = {
                                userMenuExpanded = false
                                onSwitchServer()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Log Out") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null) },
                            onClick = {
                                userMenuExpanded = false
                                onLogout()
                            }
                        )
                    }
                }
            }
        }
    }
}
