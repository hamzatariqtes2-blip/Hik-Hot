package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarKey: String = "neon",
    val photoUrl: String? = null,
    val verified: Boolean = false,
    val suspended: Boolean = false,
    val sensitiveContentPref: String = "blur", // blur | show | hide
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val likesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserPrivateInfo(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String? = null,
    val emailVerified: Boolean = false,
    val blockedUserIds: List<String> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VideoPost(
    @DocumentId val id: String = "",
    val creatorId: String = "",
    val creatorUsername: String = "",
    val creatorDisplayName: String = "",
    val creatorAvatarKey: String = "neon",
    val creatorPhotoUrl: String? = null,
    val creatorVerified: Boolean = false,
    val caption: String = "",
    val hashtags: List<String> = emptyList(),
    val category: String = "Entertainment",
    val visibility: String = "public", // public | private
    val mimeType: String = "video/mp4", // video/mp4 | video/webm | video/quicktime
    val videoUrl: String? = null,
    val posterKey: String = "neon",
    val audioTitle: String = "Original Sound - Hik Hot",
    val durationSec: Long = 15L,
    val fileSizeMb: Double = 0.0,
    val sensitive: Boolean = false,
    val status: String = "active", // active | hidden | removed | appealed
    val moderationNote: String? = null,
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val sharesCount: Long = 0L,
    val viewsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    // Client-only showcase indicator (never written to Firestore)
    val showcaseOnly: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class VideoComment(
    @DocumentId val id: String = "",
    val videoId: String = "",
    val videoVisibility: String = "public",
    val videoCreatorId: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorDisplayName: String = "",
    val authorAvatarKey: String = "neon",
    val authorVerified: Boolean = false,
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EarlyVerifiedRegistry(
    @DocumentId val id: String = "",
    val verifiedUserIds: List<String> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowEdge(
    @DocumentId val id: String = "",
    val followerId: String = "",
    val targetUserId: String = "",
    val actorUsername: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val type: String = "system", // like | comment | follow | moderation | system
    val message: String = "",
    val videoId: String? = null,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ContentReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val targetType: String = "video", // video | user | comment
    val targetId: String = "",
    val targetCreatorId: String? = null,
    val reason: String = "other",
    val details: String = "",
    val status: String = "pending", // pending | reviewing | resolved_removed | resolved_restored | dismissed
    val resolutionNote: String? = null,
    val reviewedBy: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ModerationRecord(
    @DocumentId val id: String = "",
    val actorId: String = "",
    val actorRole: String = "admin", // admin | creator
    val targetUserId: String = "",
    val targetVideoId: String? = null,
    val actionType: String = "report_dismissed",
    val reason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlatformSettings(
    @DocumentId val id: String = "",
    val maxFileSizeMb: Long = 150L,
    val maxDurationSec: Long = 180L,
    val allowedFormats: List<String> = listOf("mp4", "webm", "mov"),
    val rateLimitPerHour: Long = 20L,
    val requireReviewForSensitive: Boolean = false,
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object ReportReasons {
    val options = listOf(
        "illegal_content" to "Illegal Content",
        "non_consensual_imagery" to "Non-consensual intimate imagery",
        "child_safety" to "Child sexual exploitation / safety",
        "credible_threat" to "Credible threat of harm",
        "spam_or_bot" to "Spam, bots or fake account",
        "harassment" to "Targeted harassment",
        "misleading_sensitive" to "Unlabeled sensitive content",
        "other" to "Other policy concern"
    )

    fun labelFor(key: String): String = options.firstOrNull { it.first == key }?.second ?: key
}

object VideoCategories {
    val all = listOf(
        "Entertainment",
        "Dance",
        "Food & Culinary",
        "Sports & Skate",
        "Music",
        "Comedy",
        "Tech & Dev",
        "Art & Design",
        "Commentary",
        "Travel",
        "Education",
        "Gaming",
        "Lifestyle"
    )
}
