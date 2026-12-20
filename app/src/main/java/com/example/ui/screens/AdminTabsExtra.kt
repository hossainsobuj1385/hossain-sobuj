package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.AppConfig
import com.example.ui.MainUiState
import com.example.ui.MainViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber

@Composable
internal fun AdminModerationTab(state: MainUiState, viewModel: MainViewModel) {
    var pendingOnly by remember { mutableStateOf(false) }
    val replyDrafts = remember { mutableStateMapOf<String, String>() }
    val visibleComments = remember(state.adminComments, pendingOnly) {
        if (pendingOnly) state.adminComments.filter { it.status == "pending" } else state.adminComments
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("মন্তব্য কিউ (${visibleComments.size})", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = pendingOnly,
                        onClick = { pendingOnly = true; viewModel.touchAdminActivity() },
                        label = { Text("পেন্ডিং") }
                    )
                    FilterChip(
                        selected = !pendingOnly,
                        onClick = { pendingOnly = false; viewModel.touchAdminActivity() },
                        label = { Text("সব") }
                    )
                }
            }
        }
        if (visibleComments.isEmpty()) {
            item { Text("কোনো মন্তব্য নেই।", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(visibleComments, key = { it.id }) { c ->
                val replyText = replyDrafts[c.id] ?: c.replyBody
                Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(c.authorName, style = MaterialTheme.typography.labelLarge)
                                Text("${c.itemType} • ${c.itemId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusBadge(
                                text = c.status,
                                containerColor = when (c.status) {
                                    "approved" -> SuccessGreen.copy(alpha = 0.16f)
                                    "rejected" -> DangerRed.copy(alpha = 0.14f)
                                    else -> WarningAmber.copy(alpha = 0.18f)
                                },
                                contentColor = when (c.status) {
                                    "approved" -> SuccessGreen
                                    "rejected" -> DangerRed
                                    else -> WarningAmber
                                }
                            )
                        }
                        Text(c.body, style = MaterialTheme.typography.bodyMedium)
                        OutlinedTextField(
                            value = replyText,
                            onValueChange = {
                                replyDrafts[c.id] = it
                                viewModel.touchAdminActivity()
                            },
                            label = { Text("অফিশিয়াল উত্তর (ঐচ্ছিক)") },
                            placeholder = { Text("যেমন: ধন্যবাদ, আপডেট করে দেওয়া হয়েছে।") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 2
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Button(onClick = {
                                viewModel.touchAdminActivity()
                                viewModel.moderateComment(c.id, "approved", replyText)
                            }) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Approve")
                            }
                            OutlinedButton(onClick = {
                                viewModel.touchAdminActivity()
                                viewModel.moderateComment(c.id, "rejected", replyText)
                            }) {
                                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Reject")
                            }
                            if (state.staffContext.canManageUsers) {
                                IconButton(onClick = {
                                    viewModel.touchAdminActivity()
                                    viewModel.setUserBlocked(c.userId, true)
                                }) {
                                    Icon(Icons.Default.Block, contentDescription = "Block user", tint = DangerRed)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            Text("রিপোর্ট ইনবক্স (${state.adminReports.size})", style = MaterialTheme.typography.titleMedium)
        }
        if (state.adminReports.isEmpty()) {
            item { Text("কোনো রিপোর্ট নেই।", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(state.adminReports, key = { it.id }) { r ->
                Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${r.reason} • ${r.itemType}", style = MaterialTheme.typography.labelLarge)
                            Text(r.details.ifBlank { r.itemId }, style = MaterialTheme.typography.bodySmall)
                            StatusBadge(
                                text = r.status,
                                containerColor = if (r.status == "resolved") SuccessGreen.copy(alpha = 0.16f) else WarningAmber.copy(alpha = 0.18f),
                                contentColor = if (r.status == "resolved") SuccessGreen else WarningAmber
                            )
                        }
                        if (r.status != "resolved") {
                            OutlinedButton(onClick = {
                                viewModel.touchAdminActivity()
                                viewModel.resolveReport(r.id, "resolved")
                            }) { Text("Resolve") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AdminSettingsStaffTab(state: MainUiState, viewModel: MainViewModel) {
    if (!state.staffContext.isOwner && !state.staffContext.canManageUsers) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            EmptyStateCard(
                Icons.Default.Shield,
                "শুধুমাত্র মালিকের জন্য",
                "স্টাফ, গ্লোবাল সেটিংস ও JSON এক্সপোর্ট শুধু মালিক (${AppConfig.OWNER_EMAIL}) পরিবর্তন করতে পারবেন।"
            )
        }
        return
    }

    var staffEmail by remember { mutableStateOf("") }
    var staffRole by remember { mutableStateOf("moderator") }
    var permPublish by remember { mutableStateOf(false) }
    var permDelete by remember { mutableStateOf(false) }
    var permModerate by remember { mutableStateOf(true) }
    var localSettings by remember(state.settings) { mutableStateOf(state.settings) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.staffContext.isOwner) {
            item {
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("স্টাফ যোগ করুন (ইমেইল দিয়ে)", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = staffEmail,
                            onValueChange = { staffEmail = it; viewModel.touchAdminActivity() },
                            label = { Text("ইমেইল (যেমন mod@gmail.com)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = staffRole == "moderator",
                                onClick = {
                                    staffRole = "moderator"
                                    permPublish = false; permDelete = false; permModerate = true
                                },
                                label = { Text("Moderator") }
                            )
                            FilterChip(
                                selected = staffRole == "admin",
                                onClick = {
                                    staffRole = "admin"
                                    permPublish = true; permDelete = true; permModerate = true
                                },
                                label = { Text("Admin") }
                            )
                        }
                        Text("অনুমতি (Permissions)", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = permPublish, onClick = { permPublish = !permPublish }, label = { Text("Publish") })
                            FilterChip(selected = permDelete, onClick = { permDelete = !permDelete }, label = { Text("Delete") })
                            FilterChip(selected = permModerate, onClick = { permModerate = !permModerate }, label = { Text("Moderate") })
                        }
                        Button(
                            onClick = {
                                viewModel.touchAdminActivity()
                                viewModel.upsertStaff(staffEmail, staffRole, active = true, canPublish = permPublish, canDelete = permDelete, canModerate = permModerate)
                                staffEmail = ""
                            },
                            modifier = Modifier.testTag("admin_save_staff_btn")
                        ) { Text("স্টাফ সংরক্ষণ করুন") }
                    }
                }
            }

            items(state.adminStaff, key = { it.id }) { m ->
                Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(m.email, style = MaterialTheme.typography.titleSmall)
                            Text("${m.role} • ${if (m.active) "সক্রিয়" else "স্থগিত"}", style = MaterialTheme.typography.bodySmall)
                            val perms = buildList {
                                if (m.canPublish) add("Publish")
                                if (m.canDelete) add("Delete")
                                if (m.canModerate) add("Moderate")
                            }.joinToString(", ").ifBlank { "Draft only" }
                            Text(perms, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = {
                            viewModel.touchAdminActivity()
                            viewModel.upsertStaff(m.email, m.role, !m.active, m.canPublish, m.canDelete, m.canModerate)
                        }) {
                            Text(if (m.active) "Suspend" else "Activate")
                        }
                    }
                }
            }
        }

        // User Management (Block / Unblock)
        if (state.staffContext.canManageUsers) {
            item {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("ব্যবহারকারী তালিকা (${state.adminUsers.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(state.adminUsers.take(25), key = { it.id }) { u ->
                Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(u.displayName.ifBlank { "Member" }, style = MaterialTheme.typography.titleSmall)
                            Text(u.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (u.email.lowercase() != AppConfig.OWNER_EMAIL) {
                            OutlinedButton(onClick = {
                                viewModel.touchAdminActivity()
                                viewModel.setUserBlocked(u.userId.ifBlank { u.id }, !u.blocked)
                            }) {
                                Text(
                                    text = if (u.blocked) "Unblock" else "Block",
                                    color = if (u.blocked) SuccessGreen else DangerRed
                                )
                            }
                        } else {
                            StatusBadge("মালিক", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
            }
        }

        if (state.staffContext.isOwner) {
            item {
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("গ্লোবাল সেটিংস", style = MaterialTheme.typography.titleMedium)
                        SettingSwitchRow("মন্তব্য চালু", localSettings.commentsEnabled) { localSettings = localSettings.copy(commentsEnabled = it) }
                        SettingSwitchRow("বিজ্ঞাপন চালু (AdSlot)", localSettings.adsEnabled) { localSettings = localSettings.copy(adsEnabled = it) }
                        SettingSwitchRow("মেইনটেনেন্স মোড (Client-side)", localSettings.maintenanceMode) { localSettings = localSettings.copy(maintenanceMode = it) }
                        OutlinedTextField(
                            value = localSettings.spamKeywords,
                            onValueChange = { localSettings = localSettings.copy(spamKeywords = it) },
                            label = { Text("স্প্যাম কিওয়ার্ড (কমা দিয়ে)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                viewModel.touchAdminActivity()
                                viewModel.saveSettings(localSettings)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("সেটিংস সেভ করুন") }
                    }
                }
            }

            item {
                OutlinedButton(onClick = { viewModel.exportJson() }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("JSON সারাংশ এক্সপোর্ট")
                }
                state.adminExportJson?.let { json ->
                    Spacer(Modifier.height(8.dp))
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(json, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(12.dp))
                    }
                }
            }

            item { Text("অডিট লগ (${state.adminAuditLogs.size})", style = MaterialTheme.typography.titleMedium) }
            items(state.adminAuditLogs.take(15), key = { it.id }) { log ->
                Text("• ${log.action}: ${log.summary} (${log.actorEmail})", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
