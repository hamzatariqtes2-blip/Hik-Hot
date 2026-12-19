package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.VideoPost
import com.example.ui.components.CreatorAvatar
import com.example.ui.components.EmptyStateView
import com.example.ui.components.VerifiedBadge
import com.example.ui.components.VideoStageMedia
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.FlameCoral
import com.example.ui.theme.GlassDark
import com.example.ui.theme.GlassStroke
import com.example.ui.theme.ScrimBottom
import com.example.ui.theme.ScrimTop
import com.example.ui.theme.SolarAmber
import kotlinx.coroutines.delay

@Composable
fun FeedScreen(
    forYouVideos: List<VideoPost>,
    followingVideos: List<VideoPost>,
    currentUserId: String,
    likedIds: Set<String>,
    followingIds: Set<String>,
    sensitivePref: String,
    revealedSensitiveIds: Set<String>,
    isDarkTheme: Boolean,
    jumpToVideoId: String?,
    onConsumeJump: () -> Unit,
    onToggleTheme: () -> Unit,
    onCheckLiked: (VideoPost) -> Unit,
    onToggleLike: (VideoPost) -> Unit,
    onToggleFollow: (String) -> Unit,
    onOpenComments: (VideoPost) -> Unit,
    onRecordShare: (VideoPost) -> Unit,
    onRevealSensitive: (String) -> Unit,
    onReportVideo: (VideoPost, String, String) -> Unit,
    onBlockCreator: (String) -> Unit,
    onGoUpload: () -> Unit
) {
    val context = LocalContext.current
    var showFollowing by remember { mutableStateOf(false) }
    var reportTarget by remember { mutableStateOf<VideoPost?>(null) }

    val videos = if (showFollowing) followingVideos else forYouVideos

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (videos.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateView(
                    icon = Icons.Rounded.VideoLibrary,
                    title = stringResource(R.string.empty_feed_title),
                    hint = if (showFollowing) {
                        "Follow creators on the For You feed or Discover tab to see them here."
                    } else {
                        stringResource(R.string.empty_feed_hint)
                    },
                    actionLabel = if (showFollowing) "Browse For You" else "Upload Video",
                    onAction = {
                        if (showFollowing) showFollowing = false else onGoUpload()
                    }
                )
            }
        } else {
            val pagerState = rememberPagerState(pageCount = { videos.size })

            LaunchedEffect(jumpToVideoId, videos) {
                if (jumpToVideoId != null) {
                    val idx = videos.indexOfFirst { it.id == jumpToVideoId }
                    if (idx >= 0) {
                        showFollowing = false
                        pagerState.scrollToPage(idx)
                    }
                    onConsumeJump()
                }
            }

            VerticalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val video = videos[page]
                LaunchedEffect(video.id) { onCheckLiked(video) }
                FeedVideoPage(
                    video = video,
                    isActivePage = pagerState.currentPage == page,
                    isOwnVideo = video.creatorId == currentUserId,
                    isLiked = video.id in likedIds,
                    isFollowing = video.creatorId in followingIds,
                    isBlurred = video.sensitive && sensitivePref == "blur" && video.id !in revealedSensitiveIds,
                    onToggleLike = { onToggleLike(video) },
                    onToggleFollow = { onToggleFollow(video.creatorId) },
                    onOpenComments = { onOpenComments(video) },
                    onShare = {
                        onRecordShare(video)
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "Watch @${video.creatorUsername} on Hik Hot: \"${video.caption}\""
                            )
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share via"))
                    },
                    onRevealSensitive = { onRevealSensitive(video.id) },
                    onOpenReport = { reportTarget = video }
                )
            }
        }

        // Top Floating Navigation Overlay
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(ScrimTop, Color.Transparent))
                )
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Hik Hot",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(start = 6.dp)
            )

            Surface(
                shape = RoundedCornerShape(50),
                color = GlassDark,
                modifier = Modifier.border(1.dp, GlassStroke, RoundedCornerShape(50))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 6.dp)
                ) {
                    FeedTabButton(
                        label = stringResource(R.string.tab_following),
                        selected = showFollowing,
                        onClick = { showFollowing = true },
                        testTag = "tab_following"
                    )
                    Text(
                        text = "|",
                        color = Color.White.copy(alpha = 0.28f),
                        style = MaterialTheme.typography.labelLarge
                    )
                    FeedTabButton(
                        label = stringResource(R.string.tab_for_you),
                        selected = !showFollowing,
                        onClick = { showFollowing = false },
                        testTag = "tab_for_you"
                    )
                }
            }

            IconButton(
                onClick = onToggleTheme,
                modifier = Modifier.testTag("theme_toggle_button")
            ) {
                Icon(
                    imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = "Toggle light or dark theme",
                    tint = Color.White
                )
            }
        }
    }

    reportTarget?.let { target ->
        ReportAndBlockSheet(
            video = target,
            canBlock = target.creatorId != currentUserId,
            onSubmitReport = { reason, details -> onReportVideo(target, reason, details) },
            onBlockCreator = { onBlockCreator(target.creatorId) },
            onDismiss = { reportTarget = null }
        )
    }
}

@Composable
private fun FeedTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.testTag(testTag)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else Color.White.copy(alpha = 0.65f)
            )
            if (selected) {
                Spacer(Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .width(22.dp)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(FlameCoral)
                )
            }
        }
    }
}

@Composable
private fun FeedVideoPage(
    video: VideoPost,
    isActivePage: Boolean,
    isOwnVideo: Boolean,
    isLiked: Boolean,
    isFollowing: Boolean,
    isBlurred: Boolean,
    onToggleLike: () -> Unit,
    onToggleFollow: () -> Unit,
    onOpenComments: () -> Unit,
    onShare: () -> Unit,
    onRevealSensitive: () -> Unit,
    onOpenReport: () -> Unit
) {
    var isPaused by remember(video.id) { mutableStateOf(false) }
    var showHeartBurst by remember { mutableStateOf(false) }
    var showPauseBadge by remember { mutableStateOf(false) }

    LaunchedEffect(showHeartBurst) {
        if (showHeartBurst) {
            delay(650)
            showHeartBurst = false
        }
    }
    LaunchedEffect(showPauseBadge) {
        if (showPauseBadge) {
            delay(700)
            showPauseBadge = false
        }
    }

    val likeScale by animateFloatAsState(
        targetValue = if (isLiked) 1.18f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 500f),
        label = "like_scale"
    )
    val spinTransition = rememberInfiniteTransition(label = "disc_spin")
    val discAngle by spinTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "angle"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(video.id, isLiked, isBlurred) {
                detectTapGestures(
                    onTap = {
                        if (!isBlurred) {
                            isPaused = !isPaused
                            showPauseBadge = true
                        }
                    },
                    onDoubleTap = {
                        if (!isBlurred) {
                            if (!isLiked) onToggleLike()
                            showHeartBurst = true
                        }
                    }
                )
            }
    ) {
        VideoStageMedia(
            video = video,
            isPlaying = isActivePage && !isPaused,
            isBlurred = isBlurred,
            onRevealSensitive = onRevealSensitive
        )

        // Bottom readability scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, ScrimBottom)))
        )

        // Center pause/play indicator
        AnimatedVisibility(
            visible = showPauseBadge || isPaused,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.55f),
                modifier = Modifier.size(68.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = if (isPaused) "Paused" else "Playing",
                        tint = Color.White,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }
        }

        // Double-tap heart burst
        AnimatedVisibility(
            visible = showHeartBurst,
            enter = scaleIn(spring(dampingRatio = 0.4f)) + fadeIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = null,
                tint = FlameCoral,
                modifier = Modifier.size(110.dp)
            )
        }

        // Right-side Action Rail
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Avatar + Follow badge
            Box(contentAlignment = Alignment.BottomCenter) {
                CreatorAvatar(
                    avatarKey = video.creatorAvatarKey,
                    displayName = video.creatorDisplayName,
                    size = 48.dp,
                    showRing = true
                )
                if (!isOwnVideo) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(if (isFollowing) ElectricCyan else FlameCoral)
                            .border(1.5.dp, Color.White, CircleShape)
                            .clickable(onClick = onToggleFollow)
                            .testTag("feed_follow_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isFollowing) Icons.Rounded.Check else Icons.Rounded.Add,
                            contentDescription = if (isFollowing) "Following" else "Follow creator",
                            tint = if (isFollowing) Color.Black else Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            FeedActionButton(
                icon = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                label = formatCompactCount(video.likesCount + if (video.showcaseOnly && isLiked) 1 else 0),
                tint = if (isLiked) FlameCoral else Color.White,
                iconModifier = Modifier.graphicsLayer {
                    scaleX = likeScale
                    scaleY = likeScale
                },
                onClick = onToggleLike,
                testTag = "feed_like_button"
            )

            FeedActionButton(
                icon = Icons.Outlined.ChatBubbleOutline,
                label = formatCompactCount(video.commentsCount),
                tint = Color.White,
                onClick = onOpenComments,
                testTag = "feed_comment_button"
            )

            FeedActionButton(
                icon = Icons.Rounded.Share,
                label = formatCompactCount(video.sharesCount),
                tint = Color.White,
                onClick = onShare,
                testTag = "feed_share_button"
            )

            IconButton(
                onClick = onOpenReport,
                modifier = Modifier.testTag("feed_more_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = "Report or block",
                    tint = Color.White
                )
            }

            // Rotating vinyl disc
            Surface(
                shape = CircleShape,
                color = Color(0xFF1A1A24),
                modifier = Modifier
                    .size(40.dp)
                    .rotate(if (isActivePage && !isPaused) discAngle else 0f)
                    .border(2.dp, Color.White.copy(alpha = 0.25f), CircleShape)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Bottom-left Metadata & Caption
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.78f)
                .padding(start = 16.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "@${video.creatorUsername}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                if (video.creatorVerified) {
                    VerifiedBadge(size = 16.dp)
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.16f),
                    modifier = Modifier.border(0.75.dp, GlassStroke, RoundedCornerShape(50))
                ) {
                    Text(
                        text = video.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                if (video.showcaseOnly) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Transparent
                    ) {
                        Box(
                            modifier = Modifier
                                .background(Brush.linearGradient(listOf(FlameCoral, SolarAmber)))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Featured",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            Text(
                text = video.caption,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.94f),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            if (video.hashtags.isNotEmpty()) {
                Text(
                    text = video.hashtags.joinToString(" ") { "#$it" },
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = video.audioTitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.86f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun FeedActionButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    testTag: String,
    iconModifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = GlassDark,
            modifier = Modifier
                .size(48.dp)
                .border(0.75.dp, GlassStroke, CircleShape)
        ) {
            IconButton(
                onClick = onClick,
                modifier = Modifier.testTag(testTag)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = iconModifier.size(26.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            fontWeight = FontWeight.SemiBold
        )
    }
}
