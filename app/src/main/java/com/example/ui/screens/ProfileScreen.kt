package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.UiState
import com.example.data.model.UserPrivateInfo
import com.example.data.model.UserProfile
import com.example.data.model.VideoPost
import com.example.ui.components.CreatorAvatar
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifiedBadge
import com.example.ui.components.formatCompactCount
import com.example.ui.components.posterDrawableForKey
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.LinearProgressIndicator
import com.example.ui.components.VerifiedFounderPill
import com.example.ui.theme.VerifiedBlue
import com.example.ui.theme.VerifiedBlueGlow
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.FlameCoral
import com.example.ui.theme.WarningGold

@Composable
fun ProfileScreen(
    profileState: UiState<UserProfile?>,
    privateInfo: UserPrivateInfo?,
    myVideosState: UiState<List<VideoPost>>,
    earlyVerifiedIds: List<String>,
    isDarkTheme: Boolean,
    isAdmin: Boolean,
    onToggleTheme: () -> Unit,
    onUpdateProfile: (displayName: String, username: String, bio: String, avatarKey: String, sensitivePref: String) -> Unit,
    onToggleVideoVisibility: (VideoPost) -> Unit,
    onDeleteVideo: (String) -> Unit,
    onSubmitAppeal: (VideoPost, String) -> Unit,
    onOpenVideo: (String) -> Unit,
    onOpenAdminDashboard: () -> Unit,
    onSignOut: () -> Unit
) {
    var showEditDialog by remember { mutableStateOf(false) }
    var showPolicyDialog by remember { mutableStateOf(false) }
    var appealTarget by remember { mutableStateOf<VideoPost?>(null) }

    val profile = (profileState as? UiState.Success)?.data

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Profile",
                    style = MaterialTheme.typography.headlineLarge
                )
                Row {
                    IconButton(onClick = { showPolicyDialog = true }) {
                        Icon(Icons.Rounded.Policy, contentDescription = "Content policy")
                    }
                    IconButton(onClick = onToggleTheme) {
                        Icon(
                            if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Toggle theme"
                        )
                    }
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Sign out")
                    }
                }
            }
        }

        // Profile Card
        item {
            if (profileState is UiState.Loading) {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (profile != null) {
                val founderRank = earlyVerifiedIds.indexOf(profile.uid.ifBlank { profile.id })
                    .takeIf { it >= 0 }?.plus(1)
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            FlameCoral.copy(alpha = 0.24f),
                                            VerifiedBlue.copy(alpha = 0.26f),
                                            ElectricCyan.copy(alpha = 0.20f)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CreatorAvatar(
                                avatarKey = profile.avatarKey,
                                displayName = profile.displayName,
                                size = 86.dp,
                                showRing = true
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = profile.displayName,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                if (profile.verified) VerifiedBadge(22.dp)
                            }
                            Text(
                                text = "@${profile.username}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (profile.verified) {
                                    VerifiedFounderPill(memberNumber = founderRank)
                                }
                                if (profile.suspended) {
                                    StatusPill(label = "ACCOUNT SUSPENDED", color = FlameCoral)
                                }
                                if (privateInfo?.emailVerified == true) {
                                    StatusPill(label = "Email Verified", color = EmeraldVerified)
                                }
                            }
                            Text(
                                text = profile.bio.ifBlank { "Add a bio to tell viewers about your channel." },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    StatColumn("Following", profile.followingCount)
                                    StatColumn("Followers", profile.followersCount)
                                    StatColumn("Likes", profile.likesCount)
                                }
                            }

                            // Founding 5 Blue Tick Program progress meter
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = VerifiedBlue.copy(alpha = 0.10f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Founding Blue Tick Program",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = VerifiedBlueGlow
                                        )
                                        Text(
                                            text = "${earlyVerifiedIds.size.coerceAtMost(5)} / 5 claimed",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { (earlyVerifiedIds.size / 5f).coerceIn(0f, 1f) },
                                        color = VerifiedBlue,
                                        trackColor = VerifiedBlue.copy(alpha = 0.18f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(50))
                                    )
                                }
                            }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showEditDialog = true },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("edit_profile_button")
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Edit Profile")
                            }
                            if (isAdmin) {
                                Button(
                                    onClick = onOpenAdminDashboard,
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("open_admin_button")
                                ) {
                                    Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Admin", maxLines = 1)
                                }
                            }
                        }
                    }
                    }
                }
            }
        }

        // Appearance & Sensitive Content Preferences
        if (profile != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Dark Cinema Theme", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Switch between Obsidian Dark and Studio Light.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = isDarkTheme, onCheckedChange = { onToggleTheme() })
                        }

                        Text("Sensitive Content Preference", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("show" to "Show", "blur" to "Blur", "hide" to "Hide").forEach { (key, label) ->
                                FilterChip(
                                    selected = profile.sensitiveContentPref == key,
                                    onClick = {
                                        onUpdateProfile(
                                            profile.displayName,
                                            profile.username,
                                            profile.bio,
                                            profile.avatarKey,
                                            key
                                        )
                                    },
                                    label = { Text(label) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // My Videos Management
        item {
            Text(
                text = "My Videos",
                style = MaterialTheme.typography.titleLarge
            )
        }

        when (myVideosState) {
            is UiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> item {
                Text(myVideosState.message, color = MaterialTheme.colorScheme.error)
            }
            is UiState.Success -> {
                if (myVideosState.data.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Rounded.VideoLibrary,
                            title = "No uploads yet",
                            hint = "Your public and private videos will appear here for easy management."
                        )
                    }
                } else {
                    items(myVideosState.data, key = { it.id }) { video ->
                        MyVideoRow(
                            video = video,
                            onOpen = { onOpenVideo(video.id) },
                            onToggleVisibility = { onToggleVideoVisibility(video) },
                            onAppeal = { appealTarget = video },
                            onDelete = { onDeleteVideo(video.id) }
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showEditDialog && profile != null) {
        EditProfileDialog(
            profile = profile,
            onSave = { name, user, bio, avatar ->
                onUpdateProfile(name, user, bio, avatar, profile.sensitiveContentPref)
                showEditDialog = false
            },
            onDismiss = { showEditDialog = false }
        )
    }

    if (showPolicyDialog) {
        AlertDialog(
            onDismissRequest = { showPolicyDialog = false },
            title = { Text(stringResource(R.string.content_policy_title)) },
            text = {
                Text(
                    "Hik Hot supports creative freedom across diverse categories without auto-banning controversial topics.\n\n" +
                        "Strictly prohibited:\n" +
                        "• Illegal content\n" +
                        "• Non-consensual intimate imagery\n" +
                        "• Child sexual exploitation\n" +
                        "• Credible threats of violence\n" +
                        "• Automated spam & bot rings\n\n" +
                        "Removed or hidden videos can be appealed transparently in your profile, with every admin action recorded in an immutable audit log."
                )
            },
            confirmButton = {
                TextButton(onClick = { showPolicyDialog = false }) { Text("Got it") }
            }
        )
    }

    appealTarget?.let { target ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { appealTarget = null },
            title = { Text("Submit Moderation Appeal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Explain why this video complies with Hik Hot's Content Policy.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { if (it.length <= 350) reason = it },
                        label = { Text("Appeal statement") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSubmitAppeal(target, reason)
                        appealTarget = null
                    },
                    enabled = reason.trim().length >= 5
                ) { Text("Submit Appeal") }
            },
            dismissButton = {
                TextButton(onClick = { appealTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StatColumn(label: String, value: Long) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = formatCompactCount(value),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MyVideoRow(
    video: VideoPost,
    onOpen: () -> Unit,
    onToggleVisibility: () -> Unit,
    onAppeal: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = posterDrawableForKey(video.posterKey)),
                contentDescription = video.caption,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(68.dp)
                    .aspectRatio(0.75f)
                    .clip(RoundedCornerShape(10.dp))
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = video.caption,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(
                        label = video.visibility.uppercase(),
                        color = if (video.visibility == "public") ElectricCyan else WarningGold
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
                Text(
                    text = "${video.durationSec}s • ${formatCompactCount(video.likesCount)} likes • ${formatCompactCount(video.commentsCount)} comments",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!video.moderationNote.isNullOrBlank()) {
                    Text(
                        text = video.moderationNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = WarningGold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onToggleVisibility) {
                    Icon(
                        imageVector = if (video.visibility == "public") Icons.Rounded.Public else Icons.Rounded.Lock,
                        contentDescription = "Toggle public or private",
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (video.status in listOf("hidden", "removed")) {
                    IconButton(onClick = onAppeal) {
                        Icon(
                            imageVector = Icons.Rounded.Gavel,
                            contentDescription = "Appeal moderation decision",
                            tint = WarningGold,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete video",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EditProfileDialog(
    profile: UserProfile,
    onSave: (String, String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var displayName by remember { mutableStateOf(profile.displayName) }
    var username by remember { mutableStateOf(profile.username) }
    var bio by remember { mutableStateOf(profile.bio) }
    var avatarKey by remember { mutableStateOf(profile.avatarKey) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { if (it.length <= 50) displayName = it },
                    label = { Text("Display Name") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { if (it.length <= 30) username = it.lowercase() },
                    label = { Text("Username") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { if (it.length <= 200) bio = it },
                    label = { Text("Bio") },
                    maxLines = 3
                )
                Text("Avatar Style", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("neon" to "Neon", "culinary" to "Chef", "skate" to "Skate").forEach { (key, label) ->
                        FilterChip(
                            selected = avatarKey == key,
                            onClick = { avatarKey = key },
                            label = { Text(label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(displayName, username, bio, avatarKey) },
                enabled = displayName.isNotBlank() && username.trim().length >= 3
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
