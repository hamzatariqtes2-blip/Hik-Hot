package com.example.ui.components

import android.net.Uri
import android.widget.VideoView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.model.VideoPost
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.FlameCoral
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.VerifiedBlue
import com.example.ui.theme.VerifiedBlueGlow
import com.google.firebase.Timestamp
import java.util.Locale

fun relativeTimeLabel(timestamp: Timestamp?): String {
    if (timestamp == null) return "Just now"
    val diffSec = (Timestamp.now().seconds - timestamp.seconds).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "Just now"
        diffSec < 3600L -> "${diffSec / 60L}m"
        diffSec < 86400L -> "${diffSec / 3600L}h"
        diffSec < 604800L -> "${diffSec / 86400L}d"
        else -> "${diffSec / 604800L}w"
    }
}

fun posterDrawableForKey(key: String): Int = when (key.lowercase(Locale.US)) {
    "culinary", "food" -> R.drawable.img_poster_culinary
    "skate", "sports" -> R.drawable.img_poster_skate
    "hero" -> R.drawable.img_auth_hero
    else -> R.drawable.img_poster_neon
}

fun formatCompactCount(count: Long): String = when {
    count >= 1_000_000L -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
    count >= 1_000L -> String.format(Locale.US, "%.1fK", count / 1_000.0)
    else -> count.toString()
}

@Composable
fun HikHotBrandMark(
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.3f))
            .background(
                Brush.linearGradient(listOf(FlameCoral, SolarAmber))
            )
            .border(1.5.dp, ElectricCyan.copy(alpha = 0.65f), RoundedCornerShape(size * 0.3f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.LocalFireDepartment,
            contentDescription = "Hik Hot Logo",
            tint = Color.White,
            modifier = Modifier.size(size * 0.62f)
        )
    }
}

@Composable
fun CreatorAvatar(
    avatarKey: String,
    displayName: String,
    size: Dp = 44.dp,
    showRing: Boolean = false,
    modifier: Modifier = Modifier
) {
    val ringModifier = if (showRing) {
        Modifier
            .border(2.dp, Brush.linearGradient(listOf(FlameCoral, ElectricCyan)), CircleShape)
            .padding(2.dp)
    } else Modifier
    Box(
        modifier = modifier
            .size(size)
            .then(ringModifier)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = posterDrawableForKey(avatarKey)),
            contentDescription = "$displayName avatar",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun VerifiedBadge(
    size: Dp = 17.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size + 3.dp)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    listOf(
                        VerifiedBlueGlow.copy(alpha = 0.45f),
                        Color.Transparent
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Verified,
            contentDescription = "Blue tick verified",
            tint = VerifiedBlue,
            modifier = Modifier.size(size)
        )
    }
}

@Composable
fun VerifiedFounderPill(
    memberNumber: Int? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = VerifiedBlue.copy(alpha = 0.16f)
    ) {
        Row(
            modifier = Modifier
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(listOf(VerifiedBlue, ElectricCyan)),
                    shape = RoundedCornerShape(50)
                )
                .padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            VerifiedBadge(size = 15.dp)
            Text(
                text = if (memberNumber != null && memberNumber in 1..5) {
                    "Verified Founder #$memberNumber"
                } else {
                    "Blue Tick Verified"
                },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = VerifiedBlueGlow
            )
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.16f)
    ) {
        Text(
            text = label,
            color = color,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    hint: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = hint,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun VideoStageMedia(
    video: VideoPost,
    isPlaying: Boolean,
    isBlurred: Boolean,
    onRevealSensitive: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasPlayableUri = !video.videoUrl.isNullOrBlank() &&
        (video.videoUrl.startsWith("https://") || video.videoUrl.startsWith("content://"))
    var videoFailed by remember(video.id) { mutableStateOf(false) }

    val transition = rememberInfiniteTransition(label = "ken_burns")
    val scale by transition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )
    val panY by transition.animateFloat(
        initialValue = -14f,
        targetValue = 14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pan"
    )

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        if (hasPlayableUri && !videoFailed && !isBlurred) {
            var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setVideoURI(Uri.parse(video.videoUrl))
                        setOnPreparedListener { mp ->
                            mp.isLooping = true
                            if (isPlaying) start()
                        }
                        setOnErrorListener { _, _, _ ->
                            videoFailed = true
                            true
                        }
                        videoViewRef = this
                    }
                },
                update = { vv ->
                    if (isPlaying && !vv.isPlaying) vv.start()
                    else if (!isPlaying && vv.isPlaying) vv.pause()
                },
                modifier = Modifier.fillMaxSize()
            )
            DisposableEffect(video.id) {
                onDispose { videoViewRef?.stopPlayback() }
            }
        } else {
            Image(
                painter = painterResource(id = posterDrawableForKey(video.posterKey)),
                contentDescription = video.caption,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (isPlaying && !isBlurred) {
                            scaleX = scale
                            scaleY = scale
                            translationY = panY
                        }
                    }
                    .then(if (isBlurred) Modifier.blur(26.dp) else Modifier)
            )
        }

        if (isBlurred) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.VisibilityOff,
                    contentDescription = "Sensitive content hidden",
                    tint = Color.White,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Sensitive Content",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "This creator labeled this video as sensitive. You can adjust this in Profile settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = onRevealSensitive,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.22f))
                ) {
                    Text("Reveal Video", color = Color.White)
                }
            }
        }
    }
}
