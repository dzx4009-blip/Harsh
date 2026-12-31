package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.onGoogleSignInClicked
import com.example.auth.performSignOut
import com.example.data.AppHubRepository
import com.example.data.AppListing
import com.example.data.UiState
import com.example.ui.AppHubViewModel
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AppDetailBottomSheet
import com.example.ui.screens.DiscoverScreen
import com.example.ui.theme.AppHubTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private enum class PanelMode { STORE, ADMIN }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppHubTheme {
                AppHubRoot()
            }
        }
    }
}

@Composable
private fun AppHubRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    key(user?.uid ?: "public") {
        AppHubMainScreen(
            currentUserId = user?.uid,
            userDisplayName = user?.displayName?.takeIf { it.isNotBlank() } ?: "AppHub User",
            userEmail = user?.email.orEmpty()
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppHubMainScreen(
    currentUserId: String?,
    userDisplayName: String,
    userEmail: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val vmKey = currentUserId ?: "public"
    val vm: AppHubViewModel = viewModel(
        key = vmKey,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AppHubViewModel(AppHubRepository(db), currentUserId)
            }
        }
    )

    val isAdmin by vm.isAdmin.collectAsStateWithLifecycle()
    val userProfile by vm.userProfile.collectAsStateWithLifecycle()
    val storeConfig by vm.storeConfig.collectAsStateWithLifecycle()
    val publishedAppsState by vm.publishedAppsState.collectAsStateWithLifecycle()
    val filteredAppsState by vm.filteredAppsState.collectAsStateWithLifecycle()
    val installedApps by vm.installedApps.collectAsStateWithLifecycle()
    val savedApps by vm.savedApps.collectAsStateWithLifecycle()
    val publicReviews by vm.publicReviews.collectAsStateWithLifecycle()
    val announcements by vm.activeAnnouncements.collectAsStateWithLifecycle()
    val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by vm.selectedCategory.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()

    // Admin streams (active only when verified Admin is signed in)
    val adminAppsState by vm.adminAppsState.collectAsStateWithLifecycle()
    val adminUsersState by vm.adminUsersState.collectAsStateWithLifecycle()
    val adminInstallsState by vm.adminInstallsState.collectAsStateWithLifecycle()
    val adminReviewsState by vm.adminReviewsState.collectAsStateWithLifecycle()
    val adminAnnouncementsState by vm.adminAnnouncementsState.collectAsStateWithLifecycle()
    val adminRequestsState by vm.adminRequestsState.collectAsStateWithLifecycle()

    var panelMode by remember { mutableStateOf(PanelMode.STORE) }
    var selectedApp by remember { mutableStateOf<AppListing?>(null) }
    var showAccountSheet by remember { mutableStateOf(false) }
    var isSigningIn by remember { mutableStateOf(false) }
    var signInError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isAdmin) {
        if (!isAdmin && panelMode == PanelMode.ADMIN) {
            panelMode = PanelMode.STORE
        }
    }

    LaunchedEffect(vm) {
        vm.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg.text)
        }
    }

    if (panelMode == PanelMode.ADMIN) {
        BackHandler { panelMode = PanelMode.STORE }
    }

    val installedIds = remember(installedApps) { installedApps.map { it.appId }.toSet() }
    val savedIds = remember(savedApps) { savedApps.map { it.appId }.toSet() }
    val publishedList = (publishedAppsState as? UiState.Success)?.data ?: emptyList()

    // Keep open detail sheet synced with live installCount/version updates
    val liveSelectedApp = selectedApp?.let { sel ->
        publishedList.firstOrNull { it.id == sel.id } ?: sel
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface
                )
            }
        },
        bottomBar = {
            // ONLY verified Admin sees a bottom bar — regular users see ONLY the clean app install store!
            if (isAdmin) {
                NavigationBar(
                    windowInsets = WindowInsets.navigationBars,
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    NavigationBarItem(
                        selected = panelMode == PanelMode.STORE,
                        onClick = { panelMode = PanelMode.STORE },
                        icon = {
                            Icon(
                                if (panelMode == PanelMode.STORE) Icons.Rounded.Storefront else Icons.Outlined.Storefront,
                                contentDescription = "Store"
                            )
                        },
                        label = { Text("Store") },
                        modifier = Modifier.testTag("nav_store_mode")
                    )
                    NavigationBarItem(
                        selected = panelMode == PanelMode.ADMIN,
                        onClick = { panelMode = PanelMode.ADMIN },
                        icon = {
                            Icon(
                                if (panelMode == PanelMode.ADMIN) Icons.Rounded.AdminPanelSettings else Icons.Outlined.AdminPanelSettings,
                                contentDescription = "Admin"
                            )
                        },
                        label = { Text("Admin") },
                        modifier = Modifier.testTag("nav_admin_mode")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (panelMode == PanelMode.ADMIN && isAdmin) {
                AdminDashboardScreen(
                    currentUserId = currentUserId.orEmpty(),
                    storeConfig = storeConfig,
                    appsState = adminAppsState,
                    usersState = adminUsersState,
                    installsState = adminInstallsState,
                    reviewsState = adminReviewsState,
                    announcementsState = adminAnnouncementsState,
                    requestsState = adminRequestsState,
                    isBusy = isBusy,
                    onSaveApp = vm::saveApp,
                    onTogglePublished = vm::toggleAppPublished,
                    onToggleFeatured = vm::toggleAppFeatured,
                    onDeleteApp = vm::deleteApp,
                    onSetUserBlocked = vm::setUserBlocked,
                    onSetUserAdminRole = vm::setUserAdminRole,
                    onSetReviewHidden = vm::setReviewHidden,
                    onDeleteReview = vm::deleteReview,
                    onCreateAnnouncement = vm::createAnnouncement,
                    onToggleAnnouncement = vm::toggleAnnouncementActive,
                    onDeleteAnnouncement = vm::deleteAnnouncement,
                    onUpdateRequestStatus = vm::updateAppRequestStatus,
                    onSaveStoreConfig = vm::saveStoreConfig
                )
            } else {
                DiscoverScreen(
                    storeConfig = storeConfig,
                    isAdmin = isAdmin,
                    appsState = filteredAppsState,
                    allReviews = publicReviews,
                    installedIds = installedIds,
                    savedIds = savedIds,
                    announcements = announcements,
                    searchQuery = searchQuery,
                    selectedCategory = selectedCategory,
                    onSearchChange = vm::setSearchQuery,
                    onCategorySelect = vm::setSelectedCategory,
                    onAppClick = { selectedApp = it },
                    onInstallClick = { vm.installApp(context, it) },
                    onToggleSave = vm::toggleSavedApp,
                    onOpenUrl = { url -> vm.openExternalUrl(context, url) },
                    onOpenAccount = {
                        signInError = null
                        showAccountSheet = true
                    },
                    onOpenAdmin = { panelMode = PanelMode.ADMIN }
                )
            }
        }
    }

    if (liveSelectedApp != null) {
        AppDetailBottomSheet(
            app = liveSelectedApp,
            currentUserId = currentUserId,
            isAdmin = isAdmin,
            installed = liveSelectedApp.id in installedIds,
            saved = liveSelectedApp.id in savedIds,
            downloadsPaused = (storeConfig.maintenanceMode || !storeConfig.allowDownloads) && !isAdmin,
            reviewsEnabled = storeConfig.allowReviews,
            reviews = publicReviews,
            isBusy = isBusy,
            onDismiss = { selectedApp = null },
            onInstall = { vm.installApp(context, liveSelectedApp) },
            onOpenApp = { vm.launchOrOpenApp(context, liveSelectedApp.packageName, liveSelectedApp.downloadUrl) },
            onToggleSave = { vm.toggleSavedApp(liveSelectedApp, liveSelectedApp.id in savedIds) },
            onSubmitReview = { stars, comment, onDone ->
                vm.submitReview(liveSelectedApp, stars, comment, onDone)
            },
            onDeleteReview = vm::deleteReview,
            onRequireSignIn = {
                selectedApp = null
                signInError = null
                showAccountSheet = true
            }
        )
    }

    if (showAccountSheet) {
        ModalBottomSheet(
            onDismissRequest = { if (!isSigningIn) showAccountSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (currentUserId == null) {
                    Text(
                        text = "Account",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Sign in with Google to save apps, post reviews, and sync your account.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!signInError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = signInError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    Button(
                        onClick = {
                            if (isSigningIn) return@Button
                            isSigningIn = true
                            signInError = null
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                scope = scope,
                                onAuthSuccess = {
                                    isSigningIn = false
                                    showAccountSheet = false
                                },
                                onAuthCancelled = {
                                    isSigningIn = false
                                },
                                onAuthError = { err ->
                                    isSigningIn = false
                                    signInError = err
                                    scope.launch { snackbarHostState.showSnackbar(err) }
                                }
                            )
                        },
                        enabled = !isSigningIn,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("account_sheet_sign_in_button")
                    ) {
                        if (isSigningIn) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Signing in…")
                        } else {
                            Icon(Icons.AutoMirrored.Rounded.Login, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Sign in with Google")
                        }
                    }
                } else {
                    Text(
                        text = userProfile?.displayName ?: userDisplayName,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = userEmail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("${installedApps.size}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text("Installed", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("${savedApps.size}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text("Saved", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (isAdmin) {
                        Button(
                            onClick = {
                                showAccountSheet = false
                                panelMode = PanelMode.ADMIN
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("account_sheet_open_admin_button")
                        ) {
                            Icon(Icons.Rounded.AdminPanelSettings, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Open Admin Console")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            showAccountSheet = false
                            performSignOut(
                                credentialManager = credentialManager,
                                scope = scope
                            )
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out")
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
