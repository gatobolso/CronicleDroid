package com.gatobolso.cronicledroid.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gatobolso.cronicledroid.model.CronicleEvent

@Composable
fun RunEventDialog(
    event: CronicleEvent,
    isAdmin: Boolean,
    onDismiss: () -> Unit,
    onConfirmRun: (arg: String, omitChain: Boolean, omitNotify: Boolean, tty: Boolean, sudo: Boolean) -> Unit
) {
    var arg by remember { mutableStateOf("") }
    var omitChain by remember { mutableStateOf(false) }
    var omitNotify by remember { mutableStateOf(false) }
    var tty by remember { mutableStateOf(false) }
    var sudo by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Run \"${event.title}\"",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = arg,
                    onValueChange = { arg = it },
                    label = { Text("Argument (optional)") },
                    placeholder = { Text("Passed as JOB_ARG / chain arg") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Manual Run Options",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp)
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = omitChain, onCheckedChange = { omitChain = it })
                    Text("Omit Chain (skip chained events)", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = omitNotify, onCheckedChange = { omitNotify = it })
                    Text("Omit Notify (skip email & webhooks)", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = tty, onCheckedChange = { tty = it })
                    Text("Allocate TTY (pseudo-terminal)", style = MaterialTheme.typography.bodySmall)
                }
                if (isAdmin) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = sudo, onCheckedChange = { sudo = it })
                        Text("Run as root (Sudo)", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirmRun(arg, omitChain, omitNotify, tty, sudo) }) {
                Text("Run Now", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
