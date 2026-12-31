package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.ACCENT_SWATCHES
import com.example.data.APP_CATEGORIES
import com.example.data.AppFormInput
import com.example.data.AppListing
import com.example.ui.components.parseHexColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminAppEditorSheet(
    editingApp: AppListing?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (AppFormInput) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember(editingApp?.id) { mutableStateOf(editingApp?.name.orEmpty()) }
    var packageName by remember(editingApp?.id) { mutableStateOf(editingApp?.packageName.orEmpty()) }
    var category by remember(editingApp?.id) { mutableStateOf(editingApp?.category ?: "Tools") }
    var developer by remember(editingApp?.id) { mutableStateOf(editingApp?.developer.orEmpty()) }
    var versionName by remember(editingApp?.id) { mutableStateOf(editingApp?.versionName ?: "1.0.0") }
    var versionCodeText by remember(editingApp?.id) { mutableStateOf((editingApp?.versionCode ?: 1L).toString()) }
    var sizeMbText by remember(editingApp?.id) { mutableStateOf((editingApp?.sizeMb ?: 12.0).toString()) }
    var downloadUrl by remember(editingApp?.id) { mutableStateOf(editingApp?.downloadUrl.orEmpty()) }
    var iconUrl by remember(editingApp?.id) { mutableStateOf(editingApp?.iconUrl.orEmpty()) }
    var accentHex by remember(editingApp?.id) { mutableStateOf(editingApp?.accentColorHex ?: ACCENT_SWATCHES.first()) }
    var description by remember(editingApp?.id) { mutableStateOf(editingApp?.description.orEmpty()) }
    var changelog by remember(editingApp?.id) { mutableStateOf(editingApp?.changelog.orEmpty()) }
    var published by remember(editingApp?.id) { mutableStateOf(editingApp?.published ?: true) }
    var featured by remember(editingApp?.id) { mutableStateOf(editingApp?.featured ?: false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editingApp == null) "Publish New App" else "Edit App Listing",
                    style = MaterialTheme.typography.headlineMedium
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close editor")
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 60) name = it },
                label = { Text("App Name *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("editor_name_input")
            )

            OutlinedTextField(
                value = packageName,
                onValueChange = { if (it.length <= 140) packageName = it },
                label = { Text("Package Name * (e.g. com.example.app)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("editor_package_input")
            )

            Text("Category", style = MaterialTheme.typography.labelLarge)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(APP_CATEGORIES, key = { it }) { cat ->
                    FilterChip(
                        selected = cat == category,
                        onClick = { category = cat },
                        label = { Text(cat) }
                    )
                }
            }

            OutlinedTextField(
                value = developer,
                onValueChange = { if (it.length <= 80) developer = it },
                label = { Text("Developer / Publisher *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = versionName,
                    onValueChange = { if (it.length <= 30) versionName = it },
                    label = { Text("Version *") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = versionCodeText,
                    onValueChange = { versionCodeText = it.filter(Char::isDigit).take(7) },
                    label = { Text("Code *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.7f)
                )
                OutlinedTextField(
                    value = sizeMbText,
                    onValueChange = { sizeMbText = it.take(7) },
                    label = { Text("MB *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(0.7f)
                )
            }

            OutlinedTextField(
                value = downloadUrl,
                onValueChange = { if (it.length <= 500) downloadUrl = it },
                label = { Text("HTTPS Download / Play Store URL *") },
                placeholder = { Text("https://play.google.com/store/apps/...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("editor_url_input")
            )

            OutlinedTextField(
                value = iconUrl,
                onValueChange = { if (it.length <= 500) iconUrl = it },
                label = { Text("Optional Icon URL (https://…)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Badge Accent Color", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ACCENT_SWATCHES.forEach { hex ->
                    val selected = hex.equals(accentHex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(parseHexColor(hex))
                            .then(
                                if (selected) Modifier.border(BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface), CircleShape)
                                else Modifier
                            )
                            .clickable { accentHex = hex },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = "Selected color",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = description,
                onValueChange = { if (it.length <= 2000) description = it },
                label = { Text("Description * (min 5 chars)") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth().testTag("editor_desc_input")
            )

            OutlinedTextField(
                value = changelog,
                onValueChange = { if (it.length <= 1000) changelog = it },
                label = { Text("Release Notes / Changelog") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Published Live", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Visible immediately to all users in Discover",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = published, onCheckedChange = { published = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Featured Spotlight", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Highlighted at the top of the marketplace",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = featured, onCheckedChange = { featured = it })
            }

            if (validationError != null) {
                Text(
                    text = validationError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val code = versionCodeText.toLongOrNull() ?: 0L
                    val size = sizeMbText.toDoubleOrNull() ?: 0.0
                    when {
                        name.trim().length < 2 -> validationError = "App name must be at least 2 characters."
                        !Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$").matches(packageName.trim()) ->
                            validationError = "Package name must look like com.company.app"
                        developer.trim().length < 2 -> validationError = "Developer name must be at least 2 characters."
                        versionName.trim().isEmpty() -> validationError = "Version name is required."
                        code < 1L -> validationError = "Version code must be 1 or greater."
                        size < 0.1 || size > 5000.0 -> validationError = "Size must be between 0.1 and 5000 MB."
                        !downloadUrl.trim().startsWith("https://") -> validationError = "Download URL must start with https://"
                        iconUrl.trim().isNotEmpty() && !iconUrl.trim().startsWith("https://") ->
                            validationError = "Icon URL must start with https://"
                        description.trim().length < 5 -> validationError = "Description must be at least 5 characters."
                        else -> {
                            validationError = null
                            onSave(
                                AppFormInput(
                                    existingId = editingApp?.id,
                                    name = name,
                                    packageName = packageName,
                                    category = category,
                                    developer = developer,
                                    versionName = versionName,
                                    versionCode = code,
                                    sizeMb = size,
                                    downloadUrl = downloadUrl,
                                    iconUrl = iconUrl,
                                    accentColorHex = accentHex,
                                    description = description,
                                    changelog = changelog,
                                    published = published,
                                    featured = featured
                                )
                            )
                        }
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("editor_save_button")
            ) {
                Text(if (editingApp == null) "Publish Live Now" else "Save Changes")
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
