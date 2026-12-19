package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.ContentReport
import com.example.data.model.ModerationRecord
import com.example.data.model.PlatformSettings
import com.example.data.model.ReportReasons
import com.example.data.model.UserProfile
import com.example.data.model.VideoPost
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.FlameCoral
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.WarningGold

@Composable
fun AdminDashboardScreen(
    isAdmin: Boolean,
    creators: List<UserProfile>,
    videos: List<VideoPost>,
    reports: List<ContentReport>,
    auditLogs: List<ModerationRecord>,
    settings: PlatformSettings,
    onResolveReport: (ContentReport, String, String, String?) -> Unit,
    onToggleSuspend: (UserProfile) -> Unit,
    onToggleVerified: (UserProfile) -> Unit,
    onSetVideoStatus: (VideoPost, String, String) -> Unit,
    onSaveSettings: (Long, Long, Long, Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    if (!isAdmin) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .padding(16.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            EmptyStateView(
                icon = Icons.Rounded.Block,
                title = "Admin Access Required",
                hint = "This dashboard is restricted to verified Hik Hot administrators."
            )
        }
        return
    }

    var tabIndex by remember { mutableIntStateOf(0) }
    val pendingReportsCount = reports.count { it.status == "pending" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Column {
                Text(
                    text = "Admin Dashboard",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Role-based moderation, analytics & audit logs",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Analytics KPI Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            KpiCard("Creators", creators.size.toString(), ElectricCyan, Modifier.weight(1f))
            KpiCard("Videos", videos.size.toString(), EmeraldVerified, Modifier.weight(1f))
            KpiCard("Pending", pendingReportsCount.toString(), FlameCoral, Modifier.weight(1f))
            KpiCard("Audits", auditLogs.size.toString(), SolarAmber, Modifier.weight(1f))
        }

        Spacer(Modifier.height(12.dp))

        PrimaryScrollableTabRow(selectedTabIndex = tabIndex, edgePadding = 16.dp) {
            Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Reports") })
            Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Users") })
            Tab(selected = tabIndex == 2, onClick = { tabIndex = 2 }, text = { Text("Videos") })
            Tab(selected = tabIndex == 3, onClick = { tabIndex = 3 }, text = { Text("Settings") })
            Tab(selected = tabIndex == 4, onClick = { tabIndex = 4 }, text = { Text("Audit Log") })
        }

        when (tabIndex) {
            0 -> ReportsTab(reports, onResolveReport)
            1 -> UsersTab(creators, onToggleSuspend, onToggleVerified)
            2 -> VideosTab(videos, onSetVideoStatus)
            3 -> SettingsTab(settings, onSaveSettings)
            else -> AuditLogTab(auditLogs)
        }
    }
}

@Composable
private fun KpiCard(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = color.copy(alpha = 0.14f)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = color
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ReportsTab(
    reports: List<ContentReport>,
    onResolveReport: (ContentReport, String, String, String?) -> Unit
) {
    if (reports.isEmpty()) {
        EmptyStateView(
            icon = Icons.Rounded.Flag,
            title = "Queue is clear",
            hint = "No user reports waiting for review."
        )
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(reports, key = { it.id }) { report ->
            var note by remember(report.id) { mutableStateOf(report.resolutionNote.orEmpty()) }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = ReportReasons.labelFor(report.reason),
                            style = MaterialTheme.typography.titleMedium
                        )
                        StatusPill(
                            label = report.status.uppercase(),
                            color = if (report.status == "pending") WarningGold else EmeraldVerified
                        )
                    }
                    Text(
                        text = "Target: ${report.targetType} / ${report.targetId}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (report.details.isNotBlank()) {
                        Text(report.details, style = MaterialTheme.typography.bodyMedium)
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { if (it.length <= 300) note = it },
                        label = { Text("Moderation note (visible to creator)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                onResolveReport(
                                    report,
                                    "resolved_removed",
                                    note.ifBlank { "Removed for policy violation." },
                                    "removed"
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = FlameCoral),
                            modifier = Modifier.weight(1f)
                        ) { Text("Remove", maxLines = 1) }
                        OutlinedButton(
                            onClick = {
                                onResolveReport(
                                    report,
                                    "resolved_restored",
                                    note.ifBlank { "Approved after review." },
                                    "active"
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Restore", maxLines = 1) }
                        OutlinedButton(
                            onClick = {
                                onResolveReport(
                                    report,
                                    "dismissed",
                                    note.ifBlank { "No violation found." },
                                    null
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Dismiss", maxLines = 1) }
                    }
                }
            }
        }
    }
}

@Composable
private fun UsersTab(
    creators: List<UserProfile>,
    onToggleSuspend: (UserProfile) -> Unit,
    onToggleVerified: (UserProfile) -> Unit
) {
    if (creators.isEmpty()) {
        EmptyStateView(icon = Icons.Rounded.People, title = "No users yet", hint = "Signed-in users appear here.")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(creators, key = { it.uid.ifBlank { it.id } }) { user ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(user.displayName, style = MaterialTheme.typography.titleMedium)
                            if (user.verified) VerifiedBadge(16.dp)
                        }
                        StatusPill(
                            label = if (user.suspended) "SUSPENDED" else "ACTIVE",
                            color = if (user.suspended) FlameCoral else EmeraldVerified
                        )
                    }
                    Text("@${user.username} • ${user.followersCount} followers", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onToggleVerified(user) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                            Text(if (user.verified) " Unverify" else " Verify", maxLines = 1)
                        }
                        Button(
                            onClick = { onToggleSuspend(user) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (user.suspended) EmeraldVerified else FlameCoral
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (user.suspended) "Reinstate" else "Suspend", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideosTab(
    videos: List<VideoPost>,
    onSetVideoStatus: (VideoPost, String, String) -> Unit
) {
    if (videos.isEmpty()) {
        EmptyStateView(icon = Icons.Rounded.VideoLibrary, title = "No uploaded videos", hint = "Community uploads appear here for management.")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(videos, key = { it.id }) { video ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "@${video.creatorUsername} • ${video.category}",
                            style = MaterialTheme.typography.labelLarge
                        )
                        StatusPill(
                            label = video.status.uppercase(),
                            color = when (video.status) {
                                "active" -> EmeraldVerified
                                "appealed" -> WarningGold
                                else -> FlameCoral
                            }
                        )
                    }
                    Text(video.caption, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onSetVideoStatus(video, "active", "Approved by admin.") },
                            modifier = Modifier.weight(1f)
                        ) { Text("Active", maxLines = 1) }
                        OutlinedButton(
                            onClick = { onSetVideoStatus(video, "hidden", "Hidden pending further review.") },
                            modifier = Modifier.weight(1f)
                        ) { Text("Hide", maxLines = 1) }
                        Button(
                            onClick = { onSetVideoStatus(video, "removed", "Removed for violating Hik Hot policy.") },
                            colors = ButtonDefaults.buttonColors(containerColor = FlameCoral),
                            modifier = Modifier.weight(1f)
                        ) { Text("Remove", maxLines = 1) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTab(
    settings: PlatformSettings,
    onSaveSettings: (Long, Long, Long, Boolean) -> Unit
) {
    var maxSizeText by remember(settings.maxFileSizeMb) { mutableStateOf(settings.maxFileSizeMb.toString()) }
    var maxDurText by remember(settings.maxDurationSec) { mutableStateOf(settings.maxDurationSec.toString()) }
    var rateLimitText by remember(settings.rateLimitPerHour) { mutableStateOf(settings.rateLimitPerHour.toString()) }
    var reviewSensitive by remember(settings.requireReviewForSensitive) { mutableStateOf(settings.requireReviewForSensitive) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Upload & Safety Limits", style = MaterialTheme.typography.titleLarge)
                    }
                    OutlinedTextField(
                        value = maxSizeText,
                        onValueChange = { maxSizeText = it.filter(Char::isDigit) },
                        label = { Text("Max file size (MB, 10–500)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = maxDurText,
                        onValueChange = { maxDurText = it.filter(Char::isDigit) },
                        label = { Text("Max duration (sec, 15–600)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = rateLimitText,
                        onValueChange = { rateLimitText = it.filter(Char::isDigit) },
                        label = { Text("Upload rate limit per hour (1–200)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Flag sensitive uploads for review", modifier = Modifier.weight(1f))
                        Switch(checked = reviewSensitive, onCheckedChange = { reviewSensitive = it })
                    }
                    Button(
                        onClick = {
                            onSaveSettings(
                                (maxSizeText.toLongOrNull() ?: 150L).coerceIn(10L, 500L),
                                (maxDurText.toLongOrNull() ?: 180L).coerceIn(15L, 600L),
                                (rateLimitText.toLongOrNull() ?: 20L).coerceIn(1L, 200L),
                                reviewSensitive
                            )
                        },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = FlameCoral),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Settings & Record Audit")
                    }
                }
            }
        }
    }
}

@Composable
private fun AuditLogTab(logs: List<ModerationRecord>) {
    if (logs.isEmpty()) {
        EmptyStateView(
            icon = Icons.Rounded.History,
            title = "No audit events yet",
            hint = "Every moderation decision, suspension, appeal, and settings update is permanently logged here."
        )
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(logs, key = { it.id }) { log ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = log.actionType.replace("_", " ").uppercase(),
                            style = MaterialTheme.typography.labelLarge
                        )
                        StatusPill(label = log.actorRole.uppercase(), color = ElectricCyan)
                    }
                    Text(log.reason, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "Actor: ${log.actorId.take(10)} • Target user: ${log.targetUserId.take(10)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
