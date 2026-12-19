package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ContentReport
import com.example.data.model.ModerationRecord
import com.example.data.model.NotificationItem
import com.example.data.model.PlatformSettings
import com.example.data.model.UiState
import com.example.data.model.UserPrivateInfo
import com.example.data.model.UserProfile
import com.example.data.model.VideoComment
import com.example.data.model.VideoPost
import com.example.data.remote.friendlyErrorMessage
import com.example.data.repository.HikHotRepository
import com.example.data.repository.ShowcaseContent
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class HikHotViewModel(
    private val repository: HikHotRepository,
    val currentUserId: String
) : ViewModel() {

    private val _isDarkTheme = MutableStateFlow(true)
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    private val _isAdmin = MutableStateFlow(repository.isCurrentUserAdmin())
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _likedVideoIds = MutableStateFlow<Set<String>>(emptySet())
    val likedVideoIds: StateFlow<Set<String>> = _likedVideoIds.asStateFlow()

    private val _followedShowcaseIds = MutableStateFlow<Set<String>>(emptySet())

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _uploadProgress = MutableStateFlow(0f)
    val uploadProgress: StateFlow<Float> = _uploadProgress.asStateFlow()

    private val _isUploading = MutableStateFlow(false)
    val isUploading: StateFlow<Boolean> = _isUploading.asStateFlow()

    private val _activeCommentVideo = MutableStateFlow<VideoPost?>(null)
    val activeCommentVideo: StateFlow<VideoPost?> = _activeCommentVideo.asStateFlow()

    private val _jumpToVideoId = MutableStateFlow<String?>(null)
    val jumpToVideoId: StateFlow<String?> = _jumpToVideoId.asStateFlow()

    private val _sensitiveRevealedIds = MutableStateFlow<Set<String>>(emptySet())
    val sensitiveRevealedIds: StateFlow<Set<String>> = _sensitiveRevealedIds.asStateFlow()

    val userProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).asUiState("Failed to load profile")

    val privateInfo: StateFlow<UserPrivateInfo?> =
        repository.observePrivateInfo(currentUserId)
            .catch { error ->
                if (isPureCancellation(error)) throw error
                Log.w(TAG, "Private info error", error)
                emit(null)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), null)

    val platformSettings: StateFlow<PlatformSettings> =
        repository.observePlatformSettings()
            .catch { error ->
                if (isPureCancellation(error)) throw error
                emit(PlatformSettings())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), PlatformSettings())

    val earlyVerifiedIds: StateFlow<List<String>> =
        repository.observeEarlyVerifiedIds()
            .catch { error ->
                if (isPureCancellation(error)) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    private val rawPublicVideos: Flow<List<VideoPost>> =
        repository.observePublicVideos()
            .catch { error ->
                if (isPureCancellation(error)) throw error
                Log.w(TAG, "Public videos error", error)
                emit(emptyList())
            }

    val followingIds: StateFlow<Set<String>> = combine(
        repository.observeFollowingIds(currentUserId).catch { error ->
            if (isPureCancellation(error)) throw error
            emit(emptySet())
        },
        _followedShowcaseIds
    ) { remote, local -> remote + local }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptySet())

    val publicFeed: StateFlow<List<VideoPost>> = combine(
        rawPublicVideos,
        userProfile,
        privateInfo,
        followingIds
    ) { remoteVideos, profileState, priv, following ->
        val blocked = priv?.blockedUserIds?.toSet().orEmpty()
        val sensitivePref = (profileState as? UiState.Success)?.data?.sensitiveContentPref ?: "blur"
        val merged = (remoteVideos.filter { it.status == "active" } + ShowcaseContent.starterVideos)
            .filter { video ->
                video.creatorId !in blocked &&
                    (sensitivePref != "hide" || !video.sensitive)
            }
        // Personalized recommendation ranking
        merged.sortedByDescending { video ->
            val recencyHours = ((Timestamp.now().seconds - (video.createdAt?.seconds ?: 0L)) / 3600.0)
                .coerceAtLeast(1.0)
            val followBoost = if (video.creatorId in following) 40.0 else 0.0
            val engagement = (video.likesCount * 2.0) + (video.commentsCount * 3.5) + (video.sharesCount * 4.0)
            val baseScore = kotlin.math.ln1p(engagement) * 10.0 + followBoost + (120.0 / (recencyHours + 6.0))
            val ownBoost = if (video.creatorId == currentUserId) 100.0 else 0.0
            baseScore + ownBoost
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), ShowcaseContent.starterVideos)

    val followingFeed: StateFlow<List<VideoPost>> = combine(
        publicFeed,
        followingIds
    ) { feed, following ->
        feed.filter { it.creatorId in following || it.creatorId == currentUserId }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val myVideos: StateFlow<UiState<List<VideoPost>>> =
        repository.observeMyVideos(currentUserId).asUiState("Failed to load your videos")

    val notifications: StateFlow<UiState<List<NotificationItem>>> =
        repository.observeNotifications(currentUserId).asUiState("Failed to load notifications")

    val creators: StateFlow<List<UserProfile>> = _isAdmin
        .flatMapLatest { admin ->
            repository.observePublicCreators(isAdminView = admin)
                .catch { error ->
                    if (isPureCancellation(error)) throw error
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val adminAllVideos: StateFlow<List<VideoPost>> = _isAdmin
        .flatMapLatest { admin ->
            if (!admin) flowOf(emptyList())
            else repository.observeAllVideosForAdmin().catch { error ->
                if (isPureCancellation(error)) throw error
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val reports: StateFlow<List<ContentReport>> = _isAdmin
        .flatMapLatest { admin ->
            repository.observeReports(currentUserId, isAdminView = admin)
                .catch { error ->
                    if (isPureCancellation(error)) throw error
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val moderationRecords: StateFlow<List<ModerationRecord>> = _isAdmin
        .flatMapLatest { admin ->
            repository.observeModerationRecords(currentUserId, isAdminView = admin)
                .catch { error ->
                    if (isPureCancellation(error)) throw error
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val activeComments: StateFlow<UiState<List<VideoComment>>> = _activeCommentVideo
        .flatMapLatest { video ->
            if (video == null) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeComments(video).asUiState("Failed to load comments")
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), UiState.Success(emptyList()))

    init {
        viewModelScope.launch {
            repository.ensureCurrentUserProfile()
                .onFailure { _snackbarMessage.value = friendlyErrorMessage(it, "Could not sync profile.") }
            _isAdmin.value = repository.checkAdminPrivilege(currentUserId)
        }
    }

    fun toggleTheme() {
        _isDarkTheme.update { !it }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun requestJumpToVideo(videoId: String) {
        _jumpToVideoId.value = videoId
    }

    fun consumeJumpToVideo() {
        _jumpToVideoId.value = null
    }

    fun revealSensitiveVideo(videoId: String) {
        _sensitiveRevealedIds.update { it + videoId }
    }

    fun openComments(video: VideoPost) {
        _activeCommentVideo.value = video
    }

    fun closeComments() {
        _activeCommentVideo.value = null
    }

    fun checkLiked(video: VideoPost) {
        if (video.showcaseOnly || video.id in _likedVideoIds.value) return
        viewModelScope.launch {
            if (repository.isVideoLiked(video.id)) {
                _likedVideoIds.update { it + video.id }
            }
        }
    }

    fun toggleLike(video: VideoPost) {
        val currentProfile = (userProfile.value as? UiState.Success)?.data
        val actorName = currentProfile?.displayName?.ifBlank { currentProfile.username } ?: "Creator"
        val currentlyLiked = video.id in _likedVideoIds.value
        _likedVideoIds.update { if (currentlyLiked) it - video.id else it + video.id }
        viewModelScope.launch {
            repository.toggleLike(video, actorName, currentlyLiked)
                .onFailure { e ->
                    _likedVideoIds.update { if (currentlyLiked) it + video.id else it - video.id }
                    _snackbarMessage.value = friendlyErrorMessage(e, "Could not update like.")
                }
        }
    }

    fun toggleFollow(targetUserId: String) {
        val currentProfile = (userProfile.value as? UiState.Success)?.data ?: return
        val currentlyFollowing = targetUserId in followingIds.value
        if (targetUserId.startsWith("hikhot_editorial")) {
            _followedShowcaseIds.update { if (currentlyFollowing) it - targetUserId else it + targetUserId }
            _snackbarMessage.value = if (currentlyFollowing) "Unfollowed creator" else "Following creator"
            return
        }
        viewModelScope.launch {
            repository.toggleFollow(targetUserId, currentProfile, currentlyFollowing)
                .onSuccess { nowFollowing ->
                    _snackbarMessage.value = if (nowFollowing) "Following creator" else "Unfollowed creator"
                }
                .onFailure { e ->
                    _snackbarMessage.value = friendlyErrorMessage(e, "Follow action failed.")
                }
        }
    }

    fun addComment(video: VideoPost, text: String) {
        val profile = (userProfile.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.addComment(video, profile, text)
                .onSuccess { _snackbarMessage.value = "Comment posted" }
                .onFailure { e -> _snackbarMessage.value = friendlyErrorMessage(e, "Failed to post comment.") }
        }
    }

    fun deleteComment(video: VideoPost, commentId: String) {
        viewModelScope.launch {
            repository.deleteComment(video, commentId)
                .onFailure { e -> _snackbarMessage.value = friendlyErrorMessage(e, "Could not delete comment.") }
        }
    }

    fun recordShare(video: VideoPost) {
        viewModelScope.launch {
            repository.incrementShare(video)
        }
    }

    fun publishVideo(
        caption: String,
        hashtagsRaw: String,
        category: String,
        visibility: String,
        mimeType: String,
        videoUrl: String?,
        posterKey: String,
        audioTitle: String,
        durationSec: Long,
        fileSizeMb: Double,
        sensitive: Boolean,
        onSuccess: () -> Unit
    ) {
        val profile = (userProfile.value as? UiState.Success)?.data ?: run {
            _snackbarMessage.value = "Profile still loading. Please try again."
            return
        }
        if (profile.suspended) {
            _snackbarMessage.value = "Your account is currently suspended from uploading."
            return
        }
        viewModelScope.launch {
            _isUploading.value = true
            _uploadProgress.value = 0.2f
            kotlinx.coroutines.delay(180)
            _uploadProgress.value = 0.55f
            val res = repository.publishVideo(
                profile = profile,
                caption = caption,
                hashtagsRaw = hashtagsRaw,
                category = category,
                visibility = visibility,
                mimeType = mimeType,
                videoUrl = videoUrl,
                posterKey = posterKey,
                audioTitle = audioTitle,
                durationSec = durationSec,
                fileSizeMb = fileSizeMb,
                sensitive = sensitive,
                settings = platformSettings.value
            )
            _uploadProgress.value = if (res.isSuccess) 1f else 0f
            _isUploading.value = false
            res.onSuccess {
                _snackbarMessage.value = "Video published to Hik Hot!"
                onSuccess()
            }.onFailure { e ->
                _snackbarMessage.value = friendlyErrorMessage(e, "Upload failed.")
            }
        }
    }

    fun updateProfile(
        displayName: String,
        username: String,
        bio: String,
        avatarKey: String,
        sensitivePref: String
    ) {
        viewModelScope.launch {
            repository.updateProfile(displayName, username, bio, avatarKey, sensitivePref)
                .onSuccess { _snackbarMessage.value = "Profile updated" }
                .onFailure { e -> _snackbarMessage.value = friendlyErrorMessage(e, "Update failed.") }
        }
    }

    fun blockUser(targetUid: String) {
        if (targetUid == currentUserId) return
        val currentBlocked = privateInfo.value?.blockedUserIds.orEmpty()
        viewModelScope.launch {
            repository.blockUser(targetUid, currentBlocked)
                .onSuccess { _snackbarMessage.value = "Creator blocked. Their posts are hidden." }
                .onFailure { e -> _snackbarMessage.value = friendlyErrorMessage(e, "Could not block creator.") }
        }
    }

    fun toggleVideoVisibility(video: VideoPost) {
        val next = if (video.visibility == "public") "private" else "public"
        viewModelScope.launch {
            repository.updateVideoVisibility(video.id, next)
                .onSuccess { _snackbarMessage.value = "Video set to $next" }
                .onFailure { e -> _snackbarMessage.value = friendlyErrorMessage(e, "Visibility update failed.") }
        }
    }

    fun deleteVideo(videoId: String) {
        viewModelScope.launch {
            repository.deleteVideo(videoId)
                .onSuccess { _snackbarMessage.value = "Video deleted" }
                .onFailure { e -> _snackbarMessage.value = friendlyErrorMessage(e, "Delete failed.") }
        }
    }

    fun submitAppeal(video: VideoPost, reason: String) {
        viewModelScope.launch {
            repository.submitAppeal(video, reason)
                .onSuccess { _snackbarMessage.value = "Appeal submitted for moderation review" }
                .onFailure { e -> _snackbarMessage.value = friendlyErrorMessage(e, "Appeal failed.") }
        }
    }

    fun submitReport(
        targetType: String,
        targetId: String,
        targetCreatorId: String?,
        reason: String,
        details: String
    ) {
        viewModelScope.launch {
            repository.submitReport(targetType, targetId, targetCreatorId, reason, details)
                .onSuccess { _snackbarMessage.value = "Report submitted for transparent review." }
                .onFailure { e -> _snackbarMessage.value = friendlyErrorMessage(e, "Report failed.") }
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch {
            repository.markNotificationRead(id)
        }
    }

    // --- ADMIN ---

    fun adminResolveReport(
        report: ContentReport,
        newStatus: String,
        resolutionNote: String,
        videoActionStatus: String?
    ) {
        viewModelScope.launch {
            repository.adminResolveReport(report, newStatus, resolutionNote, videoActionStatus)
                .onSuccess { _snackbarMessage.value = "Report updated & logged" }
                .onFailure { e -> _snackbarMessage.value = friendlyErrorMessage(e, "Moderation action failed.") }
        }
    }

    fun adminToggleSuspend(user: UserProfile) {
        val next = !user.suspended
        viewModelScope.launch {
            repository.adminSetUserSuspended(
                user.uid.ifBlank { user.id },
                next,
                if (next) "Suspended by admin review" else "Account reinstated by admin"
            ).onSuccess {
                _snackbarMessage.value = if (next) "Account suspended" else "Account reinstated"
            }.onFailure { e ->
                _snackbarMessage.value = friendlyErrorMessage(e, "Action failed.")
            }
        }
    }

    fun adminToggleVerified(user: UserProfile) {
        viewModelScope.launch {
            repository.adminSetUserVerified(user.uid.ifBlank { user.id }, !user.verified)
                .onSuccess { _snackbarMessage.value = "Verification updated" }
                .onFailure { e -> _snackbarMessage.value = friendlyErrorMessage(e, "Action failed.") }
        }
    }

    fun adminSetVideoStatus(video: VideoPost, status: String, note: String) {
        viewModelScope.launch {
            repository.adminSetVideoStatus(video, status, note)
                .onSuccess { _snackbarMessage.value = "Video marked $status" }
                .onFailure { e -> _snackbarMessage.value = friendlyErrorMessage(e, "Failed to update status.") }
        }
    }

    fun adminSaveSettings(
        maxFileSizeMb: Long,
        maxDurationSec: Long,
        rateLimitPerHour: Long,
        requireReviewForSensitive: Boolean
    ) {
        viewModelScope.launch {
            repository.adminUpdateSettings(maxFileSizeMb, maxDurationSec, rateLimitPerHour, requireReviewForSensitive)
                .onSuccess { _snackbarMessage.value = "Platform settings saved & audited" }
                .onFailure { e -> _snackbarMessage.value = friendlyErrorMessage(e, "Failed to save settings.") }
        }
    }

    private fun <T> Flow<T>.asUiState(fallbackError: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, fallbackError, rootError)
                emit(UiState.Error(friendlyErrorMessage(rootError, fallbackError)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_MS),
                initialValue = UiState.Loading
            )

    private fun isPureCancellation(error: Throwable): Boolean {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        return firestoreError == null && error is CancellationException
    }

    private companion object {
        const val TAG = "HikHotVM"
        const val STOP_MS = 5000L
    }
}
