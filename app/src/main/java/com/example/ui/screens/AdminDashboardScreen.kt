package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Announcement
import com.example.data.AppFormInput
import com.example.data.AppListing
import com.example.data.AppRequest
import com.example.data.AppReview
import com.example.data.InstallEvent
import com.example.data.StoreConfig
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.AppIconBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LivePulsePill
import com.example.ui.components.StarRatingRow
import com.example.ui.components.StatusChip
import com.example.ui.components.formatCount
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanInfo
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.IndigoBright
import com.example.ui.theme.MidnightCanvas
import com.example.ui.theme.RoseError

@Composable
fun AdminDashboardScreen(
    currentUserId: String,
    storeConfig: StoreConfig,
    appsState: UiState<List<AppListing>>,
    usersState: UiState<List<UserProfile>>,
    installsState: UiState<List<InstallEvent>>,
    reviewsState: UiState<List<AppReview>>,
    announcementsState: UiState<List<Announcement>>,
    requestsState: UiState<List<AppRequest>>,
    isBusy: Boolean,
    onSaveApp: (AppFormInput, () -> Unit) -> Unit,
    onTogglePublished: (AppListing, Boolean) -> Unit,
    onToggleFeatured: (AppListing, Boolean) -> Unit,
    onDeleteApp: (AppListing) -> Unit,
    onSetUserBlocked: (UserProfile, Boolean) -> Unit,
    onSetUserAdminRole: (UserProfile, Boolean) -> Unit,
    onSetReviewHidden: (AppReview, Boolean) -> Unit,
    onDeleteReview: (String) -> Unit,
    onCreateAnnouncement: (String, String, String, () -> Unit) -> Unit,
    onToggleAnnouncement: (Announcement, Boolean) -> Unit,
    onDeleteAnnouncement: (String) -> Unit,
    onUpdateRequestStatus: (AppRequest, String, String, () -> Unit) -> Unit,
    onSaveStoreConfig: (String, String, String, Boolean, Boolean, Boolean, String, String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_admin_hero)
    } else null

    var activeSection by remember { mutableIntStateOf(0) }
    var showAppEditor by remember { mutableStateOf(false) }
    var editingApp by remember { mutableStateOf<AppListing?>(null) }
    var deletingApp by remember { mutableStateOf<AppListing?>(null) }
    var replyingRequest by remember { mutableStateOf<AppRequest?>(null) }
    var modSubTab by remember { mutableIntStateOf(0) }

    val apps = (appsState as? UiState.Success)?.data ?: emptyList()
    val users = (usersState as? UiState.Success)?.data ?: emptyList()
    val installs = (installsState as? UiState.Success)?.data ?: emptyList()
    val reviews = (reviewsState as? UiState.Success)?.data ?: emptyList()
    val announcements = (announcementsState as? UiState.Success)?.data ?: emptyList()
    val requests = (requestsState as? UiState.Success)?.data ?: emptyList()

    val totalInstalls = apps.sumOf { it.installCount }
    val pendingRequests = requests.count { it.status == "pending" }

    val sections = listOf(
        "Overview" to Icons.Rounded.Dashboard,
        "Apps (${apps.size})" to Icons.Rounded.Apps,
        "Users (${users.size})" to Icons.Rounded.Groups,
        "Moderation" to Icons.Rounded.Campaign,
        "Controls" to Icons.Rounded.Tune
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Dark Command Center Hero
        item(key = "admin_hero") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(MidnightCanvas)
            ) {
                AsyncImage(
                    model = R.drawable.img_admin_hero,
                    contentDescription = "Admin control dashboard hero",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    MidnightCanvas.copy(alpha = 0.95f),
                                    MidnightCanvas.copy(alpha = 0.65f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LivePulsePill(label = "ADMIN LIVE", darkSurface = true)
                        StatusChip(
                            text = if (storeConfig.maintenanceMode) "MAINTENANCE" else "ONLINE",
                            containerColor = if (storeConfig.maintenanceMode) AmberWarning.copy(alpha = 0.25f) else EmeraldAccent.copy(alpha = 0.22f),
                            contentColor = if (storeConfig.maintenanceMode) AmberWarning else EmeraldAccent
                        )
                    }
                    Column {
                        Text(
                            text = "Control Dashboard",
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    editingApp = null
                                    showAppEditor = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = IndigoBright),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_publish_app_btn")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Publish App")
                            }
                            OutlinedButton(
                                onClick = {
                                    activeSection = 3
                                    modSubTab = 2
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_broadcast_btn")
                            ) {
                                Icon(Icons.Rounded.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Broadcast")
                            }
                        }
                    }
                }
            }
        }

        // Section Selector Pills
        item(key = "section_tabs") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(sections.indices.toList(), key = { it }) { idx ->
                    val (label, icon) = sections[idx]
                    val selected = activeSection == idx
                    FilterChip(
                        selected = selected,
                        onClick = { activeSection = idx },
                        leadingIcon = {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = Color.White,
                            selectedLeadingIconColor = Color.White
                        ),
                        modifier = Modifier.testTag("admin_tab_$idx")
                    )
                }
            }
        }

        when (activeSection) {
            0 -> {
                // OVERVIEW: KPIs + Top Apps Chart + Live Install Feed
                item(key = "kpi_row_1") {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiMetricCard(
                            title = "Published Apps",
                            value = apps.count { it.published }.toString(),
                            subtitle = "${apps.count { !it.published }} drafts",
                            accent = IndigoBright,
                            icon = Icons.Rounded.Apps,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Total Installs",
                            value = formatCount(totalInstalls),
                            subtitle = "${installs.size} logged events",
                            accent = EmeraldAccent,
                            icon = Icons.Rounded.Download,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item(key = "kpi_row_2") {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiMetricCard(
                            title = "Active Users",
                            value = users.size.toString(),
                            subtitle = "${users.count { it.blocked }} restricted",
                            accent = CyanInfo,
                            icon = Icons.Rounded.Groups,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Pending Requests",
                            value = pendingRequests.toString(),
                            subtitle = "${reviews.size} live reviews",
                            accent = AmberWarning,
                            icon = Icons.Rounded.PendingActions,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Top Apps Bar Visualization
                item(key = "top_apps_chart") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Installs by App (Live)", style = MaterialTheme.typography.titleMedium)
                            val top = apps.sortedByDescending { it.installCount }.take(5)
                            val maxCount = (top.maxOfOrNull { it.installCount } ?: 1L).coerceAtLeast(1L)
                            if (top.isEmpty()) {
                                Text(
                                    "Publish apps to see real-time install distribution.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                top.forEach { app ->
                                    val fraction = (app.installCount.toFloat() / maxCount.toFloat()).coerceIn(0.04f, 1f)
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                app.name,
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                formatCount(app.installCount),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(10.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(fraction)
                                                    .height(10.dp)
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(
                                                        Brush.horizontalGradient(
                                                            listOf(IndigoBright, EmeraldAccent)
                                                        )
                                                    )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Live Install Activity Feed
                item(key = "install_feed_hdr") {
                    Text("Live Install Activity", style = MaterialTheme.typography.titleLarge)
                }
                if (installs.isEmpty()) {
                    item(key = "empty_installs") {
                        EmptyStateCard(
                            title = "No Install Events Yet",
                            subtitle = "As users tap Install inside AppHub, real-time events appear here."
                        )
                    }
                } else {
                    items(installs.take(15), key = { "ev_${it.id}" }) { ev ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(EmeraldAccent.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Download, null, tint = EmeraldAccent, modifier = Modifier.size(18.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${ev.userDisplayName} installed ${ev.appName} v${ev.versionName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${ev.deviceModel} • ${formatTimestamp(ev.createdAt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                // APPS MANAGER
                when (appsState) {
                    is UiState.Loading -> item(key = "a_load") { Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) { CircularProgressIndicator() } }
                    is UiState.Error -> item(key = "a_err") { ErrorStateCard(appsState.message) }
                    is UiState.Success -> {
                        if (apps.isEmpty()) {
                            item(key = "a_empty") {
                                EmptyStateCard(
                                    title = "Catalog is Empty",
                                    subtitle = "Tap Publish App to add your first live Android app.",
                                    action = {
                                        Button(onClick = { editingApp = null; showAppEditor = true }) {
                                            Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Publish App")
                                        }
                                    }
                                )
                            }
                        } else {
                            items(apps, key = { "adm_app_${it.id}" }) { app ->
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            AppIconBadge(app.name, app.accentColorHex, app.iconUrl, 48.dp)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(app.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    "${app.packageName} • v${app.versionName}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    "${formatCount(app.installCount)} installs • ${app.category}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            IconButton(onClick = { onToggleFeatured(app, !app.featured) }) {
                                                Icon(
                                                    imageVector = if (app.featured) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                                    contentDescription = "Toggle featured",
                                                    tint = if (app.featured) AmberWarning else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Switch(
                                                    checked = app.published,
                                                    onCheckedChange = { onTogglePublished(app, it) }
                                                )
                                                Text(
                                                    if (app.published) "Live" else "Draft",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (app.published) EmeraldAccent else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Row {
                                                IconButton(onClick = {
                                                    editingApp = app
                                                    showAppEditor = true
                                                }) {
                                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit app")
                                                }
                                                IconButton(onClick = { deletingApp = app }) {
                                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete app", tint = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                // USERS DIRECTORY
                when (usersState) {
                    is UiState.Loading -> item(key = "u_load") { Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) { CircularProgressIndicator() } }
                    is UiState.Error -> item(key = "u_err") { ErrorStateCard(usersState.message) }
                    is UiState.Success -> {
                        if (users.isEmpty()) {
                            item(key = "u_empty") {
                                EmptyStateCard(
                                    title = "No Users Found",
                                    subtitle = "Signed-in users appear here automatically in real time."
                                )
                            }
                        } else {
                            items(users, key = { "usr_${it.userId}" }) { user ->
                                val isSelf = user.userId == currentUserId
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    user.displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "U",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(user.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(user.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    "${user.installsTotal} installs • Last seen ${formatTimestamp(user.lastSeenAt)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            StatusChip(
                                                text = if (user.blocked) "BLOCKED" else user.role.uppercase(),
                                                containerColor = when {
                                                    user.blocked -> RoseError.copy(alpha = 0.16f)
                                                    user.role == "admin" -> EmeraldAccent.copy(alpha = 0.16f)
                                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                                },
                                                contentColor = when {
                                                    user.blocked -> RoseError
                                                    user.role == "admin" -> EmeraldAccent
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                        if (!isSelf) {
                                            Spacer(Modifier.height(10.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                OutlinedButton(
                                                    onClick = { onSetUserAdminRole(user, user.role != "admin") },
                                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                                ) {
                                                    Icon(Icons.Rounded.Shield, null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(if (user.role == "admin") "Revoke Admin" else "Make Admin")
                                                }
                                                OutlinedButton(
                                                    onClick = { onSetUserBlocked(user, !user.blocked) },
                                                    colors = ButtonDefaults.outlinedButtonColors(
                                                        contentColor = if (user.blocked) EmeraldAccent else RoseError
                                                    ),
                                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                                ) {
                                                    Icon(Icons.Rounded.Block, null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(if (user.blocked) "Unblock" else "Block")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                // MODERATION: Requests / Reviews / Broadcasts
                item(key = "mod_tabs") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = modSubTab == 0,
                            onClick = { modSubTab = 0 },
                            label = { Text("Requests (${requests.size})") }
                        )
                        FilterChip(
                            selected = modSubTab == 1,
                            onClick = { modSubTab = 1 },
                            label = { Text("Reviews (${reviews.size})") }
                        )
                        FilterChip(
                            selected = modSubTab == 2,
                            onClick = { modSubTab = 2 },
                            label = { Text("Broadcasts") }
                        )
                    }
                }

                when (modSubTab) {
                    0 -> {
                        if (requests.isEmpty()) {
                            item(key = "req_empty") {
                                EmptyStateCard(
                                    title = "No User Requests",
                                    subtitle = "Submitted app requests and bug reports appear here instantly."
                                )
                            }
                        } else {
                            items(requests, key = { "adm_req_${it.id}" }) { req ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(req.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                            StatusChip(
                                                text = req.status.uppercase(),
                                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                        Text("By ${req.authorName} • ${formatTimestamp(req.createdAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(Modifier.height(6.dp))
                                        Text(req.details, style = MaterialTheme.typography.bodyMedium)
                                        Spacer(Modifier.height(10.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { replyingRequest = req },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text("Respond & Update Status")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        if (reviews.isEmpty()) {
                            item(key = "rev_empty") {
                                EmptyStateCard(
                                    title = "No Reviews Yet",
                                    subtitle = "User ratings appear here for instant moderation."
                                )
                            }
                        } else {
                            items(reviews, key = { "adm_rev_${it.id}" }) { rev ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("${rev.appName} — ${rev.authorName}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                StarRatingRow(rev.rating.toDouble(), size = 14.dp)
                                            }
                                            IconButton(onClick = { onSetReviewHidden(rev, !rev.hidden) }) {
                                                Icon(
                                                    if (rev.hidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                    contentDescription = if (rev.hidden) "Restore review" else "Hide review",
                                                    tint = if (rev.hidden) AmberWarning else EmeraldAccent
                                                )
                                            }
                                            IconButton(onClick = { onDeleteReview(rev.id) }) {
                                                Icon(Icons.Rounded.DeleteOutline, "Delete review", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(rev.comment, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        item(key = "ann_composer") {
                            AnnouncementComposerCard(isBusy = isBusy, onSend = onCreateAnnouncement)
                        }
                        items(announcements, key = { "adm_ann_${it.id}" }) { ann ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(ann.title, style = MaterialTheme.typography.titleSmall)
                                            Text(ann.severity.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                        Switch(
                                            checked = ann.active,
                                            onCheckedChange = { onToggleAnnouncement(ann, it) }
                                        )
                                        IconButton(onClick = { onDeleteAnnouncement(ann.id) }) {
                                            Icon(Icons.Rounded.DeleteOutline, "Delete announcement", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                    Text(ann.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                // LIVE STORE CONTROLS
                item(key = "store_controls") {
                    StoreControlsCard(
                        storeConfig = storeConfig,
                        isBusy = isBusy,
                        onSave = onSaveStoreConfig
                    )
                }
            }
        }
    }

    if (showAppEditor) {
        AdminAppEditorSheet(
            editingApp = editingApp,
            isBusy = isBusy,
            onDismiss = { showAppEditor = false },
            onSave = { input ->
                onSaveApp(input) {
                    showAppEditor = false
                    editingApp = null
                }
            }
        )
    }

    deletingApp?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingApp = null },
            title = { Text("Delete ${target.name}?") },
            text = { Text("This removes the listing from Firestore immediately for all users.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteApp(target)
                        deletingApp = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingApp = null }) { Text("Cancel") }
            }
        )
    }

    replyingRequest?.let { target ->
        var status by remember(target.id) { mutableStateOf(target.status) }
        var note by remember(target.id) { mutableStateOf(target.adminNote) }
        AlertDialog(
            onDismissRequest = { replyingRequest = null },
            title = { Text("Triage: ${target.title}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("pending", "approved", "completed", "rejected")) { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { status = st },
                                label = { Text(st.replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { if (it.length <= 500) note = it },
                        label = { Text("Admin reply note") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateRequestStatus(target, status, note) {
                            replyingRequest = null
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { replyingRequest = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun KpiMetricCard(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, null, tint = accent, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(value, style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AnnouncementComposerCard(
    isBusy: Boolean,
    onSend: (String, String, String, () -> Unit) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var severity by remember { mutableStateOf("info") }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Send Live Broadcast Banner", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 80) title = it },
                label = { Text("Headline") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("broadcast_title_input")
            )
            OutlinedTextField(
                value = message,
                onValueChange = { if (it.length <= 500) message = it },
                label = { Text("Message to all users") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth().testTag("broadcast_msg_input")
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("info", "success", "warning", "urgent")) { sev ->
                    FilterChip(
                        selected = severity == sev,
                        onClick = { severity = sev },
                        label = { Text(sev.replaceFirstChar { it.uppercase() }) }
                    )
                }
            }
            Button(
                onClick = {
                    onSend(title, message, severity) {
                        title = ""
                        message = ""
                    }
                },
                enabled = title.trim().length >= 2 && message.trim().length >= 2 && !isBusy,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("broadcast_send_button")
            ) {
                Icon(Icons.Rounded.Campaign, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Broadcast Live")
            }
        }
    }
}

@Composable
private fun StoreControlsCard(
    storeConfig: StoreConfig,
    isBusy: Boolean,
    onSave: (String, String, String, Boolean, Boolean, Boolean, String, String, String, String) -> Unit
) {
    var storeName by remember { mutableStateOf(storeConfig.storeName) }
    var tagline by remember { mutableStateOf(storeConfig.tagline) }
    var supportEmail by remember { mutableStateOf(storeConfig.supportEmail) }
    var telegramUrl by remember { mutableStateOf(storeConfig.telegramUrl) }
    var websiteUrl by remember { mutableStateOf(storeConfig.websiteUrl) }
    var youtubeUrl by remember { mutableStateOf(storeConfig.youtubeUrl) }
    var instagramUrl by remember { mutableStateOf(storeConfig.instagramUrl) }
    var maintenance by remember { mutableStateOf(storeConfig.maintenanceMode) }
    var allowReviews by remember { mutableStateOf(storeConfig.allowReviews) }
    var allowDownloads by remember { mutableStateOf(storeConfig.allowDownloads) }

    LaunchedEffect(storeConfig.updatedAt) {
        storeName = storeConfig.storeName
        tagline = storeConfig.tagline
        supportEmail = storeConfig.supportEmail
        telegramUrl = storeConfig.telegramUrl
        websiteUrl = storeConfig.websiteUrl
        youtubeUrl = storeConfig.youtubeUrl
        instagramUrl = storeConfig.instagramUrl
        maintenance = storeConfig.maintenanceMode
        allowReviews = storeConfig.allowReviews
        allowDownloads = storeConfig.allowDownloads
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Global Real-Time Store Controls", style = MaterialTheme.typography.titleLarge)
            Text(
                "Changes apply instantly across all connected user devices.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            ControlSwitchRow(
                title = "Maintenance Mode",
                subtitle = "Shows maintenance warning & pauses downloads",
                checked = maintenance,
                onCheckedChange = { maintenance = it }
            )
            ControlSwitchRow(
                title = "Allow App Downloads",
                subtitle = "Enable or pause Install buttons globally",
                checked = allowDownloads,
                onCheckedChange = { allowDownloads = it }
            )
            ControlSwitchRow(
                title = "Allow New Reviews",
                subtitle = "Enable or pause user review submissions",
                checked = allowReviews,
                onCheckedChange = { allowReviews = it }
            )

            OutlinedTextField(
                value = storeName,
                onValueChange = { if (it.length <= 60) storeName = it },
                label = { Text("Store Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = tagline,
                onValueChange = { if (it.length <= 140) tagline = it },
                label = { Text("Hero Tagline") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = supportEmail,
                onValueChange = { if (it.length <= 200) supportEmail = it },
                label = { Text("Support Email") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                "Community & Social Links (Optional HTTPS)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                "Buttons appear automatically on the User Panel only when a link is filled in.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = telegramUrl,
                onValueChange = { if (it.length <= 500) telegramUrl = it },
                label = { Text("Telegram Channel URL (https://t.me/...)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = websiteUrl,
                onValueChange = { if (it.length <= 500) websiteUrl = it },
                label = { Text("Official Website URL (https://...)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = youtubeUrl,
                onValueChange = { if (it.length <= 500) youtubeUrl = it },
                label = { Text("YouTube Channel URL (https://...)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = instagramUrl,
                onValueChange = { if (it.length <= 500) instagramUrl = it },
                label = { Text("Instagram URL (https://...)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    onSave(
                        storeName,
                        tagline,
                        supportEmail,
                        maintenance,
                        allowReviews,
                        allowDownloads,
                        telegramUrl,
                        websiteUrl,
                        youtubeUrl,
                        instagramUrl
                    )
                },
                enabled = !isBusy && storeName.trim().length >= 2 && tagline.trim().length >= 2 && supportEmail.trim().length >= 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_store_controls_btn")
            ) {
                Icon(Icons.Rounded.Save, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Sync Settings Live")
            }
        }
    }
}

@Composable
private fun ControlSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
