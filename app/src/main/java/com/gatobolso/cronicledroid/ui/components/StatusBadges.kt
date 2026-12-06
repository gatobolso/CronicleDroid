package com.gatobolso.cronicledroid.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gatobolso.cronicledroid.model.Category
import com.gatobolso.cronicledroid.model.Plugin
import com.gatobolso.cronicledroid.model.ServerGroup
import com.gatobolso.cronicledroid.ui.theme.StatusError
import com.gatobolso.cronicledroid.ui.theme.StatusInfo
import com.gatobolso.cronicledroid.ui.theme.StatusSuccess
import com.gatobolso.cronicledroid.ui.theme.StatusWarning
import com.gatobolso.cronicledroid.ui.theme.categoryAccentColor

@Composable
fun JobStatusPill(
    code: Int,
    abortReason: String = "",
    isRunning: Boolean = false,
    modifier: Modifier = Modifier
) {
    val (label, color, icon) = when {
        isRunning -> Triple("Running", StatusInfo, Icons.Outlined.PlayArrow)
        abortReason.isNotBlank() || code == 255 -> Triple("Warning", StatusWarning, Icons.Outlined.WarningAmber)
        code == 0 -> Triple("Success", StatusSuccess, Icons.Outlined.CheckCircle)
        else -> Triple("Error ($code)", StatusError, Icons.Outlined.ErrorOutline)
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = color,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = color,
                maxLines = 1
            )
        }
    }
}

@Composable
fun CategoryBadge(
    category: Category?,
    fallbackTitle: String = "",
    modifier: Modifier = Modifier
) {
    val title = category?.title?.takeIf { it.isNotBlank() } ?: fallbackTitle.ifBlank { "(None)" }
    val accent = categoryAccentColor(category?.color) ?: MaterialTheme.colorScheme.primary
    val disabledSuffix = if (category != null && !category.enabled) " (Off)" else ""

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Icon(
                imageVector = Icons.Outlined.FolderOpen,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = title + disabledSuffix,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

fun pluginIconFor(pluginId: String?, pluginTitle: String?): ImageVector {
    val key = "${pluginId.orEmpty()} ${pluginTitle.orEmpty()}".uppercase()
    return when {
        key.contains("DOCKER") -> Icons.Outlined.Cloud
        key.contains("KUBE") -> Icons.Outlined.Hub
        key.contains("SSH") -> Icons.Outlined.Terminal
        key.contains("HTTP") -> Icons.Outlined.Public
        key.contains("WORKFLOW") -> Icons.Outlined.AccountTree
        key.contains("SHELL") -> Icons.Outlined.Terminal
        else -> Icons.Outlined.Extension
    }
}

@Composable
fun PluginBadge(
    plugin: Plugin?,
    fallbackTitle: String = "",
    modifier: Modifier = Modifier
) {
    val title = plugin?.title?.takeIf { it.isNotBlank() } ?: fallbackTitle.ifBlank { "(None)" }
    val icon = pluginIconFor(plugin?.id, title)
    val disabled = plugin != null && !plugin.enabled

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (disabled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = if (disabled) "$title (Off)" else title,
            style = MaterialTheme.typography.labelSmall,
            color = if (disabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun TargetBadge(
    group: ServerGroup?,
    target: String,
    multiplex: Boolean = false,
    modifier: Modifier = Modifier
) {
    val label = group?.title?.takeIf { it.isNotBlank() } ?: target.ifBlank { "(Any)" }
    val icon = if (group != null) Icons.Outlined.Dns else Icons.Outlined.Computer

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (multiplex) {
            Icon(
                imageVector = Icons.Outlined.Bolt,
                contentDescription = "Multiplexed",
                tint = StatusWarning,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}
