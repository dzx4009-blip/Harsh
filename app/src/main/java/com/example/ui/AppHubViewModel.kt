package com.example.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Announcement
import com.example.data.AppFormInput
import com.example.data.AppHubRepository
import com.example.data.AppListing
import com.example.data.AppRequest
import com.example.data.AppReview
import com.example.data.BOOTSTRAPPED_ADMIN_EMAIL
import com.example.data.InstallEvent
import com.example.data.InstalledAppRecord
import com.example.data.SavedAppRecord
import com.example.data.StoreConfig
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.toFriendlyMessage
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val VM_TAG = "AppHubVM"
private const val STOP_TIMEOUT_MS = 5000L

sealed interface SnackbarMessage {
    val text: String
    data class Info(override val text: String) : SnackbarMessage
    data class Error(override val text: String) : SnackbarMessage
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppHubViewModel(
    private val repository: AppHubRepository,
    val currentUserId: String?
) : ViewModel() {

    private val currentUser = Firebase.auth.currentUser
    private val isBootstrappedAdmin: Boolean =
        currentUser != null &&
            currentUserId != null &&
            currentUser.uid == currentUserId &&
            currentUser.isEmailVerified &&
            currentUser.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)

    private val _messages = MutableSharedFlow<SnackbarMessage>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    init {
        if (currentUser != null && currentUserId != null && currentUser.uid == currentUserId) {
            viewModelScope.launch {
                val res = repository.ensureUserProfile(currentUser)
                res.onFailure { err ->
                    Log.w(VM_TAG, "Profile sync warning: ${err.message}")
                }
            }
        }
    }

    private fun <T> Flow<T>.toUiState(errorLabel: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w(VM_TAG, "Stream error ($errorLabel)", root)
                emit(UiState.Error(root.toFriendlyMessage(errorLabel)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val userProfile: StateFlow<UserProfile?> =
        if (currentUserId == null) {
            flowOf(null)
        } else {
            repository.observeOwnProfile(currentUserId)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    Log.w(VM_TAG, "Profile stream error", fsError ?: error)
                    emit(null)
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val isDelegatedAdmin: StateFlow<Boolean> =
        if (currentUserId == null) {
            flowOf(false)
        } else {
            repository.observeIsDelegatedAdmin(currentUserId)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val isAdmin: StateFlow<Boolean> =
        combine(
            flowOf(isBootstrappedAdmin),
            isDelegatedAdmin
        ) { bootstrapped, delegated -> bootstrapped || delegated }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), isBootstrappedAdmin)

    val storeConfig: StateFlow<StoreConfig> =
        repository.observeStoreConfig(currentUserId)
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(StoreConfig())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), StoreConfig())

    val publishedAppsState: StateFlow<UiState<List<AppListing>>> =
        repository.observePublishedApps(currentUserId)
            .toUiState("Failed to load marketplace apps")

    val filteredAppsState: StateFlow<UiState<List<AppListing>>> =
        combine(publishedAppsState, _searchQuery, _selectedCategory) { state, query, category ->
            when (state) {
                is UiState.Loading -> UiState.Loading
                is UiState.Error -> state
                is UiState.Success -> {
                    val q = query.trim().lowercase()
                    val filtered = state.data.filter { app ->
                        val catMatch = category == "All" || app.category.equals(category, ignoreCase = true)
                        val queryMatch = q.isEmpty() ||
                            app.name.lowercase().contains(q) ||
                            app.developer.lowercase().contains(q) ||
                            app.packageName.lowercase().contains(q) ||
                            app.category.lowercase().contains(q)
                        catMatch && queryMatch
                    }
                    UiState.Success(filtered)
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val installedApps: StateFlow<List<InstalledAppRecord>> =
        if (currentUserId == null) {
            flowOf(emptyList())
        } else {
            repository.observeInstalledApps(currentUserId)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val savedApps: StateFlow<List<SavedAppRecord>> =
        if (currentUserId == null) {
            flowOf(emptyList())
        } else {
            repository.observeSavedApps(currentUserId)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val publicReviews: StateFlow<List<AppReview>> =
        repository.observePublicReviews(currentUserId)
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val activeAnnouncements: StateFlow<List<Announcement>> =
        repository.observeActiveAnnouncements(currentUserId)
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val ownRequestsState: StateFlow<UiState<List<AppRequest>>> =
        if (currentUserId == null) {
            flowOf(emptyList())
        } else {
            repository.observeOwnRequests(currentUserId)
        }.toUiState("Failed to load your requests")

    val ownInstalls: StateFlow<List<InstallEvent>> =
        if (currentUserId == null) {
            flowOf(emptyList())
        } else {
            repository.observeOwnInstalls(currentUserId)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    // --- ADMIN-ONLY REAL-TIME STREAMS ---

    val adminAppsState: StateFlow<UiState<List<AppListing>>> =
        isAdmin.flatMapLatest { admin ->
            if (!admin || currentUserId == null) flowOf(emptyList())
            else repository.observeAllAppsForAdmin(currentUserId)
        }.toUiState("Failed to load admin catalog")

    val adminUsersState: StateFlow<UiState<List<UserProfile>>> =
        isAdmin.flatMapLatest { admin ->
            if (!admin || currentUserId == null) flowOf(emptyList())
            else repository.observeAllUsersForAdmin(currentUserId)
        }.toUiState("Failed to load user directory")

    val adminInstallsState: StateFlow<UiState<List<InstallEvent>>> =
        isAdmin.flatMapLatest { admin ->
            if (!admin || currentUserId == null) flowOf(emptyList())
            else repository.observeAllInstallsForAdmin(currentUserId)
        }.toUiState("Failed to load install logs")

    val adminReviewsState: StateFlow<UiState<List<AppReview>>> =
        isAdmin.flatMapLatest { admin ->
            if (!admin || currentUserId == null) flowOf(emptyList())
            else repository.observeAllReviewsForAdmin(currentUserId)
        }.toUiState("Failed to load reviews")

    val adminAnnouncementsState: StateFlow<UiState<List<Announcement>>> =
        isAdmin.flatMapLatest { admin ->
            if (!admin || currentUserId == null) flowOf(emptyList())
            else repository.observeAllAnnouncementsForAdmin(currentUserId)
        }.toUiState("Failed to load announcements")

    val adminRequestsState: StateFlow<UiState<List<AppRequest>>> =
        isAdmin.flatMapLatest { admin ->
            if (!admin || currentUserId == null) flowOf(emptyList())
            else repository.observeAllRequestsForAdmin(currentUserId)
        }.toUiState("Failed to load user requests")

    // --- UI ACTIONS ---

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSelectedCategory(category: String) {
        _selectedCategory.value = category
    }

    private fun emitInfo(text: String) {
        _messages.tryEmit(SnackbarMessage.Info(text))
    }

    private fun emitError(text: String) {
        _messages.tryEmit(SnackbarMessage.Error(text))
    }

    fun installApp(context: Context, app: AppListing) {
        val profile = userProfile.value
        if (profile?.blocked == true && !isAdmin.value) {
            emitError("Your account is restricted from installing apps.")
            return
        }
        val config = storeConfig.value
        if ((config.maintenanceMode || !config.allowDownloads) && !isAdmin.value) {
            emitError("Downloads are currently paused by the administrator.")
            return
        }
        if (currentUserId == null) {
            emitInfo("Opening download link for ${app.name}…")
            openExternalUrl(context, app.downloadUrl)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.recordAppInstall(app)
            _isBusy.value = false
            result.onSuccess {
                emitInfo("Install recorded for ${app.name}. Opening download link…")
                openExternalUrl(context, app.downloadUrl)
            }.onFailure { err ->
                emitError(err.toFriendlyMessage("Could not start install"))
            }
        }
    }

    fun launchOrOpenApp(context: Context, packageName: String, downloadUrl: String) {
        val launchIntent = try {
            context.packageManager.getLaunchIntentForPackage(packageName)
        } catch (_: Exception) {
            null
        }
        if (launchIntent != null) {
            try {
                context.startActivity(launchIntent)
                return
            } catch (_: Exception) {
                // Fall back to external URL
            }
        }
        openExternalUrl(context, downloadUrl)
    }

    fun openExternalUrl(context: Context, url: String) {
        if (!url.startsWith("https://")) {
            emitError("Invalid download link (must use HTTPS).")
            return
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            emitError("No browser or installer app found to open this link.")
        } catch (e: Exception) {
            emitError("Unable to open link: ${e.localizedMessage ?: "unknown error"}")
        }
    }

    fun removeInstalledRecord(appId: String, appName: String) {
        viewModelScope.launch {
            repository.removeInstalledRecord(appId)
                .onSuccess { emitInfo("Removed $appName from your library.") }
                .onFailure { emitError(it.toFriendlyMessage("Could not remove record")) }
        }
    }

    fun toggleSavedApp(app: AppListing, currentlySaved: Boolean) {
        if (currentUserId == null) {
            emitInfo("Sign in from the account icon to save apps.")
            return
        }
        viewModelScope.launch {
            repository.toggleSavedApp(app.id, currentlySaved)
                .onSuccess {
                    emitInfo(if (currentlySaved) "Removed from saved" else "Saved ${app.name}")
                }
                .onFailure { emitError(it.toFriendlyMessage("Could not update saved apps")) }
        }
    }

    fun submitReview(app: AppListing, rating: Int, comment: String, onDone: () -> Unit) {
        if (currentUserId == null) {
            emitInfo("Sign in from the account icon to post a review.")
            return
        }
        if (userProfile.value?.blocked == true && !isAdmin.value) {
            emitError("Your account is restricted from posting reviews.")
            return
        }
        if (!storeConfig.value.allowReviews && !isAdmin.value) {
            emitError("New reviews are currently paused by the administrator.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitReview(app, rating, comment)
            _isBusy.value = false
            res.onSuccess {
                emitInfo("Review published live!")
                onDone()
            }.onFailure { emitError(it.toFriendlyMessage("Failed to submit review")) }
        }
    }

    fun deleteReview(reviewId: String) {
        viewModelScope.launch {
            repository.deleteReview(reviewId)
                .onSuccess { emitInfo("Review deleted.") }
                .onFailure { emitError(it.toFriendlyMessage("Failed to delete review")) }
        }
    }

    fun submitAppRequest(title: String, details: String, onDone: () -> Unit) {
        if (userProfile.value?.blocked == true && !isAdmin.value) {
            emitError("Your account is restricted from sending requests.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitAppRequest(title, details)
            _isBusy.value = false
            res.onSuccess {
                emitInfo("Request sent to admin in real time.")
                onDone()
            }.onFailure { emitError(it.toFriendlyMessage("Failed to submit request")) }
        }
    }

    fun deleteAppRequest(reqId: String) {
        viewModelScope.launch {
            repository.deleteAppRequest(reqId)
                .onSuccess { emitInfo("Request removed.") }
                .onFailure { emitError(it.toFriendlyMessage("Failed to delete request")) }
        }
    }

    // --- ADMIN CONTROL ACTIONS ---

    fun saveApp(input: AppFormInput, onDone: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.upsertApp(input)
            _isBusy.value = false
            res.onSuccess {
                emitInfo(if (input.existingId.isNullOrBlank()) "App published live!" else "App updated live!")
                onDone()
            }.onFailure { emitError(it.toFriendlyMessage("Failed to save app")) }
        }
    }

    fun toggleAppPublished(app: AppListing, published: Boolean) {
        viewModelScope.launch {
            repository.toggleAppPublished(app.id, published)
                .onSuccess {
                    emitInfo(if (published) "${app.name} is now live" else "${app.name} moved to draft")
                }
                .onFailure { emitError(it.toFriendlyMessage("Failed to update visibility")) }
        }
    }

    fun toggleAppFeatured(app: AppListing, featured: Boolean) {
        viewModelScope.launch {
            repository.toggleAppFeatured(app.id, featured)
                .onSuccess {
                    emitInfo(if (featured) "${app.name} featured on hero" else "Removed from featured")
                }
                .onFailure { emitError(it.toFriendlyMessage("Failed to update featured flag")) }
        }
    }

    fun deleteApp(app: AppListing) {
        viewModelScope.launch {
            repository.deleteApp(app.id)
                .onSuccess { emitInfo("Deleted ${app.name}.") }
                .onFailure { emitError(it.toFriendlyMessage("Failed to delete app")) }
        }
    }

    fun setUserBlocked(user: UserProfile, blocked: Boolean) {
        viewModelScope.launch {
            repository.setUserBlocked(user.userId, blocked)
                .onSuccess {
                    emitInfo(if (blocked) "${user.displayName} blocked" else "${user.displayName} unblocked")
                }
                .onFailure { emitError(it.toFriendlyMessage("Failed to update user status")) }
        }
    }

    fun setUserAdminRole(user: UserProfile, grantAdmin: Boolean) {
        viewModelScope.launch {
            repository.setUserAdminRole(user, grantAdmin)
                .onSuccess {
                    emitInfo(
                        if (grantAdmin) "${user.displayName} promoted to Admin"
                        else "${user.displayName} changed to User"
                    )
                }
                .onFailure { emitError(it.toFriendlyMessage("Failed to update role")) }
        }
    }

    fun setReviewHidden(review: AppReview, hidden: Boolean) {
        viewModelScope.launch {
            repository.setReviewHidden(review.id, hidden)
                .onSuccess { emitInfo(if (hidden) "Review hidden from store" else "Review restored") }
                .onFailure { emitError(it.toFriendlyMessage("Failed to moderate review")) }
        }
    }

    fun createAnnouncement(title: String, message: String, severity: String, onDone: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createAnnouncement(title, message, severity)
            _isBusy.value = false
            res.onSuccess {
                emitInfo("Live broadcast sent to all users!")
                onDone()
            }.onFailure { emitError(it.toFriendlyMessage("Failed to broadcast")) }
        }
    }

    fun toggleAnnouncementActive(announcement: Announcement, active: Boolean) {
        viewModelScope.launch {
            repository.toggleAnnouncementActive(announcement.id, active)
                .onSuccess { emitInfo(if (active) "Announcement enabled" else "Announcement paused") }
                .onFailure { emitError(it.toFriendlyMessage("Failed to toggle announcement")) }
        }
    }

    fun deleteAnnouncement(annId: String) {
        viewModelScope.launch {
            repository.deleteAnnouncement(annId)
                .onSuccess { emitInfo("Announcement deleted.") }
                .onFailure { emitError(it.toFriendlyMessage("Failed to delete announcement")) }
        }
    }

    fun updateAppRequestStatus(request: AppRequest, status: String, note: String, onDone: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateAppRequestStatus(request.id, status, note)
            _isBusy.value = false
            res.onSuccess {
                emitInfo("Request marked $status.")
                onDone()
            }.onFailure { emitError(it.toFriendlyMessage("Failed to update request")) }
        }
    }

    fun saveStoreConfig(
        storeName: String,
        tagline: String,
        supportEmail: String,
        maintenanceMode: Boolean,
        allowReviews: Boolean,
        allowDownloads: Boolean,
        telegramUrl: String,
        websiteUrl: String,
        youtubeUrl: String,
        instagramUrl: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveStoreConfig(
                storeName = storeName,
                tagline = tagline,
                supportEmail = supportEmail,
                maintenanceMode = maintenanceMode,
                allowReviews = allowReviews,
                allowDownloads = allowDownloads,
                telegramUrl = telegramUrl,
                websiteUrl = websiteUrl,
                youtubeUrl = youtubeUrl,
                instagramUrl = instagramUrl
            )
            _isBusy.value = false
            res.onSuccess { emitInfo("Store settings synced live to all devices!") }
                .onFailure { emitError(it.toFriendlyMessage("Failed to save store settings")) }
        }
    }
}
