package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.auth.authStateFlow
import com.example.data.auth.signOutUser
import com.example.data.model.UiState
import com.example.data.repository.HikHotRepository
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CommentsBottomSheet
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.InboxScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.UploadScreen
import com.example.ui.theme.FlameCoral
import com.example.ui.theme.HikHotTheme
import com.example.ui.viewmodel.HikHotViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class HikHotTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    FEED("Feed", Icons.Rounded.Home, Icons.Outlined.Home, "nav_feed"),
    DISCOVER("Discover", Icons.Rounded.Explore, Icons.Outlined.Explore, "nav_discover"),
    UPLOAD("Upload", Icons.Rounded.AddBox, Icons.Outlined.AddBox, "nav_upload"),
    INBOX("Inbox", Icons.Rounded.Notifications, Icons.Outlined.Notifications, "nav_inbox"),
    PROFILE("Profile", Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile")
}

@Composable
fun AppRoot() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        HikHotTheme(darkTheme = true) {
            AuthScreen(onAuthSuccess = {})
        }
    } else {
        key(user.uid) {
            AuthenticatedShell(currentUserId = user.uid)
        }
    }
}

@Composable
private fun AuthenticatedShell(currentUserId: String) {
    val viewModel: HikHotViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                HikHotViewModel(HikHotRepository(db), currentUserId)
            }
        }
    )

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val isDarkTheme by viewModel.isDarkTheme.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val privateInfo by viewModel.privateInfo.collectAsStateWithLifecycle()
    val forYouVideos by viewModel.publicFeed.collectAsStateWithLifecycle()
    val followingVideos by viewModel.followingFeed.collectAsStateWithLifecycle()
    val myVideosState by viewModel.myVideos.collectAsStateWithLifecycle()
    val creators by viewModel.creators.collectAsStateWithLifecycle()
    val adminAllVideos by viewModel.adminAllVideos.collectAsStateWithLifecycle()
    val followingIds by viewModel.followingIds.collectAsStateWithLifecycle()
    val likedIds by viewModel.likedVideoIds.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notifications.collectAsStateWithLifecycle()
    val reports by viewModel.reports.collectAsStateWithLifecycle()
    val moderationRecords by viewModel.moderationRecords.collectAsStateWithLifecycle()
    val settings by viewModel.platformSettings.collectAsStateWithLifecycle()
    val earlyVerifiedIds by viewModel.earlyVerifiedIds.collectAsStateWithLifecycle()
    val isUploading by viewModel.isUploading.collectAsStateWithLifecycle()
    val uploadProgress by viewModel.uploadProgress.collectAsStateWithLifecycle()
    val activeCommentVideo by viewModel.activeCommentVideo.collectAsStateWithLifecycle()
    val activeCommentsState by viewModel.activeComments.collectAsStateWithLifecycle()
    val jumpToVideoId by viewModel.jumpToVideoId.collectAsStateWithLifecycle()
    val revealedSensitiveIds by viewModel.sensitiveRevealedIds.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(HikHotTab.FEED) }
    var showAdminDashboard by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    if (currentTab != HikHotTab.FEED && !showAdminDashboard) {
        BackHandler { currentTab = HikHotTab.FEED }
    }

    val sensitivePref = (userProfile as? UiState.Success)?.data?.sensitiveContentPref ?: "blur"

    HikHotTheme(darkTheme = isDarkTheme) {
        if (showAdminDashboard) {
            AdminDashboardScreen(
                isAdmin = isAdmin,
                creators = creators,
                videos = adminAllVideos,
                reports = reports,
                auditLogs = moderationRecords,
                settings = settings,
                onResolveReport = viewModel::adminResolveReport,
                onToggleSuspend = viewModel::adminToggleSuspend,
                onToggleVerified = viewModel::adminToggleVerified,
                onSetVideoStatus = viewModel::adminSetVideoStatus,
                onSaveSettings = viewModel::adminSaveSettings,
                onBack = { showAdminDashboard = false }
            )
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 700.dp
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        if (!useRail) {
                            NavigationBar(
                                windowInsets = WindowInsets.navigationBars,
                                containerColor = if (currentTab == HikHotTab.FEED) {
                                    Color(0xFF0A0A0F)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                tonalElevation = 0.dp
                            ) {
                                HikHotTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label,
                                                tint = when {
                                                    tab == HikHotTab.UPLOAD && selected -> FlameCoral
                                                    currentTab == HikHotTab.FEED && selected -> Color.White
                                                    currentTab == HikHotTab.FEED -> Color.White.copy(alpha = 0.62f)
                                                    selected -> MaterialTheme.colorScheme.primary
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = when {
                                                    currentTab == HikHotTab.FEED && selected -> Color.White
                                                    currentTab == HikHotTab.FEED -> Color.White.copy(alpha = 0.62f)
                                                    selected -> MaterialTheme.colorScheme.primary
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        },
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                HikHotTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = { Text(tab.label) },
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            when (currentTab) {
                                HikHotTab.FEED -> FeedScreen(
                                    forYouVideos = forYouVideos,
                                    followingVideos = followingVideos,
                                    currentUserId = currentUserId,
                                    likedIds = likedIds,
                                    followingIds = followingIds,
                                    sensitivePref = sensitivePref,
                                    revealedSensitiveIds = revealedSensitiveIds,
                                    isDarkTheme = isDarkTheme,
                                    jumpToVideoId = jumpToVideoId,
                                    onConsumeJump = viewModel::consumeJumpToVideo,
                                    onToggleTheme = viewModel::toggleTheme,
                                    onCheckLiked = viewModel::checkLiked,
                                    onToggleLike = viewModel::toggleLike,
                                    onToggleFollow = viewModel::toggleFollow,
                                    onOpenComments = viewModel::openComments,
                                    onRecordShare = viewModel::recordShare,
                                    onRevealSensitive = viewModel::revealSensitiveVideo,
                                    onReportVideo = { video, reason, details ->
                                        viewModel.submitReport("video", video.id, video.creatorId, reason, details)
                                    },
                                    onBlockCreator = viewModel::blockUser,
                                    onGoUpload = { currentTab = HikHotTab.UPLOAD }
                                )

                                HikHotTab.DISCOVER -> DiscoverScreen(
                                    videos = forYouVideos,
                                    creators = creators,
                                    currentUserId = currentUserId,
                                    followingIds = followingIds,
                                    onToggleFollow = viewModel::toggleFollow,
                                    onOpenVideo = { videoId ->
                                        viewModel.requestJumpToVideo(videoId)
                                        currentTab = HikHotTab.FEED
                                    }
                                )

                                HikHotTab.UPLOAD -> UploadScreen(
                                    settings = settings,
                                    isUploading = isUploading,
                                    uploadProgress = uploadProgress,
                                    onPublish = { caption, tags, cat, vis, mime, url, poster, audio, dur, size, sensitive ->
                                        viewModel.publishVideo(
                                            caption = caption,
                                            hashtagsRaw = tags,
                                            category = cat,
                                            visibility = vis,
                                            mimeType = mime,
                                            videoUrl = url,
                                            posterKey = poster,
                                            audioTitle = audio,
                                            durationSec = dur,
                                            fileSizeMb = size,
                                            sensitive = sensitive,
                                            onSuccess = {
                                                currentTab = if (vis == "public") HikHotTab.FEED else HikHotTab.PROFILE
                                            }
                                        )
                                    }
                                )

                                HikHotTab.INBOX -> InboxScreen(
                                    notificationsState = notificationsState,
                                    reports = reports,
                                    moderationRecords = moderationRecords,
                                    onMarkRead = viewModel::markNotificationRead
                                )

                                HikHotTab.PROFILE -> ProfileScreen(
                                    profileState = userProfile,
                                    privateInfo = privateInfo,
                                    myVideosState = myVideosState,
                                    earlyVerifiedIds = earlyVerifiedIds,
                                    isDarkTheme = isDarkTheme,
                                    isAdmin = isAdmin,
                                    onToggleTheme = viewModel::toggleTheme,
                                    onUpdateProfile = viewModel::updateProfile,
                                    onToggleVideoVisibility = viewModel::toggleVideoVisibility,
                                    onDeleteVideo = viewModel::deleteVideo,
                                    onSubmitAppeal = viewModel::submitAppeal,
                                    onOpenVideo = { videoId ->
                                        viewModel.requestJumpToVideo(videoId)
                                        currentTab = HikHotTab.FEED
                                    },
                                    onOpenAdminDashboard = { showAdminDashboard = true },
                                    onSignOut = {
                                        signOutUser(credentialManager, scope)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        activeCommentVideo?.let { video ->
            CommentsBottomSheet(
                video = video,
                commentsState = activeCommentsState,
                currentUserId = currentUserId,
                isAdmin = isAdmin,
                onAddComment = { text -> viewModel.addComment(video, text) },
                onDeleteComment = { cid -> viewModel.deleteComment(video, cid) },
                onDismiss = viewModel::closeComments
            )
        }
    }
}
