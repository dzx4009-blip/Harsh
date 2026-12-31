package com.example.data

import android.content.Context
import android.os.Build
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

private const val ID_PATTERN = "^[a-zA-Z0-9_\\-]+$"
private val ID_REGEX = Regex(ID_PATTERN)
private val PACKAGE_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")
private val HEX_COLOR_REGEX = Regex("^#[0-9A-Fa-f]{6}$")

data class AppFormInput(
    val existingId: String? = null,
    val name: String,
    val packageName: String,
    val category: String,
    val developer: String,
    val versionName: String,
    val versionCode: Long,
    val sizeMb: Double,
    val downloadUrl: String,
    val iconUrl: String,
    val accentColorHex: String,
    val description: String,
    val changelog: String,
    val published: Boolean,
    val featured: Boolean
)

class AppHubRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun requireCurrentUser(): FirebaseUser =
        auth.currentUser
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun safeId(prefix: String): String {
        val raw = "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        return raw.take(64)
    }

    private fun <T> Flow<T>.logFirestoreErrors(op: OperationType, path: String, expectedUid: String?): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && expectedUid != null && auth.currentUser?.uid == expectedUid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- USER PROFILE & ADMIN CHECK ---

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            val safeName = (user.displayName?.trim().takeUnless { it.isNullOrBlank() } ?: "AppHub User").take(80)
            val safeEmail = (user.email?.trim().takeUnless { it.isNullOrBlank() } ?: "unknown@apphub.app").take(200)
            val safePhoto = user.photoUrl?.toString()?.takeIf { it.startsWith("https://") && it.length <= 500 }

            if (!snap.exists()) {
                val isBootstrappedAdmin = user.isEmailVerified && user.email == BOOTSTRAPPED_ADMIN_EMAIL
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "role" to if (isBootstrappedAdmin) "admin" else "user",
                    "blocked" to false,
                    "installsTotal" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "lastSeenAt" to FieldValue.serverTimestamp()
                )
                if (safePhoto != null) payload["photoUrl"] = safePhoto
                docRef.set(payload).await()
            } else {
                val updateMap = mutableMapOf<String, Any>(
                    "displayName" to safeName,
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "lastSeenAt" to FieldValue.serverTimestamp()
                )
                if (safePhoto != null) updateMap["photoUrl"] = safePhoto
                docRef.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeOwnProfile(uid: String): Flow<UserProfile?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logFirestoreErrors(OperationType.GET, "users/$uid", uid)

    fun observeIsDelegatedAdmin(uid: String): Flow<Boolean> =
        db.collection("admins").document(uid)
            .snapshots()
            .map { it.exists() }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(false)
            }

    // --- STORE CONFIG ---

    fun observeStoreConfig(uid: String? = null): Flow<StoreConfig> =
        db.collection("config").document(STORE_CONFIG_DOC_ID)
            .snapshots()
            .map { snap ->
                snap.toObject(StoreConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: StoreConfig()
            }
            .logFirestoreErrors(OperationType.GET, "config/$STORE_CONFIG_DOC_ID", uid)

    suspend fun saveStoreConfig(
        storeName: String,
        tagline: String,
        supportEmail: String,
        maintenanceMode: Boolean,
        allowReviews: Boolean,
        allowDownloads: Boolean,
        telegramUrl: String = "",
        websiteUrl: String = "",
        youtubeUrl: String = "",
        instagramUrl: String = ""
    ): Result<Unit> {
        val path = "config/$STORE_CONFIG_DOC_ID"
        return try {
            val uid = requireUserId()
            val cleanName = storeName.trim()
            val cleanTagline = tagline.trim()
            val cleanEmail = supportEmail.trim()
            val cleanTelegram = telegramUrl.trim()
            val cleanWebsite = websiteUrl.trim()
            val cleanYoutube = youtubeUrl.trim()
            val cleanInstagram = instagramUrl.trim()
            require(cleanName.length in 2..60) { "Store name must be 2–60 characters." }
            require(cleanTagline.length in 2..140) { "Tagline must be 2–140 characters." }
            require(cleanEmail.length in 3..200) { "Support email must be 3–200 characters." }
            listOf(
                "Telegram URL" to cleanTelegram,
                "Website URL" to cleanWebsite,
                "YouTube URL" to cleanYoutube,
                "Instagram URL" to cleanInstagram
            ).forEach { (label, url) ->
                require(url.isEmpty() || (url.startsWith("https://") && url.length in 8..500)) {
                    "$label must be empty or start with https://"
                }
            }

            val payload = mapOf(
                "storeName" to cleanName,
                "tagline" to cleanTagline,
                "supportEmail" to cleanEmail,
                "maintenanceMode" to maintenanceMode,
                "allowReviews" to allowReviews,
                "allowDownloads" to allowDownloads,
                "telegramUrl" to cleanTelegram,
                "websiteUrl" to cleanWebsite,
                "youtubeUrl" to cleanYoutube,
                "instagramUrl" to cleanInstagram,
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("config").document(STORE_CONFIG_DOC_ID).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- APPS CATALOG ---

    fun observePublishedApps(uid: String? = null): Flow<List<AppListing>> =
        db.collection("apps")
            .whereEqualTo("published", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(AppListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareByDescending<AppListing> { it.featured }.thenByDescending { it.installCount })
            }
            .logFirestoreErrors(OperationType.LIST, "apps", uid)

    fun observeAllAppsForAdmin(uid: String): Flow<List<AppListing>> =
        db.collection("apps")
            .snapshots()
            .map { snap ->
                snap.toObjects(AppListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(OperationType.LIST, "apps", uid)

    suspend fun upsertApp(input: AppFormInput): Result<String> {
        val docId = input.existingId?.takeIf { it.isNotBlank() } ?: safeId("app")
        val path = "apps/$docId"
        return try {
            val uid = requireUserId()
            require(ID_REGEX.matches(docId)) { "Invalid app ID format." }
            val name = input.name.trim()
            val pkg = input.packageName.trim()
            val dev = input.developer.trim()
            val verName = input.versionName.trim()
            val dlUrl = input.downloadUrl.trim()
            val iconUrl = input.iconUrl.trim()
            val accent = input.accentColorHex.trim().uppercase()
            val desc = input.description.trim()
            val changelog = input.changelog.trim()

            require(name.length in 2..60) { "App name must be 2–60 characters." }
            require(PACKAGE_REGEX.matches(pkg) && pkg.length <= 140) {
                "Package name must look like com.company.app"
            }
            require(input.category in APP_CATEGORIES) { "Select a valid category." }
            require(dev.length in 2..80) { "Developer name must be 2–80 characters." }
            require(verName.length in 1..30) { "Version name is required (max 30 chars)." }
            require(input.versionCode in 1..10_000_000L) { "Version code must be >= 1." }
            require(input.sizeMb in 0.1..5000.0) { "Size must be between 0.1 and 5000 MB." }
            require(dlUrl.startsWith("https://") && dlUrl.length in 8..500) {
                "Download URL must start with https://"
            }
            require(iconUrl.isEmpty() || (iconUrl.startsWith("https://") && iconUrl.length in 8..500)) {
                "Icon URL must be empty or start with https://"
            }
            require(HEX_COLOR_REGEX.matches(accent)) { "Accent color must be a hex like #4F46E5." }
            require(desc.length in 5..2000) { "Description must be 5–2000 characters." }
            require(changelog.length <= 1000) { "Changelog max 1000 characters." }

            val docRef = db.collection("apps").document(docId)
            if (input.existingId.isNullOrBlank()) {
                val payload = mutableMapOf<String, Any>(
                    "name" to name,
                    "packageName" to pkg,
                    "category" to input.category,
                    "developer" to dev,
                    "versionName" to verName,
                    "versionCode" to input.versionCode,
                    "sizeMb" to input.sizeMb,
                    "downloadUrl" to dlUrl,
                    "accentColorHex" to accent,
                    "description" to desc,
                    "published" to input.published,
                    "featured" to input.featured,
                    "installCount" to 0L,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (iconUrl.isNotEmpty()) payload["iconUrl"] = iconUrl
                if (changelog.isNotEmpty()) payload["changelog"] = changelog
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "name" to name,
                    "packageName" to pkg,
                    "category" to input.category,
                    "developer" to dev,
                    "versionName" to verName,
                    "versionCode" to input.versionCode,
                    "sizeMb" to input.sizeMb,
                    "downloadUrl" to dlUrl,
                    "iconUrl" to iconUrl,
                    "accentColorHex" to accent,
                    "description" to desc,
                    "changelog" to changelog,
                    "published" to input.published,
                    "featured" to input.featured,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleAppPublished(appId: String, published: Boolean): Result<Unit> {
        val path = "apps/$appId"
        return try {
            requireUserId()
            db.collection("apps").document(appId).update(
                mapOf(
                    "published" to published,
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

    suspend fun toggleAppFeatured(appId: String, featured: Boolean): Result<Unit> {
        val path = "apps/$appId"
        return try {
            requireUserId()
            db.collection("apps").document(appId).update(
                mapOf(
                    "featured" to featured,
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

    suspend fun deleteApp(appId: String): Result<Unit> {
        val path = "apps/$appId"
        return try {
            requireUserId()
            db.collection("apps").document(appId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- USER INSTALL & BOOKMARK ACTIONS ---

    fun observeInstalledApps(uid: String): Flow<List<InstalledAppRecord>> =
        db.collection("users").document(uid).collection("installed_apps")
            .snapshots()
            .map { snap ->
                snap.toObjects(InstalledAppRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.installedAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(OperationType.LIST, "users/$uid/installed_apps", uid)

    fun observeSavedApps(uid: String): Flow<List<SavedAppRecord>> =
        db.collection("users").document(uid).collection("saved_apps")
            .snapshots()
            .map { snap ->
                snap.toObjects(SavedAppRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.savedAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(OperationType.LIST, "users/$uid/saved_apps", uid)

    suspend fun recordAppInstall(app: AppListing): Result<Unit> {
        val user = try {
            requireCurrentUser()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val uid = user.uid
        val path = "apps/${app.id}"
        return try {
            require(app.id.isNotBlank() && ID_REGEX.matches(app.id)) { "Invalid app ID" }
            val userDisplay = (user.displayName?.trim().takeUnless { it.isNullOrBlank() } ?: "User").take(80)
            val deviceModel = ("${Build.MANUFACTURER} ${Build.MODEL}").trim().take(80).ifEmpty { "Android Device" }
            val installId = safeId("inst")

            // Atomic increment of app install count + install log + user installed record
            db.runBatch { batch ->
                val appRef = db.collection("apps").document(app.id)
                batch.update(
                    appRef,
                    mapOf(
                        "installCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val installedRef = db.collection("users").document(uid)
                    .collection("installed_apps").document(app.id)
                batch.set(
                    installedRef,
                    mapOf(
                        "appId" to app.id,
                        "appName" to app.name.take(60),
                        "packageName" to app.packageName.take(140),
                        "versionName" to app.versionName.take(30),
                        "accentColorHex" to app.accentColorHex,
                        "installedAt" to FieldValue.serverTimestamp()
                    )
                )

                val eventRef = db.collection("installs").document(installId)
                batch.set(
                    eventRef,
                    mapOf(
                        "appId" to app.id,
                        "appName" to app.name.take(60),
                        "packageName" to app.packageName.take(140),
                        "versionName" to app.versionName.take(30),
                        "userId" to uid,
                        "userDisplayName" to userDisplay,
                        "deviceModel" to deviceModel,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                val userRef = db.collection("users").document(uid)
                batch.update(
                    userRef,
                    mapOf(
                        "installsTotal" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                        "lastSeenAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeInstalledRecord(appId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid)
                .collection("installed_apps").document(appId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid}/installed_apps/$appId")
            Result.failure(e)
        }
    }

    suspend fun toggleSavedApp(appId: String, currentlySaved: Boolean): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(ID_REGEX.matches(appId)) { "Invalid app ID" }
            val docRef = db.collection("users").document(uid).collection("saved_apps").document(appId)
            if (currentlySaved) {
                docRef.delete().await()
            } else {
                docRef.set(
                    mapOf(
                        "appId" to appId,
                        "savedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/saved_apps/$appId")
            Result.failure(e)
        }
    }

    // --- REVIEWS ---

    fun observePublicReviews(uid: String? = null): Flow<List<AppReview>> =
        db.collection("reviews")
            .whereEqualTo("hidden", false)
            .snapshots()
            .map { snap ->
                snap.toObjects(AppReview::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(OperationType.LIST, "reviews", uid)

    fun observeAllReviewsForAdmin(uid: String): Flow<List<AppReview>> =
        db.collection("reviews")
            .snapshots()
            .map { snap ->
                snap.toObjects(AppReview::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(OperationType.LIST, "reviews", uid)

    suspend fun submitReview(app: AppListing, rating: Int, comment: String): Result<Unit> {
        return try {
            val user = requireCurrentUser()
            val uid = user.uid
            val cleanComment = comment.trim()
            require(rating in 1..5) { "Rating must be between 1 and 5 stars." }
            require(cleanComment.length in 1..1000) { "Review comment must be 1–1000 characters." }

            val reviewId = "${app.id}_$uid"
            val docRef = db.collection("reviews").document(reviewId)
            val snap = docRef.get().await()
            val authorName = (user.displayName?.trim().takeUnless { it.isNullOrBlank() } ?: "User").take(80)

            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "appId" to app.id,
                        "appName" to app.name.take(60),
                        "userId" to uid,
                        "authorName" to authorName,
                        "rating" to rating.toLong(),
                        "comment" to cleanComment,
                        "hidden" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "rating" to rating.toLong(),
                        "comment" to cleanComment,
                        "authorName" to authorName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "reviews/${app.id}_${auth.currentUser?.uid}")
            Result.failure(e)
        }
    }

    suspend fun setReviewHidden(reviewId: String, hidden: Boolean): Result<Unit> {
        return try {
            requireUserId()
            db.collection("reviews").document(reviewId).update(
                mapOf(
                    "hidden" to hidden,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "reviews/$reviewId")
            Result.failure(e)
        }
    }

    suspend fun deleteReview(reviewId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("reviews").document(reviewId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "reviews/$reviewId")
            Result.failure(e)
        }
    }

    // --- ANNOUNCEMENTS ---

    fun observeActiveAnnouncements(uid: String? = null): Flow<List<Announcement>> =
        db.collection("announcements")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(Announcement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(OperationType.LIST, "announcements", uid)

    fun observeAllAnnouncementsForAdmin(uid: String): Flow<List<Announcement>> =
        db.collection("announcements")
            .snapshots()
            .map { snap ->
                snap.toObjects(Announcement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(OperationType.LIST, "announcements", uid)

    suspend fun createAnnouncement(title: String, message: String, severity: String): Result<Unit> {
        val annId = safeId("ann")
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanMessage = message.trim()
            require(cleanTitle.length in 2..80) { "Title must be 2–80 characters." }
            require(cleanMessage.length in 2..500) { "Message must be 2–500 characters." }
            require(severity in listOf("info", "success", "warning", "urgent")) { "Invalid severity." }

            db.collection("announcements").document(annId).set(
                mapOf(
                    "title" to cleanTitle,
                    "message" to cleanMessage,
                    "severity" to severity,
                    "active" to true,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "announcements/$annId")
            Result.failure(e)
        }
    }

    suspend fun toggleAnnouncementActive(annId: String, active: Boolean): Result<Unit> {
        return try {
            requireUserId()
            db.collection("announcements").document(annId).update(
                mapOf(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "announcements/$annId")
            Result.failure(e)
        }
    }

    suspend fun deleteAnnouncement(annId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("announcements").document(annId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "announcements/$annId")
            Result.failure(e)
        }
    }

    // --- APP REQUESTS ---

    fun observeOwnRequests(uid: String): Flow<List<AppRequest>> =
        db.collection("app_requests")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(AppRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(OperationType.LIST, "app_requests", uid)

    fun observeAllRequestsForAdmin(uid: String): Flow<List<AppRequest>> =
        db.collection("app_requests")
            .snapshots()
            .map { snap ->
                snap.toObjects(AppRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(OperationType.LIST, "app_requests", uid)

    suspend fun submitAppRequest(title: String, details: String): Result<Unit> {
        val reqId = safeId("req")
        return try {
            val user = requireCurrentUser()
            val cleanTitle = title.trim()
            val cleanDetails = details.trim()
            require(cleanTitle.length in 2..80) { "Title must be 2–80 characters." }
            require(cleanDetails.length in 5..1000) { "Details must be 5–1000 characters." }
            val authorName = (user.displayName?.trim().takeUnless { it.isNullOrBlank() } ?: "User").take(80)

            db.collection("app_requests").document(reqId).set(
                mapOf(
                    "userId" to user.uid,
                    "authorName" to authorName,
                    "title" to cleanTitle,
                    "details" to cleanDetails,
                    "status" to "pending",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "app_requests/$reqId")
            Result.failure(e)
        }
    }

    suspend fun updateAppRequestStatus(reqId: String, status: String, adminNote: String): Result<Unit> {
        return try {
            requireUserId()
            require(status in listOf("pending", "approved", "rejected", "completed")) { "Invalid status." }
            val cleanNote = adminNote.trim().take(500)
            db.collection("app_requests").document(reqId).update(
                mapOf(
                    "status" to status,
                    "adminNote" to cleanNote,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "app_requests/$reqId")
            Result.failure(e)
        }
    }

    suspend fun deleteAppRequest(reqId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("app_requests").document(reqId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "app_requests/$reqId")
            Result.failure(e)
        }
    }

    // --- ADMIN DIRECTORY & TELEMETRY ---

    fun observeAllUsersForAdmin(uid: String): Flow<List<UserProfile>> =
        db.collection("users")
            .snapshots()
            .map { snap ->
                snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.lastSeenAt ?: it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(OperationType.LIST, "users", uid)

    fun observeAllInstallsForAdmin(uid: String): Flow<List<InstallEvent>> =
        db.collection("installs")
            .snapshots()
            .map { snap ->
                snap.toObjects(InstallEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    .take(100)
            }
            .logFirestoreErrors(OperationType.LIST, "installs", uid)

    fun observeOwnInstalls(uid: String): Flow<List<InstallEvent>> =
        db.collection("installs")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(InstallEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    .take(50)
            }
            .logFirestoreErrors(OperationType.LIST, "installs", uid)

    fun observeAdminsList(uid: String): Flow<List<AdminMember>> =
        db.collection("admins")
            .snapshots()
            .map { snap ->
                snap.toObjects(AdminMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(OperationType.LIST, "admins", uid)

    suspend fun setUserBlocked(targetUid: String, blocked: Boolean): Result<Unit> {
        return try {
            requireUserId()
            db.collection("users").document(targetUid).update(
                mapOf(
                    "blocked" to blocked,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun setUserAdminRole(targetUser: UserProfile, grantAdmin: Boolean): Result<Unit> {
        return try {
            val adminUid = requireUserId()
            require(targetUser.userId != adminUid) { "You cannot modify your own admin role." }
            db.runBatch { batch ->
                val userRef = db.collection("users").document(targetUser.userId)
                val adminRef = db.collection("admins").document(targetUser.userId)
                batch.update(
                    userRef,
                    mapOf(
                        "role" to if (grantAdmin) "admin" else "user",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (grantAdmin) {
                    batch.set(
                        adminRef,
                        mapOf(
                            "uid" to targetUser.userId,
                            "email" to targetUser.email.take(200),
                            "addedBy" to adminUid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batch.delete(adminRef)
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "admins/${targetUser.userId}")
            Result.failure(e)
        }
    }
}
