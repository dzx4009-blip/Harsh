package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

val APP_CATEGORIES = listOf(
    "Productivity",
    "Tools",
    "Media",
    "Social",
    "Finance",
    "Education",
    "Games",
    "Other"
)

val ACCENT_SWATCHES = listOf(
    "#4F46E5", // Indigo
    "#10B981", // Emerald
    "#06B6D4", // Cyan
    "#F59E0B", // Amber
    "#EF4444", // Rose
    "#8B5CF6", // Violet
    "#0F172A"  // Slate
)

const val BOOTSTRAPPED_ADMIN_EMAIL = "doxzdx@gmail.com"
const val STORE_CONFIG_DOC_ID = "store"

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class AdminMember(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val addedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StoreConfig(
    @DocumentId val id: String = STORE_CONFIG_DOC_ID,
    val storeName: String = "AppHub",
    val tagline: String = "Live Android App Distribution & Control Center",
    val supportEmail: String = BOOTSTRAPPED_ADMIN_EMAIL,
    val maintenanceMode: Boolean = false,
    val allowReviews: Boolean = true,
    val allowDownloads: Boolean = true,
    val telegramUrl: String = "",
    val websiteUrl: String = "",
    val youtubeUrl: String = "",
    val instagramUrl: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppListing(
    @DocumentId val id: String = "",
    val name: String = "",
    val packageName: String = "",
    val category: String = "Tools",
    val developer: String = "",
    val versionName: String = "1.0.0",
    val versionCode: Long = 1L,
    val sizeMb: Double = 10.0,
    val downloadUrl: String = "",
    val iconUrl: String = "",
    val accentColorHex: String = "#4F46E5",
    val description: String = "",
    val changelog: String = "",
    val published: Boolean = true,
    val featured: Boolean = false,
    val installCount: Long = 0L,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "User",
    val email: String = "",
    val photoUrl: String = "",
    val role: String = "user",
    val blocked: Boolean = false,
    val installsTotal: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    @ServerTimestamp val lastSeenAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InstalledAppRecord(
    @DocumentId val id: String = "",
    val appId: String = "",
    val appName: String = "",
    val packageName: String = "",
    val versionName: String = "",
    val accentColorHex: String = "#4F46E5",
    @ServerTimestamp val installedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedAppRecord(
    @DocumentId val id: String = "",
    val appId: String = "",
    @ServerTimestamp val savedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InstallEvent(
    @DocumentId val id: String = "",
    val appId: String = "",
    val appName: String = "",
    val packageName: String = "",
    val versionName: String = "",
    val userId: String = "",
    val userDisplayName: String = "",
    val deviceModel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppReview(
    @DocumentId val id: String = "",
    val appId: String = "",
    val appName: String = "",
    val userId: String = "",
    val authorName: String = "",
    val rating: Long = 5L,
    val comment: String = "",
    val hidden: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val severity: String = "info",
    val active: Boolean = true,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val title: String = "",
    val details: String = "",
    val status: String = "pending",
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
