package com.universalfiles.app.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.Launch
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderShared
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.universalfiles.app.compat.CompatibilityStatus
import com.universalfiles.app.compat.StorageTarget
import com.universalfiles.app.storage.PersistedFolder
import com.universalfiles.app.storage.SafDocumentItem
import com.universalfiles.app.ui.UniversalFilesUiState
import com.universalfiles.app.ui.common.Formatters
import com.universalfiles.app.ui.components.ActionTileCard
import com.universalfiles.app.ui.components.CompatibilityStatusChip
import com.universalfiles.app.ui.components.SectionHeader
import com.universalfiles.app.ui.components.StorageVolumeCard
import com.universalfiles.app.ui.theme.ThemePreference

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: UniversalFilesUiState,
    onOpenTarget: (StorageTarget) -> Unit,
    onSelectFolder: () -> Unit,
    onSelectFile: () -> Unit,
    onCreateDocument: () -> Unit,
    onOpenStorageInfo: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenPersistedFolder: (PersistedFolder) -> Unit,
    onOpenSelectedFile: (SafDocumentItem) -> Unit,
    onRefresh: () -> Unit,
    onCycleTheme: () -> Unit,
    onDismissBanner: () -> Unit
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val report = uiState.compatibilityReport
    val primaryVolume = report?.storageVolumes?.firstOrNull { it.isPrimary }
        ?: report?.storageVolumes?.firstOrNull()
    val sdCardVolume = report?.storageVolumes?.firstOrNull { it.isRemovable && !it.isPrimary }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Universal Files",
                            style = MaterialTheme.typography.titleLarge
                        )
                        if (report != null) {
                            val deviceLabel = if (report.model.startsWith(report.manufacturer, ignoreCase = true)) {
                                report.model
                            } else {
                                "${report.manufacturer} ${report.model}"
                            }
                            Text(
                                text = "Android ${report.androidVersion} • $deviceLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onCycleTheme) {
                        val themeIcon = when (uiState.themePreference) {
                            ThemePreference.DARK -> Icons.Rounded.DarkMode
                            ThemePreference.LIGHT -> Icons.Rounded.LightMode
                            ThemePreference.SYSTEM -> Icons.Rounded.PhoneAndroid
                        }
                        Icon(
                            imageVector = themeIcon,
                            contentDescription = "Theme: ${uiState.themePreference.label}"
                        )
                    }
                    IconButton(onClick = onRefresh) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh device storage status"
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isWide = maxWidth >= 600.dp

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("home_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    AnimatedVisibility(
                        visible = uiState.statusBanner != null,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        uiState.statusBanner?.let { banner ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = banner,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = onDismissBanner,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Dismiss notice",
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // SECTION 1: STORAGE
                item {
                    SectionHeader(title = "STORAGE")
                    val storageCards: List<@Composable () -> Unit> = listOf(
                        {
                            StorageVolumeCard(
                                title = "Internal Storage",
                                subtitle = primaryVolume?.pathHint ?: "/storage/emulated/0",
                                icon = Icons.Rounded.PhoneAndroid,
                                volume = primaryVolume,
                                onClick = { onOpenTarget(StorageTarget.InternalStorage) }
                            )
                        },
                        {
                            StorageVolumeCard(
                                title = "External SD Card",
                                subtitle = if (sdCardVolume != null) {
                                    "${sdCardVolume.description} (${sdCardVolume.state})"
                                } else {
                                    "No removable SD card detected"
                                },
                                icon = Icons.Rounded.SdStorage,
                                volume = sdCardVolume,
                                onClick = { onOpenTarget(StorageTarget.ExternalSdCard(sdCardVolume)) }
                            )
                        }
                    )
                    AdaptiveTwoColumnBlock(isWide = isWide, items = storageCards)
                }

                // SECTION 2: QUICK ACCESS
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    SectionHeader(title = "QUICK ACCESS")
                    val dataStatus = report?.androidDataStatus?.status ?: CompatibilityStatus.PARTIALLY_SUPPORTED
                    val obbStatus = report?.androidObbStatus?.status ?: CompatibilityStatus.PARTIALLY_SUPPORTED

                    val quickAccessItems: List<@Composable () -> Unit> = listOf(
                        {
                            ActionTileCard(
                                title = "Android/data",
                                subtitle = "/storage/emulated/0/Android/data",
                                icon = Icons.Rounded.Android,
                                iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                                badge = { CompatibilityStatusChip(status = dataStatus) },
                                onClick = { onOpenTarget(StorageTarget.AndroidData) }
                            )
                        },
                        {
                            ActionTileCard(
                                title = "Android/obb",
                                subtitle = "/storage/emulated/0/Android/obb",
                                icon = Icons.Rounded.Extension,
                                iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                                badge = { CompatibilityStatusChip(status = obbStatus) },
                                onClick = { onOpenTarget(StorageTarget.AndroidObb) }
                            )
                        },
                        {
                            QuickTile(
                                title = "Downloads",
                                subtitle = "System downloads & recent files",
                                icon = Icons.Rounded.Download,
                                onClick = { onOpenTarget(StorageTarget.Downloads) }
                            )
                        },
                        {
                            QuickTile(
                                title = "Documents",
                                subtitle = "PDFs, text & personal documents",
                                icon = Icons.Rounded.Description,
                                onClick = { onOpenTarget(StorageTarget.Documents) }
                            )
                        },
                        {
                            QuickTile(
                                title = "Pictures",
                                subtitle = "Photos & saved images",
                                icon = Icons.Rounded.Image,
                                onClick = { onOpenTarget(StorageTarget.Pictures) }
                            )
                        },
                        {
                            QuickTile(
                                title = "Movies",
                                subtitle = "Videos & recorded clips",
                                icon = Icons.Rounded.Movie,
                                onClick = { onOpenTarget(StorageTarget.Movies) }
                            )
                        },
                        {
                            QuickTile(
                                title = "Music",
                                subtitle = "Audio tracks & recordings",
                                icon = Icons.Rounded.AudioFile,
                                onClick = { onOpenTarget(StorageTarget.Music) }
                            )
                        }
                    )
                    AdaptiveTwoColumnBlock(isWide = isWide, items = quickAccessItems)
                }

                // SECTION 3: TOOLS
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    SectionHeader(title = "TOOLS")
                    val toolsItems: List<@Composable () -> Unit> = listOf(
                        {
                            ActionTileCard(
                                title = "Open System File Manager",
                                subtitle = report?.preferredDocumentsUiPackage?.let {
                                    "Launch system DocumentsUI ($it)"
                                } ?: "Launch device system file manager",
                                icon = Icons.AutoMirrored.Rounded.Launch,
                                onClick = { onOpenTarget(StorageTarget.SystemFileManager) }
                            )
                        },
                        {
                            ActionTileCard(
                                title = "Select Folder",
                                subtitle = "Grant persistent SAF folder access & browse",
                                icon = Icons.Rounded.CreateNewFolder,
                                onClick = onSelectFolder
                            )
                        },
                        {
                            ActionTileCard(
                                title = "Select File",
                                subtitle = "Pick files via Android Document Picker",
                                icon = Icons.AutoMirrored.Rounded.InsertDriveFile,
                                onClick = onSelectFile
                            )
                        },
                        {
                            ActionTileCard(
                                title = "Storage Information",
                                subtitle = "Volumes, DocumentsProviders & compatibility",
                                icon = Icons.Rounded.Storage,
                                onClick = onOpenStorageInfo
                            )
                        },
                        {
                            ActionTileCard(
                                title = "About",
                                subtitle = "MIT open-source, offline & privacy details",
                                icon = Icons.Rounded.Info,
                                onClick = onOpenAbout
                            )
                        }
                    )
                    AdaptiveTwoColumnBlock(isWide = isWide, items = toolsItems)
                }

                // SAVED SAF FOLDERS & QUICK CREATE DOCUMENT
                if (uiState.persistedFolders.isNotEmpty() || uiState.selectedFiles.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionHeader(title = "GRANTED SAF ACCESS")
                            TextButton(onClick = onCreateDocument) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.NoteAdd,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = " New File",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            uiState.persistedFolders.forEach { folder ->
                                ActionTileCard(
                                    title = folder.displayName,
                                    subtitle = buildString {
                                        append(if (folder.isWriteGranted) "Read & Write" else "Read-only")
                                        append(if (folder.isAccessible) " • Active" else " • Unavailable")
                                    },
                                    icon = Icons.Rounded.FolderShared,
                                    iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    onClick = { onOpenPersistedFolder(folder) }
                                )
                            }
                            uiState.selectedFiles.take(5).forEach { file ->
                                ActionTileCard(
                                    title = file.name,
                                    subtitle = "${file.mimeType} • ${Formatters.formatBytes(file.sizeBytes)}",
                                    icon = Icons.Rounded.FolderOpen,
                                    iconContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    onClick = { onOpenSelectedFile(file) }
                                )
                            }
                        }
                    }
                } else {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            TextButton(onClick = onCreateDocument) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.NoteAdd,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(" Create Document (SAF)")
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun QuickTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    ActionTileCard(
        title = title,
        subtitle = subtitle,
        icon = icon,
        iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
        iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
        onClick = onClick
    )
}

@Composable
private fun AdaptiveTwoColumnBlock(
    isWide: Boolean,
    items: List<@Composable () -> Unit>
) {
    if (!isWide) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items.forEach { it() }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { itemContent ->
                        androidx.compose.foundation.layout.Box(modifier = Modifier.weight(1f)) {
                            itemContent()
                        }
                    }
                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
