package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.auth.BOOTSTRAPPED_ADMIN_EMAIL
import com.example.data.model.ContentReport
import com.example.data.model.EarlyVerifiedRegistry
import com.example.data.model.FollowEdge
import com.example.data.model.ModerationRecord
import com.example.data.model.NotificationItem
import com.example.data.model.PlatformSettings
import com.example.data.model.UserPrivateInfo
import com.example.data.model.UserProfile
import com.example.data.model.VideoComment
import com.example.data.model.VideoPost
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class HikHotRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val uploadTimestampsMs = mutableListOf<Long>()

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Please sign in with Google to continue.")
        }
        return uid
    }

    fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
    }

    suspend fun checkAdminPrivilege(uid: String): Boolean {
        if (isCurrentUserAdmin()) return true
        return try {
            val snap = db.collection("admins").document(uid).get().await()
            snap.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    private fun <T> Flow<T>.logFirestoreErrors(
        uid: String,
        operationType: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: (error as? Exception)
        if (root != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(root, operationType, path)
        }
        throw error
    }

    // --- ACCOUNT BOOTSTRAP & PROFILE ---

    suspend fun ensureCurrentUserProfile(): Result<UserProfile> {
        var path = "users"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Not signed in.")
            val uid = user.uid
            val userRef = db.collection("users").document(uid)
            path = userRef.path
            val snapshot = userRef.get().await()

            val email = user.email
            val privateRef = userRef.collection("private").document("info")
            val privatePayload = mutableMapOf<String, Any?>(
                "uid" to uid,
                "email" to email?.take(200),
                "emailVerified" to user.isEmailVerified,
                "blockedUserIds" to emptyList<String>(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            val existingPrivate = try { privateRef.get().await() } catch (_: Exception) { null }
            if (existingPrivate == null || !existingPrivate.exists()) {
                privateRef.set(privatePayload).await()
            } else {
                val updatePrivate = mutableMapOf<String, Any?>(
                    "email" to email?.take(200),
                    "emailVerified" to user.isEmailVerified,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                privateRef.update(updatePrivate).await()
            }

            val earlyRef = db.collection("settings").document("early_verified")
            if (snapshot.exists()) {
                val profile = snapshot.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserProfile(id = uid, uid = uid)
                if (!profile.verified) {
                    val claimed = try {
                        db.runTransaction { tx ->
                            val earlySnap = tx.get(earlyRef)
                            val existingIds = if (earlySnap.exists()) {
                                @Suppress("UNCHECKED_CAST")
                                (earlySnap.get("verifiedUserIds") as? List<String>).orEmpty()
                            } else emptyList()
                            if (uid in existingIds) {
                                tx.update(
                                    userRef,
                                    mapOf("verified" to true, "updatedAt" to FieldValue.serverTimestamp())
                                )
                                true
                            } else if (existingIds.size < 5) {
                                val nextIds = existingIds + uid
                                if (earlySnap.exists()) {
                                    tx.update(
                                        earlyRef,
                                        mapOf(
                                            "verifiedUserIds" to nextIds,
                                            "updatedAt" to FieldValue.serverTimestamp()
                                        )
                                    )
                                } else {
                                    tx.set(
                                        earlyRef,
                                        mapOf(
                                            "verifiedUserIds" to nextIds,
                                            "updatedAt" to FieldValue.serverTimestamp()
                                        )
                                    )
                                }
                                tx.update(
                                    userRef,
                                    mapOf("verified" to true, "updatedAt" to FieldValue.serverTimestamp())
                                )
                                true
                            } else {
                                false
                            }
                        }.await()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        false
                    }
                    Result.success(if (claimed) profile.copy(verified = true) else profile)
                } else {
                    Result.success(profile)
                }
            } else {
                val baseName = (user.displayName?.takeIf { it.isNotBlank() } ?: "Creator")
                    .take(50)
                val sanitizedHandle = baseName.lowercase(Locale.US)
                    .replace(Regex("[^a-z0-9_]"), "_")
                    .trim('_')
                    .ifBlank { "creator" }
                    .take(20)
                val username = "${sanitizedHandle}_${uid.take(5).lowercase(Locale.US)}"
                    .take(30)
                    .padEnd(3, 'x')
                val avatarChoice = listOf("neon", "culinary", "skate")[Math.abs(uid.hashCode()) % 3]
                val grantedVerified = db.runTransaction { tx ->
                    val earlySnap = tx.get(earlyRef)
                    val existingIds = if (earlySnap.exists()) {
                        @Suppress("UNCHECKED_CAST")
                        (earlySnap.get("verifiedUserIds") as? List<String>).orEmpty()
                    } else emptyList()
                    val qualifies = uid in existingIds || existingIds.size < 5
                    if (qualifies && uid !in existingIds) {
                        val nextIds = existingIds + uid
                        if (earlySnap.exists()) {
                            tx.update(
                                earlyRef,
                                mapOf(
                                    "verifiedUserIds" to nextIds,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        } else {
                            tx.set(
                                earlyRef,
                                mapOf(
                                    "verifiedUserIds" to nextIds,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                    val payload = mutableMapOf<String, Any?>(
                        "uid" to uid,
                        "username" to username,
                        "displayName" to baseName,
                        "bio" to if (qualifies) "Founding verified creator on Hik Hot" else "Sharing moments on Hik Hot",
                        "avatarKey" to avatarChoice,
                        "photoUrl" to user.photoUrl?.toString()?.take(500),
                        "verified" to qualifies,
                        "suspended" to false,
                        "sensitiveContentPref" to "blur",
                        "followersCount" to 0L,
                        "followingCount" to 0L,
                        "likesCount" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null } as Map<String, Any>
                    tx.set(userRef, payload)
                    qualifies
                }.await()
                val fresh = userRef.get().await().toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserProfile(
                    id = uid,
                    uid = uid,
                    username = username,
                    displayName = baseName,
                    bio = if (grantedVerified) "Founding verified creator on Hik Hot" else "Sharing moments on Hik Hot",
                    avatarKey = avatarChoice,
                    verified = grantedVerified
                )
                Result.success(fresh)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeEarlyVerifiedIds(): Flow<List<String>> = flow {
        val currentUid = requireUserId()
        emitAll(
            db.collection("settings").document("early_verified")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(EarlyVerifiedRegistry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.verifiedUserIds.orEmpty()
                    } else emptyList()
                }
                .logFirestoreErrors(currentUid, OperationType.GET, "settings/early_verified")
        )
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        val currentUid = requireUserId()
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logFirestoreErrors(currentUid, OperationType.GET, "users/$uid")
        )
    }

    fun observePrivateInfo(uid: String): Flow<UserPrivateInfo?> = flow {
        val currentUid = requireUserId()
        emitAll(
            db.collection("users").document(uid).collection("private").document("info")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserPrivateInfo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logFirestoreErrors(currentUid, OperationType.GET, "users/$uid/private/info")
        )
    }

    fun observePublicCreators(isAdminView: Boolean = false): Flow<List<UserProfile>> = flow {
        val currentUid = requireUserId()
        val query = if (isAdminView) {
            db.collection("users")
        } else {
            db.collection("users").whereEqualTo("suspended", false)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.followersCount }
                }
                .logFirestoreErrors(currentUid, OperationType.LIST, "users")
        )
    }

    suspend fun updateProfile(
        displayName: String,
        username: String,
        bio: String,
        avatarKey: String,
        sensitivePref: String
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val cleanDisplay = displayName.trim().take(50)
            val cleanUser = username.trim().lowercase(Locale.US)
                .replace(Regex("[^a-z0-9_.]"), "")
                .take(30)
            val cleanBio = bio.trim().take(200)
            require(cleanDisplay.isNotBlank()) { "Display name cannot be empty." }
            require(cleanUser.length >= 3) { "Username must be at least 3 characters." }
            require(sensitivePref in listOf("blur", "show", "hide")) { "Invalid content preference." }
            val ref = db.collection("users").document(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "displayName" to cleanDisplay,
                    "username" to cleanUser,
                    "bio" to cleanBio,
                    "avatarKey" to avatarKey.take(120),
                    "sensitiveContentPref" to sensitivePref,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun blockUser(targetUid: String, currentBlocked: List<String>): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            require(targetUid.isNotBlank() && targetUid != uid) { "Cannot block yourself." }
            val updated = (currentBlocked + targetUid).distinct().take(100)
            val ref = db.collection("users").document(uid).collection("private").document("info")
            path = ref.path
            ref.update(
                mapOf(
                    "blockedUserIds" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- VIDEOS ---

    fun observePublicVideos(): Flow<List<VideoPost>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("videos")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snap ->
                    snap.toObjects(VideoPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "videos")
        )
    }

    fun observeMyVideos(uid: String): Flow<List<VideoPost>> = flow {
        val currentUid = requireUserId()
        emitAll(
            db.collection("videos")
                .whereEqualTo("creatorId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(VideoPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(currentUid, OperationType.LIST, "videos")
        )
    }

    fun observeAllVideosForAdmin(): Flow<List<VideoPost>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("videos")
                .snapshots()
                .map { snap ->
                    snap.toObjects(VideoPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "videos")
        )
    }

    suspend fun publishVideo(
        profile: UserProfile,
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
        settings: PlatformSettings
    ): Result<String> {
        var path = "videos"
        return try {
            val uid = requireUserId()
            // Client-side rate limit check
            val nowMs = System.currentTimeMillis()
            val oneHourAgo = nowMs - 3_600_000L
            uploadTimestampsMs.removeAll { it < oneHourAgo }
            if (uploadTimestampsMs.size >= settings.rateLimitPerHour) {
                throw IllegalStateException("Upload rate limit reached (${settings.rateLimitPerHour}/hr). Please wait before uploading again.")
            }

            // Format & server capacity checks
            val cleanCaption = caption.trim()
            require(cleanCaption.isNotEmpty() && cleanCaption.length <= 300) { "Caption must be 1–300 characters." }
            require(mimeType in listOf("video/mp4", "video/webm", "video/quicktime")) {
                "Unsupported file format. Choose MP4, WebM, or MOV."
            }
            require(durationSec in 1..settings.maxDurationSec) {
                "Video exceeds max duration limit (${settings.maxDurationSec}s)."
            }
            require(fileSizeMb in 0.0..settings.maxFileSizeMb.toDouble()) {
                "Video exceeds max file size limit (${settings.maxFileSizeMb} MB)."
            }
            require(visibility in listOf("public", "private")) { "Invalid visibility option." }

            // Basic input sanitization against XSS / injection tags
            val safeCaption = cleanCaption.replace(Regex("[<>]"), "")
            val tags = hashtagsRaw.split(",", " ", "#")
                .map { it.trim().lowercase(Locale.US).replace(Regex("[^a-z0-9_]"), "") }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(10)

            val docRef = db.collection("videos").document()
            path = docRef.path
            val safeVideoUrl = videoUrl?.takeIf {
                it.startsWith("https://") || it.startsWith("content://")
            }?.take(1000)

            val payload = mutableMapOf<String, Any?>(
                "creatorId" to uid,
                "creatorUsername" to profile.username.ifBlank { "creator" }.take(40),
                "creatorDisplayName" to profile.displayName.ifBlank { "Creator" }.take(60),
                "creatorAvatarKey" to profile.avatarKey.ifBlank { "neon" }.take(120),
                "creatorPhotoUrl" to profile.photoUrl?.take(500),
                "creatorVerified" to profile.verified,
                "caption" to safeCaption,
                "hashtags" to tags,
                "category" to category.ifBlank { "Entertainment" }.take(40),
                "visibility" to visibility,
                "mimeType" to mimeType,
                "videoUrl" to safeVideoUrl,
                "posterKey" to posterKey.ifBlank { "neon" }.take(120),
                "audioTitle" to audioTitle.trim().ifBlank { "Original Sound - Hik Hot" }.take(120),
                "durationSec" to durationSec.coerceIn(1L, 600L),
                "fileSizeMb" to fileSizeMb.coerceIn(0.0, 500.0),
                "sensitive" to sensitive,
                "status" to "active",
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "sharesCount" to 0L,
                "viewsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            uploadTimestampsMs.add(nowMs)
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateVideoVisibility(videoId: String, visibility: String): Result<Unit> {
        var path = "videos/$videoId"
        return try {
            requireUserId()
            require(visibility in listOf("public", "private")) { "Invalid visibility." }
            val ref = db.collection("videos").document(videoId)
            path = ref.path
            ref.update(
                mapOf(
                    "visibility" to visibility,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteVideo(videoId: String): Result<Unit> {
        var path = "videos/$videoId"
        return try {
            requireUserId()
            val ref = db.collection("videos").document(videoId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun submitAppeal(video: VideoPost, reason: String): Result<Unit> {
        var path = "videos/${video.id}"
        return try {
            val uid = requireUserId()
            val cleanReason = reason.trim().take(350)
            require(cleanReason.length >= 5) { "Please explain why this decision should be reviewed." }
            val videoRef = db.collection("videos").document(video.id)
            path = videoRef.path
            videoRef.update(
                mapOf(
                    "status" to "appealed",
                    "moderationNote" to "Appeal submitted: $cleanReason".take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val recordRef = db.collection("moderation_records").document()
            recordRef.set(
                mapOf(
                    "actorId" to uid,
                    "actorRole" to "creator",
                    "targetUserId" to uid,
                    "targetVideoId" to video.id,
                    "actionType" to "appeal_submitted",
                    "reason" to cleanReason,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- LIKES & SHARES ---

    suspend fun isVideoLiked(videoId: String): Boolean {
        val uid = auth.currentUser?.uid ?: return false
        return try {
            db.collection("videos").document(videoId)
                .collection("likes").document(uid).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    suspend fun toggleLike(video: VideoPost, actorName: String, currentlyLiked: Boolean): Result<Boolean> {
        if (video.showcaseOnly) return Result.success(!currentlyLiked)
        var path = "videos/${video.id}/likes"
        return try {
            val uid = requireUserId()
            val videoRef = db.collection("videos").document(video.id)
            val likeRef = videoRef.collection("likes").document(uid)
            path = likeRef.path
            if (currentlyLiked) {
                likeRef.delete().await()
                if (video.visibility == "public" && video.likesCount > 0) {
                    videoRef.update(
                        mapOf(
                            "likesCount" to FieldValue.increment(-1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                Result.success(false)
            } else {
                likeRef.set(
                    mapOf(
                        "userId" to uid,
                        "videoId" to video.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                if (video.visibility == "public") {
                    videoRef.update(
                        mapOf(
                            "likesCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                if (video.creatorId != uid && !video.creatorId.startsWith("hikhot_editorial")) {
                    sendNotification(
                        recipientId = video.creatorId,
                        actorId = uid,
                        actorName = actorName,
                        type = "like",
                        message = "$actorName liked your video.",
                        videoId = video.id
                    )
                }
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementShare(video: VideoPost): Result<Unit> {
        if (video.showcaseOnly || video.visibility != "public") return Result.success(Unit)
        val path = "videos/${video.id}"
        return try {
            requireUserId()
            db.collection("videos").document(video.id).update(
                mapOf(
                    "sharesCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- COMMENTS ---

    fun observeComments(video: VideoPost): Flow<List<VideoComment>> = flow {
        val uid = requireUserId()
        val rootCollection = if (video.showcaseOnly) "showcase_comments" else "videos"
        val query = if (video.showcaseOnly || video.visibility == "public") {
            db.collection(rootCollection).document(video.id)
                .collection("comments")
                .whereEqualTo("videoVisibility", "public")
        } else {
            db.collection(rootCollection).document(video.id)
                .collection("comments")
                .whereEqualTo("videoCreatorId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(VideoComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "$rootCollection/${video.id}/comments")
        )
    }

    suspend fun addComment(video: VideoPost, profile: UserProfile, text: String): Result<Unit> {
        val rootCollection = if (video.showcaseOnly) "showcase_comments" else "videos"
        var path = "$rootCollection/${video.id}/comments"
        return try {
            val uid = requireUserId()
            val clean = text.trim().replace(Regex("[<>]"), "").take(400)
            require(clean.isNotEmpty()) { "Comment cannot be empty." }
            val videoRef = db.collection(rootCollection).document(video.id)
            val commentRef = videoRef.collection("comments").document()
            path = commentRef.path
            val visibilityVal = if (video.showcaseOnly) "public" else video.visibility
            commentRef.set(
                mapOf(
                    "videoId" to video.id,
                    "videoVisibility" to visibilityVal,
                    "videoCreatorId" to video.creatorId,
                    "authorId" to uid,
                    "authorUsername" to profile.username.ifBlank { "user" }.take(40),
                    "authorDisplayName" to profile.displayName.ifBlank { "Creator" }.take(60),
                    "authorAvatarKey" to profile.avatarKey.ifBlank { "neon" }.take(120),
                    "authorVerified" to profile.verified,
                    "text" to clean,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (!video.showcaseOnly && video.visibility == "public") {
                db.collection("videos").document(video.id).update(
                    mapOf(
                        "commentsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            if (video.creatorId != uid && !video.creatorId.startsWith("hikhot_editorial")) {
                sendNotification(
                    recipientId = video.creatorId,
                    actorId = uid,
                    actorName = profile.displayName.ifBlank { profile.username },
                    type = "comment",
                    message = "commented: \"${clean.take(80)}\"",
                    videoId = video.id
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteComment(video: VideoPost, commentId: String): Result<Unit> {
        val rootCollection = if (video.showcaseOnly) "showcase_comments" else "videos"
        val path = "$rootCollection/${video.id}/comments/$commentId"
        return try {
            requireUserId()
            db.collection(rootCollection).document(video.id)
                .collection("comments").document(commentId).delete().await()
            if (!video.showcaseOnly && video.visibility == "public") {
                db.collection("videos").document(video.id).update(
                    mapOf(
                        "commentsCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- FOLLOW / UNFOLLOW ---

    fun observeFollowingIds(uid: String): Flow<Set<String>> = flow {
        val currentUid = requireUserId()
        emitAll(
            db.collection("users").document(uid).collection("following")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .logFirestoreErrors(currentUid, OperationType.LIST, "users/$uid/following")
        )
    }

    suspend fun toggleFollow(
        targetUserId: String,
        actorProfile: UserProfile,
        currentlyFollowing: Boolean
    ): Result<Boolean> {
        if (targetUserId.startsWith("hikhot_editorial")) {
            return Result.success(!currentlyFollowing)
        }
        var path = "users/$targetUserId/followers"
        return try {
            val uid = requireUserId()
            require(targetUserId != uid) { "You cannot follow yourself." }
            val targetFollowerRef = db.collection("users").document(targetUserId)
                .collection("followers").document(uid)
            val myFollowingRef = db.collection("users").document(uid)
                .collection("following").document(targetUserId)
            path = targetFollowerRef.path
            if (currentlyFollowing) {
                targetFollowerRef.delete().await()
                myFollowingRef.delete().await()
                db.collection("users").document(targetUserId).update(
                    mapOf(
                        "followersCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                db.collection("users").document(uid).update(
                    mapOf(
                        "followingCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(false)
            } else {
                val edge = mapOf(
                    "followerId" to uid,
                    "targetUserId" to targetUserId,
                    "actorUsername" to actorProfile.username.ifBlank { "creator" }.take(40),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                targetFollowerRef.set(edge).await()
                myFollowingRef.set(edge).await()
                db.collection("users").document(targetUserId).update(
                    mapOf(
                        "followersCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                db.collection("users").document(uid).update(
                    mapOf(
                        "followingCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                sendNotification(
                    recipientId = targetUserId,
                    actorId = uid,
                    actorName = actorProfile.displayName.ifBlank { actorProfile.username },
                    type = "follow",
                    message = "started following you.",
                    videoId = null
                )
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- NOTIFICATIONS ---

    fun observeNotifications(uid: String): Flow<List<NotificationItem>> = flow {
        val currentUid = requireUserId()
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(NotificationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(currentUid, OperationType.LIST, "users/$uid/notifications")
        )
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val path = "users/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid)
                .collection("notifications").document(notificationId)
                .update("read", true)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun sendNotification(
        recipientId: String,
        actorId: String,
        actorName: String,
        type: String,
        message: String,
        videoId: String?
    ) {
        try {
            val ref = db.collection("users").document(recipientId)
                .collection("notifications").document()
            val payload = mutableMapOf<String, Any?>(
                "recipientId" to recipientId,
                "actorId" to actorId,
                "actorName" to actorName.take(60),
                "type" to type,
                "message" to message.take(240),
                "videoId" to videoId?.take(128),
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            ref.set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$recipientId/notifications")
        }
    }

    // --- REPORTS & MODERATION ---

    suspend fun submitReport(
        targetType: String,
        targetId: String,
        targetCreatorId: String?,
        reason: String,
        details: String
    ): Result<Unit> {
        var path = "reports"
        return try {
            val uid = requireUserId()
            val cleanDetails = details.trim().replace(Regex("[<>]"), "").take(500)
            val ref = db.collection("reports").document()
            path = ref.path
            val payload = mutableMapOf<String, Any?>(
                "reporterId" to uid,
                "targetType" to targetType,
                "targetId" to targetId.take(128),
                "targetCreatorId" to targetCreatorId?.take(128),
                "reason" to reason,
                "details" to cleanDetails,
                "status" to "pending",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeReports(uid: String, isAdminView: Boolean): Flow<List<ContentReport>> = flow {
        val currentUid = requireUserId()
        val query = if (isAdminView) {
            db.collection("reports")
        } else {
            db.collection("reports").whereEqualTo("reporterId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(ContentReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(currentUid, OperationType.LIST, "reports")
        )
    }

    fun observeModerationRecords(uid: String, isAdminView: Boolean): Flow<List<ModerationRecord>> = flow {
        val currentUid = requireUserId()
        val query = if (isAdminView) {
            db.collection("moderation_records")
        } else {
            db.collection("moderation_records").whereEqualTo("targetUserId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(ModerationRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(currentUid, OperationType.LIST, "moderation_records")
        )
    }

    // --- PLATFORM SETTINGS ---

    fun observePlatformSettings(): Flow<PlatformSettings> = flow {
        val currentUid = requireUserId()
        emitAll(
            db.collection("settings").document("platform")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(PlatformSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: PlatformSettings()
                    } else {
                        PlatformSettings()
                    }
                }
                .logFirestoreErrors(currentUid, OperationType.GET, "settings/platform")
        )
    }

    // --- ADMIN ACTIONS ---

    suspend fun adminResolveReport(
        report: ContentReport,
        newStatus: String,
        resolutionNote: String,
        videoActionStatus: String?
    ): Result<Unit> {
        var path = "reports/${report.id}"
        return try {
            val adminUid = requireUserId()
            val cleanNote = resolutionNote.trim().take(300).ifBlank { "Reviewed by moderation team." }
            db.collection("reports").document(report.id).update(
                mapOf(
                    "status" to newStatus,
                    "resolutionNote" to cleanNote,
                    "reviewedBy" to adminUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            var actionType = "report_dismissed"
            if (report.targetType == "video" && videoActionStatus != null && !report.targetId.startsWith("showcase_")) {
                val vidRef = db.collection("videos").document(report.targetId)
                path = vidRef.path
                vidRef.update(
                    mapOf(
                        "status" to videoActionStatus,
                        "moderationNote" to cleanNote,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                actionType = when (videoActionStatus) {
                    "removed" -> "video_removed"
                    "hidden" -> "video_hidden"
                    else -> "video_restored"
                }
            }

            val targetUser = report.targetCreatorId ?: adminUid
            db.collection("moderation_records").document().set(
                mutableMapOf<String, Any?>(
                    "actorId" to adminUid,
                    "actorRole" to "admin",
                    "targetUserId" to targetUser,
                    "targetVideoId" to report.targetId.takeIf { report.targetType == "video" },
                    "actionType" to actionType,
                    "reason" to cleanNote,
                    "createdAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
            ).await()

            if (!targetUser.startsWith("hikhot_editorial") && targetUser != adminUid) {
                sendNotification(
                    recipientId = targetUser,
                    actorId = adminUid,
                    actorName = "Hik Hot Moderation",
                    type = "moderation",
                    message = "Update on content review: $cleanNote",
                    videoId = report.targetId.takeIf { report.targetType == "video" }
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSetUserSuspended(targetUid: String, suspend: Boolean, reason: String): Result<Unit> {
        val path = "users/$targetUid"
        return try {
            val adminUid = requireUserId()
            db.collection("users").document(targetUid).update(
                mapOf(
                    "suspended" to suspend,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("moderation_records").document().set(
                mapOf(
                    "actorId" to adminUid,
                    "actorRole" to "admin",
                    "targetUserId" to targetUid,
                    "actionType" to if (suspend) "user_suspended" else "user_reinstated",
                    "reason" to reason.trim().ifBlank { if (suspend) "Policy violation" else "Reinstated by admin" }.take(350),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSetUserVerified(targetUid: String, verified: Boolean): Result<Unit> {
        val path = "users/$targetUid"
        return try {
            requireUserId()
            db.collection("users").document(targetUid).update(
                mapOf(
                    "verified" to verified,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSetVideoStatus(video: VideoPost, status: String, note: String): Result<Unit> {
        val path = "videos/${video.id}"
        return try {
            val adminUid = requireUserId()
            val cleanNote = note.trim().ifBlank { "Status set to $status by admin." }.take(300)
            db.collection("videos").document(video.id).update(
                mapOf(
                    "status" to status,
                    "moderationNote" to cleanNote,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("moderation_records").document().set(
                mapOf(
                    "actorId" to adminUid,
                    "actorRole" to "admin",
                    "targetUserId" to video.creatorId,
                    "targetVideoId" to video.id,
                    "actionType" to when (status) {
                        "removed" -> "video_removed"
                        "hidden" -> "video_hidden"
                        else -> "video_restored"
                    },
                    "reason" to cleanNote,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateSettings(
        maxFileSizeMb: Long,
        maxDurationSec: Long,
        rateLimitPerHour: Long,
        requireReviewForSensitive: Boolean
    ): Result<Unit> {
        val path = "settings/platform"
        return try {
            val adminUid = requireUserId()
            require(maxFileSizeMb in 10..500) { "Max file size must be 10–500 MB." }
            require(maxDurationSec in 15..600) { "Max duration must be 15–600 seconds." }
            require(rateLimitPerHour in 1..200) { "Rate limit must be 1–200 uploads/hr." }
            db.collection("settings").document("platform").set(
                mapOf(
                    "maxFileSizeMb" to maxFileSizeMb,
                    "maxDurationSec" to maxDurationSec,
                    "allowedFormats" to listOf("mp4", "webm", "mov"),
                    "rateLimitPerHour" to rateLimitPerHour,
                    "requireReviewForSensitive" to requireReviewForSensitive,
                    "updatedBy" to adminUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("moderation_records").document().set(
                mapOf(
                    "actorId" to adminUid,
                    "actorRole" to "admin",
                    "targetUserId" to adminUid,
                    "actionType" to "settings_updated",
                    "reason" to "Updated limits: ${maxFileSizeMb}MB, ${maxDurationSec}s, ${rateLimitPerHour}/hr",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
