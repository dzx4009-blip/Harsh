package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.APP_CATEGORIES
import com.example.data.Announcement
import com.example.data.AppListing
import com.example.data.AppReview
import com.example.data.StoreConfig
import com.example.data.UiState
import com.example.ui.components.AnnouncementBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.MaintenanceBanner
import com.example.ui.components.parseHexColor
import com.example.ui.theme.MidnightCanvas
import kotlinx.coroutines.launch

private val HeroPinkAccent = Color(0xFFD91B8A)
private val StarGreen = Color(0xFF16A34A)
private val TelegramBlue = Color(0xFF0099F7)
private val TelegramBlueDeep = Color(0xFF0284C7)

@Composable
fun DiscoverScreen(
    storeConfig: StoreConfig,
    isAdmin: Boolean,
    appsState: UiState<List<AppListing>>,
    allReviews: List<AppReview>,
    installedIds: Set<String>,
    savedIds: Set<String>,
    announcements: List<Announcement>,
    searchQuery: String,
    selectedCategory: String,
    onSearchChange: (String) -> Unit,
    onCategorySelect: (String) -> Unit,
    onAppClick: (AppListing) -> Unit,
    onInstallClick: (AppListing) -> Unit,
    onToggleSave: (AppListing, Boolean) -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenAccount: () -> Unit,
    onOpenAdmin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val showScrollTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 1 }
    }

    val allApps = (appsState as? UiState.Success)?.data ?: emptyList()
    val appRows = remember(allApps) { allApps.chunked(2) }

    val socialItems = remember(
        storeConfig.websiteUrl,
        storeConfig.youtubeUrl,
        storeConfig.instagramUrl,
        storeConfig.telegramUrl
    ) {
        buildList {
            if (storeConfig.websiteUrl.startsWith("https://")) {
                add(Triple("Website", Icons.Rounded.Language, Color(0xFF475569) to storeConfig.websiteUrl))
            }
            if (storeConfig.instagramUrl.startsWith("https://")) {
                add(Triple("Instagram", Icons.Rounded.PhotoCamera, Color(0xFFC13584) to storeConfig.instagramUrl))
            }
            if (storeConfig.youtubeUrl.startsWith("https://")) {
                add(Triple("YouTube", Icons.Rounded.PlayArrow, Color(0xFFDC2626) to storeConfig.youtubeUrl))
            }
            if (storeConfig.telegramUrl.startsWith("https://")) {
                add(Triple("Telegram", Icons.AutoMirrored.Rounded.Send, TelegramBlue to storeConfig.telegramUrl))
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                bottom = if (storeConfig.telegramUrl.startsWith("https://")) 98.dp else 28.dp
            )
        ) {
            // 1. Sleek Dark Top Brand Header Bar
            item(key = "top_brand_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0A0D16))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF141824),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = storeConfig.storeName.uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFFBBF24),
                            letterSpacing = 0.6.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (isAdmin) {
                            IconButton(
                                onClick = onOpenAdmin,
                                modifier = Modifier.testTag("header_admin_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AdminPanelSettings,
                                    contentDescription = "Open Admin Console",
                                    tint = Color(0xFF10B981)
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenAccount,
                            modifier = Modifier.testTag("header_account_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = "Account menu",
                                tint = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }

            // 2. Centered Dark Hero with Pill Search & Optional Live Social Buttons
            item(key = "hero_banner") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF1B1F30), MidnightCanvas)
                            )
                        )
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = storeConfig.storeName,
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = storeConfig.tagline,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFCBD5E1),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    // Pill White Search Bar with Vibrant Search Circle Button
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 18.dp, end = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "App search",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = Color(0xFF64748B)
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = onSearchChange,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        color = Color(0xFF0F172A)
                                    ),
                                    cursorBrush = SolidColor(HeroPinkAccent),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("discover_search_input")
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear search",
                                        tint = Color(0xFF64748B),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Surface(
                                onClick = { focusManager.clearFocus() },
                                shape = CircleShape,
                                color = HeroPinkAccent,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = "Search apps",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Live Admin-controlled Social / Community Icons (only shown when real URLs set)
                    if (socialItems.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            socialItems.forEach { (label, icon, colorAndUrl) ->
                                Surface(
                                    onClick = { onOpenUrl(colorAndUrl.second) },
                                    shape = CircleShape,
                                    color = colorAndUrl.first,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("social_${label.lowercase()}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = label,
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Maintenance Banner (live from Admin Controls)
            if (storeConfig.maintenanceMode) {
                item(key = "maintenance") {
                    MaintenanceBanner(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            // Active Admin Broadcasts
            items(announcements, key = { "ann_${it.id}" }) { ann ->
                AnnouncementBanner(
                    announcement = ann,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            // 3. Section Header: "Latest Apps" + Category Filter Chips
            item(key = "latest_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, top = 16.dp, bottom = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (selectedCategory == "All") "Latest Apps" else selectedCategory,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (allApps.isNotEmpty()) {
                            Text(
                                text = "${allApps.size} apps",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Show category chips only when apps exist or filter is active
                    if (allApps.size > 3 || selectedCategory != "All") {
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("All") + APP_CATEGORIES, key = { it }) { cat ->
                                val selected = cat == selectedCategory
                                FilterChip(
                                    selected = selected,
                                    onClick = { onCategorySelect(cat) },
                                    label = { Text(cat) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = HeroPinkAccent,
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("category_chip_$cat")
                                )
                            }
                        }
                    }
                }
            }

            // 4. Clean 2-Column App Install Grid
            when (appsState) {
                is UiState.Loading -> {
                    item(key = "loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = HeroPinkAccent)
                        }
                    }
                }
                is UiState.Error -> {
                    item(key = "error") {
                        ErrorStateCard(
                            message = appsState.message,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
                is UiState.Success -> {
                    if (allApps.isEmpty()) {
                        item(key = "empty") {
                            EmptyStateCard(
                                title = if (searchQuery.isNotBlank() || selectedCategory != "All") {
                                    "No matching apps"
                                } else {
                                    "No Apps Published Yet"
                                },
                                subtitle = when {
                                    searchQuery.isNotBlank() || selectedCategory != "All" ->
                                        "Try clearing your search or choosing another category."
                                    isAdmin ->
                                        "Publish your first app from the Admin Console and it will appear here live."
                                    else ->
                                        "New apps appear here automatically the moment they are published."
                                },
                                action = if (isAdmin) {
                                    {
                                        Button(
                                            onClick = onOpenAdmin,
                                            colors = ButtonDefaults.buttonColors(containerColor = HeroPinkAccent),
                                            modifier = Modifier.testTag("empty_publish_button")
                                        ) {
                                            Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Publish App")
                                        }
                                    }
                                } else null,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        items(appRows, key = { row -> row.joinToString("_") { it.id } }) { rowApps ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowApps.forEach { app ->
                                    val appReviews = allReviews.filter { it.appId == app.id }
                                    val avg = if (appReviews.isEmpty()) 0.0
                                    else appReviews.sumOf { it.rating }.toDouble() / appReviews.size.toDouble()
                                    StoreGridAppCard(
                                        app = app,
                                        avgRating = avg,
                                        reviewCount = appReviews.size,
                                        onClick = { onAppClick(app) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (rowApps.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating Bottom Telegram CTA Pill (ONLY when Admin configures a real HTTPS link)
        if (storeConfig.telegramUrl.startsWith("https://")) {
            Surface(
                onClick = { onOpenUrl(storeConfig.telegramUrl) },
                shape = RoundedCornerShape(999.dp),
                color = TelegramBlue,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 14.dp, start = 20.dp, end = 68.dp)
                    .testTag("floating_telegram_cta")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = "JOIN TELEGRAM NOW",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1
                        )
                        Text(
                            text = "GET LATEST APP UPDATES",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 10.sp,
                            maxLines = 1
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Floating Scroll-to-Top Button
        AnimatedVisibility(
            visible = showScrollTop,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 14.dp, bottom = 18.dp)
        ) {
            Surface(
                onClick = {
                    scope.launch { listState.animateScrollToItem(0) }
                },
                shape = CircleShape,
                color = HeroPinkAccent,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("scroll_to_top_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = "Scroll to top",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StoreGridAppCard(
    app: AppListing,
    avgRating: Double,
    reviewCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = parseHexColor(app.accentColorHex, MaterialTheme.colorScheme.primary)
    val initial = app.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A"

    Surface(
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("app_card_${app.id}"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Square Rounded Top Artwork + Optional NEW Ribbon
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 8.dp, top = 8.dp)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(accent, accent.copy(alpha = 0.72f))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (app.iconUrl.startsWith("https://")) {
                    AsyncImage(
                        model = app.iconUrl,
                        contentDescription = "${app.name} icon",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.displayLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = app.category.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1
                        )
                    }
                }

                if (app.featured) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(x = (-22).dp, y = 10.dp)
                            .rotate(-40f)
                            .background(Color(0xFF065F46))
                            .padding(horizontal = 28.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "NEW",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 10.sp,
                            color = Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Clean Centered App Title
            Text(
                text = app.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
            )

            Spacer(modifier = Modifier.height(3.dp))

            // Version String
            Text(
                text = "v${app.versionName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                textAlign = TextAlign.Center
            )

            // Developer Label
            Text(
                text = app.developer.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
            )

            Spacer(modifier = Modifier.height(5.dp))

            // 5 Green Stars Row (Real rating when reviewed, subtle outlined stars when unreviewed)
            Row(
                horizontalArrangement = Arrangement.spacedBy(1.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (i in 1..5) {
                    val filled = reviewCount > 0 && i <= avgRating + 0.25
                    Icon(
                        imageVector = if (filled) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = null,
                        tint = when {
                            filled -> StarGreen
                            reviewCount == 0 -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                            else -> MaterialTheme.colorScheme.outline
                        },
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
