package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ContentReport
import com.example.data.model.ModerationRecord
import com.example.data.model.NotificationItem
import com.example.data.model.ReportReasons
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StatusPill
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.FlameCoral
import com.example.ui.theme.WarningGold

@Composable
fun InboxScreen(
    notificationsState: UiState<List<NotificationItem>>,
    reports: List<ContentReport>,
    moderationRecords: List<ModerationRecord>,
    onMarkRead: (String) -> Unit
) {
    var tabIndex by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Text(
            text = "Inbox & Safety",
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        )

        PrimaryTabRow(selectedTabIndex = tabIndex) {
            Tab(
                selected = tabIndex == 0,
                onClick = { tabIndex = 0 },
                text = { Text("Activity") }
            )
            Tab(
                selected = tabIndex == 1,
                onClick = { tabIndex = 1 },
                text = { Text("Reports (${reports.size})") }
            )
            Tab(
                selected = tabIndex == 2,
                onClick = { tabIndex = 2 },
                text = { Text("Moderation") }
            )
        }

        when (tabIndex) {
            0 -> {
                when (notificationsState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    is UiState.Error -> EmptyStateView(
                        icon = Icons.Rounded.Notifications,
                        title = "Unable to load inbox",
                        hint = notificationsState.message
                    )
                    is UiState.Success -> {
                        if (notificationsState.data.isEmpty()) {
                            EmptyStateView(
                                icon = Icons.Rounded.Notifications,
                                title = "All caught up",
                                hint = "Likes, comments, new followers, and moderation updates appear here in real time."
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(notificationsState.data, key = { it.id }) { item ->
                                    NotificationRow(
                                        item = item,
                                        onClick = { if (!item.read) onMarkRead(item.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                if (reports.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Rounded.Flag,
                        title = "No reports submitted",
                        hint = "Your submitted safety reports and their transparent outcomes will appear here."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(reports, key = { it.id }) { rep ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = ReportReasons.labelFor(rep.reason),
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        StatusPill(
                                            label = rep.status.replace("_", " ").uppercase(),
                                            color = when (rep.status) {
                                                "pending" -> WarningGold
                                                "resolved_restored", "dismissed" -> EmeraldVerified
                                                else -> FlameCoral
                                            }
                                        )
                                    }
                                    if (rep.details.isNotBlank()) {
                                        Text(rep.details, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (!rep.resolutionNote.isNullOrBlank()) {
                                        Text(
                                            text = "Moderator note: ${rep.resolutionNote}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                if (moderationRecords.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Rounded.Gavel,
                        title = "Clean moderation history",
                        hint = "No moderation decisions or appeals have been logged on your account."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(moderationRecords, key = { it.id }) { rec ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = rec.actionType.replace("_", " ").uppercase(),
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        StatusPill(
                                            label = rec.actorRole.uppercase(),
                                            color = if (rec.actorRole == "admin") ElectricCyan else WarningGold
                                        )
                                    }
                                    Text(
                                        text = rec.reason,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationRow(
    item: NotificationItem,
    onClick: () -> Unit
) {
    val (icon, tint) = when (item.type) {
        "like" -> Icons.Rounded.Favorite to FlameCoral
        "comment" -> Icons.Rounded.ChatBubble to ElectricCyan
        "follow" -> Icons.Rounded.PersonAdd to EmeraldVerified
        "moderation" -> Icons.Rounded.Gavel to WarningGold
        else -> Icons.Rounded.Notifications to MaterialTheme.colorScheme.primary
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (item.read) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        },
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = tint.copy(alpha = 0.16f),
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.actorName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (item.read) FontWeight.Medium else FontWeight.Bold
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!item.read) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(FlameCoral, CircleShape)
                )
            }
        }
    }
}
